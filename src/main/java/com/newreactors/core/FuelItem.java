package com.newreactors.core;

import com.newreactors.material.MaterialNBT;
import com.newreactors.sim.material.MaterialData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Assemblage combustible : données matière dans le composant newreactors:material. */
public class FuelItem extends Item {
    public FuelItem(Properties props) {
        super(props);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        MaterialData m = MaterialNBT.get(stack);
        tooltip.add(Component.translatable("tooltip.newreactors.enrichment", String.format("%.2f", m.getEnrichment())));
        tooltip.add(Component.translatable("tooltip.newreactors.purity", String.format("%.2f", m.getPurity() * 100.0)));
        tooltip.add(Component.translatable("tooltip.newreactors.burnup", String.format("%.1f", m.getBurnup())));
    }
}
