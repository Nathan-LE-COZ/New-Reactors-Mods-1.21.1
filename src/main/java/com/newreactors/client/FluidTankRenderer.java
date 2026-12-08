package com.newreactors.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.newreactors.block.FluidTankTile;
import com.newreactors.sim.fluid.FluidTransport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import org.joml.Matrix4f;

/**
 * Fluide visible dans le réservoir : volume texturé (texture « repos » animée du fluide) dont la
 * hauteur suit le remplissage. Liquide posé au fond, gaz plaqué en haut ; l'alpha est porté par la texture.
 */
public class FluidTankRenderer implements BlockEntityRenderer<FluidTankTile> {

    private static final float IN = 1.02f / 16f, H = 1f - 2 * IN;

    public FluidTankRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(FluidTankTile te, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        FluidStack fs = te.getFluid();
        if (fs.isEmpty()) return;
        float lvl = (float) FluidTransport.level(fs.getAmount(), te.capacity());
        if (lvl <= 0) return;
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fs.getFluid());
        TextureAtlasSprite s = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ext.getStillTexture(fs));
        int c = ext.getTintColor(fs);
        float r = ((c >> 16) & 255) / 255f, g = ((c >> 8) & 255) / 255f, b = (c & 255) / 255f, a = ((c >>> 24) & 255) / 255f;
        boolean gas = fs.getFluid().getFluidType().isLighterThanAir();
        float ya = gas ? 1 - IN - lvl * H : IN, yb = gas ? 1 - IN : IN + lvl * H;
        float xa = IN, xb = 1 - IN, za = IN, zb = 1 - IN;

        VertexConsumer v = buffers.getBuffer(RenderType.translucent());
        PoseStack.Pose p = pose.last();
        Matrix4f m = p.pose();
        float u0 = s.getU(xa), u1 = s.getU(xb);
        float w0 = s.getU(za), w1 = s.getU(zb);
        float v0 = s.getV(1 - yb), v1 = s.getV(1 - ya);
        // côtés (nord, sud, ouest, est)
        q(v, p, m, xb, ya, za, xa, ya, za, xa, yb, za, xb, yb, za, u0, u1, v0, v1, r, g, b, a, light, 0, 0, -1);
        q(v, p, m, xa, ya, zb, xb, ya, zb, xb, yb, zb, xa, yb, zb, u0, u1, v0, v1, r, g, b, a, light, 0, 0, 1);
        q(v, p, m, xa, ya, za, xa, ya, zb, xa, yb, zb, xa, yb, za, w0, w1, v0, v1, r, g, b, a, light, -1, 0, 0);
        q(v, p, m, xb, ya, zb, xb, ya, za, xb, yb, za, xb, yb, zb, w0, w1, v0, v1, r, g, b, a, light, 1, 0, 0);
        // dessus et dessous
        float tu0 = s.getU(xa), tu1 = s.getU(xb), tv0 = s.getV(za), tv1 = s.getV(zb);
        vtx(v, p, m, xa, yb, za, tu0, tv0, r, g, b, a, light, 0, 1, 0);
        vtx(v, p, m, xa, yb, zb, tu0, tv1, r, g, b, a, light, 0, 1, 0);
        vtx(v, p, m, xb, yb, zb, tu1, tv1, r, g, b, a, light, 0, 1, 0);
        vtx(v, p, m, xb, yb, za, tu1, tv0, r, g, b, a, light, 0, 1, 0);
        vtx(v, p, m, xa, ya, za, tu0, tv0, r, g, b, a, light, 0, -1, 0);
        vtx(v, p, m, xb, ya, za, tu1, tv0, r, g, b, a, light, 0, -1, 0);
        vtx(v, p, m, xb, ya, zb, tu1, tv1, r, g, b, a, light, 0, -1, 0);
        vtx(v, p, m, xa, ya, zb, tu0, tv1, r, g, b, a, light, 0, -1, 0);
    }

    /** Face verticale : bas-gauche, bas-droit, haut-droit, haut-gauche vus de l'extérieur. */
    private static void q(VertexConsumer v, PoseStack.Pose p, Matrix4f m, float x1, float y1, float z1, float x2, float y2, float z2,
                          float x3, float y3, float z3, float x4, float y4, float z4,
                          float ua, float ub, float va, float vb, float r, float g, float b, float a, int light,
                          float nx, float ny, float nz) {
        vtx(v, p, m, x1, y1, z1, ua, vb, r, g, b, a, light, nx, ny, nz);
        vtx(v, p, m, x2, y2, z2, ub, vb, r, g, b, a, light, nx, ny, nz);
        vtx(v, p, m, x3, y3, z3, ub, va, r, g, b, a, light, nx, ny, nz);
        vtx(v, p, m, x4, y4, z4, ua, va, r, g, b, a, light, nx, ny, nz);
    }

    private static void vtx(VertexConsumer v, PoseStack.Pose p, Matrix4f m, float x, float y, float z, float u, float tv,
                            float r, float g, float b, float a, int light, float nx, float ny, float nz) {
        v.addVertex(m, x, y, z).setColor(r, g, b, a).setUv(u, tv).setLight(light).setNormal(p, nx, ny, nz);
    }
}
