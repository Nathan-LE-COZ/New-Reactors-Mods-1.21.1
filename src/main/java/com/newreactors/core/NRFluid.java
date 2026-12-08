package com.newreactors.core;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Fluide ou gaz du mod : type, source, écoulement, bloc et seau. Enregistrés dans l'ordre des registres
 * (fluides, blocs, items, puis types de fluide), d'où les suppliers paresseux.
 * Textures : newreactors:block/fluids/&lt;name&gt;_still / _flow. Gaz : écoulement inversé ({@link GasFluid}).
 */
public class NRFluid {

    public final String name;
    public final boolean gaseous;
    public final int density;
    public final int color;

    public FluidType type;
    public BaseFlowingFluid.Source source;
    public BaseFlowingFluid.Flowing flowing;
    public LiquidBlock block;
    public NRBucket bucket;

    private final BaseFlowingFluid.Properties props;

    public NRFluid(String name, boolean gaseous, int density, int color) {
        this.name = name;
        this.gaseous = gaseous;
        this.density = density;
        this.color = color;
        this.props = new BaseFlowingFluid.Properties(() -> type, () -> source, () -> flowing)
                .bucket(() -> bucket).block(() -> block)
                .tickRate(gaseous ? 5 : 10).slopeFindDistance(4).levelDecreasePerBlock(1);
    }

    public ResourceLocation id() { return Registration.rl(name); }

    public void registerFluids(RegisterEvent.RegisterHelper<Fluid> h) {
        source = gaseous ? new GasFluid.Source(props) : new BaseFlowingFluid.Source(props);
        flowing = gaseous ? new GasFluid.Flowing(props) : new BaseFlowingFluid.Flowing(props);
        h.register(id(), source);
        h.register(Registration.rl("flowing_" + name), flowing);
    }

    public void registerBlock(RegisterEvent.RegisterHelper<Block> h) {
        block = new LiquidBlock(source, BlockBehaviour.Properties.of()
                .mapColor(MapColor.WATER).replaceable().noCollission().strength(100.0f)
                .pushReaction(PushReaction.DESTROY).noLootTable().liquid()
                .instrument(NoteBlockInstrument.BASEDRUM));
        h.register(id(), block);
    }

    public void registerItem(RegisterEvent.RegisterHelper<Item> h) {
        bucket = new NRBucket(source, new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1));
        h.register(Registration.rl(name + "_bucket"), bucket);
    }

    public void registerType(RegisterEvent.RegisterHelper<FluidType> h) {
        type = new FluidType(FluidType.Properties.create()
                .density(density)
                .viscosity(gaseous ? 200 : 1000)
                .temperature(name.contains("steam") ? 373 : name.contains("nebrium") ? 1300 : 300)
                .canSwim(!gaseous).canDrown(!gaseous)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY));
        h.register(id(), type);
    }
}
