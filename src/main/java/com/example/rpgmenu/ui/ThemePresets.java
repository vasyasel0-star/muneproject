package com.example.rpgmenu.ui;

/**
 * Ready-made themes. A theme is not just a color set: it also picks the button style, particles,
 * background and dimming, so one click gives a finished "look" (cyberpunk city in the rain, synthwave sunset, ...).
 */
public final class ThemePresets {
    /** bg = -1 keeps the user's current background (screenshots etc.), otherwise sets bgMode (7 = animated theme background). */
    public record P(String name, String desc, int accent, int border, int particle, int panel, int radius, int fill, int borderA,
                    boolean liquid, int style, int pMode, int pCount, int bg, int proc, int dim) {}

    public static final P[] ALL = {
            new P("Классика (золото)", "тёплое золото, светлячки", 0xFFC857, 0xFFFFFF, 0xFFE680, 0x101018, 10, 100, 90, false, 0, 0, 40, -1, 0, 40),
            new P("Киберпанк", "жёлтый + циан + маджента, город под дождём", 0xFFEE00, 0x00E5FF, 0xFF2BD6, 0x0B0B14, 3, 120, 140, false, 5, 2, 25, 7, 2, 10),
            new P("Синтвейв", "закат с сеткой в стиле 80-х", 0xFF2BD6, 0x00E5FF, 0xFFD60A, 0x120A24, 6, 110, 150, false, 5, 3, 60, 7, 1, 5),
            new P("Матрица", "зелёный дождь из символов", 0x00FF41, 0x00B33C, 0x00FF41, 0x000A00, 0, 140, 110, false, 4, 4, 70, 3, 0, 25),
            new P("Dracula", "фиолетово-розовый, как в любимом редакторе кода", 0xBD93F9, 0xFF79C6, 0x8BE9FD, 0x282A36, 8, 150, 100, false, 3, 0, 25, 7, 5, 20),
            new P("Nord", "холодный север, снег и сияние", 0x88C0D0, 0x81A1C1, 0xECEFF4, 0x2E3440, 6, 150, 90, false, 0, 1, 50, 7, 3, 10),
            new P("Catppuccin", "пастельная мокка, капсулы и лепестки", 0xCBA6F7, 0xF5C2E7, 0x89DCEB, 0x1E1E2E, 12, 150, 100, false, 8, 5, 25, 7, 5, 15),
            new P("Tokyo Night", "ночной Токио, синий неон", 0x7AA2F7, 0xBB9AF7, 0x7DCFFF, 0x1A1B26, 6, 150, 100, false, 9, 0, 20, 7, 2, 10),
            new P("Gruvbox", "ретро-тёплый, жёсткие тени, искры", 0xFABD2F, 0xEBDBB2, 0xFE8019, 0x282828, 2, 200, 120, false, 6, 2, 30, 3, 0, 30),
            new P("Аврора", "северное сияние над горами", 0x5EEAD4, 0xA78BFA, 0x86EFAC, 0x06121A, 12, 90, 120, false, 7, 3, 50, 7, 3, 0),
            new P("Apple Glass", "жидкое стекло, как в iOS", 0x7CC4FF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 18, 48, 150, true, 7, 0, 20, -1, 0, 40),
            new P("Минимализм Ч/Б", "чёрно-белый, без скруглений", 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0x000000, 0, 170, 80, false, 3, 0, 0, -1, 0, 40),
            new P("Сакура", "розовые лепестки и мягкий свет", 0xF48FB1, 0xFCE4EC, 0xF8BBD0, 0x1C1017, 14, 110, 110, false, 8, 5, 45, 7, 5, 15),
            new P("Чертёж", "синяя калька с сеткой и радаром", 0xFFFFFF, 0x9CC9FF, 0x9CC9FF, 0x0A2F66, 0, 90, 160, false, 4, 0, 0, 7, 4, 0),
            new P("Ретро-терминал", "янтарный монитор, бегущие символы", 0xFFB000, 0xFFB000, 0xFFB000, 0x100800, 0, 140, 150, false, 6, 4, 40, 3, 0, 25),
            new P("Закат", "тёплые пятна света, искры", 0xFF7043, 0xFFCCBC, 0xFFAB40, 0x1A100C, 10, 100, 90, false, 0, 2, 30, 7, 5, 15),
            new P("Глубокий океан", "синие переливы, светлячки-планктон", 0x4FC3F7, 0xB3E5FC, 0x80DEEA, 0x0B1822, 10, 100, 90, false, 7, 0, 35, 7, 5, 10),
    };

    private ThemePresets() {}

    public static String[] names() {
        String[] n = new String[ALL.length];
        for (int i = 0; i < n.length; i++) n[i] = ALL[i].name();
        return n;
    }

    public static void apply(int i) {
        P p = ALL[Math.floorMod(i, ALL.length)];
        ThemeConfig.accent = p.accent();
        ThemeConfig.border = p.border();
        ThemeConfig.fireflyColor = p.particle();
        ThemeConfig.panel = p.panel();
        ThemeConfig.radius = p.radius();
        ThemeConfig.fillAlpha = p.fill();
        ThemeConfig.borderAlpha = p.borderA();
        ThemeConfig.liquid = p.liquid();
        ThemeConfig.buttonStyle = p.style();
        ThemeConfig.particleMode = p.pMode();
        ThemeConfig.fireflyCount = p.pCount();
        ThemeConfig.fireflies = p.pCount() > 0;
        ThemeConfig.dim = p.dim();
        if (p.bg() >= 0) {
            ThemeConfig.bgMode = p.bg();
            ThemeConfig.procStyle = p.proc();
        }
        Backdrop.reload();
    }

    /** Index of the theme that matches the current look, or -1 if the user changed something. */
    public static int match() {
        for (int i = 0; i < ALL.length; i++) {
            P p = ALL[i];
            if (ThemeConfig.accent == p.accent() && ThemeConfig.border == p.border() && ThemeConfig.fireflyColor == p.particle()
                    && ThemeConfig.panel == p.panel() && ThemeConfig.radius == p.radius() && ThemeConfig.fillAlpha == p.fill()
                    && ThemeConfig.borderAlpha == p.borderA() && ThemeConfig.liquid == p.liquid()
                    && ThemeConfig.buttonStyle == p.style()) return i;
        }
        return -1;
    }
}
