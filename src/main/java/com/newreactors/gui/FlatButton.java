package com.newreactors.gui;

import com.newreactors.core.Registration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Bouton plat de la charte GUI (14 px de haut) : fond tiré de gui_sprites.png (normal / survol / désactivé),
 * puce de couleur optionnelle à gauche (bleu = entrée, orange = sortie, rouge = SCRAM…).
 */
public class FlatButton extends NRButton {

    public static final ResourceLocation SPRITES = Registration.rl("textures/gui/gui_sprites.png");
    public static final int HEIGHT = 14;

    /** Couleur de la puce (0xRRGGBB), 0 = pas de puce. */
    public int chip;
    public boolean danger;

    public FlatButton(int id, int x, int y, int width, String text, int chip) {
        super(id, x, y, width, HEIGHT, text);
        this.chip = chip;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
        int state = !active ? 2 : isHovered() ? 1 : 0;
        int v = (danger ? GuiLayouts.SPR_DANGER_V : GuiLayouts.SPR_BTN_V)[state];
        int x = getX(), y = getY();
        int half = width / 2;
        g.blit(SPRITES, x, y, 0, v, half, HEIGHT);
        g.blit(SPRITES, x + half, y, 200 - (width - half), v, width - half, HEIGHT);
        int textLeft = x;
        if (chip != 0) {
            g.fill(x + 3, y + 3, x + 6, y + 11, 0xFF000000 | chip);
            textLeft += 5;
        }
        Font fr = Minecraft.getInstance().font;
        int color = !active ? 0x343B37 : danger ? 0xFFF4E8 : 0x202824;
        String s = getMessage().getString();
        int areaW = x + width - textLeft;
        g.drawString(fr, s, textLeft + (areaW - fr.width(s)) / 2, y + 3, 0xFF000000 | color, false);
    }
}
