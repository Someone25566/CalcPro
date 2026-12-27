package com.youssef.calcpro;

/** A colour palette plus a little metadata. Keypad shape is a separate user setting. */
final class Theme {

    final String id;
    final String name;
    final boolean light;

    final int bg;
    final int display;
    final int exprText;
    final int resultText;
    final int exactText;

    final int numBg;
    final int numFg;
    final int fnBg;
    final int fnFg;
    final int opBg;
    final int opFg;

    final int cardBg;
    final int cardFg;
    final int chipBg;
    final int chipFg;
    final int sheetBg;
    final int sheetFg;
    final int accent;
    final int divider;

    Theme(String id, String name, boolean light,
          int bg, int display, int exprText, int resultText, int exactText,
          int numBg, int numFg, int fnBg, int fnFg, int opBg, int opFg,
          int cardBg, int cardFg, int chipBg, int chipFg,
          int sheetBg, int sheetFg, int accent, int divider) {
        this.id = id;
        this.name = name;
        this.light = light;
        this.bg = bg;
        this.display = display;
        this.exprText = exprText;
        this.resultText = resultText;
        this.exactText = exactText;
        this.numBg = numBg;
        this.numFg = numFg;
        this.fnBg = fnBg;
        this.fnFg = fnFg;
        this.opBg = opBg;
        this.opFg = opFg;
        this.cardBg = cardBg;
        this.cardFg = cardFg;
        this.chipBg = chipBg;
        this.chipFg = chipFg;
        this.sheetBg = sheetBg;
        this.sheetFg = sheetFg;
        this.accent = accent;
        this.divider = divider;
    }

    static final Theme[] ALL = {
            new Theme("midnight", "Midnight", false,
                    0xFF000000, 0xFFFFFFFF, 0xFF8E8E93, 0xFFFFFFFF, 0xFF8E8E93,
                    0xFF333333, 0xFFFFFFFF, 0xFFA5A5A5, 0xFF000000, 0xFFFF9F0A, 0xFFFFFFFF,
                    0xFF1C1C1E, 0xFFFFFFFF, 0xFF2C2C2E, 0xFFFFFFFF,
                    0xFF1C1C1E, 0xFFFFFFFF, 0xFFFF9F0A, 0xFF2C2C2E),

            new Theme("daylight", "Daylight", true,
                    0xFFFFFFFF, 0xFF000000, 0xFF8A8A8E, 0xFF000000, 0xFF8A8A8E,
                    0xFFE9E9EC, 0xFF000000, 0xFFD4D4D8, 0xFF000000, 0xFFFF9500, 0xFFFFFFFF,
                    0xFFF2F2F7, 0xFF000000, 0xFFE5E5EA, 0xFF000000,
                    0xFFF2F2F7, 0xFF000000, 0xFFFF9500, 0xFFDDDDDF),

            new Theme("amoled", "True Black", false,
                    0xFF000000, 0xFFF2F2F7, 0xFF6E6E73, 0xFFF2F2F7, 0xFF6E6E73,
                    0xFF161618, 0xFFF2F2F7, 0xFF232326, 0xFFF2F2F7, 0xFF0A84FF, 0xFFFFFFFF,
                    0xFF101012, 0xFFF2F2F7, 0xFF1F1F22, 0xFFF2F2F7,
                    0xFF0B0B0D, 0xFFF2F2F7, 0xFF0A84FF, 0xFF26262A),

            new Theme("ocean", "Ocean", false,
                    0xFF061726, 0xFFE9F6FF, 0xFF6E93A8, 0xFFE9F6FF, 0xFF7FC8D8,
                    0xFF10314A, 0xFFE9F6FF, 0xFF1B4566, 0xFFCFEAF5, 0xFF2BB3C0, 0xFF04202C,
                    0xFF0D2A3E, 0xFFE9F6FF, 0xFF1B4566, 0xFFE9F6FF,
                    0xFF0A2334, 0xFFE9F6FF, 0xFF2BB3C0, 0xFF1B4566),

            new Theme("sunset", "Sunset", false,
                    0xFF2A0F1B, 0xFFFFF1EC, 0xFFA87C86, 0xFFFFF1EC, 0xFFFFB07C,
                    0xFF3E1A2A, 0xFFFFF1EC, 0xFF552538, 0xFFFFD9C8, 0xFFFF6B6B, 0xFF2A0F1B,
                    0xFF35131F, 0xFFFFF1EC, 0xFF552538, 0xFFFFF1EC,
                    0xFF2F1020, 0xFFFFF1EC, 0xFFFF8A5C, 0xFF552538),

            new Theme("sakura", "Sakura", true,
                    0xFFFFF5F7, 0xFF3B2530, 0xFFA98C97, 0xFF3B2530, 0xFFC2185B,
                    0xFFFFDCE6, 0xFF3B2530, 0xFFFFC6D6, 0xFF3B2530, 0xFFF06292, 0xFFFFFFFF,
                    0xFFFFF0F4, 0xFF3B2530, 0xFFFFD0DC, 0xFF3B2530,
                    0xFFFFF5F7, 0xFF3B2530, 0xFFF06292, 0xFFF7D8E1),

            new Theme("forest", "Forest", false,
                    0xFF0B1D14, 0xFFEAF7EF, 0xFF6F917E, 0xFFEAF7EF, 0xFF9FE0B0,
                    0xFF173A28, 0xFFEAF7EF, 0xFF204B34, 0xFFD7F2E1, 0xFF6FBF73, 0xFF08210F,
                    0xFF11301F, 0xFFEAF7EF, 0xFF204B34, 0xFFEAF7EF,
                    0xFF0E2718, 0xFFEAF7EF, 0xFF6FBF73, 0xFF204B34),

            new Theme("neon", "Neon", false,
                    0xFF08000F, 0xFFF7ECFF, 0xFF8A6FA8, 0xFFF7ECFF, 0xFFB388FF,
                    0xFF1B0B33, 0xFFF7ECFF, 0xFF2B1252, 0xFFE5D0FF, 0xFFB14BFF, 0xFFFFFFFF,
                    0xFF150826, 0xFFF7ECFF, 0xFF2B1252, 0xFFF7ECFF,
                    0xFF100520, 0xFFF7ECFF, 0xFFB14BFF, 0xFF2B1252),

            new Theme("cyber", "Cyber", false,
                    0xFF04100F, 0xFFE6FFF7, 0xFF5F8C82, 0xFFE6FFF7, 0xFF00E5A0,
                    0xFF0D2421, 0xFFE6FFF7, 0xFF163A33, 0xFFBFFFF0, 0xFF00E5A0, 0xFF032A22,
                    0xFF0A1D1A, 0xFFE6FFF7, 0xFF163A33, 0xFFE6FFF7,
                    0xFF081815, 0xFFE6FFF7, 0xFF00E5A0, 0xFF163A33),

            new Theme("mono", "Mono", true,
                    0xFFF4F4F5, 0xFF111111, 0xFF8B8B90, 0xFF111111, 0xFF555555,
                    0xFFFFFFFF, 0xFF111111, 0xFFE2E2E4, 0xFF111111, 0xFF111111, 0xFFFFFFFF,
                    0xFFFFFFFF, 0xFF111111, 0xFFE2E2E4, 0xFF111111,
                    0xFFF4F4F5, 0xFF111111, 0xFF111111, 0xFFDCDCDE),

            new Theme("coffee", "Coffee", false,
                    0xFF1C1310, 0xFFF7EDE4, 0xFF9A8377, 0xFFF7EDE4, 0xFFD8B08A,
                    0xFF33241E, 0xFFF7EDE4, 0xFF4A362D, 0xFFEBD9C8, 0xFFC98A4B, 0xFF1C1310,
                    0xFF2A1D18, 0xFFF7EDE4, 0xFF4A362D, 0xFFF7EDE4,
                    0xFF241812, 0xFFF7EDE4, 0xFFC98A4B, 0xFF4A362D),

            new Theme("candy", "Candy", false,
                    0xFF170E2E, 0xFFF6EEFF, 0xFF8E7BB5, 0xFFF6EEFF, 0xFF9FE8FF,
                    0xFF2B1A57, 0xFFF6EEFF, 0xFF3E2680, 0xFFE7D8FF, 0xFFFF7BC4, 0xFF2A0F2C,
                    0xFF211244, 0xFFF6EEFF, 0xFF3E2680, 0xFFF6EEFF,
                    0xFF1B0F38, 0xFFF6EEFF, 0xFFFF7BC4, 0xFF3E2680)
    };

    static Theme byId(String id) {
        if (id != null) {
            for (int i = 0; i < ALL.length; i++) {
                if (ALL[i].id.equals(id)) {
                    return ALL[i];
                }
            }
        }
        return ALL[0];
    }

    static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | ((a & 0xFF) << 24);
    }

    /** Blends toward white for a pressed key, or toward black in light themes. */
    int pressed(int base, float t) {
        int target = light ? 0xFF000000 : 0xFFFFFFFF;
        int r1 = (base >> 16) & 0xFF;
        int g1 = (base >> 8) & 0xFF;
        int b1 = base & 0xFF;
        int r2 = (target >> 16) & 0xFF;
        int g2 = (target >> 8) & 0xFF;
        int b2 = target & 0xFF;
        int r = (int) (r1 + (r2 - r1) * t);
        int g = (int) (g1 + (g2 - g1) * t);
        int b = (int) (b1 + (b2 - b1) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
