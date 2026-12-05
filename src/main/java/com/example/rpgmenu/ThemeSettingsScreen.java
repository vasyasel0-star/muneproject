package com.example.rpgmenu;

import com.example.rpgmenu.ui.Backdrop;
import com.example.rpgmenu.ui.ButtonStyles;
import com.example.rpgmenu.ui.GlassButton;
import com.example.rpgmenu.ui.OptionList;
import com.example.rpgmenu.ui.ThemePresets;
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
    private static final String[] TABS = {"Тема", "Меню", "Фон", "Игрок", "Статистика", "Анимации", "Чат"};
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

    /** Opens the settings straight on the "Чат" tab. */
    public static Screen forChat(Screen parent) {
        page = 6;
        return new ThemeSettingsScreen(parent);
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
        addRenderableWidget(new GlassButton(listX + bw + 8, by, bw, 24, Component.literal("Конструктор меню"),
                () -> mc.setScreen(new LayoutEditorScreen(this)))
                .slide(0).centered().tip(Component.literal("Макеты, перетаскивание, выравнивание, слоты")));
        addRenderableWidget(new GlassButton(listX + 2 * (bw + 8), by, bw, 24, Component.literal("Готово"), this::onClose)
                .slide(0).centered().accent());
    }

    private void addMenuToggle(String[] b) {
        final String id = b[0];
        final boolean def = !RpgTitleScreen.isOptional(id);
        list.add(OptionList.toggle(b[1], () -> com.example.rpgmenu.ui.ButtonLayout.visible(id, def), v -> {
            com.example.rpgmenu.ui.ButtonLayout.setVisible(id, v, def);
            com.example.rpgmenu.ui.ButtonLayout.save();
        }));
    }

    private void buildPage() {
        switch (page) {
            case 0 -> {
                list.add(OptionList.header("Тема"));
                list.add(OptionList.choice("Готовая тема", () -> ThemePresets.match() >= 0 ? ThemePresets.ALL[ThemePresets.match()].name() : "Пользовательская", d -> {
                    int cur = ThemePresets.match();
                    presetIdx = Math.floorMod((cur >= 0 ? cur : presetIdx) + d, ThemePresets.ALL.length);
                    ThemePresets.apply(presetIdx);
                }).hint("Тема меняет цвета, стиль кнопок, частицы и анимированный фон сразу"));
                list.add(OptionList.button("Удиви меня: случайная тема", () -> {
                    int n = ThemePresets.ALL.length;
                    ThemePresets.apply(new java.util.Random().nextInt(n));
                }).hint("Случайная готовая тема"));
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
                list.add(OptionList.header("Вид главного меню"));
                list.add(OptionList.choice("Режим меню", () -> ThemeConfig.MENU_STYLES[ThemeConfig.menuStyle],
                        d -> ThemeConfig.menuStyle = Math.floorMod(ThemeConfig.menuStyle + d, ThemeConfig.MENU_STYLES.length))
                        .hint("Список, Док, Карточки, Кольцо, Рейка. Откройте главное меню, чтобы увидеть. Конструктор меню работает в режиме «Список»"));
                list.add(OptionList.header("Какие кнопки показывать (во всех режимах)"));
                for (String[] b : RpgTitleScreen.MAIN) addMenuToggle(b);
                for (String[] b : RpgTitleScreen.OPTIONAL) addMenuToggle(b);
                list.add(OptionList.header("Удобство"));
                list.add(OptionList.slider("Заставка при бездействии", 0, 300, () -> ThemeConfig.idleSec, v -> ThemeConfig.idleSec = v, " c")
                        .hint("0 = выключено. Через N секунд интерфейс уезжает вниз, остаются крупные часы и персонаж"));
                list.add(OptionList.toggle("Рябь от кликов", () -> ThemeConfig.ripples, v -> ThemeConfig.ripples = v));
                list.add(OptionList.toggle("Приветствие под логотипом", () -> ThemeConfig.greeting, v -> ThemeConfig.greeting = v)
                        .hint("Показывается, если подзаголовок пустой"));
                list.add(OptionList.toggle("Цифры-подсказки на кнопках (1-9)", () -> ThemeConfig.menuHotkeys, v -> ThemeConfig.menuHotkeys = v));
                list.add(OptionList.button("Открыть палитру поиска (Ctrl+K)", () -> mc.setScreen(new PaletteScreen(this)))
                        .hint("Миры, сервера, темы, настройки, калькулятор: всё в одной строке. Работает на любом экране меню"));
                list.add(OptionList.header("Расположение"));
                list.add(OptionList.button("Конструктор меню: макеты, кнопки, игрок…", () -> mc.setScreen(new LayoutEditorScreen(this)))
                        .hint("8 готовых макетов, выравнивание, откат, три слота, «Удиви меня»"));
                list.add(OptionList.header("Кнопки"));
                list.add(OptionList.slider("Размер кнопок (везде)", 60, 120, () -> ThemeConfig.buttonScale, v -> ThemeConfig.buttonScale = v, " %")
                        .hint("Меняет кнопки на всех экранах мода: меню, настройки, выбор и создание мира"));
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
                list.add(OptionList.choice("Стиль анимированного фона", () -> ThemeConfig.PROC_STYLES[ThemeConfig.procStyle], d -> {
                    ThemeConfig.procStyle = Math.floorMod(ThemeConfig.procStyle + d, ThemeConfig.PROC_STYLES.length);
                    ThemeConfig.bgMode = 7;
                    Backdrop.reload();
                }).hint("Синтвейв, неоновый город, северное сияние, чертёж, мягкие пятна. Выбор включает источник «Анимированный фон темы»"));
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
            case 5 -> {
                list.add(OptionList.header("Появление кнопок"));
                list.add(OptionList.choice("Анимация появления", () -> ThemeConfig.ANIM_STYLES[ThemeConfig.animStyle],
                        d -> ThemeConfig.animStyle = Math.floorMod(ThemeConfig.animStyle + d, ThemeConfig.ANIM_STYLES.length))
                        .hint("Как кнопки появляются при открытии меню. Откройте главное меню, чтобы увидеть"));
                list.add(OptionList.header("Наведение"));
                list.add(OptionList.choice("Анимация наведения", () -> ThemeConfig.HOVER_ANIMS[ThemeConfig.hoverAnim],
                        d -> ThemeConfig.hoverAnim = Math.floorMod(ThemeConfig.hoverAnim + d, ThemeConfig.HOVER_ANIMS.length))
                        .hint("Сдвиг, плавное увеличение, свечение или без анимации"));
                list.add(OptionList.slider("Сдвиг при наведении", 0, 24, () -> ThemeConfig.slide, v -> ThemeConfig.slide = v, " px")
                        .hint("Работает при анимации «Сдвиг»"));
                list.add(OptionList.toggle("Звук при наведении", () -> ThemeConfig.hoverSound, v -> ThemeConfig.hoverSound = v));
                list.add(OptionList.toggle("Переливание логотипа", () -> ThemeConfig.titleShimmer, v -> ThemeConfig.titleShimmer = v));
            }
            case 6 -> {
                list.add(OptionList.header("Чат"));
                list.add(OptionList.toggle("Свой чат (вместо ванильного)", () -> ThemeConfig.chatCustom, v -> ThemeConfig.chatCustom = v)
                        .hint("Свой вывод сообщений: повторы сжимаются в (x3), прокрутка, фильтр, Ctrl+клик копирует сообщение"));
                list.add(OptionList.slider("Ширина чата", 25, 80, () -> ThemeConfig.chatWidth, v -> ThemeConfig.chatWidth = v, " %"));
                list.add(OptionList.slider("Строк на экране", 4, 25, () -> ThemeConfig.chatLines, v -> ThemeConfig.chatLines = v, ""));
                list.add(OptionList.choice("Фон чата", () -> ThemeConfig.CHAT_BGS[ThemeConfig.chatBg],
                        d -> ThemeConfig.chatBg = Math.floorMod(ThemeConfig.chatBg + d, ThemeConfig.CHAT_BGS.length))
                        .hint("Минимализм: тонкий фон или совсем без фона. Применяется только к чату"));
                list.add(OptionList.toggle("Время у сообщений", () -> ThemeConfig.chatTime, v -> ThemeConfig.chatTime = v));
                list.add(OptionList.toggle("Подсветка упоминаний ника + звук", () -> ThemeConfig.chatMention, v -> ThemeConfig.chatMention = v)
                        .hint("Если в сообщении есть ваш ник — метка @ и тихий звук"));
                list.add(OptionList.toggle("Рамка ввода и счётчик символов", () -> ThemeConfig.chatFrame, v -> ThemeConfig.chatFrame = v)
                        .hint("Рамка цвета темы вокруг строки ввода, счётчик x/256 и кнопки «Очистить» и «Чат»"));
                list.add(OptionList.toggle("Скрывать вход и выход игроков", () -> ThemeConfig.chatHideJoin, v -> ThemeConfig.chatHideJoin = v));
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
