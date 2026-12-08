package com.newreactors.gui;

import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.network.chat.Component;

/** Bouton à id (envoyé au menu serveur), avec infobulle traduite optionnelle. */
public abstract class NRButton extends AbstractButton {

    public final int id;
    /** Infobulle (texte déjà traduit), null = aucune. */
    public String tooltip;
    NRScreen<?> owner;

    protected NRButton(int id, int x, int y, int w, int h, String text) {
        super(x, y, w, h, Component.literal(text));
        this.id = id;
    }

    public void setText(String text) { setMessage(Component.literal(text)); }

    @Override
    public void onPress() {
        if (owner != null) owner.actionPerformed(this);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
