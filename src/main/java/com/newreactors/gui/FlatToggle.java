package com.newreactors.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Bascule avec libellé à gauche et curseur coloré à droite. */
public class FlatToggle extends NRButton {

    public boolean on;

    public FlatToggle(int id, int x, int y, int width, String label) {
        super(id, x, y, width, 12, label);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
        g.blit(FlatButton.SPRITES, getX() + width - 18, getY() + 2, GuiLayouts.SPR_TOGGLE_U,
                on ? GuiLayouts.SPR_TOGGLE_ON_V : GuiLayouts.SPR_TOGGLE_OFF_V, 16, 8);
        int color = !active ? 0xA0A7A2 : isHovered() ? 0xB5E5D2 : GuiDraw.VALUE;
        g.drawString(Minecraft.getInstance().font, getMessage().getString(), getX() + 2, getY() + 2, 0xFF000000 | color, false);
    }
}
