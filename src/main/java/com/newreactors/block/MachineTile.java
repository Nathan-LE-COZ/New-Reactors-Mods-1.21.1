package com.newreactors.block;

import com.newreactors.core.*;
import com.newreactors.init.*;
import com.newreactors.material.MaterialNBT;
import com.newreactors.sim.chem.*;
import com.newreactors.sim.fluid.*;
import com.newreactors.sim.power.*;
import com.newreactors.sim.reactor.*;
import com.newreactors.sim.rad.*;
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
import com.newreactors.sim.chem.Tier;
import net.minecraft.world.item.Item;

/**
 * Logique d'une machine de conversion. Entrées/sorties via capabilities items/fluides (pipes, hoppers),
 * énergie via capability Forge (FE = RF).
 * Slots items : 0 = entrée ; 1..3 = sorties (PUREX utilise les trois).
 * Réservoirs : tankIn = entrée ; tankOut = produit ; tankTails = queues (centrifugeuse) ou 2e entrée (mélangeur).
 */
public class MachineTile extends NRTile {

    public MachineTile(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MACHINE, pos, state);
    }


    private static final int TANK_CAPACITY = 10000;
    private static final int ENERGY_CAPACITY_TICKS = 200; // buffer = 200 ticks de consommation

    private final ItemStackHandler items = new ItemStackHandler(4) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final NRTank tankIn = new NRTank(TANK_CAPACITY);
    private final NRTank tankOut = new NRTank(TANK_CAPACITY);
    private final NRTank tankTails = new NRTank(TANK_CAPACITY);
    /** Capacité initiale au maximum (MK3) ; ajustée au palier réel au premier tick. */
    private final MachineEnergy energy = new MachineEnergy(Tier.MK3.rfPerTick * ENERGY_CAPACITY_TICKS, Tier.MK3.rfPerTick * 2);
    private boolean energyConfigured;
    private double progress;

    // ---- Accès pour la GUI et les tests ------------------------------------

    public ItemStackHandler getItemHandler() { return items; }
    public double getProgressFraction() {
        MachineBlock mb = block();
        return mb == null ? 0 : Math.min(1.0, progress / mb.getMachineType().baseTicks);
    }
    public MachineType getMachineType() {
        MachineBlock mb = block();
        return mb == null ? MachineType.CRUSHER : mb.getMachineType();
    }
    public int getEnergyStored() { return energy.getEnergyStored(); }
    public int getEnergyCapacity() { return energy.getMaxEnergyStored(); }
    public int getTankInAmount() { return tankIn.getFluidAmount(); }
    public int getTankOutAmount() { return tankOut.getFluidAmount(); }
    public int getTankTailsAmount() { return tankTails.getFluidAmount(); }
    public int getTankCapacity() { return TANK_CAPACITY; }

    // ---- État pour la GUI (recalculé à chaque tick, non sauvegardé) ----------
    private MachineStatus status = MachineStatus.OFF;
    /** Ticks restants d'affichage « allumé » : lisse les coupures d'énergie d'un tick. */
    private int litTicks;
    private static final int LIT_HOLD = 20;
    private int remainingTicks = -1;

    public MachineStatus getStatus() { return status; }
    /** Ticks restants du cycle en cours, -1 si aucun cycle. */
    public int getRemainingTicks() { return remainingTicks; }
    public Tier getTier() {
        MachineBlock mb = block();
        return mb == null ? Tier.MK1 : mb.getTier();
    }

    /** Id Forge du fluide du réservoir (0 entrée, 1 sortie, 2 queues/entrée B), -1 si vide. */
    public int getTankFluidId(int tank) {
        NRTank t = tank == 0 ? tankIn : tank == 1 ? tankOut : tankTails;
        return NRFluids.id(t.getFluid());
    }

    private boolean hasInput() {
        return !items.getStackInSlot(0).isEmpty() || tankIn.getFluidAmount() > 0 || tankTails.getFluidAmount() > 0;
    }

    /** Vrai si une sortie ne peut plus rien recevoir (slot plein ou réservoir plein). */
    private boolean outputFull() {
        for (int i = 1; i < items.getSlots(); i++) {
            ItemStack s = items.getStackInSlot(i);
            if (!s.isEmpty() && s.getCount() >= s.getMaxStackSize()) return true;
        }
        return tankOut.getFluidAmount() >= TANK_CAPACITY || tankTails.getFluidAmount() >= TANK_CAPACITY;
    }

    // ---- Config de faces : -1 = toutes, sinon Direction.ordinal() ----------
    private int faceIn = -1;   // entrée : fluides + insertion d'items (slot 0)
    private int faceOut = -1;  // sortie : extraction de fluides + items (slots 1..3)

    public int getFaceIn() { return faceIn; }
    public int getFaceOut() { return faceOut; }

    /** 0 entrée, 1 sortie. Cycle : toutes → bas → haut → N → S → O → E → toutes. */
    public void cycleFace(int which) {
        if (which == 0) faceIn = nextFace(faceIn);
        else if (which == 1) faceOut = nextFace(faceOut);
        else return;
        setChanged();
    }

    /** Actions GUI : 0 face d'entrée, 1 face de sortie. */
    public void handleButton(int id) {
        cycleFace(id);
    }

    private static int nextFace(int f) { return (f + 2) % 7 - 1; }

    private static boolean faceOk(int cfg, Direction f) {
        return cfg < 0 || f == null || f.ordinal() == cfg;
    }

    // ---- Accès au bloc ----------------------------------------------------

    private MachineBlock block() {
        return getBlockState().getBlock() instanceof MachineBlock b ? b : null;
    }

    /** Contenu à lâcher quand la machine est cassée (les fluides sont perdus). */
    public void dropContents(Level w, BlockPos p) {
        for (int i = 0; i < items.getSlots(); i++) {
            ItemStack s = items.getStackInSlot(i);
            if (!s.isEmpty()) {
                Containers.dropItemStack(w, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, s);
                items.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    // ---- Tick -------------------------------------------------------------

    @Override
    public void tick() {
        if (getLevel() == null || getLevel().isClientSide) return;
        MachineBlock mb = block();
        if (mb == null) return;
        MachineType type = mb.getMachineType();
        Tier tier = mb.getTier();

        if (!energyConfigured) {
            energy.configure(tier.rfPerTick * ENERGY_CAPACITY_TICKS, tier.rfPerTick * 2);
            energyConfigured = true;
        }
        if (litTicks > 0) litTicks--;
        MachineBlock.setActive(getLevel(), getBlockPos(), litTicks > 0);
        if (type == MachineType.DISTILLER) pullWaterSources(getLevel());
        pushFluids(getLevel(), type);
        if (!canRun(type, tier)) {
            status = MachineStatus.of(hasInput(), false, false, outputFull());
            remainingTicks = -1;
            if (progress != 0) {
                progress = 0;
                setChanged();
            }
            return;
        }
        remainingTicks = (int) Math.ceil(Math.max(0, type.baseTicks - progress) / tier.speed);
        if (!energy.consume(tier.rfPerTick)) {
            status = MachineStatus.WAITING; // en attente d'énergie
            return;
        }
        status = MachineStatus.ACTIVE;
        litTicks = LIT_HOLD;
        if (type == MachineType.CRUSHER && (getLevel().getGameTime() + getBlockPos().hashCode()) % 30 == 0) {
            getLevel().playSound(null, getBlockPos(), ModSounds.CRUSHER_RUN,
                    SoundSource.BLOCKS, 0.6f, 0.9f + 0.1f * tier.ordinal());
        }
        progress += tier.speed;
        if (progress >= type.baseTicks) {
            progress = 0;
            finish(type, tier);
        }
        setChanged();
    }

    // ---- Fluides automatiques ---------------------------------------------

    /** mB/tick poussés au maximum vers les voisins (tuyaux, ports réacteur, machines). */
    public static final int PUSH_PER_TICK = 200;
    /** mB/tick d'eau pris par source d'eau vanilla collée au distillateur (pompe intégrée, source non consommée). */
    public static final int WATER_PER_SOURCE = 50;
    /** Vrai pendant pushFluids : empêche le fluide de revenir dans cette machine par un tuyau. */
    private boolean pushing;

    /** Pousse le produit (tankOut, + queues de la centrifugeuse) vers les voisins des faces de sortie. */
    private void pushFluids(Level w, MachineType type) {
        if (tankOut.getFluidAmount() <= 0
                && !(type == MachineType.CENTRIFUGE && tankTails.getFluidAmount() > 0)) return;
        pushing = true;
        try {
            int budget = PUSH_PER_TICK;
            for (Direction f : Direction.values()) {
                if (budget <= 0) break;
                if (!faceOk(faceOut, f)) continue;
                IFluidHandler h = Caps.fluid(w, getBlockPos().relative(f), f.getOpposite());
                if (h == null) continue;
                budget -= pushTank(tankOut, h, budget);
                if (type == MachineType.CENTRIFUGE && budget > 0) budget -= pushTank(tankTails, h, budget);
            }
        } finally {
            pushing = false;
        }
    }

    private int pushTank(NRTank tank, IFluidHandler h, int max) {
        FluidStack fs = tank.getFluid();
        if (fs.isEmpty()) return 0;
        FluidStack offer = fs.copyWithAmount(Math.min(fs.getAmount(), max));
        int n = h.fill(offer, FluidAction.EXECUTE);
        if (n > 0) {
            tank.drainInternal(n, true);
            setChanged();
        }
        return n;
    }

    /** Distillateur : aspire l'eau des sources vanilla collées sur ses faces d'entrée. */
    private void pullWaterSources(Level w) {
        int room = tankIn.getCapacity() - tankIn.getFluidAmount();
        if (room <= 0) return;
        FluidStack cur = tankIn.getFluid();
        if (!cur.isEmpty() && cur.getFluid() != Fluids.WATER) return;
        int got = 0;
        for (Direction f : Direction.values()) {
            if (!faceOk(faceIn, f)) continue;
            if (w.getFluidState(getBlockPos().relative(f)).isSourceOfType(Fluids.WATER)) {
                got += WATER_PER_SOURCE;
            }
        }
        if (got > 0) {
            tankIn.fill(new FluidStack(Fluids.WATER, Math.min(room, got)), true);
            setChanged();
        }
    }

    // ---- Produits (calculés à l'identique dans canRun et finish) ---------

    private ItemStack crusherOut(Tier tier) {
        if (isStack(items.getStackInSlot(0), ModItems.RAW_NEBRIUM)) {
            return new ItemStack(ModItems.NEBRIUM_DUST, ChemEngine.outputCount(NebriumChain.DUST_PER_RAW, tier));
        }
        ItemStack out = new ItemStack(ModItems.CRUSHED_URANINITE, ChemEngine.outputCount(2, tier));
        MaterialNBT.set(out, ChemEngine.applyTier(MaterialNBT.get(items.getStackInSlot(0)), tier));
        return out;
    }

    private ItemStack leacherOut(Tier tier) {
        ItemStack out = new ItemStack(ModItems.YELLOWCAKE, ChemEngine.outputCount(1, tier));
        MaterialNBT.set(out, ChemEngine.applyTier(MaterialNBT.get(items.getStackInSlot(0)), tier));
        return out;
    }

    /** Reconversion : UF6 enrichi -> poudre UO2 (données matière conservées), UF6 appauvri -> lingot d'U appauvri. */
    private ItemStack reconversionOut(Tier tier) {
        FluidStack in = tankIn.getFluid();
        if (in.isEmpty()) return ItemStack.EMPTY;
        if (in.getFluid() == ModFluids.UF6_ENRICHED) {
            ItemStack powder = new ItemStack(ModItems.UO2_POWDER, ChemEngine.outputCount(1, tier));
            MaterialNBT.set(powder, MaterialNBT.get(in));
            return powder;
        }
        if (in.getFluid() == ModFluids.UF6_DEPLETED) {
            return new ItemStack(ModItems.DEPLETED_URANIUM_INGOT, ChemEngine.outputCount(1, tier));
        }
        return ItemStack.EMPTY;
    }

    private FluidStack converterOut(Tier tier) {
        return fluid(ModFluids.UF6_NATURAL, ChemEngine.outputCount(ChemEngine.UF6_PER_YELLOWCAKE_MB, tier),
                ChemEngine.applyTier(MaterialNBT.get(items.getStackInSlot(0)), tier));
    }

    private ItemStack poolOut() {
        ItemStack cooled = new ItemStack(ModItems.SPENT_FUEL_COOLED);
        MaterialNBT.set(cooled, MaterialNBT.get(items.getStackInSlot(0)));
        return cooled;
    }

    private ItemStack purexPu(Tier tier) {
        ItemStack pu = new ItemStack(ModItems.PU239_OXIDE_POWDER, ChemEngine.purexSplit(tier)[1]);
        MaterialNBT.set(pu, MaterialNBT.get(items.getStackInSlot(0)));
        return pu;
    }

    /** Frittage : poudre UO2 -> pastilles UO2 ; MOX : poudre PuO2 + UF6 appauvri -> pastilles MOX. */
    private ItemStack sinterOut(Tier tier, boolean mox) {
        MaterialData feed = mox
                ? MaterialNBT.get(tankIn.getFluid())
                : MaterialNBT.get(items.getStackInSlot(0));
        ItemStack pellets = new ItemStack(mox ? ModItems.MOX_PELLET : ModItems.UO2_PELLET,
                ChemEngine.outputCount(ChemEngine.PELLETS_PER_SINTER_BATCH, tier));
        MaterialNBT.set(pellets, mox ? ChemEngine.moxPelletProduct(feed, tier) : ChemEngine.pelletProduct(feed, tier));
        return pellets;
    }

    private FluidStack foundryOut(Tier tier) {
        return new FluidStack(ModFluids.MOLTEN_NEBRIUM, NebriumChain.moltenMb(tier));
    }

    private FluidStack centrifugeProduct(Tier tier) {
        MaterialData feed = MaterialNBT.get(tankIn.getFluid());
        return fluid(ModFluids.UF6_ENRICHED, centrifugeProductMb(tier), ChemEngine.enrichedProduct(feed, tier));
    }

    private FluidStack centrifugeTails(Tier tier) {
        MaterialData feed = MaterialNBT.get(tankIn.getFluid());
        return fluid(ModFluids.UF6_DEPLETED, centrifugeTailsMb(tier), ChemEngine.tailsProduct(feed, tier));
    }

    // ---- Conditions de marche --------------------------------------------

    private boolean canRun(MachineType type, Tier tier) {
        switch (type) {
            case CRUSHER:
                return (items.getStackInSlot(0).is(CRUSHABLE_URANIUM)
                        || isStack(items.getStackInSlot(0), ModItems.RAW_NEBRIUM))
                        && canInsertSlot(1, crusherOut(tier));
            case FOUNDRY: {
                if (!isStack(items.getStackInSlot(0), ModItems.NEBRIUM_DUST)) return false;
                FluidStack out = foundryOut(tier);
                return mergeFill(tankOut, out, false) == out.getAmount();
            }
            case LEACHER:
                return isStack(items.getStackInSlot(0), ModItems.CRUSHED_URANINITE)
                        && hasFluid(tankIn, ModFluids.SULFURIC_ACID, ChemEngine.ACID_PER_CRUSHED_MB)
                        && canInsertSlot(1, leacherOut(tier));
            case CONVERTER: {
                if (isStack(items.getStackInSlot(0), ModItems.YELLOWCAKE)
                        && hasFluid(tankIn, ModFluids.HYDROFLUORIC_ACID, ChemEngine.HF_PER_YELLOWCAKE_MB)) {
                    FluidStack out = converterOut(tier);
                    return mergeFill(tankOut, out, false) == out.getAmount(); // conversion yellowcake -> UF6
                }
                return tankIn.getFluidAmount() >= ChemEngine.UF6_PER_RECONVERSION_MB
                        && !reconversionOut(tier).isEmpty() && canInsertSlot(1, reconversionOut(tier)); // reconversion
            }
            case DISTILLER:
            case MIXER:
                return currentMix(type, tier) != null;
            case COOLING_POOL:
                return isStack(items.getStackInSlot(0), ModItems.SPENT_FUEL_HOT)
                        && canInsertSlot(1, poolOut());
            case PUREX: {
                int[] r = ChemEngine.purexSplit(tier);
                return isStack(items.getStackInSlot(0), ModItems.SPENT_FUEL_COOLED)
                        && hasFluid(tankIn, ModFluids.TBP_SOLVENT, ChemEngine.TBP_PER_PUREX_MB)
                        && canInsertSlot(1, new ItemStack(ModItems.REPROCESSED_URANIUM_INGOT, r[0]))
                        && canInsertSlot(2, purexPu(tier))
                        && canInsertSlot(3, new ItemStack(ModItems.VITRIFIED_WASTE, r[2]));
            }
            case SINTER:
                if (isStack(items.getStackInSlot(0), ModItems.UO2_POWDER)) {
                    return canInsertSlot(1, sinterOut(tier, false));
                }
                return hasFluid(tankIn, ModFluids.UF6_DEPLETED, ChemEngine.UF6_PER_SINTER_BATCH_MB)
                        && isStack(items.getStackInSlot(0), ModItems.PU239_OXIDE_POWDER)
                        && canInsertSlot(1, sinterOut(tier, true));
            case CENTRIFUGE: {
                if (hasFluid(tankIn, ModFluids.MOLTEN_NEBRIUM, NebriumChain.CENTRIFUGE_BATCH_MB)) {
                    if (!NebriumChain.canEnrich(tier)) return false; // MK3 uniquement
                    FluidStack p = new FluidStack(ModFluids.ENRICHED_NEBRIUM, NebriumChain.enrichedMb(tier));
                    FluidStack t = new FluidStack(ModFluids.DEPLETED_NEBRIUM, NebriumChain.depletedMb(tier));
                    return mergeFill(tankOut, p, false) == p.getAmount() && mergeFill(tankTails, t, false) == t.getAmount();
                }
                if (!hasFluid(tankIn, ModFluids.UF6_NATURAL, ChemEngine.CENTRIFUGE_BATCH_MB)) return false;
                FluidStack p = centrifugeProduct(tier);
                FluidStack t = centrifugeTails(tier);
                return mergeFill(tankOut, p, false) == p.getAmount() && mergeFill(tankTails, t, false) == t.getAmount();
            }
            default:
                return false;
        }
    }

    private void finish(MachineType type, Tier tier) {
        switch (type) {
            case CRUSHER: {
                ItemStack out = crusherOut(tier);
                items.extractItem(0, 1, false);
                items.insertItem(1, out, false);
                break;
            }
            case LEACHER: {
                ItemStack out = leacherOut(tier);
                items.extractItem(0, 1, false);
                tankIn.drainInternal(ChemEngine.ACID_PER_CRUSHED_MB, true);
                items.insertItem(1, out, false);
                break;
            }
            case CONVERTER: {
                if (isStack(items.getStackInSlot(0), ModItems.YELLOWCAKE)
                        && hasFluid(tankIn, ModFluids.HYDROFLUORIC_ACID, ChemEngine.HF_PER_YELLOWCAKE_MB)) {
                    FluidStack out = converterOut(tier);
                    items.extractItem(0, 1, false);
                    tankIn.drainInternal(ChemEngine.HF_PER_YELLOWCAKE_MB, true);
                    mergeFill(tankOut, out, true);
                } else {
                    ItemStack out = reconversionOut(tier);
                    tankIn.drainInternal(ChemEngine.UF6_PER_RECONVERSION_MB, true);
                    if (!out.isEmpty()) items.insertItem(1, out, false);
                }
                break;
            }
            case DISTILLER:
            case MIXER: {
                MixRecipe r = currentMix(type, tier);
                if (r == null) break;
                tankIn.drainInternal(r.mbA, true);
                if (r.fluidB != null) tankTails.drainInternal(r.mbB, true);
                if (r.itemIn != null) items.extractItem(0, 1, false);
                tankOut.fillInternal(new FluidStack(NRFluids.byName(r.fluidOut), mixOutput(r, tier)), true);
                break;
            }
            case COOLING_POOL: {
                ItemStack cooled = poolOut();
                items.extractItem(0, 1, false);
                items.insertItem(1, cooled, false);
                break;
            }
            case PUREX: {
                int[] r = ChemEngine.purexSplit(tier);
                ItemStack pu = purexPu(tier);
                items.extractItem(0, 1, false);
                tankIn.drainInternal(ChemEngine.TBP_PER_PUREX_MB, true);
                items.insertItem(1, new ItemStack(ModItems.REPROCESSED_URANIUM_INGOT, r[0]), false);
                items.insertItem(2, pu, false);
                items.insertItem(3, new ItemStack(ModItems.VITRIFIED_WASTE, r[2]), false);
                break;
            }
            case SINTER: {
                boolean mox = !isStack(items.getStackInSlot(0), ModItems.UO2_POWDER);
                ItemStack pellets = sinterOut(tier, mox);
                items.extractItem(0, 1, false); // 1 poudre UO2, ou 1 poudre PuO2 pour le MOX
                if (mox) tankIn.drainInternal(ChemEngine.UF6_PER_SINTER_BATCH_MB, true);
                items.insertItem(1, pellets, false);
                break;
            }
            case FOUNDRY: {
                FluidStack out = foundryOut(tier);
                items.extractItem(0, 1, false);
                mergeFill(tankOut, out, true);
                break;
            }
            case CENTRIFUGE: {
                if (hasFluid(tankIn, ModFluids.MOLTEN_NEBRIUM, NebriumChain.CENTRIFUGE_BATCH_MB)) {
                    tankIn.drainInternal(NebriumChain.CENTRIFUGE_BATCH_MB, true);
                    mergeFill(tankOut, new FluidStack(ModFluids.ENRICHED_NEBRIUM, NebriumChain.enrichedMb(tier)), true);
                    mergeFill(tankTails, new FluidStack(ModFluids.DEPLETED_NEBRIUM, NebriumChain.depletedMb(tier)), true);
                    break;
                }
                FluidStack p = centrifugeProduct(tier);
                FluidStack t = centrifugeTails(tier);
                tankIn.drainInternal(ChemEngine.CENTRIFUGE_BATCH_MB, true);
                mergeFill(tankOut, p, true);
                mergeFill(tankTails, t, true);
                break;
            }
            default:
                break;
        }
    }

    // ---- Recettes chimiques (distillateur, mélangeur) ------------------------

    /** Quantité produite : mbOut × rendement du palier. */
    private static int mixOutput(MixRecipe r, Tier tier) {
        return (int) Math.round(r.mbOut * ChemEngine.yieldFactor(tier));
    }

    /**
     * Première recette exécutable : item d'entrée présent (si requis), fluide A dans tankIn,
     * fluide B dans tankTails (mélangeur), place dans tankOut.
     */
    private MixRecipe currentMix(MachineType type, Tier tier) {
        for (MixRecipe r : MixRecipe.forMachine(type)) {
            if (r.itemIn != null && !isItemNamed(items.getStackInSlot(0), r.itemIn)) continue;
            if (!hasFluidNamed(tankIn, r.fluidA, r.mbA)) continue;
            if (r.fluidB != null && !hasFluidNamed(tankTails, r.fluidB, r.mbB)) continue;
            if (!canFillFluid(tankOut, r.fluidOut, mixOutput(r, tier))) continue;
            return r;
        }
        return null;
    }

    private static boolean isItemNamed(ItemStack stack, String name) {
        return !stack.isEmpty() && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals(name);
    }

    private static boolean hasFluidNamed(NRTank tank, String name, int amount) {
        FluidStack s = tank.getFluid();
        return !s.isEmpty() && NRFluids.name(s).equals(name) && s.getAmount() >= amount;
    }

    private static boolean canFillFluid(NRTank tank, String name, int amount) {
        FluidStack s = tank.getFluid();
        if (!s.isEmpty() && !NRFluids.name(s).equals(name)) return false;
        return tank.getCapacity() - tank.getFluidAmount() >= amount;
    }

    // ---- Fluides acceptés en entrée ------------------------------------------

    /** Fluides que tankIn accepte selon le type de machine (évite de bloquer la machine avec un fluide inutile). */
    private static boolean acceptsIn(MachineType type, Fluid f) {
        String n = NRFluids.name(f);
        switch (type) {
            case LEACHER: return f == ModFluids.SULFURIC_ACID;
            case CONVERTER: return f == ModFluids.HYDROFLUORIC_ACID || f == ModFluids.UF6_ENRICHED || f == ModFluids.UF6_DEPLETED;
            case CENTRIFUGE: return f == ModFluids.UF6_NATURAL || f == ModFluids.MOLTEN_NEBRIUM;
            case SINTER: return f == ModFluids.UF6_DEPLETED; // MOX uniquement ; l'UO2 arrive en poudre
            case PUREX: return f == ModFluids.TBP_SOLVENT;
            case DISTILLER:
            case MIXER:
                for (MixRecipe r : MixRecipe.forMachine(type)) if (r.fluidA.equals(n)) return true;
                return false;
            default: return false; // concasseur, piscine : pas de fluide
        }
    }

    /** Second fluide du mélangeur (stocké dans tankTails). */
    private static boolean acceptsSecond(MachineType type, Fluid f) {
        if (type != MachineType.MIXER) return false;
        for (MixRecipe r : MixRecipe.forMachine(type)) if (NRFluids.name(f).equals(r.fluidB)) return true;
        return false;
    }

    /**
     * Remplit un réservoir en mélangeant les lots du même fluide : les données matière (NBT) sont moyennées
     * au lieu de refuser le remplissage (NRTank refuse deux FluidStack de tags différents).
     */
    private static int mergeFill(NRTank tank, FluidStack res, boolean doFill) {
        if (res == null || res.isEmpty()) return 0;
        FluidStack cur = tank.getFluid();
        if (cur.isEmpty() || FluidStack.isSameFluidSameComponents(cur, res)) return tank.fill(res, doFill);
        if (cur.getFluid() != res.getFluid()) return 0;
        int n = Math.min(res.getAmount(), tank.getCapacity() - cur.getAmount());
        if (n <= 0) return 0;
        if (doFill) {
            MaterialData mixed = MaterialData.mix(MaterialNBT.get(cur), cur.getAmount(), MaterialNBT.get(res), n);
            tank.setFluid(fluid(cur.getFluid(), cur.getAmount() + n, mixed));
        }
        return n;
    }

    // ---- Helpers ----------------------------------------------------------

    private static int centrifugeProductMb(Tier tier) {
        return ChemEngine.centrifuge(tier, ChemEngine.CENTRIFUGE_BATCH_MB)[0];
    }

    private static int centrifugeTailsMb(Tier tier) {
        return ChemEngine.centrifuge(tier, ChemEngine.CENTRIFUGE_BATCH_MB)[1];
    }

    private static boolean hasFluid(NRTank tank, Fluid fluid, int amount) {
        FluidStack s = tank.getFluid();
        return !s.isEmpty() && s.getFluid() == fluid && s.getAmount() >= amount;
    }

    /** Entrée uranium du broyeur : uraninite du mod + c:raw_materials/uraninite et c:raw_materials/uranium. */
    public static final net.minecraft.tags.TagKey<Item> CRUSHABLE_URANIUM =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, Registration.rl("crushable_uranium"));

    private static boolean isStack(ItemStack in, Item item) {
        return !in.isEmpty() && in.getItem() == item;
    }

    private boolean canInsertSlot(int slot, ItemStack stack) {
        ItemStack rest = items.insertItem(slot, stack, true);
        return rest.isEmpty();
    }

    private static FluidStack fluid(Fluid fluid, int amount, MaterialData data) {
        FluidStack fs = new FluidStack(fluid, amount);
        MaterialNBT.set(fs, data);
        return fs;
    }

    // ---- Capabilities -----------------------------------------------------

    @Override
    public IEnergyStorage energyCap(@Nullable Direction side) { return energy; }

    @Override
    public IItemHandler itemCap(@Nullable Direction facing) { return (facing == null ? anySide : sides[facing.ordinal()]); }

    @Override
    public IFluidHandler fluidCap(@Nullable Direction facing) { return (facing == null ? anySide : sides[facing.ordinal()]); }

    /**
     * Vue par face (pipes/hoppers/fluides). Items : insertion slot 0 si faceIn, extraction slots 1..3 si faceOut.
     * Fluides : entrée si faceIn (tankIn, ou tankTails pour le 2e fluide du mélangeur), sortie si faceOut
     * (tankOut puis tankTails pour la centrifugeuse).
     */
    private final class SideHandler extends BaseFluidHandler implements IItemHandler {
        private final Direction side; // null = pas de restriction

        SideHandler(Direction side) { this.side = side; }

        @Override
        public int getSlots() { return items.getSlots(); }

        @Override
        public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == 0 && faceOk(faceIn, side) ? items.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot != 0 && faceOk(faceOut, side) ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }

        @Override public boolean isItemValid(int slot, ItemStack stack) { return slot == 0; }

        @Override
        protected NRTank[] tanks() { return new NRTank[] {tankIn, tankOut, tankTails}; }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            if (pushing || resource == null || resource.isEmpty() || !faceOk(faceIn, side)) return 0;
            MachineType type = getMachineType();
            int n = 0;
            if (acceptsIn(type, resource.getFluid())) n = mergeFill(tankIn, resource, doFill);
            if (n == 0 && acceptsSecond(type, resource.getFluid())) n = mergeFill(tankTails, resource, doFill);
            if (n > 0 && doFill) setChanged();
            return n;
        }

        @Override
        public FluidStack drain(FluidStack resource, boolean doDrain) {
            if (!faceOk(faceOut, side)) return FluidStack.EMPTY;
            FluidStack d = tankOut.drain(resource, doDrain);
            if (d.isEmpty() && getMachineType() == MachineType.CENTRIFUGE) {
                d = tankTails.drain(resource, doDrain);
            }
            if (!d.isEmpty() && doDrain) setChanged();
            return d;
        }

        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) {
            if (!faceOk(faceOut, side)) return FluidStack.EMPTY;
            FluidStack d = tankOut.drain(maxDrain, doDrain);
            if (d.isEmpty() && getMachineType() == MachineType.CENTRIFUGE) {
                d = tankTails.drain(maxDrain, doDrain);
            }
            if (!d.isEmpty() && doDrain) setChanged();
            return d;
        }
    }

    private final SideHandler anySide = new SideHandler(null);
    private final SideHandler[] sides = new SideHandler[] {
            new SideHandler(Direction.DOWN), new SideHandler(Direction.UP),
            new SideHandler(Direction.NORTH), new SideHandler(Direction.SOUTH),
            new SideHandler(Direction.WEST), new SideHandler(Direction.EAST)
    };

    // ---- Persistance ------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.put("items", items.serializeNBT(reg));
        tag.put("tankIn", tankIn.writeToNBT(reg, new CompoundTag()));
        tag.put("tankOut", tankOut.writeToNBT(reg, new CompoundTag()));
        tag.put("tankTails", tankTails.writeToNBT(reg, new CompoundTag()));
        tag.putInt("faceIn", faceIn);
        tag.putInt("faceOut", faceOut);
        tag.putInt("energy", energy.getEnergyStored());
        tag.putDouble("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        items.deserializeNBT(reg, tag.getCompound("items"));
        tankIn.readFromNBT(reg, tag.getCompound("tankIn"));
        tankOut.readFromNBT(reg, tag.getCompound("tankOut"));
        tankTails.readFromNBT(reg, tag.getCompound("tankTails"));
        if (tag.contains("faceIn")) faceIn = tag.getInt("faceIn");
        if (tag.contains("faceOut")) faceOut = tag.getInt("faceOut");
        energy.setStored(tag.getInt("energy"));
        progress = tag.getDouble("progress");
    }
}
