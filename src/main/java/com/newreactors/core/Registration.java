package com.newreactors.core;

import com.newreactors.init.ModBlockEntities;
import com.newreactors.init.ModBlocks;
import com.newreactors.init.ModFluids;
import com.newreactors.init.ModItems;
import com.newreactors.init.ModMachines;
import com.newreactors.init.ModMenus;
import com.newreactors.init.ModReactors;
import com.newreactors.init.ModSounds;
import com.newreactors.init.ModTransport;
import com.newreactors.material.MaterialNBT;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Enregistrement de tout le contenu dans {@link RegisterEvent} (champs statiques remplis au passage).
 * Ordre NeoForge : composants, sons, fluides, blocs, items, BlockEntities, menus, onglets, puis types de fluide.
 */
public final class Registration {

    /** Blocs qui reçoivent un BlockItem, avec leur fabrique (BlockItem simple par défaut). */
    private static final Map<Block, Function<Block, ? extends BlockItem>> BLOCK_ITEMS = new LinkedHashMap<>();
    private static final Map<Block, String> BLOCK_NAMES = new LinkedHashMap<>();
    /** Ordre de l'onglet créatif. */
    public static final List<Item> TAB_ORDER = new ArrayList<>();

    private Registration() {}

    public static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath(NewReactors.MODID, path);
    }

    public static <B extends Block> B block(RegisterEvent.RegisterHelper<Block> h, String name, B block) {
        return block(h, name, block, b -> new BlockItem(b, new Item.Properties()));
    }

    public static <B extends Block> B block(RegisterEvent.RegisterHelper<Block> h, String name, B block,
                                            Function<Block, ? extends BlockItem> item) {
        h.register(rl(name), block);
        BLOCK_ITEMS.put(block, item);
        BLOCK_NAMES.put(block, name);
        return block;
    }

    public static <I extends Item> I item(RegisterEvent.RegisterHelper<Item> h, String name, I item) {
        h.register(rl(name), item);
        TAB_ORDER.add(item);
        return item;
    }

    public static void onRegister(RegisterEvent e) {
        e.register(Registries.DATA_COMPONENT_TYPE, h -> {
            h.register(rl("material"), MaterialNBT.COMPONENT = MaterialNBT.createType());
            h.register(rl("fluid"), NRComponents.FLUID = NRComponents.createFluid());
        });
        e.register(Registries.SOUND_EVENT, ModSounds::register);
        e.register(Registries.ARMOR_MATERIAL, com.newreactors.gear.NebriumGear::registerArmor);
        e.register(Registries.FLUID, h -> {
            for (NRFluid f : ModFluids.DEFS) f.registerFluids(h);
            ModFluids.bind();
        });
        e.register(Registries.BLOCK, h -> {
            for (NRFluid f : ModFluids.DEFS) f.registerBlock(h);
            ModBlocks.register(h);
            ModMachines.register(h);
            ModReactors.register(h);
            ModTransport.register(h);
        });
        e.register(Registries.ITEM, h -> {
            for (NRFluid f : ModFluids.DEFS) {
                f.registerItem(h);
                TAB_ORDER.add(f.bucket);
            }
            int i = 0;
            for (Map.Entry<Block, Function<Block, ? extends BlockItem>> b : BLOCK_ITEMS.entrySet()) {
                // objets simples entre les blocs de base (ModBlocks) et les machines, comme en 1.10.2
                if (i++ == ModBlocks.count()) ModItems.register(h);
                item(h, BLOCK_NAMES.get(b.getKey()), b.getValue().apply(b.getKey()));
            }
        });
        e.register(Registries.BLOCK_ENTITY_TYPE, ModBlockEntities::register);
        e.register(Registries.MENU, ModMenus::register);
        e.register(Registries.FEATURE, h -> h.register(rl("config_ore"), new com.newreactors.worldgen.ConfigOreFeature()));
        e.register(Registries.PLACEMENT_MODIFIER_TYPE, h -> h.register(rl("config_ore"), com.newreactors.worldgen.ConfigOrePlacement.TYPE));
        e.register(Registries.RECIPE_SERIALIZER, h -> h.register(rl("fuel_assembly"), com.newreactors.recipe.FuelAssemblyRecipe.SERIALIZER));
        e.register(Registries.CREATIVE_MODE_TAB, h -> h.register(rl("main"), CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.newreactors"))
                .icon(() -> new ItemStack(ModItems.YELLOWCAKE))
                .displayItems((params, out) -> TAB_ORDER.forEach(out::accept))
                .build()));
        e.register(NeoForgeRegistries.Keys.FLUID_TYPES, h -> {
            for (NRFluid f : ModFluids.DEFS) f.registerType(h);
        });
    }

    public static void onCapabilities(RegisterCapabilitiesEvent e) {
        ModBlockEntities.registerCapabilities(e);
        for (NRFluid f : ModFluids.DEFS) {
            e.registerItem(Capabilities.FluidHandler.ITEM, (stack, ctx) -> new NRBucket.Wrapper(stack), f.bucket);
        }
    }
}
