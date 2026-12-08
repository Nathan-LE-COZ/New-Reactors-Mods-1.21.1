package com.newreactors.rad;

import com.newreactors.init.ModBlocks;
import com.newreactors.sim.rad.ContaminationModel;
import com.newreactors.sim.rad.ShieldingModel;
import net.minecraft.world.level.block.Block;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Zones de contamination créées par une fusion. Compte à rebours par tick serveur.
 * Non persistant : une zone disparaît au redémarrage du serveur.
 */
public final class ContaminationZones {

    private static final List<Zone> ZONES = new ArrayList<>();

    private static final class Zone {
        final ResourceKey<Level> dim;
        final BlockPos centre;
        long remainingTicks;

        Zone(ResourceKey<Level> dim, BlockPos centre, long remainingTicks) {
            this.dim = dim;
            this.centre = centre;
            this.remainingTicks = remainingTicks;
        }
    }

    /** Vide les zones (arrêt du serveur) : évite qu'une zone suive le joueur d'un monde à l'autre en solo. */
    public static void clear() {
        ZONES.clear();
    }

    /** Crée une zone de contamination à la position de la fusion. */
    public static void add(ResourceKey<Level> dim, BlockPos centre) {
        ZONES.add(new Zone(dim, centre, ContaminationModel.DURATION_TICKS));
    }

    /**
     * Débit total reçu à une position (mSv/h), toutes zones actives de la dimension.
     * Chaque zone est atténuée par le plomb et le béton baryté placés entre son centre et la position.
     */
    public static double rateAt(Level w, ResourceKey<Level> dim, double x, double y, double z) {
        double sum = 0;
        for (Zone zone : ZONES) {
            if (!zone.dim.equals(dim)) continue;
            double cx = zone.centre.getX() + 0.5;
            double cy = zone.centre.getY() + 0.5;
            double cz = zone.centre.getZ() + 0.5;
            double dx = x - cx, dy = y - cy, dz = z - cz;
            double base = ContaminationModel.rateAt(Math.sqrt(dx * dx + dy * dy + dz * dz));
            if (base <= 0) continue;
            int[] shield = shieldBetween(w, cx, cy, cz, x, y, z);
            sum += base * ShieldingModel.transmission(shield[0], shield[1]);
        }
        return sum;
    }

    /**
     * Blocs de blindage traversés du centre (cx,cy,cz) à (x,y,z), échantillonnés tous les 0.25 bloc.
     * Retourne {plomb, béton}. Le bloc de la position d'arrivée n'est pas compté.
     */
    private static int[] shieldBetween(Level w, double cx, double cy, double cz, double x, double y, double z) {
        BlockPos end = BlockPos.containing(x, y, z);
        double dx = x - cx, dy = y - cy, dz = z - cz;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        int steps = Math.max(1, (int) Math.ceil(len / 0.25));
        Set<BlockPos> seen = new HashSet<>();
        int lead = 0, concrete = 0;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            BlockPos p = BlockPos.containing(cx + dx * t, cy + dy * t, cz + dz * t);
            if (p.equals(end) || !seen.add(p)) continue;
            Block b = w.getBlockState(p).getBlock();
            if (b == ModBlocks.LEAD_BLOCK || b == ModBlocks.SHIELDING_BLOCK) lead++;
            else if (b == ModBlocks.BARYTE_CONCRETE) concrete++;
        }
        return new int[] {lead, concrete};
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post e) {
        Iterator<Zone> it = ZONES.iterator();
        while (it.hasNext()) {
            Zone zone = it.next();
            if (--zone.remainingTicks <= 0) it.remove();
        }
    }
}
