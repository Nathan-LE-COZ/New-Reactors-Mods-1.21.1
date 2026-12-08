package com.newreactors.rad;

import com.newreactors.init.ModItems;
import com.newreactors.init.ModSounds;
import com.newreactors.material.MaterialNBT;
import com.newreactors.sim.material.MaterialData;
import com.newreactors.sim.rad.RadiationModel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Dose du joueur : calcul toutes les secondes à partir de l'inventaire et de l'équipement. */
public class RadiationHandler {

    public static final String DOSE_KEY = "nr_dose";
    public static final String IODINE_KEY = "nr_iodine";
    /** Niveau de mal des rayons à la seconde précédente (pour prévenir le joueur une fois). */
    public static final String SICK_KEY = "nr_sick";
    /** Durée de la protection iodure : 20 minutes. */
    public static final int IODINE_TICKS = 24000;
    private static final int PERIOD = 20;
    /** Débit (mSv/h) de la dernière seconde, par joueur : sert au crépitement du Geiger à chaque tick. */
    private final java.util.Map<Player, Double> lastRate = new java.util.WeakHashMap<>();
    /** Bruit de fond du Geiger (clics par tick) et clics par tick ajoutés par mSv/h. */
    static final double GEIGER_BACKGROUND = 0.02;
    static final double GEIGER_PER_MSV_H = 0.015;

    /** Probabilité d'au moins un clic pendant un tick (processus de Poisson), plafonnée à 1. */
    static double geigerClickChance(double rateMsvH) {
        return 1.0 - Math.exp(-(GEIGER_BACKGROUND + GEIGER_PER_MSV_H * Math.max(0, rateMsvH)));
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post e) {
        Player p = e.getEntity();
        if (p.level().isClientSide) return;
        if (holdsGeiger(p) && p.getRandom().nextDouble() < geigerClickChance(lastRate.getOrDefault(p, 0.0))) {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.GEIGER_CLICK,
                    SoundSource.PLAYERS, 0.5f, 0.9f + 0.2f * p.getRandom().nextFloat());
        }
        if (p.tickCount % PERIOD != 0) return;

        CompoundTag data = data(p);
        int iodineLeft = data.getInt(IODINE_KEY);
        boolean iodine = iodineLeft > 0;
        data.putInt(IODINE_KEY, Math.max(0, iodineLeft - PERIOD));

        double rate = totalRate(p);
        lastRate.put(p, rate);
        int pieces = hazmatPieces(p);
        boolean hazmat = pieces == 4;
        ItemStack hepaF = hazmat && rate > 0 ? findFilter(p, FilterItem.Kind.HEPA) : ItemStack.EMPTY;
        ItemStack iodF = !iodine && rate > 0 ? findFilter(p, FilterItem.Kind.IODINE) : ItemStack.EMPTY;
        boolean hepa = !hepaF.isEmpty();
        if (hepa) wear(p, hepaF);
        if (!iodF.isEmpty()) { wear(p, iodF); iodine = true; }
        double dose = RadiationModel.clampDose(data.getDouble(DOSE_KEY));
        dose = RadiationModel.clampDose(dose - RadiationModel.recovery(dose, PERIOD / 20.0)
                + RadiationModel.exposure(rate, pieces, hepa, iodine, PERIOD / 20.0));
        data.putDouble(DOSE_KEY, dose);

        int level = RadiationModel.sicknessLevel(dose);
        int prev = data.getInt(SICK_KEY);
        data.putInt(SICK_KEY, level);
        if (level > prev) {
            // prévient le joueur de la cause : dose, débit, source principale, tenue, HEPA
            p.sendSystemMessage(Component.translatable("msg.newreactors.irradiated",
                    String.format("%.0f", dose), String.format("%.1f", rate), mainSource(p), pieces,
                    Component.translatable(hepa ? "msg.newreactors.hepa_on" : "msg.newreactors.hepa_off")));
        }
        if (level >= 1) {
            // barre d'action : dose, débit, source, temps de récupération (sans exposition)
            p.displayClientMessage(Component.translatable(
                    "msg.newreactors.sick_status", String.format("%.0f", dose), String.format("%.1f", rate), mainSource(p),
                    String.format("%.0f", Math.ceil(RadiationModel.minutesToRecover(dose)))), true);
        }
        if (level >= 1) p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200, 0));
        if (level >= 2) p.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0));
    }

    /** Mort : la dose repart de zéro (les données « persisted » sont sinon copiées dans le nouveau joueur). */
    @SubscribeEvent
    public void onClone(PlayerEvent.Clone e) {
        if (!e.isWasDeath()) return;
        CompoundTag data = data(e.getEntity());
        data.putDouble(DOSE_KEY, 0);
        data.putInt(SICK_KEY, 0);
    }

    // ---- Helpers statiques (utilisés aussi par les outils) ------------------

    public static CompoundTag data(Player p) {
        CompoundTag root = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!p.getPersistentData().contains(Player.PERSISTED_NBT_TAG)) {
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG, root);
        }
        return root;
    }

    public static double dose(Player p) {
        return data(p).getDouble(DOSE_KEY);
    }

    /** Débit total reçu : inventaire + zones de contamination (mSv/h). Utilisé aussi par le compteur Geiger. */
    public static double totalRate(Player p) {
        return inventoryRate(p) + ContaminationZones.rateAt(p.level(), p.level().dimension(), p.getX(), p.getY(), p.getZ());
    }

    /** Nom de la source qui irradie le plus le joueur : stack de l'inventaire ou zone de contamination. */
    public static Component mainSource(Player p) {
        ItemStack best = ItemStack.EMPTY;
        double bestRate = 0;
        for (ItemStack s : p.getInventory().items) {
            double r = itemRate(s);
            if (r > bestRate) { bestRate = r; best = s; }
        }
        double zone = ContaminationZones.rateAt(p.level(), p.level().dimension(), p.getX(), p.getY(), p.getZ());
        if (zone > bestRate) return Component.translatable("msg.newreactors.source_zone");
        if (best.isEmpty()) return Component.translatable("msg.newreactors.source_none");
        return best.getHoverName();
    }

    /** Somme des débits des stacks distincts de l'inventaire (mSv/h). */
    public static double inventoryRate(Player p) {
        double sum = 0;
        for (ItemStack s : p.getInventory().items) {
            sum += itemRate(s);
        }
        return sum;
    }

    /** Débit d'un stack (mSv/h). 0 si le stack n'est pas radioactif. */
    public static double itemRate(ItemStack s) {
        if (s.isEmpty()) return 0;
        Item i = s.getItem();
        MaterialData m = MaterialNBT.get(s);
        if (i == ModItems.VITRIFIED_WASTE) return 200.0;
        if (i == ModItems.CORIUM) return 150.0;
        if (i == ModItems.PU239_OXIDE_POWDER) return 50.0;
        if (i == ModItems.SPENT_FUEL_HOT) return 5.0 * RadiationModel.fuelRate(m.getBurnup(), m.getEnrichment());
        if (i == ModItems.SPENT_FUEL_COOLED) return RadiationModel.fuelRate(m.getBurnup(), m.getEnrichment());
        if (i == ModItems.UO2_FUEL_ASSEMBLY || i == ModItems.MOX_FUEL_ASSEMBLY) {
            return 0.2 * RadiationModel.fuelRate(m.getBurnup(), m.getEnrichment());
        }
        if (i == ModItems.REPROCESSED_URANIUM_INGOT || i == ModItems.DEPLETED_URANIUM_INGOT) return 2.0;
        if (i == ModItems.UO2_PELLET || i == ModItems.MOX_PELLET || i == ModItems.UO2_POWDER) return 0.5;
        return 0;
    }

    /** Première cartouche utilisable du type demandé dans l'inventaire (null si aucune). */
    public static ItemStack findFilter(Player p, FilterItem.Kind kind) {
        for (ItemStack s : p.getInventory().items) {
            if (s.getItem() instanceof FilterItem f && f.getKind() == kind) return s;
        }
        return ItemStack.EMPTY;
    }

    /** Use la cartouche d'une seconde de service ; elle disparaît à l'usure complète. */
    private static void wear(Player p, ItemStack s) {
        s.setDamageValue(s.getDamageValue() + 1);
        if (s.getDamageValue() >= s.getMaxDamage()) s.shrink(1);
    }

    public static boolean wearingHazmat(Player p) {
        return hazmatPieces(p) == 4;
    }

    /** Nombre de pièces NRBC portées (0..4) : chaque pièce protège un peu, la tenue complète beaucoup plus. */
    public static int hazmatPieces(Player p) {
        int n = 0;
        for (ItemStack s : p.getInventory().armor) {
            if (s.getItem() instanceof HazmatArmor) n++;
        }
        return n;
    }

    private static boolean holdsGeiger(Player p) {
        for (InteractionHand h : InteractionHand.values()) {
            if (p.getItemInHand(h).getItem() == ModItems.GEIGER_COUNTER) return true;
        }
        return false;
    }
}
