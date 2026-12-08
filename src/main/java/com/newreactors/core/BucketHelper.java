package com.newreactors.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Clic droit avec un conteneur de fluide sur un bloc à réservoir (machines, contrôleur, ports).
 * Plein -> remplit l'entrée ; vide -> vide la sortie. Le composant matière suit le seau ({@link NRBucket.Wrapper}).
 */
public final class BucketHelper {

    private BucketHelper() {}

    /** @return true si l'objet tenu est un conteneur de fluide (le GUI ne s'ouvre pas). */
    public static boolean interact(Level w, BlockPos pos, Player p, InteractionHand hand, ItemStack held, Direction side) {
        if (held.isEmpty() || FluidUtil.getFluidHandler(held.copyWithCount(1)).isEmpty()) return false;
        if (w.isClientSide) return true;
        IFluidHandler h = Caps.fluid(w, pos, side);
        if (h == null) return false;
        FluidStack contained = FluidUtil.getFluidContained(held).orElse(FluidStack.EMPTY);
        if (!FluidUtil.interactWithFluidHandler(p, hand, h) && !contained.isEmpty()) {
            // refus explicite : fluide non accepté ici, ou réservoir plein
            p.sendSystemMessage(Component.translatable("msg.newreactors.fluid_refused", contained.getHoverName()));
        }
        return true;
    }

    /** Seau plein correspondant à un fluide (eau, lave ou fluide du mod), vide si aucun. */
    public static ItemStack bucketOf(Fluid f) {
        return FluidUtil.getFilledBucket(new FluidStack(f, FluidType.BUCKET_VOLUME));
    }
}
