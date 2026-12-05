package com.example.rpgmenu;

import com.example.rpgmenu.ui.Backdrop;
import com.example.rpgmenu.ui.ButtonLayout;
import com.example.rpgmenu.ui.Gfx;
import com.example.rpgmenu.ui.GlassButton;
import com.example.rpgmenu.ui.ThemeConfig;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.ModListScreen;
import org.lwjgl.glfw.GLFW;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class RpgTitleScreen extends Screen {
    private static final String[] TIPS = {
            "Совет: в «Выборе мира» двойной клик по миру сразу запускает его.",
            "Совет: нажми ★ у мира, чтобы закрепить его вверху списка.",
            "Совет: слайдшоу фона включается в настройках темы → «Фон и эффекты».",
            "Совет: положи rpgmenu_skin.png в папку config — персонаж получит этот скин.",
            "Совет: при создании мира кнопка «Доп. настройки» открывает правила игры.",
            "Совет: Mods → RPG Menu → Config открывает настройки темы.",
            "Совет: в настройках темы есть готовые темы: Киберпанк, Синтвейв, Матрица, Nord, Аврора и другие.",
            "Совет: «Конструктор меню» даёт 8 готовых макетов, откат, выравнивание и три слота.",
            "Совет: свой фон — файл rpgmenu_bg.png в папке config.",
            "Совет: ПКМ по параметру-выбору листает значения назад.",
            "Совет: F2 делает скриншот — он станет новым фоном меню.",
            "Совет: Shift и Ctrl ускоряют кнопки +/- в числовых правилах.",
            "Совет: кнопка «Продолжить» запускает последний мир в один клик.",
            "Совет: Ctrl+K открывает поиск по мирам, серверам, темам и настройкам. Попробуй ввести 2+2*5.",
            "Совет: цифры 1-9 запускают кнопки меню, стрелки и Enter тоже работают.",
            "Совет: режим меню (Док, Карточки, Кольцо, Рейка) меняется в настройках темы → «Меню».",
            "Совет: оставь мышь на 45 секунд — интерфейс уедет и останутся часы."
    };
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm  ·  EEE, d MMM", new Locale("ru"));

    // custom skin cache (config/rpgmenu_skin.png)
    private static ResourceLocation customSkin;
    private static long customSkinStamp = -1;

    private final Minecraft mc = Minecraft.getInstance();
    private PlayerModel<LivingEntity> playerModel;
    private boolean playerSlim;
    private GlassButton continueBtn;
    private final int tipIdx = (int) (Math.random() * TIPS.length);

    private volatile String lastWorldId;
    private volatile String lastWorldInfo;
    private volatile String lastWorldName = "";
    private volatile long lastPlayedMs;
    private volatile long lastPlaySec = -1;
    private volatile List<LevelSummary> worlds = List.of();
    private final Map<String, ResourceLocation> worldIcons = new HashMap<>();
    private MenuModes modes;
    private final List<double[]> ripples = new ArrayList<>();
    private long lastInput = Util.getMillis();
    private int lastMx = -1, lastMy = -1;
    private float idleFade;

    private float bodyYaw;
    private long lastMs = Util.getMillis();

    public RpgTitleScreen() {
        super(Component.literal("RPG Menu"));
        Backdrop.load(Minecraft.getInstance());
        loadCustomSkin(Minecraft.getInstance());
        loadLastWorld();
    }

    private void loadLastWorld() {
        try {
            LevelStorageSource src = mc.getLevelSource();
            src.loadLevelSummaries(src.findLevelCandidates()).thenAccept(list -> {
                List<LevelSummary> sorted = list.stream().filter(x -> !x.isDisabled())
                        .sorted(Comparator.comparingLong(LevelSummary::getLastPlayed).reversed()).toList();
                worlds = sorted;
                if (!sorted.isEmpty()) {
                    LevelSummary first = sorted.get(0);
                    lastWorldId = first.getLevelId();
                    lastWorldName = first.getLevelName();
                    lastPlayedMs = first.getLastPlayed();
                    lastWorldInfo = first.getLevelName() + "  ·  "
                            + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                            .format(new Date(first.getLastPlayed()));
                    java.nio.file.Path dir = src.getBaseDir().resolve(first.getLevelId());
                    CompletableFuture.runAsync(() -> lastPlaySec = WorldSelectScreen.readPlaySeconds(dir));
                }
                mc.execute(() -> {
                    loadIcons();
                    applyContinueState();
                });
            });
        } catch (Exception ignored) {
        }
    }

    /** Icons of the 4 most recent worlds (used by the cards menu). Safe to call repeatedly. */
    private void loadIcons() {
        int n = Math.min(4, worlds.size());
        for (int i = 0; i < n; i++) {
            LevelSummary s = worlds.get(i);
            if (worldIcons.containsKey(s.getLevelId())) continue;
            Path p = s.getIcon();
            if (p == null || !Files.isRegularFile(p)) continue;
            try (InputStream in = Files.newInputStream(p)) {
                NativeImage img = NativeImage.read(in);
                if (img.getWidth() != 64 || img.getHeight() != 64) {
                    img.close();
                    continue;
                }
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(RpgMenuMod.MOD_ID,
                        "title_icon/" + Integer.toHexString(s.getLevelId().hashCode()) + "_" + i);
                mc.getTextureManager().register(id, new DynamicTexture(img));
                worldIcons.put(s.getLevelId(), id);
            } catch (Exception ignored) {
            }
        }
    }

    // ---- data for MenuModes

    boolean hasWorld() {
        return lastWorldId != null;
    }

    String lastWorldName() {
        return lastWorldName;
    }

    long lastPlayed() {
        return lastPlayedMs;
    }

    long lastPlaySec() {
        return lastPlaySec;
    }

    List<LevelSummary> worlds() {
        return worlds;
    }

    ResourceLocation worldIcon(String id) {
        return worldIcons.get(id);
    }

    ResourceLocation lastIcon() {
        return lastWorldId == null ? null : worldIcons.get(lastWorldId);
    }

    void launchWorld(String id) {
        mc.createWorldOpenFlows().openWorld(id, () -> mc.setScreen(new RpgTitleScreen()));
    }

    private void randomWorld() {
        List<LevelSummary> w = worlds;
        if (w.isEmpty()) return;
        launchWorld(w.get(new java.util.Random().nextInt(w.size())).getLevelId());
    }

    public static String ago(long t) {
        long s = Math.max(0, (System.currentTimeMillis() - t) / 1000);
        if (s < 60) return "только что";
        long m = s / 60;
        if (m < 60) return m + " мин назад";
        long hh = m / 60;
        if (hh < 24) return hh + " ч назад";
        long d = hh / 24;
        if (d < 31) return d + " дн назад";
        return DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(t));
    }

    public static String greetingText() {
        int hr = LocalDateTime.now().getHour();
        String g = hr < 5 ? "Доброй ночи" : hr < 12 ? "Доброе утро" : hr < 18 ? "Добрый день" : "Добрый вечер";
        return g + ", " + Minecraft.getInstance().getUser().getName();
    }

    private void applyContinueState() {
        if (continueBtn == null) return;
        if (lastWorldId != null) {
            continueBtn.active = true;
            continueBtn.setSubtitle(lastWorldInfo);
        } else {
            continueBtn.active = false;
            continueBtn.setSubtitle("Нет сохранённых миров");
        }
    }

    private float logoScale() {
        return ThemeConfig.logoScale / 10f;
    }

    /** Кнопка главного меню: id, подпись, вид (0 обычная, 1 главная, 2 значок, 3 красный значок, 4 акцентная малая), размеры. */
    public record Slot(String id, String label, int kind, int x, int y, int w, int h, String tip) {
        public Slot at(int nx, int ny, int nw, int nh) {
            return new Slot(id, label, kind, nx, ny, nw, nh, tip);
        }
    }

    public static String badgeText() {
        return "Minecraft " + SharedConstants.getCurrentVersion().getName() + "  |  Модов: " + ModList.get().size();
    }

    public static String clockText() {
        try {
            return LocalDateTime.now().format(CLOCK);
        } catch (Exception e) {
            return "";
        }
    }

    private final java.util.Map<String, int[]> deco = new java.util.HashMap<>();

    /** The five standard buttons: id, label. */
    public static final String[][] MAIN = {{"continue", "Продолжить"}, {"single", "Одиночная игра"}, {"multi", "Сетевая игра"},
            {"mods", "Моды"}, {"options", "Настройки"}};

    /** Library buttons: id, label. Hidden by default. */
    public static final String[][] OPTIONAL = {
            {"random", "Случайный мир"}, {"stats", "Статистика и достижения"}, {"palette", "Поиск (Ctrl+K)"},
            {"create", "Создать мир"}, {"screens", "Папка скриншотов"}, {"modsdir", "Папка модов"}, {"cfgdir", "Папка config"},
            {"packs", "Папка ресурспаков"}, {"saves", "Папка сохранений"}, {"logs", "Папка логов"}, {"video", "Графика"}
    };

    /** Small live widgets (hidden by default, added in the layout editor): id, label. */
    public static final String[][] WIDGETS = {{"fps", "FPS"}, {"ram", "Память"}};

    public static boolean isOptional(String id) {
        for (String[] o : OPTIONAL) if (o[0].equals(id)) return true;
        for (String[] o : WIDGETS) if (o[0].equals(id)) return true;
        return false;
    }

    private float fpsVal = 60f;

    public static String fpsText(float v) {
        return "FPS: " + Math.round(v);
    }

    public static String ramText() {
        Runtime rt = Runtime.getRuntime();
        long used = (rt.totalMemory() - rt.freeMemory()) >> 20, max = rt.maxMemory() >> 20;
        return "RAM: " + used + " / " + max + " МБ";
    }

    /** Standard layout of buttons для экрана width x height. */
    public static List<Slot> defaultSlots(int width, int height) {
        float bs = ThemeConfig.buttonScale / 100f;
        int left = 40, bw = Math.round(220 * bs);
        int hMain = Math.round(40 * bs), hBtn = Math.round(26 * bs), stepMain = hMain + 12, stepBtn = hBtn + 6;
        float logo = ThemeConfig.logoScale / 10f;
        boolean sub = !ThemeConfig.subtitle.isBlank();
        int y = Math.max(80, (int) (26 + 9 * logo + (sub ? 22 : 12) + 20));
        List<Slot> l = new ArrayList<>();
        l.add(new Slot("continue", "Продолжить", 1, left, y, bw, hMain, null));
        y += stepMain;
        l.add(new Slot("single", "Одиночная игра", 0, left, y, bw, hBtn, null));
        y += stepBtn;
        l.add(new Slot("multi", "Сетевая игра", 0, left, y, bw, hBtn, null));
        y += stepBtn;
        l.add(new Slot("mods", "Моды", 0, left, y, bw, hBtn, null));
        y += stepBtn;
        l.add(new Slot("options", "Настройки", 0, left, y, bw, hBtn, null));

        float ik = Math.min(1f, bs);
        int s = Math.max(16, Math.round(24 * ik)), tw = Math.max(32, Math.round(44 * ik)), gap = 6, ry = height - 16 - s;
        int rx = width - 16 - s;
        l.add(new Slot("exit", "X", 3, rx, ry, s, s, "Выход из игры"));
        rx -= s + gap;
        l.add(new Slot("dir", "Dir", 2, rx, ry, s, s, "Открыть папку .minecraft"));
        rx -= s + gap;
        l.add(new Slot("access", "Ac", 2, rx, ry, s, s, "Специальные возможности"));
        rx -= s + gap;
        l.add(new Slot("lang", "Lg", 2, rx, ry, s, s, "Язык"));
        rx -= tw + gap;
        l.add(new Slot("theme", "Тема", 4, rx, ry, tw, s, "Настройки RPG Menu: цвета, фон, игрок"));
        // movable decorations: logo, version badge, clock
        Font f2 = Minecraft.getInstance().font;
        float lg = ThemeConfig.logoScale / 10f;
        l.add(new Slot("logo", "Логотип", 6, 40, 26, Math.max(20, Math.round(f2.width(ThemeConfig.title) * lg)), Math.max(8, Math.round(9 * lg)), null));
        int bww = f2.width(badgeText()) + 16;
        l.add(new Slot("badge", "Версия", 7, width - 16 - bww, 12, bww, 18, null));
        int cww = Math.max(30, f2.width(clockText()));
        l.add(new Slot("clock", "Часы", 8, width - 16 - cww, 36, cww, 9, null));
        l.add(new Slot("fps", "FPS", 9, width - 16 - f2.width("FPS: 999"), 56, f2.width("FPS: 999"), 9, null));
        int rw = f2.width("RAM: 9999 / 9999 МБ");
        l.add(new Slot("ram", "Память", 10, width - 16 - rw, 72, rw, 12, null));
        // library: hidden until added in the layout editor
        y += stepBtn;
        for (String[] o : OPTIONAL) {
            l.add(new Slot(o[0], o[1], 0, left, y, bw, hBtn, null));
            y += stepBtn;
        }
        return l;
    }

    /** Раскладка с учётом того, что пользователь переставил в редакторе. */
    public static List<Slot> slots(int width, int height) {
        List<Slot> out = new ArrayList<>();
        for (Slot d : defaultSlots(width, height)) {
            int[] r = ButtonLayout.resolve(d.id(), width, height, d.x(), d.y(), d.w(), d.h());
            out.add(d.at(r[0], r[1], r[2], r[3]));
        }
        return out;
    }

    Runnable action(String id) {
        return switch (id) {
            case "continue" -> this::continueGame;
            case "random" -> this::randomWorld;
            case "stats" -> () -> mc.setScreen(new com.chronicle.ChronicleScreen(this, com.chronicle.ChronicleScreen.ALL, 0));
            case "palette" -> () -> mc.setScreen(new PaletteScreen(this));
            case "single" -> () -> mc.setScreen(new WorldSelectScreen(this));
            case "multi" -> () -> mc.setScreen(new JoinMultiplayerScreen(this));
            case "mods" -> () -> mc.setScreen(new ModListScreen(this));
            case "options" -> () -> mc.setScreen(new OptionsScreen(this, mc.options));
            case "exit" -> mc::stop;
            case "dir" -> () -> Util.getPlatform().openFile(mc.gameDirectory);
            case "access" -> () -> mc.setScreen(new AccessibilityOptionsScreen(this, mc.options));
            case "create" -> () -> net.minecraft.client.gui.screens.worldselection.CreateWorldScreen.openFresh(mc, this);
            case "screens" -> () -> Util.getPlatform().openFile(new java.io.File(mc.gameDirectory, "screenshots"));
            case "modsdir" -> () -> Util.getPlatform().openFile(new java.io.File(mc.gameDirectory, "mods"));
            case "cfgdir" -> () -> Util.getPlatform().openFile(ThemeConfig.configDir().toFile());
            case "packs" -> () -> Util.getPlatform().openFile(new java.io.File(mc.gameDirectory, "resourcepacks"));
            case "saves" -> () -> Util.getPlatform().openFile(new java.io.File(mc.gameDirectory, "saves"));
            case "logs" -> () -> Util.getPlatform().openFile(new java.io.File(mc.gameDirectory, "logs"));
            case "video" -> () -> mc.setScreen(new net.minecraft.client.gui.screens.options.VideoSettingsScreen(this, mc, mc.options));
            case "lang" -> () -> mc.setScreen(new LanguageSelectScreen(this, mc.options, mc.getLanguageManager()));
            default -> () -> mc.setScreen(new ThemeSettingsScreen(this));
        };
    }

    @Override
    protected void init() {
        deco.clear();
        continueBtn = null;
        modes = null;
        loadIcons();
        List<MenuModes.Entry> entries = new ArrayList<>();
        int order = 0;
        for (Slot s : slots(width, height)) {
            if (s.kind() >= 6) {
                if (ButtonLayout.visible(s.id(), !isOptional(s.id()))) deco.put(s.id(), new int[] {s.x(), s.y(), s.w(), s.h()});
                continue;
            }
            if (!ButtonLayout.visible(s.id(), !isOptional(s.id()))) continue;
            if (ThemeConfig.menuStyle != 0 && s.kind() <= 1) { // list buttons are replaced by the chosen menu layout
                entries.add(new MenuModes.Entry(s.id(), s.label()));
                continue;
            }
            GlassButton b = new GlassButton(s.x(), s.y(), s.w(), s.h(), Component.literal(s.label()), action(s.id()), true)
                    .style(ButtonLayout.style(s.id())).enter(order++);
            switch (s.kind()) {
                case 0 -> b.scaled();
                case 1 -> b.accent().scaled();
                case 2 -> b.slide(0).centered();
                case 3 -> b.slide(0).centered().danger(0xE03030);
                default -> b.slide(0).centered().accent();
            }
            if (s.tip() != null) b.tip(Component.literal(s.tip()));
            if (s.id().equals("continue")) continueBtn = b;
            addRenderableWidget(b);
        }
        if (ThemeConfig.menuStyle != 0) {
            modes = new MenuModes(this, entries);
            modes.layout(width, height);
        }
        applyContinueState();
    }

    /** Entries of the main list (the five standard buttons and the library ones the user turned on), in order. */
    private List<Slot> menuSlots() {
        List<Slot> out = new ArrayList<>();
        for (Slot s : slots(width, height)) {
            if (s.kind() <= 1 && ButtonLayout.visible(s.id(), !isOptional(s.id()))) out.add(s);
        }
        return out;
    }

    @Override
    public void removed() {
        for (ResourceLocation id : worldIcons.values()) mc.getTextureManager().release(id);
        worldIcons.clear();
    }

    private void continueGame() {
        String id = lastWorldId;
        if (id == null) return;
        mc.createWorldOpenFlows().openWorld(id, () -> mc.setScreen(new RpgTitleScreen()));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = Util.getMillis();
        float dt = Math.min((now - lastMs) / 1000f, 0.1f);
        lastMs = now;
        fpsVal += (1f / Math.max(dt, 0.001f) - fpsVal) * 0.05f;

        if (mx != lastMx || my != lastMy) {
            lastMx = mx;
            lastMy = my;
            lastInput = now;
        }
        boolean idleOn = ThemeConfig.idleSec > 0 && now - lastInput > ThemeConfig.idleSec * 1000L;
        idleFade += ((idleOn ? 1f : 0f) - idleFade) * Math.min(1f, dt * 2.5f);
        float ie = Gfx.outCubic(Math.max(0f, Math.min(1f, idleFade)));

        Backdrop.render(g, width, height, mx, my, true);
        if (ThemeConfig.showPlayer) renderPlayer(g, mx, my, Math.min(1f, dt * 6f));
        g.pose().pushPose();
        if (ie > 0.002f) g.pose().translate(0, ie * (height + 60), 0); // the whole interface slides away when idle
        drawLogo(g);
        drawBadge(g);
        if (ThemeConfig.showTips) drawTip(g);
        drawSearchPill(g, mx, my);
        if (modes != null) modes.render(g, mx, my, dt);
        super.render(g, mx, my, pt);
        g.pose().popPose();
        drawRipples(g, now);
        if (ie > 0.05f) drawIdle(g, ie);
    }

    // ---------- search pill, ripples, idle screen

    private int[] pillRect() {
        int pw = Math.min(190, Math.max(120, width / 3)), ph = 18;
        return new int[] {(width - pw) / 2, 10, pw, ph};
    }

    private void drawSearchPill(GuiGraphics g, int mx, int my) {
        int[] r = pillRect();
        boolean hov = mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
        Gfx.roundRect(g, r[0], r[1], r[2], r[3], r[3] / 2, hov ? 0xAA202030 : 0x66000000);
        Gfx.roundOutline(g, r[0], r[1], r[2], r[3], r[3] / 2, hov ? ThemeConfig.accentArgb() : 0x44FFFFFF);
        String t = "Поиск  ·  Ctrl+K";
        g.drawString(mc.font, t, r[0] + (r[2] - mc.font.width(t)) / 2, r[1] + 5, hov ? 0xFFFFFFFF : 0xFFBBBBBB, false);
    }

    private void drawRipples(GuiGraphics g, long now) {
        ripples.removeIf(r -> now - (long) r[2] > 600L);
        for (double[] r : ripples) {
            float t = (now - (long) r[2]) / 600f;
            int rad = Math.max(2, Math.min(40, Math.round(4 + 36 * Gfx.outCubic(t))));
            int a = Math.round(0xB0 * (1f - t));
            if (a < 4) continue;
            int x = (int) Math.round(r[0]), y = (int) Math.round(r[1]);
            Gfx.roundOutline(g, x - rad, y - rad, rad * 2, rad * 2, rad, (a << 24) | (ThemeConfig.accent & 0xFFFFFF));
        }
    }

    private void drawIdle(GuiGraphics g, float ie) {
        Font font = mc.font;
        int a = Math.round(255 * ie);
        if (a < 8) return;
        int cx = width / 2, cy = (int) (height * 0.38f);
        String time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy, 200);
        ps.scale(5f, 5f, 1f);
        g.drawString(font, time, -font.width(time) / 2, 0, (a << 24) | 0xFFFFFF, true);
        ps.popPose();
        String date = clockText();
        g.drawString(font, date, cx - font.width(date) / 2, cy + 52, (a << 24) | (ThemeConfig.accent & 0xFFFFFF), true);
        String gr = greetingText();
        g.drawString(font, gr, cx - font.width(gr) / 2, cy + 68, (a << 24) | 0xCCCCCC, true);
        String hint = "Пошевели мышью или нажми любую клавишу";
        g.drawString(font, hint, cx - font.width(hint) / 2, height - 24, ((a / 2) << 24) | 0xAAAAAA, false);
    }

    // ---------- input

    private void touch() {
        lastInput = Util.getMillis();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        boolean wasIdle = idleFade > 0.3f;
        touch();
        if (wasIdle) return true; // the first click only wakes the menu up
        if (ThemeConfig.ripples) ripples.add(new double[] {mx, my, (double) Util.getMillis()});
        int[] r = pillRect();
        if (btn == 0 && mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
            mc.setScreen(new PaletteScreen(this));
            return true;
        }
        if (modes != null && modes.click(mx, my, btn)) return true;
        return super.mouseClicked(mx, my, btn);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean wasIdle = idleFade > 0.3f;
        touch();
        if (wasIdle) return true;
        if ((mods & GLFW.GLFW_MOD_CONTROL) == 0) {
            if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) {
                List<Slot> ms = menuSlots();
                int i = key - GLFW.GLFW_KEY_1;
                if (i < ms.size()) {
                    action(ms.get(i).id()).run();
                    return true;
                }
            }
            if (modes != null && modes.key(key)) return true;
            if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && getFocused() == null) {
                if (modes != null && modes.activateSelected()) return true;
                continueGame();
                return true;
            }
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        touch();
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private void drawLogo(GuiGraphics g) {
        int[] lr = deco.get("logo");
        if (lr == null) return;
        Font font = mc.font;
        PoseStack ps = g.pose();
        float sc = logoScale();
        ps.pushPose();
        ps.translate(lr[0], lr[1], 0);
        ps.scale(sc, sc, 1f);
        String t = ThemeConfig.title;
        if (ThemeConfig.titleShimmer && !t.isEmpty()) {
            float x = 0;
            long ms = Util.getMillis();
            for (int i = 0; i < t.length(); i++) {
                String c = String.valueOf(t.charAt(i));
                float k = 0.5f + 0.5f * (float) Math.sin(ms / 450.0 - i * 0.5);
                int col = Gfx.lerpColor(ThemeConfig.accentArgb(), 0xFFFFFFFF, k * 0.65f);
                g.drawString(font, c, Math.round(x), 0, col, true);
                x += font.width(c);
            }
        } else {
            g.drawString(font, t, 0, 0, ThemeConfig.accentArgb(), true);
        }
        ps.popPose();
        if (!ThemeConfig.subtitle.isBlank()) {
            g.drawString(font, ThemeConfig.subtitle, lr[0] + 2, (int) (lr[1] + 9 * sc + 6), 0xFFCCCCCC, false);
        } else if (ThemeConfig.greeting) {
            g.drawString(font, greetingText(), lr[0] + 2, (int) (lr[1] + 9 * sc + 6), 0xFFCCCCCC, false);
        }
    }

    private void drawBadge(GuiGraphics g) {
        Font font = mc.font;
        int[] br = deco.get("badge");
        if (br != null && ThemeConfig.showBadge) {
            String text = badgeText();
            int w = font.width(text) + 16, h = 18;
            Gfx.roundRect(g, br[0], br[1], w, h, ThemeConfig.radius, 0x66000000);
            Gfx.roundOutline(g, br[0], br[1], w, h, ThemeConfig.radius, 0x44FFFFFF);
            g.drawString(font, text, br[0] + 8, br[1] + 5, 0xFFFFFFFF, false);
        }
        int[] cr = deco.get("clock");
        if (cr != null && ThemeConfig.showClock) {
            g.drawString(font, clockText(), cr[0], cr[1], ThemeConfig.accentArgb(), true);
        }
        int[] fr = deco.get("fps");
        if (fr != null) g.drawString(font, fpsText(fpsVal), fr[0], fr[1], 0xFFFFFFFF, true);
        int[] mr = deco.get("ram");
        if (mr != null) {
            Runtime rt = Runtime.getRuntime();
            float frac = Math.max(0f, Math.min(1f, (rt.totalMemory() - rt.freeMemory()) / (float) rt.maxMemory()));
            g.drawString(font, ramText(), mr[0], mr[1], 0xFFFFFFFF, true);
            g.fill(mr[0], mr[1] + 10, mr[0] + mr[2], mr[1] + 11, 0x44FFFFFF);
            g.fill(mr[0], mr[1] + 10, mr[0] + Math.round(mr[2] * frac), mr[1] + 11, ThemeConfig.accentArgb());
        }
    }

    private void drawTip(GuiGraphics g) {
        Font font = mc.font;
        String tip = TIPS[tipIdx];
        int maxW = width - 80 - 4 * 30 - 220;
        if (font.width(tip) > maxW) tip = font.plainSubstrByWidth(tip, maxW - 8) + "…";
        g.drawString(font, tip, 40, height - 22, 0xFFAAAAAA, false);
    }

    // ---------- player ----------

    private void ensureModel(boolean slim) {
        if (playerModel == null || slim != playerSlim) {
            playerSlim = slim;
            playerModel = new PlayerModel<>(
                    mc.getEntityModels().bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
            playerModel.setAllVisible(true);
        }
    }

    private static ResourceLocation loadCustomSkin(Minecraft mc) {
        Path f = ThemeConfig.configDir().resolve("rpgmenu_skin.png");
        try {
            if (!Files.isRegularFile(f)) {
                customSkin = null;
                return null;
            }
            long stamp = Files.getLastModifiedTime(f).toMillis();
            if (customSkin != null && stamp == customSkinStamp) return customSkin;
            try (InputStream in = Files.newInputStream(f)) {
                NativeImage img = NativeImage.read(in);
                if (img.getWidth() != 64 || img.getHeight() != 64) {
                    img.close();
                    return null; // only modern 64x64 skins
                }
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(RpgMenuMod.MOD_ID, "custom_skin");
                mc.getTextureManager().register(id, new DynamicTexture(img));
                customSkin = id;
                customSkinStamp = stamp;
                return id;
            }
        } catch (Exception e) {
            return null;
        }
    }

    /** Default player centre, or the one saved by the layout editor. */
    public static float[] playerCenter(int w, int h) {
        ButtonLayout.Rect r = ButtonLayout.get("player");
        return r == null ? new float[] {w * 0.72f, h * 0.52f} : new float[] {r.fx() * w, r.fy() * h};
    }

    public static float[] playerCenterDefault(int w, int h) {
        return new float[] {w * 0.72f, h * 0.52f};
    }

    /** Pixels per block for the menu character. */
    public static float playerBlock(int h) {
        return h * 0.8f / 2f * ThemeConfig.playerScale / 100f;
    }

    private void renderPlayer(GuiGraphics g, int mx, int my, float k) {
        ResourceLocation tex = null;
        boolean slim = false;
        if (ThemeConfig.useCustomSkin && customSkin != null) {
            tex = customSkin;
            slim = ThemeConfig.skinSlim;
        }
        if (tex == null) {
            PlayerSkin skin = mc.getSkinManager().getInsecureSkin(mc.getGameProfile());
            tex = skin.texture();
            slim = skin.model() == PlayerSkin.Model.SLIM;
        }
        ensureModel(slim);

        float[] pp = playerCenter(width, height);
        float cx = pp[0], cy = pp[1];
        float s = playerBlock(height); // model is 2 blocks tall; s = pixels per block

        float t = Util.getMillis() / 1000f;
        float targetYaw = 0f, headYaw = 0f, headPitch = 0f;
        if (ThemeConfig.playerFollowMouse) {
            targetYaw = Math.max(-35f, Math.min(35f, (mx - cx) / width * 60f));
        }
        bodyYaw += (targetYaw - bodyYaw) * k;
        if (ThemeConfig.playerFollowMouse) {
            float headY = cy - 0.5f * s;
            headYaw = (float) Math.atan((mx - cx) / 220f) - (float) Math.toRadians(bodyYaw);
            headPitch = (float) Math.atan((my - headY) / 220f);
        }

        // Pose the parts by hand. We render ModelPart directly instead of PlayerModel.renderToBuffer:
        // the AgeableListModel behind PlayerModel has "young = true" until prepareMobModel() is called,
        // which made the preview look like a child (small body, big head).
        PlayerModel<LivingEntity> m = playerModel;
        m.head.xRot = headPitch;
        m.head.yRot = headYaw;
        m.body.xRot = 0;
        m.body.yRot = 0;
        float breathe = ThemeConfig.playerIdle ? (float) Math.sin(t * 1.6f) : 0f;
        m.rightArm.xRot = ThemeConfig.playerIdle ? (float) Math.sin(t * 1.1f) * 0.05f : 0f;
        m.leftArm.xRot = -m.rightArm.xRot;
        m.rightArm.zRot = 0.06f + breathe * 0.03f;
        m.leftArm.zRot = -0.06f - breathe * 0.03f;
        m.rightLeg.xRot = 0;
        m.leftLeg.xRot = 0;
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);

        Lighting.setupForEntityInInventory();
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy, 150);
        ps.scale(s, s, s);
        ps.mulPose(Axis.YP.rotationDegrees(180f + bodyYaw));
        ps.translate(0, -0.5f, 0);
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.entityTranslucent(tex));
        ModelPart[] parts = {m.head, m.hat, m.body, m.jacket, m.rightArm, m.rightSleeve, m.leftArm, m.leftSleeve,
                m.rightLeg, m.rightPants, m.leftLeg, m.leftPants};
        for (ModelPart p : parts) {
            p.render(ps, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, -1);
        }
        g.flush();
        ps.popPose();
        Lighting.setupFor3DItems();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
