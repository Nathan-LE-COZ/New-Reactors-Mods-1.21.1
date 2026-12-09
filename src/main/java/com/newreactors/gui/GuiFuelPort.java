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

/**
 * Ports combustible : 8 emplacements du contrôleur à gauche, écran (palier, neufs, usés, corium, état) à droite.
 * Fond textures/gui/fuel_port.png (tools/gui_layouts.py, fuel_port_background).
 */
public class GuiFuelPort extends NRScreen<ContainerFuelPort> {

    private static final int W = 176, H = 166;
    /** Barre de titre claire de la texture : x 6..145, hachures ensuite. */
    private static final int TITLE_MAX = 145 - 8 - 1;
    private static final int TX = 93, TY = 24, LINE = 11;
    private final ContainerFuelPort c;

    public GuiFuelPort(ContainerFuelPort container, Inventory inv, Component title) {
        super(container, inv, title, 176, 166);
        this.c = container;
        this.imageWidth = W;
        this.imageHeight = H;
    }

    @Override
    protected void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        if (!GuiDraw.background("fuel_port", x, y, W, H)) {
            GuiDraw.rect(x, y, x + W, y + H, 0xFF000000);
            GuiDraw.rect(x + 1, y + 1, x + W - 1, y + H - 1, 0xFFC6C6C6);
            GuiDraw.rect(x + 89, y + 20, x + 170, y + 70, 0xFF1E2524);
        }
        GuiDraw.color(1f, 1f, 1f, 1f);
        GuiDraw.led(x + W - 14, y + 7, state());
    }

    /** 0 vide, 1 en production, 2 à l'arrêt ou déchets en attente, 3 non relié. */
    private int state() {
        if (!c.isLinked()) return 3;
        if (c.isOutput() && c.count(1) + c.count(2) > 0) return 2;
        if (c.isRunning()) return 1;
        return c.count(0) > 0 ? 2 : 0;
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        drawStringFit(title.getString(), 8, 7, TITLE_MAX, 0x404040, false);
        row(t("reactor"), c.isLinked() ? "MK" + (c.getTier() + 1) : "-", TY);
        row(t("fresh"), String.valueOf(c.count(0)), TY + LINE);
        row(t("spent"), String.valueOf(c.count(1)), TY + 2 * LINE);
        row(t("corium"), String.valueOf(c.count(2)), TY + 3 * LINE);
        String hint = I18n.get(c.isOutput() ? "gui.newreactors.fuel_port.hint_out" : "gui.newreactors.fuel_port.hint_in");
        drawStringFit(hint, 8, 65, 80, 0x404040, false);
        drawString(I18n.get("container.inventory"), 7, ContainerFuelPort.INV_TOP - 10, 0x383838);
    }

    private void row(String label, String value, int y) {
        drawString(label, TX, y, GuiDraw.LABEL);
        drawString(value, W - 10 - width(value), y, GuiDraw.VALUE);
    }

    private static String t(String key) { return I18n.get("gui.newreactors.info." + key); }
}
