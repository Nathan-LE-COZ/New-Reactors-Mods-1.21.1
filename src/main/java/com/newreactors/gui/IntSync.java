package com.newreactors.gui;

/**
 * Synchro des valeurs de GUI : la propriété de fenêtre est envoyée en short (16 bits signés).
 * Un int est donc envoyé en deux moitiés : 0 = 16 bits bas, 1 = 16 bits hauts.
 */
public final class IntSync {

    private IntSync() {}

    /** Recompose la valeur à partir de la moitié reçue (rawId pair = bas, impair = haut). */
    public static int receive(int current, int rawId, int half) {
        int h = half & 0xFFFF;
        return (rawId & 1) == 0 ? (current & 0xFFFF0000) | h : (current & 0x0000FFFF) | (h << 16);
    }
}
