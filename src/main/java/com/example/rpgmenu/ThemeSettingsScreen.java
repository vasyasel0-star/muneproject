package com.example.rpgmenu;

import com.example.rpgmenu.ui.Backdrop;
import com.example.rpgmenu.ui.ButtonStyles;
import com.example.rpgmenu.ui.GlassButton;
import com.example.rpgmenu.ui.OptionList;
import com.example.rpgmenu.ui.ThemeConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** In-game settings for RPG Menu: colors, menu, background/effects, player. Changes apply live. */
public class ThemeSettingsScreen extends Screen {
    private static final String[] TABS = {"Тема", "Меню", "Фон", "Игрок", "Статистика"};
    private static final String[] PRESET_NAMES = {"Золото", "Океан", "Кровь", "Лес", "Фиолет", "Розовый", "Закат", "Лёд",
            "Минимализм Ч/Б", "Жидкое стекло (Apple)", "Матрица", "Мята", "Лаванда", "Сумерки", "Золотой час", "Сакура",
            "Кофе", "Киберпанк", "Изумруд", "Графит", "Рубин", "Лава", "Космос"};
    // accent, border, particles, panel, radius, fillAlpha, borderAlpha, liquid
    private static final int[][] PRESETS = {
            {0xFFC857, 0xFFFFFF, 0xFFE680, 0x101018, 10, 100, 90, 0}, {0x4FC3F7, 0xB3E5FC, 0x80DEEA, 0x0B1822, 10, 100, 90, 0},
            {0xE53935, 0xFFCDD2, 0xFF8A80, 0x1A0C0C, 10, 100, 90, 0}, {0x66BB6A, 0xC8E6C9, 0xCCFF90, 0x0E1810, 10, 100, 90, 0},
            {0xAB47BC, 0xE1BEE7, 0xEA80FC, 0x150C1A, 10, 100, 90, 0}, {0xF06292, 0xF8BBD0, 0xFF80AB, 0x1A0C14, 10, 100, 90, 0},
            {0xFF7043, 0xFFCCBC, 0xFFAB40, 0x1A100C, 10, 100, 90, 0}, {0x80DEEA, 0xE0F7FA, 0xFFFFFF, 0x0C1418, 10, 100, 90, 0},
            {0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0x000000, 0, 170, 80, 0},
            {0x7CC4FF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 18, 48, 150, 1},
            {0x00E676, 0x69F0AE, 0x00FF88, 0x06120A, 10, 100, 90, 0}, {0x4DD0B5, 0xB2DFDB, 0x80CBC4, 0x0A1A18, 10, 100, 90, 0},
            {0xB39DDB, 0xD1C4E9, 0xCE93D8, 0x14101C, 10, 100, 90, 0}, {0x7986CB, 0xC5CAE9, 0x9FA8DA, 0x0D0F1E, 10, 100, 90, 0},
            {0xFFB300, 0xFFE082, 0xFFD54F, 0x1A1408, 10, 100, 90, 0}, {0xF48FB1, 0xFCE4EC, 0xF8BBD0, 0x1C1017, 12, 100, 90, 0},
            {0xC8A27A, 0xEBD9C3, 0xD7B98E, 0x1A1410, 8, 110, 90, 0}, {0xFFEE00, 0x00E5FF, 0xFF2BD6, 0x0B0B14, 3, 120, 140, 0},
            {0x26A69A, 0xB2DFDB, 0x69F0AE, 0x081614, 10, 100, 90, 0}, {0x90A4AE, 0xCFD8DC, 0xB0BEC5, 0x121416, 6, 130, 80, 0},
            {0xD81B60, 0xF8BBD0, 0xFF5C8D, 0x1A0A12, 10, 100, 90, 0}, {0xFF5722, 0xFFAB91, 0xFF9800, 0x1A0C08, 8, 100, 90, 0},
            {0x5C6BC0, 0xE8EAF6, 0xFFFFFF, 0x05060F, 14, 90, 90, 0}};

    /** Index of the preset that matches the current colors exactly, or -1 if the user changed something. */
    private static int matchPreset() {
        for (int i = 0; i < PRESETS.length; i++) {
            int[] p = PRESETS[i];
            if (ThemeConfig.accent == p[0] && ThemeConfig.border == p[1] && ThemeConfig.fireflyColor == p[2]
                    && ThemeConfig.panel == p[3] && ThemeConfig.radius == p[4] && ThemeConfig.fillAlpha == p[5]
                    && ThemeConfig.borderAlpha == p[6] && ThemeConfig.liquid == (p[7] == 1)) return i;
        }
        return -1;
    }

    private static int page = 0;
    private static int presetIdx = 0;

    private final Screen parent;
    private final Minecraft mc = Minecraft.getInstance();
    private final OptionList list = new OptionList();
    private EditBox titleBox, subtitleBox;
    private long lastMs = Util.getMillis();
    private int listX, listY, listW, listH;

    public ThemeSettingsScreen(Screen parent) {
        super(Component.literal("Настройки RPG Menu"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        listW = Math.min(width - 40, 520);
        listX = (width - listW) / 2;

        int tw = (listW - (TABS.length - 1) * 4) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            GlassButton b = new GlassButton(listX + i * (tw + 4), 28, tw, 20, Component.literal(TABS[i]), () -> {
                page = idx;
                rebuildWidgets();
            }).slide(0).centered();
            if (i == page) b.accent();
            addRenderableWidget(b);
        }

        listY = 56;
        titleBox = null;
        subtitleBox = null;
        if (page == 1) {
            titleBox = new EditBox(mc.font, listX + 110, listY, listW - 110, 18, Component.literal("Заголовок"));
            titleBox.setMaxLength(24);
            titleBox.setValue(ThemeConfig.title);
            titleBox.setResponder(v -> ThemeConfig.title = v);
            addRenderableWidget(titleBox);
            subtitleBox = new EditBox(mc.font, listX + 110, listY + 22, listW - 110, 18, Component.literal("Подзаголовок"));
            subtitleBox.setMaxLength(40);
            subtitleBox.setHint(Component.literal("пусто = не показывать"));
            subtitleBox.setValue(ThemeConfig.subtitle);
            subtitleBox.setResponder(v -> ThemeConfig.subtitle = v);
            addRenderableWidget(subtitleBox);
            listY += 46;
        }
        listH = Math.max(40, height - listY - 64);
        list.setBounds(listX, listY, listW, listH);
        list.clear();
        buildPage();

        int by = height - 34, bw = (listW - 16) / 3;
        addRenderableWidget(new GlassButton(listX, by, bw, 24, Component.literal("Сбросить всё"), () -> {
            ThemeConfig.resetDefaults();
            Backdrop.reload();
            rebuildWidgets();
        }).slide(0).centered().danger(0xE03030));
        addRenderableWidget(new GlassButton(listX + bw + 8, by, bw, 24, Component.literal("Расположение кнопок"),
                () -> mc.setScreen(new LayoutEditorScreen(this)))
                .slide(0).centered().tip(Component.literal("Перетаскивай кнопки главного меню куда угодно")));
        addRenderableWidget(new GlassButton(listX + 2 * (bw + 8), by, bw, 24, Component.literal("Готово"), this::onClose)
                .slide(0).centered().accent());
    }

    private void buildPage() {
        switch (page) {
            case 0 -> {
                list.add(OptionList.header("Тема"));
                list.add(OptionList.choice("Готовая тема", () -> matchPreset() >= 0 ? PRESET_NAMES[matchPreset()] : "Пользовательская", d -> {
                    int cur = matchPreset();
                    presetIdx = Math.floorMod((cur >= 0 ? cur : presetIdx) + d, PRESETS.length);
                    ThemeConfig.accent = PRESETS[presetIdx][0];
                    ThemeConfig.border = PRESETS[presetIdx][1];
                    ThemeConfig.fireflyColor = PRESETS[presetIdx][2];
                    ThemeConfig.panel = PRESETS[presetIdx][3];
                    ThemeConfig.radius = PRESETS[presetIdx][4];
                    ThemeConfig.fillAlpha = PRESETS[presetIdx][5];
                    ThemeConfig.borderAlpha = PRESETS[presetIdx][6];
                    ThemeConfig.liquid = PRESETS[presetIdx][7] == 1;
                }).hint("Один клик меняет акцент, обводку, частицы, панели и скругление"));
                list.add(OptionList.header("Цвета"));
                list.add(OptionList.color("Акцент", () -> ThemeConfig.accent, v -> ThemeConfig.accent = v));
                list.add(OptionList.color("Обводка", () -> ThemeConfig.border, v -> ThemeConfig.border = v));
                list.add(OptionList.color("Фон кнопок", () -> ThemeConfig.panel, v -> ThemeConfig.panel = v));
                list.add(OptionList.color("Цвет частиц", () -> ThemeConfig.fireflyColor, v -> ThemeConfig.fireflyColor = v));
                list.add(OptionList.header("Форма"));
                list.add(OptionList.choice("Стиль кнопок", () -> ButtonStyles.NAMES[ThemeConfig.buttonStyle],
                        d -> ThemeConfig.buttonStyle = Math.floorMod(ThemeConfig.buttonStyle + d, ButtonStyles.NAMES.length))
                        .hint("Стекло, классика, Bedrock, плоский, контур, неон, ретро и другие"));
                list.add(OptionList.slider("Скругление", 0, 24, () -> ThemeConfig.radius, v -> ThemeConfig.radius = v, " px")
                        .hint("Настоящее круглое скругление со сглаживанием; 24 — почти капсула"));
                list.add(OptionList.slider("Прозрачность заливки", 0, 255, () -> ThemeConfig.fillAlpha, v -> ThemeConfig.fillAlpha = v, ""));
                list.add(OptionList.slider("Прозрачность обводки", 0, 255, () -> ThemeConfig.borderAlpha, v -> ThemeConfig.borderAlpha = v, ""));
            }
            case 1 -> {
                list.add(OptionList.header("Расположение"));
                list.add(OptionList.button("Редактор: кнопки, игрок, библиотека…", () -> mc.setScreen(new LayoutEditorScreen(this)))
                        .hint("Двигай, меняй размер, скрывай и добавляй кнопки, перемещай персонажа"));
                list.add(OptionList.header("Кнопки"));
                list.add(OptionList.slider("Размер кнопок", 80, 120, () -> ThemeConfig.buttonScale, v -> ThemeConfig.buttonScale = v, " %"));
                list.add(OptionList.slider("Сдвиг при наведении", 0, 24, () -> ThemeConfig.slide, v -> ThemeConfig.slide = v, " px"));
                list.add(OptionList.toggle("Тема на ванильных кнопках", () -> ThemeConfig.themeVanillaButtons, v -> ThemeConfig.themeVanillaButtons = v)
                        .hint("Пауза, настройки и другие экраны получают цвета темы"));
                list.add(OptionList.toggle("Создание мира: наше меню первым", () -> ThemeConfig.createWorldFirst, v -> ThemeConfig.createWorldFirst = v));
                list.add(OptionList.header("Главный экран"));
                list.add(OptionList.slider("Размер логотипа", 12, 32, () -> ThemeConfig.logoScale, v -> ThemeConfig.logoScale = v, " /10"));
                list.add(OptionList.toggle("Переливание логотипа", () -> ThemeConfig.titleShimmer, v -> ThemeConfig.titleShimmer = v));
                list.add(OptionList.toggle("Версия и число модов", () -> ThemeConfig.showBadge, v -> ThemeConfig.showBadge = v));
                list.add(OptionList.toggle("Часы и дата", () -> ThemeConfig.showClock, v -> ThemeConfig.showClock = v));
                list.add(OptionList.toggle("Подсказки внизу", () -> ThemeConfig.showTips, v -> ThemeConfig.showTips = v));
            }
            case 2 -> {
                list.add(OptionList.header("Фон"));
                list.add(OptionList.choice("Источник фона", () -> ThemeConfig.BG_MODES[ThemeConfig.bgMode], d -> {
                    ThemeConfig.bgMode = Math.floorMod(ThemeConfig.bgMode + d, ThemeConfig.BG_MODES.length);
                    Backdrop.reload();
                }));
                list.add(OptionList.button("Открыть папку фонов", () -> {
                    java.nio.file.Path d = ThemeConfig.configDir().resolve("rpgmenu_backgrounds");
                    try {
                        java.nio.file.Files.createDirectories(d);
                    } catch (Exception ignored) {
                    }
                    Util.getPlatform().openFile(d.toFile());
                }));
                list.add(OptionList.slider("Смена слайдов", 3, 60, () -> ThemeConfig.slideshowSec, v -> ThemeConfig.slideshowSec = v, " c"));
                list.add(OptionList.slider("Затемнение", 0, 100, () -> ThemeConfig.dim, v -> ThemeConfig.dim = v, " %"));
                list.add(OptionList.slider("Параллакс", 0, 22, () -> ThemeConfig.parallax, v -> ThemeConfig.parallax = v, " px"));
                list.add(OptionList.toggle("Виньетка", () -> ThemeConfig.vignette, v -> ThemeConfig.vignette = v));
                list.add(OptionList.toggle("Фон на всех экранах вне мира", () -> ThemeConfig.backdropEverywhere, v -> ThemeConfig.backdropEverywhere = v));
                list.add(OptionList.header("Частицы"));
                list.add(OptionList.toggle("Включить частицы", () -> ThemeConfig.fireflies, v -> ThemeConfig.fireflies = v));
                list.add(OptionList.choice("Вид", () -> ThemeConfig.PARTICLE_MODES[ThemeConfig.particleMode],
                        d -> ThemeConfig.particleMode = Math.floorMod(ThemeConfig.particleMode + d, ThemeConfig.PARTICLE_MODES.length)));
                list.add(OptionList.slider("Количество", 0, 200, () -> ThemeConfig.fireflyCount, v -> ThemeConfig.fireflyCount = v, ""));
            }
            case 4 -> {
                list.add(OptionList.header("Статистика и достижения"));
                list.add(OptionList.button("Открыть статистику и достижения", () -> mc.setScreen(new com.chronicle.ChronicleScreen(this, com.chronicle.ChronicleScreen.ALL, 0))));
                list.add(OptionList.choice("Свой экран достижений", () -> com.chronicle.Theme.cfg().replaceAdv ? "вкл" : "выкл", d -> com.chronicle.Theme.cycle(0, 1))
                        .hint("Заменяет ванильный экран достижений (клавиша L)"));
                list.add(OptionList.choice("Своя статистика", () -> com.chronicle.Theme.cfg().replaceStats ? "вкл" : "выкл", d -> com.chronicle.Theme.cycle(1, 1)));
                list.add(OptionList.choice("Стиль достижений", () -> net.minecraft.client.resources.language.I18n.get("chronicle.style." + com.chronicle.Theme.STYLE_KEYS[com.chronicle.Theme.cfg().advStyle]),
                        d -> com.chronicle.Theme.cycle(2, d)));
                list.add(OptionList.choice("Масштаб окна", () -> com.chronicle.Theme.cfg().uiScale + " %", d -> com.chronicle.Theme.cycle(3, d)));
            }
            default -> {
                list.add(OptionList.header("Персонаж"));
                list.add(OptionList.toggle("Показывать персонажа", () -> ThemeConfig.showPlayer, v -> ThemeConfig.showPlayer = v));
                list.add(OptionList.slider("Размер", 30, 250, () -> ThemeConfig.playerScale, v -> ThemeConfig.playerScale = v, " %"));
                list.add(OptionList.toggle("Следит за курсором", () -> ThemeConfig.playerFollowMouse, v -> ThemeConfig.playerFollowMouse = v));
                list.add(OptionList.toggle("Дыхание", () -> ThemeConfig.playerIdle, v -> ThemeConfig.playerIdle = v));
                list.add(OptionList.header("Скин"));
                list.add(OptionList.toggle("Свой скин (config/rpgmenu_skin.png)", () -> ThemeConfig.useCustomSkin, v -> ThemeConfig.useCustomSkin = v)
                        .hint("Нужен PNG 64x64; для пиратки удобно"));
                list.add(OptionList.toggle("Тонкие руки (Alex)", () -> ThemeConfig.skinSlim, v -> ThemeConfig.skinSlim = v));
            }
        }
    }

    @Override
    public void onClose() {
        ThemeConfig.save();
        mc.setScreen(parent);
    }

    @Override
    public void removed() {
        ThemeConfig.save();
    }

    // ---------- rendering ----------

    // Screen.render() calls renderBackground itself; we draw our own backdrop in render() instead.
    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (mc.level != null) {
            g.fill(0, 0, width, height, 0xAA000000);
        } else {
            Backdrop.render(g, width, height, mx, my, false);
        }
        Font font = mc.font;
        g.drawString(font, "Настройки RPG Menu", listX, 12, ThemeConfig.accentArgb(), true);
        if (page == 1) {
            g.drawString(font, "Заголовок", listX + 4, 61, 0xFFDDDDDD, false);
            g.drawString(font, "Подзаголовок", listX + 4, 83, 0xFFDDDDDD, false);
        }
        list.render(g, mx, my);
        String hint = list.hoveredHint();
        if (!hint.isEmpty()) {
            g.drawCenteredString(font, font.plainSubstrByWidth(hint, listW), width / 2, height - 52, 0xFFBBBBBB);
        }
        super.render(g, mx, my, pt);
    }

    // ---------- input ----------

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (list.mouseClicked(mx, my, btn)) {
            setFocused(null);
            return true;
        }
        return super.mouseClicked(mx, my, btn);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
        if (list.mouseDragged(mx, my)) return true;
        return super.mouseDragged(mx, my, btn, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int btn) {
        list.mouseReleased();
        return super.mouseReleased(mx, my, btn);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (list.mouseScrolled(mx, my, sy)) return true;
        return super.mouseScrolled(mx, my, sx, sy);
    }
}
