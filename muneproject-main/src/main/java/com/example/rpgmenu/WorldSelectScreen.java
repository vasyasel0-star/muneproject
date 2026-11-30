package com.example.rpgmenu;

import com.example.rpgmenu.ui.Backdrop;
import com.example.rpgmenu.ui.Bookmarks;
import com.example.rpgmenu.ui.Gfx;
import com.example.rpgmenu.ui.GlassButton;
import com.example.rpgmenu.ui.ThemeConfig;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/** Replacement for SelectWorldScreen: bookmarks, playtime, search, sorting, world icons. */
public class WorldSelectScreen extends Screen {
    private static final int ROW_H = 46, ROW_GAP = 4;
    private static final String[] SORT_NAMES = {"Недавние", "По имени", "По времени игры"};

    private static final class Entry {
        final LevelSummary summary;
        final String id, name;
        final long lastPlayed;
        volatile long playSeconds = -1;
        ResourceLocation icon;

        Entry(LevelSummary s) {
            summary = s;
            id = s.getLevelId();
            name = s.getLevelName();
            lastPlayed = s.getLastPlayed();
        }
    }

    private final Minecraft mc = Minecraft.getInstance();
    private final Screen parent;
    private final List<Entry> all = new ArrayList<>();
    private final List<Entry> shown = new ArrayList<>();
    private boolean loading = true;

    private EditBox search;
    private GlassButton playBtn, delBtn, sortBtn, favBtn, folderBtn;
    private int sort = 0;
    private boolean favOnly;
    private Entry selected;
    private float scroll, scrollTarget;
    private long lastClickMs, lastMs = Util.getMillis();
    private Entry lastClicked;
    private int listX, listY, listW, listH;

    public WorldSelectScreen(Screen parent) {
        super(Component.literal("Выбор мира"));
        this.parent = parent;
        loadWorlds();
    }

    // ---------- data ----------

    private void loadWorlds() {
        try {
            LevelStorageSource src = mc.getLevelSource();
            src.loadLevelSummaries(src.findLevelCandidates()).thenAccept(list -> mc.execute(() -> {
                all.clear();
                for (LevelSummary s : list) all.add(new Entry(s));
                loading = false;
                for (Entry e : all) {
                    CompletableFuture.runAsync(() ->
                            e.playSeconds = readPlaySeconds(src.getBaseDir().resolve(e.id)));
                }
                loadIcons();
                refilter();
            }));
        } catch (Exception ex) {
            loading = false;
        }
    }

    private static long readPlaySeconds(Path worldDir) {
        Path stats = worldDir.resolve("stats");
        if (!Files.isDirectory(stats)) return 0;
        long ticks = 0;
        try (Stream<Path> files = Files.list(stats)) {
            for (Path p : (Iterable<Path>) files::iterator) {
                if (!p.toString().endsWith(".json")) continue;
                try (Reader r = Files.newBufferedReader(p)) {
                    JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
                    JsonObject st = root.has("stats") ? root.getAsJsonObject("stats") : root;
                    JsonObject custom = st.getAsJsonObject("minecraft:custom");
                    if (custom == null) continue;
                    long t = 0;
                    for (String k : new String[]{"minecraft:play_time", "minecraft:play_one_minute"}) {
                        if (custom.has(k)) t = Math.max(t, custom.get(k).getAsLong());
                    }
                    ticks += t;
                } catch (Exception ignored) {
                }
            }
        } catch (IOException ignored) {
        }
        return ticks / 20;
    }

    private void loadIcons() {
        int i = 0;
        for (Entry e : all) {
            i++;
            if (e.icon != null) continue;
            Path p = e.summary.getIcon();
            if (p == null || !Files.isRegularFile(p)) continue;
            try (InputStream in = Files.newInputStream(p)) {
                NativeImage img = NativeImage.read(in);
                if (img.getWidth() != 64 || img.getHeight() != 64) {
                    img.close();
                    continue;
                }
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(RpgMenuMod.MOD_ID,
                        "world_icon/" + Integer.toHexString(e.id.hashCode()) + "_" + i);
                mc.getTextureManager().register(id, new DynamicTexture(img));
                e.icon = id;
            } catch (Exception ignored) {
            }
        }
    }

    private static String formatPlaytime(long sec) {
        if (sec < 0) return "считаем…";
        if (sec < 60) return "меньше минуты";
        long h = sec / 3600, m = (sec % 3600) / 60;
        return h > 0 ? h + " ч " + m + " мин" : m + " мин";
    }

    // ---------- layout ----------

    @Override
    protected void init() {
        listW = Math.min(width - 80, 640);
        listX = (width - listW) / 2;
        listY = 78;
        listH = Math.max(40, height - listY - 64);

        String prev = search != null ? search.getValue() : "";
        int sortW = 150, favW = 130, gap = 6;
        search = new EditBox(mc.font, listX, 46, listW - sortW - favW - gap * 2, 20, Component.literal("Поиск"));
        search.setHint(Component.literal("Поиск по названию…"));
        search.setValue(prev);
        search.setResponder(s -> refilter());
        addRenderableWidget(search);

        sortBtn = new GlassButton(listX + listW - sortW - favW - gap, 46, sortW, 20, Component.empty(), () -> {
            sort = (sort + 1) % SORT_NAMES.length;
            refilter();
        }).slide(0).centered();
        addRenderableWidget(sortBtn);

        favBtn = new GlassButton(listX + listW - favW, 46, favW, 20, Component.empty(), () -> {
            favOnly = !favOnly;
            refilter();
        }).slide(0).centered();
        addRenderableWidget(favBtn);

        int by = height - 48, bw = (listW - 32) / 5;
        playBtn = new GlassButton(listX, by, bw, 28, Component.literal("Играть"), this::play).slide(0).centered().accent();
        addRenderableWidget(playBtn);
        addRenderableWidget(new GlassButton(listX + (bw + 8), by, bw, 28, Component.literal("Создать мир"),
                () -> CreateWorldScreen.openFresh(mc, this)).slide(0).centered());
        folderBtn = new GlassButton(listX + (bw + 8) * 2, by, bw, 28, Component.literal("Папка мира"), this::openFolder)
                .slide(0).centered();
        addRenderableWidget(folderBtn);
        delBtn = new GlassButton(listX + (bw + 8) * 3, by, bw, 28, Component.literal("Удалить"), this::confirmDelete)
                .slide(0).centered().danger(0xE03030);
        addRenderableWidget(delBtn);
        addRenderableWidget(new GlassButton(listX + (bw + 8) * 4, by, bw, 28, Component.literal("Назад"),
                this::onClose).slide(0).centered());

        if (!loading) loadIcons();
        refilter();
    }

    private void refilter() {
        if (sortBtn == null) return;
        sortBtn.setMessage(Component.literal("Сортировка: " + SORT_NAMES[sort]));
        favBtn.setMessage(Component.literal(favOnly ? "★ Только избранные" : "☆ Все миры"));

        String q = search.getValue().trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Entry e : all) {
            if (favOnly && !Bookmarks.has(e.id)) continue;
            if (!q.isEmpty() && !e.name.toLowerCase(Locale.ROOT).contains(q)
                    && !e.id.toLowerCase(Locale.ROOT).contains(q)) continue;
            shown.add(e);
        }
        Comparator<Entry> cmp = switch (sort) {
            case 1 -> Comparator.comparing(e -> e.name.toLowerCase(Locale.ROOT));
            case 2 -> Comparator.comparingLong((Entry e) -> e.playSeconds).reversed();
            default -> Comparator.comparingLong((Entry e) -> e.lastPlayed).reversed();
        };
        shown.sort(Comparator.comparing((Entry e) -> !Bookmarks.has(e.id)).thenComparing(cmp));

        if (selected == null || !shown.contains(selected)) selected = shown.isEmpty() ? null : shown.get(0);
        clampScroll();
        updateButtons();
    }

    private void updateButtons() {
        if (playBtn == null) return;
        playBtn.active = selected != null && !selected.summary.isDisabled();
        delBtn.active = selected != null;
        if (folderBtn != null) folderBtn.active = selected != null;
    }

    private void clampScroll() {
        float max = Math.max(0, shown.size() * (ROW_H + ROW_GAP) - ROW_GAP - listH);
        scrollTarget = Math.max(0, Math.min(max, scrollTarget));
        scroll = Math.max(0, Math.min(max, scroll));
    }

    // ---------- actions ----------

    private void play() {
        Entry e = selected;
        if (e == null || e.summary.isDisabled()) return;
        mc.createWorldOpenFlows().openWorld(e.id, () -> mc.setScreen(new WorldSelectScreen(parent)));
    }

    private void openFolder() {
        Entry e = selected;
        if (e == null) return;
        try {
            Util.getPlatform().openFile(mc.getLevelSource().getBaseDir().resolve(e.id).toFile());
        } catch (Exception ignored) {
        }
    }

    private void confirmDelete() {
        Entry e = selected;
        if (e == null) return;
        mc.setScreen(new ConfirmScreen(yes -> {
            if (yes) {
                try (var access = mc.getLevelSource().createAccess(e.id)) {
                    access.deleteLevel();
                    Bookmarks.remove(e.id);
                } catch (IOException ignored) {
                }
            }
            mc.setScreen(new WorldSelectScreen(parent));
        }, Component.literal("Удалить мир?"),
                Component.literal("«" + e.name + "» будет удалён безвозвратно."),
                Component.literal("Удалить"), CommonComponents.GUI_CANCEL));
    }

    @Override
    public void onClose() {
        mc.setScreen(parent);
    }

    @Override
    public void removed() {
        for (Entry e : all) {
            if (e.icon != null) {
                mc.getTextureManager().release(e.icon);
                e.icon = null;
            }
        }
    }

    // ---------- input ----------

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (super.mouseClicked(mx, my, btn)) return true;
        if (btn == 0 && mx >= listX && mx < listX + listW - 8 && my >= listY && my < listY + listH) {
            double rel = my - listY + scroll;
            int step = ROW_H + ROW_GAP;
            int idx = (int) (rel / step);
            if (idx >= 0 && idx < shown.size() && rel % step < ROW_H) {
                setFocused(null);
                Entry e = shown.get(idx);
                if (mx >= listX + listW - 8 - 34) {
                    Bookmarks.toggle(e.id);
                    selected = e;
                    refilter();
                    return true;
                }
                long now = Util.getMillis();
                boolean dbl = e == lastClicked && now - lastClickMs < 300;
                selected = e;
                lastClicked = e;
                lastClickMs = now;
                updateButtons();
                if (dbl) play();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (super.mouseScrolled(mx, my, sx, sy)) return true;
        scrollTarget -= (float) sy * 36f;
        clampScroll();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (super.keyPressed(key, scan, mods)) return true;
        if (key == GLFW.GLFW_KEY_DOWN) { move(1); return true; }
        if (key == GLFW.GLFW_KEY_UP) { move(-1); return true; }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { play(); return true; }
        if (key == GLFW.GLFW_KEY_DELETE) { confirmDelete(); return true; }
        return false;
    }

    private void move(int d) {
        if (shown.isEmpty()) return;
        int i = Math.max(0, Math.min(shown.size() - 1, shown.indexOf(selected) + d));
        selected = shown.get(i);
        float top = i * (ROW_H + ROW_GAP), bottom = top + ROW_H;
        if (top < scrollTarget) scrollTarget = top;
        else if (bottom > scrollTarget + listH) scrollTarget = bottom - listH;
        clampScroll();
        updateButtons();
    }

    // ---------- rendering ----------

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = Util.getMillis();
        float dt = Math.min((now - lastMs) / 1000f, 0.1f);
        lastMs = now;
        scroll += (scrollTarget - scroll) * Math.min(1f, dt * 14f);

        Backdrop.render(g, width, height, mx, my, false);
        Font font = mc.font;

        var ps = g.pose();
        ps.pushPose();
        ps.translate(listX, 18, 0);
        ps.scale(1.8f, 1.8f, 1f);
        g.drawString(font, "Выбор мира", 0, 0, ThemeConfig.accentArgb(), true);
        ps.popPose();

        long total = 0;
        for (Entry e : all) if (e.playSeconds > 0) total += e.playSeconds;
        String summary = "Миров: " + all.size() + "  ·  Всего наиграно: " + formatPlaytime(total);
        g.drawString(font, summary, listX + listW - font.width(summary), 26, 0xFFCCCCCC, false);

        g.enableScissor(listX, listY, listX + listW, listY + listH);
        int step = ROW_H + ROW_GAP;
        for (int i = 0; i < shown.size(); i++) {
            int rowY = listY + i * step - Math.round(scroll);
            if (rowY + ROW_H < listY) continue;
            if (rowY > listY + listH) break;
            renderRow(g, shown.get(i), rowY, mx, my);
        }
        g.disableScissor();

        float content = shown.size() * step - ROW_GAP;
        if (content > listH) {
            int barH = Math.max(20, (int) (listH * listH / content));
            int barY = listY + (int) ((listH - barH) * (scroll / (content - listH)));
            Gfx.roundRect(g, listX + listW - 4, barY, 3, barH, 1, 0x88FFFFFF);
        }

        if (shown.isEmpty()) {
            String msg = loading ? "Загрузка миров…" : (all.isEmpty() ? "Миров пока нет" : "Ничего не найдено");
            g.drawCenteredString(font, msg, width / 2, listY + 30, 0xFFAAAAAA);
        }

        super.render(g, mx, my, pt);
    }

    private void renderRow(GuiGraphics g, Entry e, int rowY, int mx, int my) {
        Font font = mc.font;
        int rowW = listW - 8;
        boolean hover = mx >= listX && mx < listX + rowW && my >= Math.max(rowY, listY)
                && my < Math.min(rowY + ROW_H, listY + listH);
        boolean sel = e == selected;
        boolean fav = Bookmarks.has(e.id);
        boolean disabled = e.summary.isDisabled();

        int fill = sel ? 0x99303048 : hover ? 0x77202030 : 0x55101018;
        Gfx.roundRect(g, listX, rowY, rowW, ROW_H, 6, fill);
        Gfx.roundOutline(g, listX, rowY, rowW, ROW_H, 6, sel ? ThemeConfig.accentArgb() : 0x33FFFFFF);

        int ix = listX + 7, iy = rowY + 7;
        if (e.icon != null) {
            g.blit(e.icon, ix, iy, 32, 32, 0, 0, 64, 64, 64, 64);
        } else {
            Gfx.roundRect(g, ix, iy, 32, 32, 4, 0xFF3A3A48);
            g.drawCenteredString(font, e.name.isEmpty() ? "?" : e.name.substring(0, 1).toUpperCase(Locale.ROOT),
                    ix + 16, iy + 12, 0xFFFFFFFF);
        }

        int tx = listX + 48;
        g.drawString(font, (fav ? "★ " : "") + e.name, tx, rowY + 6, disabled ? 0xFFFF6B6B : 0xFFFFFFFF, false);

        String mode;
        try {
            mode = e.summary.getGameMode().getShortDisplayName().getString();
        } catch (Exception ex) {
            mode = "";
        }
        if (e.summary.isHardcore()) mode = "Хардкор";
        String date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date(e.lastPlayed));
        g.drawString(font, (mode.isEmpty() ? "" : mode + "  ·  ") + date, tx, rowY + 18, 0xFFBBBBBB, false);

        String line3 = disabled ? "Недоступен (другая версия или повреждён)"
                : "Наиграно: " + formatPlaytime(e.playSeconds);
        g.drawString(font, line3, tx, rowY + 30, disabled ? 0xFFFF6B6B : 0xFFE0C070, false);

        boolean starHover = hover && mx >= listX + rowW - 34;
        String star = fav ? "★" : "☆";
        int starColor = fav ? ThemeConfig.accentArgb() : (starHover ? 0xFFFFFFFF : 0xFF777777);
        g.drawString(font, star, listX + rowW - 22, rowY + ROW_H / 2 - 4, starColor, false);
    }
}
