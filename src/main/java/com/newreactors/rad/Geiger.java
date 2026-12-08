package com.newreactors.rad;

/** Crépitement du compteur Geiger (logique pure, testée). */
public final class Geiger {

    /** Bruit de fond (clics par tick) et clics par tick ajoutés par mSv/h. */
    static final double BACKGROUND = 0.02;
    static final double PER_MSV_H = 0.015;

    private Geiger() {}

    /** Probabilité d'au moins un clic pendant un tick (processus de Poisson), plafonnée à 1. */
    public static double clickChance(double rateMsvH) {
        return 1.0 - Math.exp(-(BACKGROUND + PER_MSV_H * Math.max(0, rateMsvH)));
    }
}
