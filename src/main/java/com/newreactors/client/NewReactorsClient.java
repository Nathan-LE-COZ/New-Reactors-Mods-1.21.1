package com.newreactors.client;

import com.newreactors.core.ManualItem;
import com.newreactors.core.NRFluid;
import com.newreactors.core.NewReactors;
import com.newreactors.core.Registration;
import com.newreactors.gear.NebriumArmor;
import com.newreactors.gui.*;
import com.newreactors.init.ModFluids;
import com.newreactors.init.ModMenus;
import com.newreactors.sim.fluid.FluidLook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Point d'entrée client : écrans, rendus de blocs, apparence des fluides. */
@Mod(value = NewReactors.MODID, dist = Dist.CLIENT)
public final class NewReactorsClient {

    public NewReactorsClient(IEventBus bus, ModContainer container) {
        bus.addListener(NewReactorsClient::screens);
        bus.addListener(NewReactorsClient::extensions);
        bus.addListener(NewReactorsClient::setup);
        bus.addListener((RegisterSpriteSourceTypesEvent e) -> {
            VanillaItemPalettes.TYPE = new SpriteSourceType(VanillaItemPalettes.CODEC);
            e.register(Registration.rl("vanilla_palettes"), VanillaItemPalettes.TYPE);
        });
        ClientRenderers.register(bus);
        NeoForge.EVENT_BUS.register(new HiddenEffects());
    }

    private static void screens(RegisterMenuScreensEvent e) {
        e.register(ModMenus.REACTOR, GuiReactor::new);
        e.register(ModMenus.MACHINE, GuiMachine::new);
        e.register(ModMenus.BATTERY, GuiBattery::new);
        e.register(ModMenus.FUEL_PORT, GuiFuelPort::new);
        e.register(ModMenus.EXTRACTOR, GuiExtractor::new);
        e.register(ModMenus.CORE_CATCHER, GuiCoreCatcher::new);
        e.register(ModMenus.INFO, GuiInfo::new);
    }

    private static void extensions(RegisterClientExtensionsEvent e) {
        for (NRFluid f : ModFluids.DEFS) {
            ResourceLocation still = Registration.rl("block/fluids/" + f.name + "_still");
            ResourceLocation flow = Registration.rl("block/fluids/" + f.name + "_flow");
            GasRenderer gas = f.gaseous ? new GasRenderer(still, flow) : null;
            e.registerFluidType(new IClientFluidTypeExtensions() {
                @Override public ResourceLocation getStillTexture() { return still; }
                @Override public ResourceLocation getFlowingTexture() { return flow; }
                @Override
                public boolean renderFluid(FluidState s, BlockAndTintGetter level, BlockPos pos, VertexConsumer vc, BlockState bs) {
                    return gas != null && gas.render(s, level, pos, vc);
                }
            }, f.type);
        }
    }

    private static void setup(FMLClientSetupEvent e) {
        ManualItem.opener = () -> Minecraft.getInstance().setScreen(new com.newreactors.client.manual.GuiManual());
        NebriumArmor.clientPlayer = () -> Minecraft.getInstance().player;
        e.enqueueWork(() -> {
            for (NRFluid f : ModFluids.DEFS) {
                if (!FluidLook.isTranslucent(f.name)) continue;
                ItemBlockRenderTypes.setRenderLayer(f.source, RenderType.translucent());
                ItemBlockRenderTypes.setRenderLayer(f.flowing, RenderType.translucent());
            }
        });
    }
}
