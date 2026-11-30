package com.chronicle;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.fml.loading.FMLPaths;

/** Настройки оформления (config/chronicle-theme.json). */
public final class Theme {
    /** Только настройки самого Chronicle. Цвета/тема общие с RPG Menu (config/rpgmenu.properties). */
    public static final class Cfg {
        public boolean replaceAdv = true;
        public boolean replaceStats = true;
        public int advStyle = 0;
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
        }
        return cfg;
    }

    /** Меняет настройку по номеру строки: 0 заменять достижения, 1 заменять статистику, 2 стиль достижений. */
    public static synchronized void cycle(int setting, int dir) {
        Cfg c = cfg();
        switch (setting) {
            case 0 -> c.replaceAdv = !c.replaceAdv;
            case 1 -> c.replaceStats = !c.replaceStats;
            case 2 -> c.advStyle = Math.floorMod(c.advStyle + dir, STYLE_KEYS.length);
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

    // ---- общая тема: читаем config/rpgmenu.properties (его пишет мод RPG Menu) ----

    private static int sAccent = 0xE6A23C, sPanel = 0x111317, sFill = 100, sDim = 40, sRadius = 6;
    private static long sStamp = Long.MIN_VALUE, sChecked = 0;

    private static void syncShared() {
        long now = System.currentTimeMillis();
        if (now - sChecked < 500) return;
        sChecked = now;
        try {
            Path f = FMLPaths.CONFIGDIR.get().resolve("rpgmenu.properties");
            if (!Files.isRegularFile(f)) return;
            long st = Files.getLastModifiedTime(f).toMillis();
            if (st == sStamp) return;
            sStamp = st;
            java.util.Properties p = new java.util.Properties();
            try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                p.load(r);
            }
            sAccent = num(p, "accent", sAccent) & 0xFFFFFF;
            sPanel = num(p, "panel", sPanel) & 0xFFFFFF;
            sFill = num(p, "fillAlpha", sFill);
            sDim = num(p, "dim", sDim);
            sRadius = num(p, "radius", sRadius);
        } catch (Exception ignored) {
            // остаются прошлые значения
        }
    }

    private static int num(java.util.Properties p, String k, int def) {
        try {
            return Integer.parseInt(p.getProperty(k, String.valueOf(def)).trim());
        } catch (Exception e) {
            return def;
        }
    }

    public static boolean dim() {
        syncShared();
        return sDim > 0;
    }

    public static boolean round() {
        syncShared();
        return sRadius >= 3;
    }

    private static int mix(int rgb, int to, float t) {
        int r = Math.round(((rgb >> 16) & 255) + (((to >> 16) & 255) - ((rgb >> 16) & 255)) * t);
        int g = Math.round(((rgb >> 8) & 255) + (((to >> 8) & 255) - ((rgb >> 8) & 255)) * t);
        int b = Math.round((rgb & 255) + (((to & 255) - (rgb & 255)) * t));
        return (r << 16) | (g << 8) | b;
    }

    private static int alpha() {
        syncShared();
        return Math.max(170, Math.min(255, 150 + sFill * 105 / 255));
    }

    private static int accentRgb() {
        syncShared();
        return sAccent;
    }

    /** Фон панелей: цвет панелей RPG Menu, слишком светлый затемняем, чтобы текст читался. */
    private static int bgRgb() {
        syncShared();
        int lum = (((sPanel >> 16) & 255) + ((sPanel >> 8) & 255) + (sPanel & 255)) / 3;
        return lum > 70 ? mix(sPanel, 0x000000, 0.85f) : sPanel;
    }

    public static int accent() {
        return 0xFF000000 | accentRgb();
    }

    public static int accentFill() {
        return 0x40000000 | accentRgb();
    }

    public static int accentLine() {
        return 0x66000000 | accentRgb();
    }

    public static int border() {
        return 0xFF000000 | mix(accentRgb(), 0x000000, 0.6f);
    }

    /** Цвет фона: f > 0 светлее, f < 0 темнее. */
    public static int shade(float f) {
        int base = bgRgb();
        int rgb = f >= 0 ? mix(base, 0xFFFFFF, f) : mix(base, 0x000000, -f);
        return (alpha() << 24) | rgb;
    }
}
