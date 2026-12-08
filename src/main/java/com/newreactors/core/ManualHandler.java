package com.newreactors.core;

import com.newreactors.init.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Donne le Manuel de l'ingénieur à la première connexion du joueur (flag dans les données persistantes). */
public class ManualHandler {

    private static final String GIVEN_KEY = "nr_manual_given";

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        Player p = event.getEntity();
        if (p.level().isClientSide || !NRConfig.giveManualOnFirstJoin()) return;
        CompoundTag data = p.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.getBoolean(GIVEN_KEY)) return;
        persisted.putBoolean(GIVEN_KEY, true);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
        ItemStack book = new ItemStack(ModItems.ENGINEER_MANUAL);
        if (!p.getInventory().add(book)) p.drop(book, false);
        p.sendSystemMessage(Component.translatable("msg.newreactors.manual_given"));
    }
}
