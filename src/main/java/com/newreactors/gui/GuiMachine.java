package com.newreactors.gui;

import com.newreactors.material.MaterialNBT;
import com.newreactors.sim.chem.ChemEngine;
import com.newreactors.sim.chem.MachineType;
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
 * GUI machine, charte commune (docs/GUI_STYLE.md) : en-tête + LED, zone process (slots, flèche, %),
 * télémétrie, rack de jauges, boutons E/S et inventaire. PUREX a une disposition dédiée.
 * Fond par machine : textures/gui/machine_&lt;id&gt;.png ; positions : GuiLayouts (généré).
 */
public class GuiMachine extends NRScreen<ContainerMachine> {

    private static final int TEX_SIZE = 256;
    private static final int CHIP_IN = 0x3399FF, CHIP_OUT = 0xE6962E;
    private final ContainerMachine container;
    private final MachineType type;
    private final GuiLayouts.Machine layout;
    private final boolean purex;
    private final ResourceLocation tex;
    private FlatButton btnIn, btnOut;

    public GuiMachine(ContainerMachine container, Inventory inv, Component title) {
        super(container, inv, title, 176, 166);
        this.container = container;
        this.type = container.getMachineType();
        this.layout = container.getLayout();
        this.tex = Registration.rl("textures/gui/machine_" + type.id + ".png");
        this.purex = "purex".equals(type.id);
        this.imageWidth = purex ? GuiLayouts.PUREX_W : GuiLayouts.MACHINE_W;
        this.imageHeight = purex ? GuiLayouts.PUREX_H : GuiLayouts.MACHINE_H;
    }

    @Override
    protected void initGui() {
        int y = topPos + (purex ? GuiLayouts.P_CONTROL_Y : GuiLayouts.CONTROL_Y);
        int width = purex ? 99 : 49;
        btnIn = new FlatButton(ContainerMachine.BTN_FACE_IN, leftPos + 5, y, width, "", purex ? 0 : CHIP_IN);
        btnOut = new FlatButton(ContainerMachine.BTN_FACE_OUT, leftPos + (purex ? 107 : 56), y, width, "", purex ? 0 : CHIP_OUT);
        add(btnIn);
        add(btnOut);
    }

    @Override
    protected void updateScreen() {
        String in = GuiReactor.faceName(container.getFaceIn()), out = GuiReactor.faceName(container.getFaceOut());
        btnIn.setText(I18n.get("gui.newreactors.face_in" + (purex ? "" : "_short"), in));
        btnOut.setText(I18n.get("gui.newreactors.face_out" + (purex ? "" : "_short"), out));
        btnIn.tooltip = I18n.get("gui.newreactors.face_in.tip", in);
        btnOut.tooltip = I18n.get("gui.newreactors.face_out.tip", out);
    }


    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        GuiDraw.color(1f, 1f, 1f, 1f);
        GuiDraw.bind(tex);
        GuiDraw.blitSized(leftPos, topPos, 0, 0, imageWidth, imageHeight, TEX_SIZE, TEX_SIZE);

        double progress = container.getProgressFraction();
        if (purex) {
            int[] bar = GuiLayouts.P_BAR;
            int width = (int) Math.round((bar[2] - 2) * progress);
            if (width > 0) {
                int x = leftPos + bar[0] + 1, y = topPos + bar[1] + 1;
                GuiDraw.rect(x, y, x + width, y + bar[3] - 1, 0xFF8EE5B9);
            }
        } else {
            GuiDraw.bind(FlatButton.SPRITES);
            int w = (int) (24 * progress);
            if (w > 0) GuiDraw.blit(leftPos + layout.arrowX, topPos + layout.arrowY,
                    GuiLayouts.SPR_ARROW_U, GuiLayouts.SPR_ARROW_V, w, 16);
        }

        for (int i = 0; i < layout.gauges.length; i++) {
            int src = layout.gauges[i], fx = leftPos + layout.gaugeX[i];
            boolean energy = src == GuiLayouts.SRC_ENERGY;
            int fill = energy ? GuiLayouts.SPR_FILL_ENERGY_U : GuiLayouts.SPR_FILL_FLUID_U;
            int tint = energy ? -1 : GuiDraw.fluidColor(container.getFluidId(src));
            int y = purex ? GuiLayouts.P_GAUGE_Y : GuiLayouts.FILL_Y0;
            int height = purex ? GuiLayouts.P_GAUGE_H : GuiLayouts.FILL_H;
            GuiDraw.gauge(fx, topPos + y, height, fill, gaugeFraction(src), tint);
        }
        GuiDraw.led(leftPos + (purex ? GuiLayouts.P_LED_X : 160), topPos + 7, container.getStatusOrdinal());
    }

    private double gaugeFraction(int src) {
        return src == GuiLayouts.SRC_ENERGY
                ? container.getEnergy() / (double) Math.max(1, container.getEnergyMax())
                : container.getTankAmount(src) / (double) Math.max(1, container.getTile().getTankCapacity());
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        drawStringFit(I18n.get("gui.newreactors.machine." + type.id), 18, 6, purex ? 125 : 120, 0xFFFFFF, false); // titre x 13..140 (PUREX 145)
        String pct = String.format("%.0f %%", container.getProgressFraction() * 100);
        int st = Math.max(0, Math.min(3, container.getStatusOrdinal()));
        if (purex) {
            drawPurexForeground(pct, st);
            return;
        }
        centered(pct, layout.arrowX + 12, 60, GuiDraw.VALUE);

        screenLine(0, I18n.get("gui.newreactors.scr.state"), I18n.get("gui.newreactors.state." + st), GuiDraw.STATE_COLORS[st]);
        String[] l2 = line2();
        screenLine(1, l2[0], l2[1], GuiDraw.VALUE);
        screenLine(2, I18n.get("gui.newreactors.scr.cycle"), GuiDraw.duration(container.getRemainingTicks()), GuiDraw.VALUE);
    }

    private void drawPurexForeground(String progress, int state) {
        String status = I18n.get("gui.newreactors.state." + state);
        // case sombre de l'état : x 162..203 de la texture PUREX, LED comprise
        drawStringFit(status, GuiLayouts.P_LED_X - 4, 6, GuiLayouts.P_LED_X - 4 - 164, GuiDraw.STATE_COLORS[state], true);
        drawString(I18n.get("gui.newreactors.io.input"), 12, 25, 0x8BBDFF);
        drawString(I18n.get("gui.newreactors.io.outputs"), 99, 23, 0xF2BC64);
        centered(progress, 66, 46, GuiDraw.VALUE);
        centered(I18n.get("gui.newreactors.progress"), 66, 78, GuiDraw.LABEL);
        for (int i = 0; i < layout.gauges.length; i++) {
            String pct = Math.round(gaugeFraction(layout.gauges[i]) * 100) + "%";
            centered(pct, layout.gaugeX[i] + 6, 79, GuiDraw.VALUE);
        }
        metric(5, I18n.get("gui.newreactors.scr.tbp"), ChemEngine.TBP_PER_PUREX_MB + " mB", GuiDraw.VALUE);
        metric(107, I18n.get("gui.newreactors.scr.cycle"), GuiDraw.duration(container.getRemainingTicks()), GuiDraw.STATE_COLORS[1]);
        drawString(I18n.get("container.inventory"), 7, 144, 0x383838);
    }

    private void centered(String text, int x, int y, int color) {
        drawString(text, x - width(text) / 2, y, color);
    }

    private void metric(int x, String label, String value, int color) {
        drawString(label, x + 8, 100, GuiDraw.LABEL);
        drawString(value, x + 8, 111, color);
    }

    private void screenLine(int i, String label, String value, int color) {
        int y = GuiLayouts.SCREEN_LINES_Y[i];
        drawString(label, 9, y, GuiDraw.LABEL);
        drawString(value, 100 - width(value), y, color);
    }

    /** 2e ligne de l'écran, propre à la machine. */
    private String[] line2() {
        switch (layout.line2) {
            case GuiLayouts.LINE_TBP:
                return new String[] {I18n.get("gui.newreactors.scr.tbp"), ChemEngine.TBP_PER_PUREX_MB + " mB"};
            case GuiLayouts.LINE_ACID:
                return new String[] {I18n.get("gui.newreactors.scr.acid"), ChemEngine.ACID_PER_CRUSHED_MB + " mB"};
            case GuiLayouts.LINE_HF:
                return new String[] {I18n.get("gui.newreactors.scr.hf"), ChemEngine.HF_PER_YELLOWCAKE_MB + " mB"};
            case GuiLayouts.LINE_ENRICH:
                return new String[] {I18n.get("gui.newreactors.scr.enrich"),
                        String.format("%.1f %%", container.getTile().getTier().maxEnrichment)};
            case GuiLayouts.LINE_BURNUP: {
                ItemStack s = container.getSlot(0).getItem();
                return new String[] {I18n.get("gui.newreactors.scr.burnup"),
                        s.isEmpty() ? "-" : String.format("%.1f", MaterialNBT.get(s).getBurnup())};
            }
            default: {
                int pct = (int) Math.round(100.0 * container.getEnergy() / Math.max(1, container.getEnergyMax()));
                return new String[] {I18n.get("gui.newreactors.scr.energy"), pct + " %"};
            }
        }
    }

    @Override
    protected void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);
        List<String> tip = null;
        int iconY = purex ? GuiLayouts.P_ICON_Y : GuiLayouts.ICON_Y;
        int gaugeEnd = purex ? 89 : GuiLayouts.GAUGE_Y1;
        for (int i = 0; i < layout.gauges.length && tip == null; i++) {
            if (!GuiDraw.in(mouseX, mouseY, leftPos, topPos, layout.gaugeX[i], iconY, 12, gaugeEnd - iconY + 1)) continue;
            int src = layout.gauges[i];
            if (src == GuiLayouts.SRC_ENERGY) {
                tip = Collections.singletonList(I18n.get("gui.newreactors.energy", container.getEnergy(), container.getEnergyMax()));
            } else {
                String name = GuiDraw.fluidName(container.getFluidId(src));
                String key = src == GuiLayouts.SRC_IN ? "gui.newreactors.tank_in" : src == GuiLayouts.SRC_OUT ? "gui.newreactors.tank_out" : "gui.newreactors.tank_tails";
                tip = java.util.Arrays.asList(I18n.get(key) + " : " + (name == null ? I18n.get("gui.newreactors.empty") : name),
                        container.getTankAmount(src) + " / " + container.getTile().getTankCapacity() + " mB");
            }
        }
        if (tip == null && GuiDraw.in(mouseX, mouseY, leftPos, topPos, purex ? GuiLayouts.P_LED_X : 160, 7, 6, 6)) {
            tip = Collections.singletonList(I18n.get("gui.newreactors.state." + Math.max(0, Math.min(3, container.getStatusOrdinal()))));
        }
        if (tip == null) {
            for (FlatButton b : new FlatButton[] {btnIn, btnOut}) {
                if (b.isHovered() && b.tooltip != null) tip = Collections.singletonList(b.tooltip);
            }
        }
        if (tip != null) drawHoveringText(tip, mouseX, mouseY);
    }
}
