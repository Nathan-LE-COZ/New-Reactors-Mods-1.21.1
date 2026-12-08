package com.newreactors.block;

import com.newreactors.rad.ContaminationZones;
import com.newreactors.rad.RadiationHandler;
import com.newreactors.core.*;
import com.newreactors.init.*;
import com.newreactors.material.MaterialNBT;
import com.newreactors.sim.chem.*;
import com.newreactors.sim.fluid.*;
import com.newreactors.sim.power.*;
import com.newreactors.sim.rad.*;
import com.newreactors.sim.reactor.*;
import com.newreactors.sim.material.MaterialData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import javax.annotation.Nullable;
import java.util.*;
import net.minecraft.world.phys.Vec3;

/**
 * Contrôleur MK1 : valide le gabarit (casing autour d'un intérieur d'air), consomme les assemblages
 * de l'inventaire (slot 0 = assemblage actif) et fournit la sortie RF/t en direct.
 */
public class ReactorTile extends NRTile implements com.newreactors.gui.InfoTile {

    public ReactorTile(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REACTOR, pos, state);
    }

    private static final int VALIDATE_EVERY_TICKS = 20;
    private static final int SLOTS = 8;
    private static final int ALERT_RADIUS = 32;

    private final ItemStackHandler fuel = new ItemStackHandler(SLOTS) {
        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !(stack.getItem() instanceof FuelItem)) {
                return stack; // seuls les assemblages sont acceptés
            }
            if (!inSpec(stack)) {
                return stack; // hors spécification pour ce palier : refusé à l'insertion
            }
            return super.insertItem(slot, stack, simulate);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged(); // sauvegarde aussi les échanges faits par pipes/hoppers
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof FuelItem && inSpec(stack);
        }
    };
    /** Vapeur propre produite (poussée vers les voisins : turbine). */
    private final NRTank steam = new NRTank(10000);
    private final ReactorThermal thermal = new ReactorThermal();
    private final NRTank coolant = new NRTank(10000);
    /** Acide borique (poison neutronique) : MK3 uniquement, injecté par pipes/pompe. */
    private final NRTank boron = new NRTank(4000);
    private int boronTicks;
    /** Nébrium (MK3, port Nébrium) : enrichi injecté (boost), appauvri produit (à vidanger). */
    private final NRTank nebriumIn = new NRTank(NebriumBoost.CAPACITY_MB);
    private final NRTank nebriumOut = new NRTank(NebriumBoost.CAPACITY_MB);
    private int nebriumTicks;
    /** Boost appliqué au dernier tick de production (1 = aucun). */
    private double lastBoost = 1.0;
    private boolean valid;
    private boolean contained;
    private boolean thermalTiered;
    private int interiorVolume;
    private int cooldown;
    private int lastOutput;
    /** Vapeur produite pas encore comptée en eau consommée (mB, < CONDENSATE_RATIO). */
    private long coolantRemainder;
    private ReactorThermal.Alert lastAlert = ReactorThermal.Alert.NORMAL;

    @Override
    public void tick() {
        Level w = getLevel();
        if (w == null || w.isClientSide) return;

        if (--cooldown <= 0) {
            cooldown = VALIDATE_EVERY_TICKS;
            valid = validateStructure(w);
            updateFormed(w);
        }
        syncVisual(w);
        // Arrêt d'urgence par redstone (signal reçu = SCRAM)
        if (w.hasNeighborSignal(getBlockPos()) && !thermal.isScrammed()) {
            thermal.scram();
        }

        if (!thermalTiered) {
            thermal.setMaxRf(tier().maxRf);
            steam.setCapacity(getSteamCapacity());
            coolant.setCapacity(getCoolantCapacity());
            thermalTiered = true;
        }
        // Eau déminéralisée : proportionnelle à la sortie du tick précédent (= condensat rendu par le condenseur),
        // si la pompe primaire tourne. À l'arrêt, il faut de l'eau présente mais rien n'est consommé.
        long[] demand = ReactorThermal.coolantDemand(coolantRemainder, lastOutput);
        int need = (int) Math.min(Integer.MAX_VALUE, demand[0]);
        boolean water = primaryPump && coolant.getFluidAmount() >= Math.max(1, need)
                && coolant.getFluid().getFluid() == ModFluids.DEMINERALIZED_WATER;
        if (water) {
            if (need > 0) coolant.drainInternal(need, true);
            coolantRemainder = demand[1];
        }
        // MK3 : le pressuriseur ne régule que s'il est allumé ET alimenté (résistances chauffantes, réseau BT)
        pressurizerActive = tier() != ReactorTier.MK3 ? pressurizerOn : drawPressurizer(w);
        double cooled = water ? ReactorTelemetry.coolantFactor(tier(), primaryPump, pressurizerActive) : 0.0;

        // Assemblage actif = premier assemblage neuf (UO2/MOX) ; les usés restent dans leur slot (extraction par pipes)
        // Fusion contenue : le réacteur redevient utilisable une fois tout le corium retiré
        CoreCatcherTile catcherNow = coreCatcher();
        if (contained && !hasCorium() && (catcherNow == null || catcherNow.isEmpty())) { contained = false; setChanged(); }
        int slot = activeSlot();
        ItemStack active = slot < 0 ? ItemStack.EMPTY : fuel.getStackInSlot(slot);
        if (!valid || active.isEmpty() || !running) {
            lastOutput = 0;
            lastBoost = 1.0;
            thermal.step(0, cooled); // le cœur continue de refroidir
            return;
        }

        MaterialData d = MaterialNBT.get(active);
        if (d.isDepleted()) {
            // assemblage épuisé : remplacé sur place par un assemblage usé chaud (vers la piscine)
            ItemStack spent = new ItemStack(ModItems.SPENT_FUEL_HOT);
            MaterialNBT.set(spent, d);
            fuel.setStackInSlot(slot, spent);
            lastOutput = 0;
            setChanged();
            return;
        }

        double quality = ReactorPhysics.quality(d);
        double wear = d.getBurnup() / MaterialData.MAX_BURNUP;
        int raw = ReactorPhysics.outputRf(tier(), interiorVolume, quality, wear);
        raw = (int) Math.round(raw * BoronPoison.factor(boron.getFluidAmount()));
        if (raw > 0 && ++boronTicks >= BoronPoison.CONSUMPTION_PERIOD_TICKS) {
            boronTicks = 0;
            boron.drainInternal(1, true);
        }
        lastBoost = tier() == ReactorTier.MK3 ? NebriumBoost.factor(nebriumIn.getFluidAmount(), nebriumOut.getFluidAmount()) : 1.0;
        if (lastBoost > 1.0) {
            raw = (int) Math.round(raw * lastBoost);
            if (raw > 0 && ++nebriumTicks >= NebriumBoost.CONSUMPTION_PERIOD_TICKS) {
                nebriumTicks = 0;
                int room = nebriumOut.getCapacity() - nebriumOut.getFluidAmount();
                FluidStack used = nebriumIn.drainInternal(Math.min(NebriumBoost.CONSUMPTION_MB, room), true);
                if (!used.isEmpty()) {
                    nebriumOut.fill(new FluidStack(ModFluids.DEPLETED_NEBRIUM, used.getAmount()), true);
                }
            }
        }
        if (contained) { lastOutput = 0; thermal.step(0, cooled); setChanged(); return; }
        lastOutput = thermal.step(raw, cooled);
        int steamMb = SteamCycle.steamForRf(lastOutput);
        if (steamMb > 0) steam.fill(new FluidStack(ModFluids.CLEAN_STEAM, steamMb), true);
        if (secondaryPump) pushSteam(w);

        notifyAlert(w);
        soundAlarm(w);
        if (thermal.alert() == ReactorThermal.Alert.MELTDOWN) {
            if (tier().hasCoreCatcher() && w.getBlockState(getBlockPos().below()).getBlock() == ModReactors.CORE_CATCHER) {
                thermal.contain(); // corium retenu par le Core Catcher
                contained = true;
                // le combustible fond en corium, qui tombe dans le core catcher (retrait sous 30 % de chaleur)
                for (int i = 0; i < fuel.getSlots(); i++) fuel.setStackInSlot(i, ItemStack.EMPTY);
                CoreCatcherTile catcher = coreCatcher();
                if (catcher != null) catcher.receiveCorium(ContaminationModel.CORIUM_PER_MELTDOWN);
                else fuel.setStackInSlot(0, new ItemStack(ModItems.CORIUM, ContaminationModel.CORIUM_PER_MELTDOWN));
                lastOutput = 0;
                setChanged();
                return;
            } else {
                meltdown(w);
                return;
            }
        }

        double burnPerTick = MaterialData.MAX_BURNUP / ReactorPhysics.durationTicks(tier(), d.getPurity())
                * NebriumBoost.wearFactor(lastBoost);
        MaterialNBT.set(active, d.irradiate(burnPerTick));
        setChanged();
    }

    /** Alarme sonore tant que la chaleur dépasse un seuil : toutes les 3 s à 50 %, chaque seconde à 80 %. */
    private void soundAlarm(Level w) {
        ReactorThermal.Alert a = thermal.alert();
        if (a == ReactorThermal.Alert.NORMAL || a == ReactorThermal.Alert.MELTDOWN) return;
        boolean damage = a == ReactorThermal.Alert.DAMAGE;
        if (w.getGameTime() % (damage ? 20 : 60) != 0) return;
        w.playSound(null, getBlockPos(), ModSounds.REACTOR_ALARM,
                SoundSource.BLOCKS, damage ? 3.0f : 2.0f, damage ? 1.25f : 1.0f);
    }

    /** Prévient les joueurs proches (chat + son) quand la chaleur franchit un seuil d'alerte. */
    private void notifyAlert(Level w) {
        ReactorThermal.Alert now = thermal.alert();
        ReactorThermal.Alert prev = lastAlert;
        lastAlert = now;
        if (!ReactorThermal.escalated(prev, now) || now == ReactorThermal.Alert.MELTDOWN) return;
        boolean damage = now == ReactorThermal.Alert.DAMAGE;
        BlockPos p = getBlockPos();
        AABB box = new AABB(p).inflate(ALERT_RADIUS);
        for (Player pl : w.getEntitiesOfClass(Player.class, box)) {
            pl.sendSystemMessage(Component.translatable(
                    damage ? "msg.newreactors.alert_damage" : "msg.newreactors.alert_warning",
                    p.getX(), p.getY(), p.getZ()));
        }
        w.playSound(null, p, damage ? SoundEvents.NOTE_BLOCK_BASS.value() : SoundEvents.NOTE_BLOCK_PLING.value(),
                SoundSource.BLOCKS, 4.0f, damage ? 0.5f : 1.0f);
    }

    /** Palier du contrôleur (MK1 par défaut). */
    public ReactorTier getTier() {
        return tier();
    }

    private ReactorTier tier() {
        return getBlockState().getBlock() instanceof ReactorControllerBlock b ? b.getTier() : ReactorTier.MK1;
    }

    /** Assemblage conforme au palier de ce contrôleur (pureté et enrichissement). */
    private boolean inSpec(ItemStack stack) {
        ReactorTier t = tier();
        return MaterialNBT.get(stack).meetsSpec(t.minPurity, t.maxEnrichment);
    }

    /** Premier slot contenant un assemblage neuf (UO2 ou MOX) conforme au palier, -1 si aucun. */
    private boolean hasCorium() {
        for (int i = 0; i < fuel.getSlots(); i++) {
            ItemStack s = fuel.getStackInSlot(i);
            if (s.getItem() == ModItems.CORIUM) return true;
        }
        return false;
    }

    private int activeSlot() {
        for (int i = 0; i < fuel.getSlots(); i++) {
            ItemStack s = fuel.getStackInSlot(i);
            if ((s.getItem() == ModItems.UO2_FUEL_ASSEMBLY || s.getItem() == ModItems.MOX_FUEL_ASSEMBLY)
                    && inSpec(s)) {
                return i;
            }
        }
        return -1;
    }

    /** Contenu à lâcher quand le contrôleur est cassé. */
    public void dropContents(Level w, BlockPos p) {
        for (int i = 0; i < fuel.getSlots(); i++) {
            ItemStack s = fuel.getStackInSlot(i);
            if (!s.isEmpty()) {
                Containers.dropItemStack(w, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, s);
                fuel.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    private void meltdown(Level w) {
        BlockPos p = getBlockPos();
        lastOutput = 0;
        valid = false;
        // le combustible fond : il devient corium, rien n'est lâché à la casse du contrôleur
        for (int i = 0; i < fuel.getSlots(); i++) fuel.setStackInSlot(i, ItemStack.EMPTY);
        updateFormed(w);
        w.explode(null, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 8.0f, Level.ExplosionInteraction.BLOCK);
        w.removeBlock(p, false);
        // corium libéré au sol + zone de contamination autour du point de fusion
        for (int i = 0; i < ContaminationModel.CORIUM_PER_MELTDOWN; i++) {
            Containers.dropItemStack(w, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                    new ItemStack(ModItems.CORIUM));
        }
        ContaminationZones.add(w.dimension(), p);
    }

    // ---- Validation du gabarit -------------------------------------------

    /**
     * Parcourt l'air connecté au contrôleur : tout bord doit être du casing, et l'intérieur doit rester
     * dans les limites. Le contrôleur doit lui-même être sur la coque.
     */
    private boolean validateStructure(Level w) {
        BlockPos c = getBlockPos();
        ReactorTier t = tier();
        for (Direction f : Direction.values()) {
            BlockPos n = c.relative(f);
            if (!w.isEmptyBlock(n) && !isShell(w, n, t) && !(w.getBlockEntity(n) instanceof TurbineTile)
                    && !(w.getBlockState(n).getBlock() instanceof ConduitBlock)) {
                return false;
            }
        }
        // MK2 : séparateur de vapeur ; MK3 : pressuriseur, posé au-dessus de la cuve
        if (!t.topAuxiliaryId().isEmpty() && !isAuxiliary(w, c.above(), t)) {
            return false;
        }

        // Le contrôleur est sur la coque : un voisin d'air est l'intérieur, un autre peut être l'extérieur.
        // Chaque côté est essayé séparément (avant : tous ensemble, l'air extérieur faisait échouer la validation).
        InteriorScan.Result r = InteriorScan.find((x, y, z) -> {
            BlockPos q = new BlockPos(x, y, z);
            if (w.isEmptyBlock(q)) return InteriorScan.Cell.AIR;
            return isShell(w, q, t) ? InteriorScan.Cell.SHELL : InteriorScan.Cell.OTHER;
        }, t, c.getX(), c.getY(), c.getZ());
        if (r == null) return false;

        interiorVolume = r.volume;
        interiorMin = new BlockPos(r.minX, r.minY, r.minZ);
        interiorMax = new BlockPos(r.maxX, r.maxY, r.maxZ);
        return StructureRules.isValidVolume(t, interiorVolume) && framesComplete(w, t);
    }

    /**
     * Cadre (arêtes et coins de la boîte intérieur + 1) : casing obligatoire, comme Big Reactors.
     * Tolérés : équipement au-dessus de la cuve (MK2/MK3) et core catcher (MK3). Pas de verre ni de port.
     */
    private boolean framesComplete(Level w, ReactorTier t) {
        int x0 = interiorMin.getX() - 1, y0 = interiorMin.getY() - 1, z0 = interiorMin.getZ() - 1;
        int x1 = interiorMax.getX() + 1, y1 = interiorMax.getY() + 1, z1 = interiorMax.getZ() + 1;
        for (int x = x0; x <= x1; x++) {
            boolean bx = x == x0 || x == x1;
            for (int y = y0; y <= y1; y++) {
                boolean by = y == y0 || y == y1;
                if (!bx && !by) { // ni X ni Y en bord : seuls z0 et z1 peuvent être des arêtes, et ils ne le sont pas
                    continue;
                }
                for (int z = z0; z <= z1; z++) {
                    boolean bz = z == z0 || z == z1;
                    if ((bx ? 1 : 0) + (by ? 1 : 0) + (bz ? 1 : 0) < 2) continue;
                    BlockPos p = new BlockPos(x, y, z);
                    if (isCasing(w, p) || isAuxiliary(w, p, t)
                            || (t.hasCoreCatcher() && w.getBlockState(p).getBlock() == ModReactors.CORE_CATCHER)) {
                        continue;
                    }
                    return false;
                }
            }
        }
        return true;
    }

    // ---- Coque formée et ports ---------------------------------------------

    /** Boîte de l'intérieur à la dernière validation réussie du parcours. */
    private BlockPos interiorMin, interiorMax;
    /** Blocs de coque passés en texture « formée », et ports reliés (mémoire seulement, recalculés à la validation). */
    private Map<BlockPos, ReactorCasingBlock.Part> formed = new HashMap<>();
    private Set<BlockPos> ports = new HashSet<>();

    public boolean hasPort(BlockPos p) { return ports.contains(p); }

    /**
     * Structure valide : la coque (surface de la boîte intérieur + 1) passe en texture formée et les ports
     * sont reliés au contrôleur. Structure invalide : tout revient à l'état normal.
     */
    private void updateFormed(Level w) {
        Map<BlockPos, ReactorCasingBlock.Part> now = new HashMap<>();
        Set<BlockPos> nowPorts = new HashSet<>();
        if (valid && interiorMin != null) {
            int x0 = interiorMin.getX() - 1, y0 = interiorMin.getY() - 1, z0 = interiorMin.getZ() - 1;
            int x1 = interiorMax.getX() + 1, y1 = interiorMax.getY() + 1, z1 = interiorMax.getZ() + 1;
            for (int x = x0; x <= x1; x++) {
                for (int y = y0; y <= y1; y++) {
                    boolean edgeXY = x == x0 || x == x1 || y == y0 || y == y1;
                    for (int z = z0; z <= z1; z++) {
                        if (!edgeXY && z != z0 && z != z1) { z = z1 - 1; continue; } // saute l'intérieur
                        BlockPos p = new BlockPos(x, y, z);
                        Block b = w.getBlockState(p).getBlock();
                        if (!(b instanceof FormedBlock)) continue;
                        now.put(p, ReactorCasingBlock.partAt(x, y, z, x0, y0, z0, x1, y1, z1));
                        if (b instanceof ReactorPortBlock) nowPorts.add(p);
                    }
                }
            }
        }
        FormedBlock.Form form = FormedBlock.Form.of(tier());
        for (BlockPos p : formed.keySet()) {
            if (!now.containsKey(p)) setFormed(w, p, FormedBlock.Form.NONE, ReactorCasingBlock.Part.FACE, false);
        }
        for (Map.Entry<BlockPos, ReactorCasingBlock.Part> e : now.entrySet()) {
            setFormed(w, e.getKey(), form, e.getValue(), nowPorts.contains(e.getKey()));
        }
        formed = now;
        ports = nowPorts;
    }

    private void setFormed(Level w, BlockPos p, FormedBlock.Form form, ReactorCasingBlock.Part part, boolean port) {
        if (!w.isLoaded(p)) return;
        BlockState s = w.getBlockState(p);
        if (!(s.getBlock() instanceof FormedBlock)) return;
        BlockState n = s.setValue(FormedBlock.FORMED, form);
        if (s.getBlock() instanceof ReactorCasingBlock) {
            n = n.setValue(ReactorCasingBlock.PART, form == FormedBlock.Form.NONE ? ReactorCasingBlock.Part.FACE : part);
        }
        if (n != s) w.setBlock(p, n, Block.UPDATE_CLIENTS);
        BlockEntity te = w.getBlockEntity(p);
        if (te instanceof ReactorPortTile) {
            ((ReactorPortTile) te).setController(form != FormedBlock.Form.NONE && port ? getBlockPos() : null);
        }
    }

    // ---- Affichage : barres de combustible et de contrôle visibles à travers le verre ----------

    /** Côté client : nombre d'assemblages, réacteur en production, insertion des barres de contrôle. */
    private int visAssemblies;
    private boolean visActive;
    private float visInsertion;
    private int visHash;

    private int assemblyCount() {
        int n = 0;
        for (int i = 0; i < fuel.getSlots(); i++) {
            if (!fuel.getStackInSlot(i).isEmpty()) n++;
        }
        return n;
    }

    /** Envoie l'état visuel au client quand il change (bloc mis à jour, flag 2). */
    private void syncVisual(Level w) {
        int h = java.util.Objects.hash(valid, interiorMin, interiorMax, assemblyCount(), lastOutput > 0,
                (int) Math.round(thermal.getRodInsertion() * 32), level(coolant), level(steam), (int) (thermal.getHeat() / 5));
        if (h == visHash) return;
        visHash = h;
        sync();
    }

    private CompoundTag writeVisual(CompoundTag tag) {
        tag.putBoolean("vValid", valid && interiorMin != null);
        if (interiorMin != null) {
            tag.putLong("vMin", interiorMin.asLong());
            tag.putLong("vMax", interiorMax.asLong());
        }
        tag.putInt("vFuel", assemblyCount());
        tag.putBoolean("vActive", lastOutput > 0);
        tag.putFloat("vIns", (float) thermal.getRodInsertion());
        tag.putByte("vWater", (byte) level(coolant));
        tag.putByte("vSteam", (byte) level(steam));
        tag.putByte("vHeat", (byte) Math.round(thermal.getHeat()));
        return tag;
    }

    private void readVisual(CompoundTag tag) {
        valid = tag.getBoolean("vValid");
        if (tag.contains("vMin")) {
            interiorMin = BlockPos.of(tag.getLong("vMin"));
            interiorMax = BlockPos.of(tag.getLong("vMax"));
        }
        visAssemblies = tag.getInt("vFuel");
        visActive = tag.getBoolean("vActive");
        visInsertion = tag.getFloat("vIns");
        visWater = tag.getByte("vWater") / (float) VIS_LEVELS;
        visSteam = tag.getByte("vSteam") / (float) VIS_LEVELS;
        visHeat = tag.getByte("vHeat");
    }

    /** Niveaux d'eau / vapeur envoyés au client (rendu de la cuve), en 1/32. */
    private static final int VIS_LEVELS = 32;
    private float visWater, visSteam;
    private int visHeat;

    private static int level(NRTank t) {
        return t.getCapacity() <= 0 ? 0 : (int) Math.ceil(VIS_LEVELS * t.getFluidAmount() / (double) t.getCapacity());
    }

    /** Côté client : remplissage d'eau du primaire (0..1), vapeur (0..1), chaleur du cœur (%). */
    public float getVisualWater() { return visWater; }
    public float getVisualSteam() { return visSteam; }
    public int getVisualHeat() { return visHeat; }

    @Override
    protected CompoundTag syncTag(HolderLookup.Provider reg) {
        return writeVisual(new CompoundTag());
    }

    @Override
    protected void readSync(CompoundTag tag, HolderLookup.Provider reg) {
        readVisual(tag);
    }

    public BlockPos getInteriorMin() { return interiorMin; }
    public BlockPos getInteriorMax() { return interiorMax; }
    public int getVisualAssemblies() { return visAssemblies; }
    public int getFuelSlots() { return SLOTS; }
    public boolean isVisualActive() { return visActive; }
    public float getVisualInsertion() { return visInsertion; }

    /** Boîte de rendu : toute la cuve (barres visibles à travers le verre). */
    public AABB renderBox() {
        if (!valid || interiorMin == null) return new AABB(getBlockPos());
        return new AABB(Vec3.atLowerCornerOf(interiorMin.offset(-1, -1, -1)), Vec3.atLowerCornerOf(interiorMax.offset(2, 2, 2)))
                .minmax(new AABB(getBlockPos()));
    }

    /** Contrôleur cassé ou détruit : la coque redevient normale. */
    public void unformAll(Level w) {
        valid = false;
        updateFormed(w);
    }

    /** Port de vapeur : pousse la vapeur du contrôleur vers les voisins du port (tuyau, turbine). */
    public void pushSteamFromPort(Level w, BlockPos port) {
        if (!secondaryPump) return;
        TurbineTile.sendingReactor = getBlockPos();
        try {
            pushSteamFromPortInner(w, port);
        } finally {
            TurbineTile.sendingReactor = null;
        }
    }

    private void pushSteamFromPortInner(Level w, BlockPos port) {
        for (Direction f : Direction.values()) {
            FluidStack s = steam.getFluid();
            if (s.isEmpty()) return;
            BlockPos n = port.relative(f);
            if (!w.isLoaded(n)) continue;
            BlockEntity te = w.getBlockEntity(n);
            if (te == null || te instanceof ReactorTile || te instanceof ReactorPortTile) continue;
            IFluidHandler h = Caps.fluid(te.getLevel(), te.getBlockPos(), f.getOpposite());
            if (h == null) continue;
            int filled = h.fill(s.copy(), FluidAction.EXECUTE);
            if (filled > 0) steam.drainInternal(filled, true);
        }
    }

    /** Entrée des ports d'eau : eau déminéralisée, et acide borique en MK3 (sans restriction de face). */
    public IFluidHandler getPortWaterHandler() { return anySideHandler; }

    /** Vapeur vue par les ports (vidange par {@link #drainSteam}). */
    public IFluidHandler getSteamView() { return steamView; }

    private final BaseFluidHandler steamView = new BaseFluidHandler() {
        @Override protected NRTank[] tanks() { return new NRTank[] {steam}; }
        @Override public FluidStack drain(int maxDrain, boolean doDrain) { return steam.drain(maxDrain, doDrain); }
    };

    public FluidStack drainSteam(int max, boolean doDrain) { return steam.drainInternal(max, doDrain); }

    // ---- Nébrium (port Nébrium, MK3) ------------------------------------------

    public int getNebriumEnrichedMb() { return nebriumIn.getFluidAmount(); }
    public int getNebriumDepletedMb() { return nebriumOut.getFluidAmount(); }
    public double getLastBoost() { return lastBoost; }

    /** Au moins un port Nébrium relié dans la coque (structure valide). */
    public boolean hasNebriumPort() {
        if (getLevel() == null) return false;
        for (BlockPos p : ports) {
            Block b = getLevel().getBlockState(p).getBlock();
            if (b instanceof ReactorPortBlock && ((ReactorPortBlock) b).getKind() == ReactorPortBlock.Kind.NEBRIUM) return true;
        }
        return false;
    }

    /** Les deux réservoirs Nébrium (enrichi : remplissage MK3 ; appauvri : vidange). Seau, GUI. */
    public IFluidHandler getNebriumHandler() { return nebriumHandler; }

    /** Port d'entrée Nébrium : remplissage en enrichi seulement, rien ne sort. */
    public IFluidHandler getNebriumInHandler() { return nebriumInHandler; }

    /** Port de sortie Nébrium : vidange de l'appauvri seulement, rien n'entre. */
    public IFluidHandler getNebriumOutHandler() { return nebriumOutHandler; }

    private final IFluidHandler nebriumInHandler = new BaseFluidHandler() {
        @Override protected NRTank[] tanks() { return new NRTank[] {nebriumIn}; }
        @Override public int fill(FluidStack resource, boolean doFill) { return nebriumHandler.fill(resource, doFill); }
        @Override public FluidStack drain(FluidStack resource, boolean doDrain) { return null; }
        @Override public FluidStack drain(int maxDrain, boolean doDrain) { return null; }
    };

    private final IFluidHandler nebriumOutHandler = new BaseFluidHandler() {
        @Override protected NRTank[] tanks() { return new NRTank[] {nebriumOut}; }
        @Override public int fill(FluidStack resource, boolean doFill) { return 0; }
        @Override public FluidStack drain(FluidStack resource, boolean doDrain) { return nebriumHandler.drain(resource, doDrain); }
        @Override public FluidStack drain(int maxDrain, boolean doDrain) { return nebriumHandler.drain(maxDrain, doDrain); }
    };

    private final BaseFluidHandler nebriumHandler = new BaseFluidHandler() {
        @Override
        protected NRTank[] tanks() { return new NRTank[] {nebriumIn, nebriumOut}; }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            if (resource == null || resource.getFluid() != ModFluids.ENRICHED_NEBRIUM || tier() != ReactorTier.MK3) return 0;
            int n = nebriumIn.fill(resource, doFill);
            if (n > 0 && doFill) setChanged();
            return n;
        }

        @Override
        public FluidStack drain(FluidStack resource, boolean doDrain) {
            if (resource == null || resource.getFluid() != ModFluids.DEPLETED_NEBRIUM) return FluidStack.EMPTY;
            return drain(resource.getAmount(), doDrain);
        }

        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) {
            FluidStack d = nebriumOut.drainInternal(maxDrain, doDrain);
            if (!d.isEmpty() && doDrain) setChanged();
            return d;
        }
    };

    /** Port de sortie Nébrium : pousse l'appauvri vers les voisins du port (tuyau, réservoir, mélangeur), hors réacteur. */
    public void pushDepletedFromPort(Level w, BlockPos port) {
        for (Direction f : Direction.values()) {
            FluidStack s = nebriumOut.getFluid();
            if (s.isEmpty()) return;
            BlockPos n = port.relative(f);
            if (!w.isLoaded(n)) continue;
            BlockEntity te = w.getBlockEntity(n);
            if (te == null || te instanceof ReactorTile || te instanceof ReactorPortTile) continue;
            IFluidHandler h = Caps.fluid(te.getLevel(), te.getBlockPos(), f.getOpposite());
            if (h == null) continue;
            int filled = h.fill(s.copyWithAmount(Math.min(s.getAmount(), 200)), FluidAction.EXECUTE);
            if (filled > 0) { nebriumOut.drainInternal(filled, true); setChanged(); }
        }
    }

    private static boolean isCasing(Level w, BlockPos p) {
        BlockState s = w.getBlockState(p);
        return s.getBlock() == ModReactors.CASING;
    }

    /** Bloc de coque : casing, port, verre, équipement au-dessus de la cuve (MK2/MK3) ou core catcher (MK3). Une turbine peut en plus toucher le contrôleur (sortie vapeur). */
    private static boolean isShell(Level w, BlockPos p, ReactorTier t) {
        return isCasing(w, p) || isAuxiliary(w, p, t)
                || w.getBlockState(p).getBlock() instanceof ReactorPortBlock
                || w.getBlockState(p).getBlock() instanceof ReactorGlassBlock
                || (t.hasCoreCatcher() && w.getBlockState(p).getBlock() == ModReactors.CORE_CATCHER);
    }

    private static boolean isAuxiliary(Level w, BlockPos p, ReactorTier t) {
        if (t.topAuxiliaryId().isEmpty()) return false;
        Block b = w.getBlockState(p).getBlock();
        return t == ReactorTier.MK2 ? b == ModReactors.STEAM_SEPARATOR : b == ModReactors.PRESSURIZER;
    }

    public boolean isValid() { return valid; }
    public int getLastOutput() { return lastOutput; }

    /** Pousse la vapeur vers les voisins qui acceptent du fluide (turbine). */
    private void pushSteam(Level w) {
        TurbineTile.sendingReactor = getBlockPos();
        try {
            pushSteamInner(w);
        } finally {
            TurbineTile.sendingReactor = null;
        }
    }

    // ---- Port électrique : sortie du RF des turbines alimentées par ce réacteur ---------------------

    private int portRfAcc, lastPortRf;
    private long portRfTick;

    /** RF/t sortis par les ports électriques au dernier tick complet. */
    public int getLastPortRf() {
        Level w = getLevel();
        if (w == null) return 0;
        long now = w.getGameTime();
        if (portRfTick == now) return lastPortRf;      // tick en cours : total du tick précédent
        if (portRfTick == now - 1) return portRfAcc;   // dernier tick complet
        return 0;
    }

    /**
     * RF d'une turbine (ou d'un arbre) vers les ports électriques : rendement d'alternateur du palier, puis poussée
     * vers les voisins des ports qui acceptent un alternateur (ligne HT, sous-station). Renvoie le RF d'entrée consommé.
     */
    public int deliverPower(int rfIn, boolean simulate) {
        Level w = getLevel();
        if (w == null || !valid || rfIn <= 0) return 0;
        double eff = com.newreactors.sim.power.PowerChain.portCoil(tier()).efficiency;
        int budget = com.newreactors.sim.power.PowerChain.alternatorOutput(rfIn, com.newreactors.sim.power.PowerChain.portCoil(tier()));
        int sent = 0;
        for (BlockPos port : ports) {
            if (sent >= budget) break;
            if (!w.isLoaded(port)) continue;
            BlockEntity pt = w.getBlockEntity(port);
            if (!(pt instanceof ReactorPortTile) || ((ReactorPortTile) pt).getKind() != ReactorPortBlock.Kind.POWER) continue;
            for (Direction f : Direction.values()) {
                if (sent >= budget) break;
                BlockPos n = port.relative(f);
                if (!w.isLoaded(n)) continue;
                BlockEntity te = w.getBlockEntity(n);
                if (te == null || te instanceof ReactorTile || te instanceof ReactorPortTile) continue;
                if (!com.newreactors.sim.power.EnergyRoute.canFeed(com.newreactors.sim.power.EnergyRoute.Node.ALTERNATOR,
                        EnergyNodes.classify(te))) continue;
                IEnergyStorage target = Caps.energy(te.getLevel(), te.getBlockPos(), f.getOpposite());
                if (target != null) sent += target.receiveEnergy(budget - sent, simulate);
            }
        }
        if (!simulate && sent > 0) {
            long now = w.getGameTime();
            if (now != portRfTick) {
                lastPortRf = portRfTick == now - 1 ? portRfAcc : 0;
                portRfAcc = 0;
                portRfTick = now;
            }
            portRfAcc += sent;
        }
        return sent >= budget ? rfIn : (int) Math.min(rfIn, Math.ceil(sent / eff));
    }

    private void pushSteamInner(Level w) {
        FluidStack s = steam.getFluid();
        if (s.isEmpty()) return;
        for (Direction f : Direction.values()) {
            if (!faceOk(faceSteam, f)) continue;
            BlockEntity te = w.getBlockEntity(getBlockPos().relative(f));
            if (te == null || te instanceof ReactorTile) continue;
            IFluidHandler h = Caps.fluid(te.getLevel(), te.getBlockPos(), f.getOpposite());
            if (h == null) continue;
            int filled = h.fill(s.copy(), FluidAction.EXECUTE);
            if (filled > 0) steam.drainInternal(filled, true);
            s = steam.getFluid();
            if (s.isEmpty()) return;
        }
    }
    public ItemStackHandler getFuelHandler() { return fuel; }

    /**
     * Actions de la GUI : 0 SCRAM, 1 réarmer, 2 barres −10 %, 3 barres +10 %, 4–6 faces,
     * 7 marche/arrêt, 8 pompe primaire, 9 pompe secondaire, 10 pressuriseur (MK3).
     */
    public void handleButton(int id) {
        switch (id) {
            case 0: thermal.scram(); break;
            case 1: thermal.resetScram(); break;
            case 2: if (!thermal.isScrammed()) thermal.setRodInsertion(thermal.getRodInsertion() - 0.1); break;
            case 3: if (!thermal.isScrammed()) thermal.setRodInsertion(thermal.getRodInsertion() + 0.1); break;
            case 4: case 5: case 6: cycleFace(id - 4); return;
            case 7: running = !running; break;
            case 8: primaryPump = !primaryPump; break;
            case 9: secondaryPump = !secondaryPump; break;
            case 10: if (tier() == ReactorTier.MK3) pressurizerOn = !pressurizerOn; break;
            default: return;
        }
        setChanged();
    }

    // ---- Commandes : marche, pompes, pressuriseur --------------------------
    private boolean running = true;
    private boolean primaryPump = true;
    private boolean secondaryPump = true;
    private boolean pressurizerOn = true;

    public static final int FLAG_RUNNING = 1, FLAG_PRIMARY = 2, FLAG_SECONDARY = 4, FLAG_PRESSURIZER = 8, FLAG_CONTAINED = 16;

    /** Bits FLAG_* pour la synchro GUI. */
    public int getControlFlags() {
        return (running ? FLAG_RUNNING : 0) | (primaryPump ? FLAG_PRIMARY : 0)
                | (secondaryPump ? FLAG_SECONDARY : 0) | (pressurizerOn ? FLAG_PRESSURIZER : 0) | (contained ? FLAG_CONTAINED : 0);
    }

    // ---- Télémétrie (côté serveur, envoyée par ContainerReactor) -----------

    /** Données de l'assemblage actif, null si aucun. */
    public MaterialData getActiveFuelData() {
        int slot = activeSlot();
        return slot < 0 ? null : MaterialNBT.get(fuel.getStackInSlot(slot));
    }

    public double getKEff() {
        MaterialData d = getActiveFuelData();
        if (!valid || d == null) return 0.0;
        return ReactorTelemetry.kEff(true, ReactorPhysics.quality(d), d.getBurnup() / MaterialData.MAX_BURNUP,
                thermal.getRodInsertion(), BoronPoison.factor(boron.getFluidAmount()), running && !thermal.isScrammed());
    }

    public double getThermalMw() { return ReactorTelemetry.thermalMw(lastOutput); }
    public boolean isContained() { return contained; }

    public double getCoreTemperature() { return ReactorTelemetry.coreTemperature(thermal.getHeat()); }
    public double getPressure() { return ReactorTelemetry.pressure(tier(), thermal.getHeat(), pressurizerActive); }

    /** Pressuriseur régulant au dernier tick (allumé et alimenté). */
    private boolean pressurizerActive = true;

    private PressurizerTile pressurizer() {
        BlockEntity te = getLevel() == null ? null : getLevel().getBlockEntity(getBlockPos().above());
        return te instanceof PressurizerTile ? (PressurizerTile) te : null;
    }

    private boolean drawPressurizer(Level w) {
        PressurizerTile pz = pressurizer();
        return pz != null && pz.draw(pressurizerOn);
    }

    private CoreCatcherTile coreCatcher() {
        BlockEntity te = getLevel() == null ? null : getLevel().getBlockEntity(getBlockPos().below());
        return te instanceof CoreCatcherTile ? (CoreCatcherTile) te : null;
    }

    /** Débit de dose de l'inventaire du contrôleur (mSv/h, sans blindage). */
    public double getDoseRate() {
        double sum = 0;
        for (int i = 0; i < fuel.getSlots(); i++) sum += RadiationHandler.itemRate(fuel.getStackInSlot(i));
        return sum;
    }
    public ReactorThermal getThermal() { return thermal; }

    // ---- GUI d'équipement (pressuriseur, séparateur, core catcher), ordre fixé par GuiInfo ----

    @Override
    public int[] guiValues() { return new int[0]; }

    @Override
    public int[] guiValues(com.newreactors.gui.InfoKind kind) {
        double heat = thermal.getHeat();
        int heat10 = (int) Math.round(heat * 10);
        int temp = (int) Math.round(ReactorTelemetry.coreTemperature(heat));
        int t = tier().ordinal(), v = valid ? 1 : 0;
        switch (kind) {
            case PRESSURIZER:
            {
                PressurizerTile pz = pressurizer();
                return new int[] {(int) Math.round(getPressure() * 10), (int) Math.round(ReactorTelemetry.nominalPressure(tier()) * 10),
                        pressurizerOn ? 1 : 0, heat10, temp, t, v, pz == null ? 0 : pz.getEnergy(),
                        com.newreactors.sim.reactor.ReactorAuxRules.PRESSURIZER_BUFFER, pressurizerActive ? 1 : 0};
            }
            case NEBRIUM:
                return new int[] {nebriumIn.getFluidAmount(), nebriumIn.getCapacity(), nebriumOut.getFluidAmount(),
                        nebriumOut.getCapacity(), (int) Math.round(lastBoost * 100), t, v, heat10,
                        running && lastOutput > 0 ? 1 : 0};
            case SEPARATOR:
                return new int[] {steam.getFluidAmount(), steam.getCapacity(), SteamCycle.steamForRf(lastOutput), lastOutput, heat10, t, v};
            default:
                return new int[0];
        }
    }

    // ---- Config de faces : -1 = toutes, sinon Direction.ordinal() ----------
    private int faceCoolant = -1;
    private int faceBoron = Direction.UP.ordinal();
    private int faceSteam = -1;

    public int getFaceCoolant() { return faceCoolant; }
    public int getFaceBoron() { return faceBoron; }
    public int getFaceSteam() { return faceSteam; }
    public int getBoronMb() { return boron.getFluidAmount(); }
    public int getBoronCapacity() { return boron.getCapacity(); }
    public int getCoolantMb() { return coolant.getFluidAmount(); }
    /** Capacité selon le palier (même valeur côté client et serveur). */
    public int getCoolantCapacity() { return ReactorThermal.coolantCapacity(tier().maxRf); }
    public int getSteamMb() { return steam.getFluidAmount(); }
    public int getSteamCapacity() { return tier().maxRf / 2 + 1; }

    /** 0 eau, 1 bore, 2 vapeur. Cycle : toutes → bas → haut → N → S → O → E → toutes. */
    public void cycleFace(int which) {
        switch (which) {
            case 0: faceCoolant = nextFace(faceCoolant); break;
            case 1: faceBoron = nextFace(faceBoron); break;
            case 2: faceSteam = nextFace(faceSteam); break;
            default: return;
        }
        setChanged();
    }

    private static int nextFace(int f) { return (f + 2) % 7 - 1; }

    private static boolean faceOk(int cfg, Direction f) {
        return cfg < 0 || f == null || f.ordinal() == cfg;
    }

    private boolean acceptsCoolant(Direction side) { return faceOk(faceCoolant, side); }
    private boolean acceptsBoron(Direction side) { return tier() == ReactorTier.MK3 && faceOk(faceBoron, side); }
    public int getInteriorVolume() { return interiorVolume; }

    // ---- Capabilities -----------------------------------------------------

    @Override
    public IItemHandler itemCap(@Nullable Direction side) { return fuel; }

    @Override
    public IFluidHandler fluidCap(@Nullable Direction side) {
        return side == null ? anySideHandler : sideHandlers[side.ordinal()];
    }

    /**
     * Entrée par face : eau déminéralisée (faceCoolant) et acide borique MK3 (faceBoron).
     * Pas d'extraction. Accepte seulement les tanks autorisés sur la face.
     */
    private final class SideFluidHandler extends BaseFluidHandler {
        private final Direction side; // null = pas de restriction

        SideFluidHandler(Direction side) { this.side = side; }

        @Override
        protected NRTank[] tanks() {
            List<NRTank> list = new ArrayList<>();
            if (acceptsCoolant(side)) list.add(coolant);
            if (acceptsBoron(side)) list.add(boron);
            return list.toArray(new NRTank[0]);
        }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            if (resource == null) return 0;
            if (resource.getFluid() == ModFluids.DEMINERALIZED_WATER && acceptsCoolant(side)) return coolant.fill(resource, doFill);
            if (resource.getFluid() == ModFluids.BORIC_ACID && acceptsBoron(side)) return boron.fill(resource, doFill);
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, boolean doDrain) { return null; }

        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) { return null; }
    }

    private final SideFluidHandler anySideHandler = new SideFluidHandler(null);
    private final SideFluidHandler[] sideHandlers = new SideFluidHandler[] {
            new SideFluidHandler(Direction.DOWN), new SideFluidHandler(Direction.UP),
            new SideFluidHandler(Direction.NORTH), new SideFluidHandler(Direction.SOUTH),
            new SideFluidHandler(Direction.WEST), new SideFluidHandler(Direction.EAST)
    };

    // ---- Persistance (les assemblages sont dans l'inventaire) --------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.put("fuel", fuel.serializeNBT(reg));
        tag.put("coolant", coolant.writeToNBT(reg, new CompoundTag()));
        tag.putLong("coolantRest", coolantRemainder);
        tag.put("steam", steam.writeToNBT(reg, new CompoundTag()));
        tag.put("boron", boron.writeToNBT(reg, new CompoundTag()));
        tag.put("nebriumIn", nebriumIn.writeToNBT(reg, new CompoundTag()));
        tag.put("nebriumOut", nebriumOut.writeToNBT(reg, new CompoundTag()));
        tag.putBoolean("contained", contained);
        tag.putInt("faceCoolant", faceCoolant);
        tag.putInt("faceBoron", faceBoron);
        tag.putInt("faceSteam", faceSteam);
        tag.putBoolean("running", running);
        tag.putBoolean("primaryPump", primaryPump);
        tag.putBoolean("secondaryPump", secondaryPump);
        tag.putBoolean("pressurizer", pressurizerOn);
        tag.putDouble("heat", thermal.getHeat());
        tag.putDouble("rods", thermal.getRodInsertion());
        tag.putBoolean("scram", thermal.isScrammed());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        fuel.deserializeNBT(reg, tag.getCompound("fuel"));
        coolant.readFromNBT(reg, tag.getCompound("coolant"));
        coolantRemainder = tag.getLong("coolantRest");
        steam.readFromNBT(reg, tag.getCompound("steam"));
        boron.readFromNBT(reg, tag.getCompound("boron"));
        nebriumIn.readFromNBT(reg, tag.getCompound("nebriumIn"));
        nebriumOut.readFromNBT(reg, tag.getCompound("nebriumOut"));
        contained = tag.getBoolean("contained");
        if (tag.contains("faceCoolant")) faceCoolant = tag.getInt("faceCoolant");
        if (tag.contains("faceBoron")) faceBoron = tag.getInt("faceBoron");
        if (tag.contains("faceSteam")) faceSteam = tag.getInt("faceSteam");
        // anciens mondes : clés absentes → tout en marche
        running = !tag.contains("running") || tag.getBoolean("running");
        primaryPump = !tag.contains("primaryPump") || tag.getBoolean("primaryPump");
        secondaryPump = !tag.contains("secondaryPump") || tag.getBoolean("secondaryPump");
        pressurizerOn = !tag.contains("pressurizer") || tag.getBoolean("pressurizer");
        thermal.setHeat(tag.getDouble("heat"));
        thermal.setRodInsertion(tag.getDouble("rods"));
        if (tag.getBoolean("scram")) thermal.scram();
    }
}
