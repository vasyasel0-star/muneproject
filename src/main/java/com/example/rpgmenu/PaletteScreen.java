package com.example.rpgmenu;

import com.example.rpgmenu.ui.ButtonStyles;
import com.example.rpgmenu.ui.Backdrop;
import com.example.rpgmenu.ui.Gfx;
import com.example.rpgmenu.ui.ThemeConfig;
import com.example.rpgmenu.ui.ThemePresets;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import net.neoforged.neoforge.client.gui.ModListScreen;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Ctrl+K command palette: one search line for worlds, servers, screens, themes, settings and a calculator.
 * Works with the wrong keyboard layout too (ghbdtn -> привет). Theme / style rows apply instantly and keep the palette open.
 */
public class PaletteScreen extends Screen {
    private static final int ROW = 24, MAX_ROWS = 8;
    private static String lastQuery = "";

    private record Cmd(String label, String cat, String hay, ItemStack icon, Runnable run, boolean keep) {}

    private final Screen parent;
    private final Minecraft mc = Minecraft.getInstance();
    private final List<Cmd> base = new ArrayList<>();
    private final List<Cmd> dyn = new ArrayList<>(); // continue, worlds and servers: they load asynchronously
    private List<Cmd> shown = new ArrayList<>();
    private EditBox box;
    private int sel, scroll;
    private int px, py, pw, rowsY;
    private final boolean inWorld;
    private boolean loaded;

    public PaletteScreen(Screen parent) {
        super(Component.literal("Палитра"));
        this.parent = parent;
        this.inWorld = Minecraft.getInstance().level != null;
    }

    // ------------------------------------------------------------------ commands

    private static String norm(String s) {
        return s.toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    private Cmd cmd(String label, String cat, String keys, Item icon, boolean keep, Runnable run) {
        return new Cmd(label, cat, norm(label + " " + cat + " " + keys), new ItemStack(icon), run, keep);
    }

    private void add(String label, String cat, String keys, Item icon, Runnable run) {
        base.add(cmd(label, cat, keys, icon, false, run));
    }

    private void addKeep(String label, String cat, String keys, Item icon, Runnable run) {
        base.add(cmd(label, cat, keys, icon, true, run));
    }

    private void toggle(String name, String keys, BooleanSupplier get, Consumer<Boolean> set) {
        boolean on = get.getAsBoolean();
        addKeep((on ? "Выключить: " : "Включить: ") + name, "Настройка", keys, Items.LEVER, () -> {
            set.accept(!on);
            ThemeConfig.save();
            Backdrop.reload();
            rebuildBase();
        });
    }

    private void folder(String label, String keys, String dir) {
        add(label, "Папка", keys, Items.CHEST, () -> Util.getPlatform().openFile(new File(mc.gameDirectory, dir)));
    }

    private void rebuildBase() {
        base.clear();
        buildBase();
        refilter();
    }

    private void buildBase() {
        Screen p = parent;
        if (!inWorld) {
            add("Одиночная игра", "Экран", "single world singleplayer миры сохранения", Items.GRASS_BLOCK, () -> mc.setScreen(new WorldSelectScreen(p)));
            add("Сетевая игра", "Экран", "multi multiplayer servers сервера онлайн", Items.COMPASS, () -> mc.setScreen(new JoinMultiplayerScreen(p)));
            add("Создать мир", "Экран", "new create world новый", Items.CRAFTING_TABLE,
                    () -> net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, p));
        }
        add("Моды", "Экран", "mods list список", Items.PISTON, () -> mc.setScreen(new ModListScreen(p)));
        add("Настройки Minecraft", "Экран", "options settings", Items.COMPARATOR, () -> mc.setScreen(new OptionsScreen(p, mc.options)));
        add("Графика и видео", "Экран", "video graphics fps render distance дальность прорисовки", Items.ENDER_EYE,
                () -> mc.setScreen(new VideoSettingsScreen(p, mc, mc.options)));
        add("Язык", "Экран", "language lang", Items.NAME_TAG, () -> mc.setScreen(new LanguageSelectScreen(p, mc.options, mc.getLanguageManager())));
        add("Специальные возможности", "Экран", "accessibility", Items.SPYGLASS, () -> mc.setScreen(new AccessibilityOptionsScreen(p, mc.options)));
        add("Настройки RPG Menu", "Экран", "theme rpg menu тема оформление", Items.PAINTING, () -> mc.setScreen(new ThemeSettingsScreen(p)));
        add("Конструктор меню", "Экран", "layout editor макет редактор перетаскивание", Items.CRAFTER, () -> mc.setScreen(new LayoutEditorScreen(p)));
        add("Статистика и достижения", "Экран", "stats advancements chronicle достижения", Items.BOOK,
                () -> mc.setScreen(new com.chronicle.ChronicleScreen(p, com.chronicle.ChronicleScreen.ALL, 0)));
        folder("Открыть папку скриншотов", "screenshots", "screenshots");
        folder("Открыть папку модов", "mods", "mods");
        folder("Открыть папку config", "config конфиги", "config");
        folder("Открыть папку ресурспаков", "resourcepacks", "resourcepacks");
        folder("Открыть папку сохранений", "saves миры", "saves");
        folder("Открыть папку логов", "logs краш", "logs");
        if (!inWorld) add("Выйти из игры", "Игра", "exit quit выход закрыть", Items.BARRIER, mc::stop);

        for (int i = 0; i < ThemePresets.ALL.length; i++) {
            final int idx = i;
            ThemePresets.P t = ThemePresets.ALL[i];
            addKeep("Тема: " + t.name(), "Тема", t.desc() + " theme", Items.PAINTING, () -> {
                ThemePresets.apply(idx);
                ThemeConfig.save();
            });
        }
        for (int i = 0; i < ButtonStyles.NAMES.length; i++) {
            final int idx = i;
            addKeep("Стиль кнопок: " + ButtonStyles.NAMES[i], "Стиль", "button style кнопки", Items.STONE_BUTTON, () -> {
                ThemeConfig.buttonStyle = idx;
                ThemeConfig.save();
            });
        }
        for (int i = 0; i < ThemeConfig.MENU_STYLES.length; i++) {
            final int idx = i;
            add("Режим меню: " + ThemeConfig.MENU_STYLES[i], "Меню", "menu layout dock cards док карточки кольцо рейка", Items.ITEM_FRAME, () -> {
                ThemeConfig.menuStyle = idx;
                ThemeConfig.save();
            });
        }
        for (int i = 0; i < ThemeConfig.BG_MODES.length; i++) {
            final int idx = i;
            addKeep("Фон: " + ThemeConfig.BG_MODES[i], "Фон", "background фон", Items.MAP, () -> {
                ThemeConfig.bgMode = idx;
                Backdrop.reload();
                ThemeConfig.save();
            });
        }
        for (int i = 0; i < ThemeConfig.PARTICLE_MODES.length; i++) {
            final int idx = i;
            addKeep("Частицы: " + ThemeConfig.PARTICLE_MODES[i], "Частицы", "particles эффекты", Items.FIREWORK_STAR, () -> {
                ThemeConfig.particleMode = idx;
                ThemeConfig.fireflies = true;
                ThemeConfig.save();
            });
        }
        String[] accNames = {"Золото", "Красный", "Оранжевый", "Лайм", "Зелёный", "Бирюза", "Голубой", "Синий", "Фиолетовый", "Розовый", "Белый"};
        int[] accRgb = {0xFFC857, 0xE53935, 0xFB8C00, 0x9CCC65, 0x00E676, 0x26C6DA, 0x4FC3F7, 0x5C6BC0, 0xAB47BC, 0xF48FB1, 0xFFFFFF};
        for (int i = 0; i < accNames.length; i++) {
            final int rgb = accRgb[i];
            addKeep("Акцент: " + accNames[i], "Цвет", "accent color цвет", Items.RED_DYE, () -> {
                ThemeConfig.accent = rgb;
                ThemeConfig.save();
            });
        }
        toggle("частицы", "particles частицы эффекты", () -> ThemeConfig.fireflies, v -> ThemeConfig.fireflies = v);
        toggle("звук при наведении", "sound hover звук", () -> ThemeConfig.hoverSound, v -> ThemeConfig.hoverSound = v);
        toggle("персонажа в меню", "player skin персонаж игрок", () -> ThemeConfig.showPlayer, v -> ThemeConfig.showPlayer = v);
        toggle("жидкое стекло", "liquid glass", () -> ThemeConfig.liquid, v -> ThemeConfig.liquid = v);
        toggle("рябь от кликов", "ripples клик", () -> ThemeConfig.ripples, v -> ThemeConfig.ripples = v);
        toggle("приветствие под логотипом", "greeting привет", () -> ThemeConfig.greeting, v -> ThemeConfig.greeting = v);
        toggle("цифры-подсказки на кнопках", "hotkeys цифры", () -> ThemeConfig.menuHotkeys, v -> ThemeConfig.menuHotkeys = v);
        toggle("заставку при бездействии", "idle screensaver заставка", () -> ThemeConfig.idleSec > 0, v -> ThemeConfig.idleSec = v ? 45 : 0);
        toggle("тему на ванильных кнопках", "vanilla buttons", () -> ThemeConfig.themeVanillaButtons, v -> ThemeConfig.themeVanillaButtons = v);
        toggle("наш фон на всех экранах", "backdrop everywhere", () -> ThemeConfig.backdropEverywhere, v -> ThemeConfig.backdropEverywhere = v);
    }

    private void loadDynamic() {
        if (loaded || inWorld) return;
        loaded = true;
        try {
            ServerList sl = new ServerList(mc);
            sl.load();
            for (int i = 0; i < sl.size(); i++) {
                ServerData sd = sl.get(i);
                final ServerData data = sd;
                dyn.add(cmd(sd.name, "Сервер · " + sd.ip, sd.ip + " server сервер играть join", Items.COMPASS, false,
                        () -> ConnectScreen.startConnecting(parent, mc, ServerAddress.parseString(data.ip), data, false)));
            }
        } catch (Exception ignored) {
        }
        try {
            LevelStorageSource src = mc.getLevelSource();
            src.loadLevelSummaries(src.findLevelCandidates()).thenAccept(list -> mc.execute(() -> {
                List<LevelSummary> ws = list.stream().filter(x -> !x.isDisabled())
                        .sorted(Comparator.comparingLong(LevelSummary::getLastPlayed).reversed()).toList();
                List<Cmd> add = new ArrayList<>();
                for (int i = 0; i < ws.size(); i++) {
                    LevelSummary s = ws.get(i);
                    final String id = s.getLevelId();
                    Runnable run = () -> mc.createWorldOpenFlows().openWorld(id, () -> mc.setScreen(new RpgTitleScreen()));
                    if (i == 0) {
                        add.add(cmd("Продолжить: " + s.getLevelName(), "Мир · " + RpgTitleScreen.ago(s.getLastPlayed()),
                                "continue продолжить последний играть " + id, Items.DIAMOND_SWORD, false, run));
                    } else {
                        add.add(cmd(s.getLevelName(), "Мир · " + RpgTitleScreen.ago(s.getLastPlayed()),
                                "world мир сохранение играть " + id, Items.GRASS_BLOCK, false, run));
                    }
                }
                if (!ws.isEmpty()) {
                    final String rid = ws.get(new java.util.Random().nextInt(ws.size())).getLevelId();
                    add.add(cmd("Случайный мир", "Мир", "random surprise случайный сюрприз", Items.ENDER_PEARL, false,
                            () -> mc.createWorldOpenFlows().openWorld(rid, () -> mc.setScreen(new RpgTitleScreen()))));
                }
                dyn.addAll(0, add);
                refilter();
            }));
        } catch (Exception ignored) {
        }
    }

    // ------------------------------------------------------------------ search

    private static final String EN = "qwertyuiop[]asdfghjkl;'zxcvbnm,./";
    private static final String RU = "йцукенгшщзхъфывапролджэячсмитьбю.";

    /** Retypes a string as if the other keyboard layout (EN <-> RU) were active. */
    static String swapLayout(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toLowerCase(Locale.ROOT).toCharArray()) {
            int i = EN.indexOf(c);
            if (i >= 0) {
                b.append(RU.charAt(i));
                continue;
            }
            int j = RU.indexOf(c);
            b.append(j >= 0 ? EN.charAt(j) : c);
        }
        return b.toString();
    }

    private static boolean subsequence(String text, String t) {
        int j = 0;
        for (int i = 0; i < text.length() && j < t.length(); i++) {
            if (text.charAt(i) == t.charAt(j)) j++;
        }
        return j == t.length();
    }

    private static int score(Cmd c, String query) {
        String lab = norm(c.label());
        int total = 0;
        for (String t : query.trim().split("\\s+")) {
            if (t.isEmpty()) continue;
            int s;
            if (lab.startsWith(t)) s = 100;
            else if (lab.contains(" " + t)) s = 70;
            else if (lab.contains(t)) s = 50;
            else if (c.hay().contains(t)) s = 25;
            else if (t.length() >= 3 && subsequence(lab, t)) s = 8;
            else return 0;
            total += s;
        }
        return total;
    }

    private void refilter() {
        String raw = box == null ? lastQuery : box.getValue();
        lastQuery = raw;
        List<Cmd> src = new ArrayList<>(dyn);
        src.addAll(base);
        List<Cmd> out = new ArrayList<>();
        if (raw.isBlank()) {
            for (int i = 0; i < src.size() && out.size() < 80; i++) out.add(src.get(i));
        } else {
            String a = norm(raw), b = norm(swapLayout(raw));
            List<int[]> sc = new ArrayList<>();
            for (int i = 0; i < src.size(); i++) {
                int s = Math.max(score(src.get(i), a), score(src.get(i), b));
                if (s > 0) sc.add(new int[] {s, i});
            }
            sc.sort((x, y) -> x[0] != y[0] ? Integer.compare(y[0], x[0]) : Integer.compare(x[1], y[1]));
            for (int[] e : sc) {
                if (out.size() >= 80) break;
                out.add(src.get(e[1]));
            }
            Cmd calc = calculator(raw);
            if (calc != null) out.add(0, calc);
        }
        shown = out;
        sel = Math.max(0, Math.min(sel, shown.size() - 1));
        if (!raw.equals(lastShownQuery)) sel = 0;
        lastShownQuery = raw;
        scroll = 0;
        clampScroll();
    }

    private String lastShownQuery = "";

    // ------------------------------------------------------------------ calculator

    private Cmd calculator(String raw) {
        String q = raw.trim();
        if (q.length() < 3 || !q.matches("[0-9+\\-*/().,^% ]+") || !q.matches(".*[0-9].*")) return null;
        if (!q.substring(1).matches(".*[+\\-*/^%].*")) return null;
        try {
            Ev ev = new Ev(q);
            double v = ev.expr();
            if (ev.i != ev.s.length()) return null;
            String res = fmt(v);
            return new Cmd("= " + res, "Калькулятор · Enter копирует", "", new ItemStack(Items.REDSTONE),
                    () -> mc.keyboardHandler.setClipboard(res), true);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String fmt(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) throw new ArithmeticException();
        if (v == Math.rint(v) && Math.abs(v) < 1e15) return String.valueOf((long) v);
        String s = String.format(Locale.ROOT, "%.8f", v).replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }

    private static final class Ev {
        final String s;
        int i;

        Ev(String src) {
            s = src.replace(',', '.').replace(" ", "");
        }

        double expr() {
            double v = term();
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c == '+') {
                    i++;
                    v += term();
                } else if (c == '-') {
                    i++;
                    v -= term();
                } else break;
            }
            return v;
        }

        double term() {
            double v = pow();
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c == '*') {
                    i++;
                    v *= pow();
                } else if (c == '/') {
                    i++;
                    v /= pow();
                } else if (c == '%') {
                    i++;
                    v %= pow();
                } else break;
            }
            return v;
        }

        double pow() {
            double v = unary();
            if (i < s.length() && s.charAt(i) == '^') {
                i++;
                v = Math.pow(v, pow());
            }
            return v;
        }

        double unary() {
            if (i < s.length() && s.charAt(i) == '-') {
                i++;
                return -unary();
            }
            if (i < s.length() && s.charAt(i) == '+') {
                i++;
                return unary();
            }
            return atom();
        }

        double atom() {
            if (i < s.length() && s.charAt(i) == '(') {
                i++;
                double v = expr();
                if (i >= s.length() || s.charAt(i) != ')') throw new IllegalArgumentException("bracket");
                i++;
                return v;
            }
            int st = i;
            while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
            if (st == i) throw new IllegalArgumentException("number");
            return Double.parseDouble(s.substring(st, i));
        }
    }

    // ------------------------------------------------------------------ screen

    @Override
    protected void init() {
        pw = Math.min(560, width - 30);
        px = (width - pw) / 2;
        py = Math.max(16, height / 6);
        rowsY = py + 40;
        box = new EditBox(mc.font, px + 34, py + 13, pw - 50, 16, Component.literal("Поиск"));
        box.setBordered(false);
        box.setMaxLength(80);
        box.setHint(Component.literal("Что сделать или найти? Миры, сервера, темы, 2+2*5…"));
        box.setValue(lastQuery);
        box.setResponder(v -> refilter());
        addRenderableWidget(box);
        setInitialFocus(box);
        if (base.isEmpty()) buildBase();
        loadDynamic();
        refilter();
    }

    @Override
    public void resize(Minecraft m, int w, int h) {
        parent.resize(m, w, h);
        super.resize(m, w, h);
    }

    private int visRows() {
        return Math.max(1, Math.min(MAX_ROWS, (height - rowsY - 36) / ROW));
    }

    private void clampScroll() {
        int vis = visRows();
        if (sel < scroll) scroll = sel;
        if (sel >= scroll + vis) scroll = sel - vis + 1;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, shown.size() - vis)));
    }

    private void move(int d) {
        if (shown.isEmpty()) return;
        sel = Math.floorMod(sel + d, shown.size());
        clampScroll();
    }

    private void runSelected() {
        if (shown.isEmpty() || sel < 0 || sel >= shown.size()) return;
        Cmd c = shown.get(sel);
        if (!c.keep()) mc.setScreen(parent);
        c.run().run();
    }

    @Override
    public void onClose() {
        mc.setScreen(parent);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        parent.render(g, -1000, -1000, pt);
        Font f = mc.font;
        g.pose().pushPose();
        g.pose().translate(0, 0, 300); // above the 3D character of the title screen
        g.fill(0, 0, width, height, 0x99000000);

        int vis = Math.min(visRows(), Math.max(1, shown.size()));
        int ph = 40 + vis * ROW + 24;
        Gfx.roundRect(g, px, py, pw, ph, 12, (0xF2 << 24) | ThemeConfig.panel);
        Gfx.roundOutline(g, px, py, pw, ph, 12, (0xA0 << 24) | (ThemeConfig.accent & 0xFFFFFF));
        g.drawString(f, ">", px + 16, py + 17, ThemeConfig.accentArgb(), false);
        g.fill(px + 12, py + 36, px + pw - 12, py + 37, 0x33FFFFFF);

        if (shown.isEmpty()) {
            g.drawCenteredString(f, "Ничего не найдено", px + pw / 2, rowsY + 8, 0xFF999999);
        }
        for (int r = 0; r < vis; r++) {
            int idx = scroll + r;
            if (idx >= shown.size()) break;
            Cmd c = shown.get(idx);
            int y = rowsY + r * ROW;
            if (idx == sel) {
                Gfx.roundRect(g, px + 8, y, pw - 16, ROW - 2, 6, (0x30 << 24) | (ThemeConfig.accent & 0xFFFFFF));
                Gfx.roundOutline(g, px + 8, y, pw - 16, ROW - 2, 6, (0x90 << 24) | (ThemeConfig.accent & 0xFFFFFF));
            }
            g.renderItem(c.icon(), px + 14, y + 3);
            int catW = f.width(c.cat());
            int maxLab = pw - 80 - catW;
            String lab = f.width(c.label()) <= maxLab ? c.label() : f.plainSubstrByWidth(c.label(), Math.max(10, maxLab - 8)) + "…";
            g.drawString(f, lab, px + 38, y + 7, idx == sel ? 0xFFFFFFFF : 0xFFDDDDDD, false);
            g.drawString(f, c.cat(), px + pw - 14 - catW, y + 7, 0xFF8A8A9A, false);
        }
        String foot = shown.size() + " рез.  ·  стрелки: выбор  ·  Enter: выполнить  ·  Esc: закрыть";
        g.drawString(f, f.plainSubstrByWidth(foot, pw - 24), px + 12, py + ph - 15, 0xFF777788, false);

        super.render(g, mx, my, pt);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE || (key == GLFW.GLFW_KEY_K && (mods & GLFW.GLFW_MOD_CONTROL) != 0)) {
            onClose();
            return true;
        }
        if (key == GLFW.GLFW_KEY_DOWN) {
            move(1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_UP) {
            move(-1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_PAGE_DOWN) {
            move(MAX_ROWS);
            return true;
        }
        if (key == GLFW.GLFW_KEY_PAGE_UP) {
            move(-MAX_ROWS);
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB) {
            move((mods & GLFW.GLFW_MOD_SHIFT) != 0 ? -1 : 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            runSelected();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private int rowAt(double mx, double my) {
        if (mx < px + 8 || mx >= px + pw - 8 || my < rowsY) return -1;
        int r = (int) ((my - rowsY) / ROW);
        int vis = Math.min(visRows(), Math.max(1, shown.size()));
        int idx = scroll + r;
        return r < vis && idx < shown.size() ? idx : -1;
    }

    @Override
    public void mouseMoved(double mx, double my) {
        int i = rowAt(mx, my);
        if (i >= 0) sel = i;
        super.mouseMoved(mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        int i = rowAt(mx, my);
        if (i >= 0 && btn == 0) {
            sel = i;
            runSelected();
            return true;
        }
        boolean inside = mx >= px && mx < px + pw && my >= py && my < py + 40 + Math.min(visRows(), Math.max(1, shown.size())) * ROW + 24;
        if (!inside) {
            onClose();
            return true;
        }
        return super.mouseClicked(mx, my, btn);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (shown.size() > visRows()) {
            scroll = Math.max(0, Math.min(scroll - (int) Math.signum(sy), shown.size() - visRows()));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }
}
