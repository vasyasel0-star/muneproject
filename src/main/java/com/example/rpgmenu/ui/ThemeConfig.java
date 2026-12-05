package com.example.rpgmenu.ui;

import net.neoforged.fml.loading.FMLPaths;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** All user-tunable look & feel options, stored in config/rpgmenu.properties. */
public final class ThemeConfig {
    // colors (RGB)
    public static int accent, border, fireflyColor, panel;
    // numbers
    public static int fillAlpha, borderAlpha, dim, parallax, fireflyCount, slide, playerScale, radius, logoScale, buttonScale;
    public static int bgMode, particleMode, slideshowSec, buttonStyle, procStyle;
    // animations and chat
    public static int animStyle, hoverAnim, chatBg, chatWidth, chatLines;
    public static boolean chatTime, chatMention, chatFrame, chatHideJoin, chatCustom;
    // flags
    public static boolean fireflies, vignette, showPlayer, hoverSound, showClock, showTips, titleShimmer, showBadge;
    public static boolean createWorldFirst, themeVanillaButtons;
    public static boolean backdropEverywhere, playerFollowMouse, playerIdle, useCustomSkin, skinSlim, liquid;
    // main menu layout and extras
    public static int menuStyle, idleSec;
    public static boolean ripples, greeting, menuHotkeys;
    // text
    public static String title, subtitle;

    public static final String[] BG_MODES = {"Последний скриншот", "Слайдшоу скриншотов", "Свой фон (config/rpgmenu_bg.png)", "Градиент",
            "Ванильная панорама Minecraft", "Стоковый фон Minecraft (плитка)", "Папка фонов (config/rpgmenu_backgrounds)",
            "Анимированный фон темы"};
    /** Procedural backgrounds, see ProcBg. 0 = none (plain gradient). */
    public static final String[] PROC_STYLES = {"Градиент", "Синтвейв", "Неоновый город", "Северное сияние", "Чертёж", "Мягкие пятна"};
    public static final String[] MENU_STYLES = {"Список (классика)", "Док (как в macOS)", "Карточки + недавние миры", "Кольцо вокруг персонажа", "Боковая рейка"};
    public static final String[] ANIM_STYLES = {"Нет", "Слайд слева", "Каскад", "Раскрытие", "Масштаб", "Пружина"};
    public static final String[] HOVER_ANIMS = {"Сдвиг", "Увеличение", "Свечение", "Без анимации"};
    public static final String[] CHAT_BGS = {"Панель", "Тонкая панель", "Без фона"};
    public static final String[] PARTICLE_MODES = {"Светлячки", "Снег", "Искры", "Звёзды", "Матричный дождь", "Лепестки"};

    static {
        resetDefaults();
        load();
    }

    private ThemeConfig() {}

    public static void resetDefaults() {
        accent = 0xFFC857; border = 0xFFFFFF; fireflyColor = 0xFFE680; panel = 0x101018;
        fillAlpha = 100; borderAlpha = 90; dim = 40; parallax = 12; fireflyCount = 40; slide = 8;
        playerScale = 70; radius = 10; logoScale = 24; buttonScale = 100;
        bgMode = 0; particleMode = 0; slideshowSec = 12; buttonStyle = 0; procStyle = 0;
        fireflies = true; vignette = true; showPlayer = true; hoverSound = true; showClock = true;
        showTips = true; titleShimmer = true; showBadge = true;
        backdropEverywhere = true; playerFollowMouse = true; playerIdle = true; useCustomSkin = true; skinSlim = false;
        liquid = false;
        createWorldFirst = true; themeVanillaButtons = true;
        title = "MINECRAFT"; subtitle = "";
        menuStyle = 2; idleSec = 45; ripples = true; greeting = true; menuHotkeys = true;
        animStyle = 2; hoverAnim = 0; chatBg = 1;
        chatCustom = true; chatWidth = 42; chatLines = 10;
        chatTime = true; chatMention = true; chatFrame = true; chatHideJoin = false;
    }

    /** Global button size factor 0.6..1.2 (setting "Размер кнопок"). */
    public static float bs() {
        return Math.max(0.6f, Math.min(1.2f, buttonScale / 100f));
    }

    public static int accentArgb() {
        return 0xFF000000 | accent;
    }

    public static Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    private static Path file() {
        return configDir().resolve("rpgmenu.properties");
    }

    // ---- one list of keys for both load and save ----

    private static int ci(Properties p, boolean save, String k, int v) {
        if (save) {
            p.setProperty(k, String.valueOf(v));
            return v;
        }
        try {
            return Integer.parseInt(p.getProperty(k, String.valueOf(v)).trim());
        } catch (Exception e) {
            return v;
        }
    }

    private static boolean cb(Properties p, boolean save, String k, boolean v) {
        if (save) {
            p.setProperty(k, String.valueOf(v));
            return v;
        }
        return Boolean.parseBoolean(p.getProperty(k, String.valueOf(v)).trim());
    }

    private static String cs(Properties p, boolean save, String k, String v) {
        if (save) {
            p.setProperty(k, v);
            return v;
        }
        return p.getProperty(k, v);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static void sync(Properties p, boolean s) {
        accent = ci(p, s, "accent", accent) & 0xFFFFFF;
        border = ci(p, s, "border", border) & 0xFFFFFF;
        fireflyColor = ci(p, s, "fireflyColor", fireflyColor) & 0xFFFFFF;
        panel = ci(p, s, "panel", panel) & 0xFFFFFF;

        fillAlpha = clamp(ci(p, s, "fillAlpha", fillAlpha), 0, 255);
        borderAlpha = clamp(ci(p, s, "borderAlpha", borderAlpha), 0, 255);
        dim = clamp(ci(p, s, "dim", dim), 0, 100);
        parallax = clamp(ci(p, s, "parallax", parallax), 0, 22);
        fireflyCount = clamp(ci(p, s, "fireflyCount", fireflyCount), 0, 200);
        slide = clamp(ci(p, s, "slide", slide), 0, 24);
        playerScale = clamp(ci(p, s, "playerScale", playerScale), 30, 250);
        radius = clamp(ci(p, s, "radius", radius), 0, 24);
        logoScale = clamp(ci(p, s, "logoScale", logoScale), 8, 60);
        buttonScale = clamp(ci(p, s, "buttonScale", buttonScale), 60, 120);
        bgMode = clamp(ci(p, s, "bgMode", bgMode), 0, BG_MODES.length - 1);
        particleMode = clamp(ci(p, s, "particleMode", particleMode), 0, PARTICLE_MODES.length - 1);
        slideshowSec = clamp(ci(p, s, "slideshowSec", slideshowSec), 3, 120);
        buttonStyle = clamp(ci(p, s, "buttonStyle", buttonStyle), 0, ButtonStyles.NAMES.length - 1);
        procStyle = clamp(ci(p, s, "procStyle", procStyle), 0, PROC_STYLES.length - 1);

        animStyle = clamp(ci(p, s, "animStyle", animStyle), 0, ANIM_STYLES.length - 1);
        hoverAnim = clamp(ci(p, s, "hoverAnim", hoverAnim), 0, HOVER_ANIMS.length - 1);
        chatBg = clamp(ci(p, s, "chatBg", chatBg), 0, CHAT_BGS.length - 1);
        chatWidth = clamp(ci(p, s, "chatWidth", chatWidth), 25, 80);
        chatLines = clamp(ci(p, s, "chatLines", chatLines), 4, 25);
        chatCustom = cb(p, s, "chatCustom", chatCustom);
        chatTime = cb(p, s, "chatTime", chatTime);
        chatMention = cb(p, s, "chatMention", chatMention);
        chatFrame = cb(p, s, "chatFrame", chatFrame);
        chatHideJoin = cb(p, s, "chatHideJoin", chatHideJoin);

        fireflies = cb(p, s, "particles", fireflies);
        vignette = cb(p, s, "vignette", vignette);
        showPlayer = cb(p, s, "showPlayer", showPlayer);
        hoverSound = cb(p, s, "hoverSound", hoverSound);
        showClock = cb(p, s, "showClock", showClock);
        showTips = cb(p, s, "showTips", showTips);
        titleShimmer = cb(p, s, "titleShimmer", titleShimmer);
        showBadge = cb(p, s, "showBadge", showBadge);
        backdropEverywhere = cb(p, s, "backdropEverywhere", backdropEverywhere);
        playerFollowMouse = cb(p, s, "playerFollowMouse", playerFollowMouse);
        playerIdle = cb(p, s, "playerIdle", playerIdle);
        useCustomSkin = cb(p, s, "useCustomSkin", useCustomSkin);
        skinSlim = cb(p, s, "skinSlim", skinSlim);
        liquid = cb(p, s, "liquid", liquid);
        createWorldFirst = cb(p, s, "createWorldFirst", createWorldFirst);
        themeVanillaButtons = cb(p, s, "themeVanillaButtons", themeVanillaButtons);
        menuStyle = clamp(ci(p, s, "menuStyle", menuStyle), 0, MENU_STYLES.length - 1);
        idleSec = clamp(ci(p, s, "idleSec", idleSec), 0, 300);
        ripples = cb(p, s, "ripples", ripples);
        greeting = cb(p, s, "greeting", greeting);
        menuHotkeys = cb(p, s, "menuHotkeys", menuHotkeys);
        if (s) p.setProperty("cfgVersion", "2");

        title = cs(p, s, "title", title);
        subtitle = cs(p, s, "subtitle", subtitle);
    }

    public static void load() {
        try {
            Path f = file();
            if (!Files.isRegularFile(f)) return;
            Properties p = new Properties();
            try (Reader r = Files.newBufferedReader(f)) {
                p.load(r);
            }
            sync(p, false);
            String ver = p.getProperty("cfgVersion");
            if (ver == null || ver.trim().compareTo("2") < 0) playerScale = 70; // new base size of the menu character
            if ("RPG EDITION".equals(subtitle)) subtitle = ""; // old default, no longer wanted
        } catch (Exception ignored) {
        }
    }

    public static void save() {
        try {
            Properties p = new Properties();
            sync(p, true);
            Files.createDirectories(configDir());
            try (Writer w = Files.newBufferedWriter(file())) {
                p.store(w, "RPG Menu theme");
            }
        } catch (Exception ignored) {
        }
    }
}
