package com.example.rpgmenu.ui;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Свои положения и размеры кнопок главного меню (config/rpgmenu_layout.properties).
 * Позиция хранится как доля свободного места на экране, поэтому кнопка остаётся на экране при любом размере окна.
 */
public final class ButtonLayout {
    /** fx, fy — 0..1 доля свободного места по ширине/высоте, w и h — размер в пикселях. */
    public record Rect(float fx, float fy, int w, int h) {}

    private static final Map<String, Rect> MAP = new HashMap<>();
    private static final Map<String, Boolean> VIS = new HashMap<>();
    private static final Map<String, Integer> STYLE = new HashMap<>();

    /** Own look of one button (index in ButtonStyles.NAMES); -1 = follow the global style. */
    public static int style(String id) {
        return STYLE.getOrDefault(id, -1);
    }

    public static void setStyle(String id, int st) {
        if (st < 0) STYLE.remove(id);
        else STYLE.put(id, st);
    }

    public static Map<String, Integer> styles() {
        return STYLE;
    }

    /** Is the button shown? Optional (library) buttons are hidden until the user adds them. */
    public static boolean visible(String id, boolean defaultVisible) {
        return VIS.getOrDefault(id, defaultVisible);
    }

    public static void setVisible(String id, boolean v, boolean defaultVisible) {
        if (v == defaultVisible) VIS.remove(id);
        else VIS.put(id, v);
    }

    static {
        load();
    }

    private ButtonLayout() {}

    private static Path file() {
        return ThemeConfig.configDir().resolve("rpgmenu_layout.properties");
    }

    public static Rect get(String id) {
        return MAP.get(id);
    }

    public static void set(String id, Rect r) {
        MAP.put(id, r);
    }

    public static void remove(String id) {
        MAP.remove(id);
    }

    public static void clear() {
        MAP.clear();
        VIS.clear();
        STYLE.clear();
    }

    public static Rect fromPixels(int x, int y, int w, int h, int sw, int sh) {
        float fx = sw - w <= 0 ? 0f : x / (float) (sw - w);
        float fy = sh - h <= 0 ? 0f : y / (float) (sh - h);
        return new Rect(Math.max(0f, Math.min(1f, fx)), Math.max(0f, Math.min(1f, fy)), w, h);
    }

    /** Итоговый прямоугольник {x, y, w, h}: сохранённый, если есть, иначе стандартный. Всегда внутри экрана. */
    public static int[] resolve(String id, int sw, int sh, int dx, int dy, int dw, int dh) {
        Rect r = MAP.get(id);
        if (r == null) return new int[] {dx, dy, dw, dh};
        return resolve(r, sw, sh);
    }

    /** Переводит сохранённую долю в пиксели для экрана sw x sh. */
    public static int[] resolve(Rect r, int sw, int sh) {
        int w = Math.max(8, Math.min(r.w(), sw));
        int h = Math.max(8, Math.min(r.h(), sh));
        int x = Math.round(r.fx() * Math.max(0, sw - w));
        int y = Math.round(r.fy() * Math.max(0, sh - h));
        return new int[] {x, y, w, h};
    }

    // ---- user slots: a whole arrangement saved under a number (config/rpgmenu_slot<N>.properties)

    private static Path slotFile(int n) {
        return ThemeConfig.configDir().resolve("rpgmenu_slot" + n + ".properties");
    }

    public static boolean hasSlot(int n) {
        try {
            return Files.isRegularFile(slotFile(n));
        } catch (Exception e) {
            return false;
        }
    }

    public static void saveSlot(int n, Map<String, Rect> rects, Map<String, Boolean> vis, int playerScale) {
        try {
            Properties p = new Properties();
            for (Map.Entry<String, Rect> e : rects.entrySet()) {
                Rect r = e.getValue();
                p.setProperty(e.getKey() + ".fx", String.valueOf(r.fx()));
                p.setProperty(e.getKey() + ".fy", String.valueOf(r.fy()));
                p.setProperty(e.getKey() + ".w", String.valueOf(r.w()));
                p.setProperty(e.getKey() + ".h", String.valueOf(r.h()));
            }
            for (Map.Entry<String, Boolean> e : vis.entrySet()) p.setProperty("vis." + e.getKey(), String.valueOf(e.getValue()));
            p.setProperty("_playerScale", String.valueOf(playerScale));
            Files.createDirectories(ThemeConfig.configDir());
            try (Writer w = Files.newBufferedWriter(slotFile(n))) {
                p.store(w, "RPG Menu layout slot " + n);
            }
        } catch (Exception ignored) {
        }
    }

    /** Fills rects / vis from the slot; returns the saved player scale, or -1 if the slot is empty or broken. */
    public static int loadSlot(int n, Map<String, Rect> rects, Map<String, Boolean> vis) {
        try {
            Path f = slotFile(n);
            if (!Files.isRegularFile(f)) return -1;
            Properties p = new Properties();
            try (Reader r = Files.newBufferedReader(f)) {
                p.load(r);
            }
            for (String k : p.stringPropertyNames()) {
                if (k.startsWith("vis.")) {
                    vis.put(k.substring(4), Boolean.parseBoolean(p.getProperty(k)));
                    continue;
                }
                if (!k.endsWith(".fx")) continue;
                String id = k.substring(0, k.length() - 3);
                try {
                    rects.put(id, new Rect(Float.parseFloat(p.getProperty(id + ".fx")), Float.parseFloat(p.getProperty(id + ".fy")),
                            Integer.parseInt(p.getProperty(id + ".w")), Integer.parseInt(p.getProperty(id + ".h"))));
                } catch (Exception ignored) {
                }
            }
            return Integer.parseInt(p.getProperty("_playerScale", "70").trim());
        } catch (Exception e) {
            return -1;
        }
    }

    public static void load() {
        MAP.clear();
        VIS.clear();
        STYLE.clear();
        try {
            Path f = file();
            if (!Files.isRegularFile(f)) return;
            Properties p = new Properties();
            try (Reader r = Files.newBufferedReader(f)) {
                p.load(r);
            }
            for (String k : p.stringPropertyNames()) {
                if (k.startsWith("vis.")) {
                    VIS.put(k.substring(4), Boolean.parseBoolean(p.getProperty(k)));
                    continue;
                }
                if (k.startsWith("style.")) {
                    try {
                        STYLE.put(k.substring(6), Integer.parseInt(p.getProperty(k).trim()));
                    } catch (Exception ignored) {
                    }
                    continue;
                }
                if (!k.endsWith(".fx")) continue;
                String id = k.substring(0, k.length() - 3);
                try {
                    float fx = Float.parseFloat(p.getProperty(id + ".fx"));
                    float fy = Float.parseFloat(p.getProperty(id + ".fy"));
                    int w = Integer.parseInt(p.getProperty(id + ".w"));
                    int h = Integer.parseInt(p.getProperty(id + ".h"));
                    MAP.put(id, new Rect(fx, fy, w, h));
                } catch (Exception ignored) {
                    // битая запись — кнопка останется на стандартном месте
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static void save() {
        try {
            Properties p = new Properties();
            for (Map.Entry<String, Rect> e : MAP.entrySet()) {
                Rect r = e.getValue();
                p.setProperty(e.getKey() + ".fx", String.valueOf(r.fx()));
                p.setProperty(e.getKey() + ".fy", String.valueOf(r.fy()));
                p.setProperty(e.getKey() + ".w", String.valueOf(r.w()));
                p.setProperty(e.getKey() + ".h", String.valueOf(r.h()));
            }
            for (Map.Entry<String, Boolean> e : VIS.entrySet()) p.setProperty("vis." + e.getKey(), String.valueOf(e.getValue()));
            for (Map.Entry<String, Integer> e : STYLE.entrySet()) p.setProperty("style." + e.getKey(), String.valueOf(e.getValue()));
            Files.createDirectories(ThemeConfig.configDir());
            try (Writer w = Files.newBufferedWriter(file())) {
                p.store(w, "RPG Menu button layout");
            }
        } catch (Exception ignored) {
        }
    }
}
