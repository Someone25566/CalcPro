package com.youssef.calcpro;

/**
 * A named style: the shape language that sits on top of the colour theme.
 *
 * The theme decides the colours, the style decides how the keys are built, how much of the
 * background shows through them, whether they carry a sheen or an outline, and how heavy
 * the type is.
 */
final class Style {

    final String id;
    final String name;
    /** Corner radius as a fraction of the key's height; 0.5 makes a circle out of a square key. */
    final float radius;
    /** Fill opacity, 255 solid. */
    final int fillAlpha;
    /** Outline opacity, 0 for none. */
    final int strokeAlpha;
    /** A soft highlight across the top of the key. */
    final boolean sheen;
    final boolean bold;
    final float pressDepth;
    /** 0 keeps the theme's accent; otherwise this style owns the operator colour. */
    final int accent;

    Style(String id, String name, float radius, int fillAlpha, int strokeAlpha,
          boolean sheen, boolean bold, float pressDepth) {
        this(id, name, radius, fillAlpha, strokeAlpha, sheen, bold, pressDepth, 0);
    }

    Style(String id, String name, float radius, int fillAlpha, int strokeAlpha,
          boolean sheen, boolean bold, float pressDepth, int accent) {
        this.id = id;
        this.name = name;
        this.radius = radius;
        this.fillAlpha = fillAlpha;
        this.strokeAlpha = strokeAlpha;
        this.sheen = sheen;
        this.bold = bold;
        this.pressDepth = pressDepth;
        this.accent = accent;
    }

    static final Style[] ALL = {
            new Style("ios", "iOS", 0.50f, 255, 0, false, false, 0.045f),
            new Style("glass", "Liquid Glass", 0.34f, 150, 46, true, false, 0.035f),
            new Style("android", "Android", 0.30f, 255, 0, false, false, 0.05f),
            new Style("spotify", "Spotify", 0.13f, 255, 0, false, true, 0.06f, 0xFF1DB954),
            new Style("outline", "Outline", 0.34f, 26, 95, false, false, 0.03f),
            new Style("brutal", "Brutal", 0.05f, 255, 0, false, true, 0.07f)
    };

    /**
     * The same style with its corner radius scaled by the keypad-shape setting:
     * Round keeps the style's own radius, Squircle pulls it in, Square nearly squares it off.
     */
    Style forShape(int shape) {
        if (shape == 0) {
            return this;
        }
        float f = shape == 1 ? 0.62f : 0.22f;
        float r = Math.max(0.02f, Math.min(0.5f, radius * f));
        return new Style(id, name, r, fillAlpha, strokeAlpha, sheen, bold, pressDepth, accent);
    }

    static Style byId(String id) {
        if (id != null) {
            for (int i = 0; i < ALL.length; i++) {
                if (ALL[i].id.equals(id)) {
                    return ALL[i];
                }
            }
        }
        return ALL[0];
    }
}
