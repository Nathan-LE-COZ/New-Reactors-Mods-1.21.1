package com.newreactors.gear;

import com.newreactors.core.Registration;
import com.newreactors.init.ModItems;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.EnumMap;
import java.util.List;

/**
 * Matériaux Nébrium : outils au-dessus du diamant (niveau netherite), armure plus solide que le diamant.
 * Valeurs à équilibrer en jeu.
 */
public final class NebriumGear {

    /** 3000 utilisations, vitesse 16 (diamant 8), +6 dégâts (diamant 3), enchantabilité 18. */
    public static final Tier TOOL = new Tier() {
        @Override public int getUses() { return 3000; }
        @Override public float getSpeed() { return 16.0f; }
        @Override public float getAttackDamageBonus() { return 6.0f; }
        @Override public TagKey<Block> getIncorrectBlocksForDrops() { return INCORRECT; }
        @Override public int getEnchantmentValue() { return 18; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(ModItems.NEBRIUM_INGOT); }
    };

    /** Matériau d'armure (textures newreactors:textures/models/armor/nebrium_layer_{1,2}.png). */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> ARMOR =
            DeferredHolder.create(Registries.ARMOR_MATERIAL, Registration.rl("nebrium"));

    /** Blocs que le Nébrium ne récolte pas (tag vide par défaut : tout se récolte). */
    public static final TagKey<Block> INCORRECT = TagKey.create(Registries.BLOCK, Registration.rl("incorrect_for_nebrium_tool"));

    private NebriumGear() {}

    /** Protections bottes/jambières/plastron/casque 4/7/9/4 (diamant 3/6/8/3), robustesse 4. */
    public static void registerArmor(RegisterEvent.RegisterHelper<ArmorMaterial> h) {
        h.register(ARMOR.getId(), new ArmorMaterial(Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
            m.put(ArmorItem.Type.BOOTS, 4);
            m.put(ArmorItem.Type.LEGGINGS, 7);
            m.put(ArmorItem.Type.CHESTPLATE, 9);
            m.put(ArmorItem.Type.HELMET, 4);
            m.put(ArmorItem.Type.BODY, 11);
        }), 18, SoundEvents.ARMOR_EQUIP_DIAMOND, () -> Ingredient.of(ModItems.NEBRIUM_INGOT),
                List.of(new ArmorMaterial.Layer(ARMOR.getId())), 4.0f, 0.0f));
    }

    /** Outil selon le suffixe du nom : pickaxe, axe, shovel, sword, hoe. */
    public static Item tool(String name) {
        if (name.endsWith("_pickaxe")) return new Pickaxe();
        if (name.endsWith("_axe")) return new Axe();
        if (name.endsWith("_shovel")) return new Shovel();
        if (name.endsWith("_sword")) return new Sword();
        return new Hoe();
    }

    private static Item.Properties props(float damage, float speed) {
        return new Item.Properties().attributes(DiggerItem.createAttributes(TOOL, damage, speed));
    }

    static void toolTip(List<Component> tooltip) {
        tooltip.add(Component.translatable("tooltip.newreactors.nebrium_tool"));
    }

    static final class Pickaxe extends PickaxeItem {
        Pickaxe() { super(TOOL, props(1.0f, -2.8f)); }
        @Override
        public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { toolTip(t); }
    }

    static final class Axe extends AxeItem {
        Axe() { super(TOOL, props(12.0f, -3.0f)); }
        @Override
        public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { toolTip(t); }
    }

    static final class Shovel extends ShovelItem {
        Shovel() { super(TOOL, props(1.5f, -3.0f)); }
        @Override
        public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) { toolTip(t); }
    }

    static final class Hoe extends HoeItem {
        Hoe() { super(TOOL, props(-6.0f, 0.0f)); }
    }

    /** Épée : enflamme la cible 4 s (Nébrium à haute capacité thermique). */
    static final class Sword extends SwordItem {
        Sword() { super(TOOL, new Item.Properties().attributes(SwordItem.createAttributes(TOOL, 3, -2.4f))); }

        @Override
        public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
            target.igniteForSeconds(4);
            return super.hurtEnemy(stack, target, attacker);
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
            t.add(Component.translatable("tooltip.newreactors.nebrium_sword"));
        }
    }

    /** Holder du matériau pour ArmorItem. */
    static Holder<ArmorMaterial> armor() { return ARMOR; }
}
