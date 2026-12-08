package com.newreactors.core;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/**
 * Clé d'ingénieur : accroupi + clic droit sur un bloc New Reactors = démontage immédiat.
 * Le bloc est lâché avec son contenu (inventaire de la machine ou du contrôleur).
 */
public class WrenchItem extends Item {

    public WrenchItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        Level level = ctx.getLevel();
        Block block = level.getBlockState(ctx.getClickedPos()).getBlock();
        if (!NewReactors.MODID.equals(BuiltInRegistries.BLOCK.getKey(block).getNamespace())) return InteractionResult.PASS;
        if (!level.isClientSide) level.destroyBlock(ctx.getClickedPos(), true, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
