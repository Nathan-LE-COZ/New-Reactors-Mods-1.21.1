package com.newreactors.core;

import com.newreactors.core.NRFluid;
import com.newreactors.init.ModBlocks;
import com.newreactors.init.ModFluids;
import com.newreactors.init.ModItems;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(NewReactors.MODID)
public class NewReactors {

    public static final String MODID = "newreactors";
    public static final String NAME = "New Reactors";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public NewReactors(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, NRConfig.SPEC);
        bus.addListener(Registration::onRegister);
        bus.addListener(Registration::onCapabilities);
        bus.addListener(this::commonSetup);

        NeoForge.EVENT_BUS.register(new com.newreactors.rad.RadiationHandler());
        NeoForge.EVENT_BUS.register(new com.newreactors.rad.ContaminationZones());
        NeoForge.EVENT_BUS.register(new ManualHandler());
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> com.newreactors.rad.ContaminationZones.clear());
    }

    private void commonSetup(FMLCommonSetupEvent e) {
        e.enqueueWork(() -> {
            // distributeur : nos seaux posent leur fluide comme un seau d'eau
            DispenseItemBehavior bucket = DispenserBlock.DISPENSER_REGISTRY.get(Items.WATER_BUCKET);
            for (NRFluid f : ModFluids.DEFS) DispenserBlock.registerBehavior(f.bucket, bucket);
        });
        LOGGER.info("New Reactors : {} items, {} blocs, {} fluides chargés", ModItems.count(), ModBlocks.count(), ModFluids.count());
    }
}
