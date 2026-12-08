package com.newreactors.client;

import com.newreactors.init.ModBlockEntities;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Rendus spéciaux de blocs : intérieur du réacteur formé, fluide des réservoirs. */
final class ClientRenderers {

    private ClientRenderers() {}

    static void register(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerBlockEntityRenderer(ModBlockEntities.REACTOR, ReactorRenderer::new);
            e.registerBlockEntityRenderer(ModBlockEntities.FLUID_TANK, FluidTankRenderer::new);
        });
    }
}
