package com.newreactors.gear;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Supplier;

/** Pièce d'armure booster en Nébrium : effet propre à la pièce, bonus de set à 4/4 (NebriumBonus). */
public class NebriumArmor extends ArmorItem {

    /** Ordre NebriumBonus : casque, plastron, jambières, bottes. */
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Joueur local (infobulle), fourni par le client ; null côté serveur. */
    public static Supplier<Player> clientPlayer = () -> null;

    public NebriumArmor(ArmorItem.Type type) {
        super(NebriumGear.armor(), type, new Properties().durability(type.getDurability(50)));
    }

    private static boolean[] worn(Player p) {
        boolean[] w = new boolean[4];
        for (int i = 0; i < 4; i++) w[i] = p.getItemBySlot(SLOTS[i]).getItem() instanceof NebriumArmor;
        return w;
    }

    /** Pour chaque pièce portée : seule la 1re pièce portée applique les effets, une fois par tick. */
    @Override
    public void inventoryTick(ItemStack stack, Level world, Entity entity, int slot, boolean selected) {
        if (world.isClientSide || !(entity instanceof Player player)) return;
        if (player.getItemBySlot(getEquipmentSlot()) != stack) return;
        boolean[] w = worn(player);
        int first = 0;
        while (first < 4 && !w[first]) first++;
        if (first >= 4 || getEquipmentSlot() != SLOTS[first]) return;
        for (NebriumBonus.Effect e : NebriumBonus.effects(w)) {
            var potion = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.withDefaultNamespace(e.potion));
            if (potion.isEmpty()) continue;
            MobEffectInstance cur = player.getEffect(potion.get());
            if (cur != null && cur.getAmplifier() > e.amplifier) continue;       // ne pas écraser un effet plus fort
            if (cur != null && cur.getAmplifier() == e.amplifier && cur.getDuration() > NebriumBonus.REFRESH_BELOW) continue;
            player.addEffect(new MobEffectInstance(potion.get(), NebriumBonus.DURATION, e.amplifier, true, false));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        int i = 0;
        while (i < 4 && SLOTS[i] != getEquipmentSlot()) i++;
        tooltip.add(Component.translatable("tooltip.newreactors.nebrium_armor",
                Component.translatable("effect.newreactors." + NebriumBonus.PIECE_KEY[i])));
        int n = 0;
        Player player = clientPlayer.get();
        if (player != null) for (boolean b : worn(player)) if (b) n++;
        tooltip.add(Component.translatable("tooltip.newreactors.nebrium_set", n));
    }
}
