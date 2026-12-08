package com.newreactors.core;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Manuel de l'ingénieur : clic droit = ouvre le livre (écran client, aucun menu serveur). */
public class ManualItem extends Item {

    /** Posé par le client au démarrage ; vide côté serveur dédié. */
    public static Runnable opener = () -> {};

    public ManualItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) opener.run();
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
