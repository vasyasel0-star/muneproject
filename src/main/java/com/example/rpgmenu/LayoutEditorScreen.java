package com.example.rpgmenu;

import com.example.rpgmenu.ui.Backdrop;
import com.example.rpgmenu.ui.ButtonLayout;
import com.example.rpgmenu.ui.ButtonStyles;
import com.example.rpgmenu.ui.Gfx;
import com.example.rpgmenu.ui.ThemeConfig;
import com.example.rpgmenu.ui.ThemePresets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Конструктор меню. Холст = настоящий главный экран: тяни кнопки, выделяй рамкой или Shift+клик, выравнивай и распределяй,
 * откатывай шаги (Ctrl+Z / Ctrl+Y). Справа панель: готовые макеты с мини-превью, список элементов и инспектор с числами.
 * Три слота хранят собственные раскладки, «Удиви меня» собирает случайный макет вместе с темой.
 */
public class LayoutEditorScreen extends Screen {
    private static final int SNAP = 5, HANDLE = 9, TB_H = 52, GRID = 8, PW = 212;
    private static final String[] MAIN = {"continue", "single", "multi", "mods", "options"};
    private static final String[] PRESET_NAMES = {"Классика", "По центру", "Справа", "Док", "Дуга", "Плитки", "Каскад", "Минимал"};
    private static final String[] TAB_NAMES = {"Макеты", "Элементы", "Свойства"};
    private static final String[][] GROUPS = {
            {"Меню", "continue", "single", "multi", "mods", "options"},
            {"Быстрые кнопки (по умолчанию скрыты)", "create", "screens", "modsdir", "cfgdir", "packs", "saves", "logs", "video"},
            {"Виджеты (по умолчанию скрыты)", "fps", "ram"},
            {"Значки внизу", "theme", "lang", "access", "dir", "exit"},
            {"Оформление и сцена", "logo", "badge", "clock", "player"}};

    // drag modes
    private static final int D_NONE = 0, D_MOVE = 1, D_RESIZE = 2, D_MARQUEE = 3, D_UI = 4;

    // remembered between openings
    private static boolean gridOn = false, panelOn = true, tbOn = true, tbBottom = false;
    private static int tab = 0;

    @FunctionalInterface
    private interface Act {
        void run(double mx, double my);
    }

    private record Hit(int x, int y, int w, int h, int cy0, int cy1, Act press, Act drag, String tip) {}

    private record Snap(Map<String, int[]> rects, Map<String, Boolean> vis, Map<String, Integer> styles) {}

    private final Screen parent;
    private final Minecraft mc = Minecraft.getInstance();

    private List<RpgTitleScreen.Slot> defaults = List.of();
    private final Map<String, int[]> cur = new LinkedHashMap<>();
    private final Map<String, RpgTitleScreen.Slot> slotById = new LinkedHashMap<>();
    private final Map<String, Boolean> vis = new LinkedHashMap<>();
    private final Map<String, Integer> styles = new LinkedHashMap<>(); // own button style per id (-1 = global)
    private final Set<String> sel = new LinkedHashSet<>();
    private String primary;
    private String hoverId, hoverNext;
    private final List<int[]> guides = new ArrayList<>();
    private int lastW = -1, lastH = -1;

    private final Deque<Snap> undo = new ArrayDeque<>();
    private final Deque<Snap> redo = new ArrayDeque<>();
    private boolean themeTouched;
    private final boolean[] slotHas = new boolean[4];

    private final List<Hit> hits = new ArrayList<>();
    private Hit activeHit;
    private String tipText = "";
    private float scroll, maxScroll;
    private int cy; // cursor for panel content

    private int dragMode = D_NONE;
    private boolean dragPushed;
    private double startMx, startMy;
    private final Map<String, int[]> dragStart = new LinkedHashMap<>();
    private int mqX, mqY, mqX2, mqY2;
    private int scrubX, scrubVal;

    private List<Map<String, int[]>> thumbR;
    private List<Map<String, Boolean>> thumbV;

    public LayoutEditorScreen(Screen parent) {
        super(Component.literal("Конструктор меню"));
        this.parent = parent;
    }

    // ================================================================= model

    private static boolean defVis(String id) {
        return id.equals("player") || !RpgTitleScreen.isOptional(id);
    }

    private boolean isVis(String id) {
        return vis.getOrDefault(id, true);
    }

    /** Standard arrangement for a screen of sw x sh, including the player (center-based rect). */
    private static Map<String, int[]> baseRects(int sw, int sh) {
        Map<String, int[]> r = new LinkedHashMap<>();
        for (RpgTitleScreen.Slot d : RpgTitleScreen.defaultSlots(sw, sh)) r.put(d.id(), new int[] {d.x(), d.y(), d.w(), d.h()});
        float pb = RpgTitleScreen.playerBlock(sh);
        float[] pc = RpgTitleScreen.playerCenterDefault(sw, sh);
        int pw = Math.round(pb), ph = Math.round(2 * pb);
        r.put("player", new int[] {Math.round(pc[0] - pw / 2f), Math.round(pc[1] - ph / 2f), pw, ph});
        return r;
    }

    private static void put(Map<String, int[]> r, String id, int x, int y, int w, int h) {
        int[] a = r.get(id);
        if (a == null) return;
        a[0] = x;
        a[1] = y;
        a[2] = w;
        a[3] = h;
    }

    private static void centerPlayer(Map<String, int[]> r, float cx, float cy) {
        int[] p = r.get("player");
        p[0] = Math.round(cx - p[2] / 2f);
        p[1] = Math.round(cy - p[3] / 2f);
    }

    /** Row of icon buttons (theme, lang, access, dir, exit) starting at startX, left to right. */
    private static void iconsRow(Map<String, int[]> r, int startX) {
        String[] ids = {"theme", "lang", "access", "dir", "exit"};
        int y = r.get("exit")[1];
        int x = startX;
        for (String id : ids) {
            int[] a = r.get(id);
            a[0] = x;
            a[1] = y;
            x += a[2] + 6;
        }
    }

    private static int iconsRowWidth(Map<String, int[]> r) {
        int w = 0;
        for (String id : new String[] {"theme", "lang", "access", "dir", "exit"}) w += r.get(id)[2] + 6;
        return w - 6;
    }

    /** Computes one of the ready-made arrangements. vis is filled with the visibility that goes with it. */
    private static Map<String, int[]> presetRects(int p, int sw, int sh, Map<String, Boolean> visOut) {
        Map<String, int[]> R = baseRects(sw, sh);
        visOut.clear();
        for (String id : R.keySet()) visOut.put(id, defVis(id));
        if (p <= 0) return R;

        int[] cont = R.get("continue"), sing = R.get("single");
        int bw = sing[2], hb = sing[3], hm = cont[3];
        int x0 = cont[0], y0 = cont[1];
        int logoW = R.get("logo")[2];

        switch (p) {
            case 1 -> { // по центру
                int x = (sw - bw) / 2;
                int total = hm + 12 + 4 * hb + 3 * 6;
                int y = Math.max(y0 + 10, (sh - total) / 2 + 12);
                R.get("logo")[0] = (sw - logoW) / 2;
                int[] ys = new int[5];
                ys[0] = y;
                y += hm + 12;
                for (int i = 1; i < 5; i++) {
                    ys[i] = y;
                    y += hb + 6;
                }
                for (int i = 0; i < 5; i++) put(R, MAIN[i], x, ys[i], bw, i == 0 ? hm : hb);
                centerPlayer(R, sw * 0.86f, sh * 0.52f);
                iconsRow(R, (sw - iconsRowWidth(R)) / 2);
            }
            case 2 -> { // справа
                int x = sw - 40 - bw;
                int y = y0;
                put(R, "continue", x, y, bw, hm);
                y += hm + 12;
                for (int i = 1; i < 5; i++) {
                    put(R, MAIN[i], x, y, bw, hb);
                    y += hb + 6;
                }
                R.get("logo")[0] = sw - 40 - logoW;
                put(R, "badge", 16, 12, R.get("badge")[2], R.get("badge")[3]);
                put(R, "clock", 16, 36, R.get("clock")[2], R.get("clock")[3]);
                centerPlayer(R, sw * 0.27f, sh * 0.52f);
                iconsRow(R, 16);
            }
            case 3 -> { // док
                int gap = 8;
                int dw = Math.min(Math.round(150 * Math.min(1.2f, ThemeConfig.bs())), (sw - 48 - 4 * gap) / 5);
                int dh = hb + 8;
                int total = 5 * dw + 4 * gap;
                int x = (sw - total) / 2;
                int y = sh - 16 - R.get("exit")[3] - 14 - dh;
                for (int i = 0; i < 5; i++) put(R, MAIN[i], x + i * (dw + gap), y, dw, dh);
                R.get("logo")[0] = (sw - logoW) / 2;
                centerPlayer(R, sw * 0.5f, sh * 0.44f);
            }
            case 4 -> { // дуга вокруг персонажа
                float pcx = sw * 0.78f, pcy = sh * 0.52f;
                centerPlayer(R, pcx, pcy);
                int bwA = Math.round(bw * 0.78f);
                float rr = sh * 0.42f;
                for (int i = 0; i < 5; i++) {
                    double a = Math.toRadians(-46 + i * 23);
                    int h = i == 0 ? hm : hb;
                    int cxb = Math.round(pcx - (float) Math.cos(a) * rr);
                    int cyb = Math.round(pcy + (float) Math.sin(a) * rr);
                    int x = Math.max(12, cxb - bwA / 2);
                    int y = Mth.clamp(cyb - h / 2, 40, Math.max(40, sh - 40 - h));
                    put(R, MAIN[i], x, y, bwA, h);
                }
            }
            case 5 -> { // плитки 2 x N
                int gap = 6;
                int bwT = bw + 30;
                int tw = (bwT - gap) / 2, th = Math.round(hb * 1.9f);
                int y = y0;
                put(R, "continue", x0, y, bwT, hm + 8);
                y += hm + 8 + gap;
                put(R, "single", x0, y, tw, th);
                put(R, "multi", x0 + tw + gap, y, tw, th);
                y += th + gap;
                put(R, "mods", x0, y, tw, th);
                put(R, "options", x0 + tw + gap, y, tw, th);
            }
            case 6 -> { // каскад
                int w = Math.round(bw * 0.85f);
                for (int i = 0; i < 5; i++) {
                    int[] a = R.get(MAIN[i]);
                    put(R, MAIN[i], x0 + i * 24, a[1], w, a[3]);
                }
            }
            case 7 -> { // минимал: только главное
                visOut.put("multi", false);
                visOut.put("mods", false);
                visOut.put("badge", false);
                visOut.put("clock", false);
                int y = y0;
                put(R, "continue", x0, y, bw, hm);
                y += hm + 12;
                put(R, "single", x0, y, bw, hb);
                y += hb + 6;
                put(R, "options", x0, y, bw, hb);
            }
            default -> {
            }
        }
        for (int[] a : R.values()) {
            a[0] = Math.max(0, Math.min(a[0], Math.max(0, sw - a[2])));
            a[1] = Math.max(0, Math.min(a[1], Math.max(0, sh - a[3])));
        }
        return R;
    }

    private void ensureThumbs() {
        if (thumbR != null) return;
        thumbR = new ArrayList<>();
        thumbV = new ArrayList<>();
        for (int p = 0; p < PRESET_NAMES.length; p++) {
            Map<String, Boolean> v = new LinkedHashMap<>();
            thumbR.add(presetRects(p, 480, 270, v));
            thumbV.add(v);
        }
    }

    private void applyPreset(int p) {
        pushUndo();
        Map<String, Boolean> v = new LinkedHashMap<>();
        Map<String, int[]> r = presetRects(p, width, height, v);
        for (Map.Entry<String, int[]> e : r.entrySet()) cur.put(e.getKey(), e.getValue());
        vis.putAll(v);
        sel.clear();
        primary = null;
    }

    private void surprise() {
        Random rnd = new Random();
        applyPreset(1 + rnd.nextInt(PRESET_NAMES.length - 1));
        ThemePresets.apply(rnd.nextInt(ThemePresets.ALL.length));
        themeTouched = true;
    }

    // ================================================================= undo / redo

    private Snap snap() {
        Map<String, int[]> r = new LinkedHashMap<>();
        for (Map.Entry<String, int[]> e : cur.entrySet()) r.put(e.getKey(), e.getValue().clone());
        return new Snap(r, new LinkedHashMap<>(vis), new LinkedHashMap<>(styles));
    }

    private void pushUndo() {
        undo.push(snap());
        if (undo.size() > 80) undo.removeLast();
        redo.clear();
    }

    private void restore(Snap s) {
        cur.clear();
        for (Map.Entry<String, int[]> e : s.rects().entrySet()) cur.put(e.getKey(), e.getValue().clone());
        vis.clear();
        vis.putAll(s.vis());
        styles.clear();
        styles.putAll(s.styles());
        sel.removeIf(id -> !isVis(id));
        if (primary != null && !sel.contains(primary)) primary = sel.isEmpty() ? null : sel.iterator().next();
    }

    private void doUndo() {
        if (undo.isEmpty()) return;
        redo.push(snap());
        restore(undo.pop());
    }

    private void doRedo() {
        if (redo.isEmpty()) return;
        undo.push(snap());
        restore(redo.pop());
    }

    // ================================================================= init / save

    @Override
    protected void init() {
        Map<String, ButtonLayout.Rect> keep = new LinkedHashMap<>();
        if (lastW > 0) { // окно изменило размер: переводим правки в доли и обратно
            for (Map.Entry<String, int[]> e : cur.entrySet()) {
                int[] r = e.getValue();
                if (e.getKey().equals("player")) {
                    keep.put("player", new ButtonLayout.Rect((r[0] + r[2] / 2f) / lastW, (r[1] + r[3] / 2f) / lastH, 0, 0));
                } else {
                    keep.put(e.getKey(), ButtonLayout.fromPixels(r[0], r[1], r[2], r[3], lastW, lastH));
                }
            }
        }
        defaults = new ArrayList<>(RpgTitleScreen.defaultSlots(width, height));
        float pb = RpgTitleScreen.playerBlock(height);
        float[] pc = RpgTitleScreen.playerCenterDefault(width, height);
        int pw = Math.round(pb), ph = Math.round(2 * pb);
        defaults.add(new RpgTitleScreen.Slot("player", "Игрок", 5, Math.round(pc[0] - pw / 2f), Math.round(pc[1] - ph / 2f), pw, ph, null));
        boolean first = lastW < 0;
        cur.clear();
        slotById.clear();
        for (RpgTitleScreen.Slot d : defaults) {
            slotById.put(d.id(), d);
            ButtonLayout.Rect saved = keep.containsKey(d.id()) ? keep.get(d.id()) : ButtonLayout.get(d.id());
            int[] r;
            if (d.id().equals("player")) {
                r = saved != null
                        ? new int[] {Math.round(saved.fx() * width - pw / 2f), Math.round(saved.fy() * height - ph / 2f), pw, ph}
                        : new int[] {d.x(), d.y(), d.w(), d.h()};
            } else if (saved != null) {
                r = ButtonLayout.resolve(saved, width, height);
            } else {
                r = new int[] {d.x(), d.y(), d.w(), d.h()};
            }
            cur.put(d.id(), r);
            if (first) vis.put(d.id(), d.id().equals("player") ? ThemeConfig.showPlayer : ButtonLayout.visible(d.id(), defVis(d.id())));
            if (first && ButtonLayout.style(d.id()) >= 0) styles.put(d.id(), ButtonLayout.style(d.id()));
        }
        lastW = width;
        lastH = height;
        thumbR = null;
        for (int n = 1; n <= 3; n++) slotHas[n] = ButtonLayout.hasSlot(n);
    }

    private void resetAll() {
        pushUndo();
        for (RpgTitleScreen.Slot d : defaults) {
            cur.put(d.id(), new int[] {d.x(), d.y(), d.w(), d.h()});
            vis.put(d.id(), defVis(d.id()));
        }
        styles.clear();
        sel.clear();
        primary = null;
    }

    /** Back to the standard look of the whole menu: standard layout, no own styles, global style = glass. */
    private void resetStandard() {
        resetAll();
        ThemeConfig.buttonStyle = 0;
        themeTouched = true;
    }

    private void resetSelected() {
        if (sel.isEmpty()) return;
        pushUndo();
        for (String id : sel) {
            RpgTitleScreen.Slot d = slotById.get(id);
            if (d != null) cur.put(id, new int[] {d.x(), d.y(), d.w(), d.h()});
            styles.remove(id);
        }
    }

    private boolean isButton(String id) {
        RpgTitleScreen.Slot d = slotById.get(id);
        return d != null && d.kind() < 5;
    }

    /** Next / previous own style (-1 = global) for every selected button. */
    private void cycleStyle(int d) {
        if (primary == null) return;
        pushUndo();
        int n = ButtonStyles.NAMES.length + 1;
        int next = Math.floorMod(styles.getOrDefault(primary, -1) + 1 + d, n) - 1;
        for (String id : selList()) {
            if (!isButton(id)) continue;
            if (next < 0) styles.remove(id);
            else styles.put(id, next);
        }
    }

    private void styleToAll() {
        if (primary == null) return;
        pushUndo();
        int st = styles.getOrDefault(primary, -1);
        for (String id : cur.keySet()) {
            if (!isButton(id)) continue;
            if (st < 0) styles.remove(id);
            else styles.put(id, st);
        }
    }

    private void saveAndClose() {
        for (RpgTitleScreen.Slot d : defaults) {
            int[] r = cur.get(d.id());
            if (d.id().equals("player")) {
                ThemeConfig.showPlayer = isVis("player");
                if (r[0] == d.x() && r[1] == d.y() && r[3] == d.h()) {
                    ButtonLayout.remove("player");
                } else {
                    ButtonLayout.set("player", new ButtonLayout.Rect((r[0] + r[2] / 2f) / width, (r[1] + r[3] / 2f) / height, 0, 0));
                    float pb = r[3] / 2f;
                    ThemeConfig.playerScale = Mth.clamp(Math.round(pb / (height * 0.4f) * 100f), 30, 250);
                }
                continue;
            }
            if (d.id().equals("logo") && r != null && r[3] != d.h()) {
                ThemeConfig.logoScale = Mth.clamp(Math.round(r[3] / 9f * 10f), 8, 60);
            }
            ButtonLayout.setVisible(d.id(), isVis(d.id()), defVis(d.id()));
            ButtonLayout.setStyle(d.id(), styles.getOrDefault(d.id(), -1));
            if (r == null || (r[0] == d.x() && r[1] == d.y() && r[2] == d.w() && r[3] == d.h())) {
                ButtonLayout.remove(d.id());
            } else {
                ButtonLayout.set(d.id(), ButtonLayout.fromPixels(r[0], r[1], r[2], r[3], width, height));
            }
        }
        ButtonLayout.save();
        ThemeConfig.save();
        mc.setScreen(parent);
    }

    @Override
    public void onClose() {
        if (themeTouched) { // отмена: возвращаем тему, которую трогал «Удиви меня»
            ThemeConfig.resetDefaults();
            ThemeConfig.load();
            Backdrop.reload();
        }
        mc.setScreen(parent);
    }

    private void slotSave(int n) {
        Map<String, ButtonLayout.Rect> rects = new LinkedHashMap<>();
        int ps = ThemeConfig.playerScale;
        for (Map.Entry<String, int[]> e : cur.entrySet()) {
            int[] r = e.getValue();
            if (e.getKey().equals("player")) {
                rects.put("player", new ButtonLayout.Rect((r[0] + r[2] / 2f) / width, (r[1] + r[3] / 2f) / height, 0, 0));
                ps = Mth.clamp(Math.round(r[3] / 2f / (height * 0.4f) * 100f), 30, 250);
            } else {
                rects.put(e.getKey(), ButtonLayout.fromPixels(r[0], r[1], r[2], r[3], width, height));
            }
        }
        ButtonLayout.saveSlot(n, rects, new LinkedHashMap<>(vis), ps);
        slotHas[n] = true;
    }

    private void slotLoad(int n) {
        Map<String, ButtonLayout.Rect> rects = new LinkedHashMap<>();
        Map<String, Boolean> v = new LinkedHashMap<>();
        int ps = ButtonLayout.loadSlot(n, rects, v);
        if (ps < 0) return;
        pushUndo();
        for (RpgTitleScreen.Slot d : defaults) {
            ButtonLayout.Rect s = rects.get(d.id());
            if (d.id().equals("player")) {
                float pb = height * 0.4f * ps / 100f;
                int ph = Math.round(2 * pb), pw = Math.round(ph * d.w() / (float) d.h());
                if (s == null) {
                    cur.put("player", new int[] {d.x(), d.y(), d.w(), d.h()});
                } else {
                    cur.put("player", new int[] {Math.round(s.fx() * width - pw / 2f), Math.round(s.fy() * height - ph / 2f), pw, ph});
                }
            } else if (s != null) {
                cur.put(d.id(), ButtonLayout.resolve(s, width, height));
            } else {
                cur.put(d.id(), new int[] {d.x(), d.y(), d.w(), d.h()});
            }
            vis.put(d.id(), v.getOrDefault(d.id(), defVis(d.id())));
        }
        sel.clear();
        primary = null;
    }

    // ================================================================= align / distribute

    private List<String> selList() {
        List<String> l = new ArrayList<>();
        for (String id : sel) if (isVis(id) && cur.containsKey(id)) l.add(id);
        return l;
    }

    private void clampRect(int[] r) {
        r[0] = Mth.clamp(r[0], 0, Math.max(0, width - r[2]));
        r[1] = Mth.clamp(r[1], 0, Math.max(0, height - r[3]));
    }

    private void align(int type) {
        List<String> l = selList();
        if (l.isEmpty()) return;
        pushUndo();
        int axis = type < 3 ? 0 : 1;
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        if (l.size() == 1) {
            lo = 16;
            hi = (axis == 0 ? width : height) - 16;
        } else {
            for (String id : l) {
                int[] r = cur.get(id);
                lo = Math.min(lo, r[axis]);
                hi = Math.max(hi, r[axis] + r[axis + 2]);
            }
        }
        int mode = type % 3;
        for (String id : l) {
            int[] r = cur.get(id);
            int s = r[axis + 2];
            r[axis] = mode == 0 ? lo : mode == 1 ? (lo + hi - s) / 2 : hi - s;
            clampRect(r);
        }
    }

    private void distribute(int axis) {
        List<String> l = selList();
        if (l.size() < 3) return;
        pushUndo();
        l.sort((a, b) -> Integer.compare(cur.get(a)[axis], cur.get(b)[axis]));
        int lo = cur.get(l.get(0))[axis];
        int[] last = cur.get(l.get(l.size() - 1));
        int hi = last[axis] + last[axis + 2];
        int sum = 0;
        for (String id : l) sum += cur.get(id)[axis + 2];
        float gap = (hi - lo - sum) / (float) (l.size() - 1);
        float pos = lo;
        for (String id : l) {
            int[] r = cur.get(id);
            r[axis] = Math.round(pos);
            pos += r[axis + 2] + gap;
            clampRect(r);
        }
    }

    private void equalize(boolean widthAxis) {
        if (primary == null || !cur.containsKey(primary)) return;
        pushUndo();
        int v = cur.get(primary)[widthAxis ? 2 : 3];
        for (String id : selList()) {
            RpgTitleScreen.Slot d = slotById.get(id);
            if (d == null || d.kind() >= 5) continue;
            int[] r = cur.get(id);
            r[widthAxis ? 2 : 3] = v;
            clampRect(r);
        }
    }

    private void toggleVis(String id) {
        pushUndo();
        boolean n = !isVis(id);
        vis.put(id, n);
        if (n) {
            sel.clear();
            sel.add(id);
            primary = id;
        } else {
            sel.remove(id);
            if (id.equals(primary)) primary = sel.isEmpty() ? null : sel.iterator().next();
        }
    }

    // ================================================================= immediate-mode UI

    private Font fnt() {
        return mc.font;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private boolean over(int mx, int my, int x, int y, int w, int h, int c0, int c1) {
        return inside(mx, my, x, y, w, h) && my >= c0 && my < c1;
    }

    private void uiButton(GuiGraphics g, int mx, int my, int x, int y, int w, int h, String label, boolean accent, int danger,
                          boolean enabled, int c0, int c1, String tip, Runnable r) {
        if (y + h < c0 || y > c1) return;
        boolean hv = enabled && over(mx, my, x, y, w, h, c0, c1);
        ButtonStyles.draw(g, x, y, w, h, hv ? 1f : 0f, enabled, accent, danger);
        Font f = fnt();
        String t = f.plainSubstrByWidth(label, Math.max(4, w - 6));
        int col = !enabled ? 0xFF888888 : (accent && hv ? 0xFF1A1A1A : 0xFFFFFFFF);
        g.drawString(f, t, x + (w - f.width(t)) / 2, y + (h - 8) / 2, col, false);
        if (enabled) hits.add(new Hit(x, y, w, h, c0, c1, (a, b) -> r.run(), null, tip));
    }

    private void uiIcon(GuiGraphics g, int mx, int my, int x, int y, int w, int h, int icon, boolean enabled, String tip, Runnable r) {
        boolean hv = enabled && over(mx, my, x, y, w, h, 0, height);
        ButtonStyles.draw(g, x, y, w, h, hv ? 1f : 0f, enabled, false, 0);
        int col = !enabled ? 0xFF666666 : hv ? ThemeConfig.accentArgb() : 0xFFFFFFFF;
        drawAlignIcon(g, x + (w - 12) / 2, y + (h - 12) / 2, icon, col);
        if (enabled) hits.add(new Hit(x, y, w, h, 0, height, (a, b) -> r.run(), null, tip));
    }

    private static void drawAlignIcon(GuiGraphics g, int x, int y, int type, int c) {
        switch (type) {
            case 0 -> { g.fill(x, y, x + 1, y + 12, c); g.fill(x + 2, y + 2, x + 10, y + 5, c); g.fill(x + 2, y + 7, x + 7, y + 10, c); }
            case 1 -> { g.fill(x + 5, y, x + 6, y + 12, c); g.fill(x + 1, y + 2, x + 10, y + 5, c); g.fill(x + 3, y + 7, x + 8, y + 10, c); }
            case 2 -> { g.fill(x + 11, y, x + 12, y + 12, c); g.fill(x + 2, y + 2, x + 10, y + 5, c); g.fill(x + 5, y + 7, x + 10, y + 10, c); }
            case 3 -> { g.fill(x, y, x + 12, y + 1, c); g.fill(x + 2, y + 2, x + 5, y + 10, c); g.fill(x + 7, y + 2, x + 10, y + 7, c); }
            case 4 -> { g.fill(x, y + 5, x + 12, y + 6, c); g.fill(x + 2, y + 1, x + 5, y + 10, c); g.fill(x + 7, y + 3, x + 10, y + 8, c); }
            case 5 -> { g.fill(x, y + 11, x + 12, y + 12, c); g.fill(x + 2, y + 2, x + 5, y + 10, c); g.fill(x + 7, y + 5, x + 10, y + 10, c); }
            case 6 -> { g.fill(x, y, x + 1, y + 12, c); g.fill(x + 11, y, x + 12, y + 12, c); g.fill(x + 5, y + 2, x + 7, y + 10, c); }
            default -> { g.fill(x, y, x + 12, y + 1, c); g.fill(x, y + 11, x + 12, y + 12, c); g.fill(x + 2, y + 5, x + 10, y + 7, c); }
        }
    }

    private void uiHeader(GuiGraphics g, String text, int x, int w) {
        g.drawString(fnt(), text, x + 2, cy + 2, ThemeConfig.accentArgb(), false);
        g.fill(x, cy + 13, x + w, cy + 14, 0x33FFFFFF);
        cy += 18;
    }

    // ================================================================= render

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        hits.clear();
        hoverId = hoverNext;
        hoverNext = null;
        if (mc.level == null) Backdrop.render(g, width, height, mx, my, false);
        else g.fill(0, 0, width, height, 0xAA000000);
        Font font = fnt();

        // направляющие: центр экрана и сетка
        g.fill(width / 2, 0, width / 2 + 1, height, 0x14FFFFFF);
        g.fill(0, height / 2, width, height / 2 + 1, 0x14FFFFFF);
        if (gridOn) {
            for (int x = 0; x < width; x += GRID) g.fill(x, 0, x + 1, height, (x % (GRID * 4) == 0) ? 0x16FFFFFF : 0x0AFFFFFF);
            for (int y = 0; y < height; y += GRID) g.fill(0, y, width, y + 1, (y % (GRID * 4) == 0) ? 0x16FFFFFF : 0x0AFFFFFF);
        }

        int acc = ThemeConfig.accentArgb();
        int idle = (Mth.clamp(ThemeConfig.borderAlpha, 0, 255) << 24) | ThemeConfig.border;
        for (String id : drawOrder()) {
            if (!isVis(id)) continue;
            drawMock(g, font, id, cur.get(id), mx, my, sel.contains(id), acc, idle);
        }

        for (int[] gd : guides) {
            if (gd[0] == 0) g.fill(gd[1], 0, gd[1] + 1, height, 0xCC000000 | (acc & 0xFFFFFF));
            else g.fill(0, gd[1], width, gd[1] + 1, 0xCC000000 | (acc & 0xFFFFFF));
        }
        if (dragMode == D_MARQUEE) {
            int x1 = Math.min(mqX, mqX2), y1 = Math.min(mqY, mqY2), x2 = Math.max(mqX, mqX2), y2 = Math.max(mqY, mqY2);
            g.fill(x1, y1, x2, y2, 0x22000000 | (acc & 0xFFFFFF));
            Gfx.roundOutline(g, x1, y1, Math.max(1, x2 - x1), Math.max(1, y2 - y1), 0, acc);
        }
        if (dragMode == D_MOVE || dragMode == D_RESIZE) { // подсказка с числами рядом с перетаскиваемым элементом
            int[] r = primary != null ? cur.get(primary) : null;
            if (r != null) {
                String info = dragMode == D_MOVE ? r[0] + ", " + r[1] : r[2] + " × " + r[3];
                int ty = r[1] > 14 ? r[1] - 12 : r[1] + r[3] + 4;
                g.fill(r[0], ty - 1, r[0] + font.width(info) + 6, ty + 10, 0xCC000000);
                g.drawString(font, info, r[0] + 3, ty + 1, 0xFFFFFFFF, false);
            }
        }

        drawToolbar(g, font, mx, my);
        if (panelOn) drawPanel(g, font, mx, my);

        // подсказка внизу
        tipText = "";
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (h.tip() != null && over(mx, my, h.x(), h.y(), h.w(), h.h(), h.cy0(), h.cy1())) {
                tipText = h.tip();
                break;
            }
        }
        String bottom = !tipText.isEmpty() ? tipText
                : "Shift+клик и рамка — несколько · Ctrl+Z/Y — откат · G — сетка · Tab — панель · T — верхнее меню · Alt — без прилипания";
        int bw = font.width(bottom) + 12;
        int bx = Math.max(4, (width - (panelOn ? PW + 6 : 0) - bw) / 2);
        int hy = tbOn && tbBottom ? height - TB_H - 3 : height - 3;
        g.fill(bx, hy - 12, bx + bw, hy, 0xAA000000);
        g.drawString(font, bottom, bx + 6, hy - 10, 0xFFCCCCCC, false);
    }

    private List<String> drawOrder() {
        List<String> o = new ArrayList<>();
        if (cur.containsKey("player") && !sel.contains("player")) o.add("player");
        for (String id : cur.keySet()) if (!id.equals("player") && !sel.contains(id)) o.add(id);
        for (String id : sel) if (cur.containsKey(id)) o.add(id);
        return o;
    }

    private void drawToolbar(GuiGraphics g, Font font, int mx, int my) {
        int oy = tbBottom ? height - TB_H : 0;
        if (!tbOn) { // свёрнуто: одна маленькая кнопка, остальное место свободно
            uiButton(g, mx, my, 8, oy + (tbBottom ? TB_H - 24 : 4), 70, 20, "Меню", true, 0, true, 0, height, "Показать панель инструментов (T)", () -> tbOn = true);
            return;
        }
        if (tbBottom) g.fillGradient(0, oy, width, height, 0x00000000, 0xCC000000);
        else g.fillGradient(0, 0, width, TB_H, 0xCC000000, 0x00000000);
        int x = 8, y = oy + 4;
        uiButton(g, mx, my, x, y, 64, 20, "Готово", true, 0, true, 0, height, "Сохранить раскладку и выйти", this::saveAndClose);
        x += 70;
        uiButton(g, mx, my, x, y, 56, 20, "Отмена", false, 0, true, 0, height, "Выйти без сохранения (Esc)", this::onClose);
        x += 66;
        uiButton(g, mx, my, x, y, 50, 20, "Откат", false, 0, !undo.isEmpty(), 0, height, "Отменить действие (Ctrl+Z)", this::doUndo);
        x += 54;
        uiButton(g, mx, my, x, y, 54, 20, "Повтор", false, 0, !redo.isEmpty(), 0, height, "Вернуть отменённое (Ctrl+Y)", this::doRedo);
        x += 60;
        uiButton(g, mx, my, x, y, 50, 20, "Сетка", gridOn, 0, true, 0, height, "Сетка 8 px и прилипание к ней (G)", () -> gridOn = !gridOn);
        x += 56;
        uiButton(g, mx, my, x, y, 62, 20, "Сбросить", false, 0xE03030, true, 0, height, "Вернуть стандартное расположение, стили кнопок и стиль «Стекло»", this::resetStandard);
        x += 68;
        uiButton(g, mx, my, x, y, 56, 20, tbBottom ? "Вверх" : "Вниз", false, 0, true, 0, height, "Перенести панель инструментов вверх или вниз", () -> tbBottom = !tbBottom);
        x += 62;
        uiButton(g, mx, my, x, y, 62, 20, "Свернуть", false, 0, true, 0, height, "Спрятать панель, чтобы она не мешала (T)", () -> tbOn = false);
        int px = width - 72 - (panelOn ? 0 : 0);
        uiButton(g, mx, my, px, y, 64, 20, panelOn ? "Панель ›" : "‹ Панель", false, 0, true, 0, height, "Показать или скрыть панель (Tab)", () -> panelOn = !panelOn);

        // второй ряд: выравнивание
        int n = selList().size();
        int ix = 8, iy = oy + 28, iw = 22, ih = 18;
        String[] tips = {"Выровнять по левому краю", "Выровнять по центру", "Выровнять по правому краю", "Выровнять по верхнему краю",
                "Выровнять по середине", "Выровнять по нижнему краю", "Равные интервалы по горизонтали (от 3 элементов)", "Равные интервалы по вертикали (от 3 элементов)"};
        for (int i = 0; i < 8; i++) {
            final int type = i;
            boolean en = i < 6 ? n >= 1 : n >= 3;
            uiIcon(g, mx, my, ix, iy, iw, ih, i, en, tips[i], () -> {
                if (type < 6) align(type);
                else distribute(type == 6 ? 0 : 1);
            });
            ix += iw + (i == 2 || i == 5 ? 8 : 2);
        }
        String info;
        if (primary != null && cur.containsKey(primary)) {
            int[] r = cur.get(primary);
            info = (n > 1 ? "Выбрано: " + n + "  ·  " : "") + slotName(primary) + "   x " + r[0] + "  y " + r[1] + "   " + r[2] + " × " + r[3];
        } else {
            info = "Выбери элемент на холсте";
        }
        g.drawString(font, info, ix + 8, iy + 5, ThemeConfig.accentArgb(), true);
    }

    private String slotName(String id) {
        RpgTitleScreen.Slot s = slotById.get(id);
        if (s == null) return id;
        return s.label().length() <= 3 && s.tip() != null ? s.tip() : s.label();
    }

    // ---------------------------------------------------------------- panel

    private int panelX() {
        return width - PW - 6;
    }

    private void drawPanel(GuiGraphics g, Font font, int mx, int my) {
        int px = panelX(), py = panelY(), pw = PW, ph = panelH();
        int rad = Math.min(ThemeConfig.radius, 10);
        Gfx.roundRect(g, px, py, pw, ph, rad, 0xE6000000 | (Gfx.scale(ThemeConfig.panel, 0.7f) & 0xFFFFFF));
        Gfx.roundOutline(g, px, py, pw, ph, rad, (Mth.clamp(ThemeConfig.borderAlpha, 40, 255) << 24) | ThemeConfig.border);

        int tw = (pw - 12) / 3;
        for (int i = 0; i < 3; i++) {
            final int t = i;
            uiButton(g, mx, my, px + 6 + i * tw, py + 5, tw - 2, 16, TAB_NAMES[i], tab == i, 0, true, 0, height, null, () -> {
                tab = t;
                scroll = 0;
            });
        }
        int top = py + 26, bot = py + ph - 4;
        g.enableScissor(px + 2, top, px + pw - 2, bot);
        scroll = Mth.clamp(scroll, 0, maxScroll);
        cy = top - Math.round(scroll) + 2;
        int ix = px + 8, iw = pw - 16;
        switch (tab) {
            case 0 -> tabLayouts(g, font, mx, my, ix, iw, top, bot);
            case 1 -> tabElements(g, font, mx, my, ix, iw, top, bot);
            default -> tabProps(g, font, mx, my, ix, iw, top, bot);
        }
        int contentH = cy + Math.round(scroll) - top;
        maxScroll = Math.max(0, contentH - (bot - top) + 4);
        g.disableScissor();
        if (maxScroll > 0) { // ползунок прокрутки
            int bh = Math.max(12, Math.round((bot - top) * (bot - top) / (float) (contentH + 4)));
            int by = top + Math.round((bot - top - bh) * (scroll / maxScroll));
            g.fill(px + pw - 5, by, px + pw - 3, by + bh, 0x88FFFFFF);
        }
    }

    private void tabLayouts(GuiGraphics g, Font font, int mx, int my, int ix, int iw, int top, int bot) {
        ensureThumbs();
        uiButton(g, mx, my, ix, cy, iw, 22, "Удиви меня: макет + тема", true, 0, true, top, bot,
                "Случайный макет вместе со случайной темой. Откат вернёт макет", this::surprise);
        cy += 28;
        uiHeader(g, "Готовые макеты", ix, iw);
        int gap = 6, cw = (iw - gap) / 2;
        int thumbH = Math.round(cw * 270f / 480f), cardH = thumbH + 14;
        int acc = ThemeConfig.accentArgb();
        for (int p = 0; p < PRESET_NAMES.length; p++) {
            int x = ix + (p % 2) * (cw + gap), y = cy + (p / 2) * (cardH + gap);
            if (y + cardH < top || y > bot) continue;
            boolean hv = over(mx, my, x, y, cw, cardH, top, bot);
            Gfx.roundRect(g, x, y, cw, cardH, 4, hv ? 0x66FFFFFF : 0x33FFFFFF);
            Gfx.roundOutline(g, x, y, cw, cardH, 4, hv ? acc : 0x44FFFFFF);
            // мини-превью: тот же расчёт, что и при применении, в масштабе 480 x 270
            int tx = x + 3, ty = y + 3, tww = cw - 6, thh = thumbH - 3;
            g.fill(tx, ty, tx + tww, ty + thh, 0x88000000);
            float k = tww / 480f;
            Map<String, int[]> R = thumbR.get(p);
            Map<String, Boolean> V = thumbV.get(p);
            for (Map.Entry<String, int[]> e : R.entrySet()) {
                String id = e.getKey();
                if (!V.getOrDefault(id, true)) continue;
                int[] r = e.getValue();
                int x1 = tx + Math.round(r[0] * k), y1 = ty + Math.round(r[1] * k);
                int x2 = Math.max(x1 + 1, tx + Math.round((r[0] + r[2]) * k)), y2 = Math.max(y1 + 1, ty + Math.round((r[1] + r[3]) * k));
                int col;
                if (id.equals("continue")) col = 0xDD000000 | ThemeConfig.accent;
                else if (id.equals("logo")) col = 0xAA000000 | ThemeConfig.accent;
                else if (id.equals("player")) col = 0x55FFFFFF;
                else if (id.equals("badge") || id.equals("clock")) col = 0x33FFFFFF;
                else if (id.equals("exit")) col = 0xCCE03030;
                else col = 0xBBFFFFFF;
                if (id.equals("logo")) y2 = Math.max(y2, y1 + 2);
                g.fill(x1, y1, Math.min(x2, tx + tww), Math.min(y2, ty + thh), col);
            }
            String nm = font.plainSubstrByWidth(PRESET_NAMES[p], cw - 6);
            g.drawString(font, nm, x + (cw - font.width(nm)) / 2, y + thumbH + 3, hv ? acc : 0xFFFFFFFF, false);
            final int pp = p;
            hits.add(new Hit(x, y, cw, cardH, top, bot, (a, b) -> applyPreset(pp), null, "Применить макет «" + PRESET_NAMES[p] + "». Откат вернёт всё назад"));
        }
        cy += ((PRESET_NAMES.length + 1) / 2) * (cardH + gap) + 2;

        uiHeader(g, "Мои слоты", ix, iw);
        for (int n = 1; n <= 3; n++) {
            final int sn = n;
            g.drawString(font, "Слот " + n, ix + 2, cy + 6, 0xFFFFFFFF, false);
            g.drawString(font, slotHas[n] ? "занят" : "пусто", ix + 2 + 40, cy + 6, slotHas[n] ? ThemeConfig.accentArgb() : 0xFF777777, false);
            uiButton(g, mx, my, ix + iw - 124, cy, 60, 18, "Сохранить", false, 0, true, top, bot,
                    "Сохранить текущее расположение в слот " + n, () -> slotSave(sn));
            uiButton(g, mx, my, ix + iw - 60, cy, 60, 18, "Загрузить", false, 0, slotHas[n], top, bot,
                    "Применить расположение из слота " + n, () -> slotLoad(sn));
            cy += 22;
        }
        cy += 4;
        g.drawString(font, "Слоты хранятся в config/rpgmenu_slotN", ix + 2, cy, 0xFF777777, false);
        cy += 16;

        uiHeader(g, "Стиль всех кнопок", ix, iw);
        int sw2 = (iw - 4) / 2;
        for (int i = 0; i < ButtonStyles.NAMES.length; i++) {
            final int si = i;
            uiButton(g, mx, my, ix + (i % 2) * (sw2 + 4), cy + (i / 2) * 22, sw2, 20, ButtonStyles.NAMES[i], ThemeConfig.buttonStyle == i, 0, true, top, bot,
                    "Общий стиль кнопок: " + ButtonStyles.NAMES[i], () -> {
                        ThemeConfig.buttonStyle = si;
                        themeTouched = true;
                    });
        }
        cy += ((ButtonStyles.NAMES.length + 1) / 2) * 22 + 4;
        uiButton(g, mx, my, ix, cy, iw, 18, "Свои стили кнопок: сбросить", false, 0xE03030, !styles.isEmpty(), top, bot,
                "Убрать индивидуальные стили, все кнопки снова общего стиля", () -> {
                    pushUndo();
                    styles.clear();
                });
        cy += 22;
    }

    private void tabElements(GuiGraphics g, Font font, int mx, int my, int ix, int iw, int top, int bot) {
        int acc = ThemeConfig.accentArgb();
        for (String[] grp : GROUPS) {
            uiHeader(g, grp[0], ix, iw);
            for (int i = 1; i < grp.length; i++) {
                final String id = grp[i];
                boolean on = isVis(id);
                int rh = 16;
                if (cy + rh >= top && cy <= bot) {
                    boolean hv = over(mx, my, ix, cy, iw, rh, top, bot);
                    if (hv) {
                        hoverNext = id;
                        Gfx.roundRect(g, ix, cy, iw, rh - 1, 4, 0x33FFFFFF);
                    }
                    if (sel.contains(id)) Gfx.roundOutline(g, ix, cy, iw, rh - 1, 4, acc);
                    g.drawString(font, font.plainSubstrByWidth(slotName(id), iw - 40), ix + 6, cy + 4, on ? 0xFFFFFFFF : 0xFF888888, false);
                    // переключатель
                    int sx = ix + iw - 24, sy = cy + 3;
                    Gfx.roundRect(g, sx, sy, 20, 10, 5, on ? (0xCC000000 | ThemeConfig.accent) : 0x55FFFFFF);
                    int kx = on ? sx + 11 : sx + 1;
                    Gfx.roundRect(g, kx, sy + 1, 8, 8, 4, 0xFFFFFFFF);
                    hits.add(new Hit(ix, cy, iw, rh, top, bot, (a, b) -> toggleVis(id), null,
                            on ? "Скрыть «" + slotName(id) + "»" : "Показать «" + slotName(id) + "»"));
                }
                cy += rh;
            }
            cy += 4;
        }
        g.drawString(font, "Нажми на строку: вкл/выкл элемент", ix + 2, cy + 2, 0xFF777777, false);
        cy += 14;
        g.drawString(font, "Наведи: подсветка на холсте", ix + 2, cy + 2, 0xFF777777, false);
        cy += 14;
    }

    private void tabProps(GuiGraphics g, Font font, int mx, int my, int ix, int iw, int top, int bot) {
        List<String> l = selList();
        if (primary == null || !cur.containsKey(primary) || l.isEmpty()) {
            uiHeader(g, "Свойства", ix, iw);
            for (String line : new String[] {"Выбери элемент на холсте", "или в списке «Элементы».", "", "Shift+клик — добавить к выбору,", "рамкой по пустому месту —", "выделить несколько."}) {
                g.drawString(font, line, ix + 2, cy, 0xFFAAAAAA, false);
                cy += 11;
            }
            cy += 6;
            uiButton(g, mx, my, ix, cy, iw, 18, "Выделить всё (Ctrl+A)", false, 0, true, top, bot, null, this::selectAll);
            cy += 22;
            return;
        }
        final String id = primary;
        int[] r = cur.get(id);
        RpgTitleScreen.Slot ds = slotById.get(id);
        uiHeader(g, slotName(id) + (l.size() > 1 ? "  (+" + (l.size() - 1) + ")" : ""), ix, iw);
        boolean deco = ds.kind() >= 7; // значок версии и часы: размер задаётся текстом
        boolean locked = ds.kind() >= 6;
        stepper(g, font, mx, my, ix, iw, top, bot, "X", () -> r[0], v -> r[0] = Mth.clamp(v, 0, Math.max(0, width - r[2])), true);
        stepper(g, font, mx, my, ix, iw, top, bot, "Y", () -> r[1], v -> r[1] = Mth.clamp(v, 0, Math.max(0, height - r[3])), true);
        boolean aspect = id.equals("player") || id.equals("logo");
        stepper(g, font, mx, my, ix, iw, top, bot, "Ширина", () -> r[2], v -> {
            r[2] = Mth.clamp(v, 12, Math.min(420, width));
            clampRect(r);
        }, !deco && !aspect);
        stepper(g, font, mx, my, ix, iw, top, bot, "Высота", () -> r[3], v -> {
            if (aspect) {
                int nh = Mth.clamp(v, id.equals("player") ? 40 : 8, height);
                r[2] = Math.max(10, Math.round(nh * ds.w() / (float) ds.h()));
                r[3] = nh;
            } else {
                r[3] = Mth.clamp(v, 12, 90);
            }
            clampRect(r);
        }, !deco);
        if (aspect) {
            g.drawString(font, "размер меняется пропорционально", ix + 2, cy + 1, 0xFF777777, false);
            cy += 12;
        }
        cy += 6;
        uiHeader(g, "Действия", ix, iw);
        int bw2 = (iw - 6) / 2;
        uiButton(g, mx, my, ix, cy, bw2, 18, "Сбросить (R)", false, 0, true, top, bot, "Вернуть стандартное положение и размер", this::resetSelected);
        uiButton(g, mx, my, ix + bw2 + 6, cy, bw2, 18, "Скрыть (Del)", false, 0xE03030, true, top, bot, "Убрать элемент с главного экрана", () -> hideSelected());
        cy += 22;
        if (l.size() > 1) {
            uiButton(g, mx, my, ix, cy, bw2, 18, "Та же ширина", false, 0, true, top, bot, "Ширина всех выбранных = ширине главного (последнего выбранного)", () -> equalize(true));
            uiButton(g, mx, my, ix + bw2 + 6, cy, bw2, 18, "Та же высота", false, 0, true, top, bot, "Высота всех выбранных = высоте главного", () -> equalize(false));
            cy += 22;
        }
        if (isButton(id)) {
            uiHeader(g, "Стиль кнопки", ix, iw);
            int cs = styles.getOrDefault(id, -1);
            String nm = cs < 0 ? "Общий: " + ButtonStyles.NAMES[ThemeConfig.buttonStyle] : ButtonStyles.NAMES[cs];
            uiButton(g, mx, my, ix, cy, 20, 18, "<", false, 0, true, top, bot, "Предыдущий стиль", () -> cycleStyle(-1));
            Gfx.roundRect(g, ix + 22, cy, iw - 44, 18, 4, 0x33FFFFFF);
            String nm2 = font.plainSubstrByWidth(nm, iw - 52);
            g.drawString(font, nm2, ix + 22 + (iw - 44 - font.width(nm2)) / 2, cy + 5, cs < 0 ? 0xFFAAAAAA : ThemeConfig.accentArgb(), false);
            uiButton(g, mx, my, ix + iw - 20, cy, 20, 18, ">", false, 0, true, top, bot, "Следующий стиль", () -> cycleStyle(1));
            cy += 22;
            uiButton(g, mx, my, ix, cy, iw, 18, "Этот стиль — всем кнопкам", false, 0, true, top, bot, "Применить стиль выбранной кнопки ко всем кнопкам меню", this::styleToAll);
            cy += 22;
        }
        if (locked && !deco) {
            g.drawString(font, "Логотип: размер задаёт высота.", ix + 2, cy + 2, 0xFF777777, false);
            cy += 12;
        }
        if (deco) {
            g.drawString(font, "Размер берётся из текста.", ix + 2, cy + 2, 0xFF777777, false);
            cy += 12;
        }
    }

    private void selectAll() {
        sel.clear();
        for (String id : cur.keySet()) if (isVis(id)) sel.add(id);
        primary = sel.isEmpty() ? null : sel.iterator().next();
    }

    private void hideSelected() {
        if (sel.isEmpty()) return;
        pushUndo();
        for (String id : new ArrayList<>(sel)) vis.put(id, false);
        sel.clear();
        primary = null;
    }

    /** Row "label [-] value [+]": click +/- (Shift = 8), drag the number sideways to scrub. */
    private void stepper(GuiGraphics g, Font font, int mx, int my, int ix, int iw, int top, int bot, String label,
                         java.util.function.IntSupplier get, java.util.function.IntConsumer set, boolean enabled) {
        int rh = 20;
        if (cy + rh >= top && cy <= bot) {
            g.drawString(font, label, ix + 2, cy + 6, enabled ? 0xFFDDDDDD : 0xFF777777, false);
            int vx = ix + 58, vw = iw - 58 - 36, b = 16;
            uiButton(g, mx, my, vx - 18, cy + 1, b, 18, "-", false, 0, enabled, top, bot, null, () -> {
                pushUndo();
                set.accept(get.getAsInt() - (hasShiftDown() ? 8 : 1));
            });
            uiButton(g, mx, my, vx + vw + 2, cy + 1, b, 18, "+", false, 0, enabled, top, bot, null, () -> {
                pushUndo();
                set.accept(get.getAsInt() + (hasShiftDown() ? 8 : 1));
            });
            boolean hv = enabled && over(mx, my, vx, cy + 1, vw, 18, top, bot);
            Gfx.roundRect(g, vx, cy + 1, vw, 18, 4, hv ? 0x55FFFFFF : 0x33FFFFFF);
            String s = String.valueOf(get.getAsInt());
            g.drawString(font, s, vx + (vw - font.width(s)) / 2, cy + 6, enabled ? 0xFFFFFFFF : 0xFF777777, false);
            if (enabled) {
                hits.add(new Hit(vx, cy + 1, vw, 18, top, bot, (a, c) -> {
                    pushUndo();
                    scrubX = (int) a;
                    scrubVal = get.getAsInt();
                }, (a, c) -> set.accept(scrubVal + (int) ((a - scrubX) / 2)), "Тяни влево-вправо, чтобы менять значение"));
            }
        }
        cy += rh;
    }

    // ---------------------------------------------------------------- canvas mocks

    private void drawMock(GuiGraphics g, Font font, String id, int[] r, int mx, int my, boolean selected, int acc, int idle) {
        RpgTitleScreen.Slot s = slotById.get(id);
        boolean hov = dragMode == D_NONE && inside(mx, my, r[0], r[1], r[2], r[3]) && !overUi(mx, my);
        boolean flash = id.equals(hoverId);
        int rad = Math.min(ThemeConfig.radius, Math.min(r[2], r[3]) / 2);
        int kind = s.kind();
        int outl = selected ? 0xFFFFFFFF : (hov || flash) ? acc : idle;
        if (kind >= 6) { // логотип, значок версии, часы
            if (kind == 6) {
                g.pose().pushPose();
                g.pose().translate(r[0], r[1], 0);
                float sc = r[3] / 9f;
                g.pose().scale(sc, sc, 1f);
                g.drawString(font, ThemeConfig.title, 0, 0, acc, true);
                g.pose().popPose();
            } else if (kind == 7) {
                Gfx.roundRect(g, r[0], r[1], r[2], r[3], ThemeConfig.radius, 0x66000000);
                g.drawString(font, RpgTitleScreen.badgeText(), r[0] + 8, r[1] + 5, 0xFFFFFFFF, false);
            } else if (kind == 9) {
                g.drawString(font, RpgTitleScreen.fpsText(60), r[0], r[1], 0xFFFFFFFF, true);
            } else if (kind == 10) {
                g.drawString(font, RpgTitleScreen.ramText(), r[0], r[1], 0xFFFFFFFF, true);
                g.fill(r[0], r[1] + 10, r[0] + r[2], r[1] + 11, 0x44FFFFFF);
                g.fill(r[0], r[1] + 10, r[0] + r[2] / 2, r[1] + 11, acc);
            } else {
                g.drawString(font, RpgTitleScreen.clockText(), r[0], r[1], acc, true);
            }
            Gfx.roundOutline(g, r[0] - 2, r[1] - 2, r[2] + 4, r[3] + 4, 3, (selected || hov || flash) ? outl : (idle & 0x00FFFFFF) | 0x33000000);
            if (selected && kind == 6 && sel.size() == 1) handle(g, r, acc);
            return;
        }
        if (kind == 5) { // персонаж: силуэт
            Gfx.roundRect(g, r[0], r[1], r[2], r[3], rad, 0x22FFFFFF);
            Gfx.roundOutline(g, r[0], r[1], r[2], r[3], rad, outl);
            int cx = r[0] + r[2] / 2, hd = Math.max(6, r[2] / 2);
            Gfx.roundRect(g, cx - hd / 2, r[1] + 4, hd, hd, Math.max(1, hd / 4), 0x55FFFFFF);
            Gfx.roundRect(g, r[0] + 3, r[1] + hd + 8, r[2] - 6, Math.max(2, r[3] - hd - 14), Math.max(1, r[2] / 8), 0x33FFFFFF);
        } else {
            ButtonStyles.draw(g, r[0], r[1], r[2], r[3], (hov || flash) ? 1f : 0f, true, kind == 1 || kind == 4, kind == 3 ? 0xE03030 : 0, styles.getOrDefault(id, -1));
            if (selected) Gfx.roundOutline(g, r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, rad, 0xFFFFFFFF);
            else if (flash) Gfx.roundOutline(g, r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, rad, acc);
        }
        String raw = slotName(id);
        if (kind >= 2 && kind != 5) raw = s.label();
        String text = font.plainSubstrByWidth(raw, Math.max(8, r[2] - 8));
        int ty = r[1] + (r[3] - 8) / 2;
        if (kind >= 2) g.drawString(font, text, r[0] + (r[2] - font.width(text)) / 2, ty, 0xFFFFFFFF, false);
        else g.drawString(font, text, r[0] + 12, ty, 0xFFFFFFFF, false);
        if (selected && sel.size() == 1) handle(g, r, acc);
    }

    private static void handle(GuiGraphics g, int[] r, int acc) {
        g.fill(r[0] + r[2] - HANDLE, r[1] + r[3] - 2, r[0] + r[2] - 1, r[1] + r[3] - 1, acc);
        g.fill(r[0] + r[2] - 2, r[1] + r[3] - HANDLE, r[0] + r[2] - 1, r[1] + r[3] - 1, acc);
        g.fill(r[0] + r[2] - 5, r[1] + r[3] - 5, r[0] + r[2] - 3, r[1] + r[3] - 3, acc);
    }

    /** Only the panel blocks the canvas; empty parts of the toolbar are click-through. */
    private boolean overUi(double mx, double my) {
        return panelOn && inside(mx, my, panelX(), panelY(), PW, panelH());
    }

    private int panelY() {
        return tbOn && !tbBottom ? TB_H : 4;
    }

    private int panelH() {
        return height - panelY() - (tbOn && tbBottom ? TB_H : 0) - 18;
    }

    // ================================================================= input

    private String topHit(double mx, double my) {
        List<String> o = drawOrder();
        for (int i = o.size() - 1; i >= 0; i--) {
            String id = o.get(i);
            if (!isVis(id)) continue;
            int[] r = cur.get(id);
            int pad = slotById.get(id).kind() >= 6 ? 2 : 0;
            if (inside(mx, my, r[0] - pad, r[1] - pad, r[2] + pad * 2, r[3] + pad * 2)) return id;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (btn != 0) return false;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (over((int) mx, (int) my, h.x(), h.y(), h.w(), h.h(), h.cy0(), h.cy1())) {
                h.press().run(mx, my);
                if (h.drag() != null) {
                    activeHit = h;
                    dragMode = D_UI;
                }
                return true;
            }
        }
        if (overUi(mx, my)) return true;

        startMx = mx;
        startMy = my;
        dragPushed = false;
        // уголок размера у единственного выбранного элемента
        if (primary != null && sel.size() == 1 && cur.containsKey(primary) && isVis(primary)) {
            int[] r = cur.get(primary);
            if (inside(mx, my, r[0] + r[2] - HANDLE - 2, r[1] + r[3] - HANDLE - 2, HANDLE + 4, HANDLE + 4)
                    && slotById.get(primary).kind() < 7) {
                dragMode = D_RESIZE;
                return true;
            }
        }
        String hit = topHit(mx, my);
        if (hit != null) {
            if (hasShiftDown()) {
                if (!sel.remove(hit)) {
                    sel.add(hit);
                    primary = hit;
                } else if (hit.equals(primary)) {
                    primary = sel.isEmpty() ? null : sel.iterator().next();
                }
                return true;
            }
            if (!sel.contains(hit)) {
                sel.clear();
                sel.add(hit);
            }
            primary = hit;
            dragStart.clear();
            for (String id : sel) dragStart.put(id, cur.get(id).clone());
            dragMode = D_MOVE;
            return true;
        }
        if (!hasShiftDown()) {
            sel.clear();
            primary = null;
        }
        dragMode = D_MARQUEE;
        mqX = mqX2 = (int) mx;
        mqY = mqY2 = (int) my;
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
        if (btn != 0) return super.mouseDragged(mx, my, btn, dx, dy);
        if (dragMode == D_UI && activeHit != null) {
            activeHit.drag().run(mx, my);
            return true;
        }
        if (dragMode == D_MARQUEE) {
            mqX2 = (int) mx;
            mqY2 = (int) my;
            return true;
        }
        if (primary == null || !cur.containsKey(primary)) return true;
        boolean snap = !hasAltDown();
        int[] r = cur.get(primary);
        if (dragMode == D_RESIZE) {
            if (!dragPushed) {
                pushUndo();
                dragPushed = true;
            }
            guides.clear();
            RpgTitleScreen.Slot ds = slotById.get(primary);
            boolean pl = primary.equals("player"), lk = pl || primary.equals("logo");
            int w = Mth.clamp((int) mx - r[0] + 3, 24, Math.min(420, width - r[0]));
            int h = Mth.clamp((int) my - r[1] + 3, pl ? 40 : lk ? 8 : 12, Math.min(lk ? height : 90, height - r[1]));
            if (lk) w = Math.max(10, Math.round(h * ds.w() / (float) ds.h()));
            if (snap && !lk) { // выравниваем размер по соседним
                for (Map.Entry<String, int[]> e : cur.entrySet()) {
                    if (e.getKey().equals(primary) || !isVis(e.getKey())) continue;
                    int[] o = e.getValue();
                    if (Math.abs(w - o[2]) <= SNAP && o[2] <= width - r[0]) w = o[2];
                    if (Math.abs(h - o[3]) <= SNAP && o[3] <= height - r[1]) h = o[3];
                }
            }
            r[2] = w;
            r[3] = h;
            return true;
        }
        if (dragMode == D_MOVE) {
            if (!dragPushed && (Math.abs(mx - startMx) > 1 || Math.abs(my - startMy) > 1)) {
                pushUndo();
                dragPushed = true;
            }
            if (!dragPushed) return true;
            guides.clear();
            int[] p0 = dragStart.get(primary);
            if (p0 == null) return true;
            int nx = p0[0] + (int) Math.round(mx - startMx);
            int ny = p0[1] + (int) Math.round(my - startMy);
            if (snap) {
                if (gridOn) {
                    nx = Math.round(nx / (float) GRID) * GRID;
                    ny = Math.round(ny / (float) GRID) * GRID;
                } else {
                    nx = snapAxis(nx, p0[2], 0);
                    ny = snapAxis(ny, p0[3], 1);
                }
            }
            int ddx = nx - p0[0], ddy = ny - p0[1];
            int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
            for (int[] s0 : dragStart.values()) {
                minX = Math.min(minX, s0[0]);
                minY = Math.min(minY, s0[1]);
                maxX = Math.max(maxX, s0[0] + s0[2]);
                maxY = Math.max(maxY, s0[1] + s0[3]);
            }
            ddx = Mth.clamp(ddx, -minX, Math.max(-minX, width - maxX));
            ddy = Mth.clamp(ddy, -minY, Math.max(-minY, height - maxY));
            for (Map.Entry<String, int[]> e : dragStart.entrySet()) {
                int[] t = cur.get(e.getKey());
                int[] s0 = e.getValue();
                t[0] = s0[0] + ddx;
                t[1] = s0[1] + ddy;
            }
        }
        return true;
    }

    /** Прилипание по одной оси: левый/центр/правый край элемента к краям экрана, его центру и другим элементам. */
    private int snapAxis(int pos, int size, int axis) {
        int total = axis == 0 ? width : height;
        List<Integer> targets = new ArrayList<>();
        targets.add(16);
        targets.add(total - 16);
        targets.add(total / 2);
        for (Map.Entry<String, int[]> e : cur.entrySet()) {
            if (sel.contains(e.getKey()) || !isVis(e.getKey())) continue;
            int[] o = e.getValue();
            targets.add(o[axis]);
            targets.add(o[axis] + o[axis + 2]);
            targets.add(o[axis] + o[axis + 2] / 2);
        }
        int[] mine = {pos, pos + size / 2, pos + size};
        int best = Integer.MAX_VALUE, bestLine = 0;
        for (int m : mine) {
            for (int t : targets) {
                int d = t - m;
                if (Math.abs(d) <= SNAP && (best == Integer.MAX_VALUE || Math.abs(d) < Math.abs(best))) {
                    best = d;
                    bestLine = t;
                }
            }
        }
        if (best == Integer.MAX_VALUE) return pos;
        guides.add(new int[] {axis, bestLine});
        return pos + best;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int btn) {
        if (dragMode == D_MARQUEE) {
            int x1 = Math.min(mqX, mqX2), y1 = Math.min(mqY, mqY2), x2 = Math.max(mqX, mqX2), y2 = Math.max(mqY, mqY2);
            if (x2 - x1 > 2 || y2 - y1 > 2) {
                for (Map.Entry<String, int[]> e : cur.entrySet()) {
                    if (!isVis(e.getKey())) continue;
                    int[] r = e.getValue();
                    if (r[0] < x2 && r[0] + r[2] > x1 && r[1] < y2 && r[1] + r[3] > y1) {
                        sel.add(e.getKey());
                        primary = e.getKey();
                    }
                }
            }
        }
        dragMode = D_NONE;
        activeHit = null;
        guides.clear();
        dragStart.clear();
        return super.mouseReleased(mx, my, btn);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean ctrl = hasControlDown();
        if (ctrl && key == GLFW.GLFW_KEY_Z) {
            if (hasShiftDown()) doRedo();
            else doUndo();
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_Y) {
            doRedo();
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_A) {
            selectAll();
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB) {
            panelOn = !panelOn;
            return true;
        }
        if (key == GLFW.GLFW_KEY_T) {
            tbOn = !tbOn;
            return true;
        }
        if (key == GLFW.GLFW_KEY_G) {
            gridOn = !gridOn;
            return true;
        }
        List<String> l = selList();
        if (!l.isEmpty()) {
            int step = hasShiftDown() ? 8 : 1;
            int dx = 0, dy = 0;
            switch (key) {
                case GLFW.GLFW_KEY_LEFT -> dx = -step;
                case GLFW.GLFW_KEY_RIGHT -> dx = step;
                case GLFW.GLFW_KEY_UP -> dy = -step;
                case GLFW.GLFW_KEY_DOWN -> dy = step;
                case GLFW.GLFW_KEY_R -> {
                    resetSelected();
                    return true;
                }
                case GLFW.GLFW_KEY_DELETE, GLFW.GLFW_KEY_BACKSPACE -> {
                    hideSelected();
                    return true;
                }
                default -> {
                    return super.keyPressed(key, scan, mods);
                }
            }
            pushUndo();
            for (String id : l) {
                int[] r = cur.get(id);
                r[0] += dx;
                r[1] += dy;
                clampRect(r);
            }
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (panelOn && inside(mx, my, panelX(), panelY(), PW, panelH())) {
            scroll = Mth.clamp(scroll - (float) sy * 18f, 0, maxScroll);
            return true;
        }
        if (primary != null && cur.containsKey(primary) && sel.size() == 1) {
            int[] r = cur.get(primary);
            if (inside(mx, my, r[0], r[1], r[2], r[3])) { // колесо над выбранным элементом меняет размер
                RpgTitleScreen.Slot ds = slotById.get(primary);
                if (ds.kind() >= 7) return true;
                pushUndo();
                if (primary.equals("player") || primary.equals("logo")) {
                    r[3] = Mth.clamp(r[3] + (sy > 0 ? 4 : -4), primary.equals("player") ? 40 : 8, height);
                    r[2] = Math.max(10, Math.round(r[3] * ds.w() / (float) ds.h()));
                } else {
                    r[2] = Mth.clamp(r[2] + (sy > 0 ? 4 : -4), 24, Math.min(420, width - r[0]));
                }
                clampRect(r);
                return true;
            }
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }
}
