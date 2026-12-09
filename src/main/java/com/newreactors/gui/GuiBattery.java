package com.newreactors.gui;

import com.newreactors.block.BatteryTile;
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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * GUI batterie, charte commune (docs/GUI_STYLE.md) : cadre biseauté gris clair, écran sombre, jauge d'énergie
 * orange graduée par quarts, LED d'état. Fond dessiné par le code (pas de texture dédiée).
 */
public class GuiBattery extends NRScreen<ContainerBattery> {

    private static final int W = 176, H = 92;
    private static final int GAUGE_X = 10, GAUGE_Y = 22, GAUGE_H = 60;
    private final ContainerBattery c;

    public GuiBattery(ContainerBattery container, Inventory inv, Component title) {
        super(container, inv, title, 176, 166);
        this.c = container;
        this.imageWidth = W;
        this.imageHeight = H;
    }

    @Override
    protected void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
        if (GuiDraw.in(mouseX, mouseY, leftPos, topPos, GAUGE_X, GAUGE_Y, 12, GAUGE_H)) {
            drawHoveringText(Arrays.asList(I18n.get("gui.newreactors.battery.energy"),
                    c.isCreative() ? I18n.get("gui.newreactors.battery.infinite")
                            : Fmt.f("%,d / %,d RF", c.getEnergy(), BatteryTile.CAPACITY)), mouseX, mouseY);
        }
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        if (!GuiDraw.background("battery", x, y, W, H)) drawFallback(x, y);
        double frac = c.isCreative() ? 1.0 : c.getEnergy() / (double) BatteryTile.CAPACITY;
        GuiDraw.gauge(x + GAUGE_X, y + GAUGE_Y, GAUGE_H, GuiLayouts.SPR_FILL_ENERGY_U, frac, -1);
        GuiDraw.color(1f, 1f, 1f, 1f);
        GuiDraw.led(x + W - 14, y + 7, state());
    }

    /** Fond dessiné par le code quand textures/gui/battery.png n'existe pas. */
    private void drawFallback(int x, int y) {
        // cadre biseauté (gris clair, arêtes claires en haut à gauche, sombres en bas à droite)
        GuiDraw.rect(x, y, x + W, y + H, 0xFF000000);
        GuiDraw.rect(x + 1, y + 1, x + W - 1, y + H - 1, 0xFFC6C6C6);
        GuiDraw.rect(x + 1, y + 1, x + W - 2, y + 2, 0xFFFFFFFF);
        GuiDraw.rect(x + 1, y + 1, x + 2, y + H - 2, 0xFFFFFFFF);
        GuiDraw.rect(x + 2, y + H - 2, x + W - 1, y + H - 1, 0xFF555555);
        GuiDraw.rect(x + W - 2, y + 2, x + W - 1, y + H - 1, 0xFF555555);
        // écran de télémétrie
        inset(x + 28, y + 20, W - 36, 64, 0xFF1E2524);
        // cadre de jauge
        inset(x + GAUGE_X, y + GAUGE_Y - 2, 12, GAUGE_H + 4, 0xFF1E2524);
    }

    /** Zone enfoncée : bord sombre en haut à gauche, clair en bas à droite. */
    private static void inset(int x, int y, int w, int h, int fill) {
        GuiDraw.rect(x, y, x + w, y + h, 0xFFFFFFFF);
        GuiDraw.rect(x, y, x + w - 1, y + h - 1, 0xFF373737);
        GuiDraw.rect(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    /** 0 vide, 1 en charge / décharge, 2 en attente (rien ne passe). */
    private int state() {
        if (c.isCreative()) return 1;
        if (c.getIn() > 0 || c.getOut() > 0) return 1;
        return c.getEnergy() <= 0 ? 0 : 2;
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        String title = I18n.get(c.isCreative() ? "block.newreactors.creative_battery" : "block.newreactors.battery");
        drawStringFit(title, 8, 7, 136, 0x404040, false); // barre claire x 6..145
        int tx = 33, ty = 25, line = 11;
        if (c.isCreative()) {
            row(I18n.get("gui.newreactors.battery.charge"), I18n.get("gui.newreactors.battery.infinite"), tx, ty);
        } else {
            int pct = (int) Math.floor(100.0 * c.getEnergy() / BatteryTile.CAPACITY);
            row(I18n.get("gui.newreactors.battery.charge"),
                    GuiDraw.compact(c.getEnergy()) + " / " + GuiDraw.compact(BatteryTile.CAPACITY) + " (" + pct + " %)", tx, ty);
        }
        row(I18n.get("gui.newreactors.battery.in"), GuiDraw.compact(c.getIn()) + " RF/t", tx, ty + line);
        row(I18n.get("gui.newreactors.battery.out"), GuiDraw.compact(c.getOut()) + " RF/t", tx, ty + 2 * line);
        int net = c.getIn() - c.getOut();
        String eta;
        if (c.isCreative()) {
            eta = "-";
        } else if (net > 0) {
            eta = I18n.get("gui.newreactors.battery.full_in", GuiDraw.duration((BatteryTile.CAPACITY - c.getEnergy()) / net));
        } else if (net < 0) {
            eta = I18n.get("gui.newreactors.battery.empty_in", GuiDraw.duration(c.getEnergy() / -net));
        } else {
            eta = I18n.get(c.getEnergy() > 0 ? "gui.newreactors.battery.idle" : "gui.newreactors.battery.no_source");
        }
        drawStringFit(eta, tx, ty + 3 * line + 4, W - tx - 12, GuiDraw.STATE_COLORS[state()], false);
    }

    private void row(String label, String value, int x, int y) {
        drawString(label, x, y, GuiDraw.LABEL);
        drawString(value, W - 10 - width(value), y, GuiDraw.VALUE);
    }
}
