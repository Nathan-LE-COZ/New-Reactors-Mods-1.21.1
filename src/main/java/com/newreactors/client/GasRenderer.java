package com.newreactors.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/**
 * Rendu des gaz, à l'envers du liquide vanilla : la nappe est collée au plafond du bloc
 * (de 1 - hauteur à 1) et une colonne montante remplit tout le bloc. Appelé au maillage des chunks.
 */
public final class GasRenderer {

    private final ResourceLocation stillId;
    private final ResourceLocation flowId;
    private TextureAtlasSprite still, flow;

    public GasRenderer(ResourceLocation stillId, ResourceLocation flowId) {
        this.stillId = stillId;
        this.flowId = flowId;
    }

    private void sprites() {
        // l'atlas est rechargé avec les packs de ressources : relire à chaque fois coûte une map lookup
        var atlas = Minecraft.getInstance().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS);
        still = atlas.getSprite(stillId);
        flow = atlas.getSprite(flowId);
    }

    private static boolean same(FluidState a, FluidState b) {
        return b.getType().isSame(a.getType());
    }

    /** Épaisseur de la nappe : colonne (gaz dessous ou montée) = bloc plein. */
    static float thickness(FluidState s, boolean gasBelow) {
        if (gasBelow || s.getValue(net.minecraft.world.level.material.FlowingFluid.FALLING)) return 1f;
        return Math.max(1f / 9f, s.getOwnHeight());
    }

    public boolean render(FluidState s, BlockAndTintGetter level, BlockPos pos, VertexConsumer vc) {
        sprites();
        boolean below = same(s, level.getFluidState(pos.below()));
        boolean above = same(s, level.getFluidState(pos.above()));
        float top = 1f;
        float bottom = 1f - thickness(s, below);
        float x = pos.getX() & 15, y = pos.getY() & 15, z = pos.getZ() & 15;
        int light = LevelRenderer.getLightColor(level, pos);
        float a = 1f;

        // dessous (visible depuis le bas)
        if (!below && !occluded(level, pos, Direction.DOWN)) {
            quad(vc, still, light, a,
                    x, y + bottom, z + 1, 0, 1,
                    x, y + bottom, z, 0, 0,
                    x + 1, y + bottom, z, 1, 0,
                    x + 1, y + bottom, z + 1, 1, 1, -1);
        }
        // dessus : seulement si la nappe n'est pas sous un autre gaz ni un bloc plein
        if (!above && !occluded(level, pos, Direction.UP)) {
            quad(vc, still, light, a,
                    x, y + top, z, 0, 0,
                    x, y + top, z + 1, 0, 1,
                    x + 1, y + top, z + 1, 1, 1,
                    x + 1, y + top, z, 1, 0, 1);
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = pos.relative(d);
            FluidState nf = level.getFluidState(n);
            float from = bottom;
            if (same(s, nf)) {
                // voisin gazeux : on ne montre que la partie qui dépasse sous sa nappe
                float nb = 1f - thickness(nf, same(nf, level.getFluidState(n.below())));
                if (nb <= bottom) continue;
                from = bottom;
                float to = nb;
                side(vc, d, x, y, z, from, to, light, a);
                continue;
            }
            if (occluded(level, pos, d)) continue;
            side(vc, d, x, y, z, from, top, light, a);
        }
        return true;
    }

    private static boolean occluded(BlockAndTintGetter level, BlockPos pos, Direction d) {
        BlockPos n = pos.relative(d);
        BlockState ns = level.getBlockState(n);
        return ns.canOcclude() && ns.isFaceSturdy(level, n, d.getOpposite());
    }

    private void side(VertexConsumer vc, Direction d, float x, float y, float z, float y0, float y1, int light, float a) {
        float x0, z0, x1, z1;
        switch (d) {
            case NORTH -> { x0 = x + 1; z0 = z; x1 = x; z1 = z; }
            case SOUTH -> { x0 = x; z0 = z + 1; x1 = x + 1; z1 = z + 1; }
            case WEST -> { x0 = x; z0 = z; x1 = x; z1 = z + 1; }
            default -> { x0 = x + 1; z0 = z + 1; x1 = x + 1; z1 = z; }
        }
        // UV du sprite d'écoulement : moitié gauche, comme vanilla ; v suit la hauteur
        float v0 = (1f - y1) * 0.5f, v1 = (1f - y0) * 0.5f;
        quadFlow(vc, light, a, d,
                x0, y + y1, z0, 0, v0,
                x0, y + y0, z0, 0, v1,
                x1, y + y0, z1, 0.5f, v1,
                x1, y + y1, z1, 0.5f, v0);
    }

    private void quadFlow(VertexConsumer vc, int light, float a, Direction d,
                          float ax, float ay, float az, float au, float av,
                          float bx, float by, float bz, float bu, float bv,
                          float cx, float cy, float cz, float cu, float cv,
                          float dx, float dy, float dz, float du, float dv) {
        TextureAtlasSprite sp = flow;
        float nx = d.getStepX(), nz = d.getStepZ();
        v(vc, ax, ay, az, sp.getU(au), sp.getV(av), light, a, nx, 0, nz);
        v(vc, bx, by, bz, sp.getU(bu), sp.getV(bv), light, a, nx, 0, nz);
        v(vc, cx, cy, cz, sp.getU(cu), sp.getV(cv), light, a, nx, 0, nz);
        v(vc, dx, dy, dz, sp.getU(du), sp.getV(dv), light, a, nx, 0, nz);
        // face arrière : le gaz reste visible quand on est dedans
        v(vc, dx, dy, dz, sp.getU(du), sp.getV(dv), light, a, -nx, 0, -nz);
        v(vc, cx, cy, cz, sp.getU(cu), sp.getV(cv), light, a, -nx, 0, -nz);
        v(vc, bx, by, bz, sp.getU(bu), sp.getV(bv), light, a, -nx, 0, -nz);
        v(vc, ax, ay, az, sp.getU(au), sp.getV(av), light, a, -nx, 0, -nz);
    }

    private static void quad(VertexConsumer vc, TextureAtlasSprite sp, int light, float a,
                             float ax, float ay, float az, float au, float av,
                             float bx, float by, float bz, float bu, float bv,
                             float cx, float cy, float cz, float cu, float cv,
                             float dx, float dy, float dz, float du, float dv, float ny) {
        v(vc, ax, ay, az, sp.getU(au), sp.getV(av), light, a, 0, ny, 0);
        v(vc, bx, by, bz, sp.getU(bu), sp.getV(bv), light, a, 0, ny, 0);
        v(vc, cx, cy, cz, sp.getU(cu), sp.getV(cv), light, a, 0, ny, 0);
        v(vc, dx, dy, dz, sp.getU(du), sp.getV(dv), light, a, 0, ny, 0);
        v(vc, dx, dy, dz, sp.getU(du), sp.getV(dv), light, a, 0, -ny, 0);
        v(vc, cx, cy, cz, sp.getU(cu), sp.getV(cv), light, a, 0, -ny, 0);
        v(vc, bx, by, bz, sp.getU(bu), sp.getV(bv), light, a, 0, -ny, 0);
        v(vc, ax, ay, az, sp.getU(au), sp.getV(av), light, a, 0, -ny, 0);
    }

    private static void v(VertexConsumer vc, float x, float y, float z, float u, float v, int light, float a,
                          float nx, float ny, float nz) {
        vc.addVertex(x, y, z).setColor(1f, 1f, 1f, a).setUv(u, v).setLight(light).setNormal(nx, ny, nz);
    }
}
