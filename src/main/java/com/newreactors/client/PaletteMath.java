package com.newreactors.client;

/** Recolorage de sprites par palette (logique pure, testée). */
public final class PaletteMath {

    private PaletteMath() {}

    /** n couleurs (RGB opaque) prises du plus sombre au plus clair dans une texture. */
    public static int[] quantiles(int[] pixels, int n) {
        java.util.List<Integer> c = new java.util.ArrayList<>();
        for (int p : pixels) if ((p >>> 24) != 0) c.add(p & 0xFFFFFF);
        if (c.isEmpty()) c.add(0x808080);
        c.sort((a, b) -> Integer.compare(brightness(a), brightness(b)));
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = c.get((int) Math.round((0.05 + 0.9 * i / (n - 1)) * (c.size() - 1)));
        return out;
    }

    public static void recolor(int[] pixels, int[] palette) {
        recolor(pixels, palette, null);
    }

    /** mask null = tous les pixels opaques. */
    public static void recolor(int[] pixels, int[] palette, boolean[] mask) {
        int min = 255;
        int max = 0;
        for (int i0 = 0; i0 < pixels.length; i0++) {
            int pixel = pixels[i0];
            if ((pixel >>> 24) == 0 || (mask != null && !mask[i0])) continue;
            int value = brightness(pixel);
            min = Math.min(min, value);
            max = Math.max(max, value);
        }
        int range = Math.max(1, max - min);
        for (int i = 0; i < pixels.length; i++) {
            int pixel = pixels[i];
            int alpha = pixel & 0xFF000000;
            if (alpha == 0 || (mask != null && !mask[i])) continue;
            int level = (brightness(pixel) - min) * (palette.length - 1);
            int lower = level / range;
            int upper = Math.min(palette.length - 1, lower + 1);
            pixels[i] = alpha | blend(palette[lower], palette[upper], level % range, range);
        }
    }

    private static int brightness(int color) {
        return Math.max(color & 255, Math.max((color >>> 8) & 255, (color >>> 16) & 255));
    }

    private static int blend(int first, int second, int weight, int range) {
        int color = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (first >>> shift) & 255;
            int b = (second >>> shift) & 255;
            color |= ((a * (range - weight) + b * weight + range / 2) / range) << shift;
        }
        return color;
    }
}
