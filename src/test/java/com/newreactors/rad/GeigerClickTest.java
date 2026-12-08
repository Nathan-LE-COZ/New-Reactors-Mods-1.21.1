package com.newreactors.rad;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GeigerClickTest {
    @Test
    public void bruitDeFondRareEtCrepitementQuiMonte() {
        double fond = Geiger.clickChance(0);
        assertEquals("≈ 0,4 clic/s sans source", 0.02, fond, 0.001);
        assertTrue(Geiger.clickChance(10) > 5 * fond);
        assertTrue("assemblage usé chaud : quasi chaque tick", Geiger.clickChance(1500) > 0.99);
        assertTrue("débit négatif ignoré", Geiger.clickChance(-5) == fond);
    }
}
