package com.example.rpgmenu;

import com.example.rpgmenu.ui.Backdrop;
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
    private static final String[] TABS = {"Цвета", "Меню", "Фон и эффекты", "Игрок"};
    private static final String[] PRESET_NAMES = {"Золото", "Океан", "Кровь", "Лес", "Фиолет", "Розовый", "Закат", "Лёд",
            "Минимализм Ч/Б", "Жидкое стекло (Apple)"};
    // accent, border, particles, panel, radius, fillAlpha, borderAlpha, liquid
    private static final int[][] PRESETS = {
            {0xFFC857, 0xFFFFFF, 0xFFE680, 0x101018, 6, 100, 90, 0}, {0x4FC3F7, 0xB3E5FC, 0x80DEEA, 0x0B1822, 6, 100, 90, 0},
            {0xE53935, 0xFFCDD2, 0xFF8A80, 0x1A0C0C, 6, 100, 90, 0}, {0x66BB6A, 0xC8E6C9, 0xCCFF90, 0x0E1810, 6, 100, 90, 0},
            {0xAB47BC, 0xE1BEE7, 0xEA80FC, 0x150C1A, 6, 100, 90, 0}, {0xF06292, 0xF8BBD0, 0xFF80AB, 0x1A0C14, 6, 100, 90, 0},
            {0xFF7043, 0xFFCCBC, 0xFFAB40, 0x1A100C, 6, 100, 90, 0}, {0x80DEEA, 0xE0F7FA, 0xFFFFFF, 0x0C1418, 6, 100, 90, 0},
            {0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0x000000, 0, 170, 80, 0},
            {0x7CC4FF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 14, 48, 150, 1}};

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
                list.add(OptionList.info("Тема общая: Chronicle берёт цвета отсюда автоматически."));
                list.add(OptionList.choice("Готовая тема", () -> PRESET_NAMES[presetIdx], d -> {
                    presetIdx = Math.floorMod(presetIdx + d, PRESETS.length);
                    ThemeConfig.accent = PRESETS[presetIdx][0];
                    ThemeConfig.border = PRESETS[presetIdx][1];
                    ThemeConfig.fireflyColor = PRESETS[presetIdx][2];
                    ThemeConfig.panel = PRESETS[presetIdx][3];
                    ThemeConfig.radius = PRESETS[presetIdx][4];
                    ThemeConfig.fillAlpha = PRESETS[presetIdx][5];
                    ThemeConfig.borderAlpha = PRESETS[presetIdx][6];
                    ThemeConfig.liquid = PRESETS[presetIdx][7] == 1;
                }).hint("Один клик меняет сразу акцент, обводку, частицы и цвет панелей"));
                list.add(OptionList.header("Свои цвета"));
                list.add(OptionList.color("Акцент (кнопки, заголовок)", () -> ThemeConfig.accent, v -> ThemeConfig.accent = v)
                        .hint("Верхняя полоса — оттенок, нижняя — тёмный → цвет → белый"));
                list.add(OptionList.color("Обводка кнопок", () -> ThemeConfig.border, v -> ThemeConfig.border = v));
                list.add(OptionList.color("Фон кнопок и панелей", () -> ThemeConfig.panel, v -> ThemeConfig.panel = v));
                list.add(OptionList.color("Цвет частиц", () -> ThemeConfig.fireflyColor, v -> ThemeConfig.fireflyColor = v)
                        .hint("Для светлячков и искр. Снег всегда белый, звёзды — естественных оттенков"));
            }
            case 1 -> {
                list.add(OptionList.header("Расположение"));
                list.add(OptionList.button("Изменить расположение кнопок главного меню…", () -> mc.setScreen(new LayoutEditorScreen(this)))
                        .hint("Двигай кнопки мышью куда угодно: «Продолжить» наверх, «Выйти» вниз и т.д."));
                list.add(OptionList.header("Кнопки"));
                list.add(OptionList.toggle("Тема на ванильных кнопках (пауза, настройки...)", () -> ThemeConfig.themeVanillaButtons, v -> ThemeConfig.themeVanillaButtons = v)
                        .hint("Кнопки Minecraft вне нашего меню тоже получают цвета выбранной темы"));
                list.add(OptionList.toggle("Создание мира: наше меню первым", () -> ThemeConfig.createWorldFirst, v -> ThemeConfig.createWorldFirst = v)
                        .hint("Выключи, чтобы сразу открывалось стандартное окно создания мира"));
                list.add(OptionList.slider("Размер кнопок меню", 80, 120, () -> ThemeConfig.buttonScale, v -> ThemeConfig.buttonScale = v, " %")
                        .hint("80 — мелкие кнопки, 100 — обычные, 120 — увеличенные (применится при открытии меню)"));
                list.add(OptionList.slider("Сдвиг при наведении", 0, 24, () -> ThemeConfig.slide, v -> ThemeConfig.slide = v, " px"));
                list.add(OptionList.slider("Прозрачность заливки", 0, 255, () -> ThemeConfig.fillAlpha, v -> ThemeConfig.fillAlpha = v, ""));
                list.add(OptionList.slider("Прозрачность обводки", 0, 255, () -> ThemeConfig.borderAlpha, v -> ThemeConfig.borderAlpha = v, ""));
                list.add(OptionList.slider("Скругление углов", 0, 12, () -> ThemeConfig.radius, v -> ThemeConfig.radius = v, " px"));
                list.add(OptionList.toggle("Жидкое стекло (блики как в iOS)", () -> ThemeConfig.liquid, v -> ThemeConfig.liquid = v));
                list.add(OptionList.toggle("Звук при наведении", () -> ThemeConfig.hoverSound, v -> ThemeConfig.hoverSound = v));
                list.add(OptionList.header("Главный экран"));
                list.add(OptionList.slider("Размер логотипа", 12, 32, () -> ThemeConfig.logoScale, v -> ThemeConfig.logoScale = v, " /10"));
                list.add(OptionList.toggle("Переливание логотипа", () -> ThemeConfig.titleShimmer, v -> ThemeConfig.titleShimmer = v));
                list.add(OptionList.toggle("Версия и число модов", () -> ThemeConfig.showBadge, v -> ThemeConfig.showBadge = v));
                list.add(OptionList.toggle("Часы и дата", () -> ThemeConfig.showClock, v -> ThemeConfig.showClock = v));
                list.add(OptionList.toggle("Подсказки внизу", () -> ThemeConfig.showTips, v -> ThemeConfig.showTips = v));
                list.add(OptionList.info("Меню перестраивается при следующем открытии главного экрана."));
            }
            case 2 -> {
                list.add(OptionList.header("Фон"));
                list.add(OptionList.choice("Источник фона", () -> ThemeConfig.BG_MODES[ThemeConfig.bgMode], d -> {
                    ThemeConfig.bgMode = Math.floorMod(ThemeConfig.bgMode + d, ThemeConfig.BG_MODES.length);
                    Backdrop.reload();
                }).hint("Скриншоты, свой фон (config/rpgmenu_bg.png), панорама/плитка Minecraft или папка фонов из других версий"));
                list.add(OptionList.button("Открыть папку фонов (кидай сюда PNG из других версий)", () -> {
                    java.nio.file.Path d = ThemeConfig.configDir().resolve("rpgmenu_backgrounds");
                    try {
                        java.nio.file.Files.createDirectories(d);
                    } catch (Exception ignored) {
                    }
                    Util.getPlatform().openFile(d.toFile());
                }));
                list.add(OptionList.slider("Смена слайдов", 3, 60, () -> ThemeConfig.slideshowSec, v -> ThemeConfig.slideshowSec = v, " c"));
                list.add(OptionList.slider("Затемнение", 0, 100, () -> ThemeConfig.dim, v -> ThemeConfig.dim = v, " %"));
                list.add(OptionList.slider("Параллакс за мышью", 0, 22, () -> ThemeConfig.parallax, v -> ThemeConfig.parallax = v, " px"));
                list.add(OptionList.toggle("Виньетка по краям", () -> ThemeConfig.vignette, v -> ThemeConfig.vignette = v));
                list.add(OptionList.toggle("Фон на всех экранах вне мира", () -> ThemeConfig.backdropEverywhere, v -> ThemeConfig.backdropEverywhere = v)
                        .hint("Настройки, выбор языка, создание мира и т.д. получают тот же фон"));
                list.add(OptionList.button("Обновить фон (перечитать скриншоты)", Backdrop::reload));
                list.add(OptionList.header("Частицы"));
                list.add(OptionList.toggle("Включить частицы", () -> ThemeConfig.fireflies, v -> ThemeConfig.fireflies = v));
                list.add(OptionList.choice("Вид", () -> ThemeConfig.PARTICLE_MODES[ThemeConfig.particleMode],
                        d -> ThemeConfig.particleMode = Math.floorMod(ThemeConfig.particleMode + d, ThemeConfig.PARTICLE_MODES.length)));
                list.add(OptionList.slider("Количество", 0, 200, () -> ThemeConfig.fireflyCount, v -> ThemeConfig.fireflyCount = v, ""));
                list.add(OptionList.button("Открыть папку config", () -> Util.getPlatform().openFile(ThemeConfig.configDir().toFile())));
            }
            default -> {
                list.add(OptionList.header("Персонаж на главном экране"));
                list.add(OptionList.toggle("Показывать персонажа", () -> ThemeConfig.showPlayer, v -> ThemeConfig.showPlayer = v));
                list.add(OptionList.slider("Размер", 50, 150, () -> ThemeConfig.playerScale, v -> ThemeConfig.playerScale = v, " %"));
                list.add(OptionList.toggle("Следит за курсором", () -> ThemeConfig.playerFollowMouse, v -> ThemeConfig.playerFollowMouse = v));
                list.add(OptionList.toggle("Дыхание (idle-анимация)", () -> ThemeConfig.playerIdle, v -> ThemeConfig.playerIdle = v));
                list.add(OptionList.header("Скин"));
                list.add(OptionList.info("Скин берётся из твоего аккаунта. Для пиратки — положи файл"));
                list.add(OptionList.info("config/rpgmenu_skin.png (64x64) и включи пункт ниже."));
                list.add(OptionList.toggle("Свой скин из config/rpgmenu_skin.png", () -> ThemeConfig.useCustomSkin, v -> ThemeConfig.useCustomSkin = v));
                list.add(OptionList.toggle("Тонкие руки (Alex)", () -> ThemeConfig.skinSlim, v -> ThemeConfig.skinSlim = v)
                        .hint("Только для своего файла скина"));
                list.add(OptionList.button("Открыть папку config", () -> Util.getPlatform().openFile(ThemeConfig.configDir().toFile())));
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
