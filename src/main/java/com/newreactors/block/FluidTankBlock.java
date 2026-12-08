package com.newreactors.block;

import com.newreactors.core.*;
import com.newreactors.init.*;
import com.newreactors.material.MaterialNBT;
import com.newreactors.sim.chem.*;
import com.newreactors.sim.fluid.*;
import com.newreactors.sim.power.*;
import com.newreactors.sim.rad.*;
import com.newreactors.sim.reactor.*;
import com.newreactors.sim.material.MaterialData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import javax.annotation.Nullable;
import java.util.*;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/**
 * Réservoir vitré : on voit le fluide monter (rendu {@code client.FluidTankRenderer}). Seau ou conteneur au clic droit,
 * main vide = contenu dans le chat. Cassé, il garde son contenu (composant newreactors:fluid).
 */
public class FluidTankBlock extends NRTileBlock {

    private final FluidTransport.Carrier carrier;

    public FluidTankBlock(FluidTransport.Carrier carrier) {
        super(props(carrier), () -> ModBlockEntities.FLUID_TANK, true);
        this.carrier = carrier;
    }

    private static BlockBehaviour.Properties props(FluidTransport.Carrier c) {
        boolean neb = c == FluidTransport.Carrier.NEBRIUM;
        return BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(neb ? 6.0f : 3.0f, neb ? 30.0f : 10.0f)
                .sound(SoundType.GLASS).requiresCorrectToolForDrops().noOcclusion()
                .isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false)
                .isViewBlocking((s, l, p) -> false);
    }

    public FluidTransport.Carrier getCarrier() { return carrier; }

    @Override
    protected boolean activate(BlockState state, Level w, BlockPos pos, Player p, InteractionHand hand,
                               ItemStack held, Direction side) {
        if (!(w.getBlockEntity(pos) instanceof FluidTankTile tank)) return false;
        if (!held.isEmpty()) return BucketHelper.interact(w, pos, p, hand, held, side);
        if (!w.isClientSide) {
            FluidStack fs = tank.getFluid();
            if (fs.isEmpty()) {
                p.sendSystemMessage(Component.translatable("msg.newreactors.tank_empty", tank.capacity()));
            } else {
                p.sendSystemMessage(Component.translatable("msg.newreactors.tank_content",
                        fs.getHoverName(), fs.getAmount(), tank.capacity()));
            }
        }
        return true;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level w, BlockPos pos) {
        if (!(w.getBlockEntity(pos) instanceof FluidTankTile t)) return 0;
        return FluidTransport.comparator(t.getFluid().getAmount(), t.capacity());
    }

    /** Objet du réservoir : contenu en infobulle. */
    public static class TankItem extends BlockItem {
        public TankItem(Block block) { super(block, new Properties()); }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
            int cap = FluidTransport.capacity(((FluidTankBlock) getBlock()).carrier);
            FluidStack fs = stack.getOrDefault(NRComponents.FLUID, SimpleFluidContent.EMPTY).copy();
            tooltip.add(fs.isEmpty() ? Component.translatable("tooltip.newreactors.tank.empty", cap)
                    : Component.translatable("tooltip.newreactors.tank.content", fs.getHoverName(), fs.getAmount(), cap));
            tooltip.add(Component.translatable("tooltip.newreactors.tank.output"));
            tooltip.add(Component.translatable("tooltip.newreactors.tank.nebrium_ok"));
        }
    }
}
