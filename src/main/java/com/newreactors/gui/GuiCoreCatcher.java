package com.newreactors.gui;

import com.newreactors.sim.reactor.ReactorAuxRules;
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
 * Core catcher MK3 : 4 slots de corium à gauche, écran de télémétrie du cœur à droite, inventaire en bas.
 * Fond textures/gui/core_catcher.png (tools/gui_layouts.py, core_catcher_background).
 */
public class GuiCoreCatcher extends NRScreen<ContainerCoreCatcher> {

    private static final int W = 176, H = 166;
    private static final int TX = 60, TY = 24, LINE = 11;
    private final ContainerCoreCatcher c;

    public GuiCoreCatcher(ContainerCoreCatcher container, Inventory inv, Component title) {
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
        if (!GuiDraw.background("core_catcher", x, y, W, H)) {
            GuiDraw.rect(x, y, x + W, y + H, 0xFF000000);
            GuiDraw.rect(x + 1, y + 1, x + W - 1, y + H - 1, 0xFFC6C6C6);
            GuiDraw.rect(x + 56, y + 20, x + 170, y + 70, 0xFF1E2524);
        }
        GuiDraw.color(1f, 1f, 1f, 1f);
        GuiDraw.led(x + W - 14, y + 7, state());
    }

    /** 0 vide, 1 corium récupérable, 2 corium en refroidissement, 3 réacteur absent. */
    private int state() {
        if (!c.isLinked()) return 3;
        if (c.coriumCount() == 0) return 0;
        return c.canExtract() ? 1 : 2;
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        drawStringFit(I18n.get("block.newreactors.core_catcher"), 8, 7, 136, 0x404040, false);
        row(t("corium"), c.coriumCount() + " / " + ReactorAuxRules.CATCHER_SLOTS * 64, TY);
        row(t("heat"), c.isLinked() ? String.format("%.1f %%", c.getHeat10() / 10.0) : "-", TY + LINE);
        row(t("core_temp"), c.isLinked() ? c.getTemp() + " °C" : "-", TY + 2 * LINE);
        String msg;
        if (!c.isLinked()) msg = t("reactor_invalid");
        else if (c.coriumCount() == 0) msg = t("catcher_ready");
        else if (c.canExtract()) msg = t("corium_extractable");
        else msg = t("corium_cooling", (int) ReactorAuxRules.CORIUM_EXTRACT_MAX_HEAT);
        drawStringFit(msg, TX, TY + 3 * LINE + 2, W - TX - 10, GuiDraw.STATE_COLORS[state()], false);
        drawString(I18n.get("container.inventory"), 7, ContainerCoreCatcher.INV_TOP - 10, 0x383838);
    }

    private void row(String label, String value, int y) {
        drawString(label, TX, y, GuiDraw.LABEL);
        drawString(value, W - 10 - width(value), y, GuiDraw.VALUE);
    }

    private static String t(String key, Object... args) { return I18n.get("gui.newreactors.info." + key, args); }
}
