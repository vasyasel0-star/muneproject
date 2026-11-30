package com.chronicle;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import com.example.rpgmenu.ui.ThemeConfig;
import net.neoforged.fml.loading.FMLPaths;

/** Настройки оформления (config/chronicle-theme.json). */
public final class Theme {
    /** Только настройки самого Chronicle. Цвета/тема общие с RPG Menu (config/rpgmenu.properties). */
    public static final class Cfg {
        public boolean replaceAdv = true;
        public boolean replaceStats = true;
        public int advStyle = 0;
        /** Размер окна статистики/достижений в процентах (70..130). */
        public int uiScale = 100;
    }

    public static final String[] STYLE_KEYS = {"cards", "tree"};

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Cfg cfg;

    private Theme() {}

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("chronicle-theme.json");
    }

    public static synchronized Cfg cfg() {
        if (cfg == null) {
            cfg = new Cfg();
            Path f = file();
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    Cfg c = GSON.fromJson(r, Cfg.class);
                    if (c != null) cfg = c;
                } catch (Exception ignored) {
                    // битый файл — остаются значения по умолчанию
                }
            }
            cfg.advStyle = Math.floorMod(cfg.advStyle, STYLE_KEYS.length);
            cfg.uiScale = Math.max(70, Math.min(130, cfg.uiScale <= 0 ? 100 : cfg.uiScale));
        }
        return cfg;
    }

    /** Меняет настройку по номеру строки: 0 заменять достижения, 1 заменять статистику, 2 вид достижений, 3 размер окна. */
    public static synchronized void cycle(int setting, int dir) {
        Cfg c = cfg();
        switch (setting) {
            case 0 -> c.replaceAdv = !c.replaceAdv;
            case 1 -> c.replaceStats = !c.replaceStats;
            case 2 -> c.advStyle = Math.floorMod(c.advStyle + dir, STYLE_KEYS.length);
            case 3 -> {
                int v = c.uiScale + (dir >= 0 ? 10 : -10);
                c.uiScale = v > 130 ? 70 : (v < 70 ? 130 : v);
            }
            default -> {
                return;
            }
        }
        try {
            Files.writeString(file(), GSON.toJson(c), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            // не критично
        }
    }

    public static float scale() {
        return cfg().uiScale / 100f;
    }

    // ---- общая тема: напрямую из ThemeConfig (тот же jar), без чтения файла и задержек ----

    private static int mix(int rgb, int to, float t) {
        int r = Math.round(((rgb >> 16) & 255) + (((to >> 16) & 255) - ((rgb >> 16) & 255)) * t);
        int g = Math.round(((rgb >> 8) & 255) + (((to >> 8) & 255) - ((rgb >> 8) & 255)) * t);
        int b = Math.round((rgb & 255) + (((to & 255) - (rgb & 255)) * t));
        return (r << 16) | (g << 8) | b;
    }

    public static boolean dim() {
        return ThemeConfig.dim > 0;
    }

    /** Радиус скругления в пикселях (тот же ползунок, что и у кнопок). */
    public static int radius() {
        return Math.max(0, Math.min(12, ThemeConfig.radius));
    }

    public static boolean round() {
        return radius() > 0;
    }

    private static int alpha() {
        return Math.max(170, Math.min(255, 150 + ThemeConfig.fillAlpha * 105 / 255));
    }

    /** Фон панелей: цвет панелей RPG Menu, слишком светлый затемняем, чтобы текст читался. */
    private static int bgRgb() {
        int p = ThemeConfig.panel;
        int lum = (((p >> 16) & 255) + ((p >> 8) & 255) + (p & 255)) / 3;
        return lum > 70 ? mix(p, 0x000000, 0.85f) : p;
    }

    public static int accent() {
        return 0xFF000000 | ThemeConfig.accent;
    }

    public static int accentFill() {
        return 0x40000000 | ThemeConfig.accent;
    }

    public static int accentLine() {
        return 0x66000000 | ThemeConfig.accent;
    }

    /** Обводка окна: цвет и прозрачность обводки из настроек темы (по умолчанию белая). */
    public static int border() {
        return (Math.max(60, ThemeConfig.borderAlpha) << 24) | ThemeConfig.border;
    }

    /** Цвет фона: f > 0 светлее, f < 0 темнее. */
    public static int shade(float f) {
        int base = bgRgb();
        int rgb = f >= 0 ? mix(base, 0xFFFFFF, f) : mix(base, 0x000000, -f);
        return (alpha() << 24) | rgb;
    }
}
