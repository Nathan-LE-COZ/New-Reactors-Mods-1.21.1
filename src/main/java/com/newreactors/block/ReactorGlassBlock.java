package com.newreactors.block;

import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Verre de réacteur : hublot accepté partout dans la coque. Les faces entre deux verres ne sont pas dessinées.
 * Rendu découpé : render_type cutout dans le modèle. Lâche le bloc (loot table, sans toucher de soie).
 */
public class ReactorGlassBlock extends TransparentBlock {

    public ReactorGlassBlock() {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(5.0f, 15.0f).sound(SoundType.GLASS)
                .requiresCorrectToolForDrops().noOcclusion()
                .isValidSpawn((s, l, p, e) -> false).isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    }
}
