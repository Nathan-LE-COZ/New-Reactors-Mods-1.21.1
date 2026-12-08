package com.newreactors.rad;

import com.newreactors.sim.rad.RadiationModel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Compteur Geiger (débit ambiant), dosimètre (dose cumulée), comprimés d'iodure (protection). */
public class RadiationTool extends Item {

    public enum Kind { GEIGER, DOSIMETER, IODINE }

    private final Kind kind;

    public RadiationTool(Kind kind) {
        super(new Item.Properties().stacksTo(kind == Kind.IODINE ? 16 : 1));
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (world.isClientSide) return InteractionResultHolder.success(stack);
        switch (kind) {
            case GEIGER -> player.sendSystemMessage(Component.translatable("msg.newreactors.geiger",
                    String.format("%.1f", RadiationHandler.totalRate(player)), RadiationHandler.mainSource(player)));
            case DOSIMETER -> player.sendSystemMessage(Component.translatable("msg.newreactors.dosimeter",
                    String.format("%.1f", RadiationHandler.dose(player)),
                    String.format("%.0f", Math.ceil(RadiationModel.minutesToRecover(RadiationHandler.dose(player))))));
            case IODINE -> {
                RadiationHandler.data(player).putInt(RadiationHandler.IODINE_KEY, RadiationHandler.IODINE_TICKS);
                stack.consume(1, player);
                player.sendSystemMessage(Component.translatable("msg.newreactors.iodine"));
            }
        }
        return InteractionResultHolder.success(stack);
    }
}
