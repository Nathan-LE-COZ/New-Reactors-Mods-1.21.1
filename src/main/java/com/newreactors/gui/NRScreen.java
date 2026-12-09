package com.newreactors.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

/**
 * Base des écrans : garde la structure des GUI d'origine (fond / premier plan / boutons à id).
 * Les primitives de dessin passent par {@link GuiDraw} qui tient le GuiGraphics courant.
 */
public abstract class NRScreen<M extends NRMenu> extends AbstractContainerScreen<M> {

    protected final List<NRButton> buttons = new ArrayList<>();

    protected NRScreen(M menu, Inventory inv, Component title, int w, int h) {
        super(menu, inv, title);
        this.imageWidth = w;
        this.imageHeight = h;
    }

    @Override
    protected void init() {
        super.init();
        buttons.clear();
        initGui();
        updateScreen();
    }

    /** Création des boutons (positions absolues : leftPos / topPos). */
    protected void initGui() {}

    /** Mise à jour à chaque tick client (libellés, états des boutons). */
    protected void updateScreen() {}

    @Override
    protected void containerTick() {
        super.containerTick();
        updateScreen();
    }

    protected <T extends NRButton> T add(T b) {
        b.owner = this;
        buttons.add(b);
        addRenderableWidget(b);
        return b;
    }

    /** Clic sur un bouton : par défaut, envoi de l'id au menu serveur (clickMenuButton). */
    protected void actionPerformed(NRButton button) {
        send(button.id);
    }

    protected void send(int id) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
        GuiDraw.G = g;
        drawScreen(mouseX, mouseY, partialTicks);
    }

    /** Rendu complet ; les sous-classes ajoutent leurs infobulles après super.drawScreen. */
    protected void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.render(GuiDraw.G, mouseX, mouseY, partialTicks);
        renderTooltip(GuiDraw.G, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTicks, int mouseX, int mouseY) {
        GuiDraw.G = g;
        drawGuiContainerBackgroundLayer(partialTicks, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        GuiDraw.G = g;
        drawGuiContainerForegroundLayer(mouseX, mouseY);
    }

    protected abstract void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY);

    protected abstract void drawGuiContainerForegroundLayer(int mouseX, int mouseY);

    // ---- Texte ----
    protected void drawString(String s, int x, int y, int color) {
        GuiDraw.G.drawString(font, s, x, y, 0xFF000000 | color, false);
    }

    protected int width(String s) { return font.width(s); }

    /**
     * Texte limité à maxW pixels : réduit (jusqu'à 60 %) puis coupé s'il dépasse encore, centré verticalement sur la
     * ligne d'origine. rightX : bord droit si alignRight (états à côté d'une LED), sinon bord gauche.
     */
    protected void drawStringFit(String s, int x, int y, int maxW, int color, boolean alignRight) {
        int w = width(s);
        if (w <= maxW) {
            drawString(s, alignRight ? x - w : x, y, color);
            return;
        }
        float k = Math.max(0.6f, maxW / (float) w);
        if (w * k > maxW) {
            s = trim(s, (int) (maxW / k));
            w = width(s);
        }
        var pose = GuiDraw.G.pose();
        pose.pushPose();
        float dy = (font.lineHeight - font.lineHeight * k) / 2f;
        pose.translate(alignRight ? x - w * k : x, y + dy, 0);
        pose.scale(k, k, 1f);
        drawString(s, 0, 0, color);
        pose.popPose();
    }

    protected String trim(String s, int w) { return font.plainSubstrByWidth(s, w); }

    protected void drawHoveringText(List<String> lines, int x, int y) {
        GuiDraw.G.renderComponentTooltip(font, lines.stream().map(l -> (Component) Component.literal(l)).toList(), x, y);
    }

    /** Infobulle du bouton survolé (null si aucun). */
    protected String buttonTip() {
        for (NRButton b : buttons) if (b.visible && b.isHovered() && b.tooltip != null) return b.tooltip;
        return null;
    }
}
