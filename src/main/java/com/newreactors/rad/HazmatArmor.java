package com.newreactors.rad;

import com.newreactors.core.Registration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;

/** Pièce NRBC : protection physique (fer) + blindage radiation quand les 4 pièces sont portées. */
public class HazmatArmor extends ArmorItem {

    public HazmatArmor(ArmorItem.Type type) {
        super(ArmorMaterials.IRON, type, new Properties().durability(type.getDurability(15)));
    }

    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean innerModel) {
        return Registration.rl("textures/models/armor/hazmat_layer_" + (innerModel ? 2 : 1) + ".png");
    }
}
