package com.newreactors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.newreactors.block.ReactorTile;
import com.newreactors.core.Registration;
import com.newreactors.sim.reactor.RodLayout;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Barres visibles dans le réacteur formé (à travers le verre) : barres de combustible jaunes, lumineuses en
 * production, et barres de contrôle grises qui descendent du haut selon leur insertion. Eau du primaire qui monte du
 * fond selon le réservoir (surface qui ondule, bulles quand le cœur chauffe) et couche de vapeur sous le plafond.
 */
public class ReactorRenderer implements BlockEntityRenderer<ReactorTile> {

    public ReactorRenderer(BlockEntityRendererProvider.Context ctx) {}

    private static final ResourceLocation FUEL = Registration.rl("textures/models/fuel_rod.png");
    private static final ResourceLocation CONTROL = Registration.rl("textures/models/control_rod.png");
    private static final double FUEL_R = 0.30;
    private static final double CONTROL_R = 0.32;
    private static final ResourceLocation WATER = Registration.rl("textures/models/reactor_water.png");
    private static final ResourceLocation STEAM = Registration.rl("textures/models/reactor_steam.png");
    /** Hauteur max de l'eau (le reste = ciel de vapeur), épaisseur max de la couche de vapeur (fractions de la cuve). */
    private static final double WATER_MAX = 0.85, STEAM_MAX = 0.35;
    /** Chaleur (%) à partir de laquelle l'eau bout à petits bouillons ; à 100 % le nombre de bulles est maximal. */
    private static final int BOIL_HEAT = 20;

    @Override
    public void render(ReactorTile te, float partialTicks, PoseStack pose, MultiBufferSource buffers, int packedLight, int overlay) {
        if (!te.isValid() || te.getInteriorMin() == null || te.getLevel() == null) return;
        BlockPos min = te.getInteriorMin(), max = te.getInteriorMax();
        int w = max.getX() - min.getX() + 1, d = max.getZ() - min.getZ() + 1;
        List<int[]> cols = RodLayout.columns(w, d);
        int loaded = RodLayout.loadedColumns(cols.size(), te.getVisualAssemblies(), te.getFuelSlots());
        double ins = Math.max(0, Math.min(1, te.getVisualInsertion()));
        float water = te.getVisualWater(), steamLvl = te.getVisualSteam();
        if (loaded == 0 && ins <= 0 && water <= 0 && steamLvl <= 0) return;

        BlockPos p = te.getBlockPos();
        double y0 = min.getY(), y1 = max.getY() + 1, ctrl = (y1 - y0) * ins;

        pose.pushPose();
        pose.translate(-p.getX(), -p.getY(), -p.getZ());
        PoseStack.Pose ps = pose.last();
        int light = te.isVisualActive() ? 0xF000F0 : LevelRenderer.getLightColor(te.getLevel(), min);
        float bright = te.isVisualActive() ? 1.0f : 0.6f;

        if (loaded > 0 && ctrl < y1 - y0) {
            VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(FUEL));
            for (int i = 0; i < loaded; i++) {
                int[] c = cols.get(i);
                double cx = min.getX() + c[0] + 0.5, cz = min.getZ() + c[1] + 0.5;
                box(v, ps, light, cx, y0, cz, FUEL_R, y1 - ctrl, bright);
            }
        }
        if (ctrl > 0) {
            VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(CONTROL));
            for (int[] c : cols) {
                double cx = min.getX() + c[0] + 0.5, cz = min.getZ() + c[1] + 0.5;
                box(v, ps, light, cx, y1 - ctrl, cz, CONTROL_R, y1, 0.85f);
            }
        }

        double time = te.getLevel().getGameTime() + partialTicks;
        if (water > 0 || steamLvl > 0) {
            double xa = min.getX() + 0.01, xb = max.getX() + 0.99, za = min.getZ() + 0.01, zb = max.getZ() + 0.99;
            double wTop = y0 + (y1 - y0) * WATER_MAX * water;
            if (water > 0) {
                VertexConsumer v = buffers.getBuffer(RenderType.entityTranslucent(WATER));
                double scroll = (time / 80.0) % 1.0;
                tank(v, ps, light, xa, y0 + 0.01, za, xb, wTop, zb, scroll, 0.62f, 0.8f, 1f, 0.55f, time, true);
                int heat = te.getVisualHeat();
                if (heat >= BOIL_HEAT) bubbles(buffers.getBuffer(RenderType.entityTranslucent(STEAM)), ps, light, min, w, d, y0 + 0.05, wTop, heat, time);
            }
            if (steamLvl > 0) {
                VertexConsumer v = buffers.getBuffer(RenderType.entityTranslucent(STEAM));
                double sBot = Math.max(wTop, y1 - (y1 - y0) * STEAM_MAX * steamLvl);
                double drift = (time / 200.0) % 1.0;
                tank(v, ps, light, xa, sBot, za, xb, y1 - 0.01, zb, drift, 1f, 1f, 1f, 0.35f, time, false);
            }
        }

        pose.popPose();
    }

    /** Volume translucide (4 côtés + dessus ; surface qui ondule si {@code ripple}), texture qui défile en hauteur. */
    private static void tank(VertexConsumer v, PoseStack.Pose ps, int light, double xa, double ya, double za, double xb, double yb, double zb, double scroll,
                             float r, float g, float bl, float a, double time, boolean ripple) {
        if (yb <= ya) return;
        double h = yb - ya, lx = xb - xa, lz = zb - za;
        double v0 = scroll, v1 = scroll + h;
        // nord, sud, ouest, est (vus de l'extérieur)
        vt(v, ps, light, xb, ya, za, 0, v1, r, g, bl, a);
        vt(v, ps, light, xa, ya, za, lx, v1, r, g, bl, a);
        vt(v, ps, light, xa, yb, za, lx, v0, r, g, bl, a);
        vt(v, ps, light, xb, yb, za, 0, v0, r, g, bl, a);
        vt(v, ps, light, xa, ya, zb, 0, v1, r, g, bl, a);
        vt(v, ps, light, xb, ya, zb, lx, v1, r, g, bl, a);
        vt(v, ps, light, xb, yb, zb, lx, v0, r, g, bl, a);
        vt(v, ps, light, xa, yb, zb, 0, v0, r, g, bl, a);
        vt(v, ps, light, xa, ya, za, 0, v1, r, g, bl, a);
        vt(v, ps, light, xa, ya, zb, lz, v1, r, g, bl, a);
        vt(v, ps, light, xa, yb, zb, lz, v0, r, g, bl, a);
        vt(v, ps, light, xa, yb, za, 0, v0, r, g, bl, a);
        vt(v, ps, light, xb, ya, zb, 0, v1, r, g, bl, a);
        vt(v, ps, light, xb, ya, za, lz, v1, r, g, bl, a);
        vt(v, ps, light, xb, yb, za, lz, v0, r, g, bl, a);
        vt(v, ps, light, xb, yb, zb, 0, v0, r, g, bl, a);
        // dessus : grille d'un bloc, hauteur qui ondule (eau) ; un peu plus clair
        float rt = Math.min(1f, r * 1.15f), gt = Math.min(1f, g * 1.1f);
        int nx = Math.max(1, (int) Math.ceil(lx)), nz = Math.max(1, (int) Math.ceil(lz));
        for (int i = 0; i < nx; i++) {
            for (int k = 0; k < nz; k++) {
                double x0 = xa + lx * i / nx, x1 = xa + lx * (i + 1) / nx, z0 = za + lz * k / nz, z1 = za + lz * (k + 1) / nz;
                vt(v, ps, light, x0, top(yb, x0, z0, time, ripple), z0, x0, z0 + scroll, rt, gt, bl, a);
                vt(v, ps, light, x0, top(yb, x0, z1, time, ripple), z1, x0, z1 + scroll, rt, gt, bl, a);
                vt(v, ps, light, x1, top(yb, x1, z1, time, ripple), z1, x1, z1 + scroll, rt, gt, bl, a);
                vt(v, ps, light, x1, top(yb, x1, z0, time, ripple), z0, x1, z0 + scroll, rt, gt, bl, a);
            }
        }
    }

    private static double top(double yb, double x, double z, double time, boolean ripple) {
        if (!ripple) return yb;
        return yb - 0.04 + 0.04 * Math.sin(time * 0.12 + x * 1.7) * Math.cos(time * 0.09 + z * 1.3);
    }

    /** Bulles blanches qui montent du fond à la surface ; nombre et vitesse croissent avec la chaleur. */
    private static void bubbles(VertexConsumer v, PoseStack.Pose ps, int light, BlockPos min, int w, int d, double ya, double yb, int heat, double time) {
        double hh = yb - ya;
        if (hh <= 0.2) return;
        double k = Math.min(1.0, (heat - BOIL_HEAT) / (double) (100 - BOIL_HEAT));
        int n = (int) Math.round((4 + 28 * k) * Math.max(1, w * d / 9.0));
        double speed = 0.02 + 0.06 * k;
        for (int i = 0; i < n; i++) {
            long seed = i * 341873128712L + 132897987541L;
            double fx = ((seed >>> 8) & 1023) / 1023.0, fz = ((seed >>> 20) & 1023) / 1023.0, ph = ((seed >>> 32) & 1023) / 1023.0;
            double y = ya + ((time * speed + ph * hh) % hh);
            double x = min.getX() + 0.15 + fx * (w - 0.3) + 0.05 * Math.sin(time * 0.3 + i);
            double z = min.getZ() + 0.15 + fz * (d - 0.3);
            double s = 0.035 + 0.03 * ((i % 3) / 2.0);
            float a = (float) (0.7 * (1 - (y - ya) / hh) + 0.25);
            cube(v, ps, light, x, y, z, s, a);
        }
    }

    private static void cube(VertexConsumer v, PoseStack.Pose ps, int light, double x, double y, double z, double s, float a) {
        double xa = x - s, xb = x + s, ya = y - s, yb = y + s, za = z - s, zb = z + s;
        double[][] f = {
            {xb, ya, za, xa, ya, za, xa, yb, za, xb, yb, za}, {xa, ya, zb, xb, ya, zb, xb, yb, zb, xa, yb, zb},
            {xa, ya, za, xa, ya, zb, xa, yb, zb, xa, yb, za}, {xb, ya, zb, xb, ya, za, xb, yb, za, xb, yb, zb},
            {xa, yb, za, xa, yb, zb, xb, yb, zb, xb, yb, za}};
        for (double[] q : f) {
            for (int j = 0; j < 12; j += 3) vt(v, ps, light, q[j], q[j + 1], q[j + 2], 0.5, 0.5, 0.92f, 0.97f, 1f, a);
        }
    }

    /** Colonne carrée de demi-largeur r, de ya à yb ; texture répétée tous les blocs en hauteur. */
    private static void box(VertexConsumer v, PoseStack.Pose ps, int light, double cx, double ya, double cz, double r, double yb, float b) {
        double xa = cx - r, xb = cx + r, za = cz - r, zb = cz + r;
        double h = yb - ya;
        // nord (z min)
        quad(v, ps, light, xb, ya, za, xa, ya, za, xa, yb, za, xb, yb, za, h, b);
        // sud (z max)
        quad(v, ps, light, xa, ya, zb, xb, ya, zb, xb, yb, zb, xa, yb, zb, h, b);
        // ouest (x min)
        quad(v, ps, light, xa, ya, za, xa, ya, zb, xa, yb, zb, xa, yb, za, h, b);
        // est (x max)
        quad(v, ps, light, xb, ya, zb, xb, ya, za, xb, yb, za, xb, yb, zb, h, b);
        // dessus et dessous
        float bt = b * 0.9f;
        vt(v, ps, light, xa, yb, za, 0, 0, bt, bt, bt, 1f);
        vt(v, ps, light, xa, yb, zb, 0, 1, bt, bt, bt, 1f);
        vt(v, ps, light, xb, yb, zb, 1, 1, bt, bt, bt, 1f);
        vt(v, ps, light, xb, yb, za, 1, 0, bt, bt, bt, 1f);
        vt(v, ps, light, xa, ya, za, 0, 0, bt, bt, bt, 1f);
        vt(v, ps, light, xb, ya, za, 1, 0, bt, bt, bt, 1f);
        vt(v, ps, light, xb, ya, zb, 1, 1, bt, bt, bt, 1f);
        vt(v, ps, light, xa, ya, zb, 0, 1, bt, bt, bt, 1f);
    }

    /** Face verticale : coins bas-gauche, bas-droit, haut-droit, haut-gauche vus de l'extérieur. */
    private static void quad(VertexConsumer v, PoseStack.Pose ps, int light, double x1, double y1, double z1, double x2, double y2, double z2,
                             double x3, double y3, double z3, double x4, double y4, double z4, double h, float b) {
        vt(v, ps, light, x1, y1, z1, 0, h, b, b, b, 1f);
        vt(v, ps, light, x2, y2, z2, 1, h, b, b, b, 1f);
        vt(v, ps, light, x3, y3, z3, 1, 0, b, b, b, 1f);
        vt(v, ps, light, x4, y4, z4, 0, 0, b, b, b, 1f);
    }

    @Override
    public boolean shouldRenderOffScreen(ReactorTile te) {
        return true;
    }

    /** 128 blocs, comme getMaxRenderDistanceSquared en 1.10.2 (64 par défaut). */
    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(ReactorTile te) {
        return te.renderBox();
    }

    private static void vt(VertexConsumer v, PoseStack.Pose ps, int light, double x, double y, double z,
                           double u, double tv, float r, float g, float b, float a) {
        v.addVertex(ps, (float) x, (float) y, (float) z).setColor(r, g, b, a).setUv((float) u, (float) tv)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps, 0, 1, 0);
    }
}
