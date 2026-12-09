package com.newreactors.gui;

import com.newreactors.core.NRFluids;
import com.newreactors.core.Registration;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Collections;
import java.util.List;

/** Extracteur : filtre 3×3 à gauche, écran (mode, face avant, débit) et bouton liste blanche / noire à droite. */
public class GuiExtractor extends NRScreen<ContainerExtractor> {

    private static final int W = 176, H = 174, TX = 78, TY = 24, LINE = 11;
    private static final String[] FACES = {"down", "up", "north", "south", "west", "east"};
    private final ContainerExtractor c;
    private FlatButton mode;

    public GuiExtractor(ContainerExtractor container, Inventory inv, Component title) {
        super(container, inv, title, 176, 166);
        this.c = container;
        this.imageWidth = W;
        this.imageHeight = H;
    }

    @Override
    protected void initGui() {
        mode = new FlatButton(ContainerExtractor.BTN_MODE, leftPos + 74, topPos + 64, 96, "", 0);
        add(mode);
    }


    @Override
    protected void drawScreen(int mouseX, int mouseY, float partialTicks) {
        mode.setText(I18n.get(c.isWhitelist() ? "gui.newreactors.extractor.whitelist" : "gui.newreactors.extractor.blacklist"));
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        if (!GuiDraw.background("item_extractor", x, y, W, H)) {
            GuiDraw.rect(x, y, x + W, y + H, 0xFF000000);
            GuiDraw.rect(x + 1, y + 1, x + W - 1, y + H - 1, 0xFFC6C6C6);
            GuiDraw.rect(x + 74, y + 20, x + 170, y + 60, 0xFF1E2524);
        }
        GuiDraw.color(1f, 1f, 1f, 1f);
        GuiDraw.led(x + W - 14, y + 7, c.getMoved() > 0 ? 1 : 2);
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        drawStringFit(I18n.get("block.newreactors.item_extractor"), 8, 7, 136, 0x404040, false);
        row(I18n.get("gui.newreactors.extractor.mode"),
                I18n.get(c.isWhitelist() ? "gui.newreactors.extractor.only" : "gui.newreactors.extractor.except"), TY);
        row(I18n.get("gui.newreactors.extractor.front"), I18n.get("gui.newreactors.face." + FACES[Math.max(0, Math.min(5, c.getFace()))]), TY + LINE);
        row(I18n.get("gui.newreactors.extractor.moved"), c.getMoved() + " / " + com.newreactors.block.ItemExtractorTile.BATCH, TY + 2 * LINE);
        drawString(I18n.get("container.inventory"), 7, ContainerExtractor.INV_TOP - 10, 0x383838);
    }

    private void row(String label, String value, int y) {
        drawString(label, TX, y, GuiDraw.LABEL);
        drawString(value, W - 10 - width(value), y, GuiDraw.VALUE);
    }
}
