package com.example.rpgmenu;

import com.example.rpgmenu.ui.Backdrop;
import com.example.rpgmenu.ui.ButtonLayout;
import com.example.rpgmenu.ui.Gfx;
import com.example.rpgmenu.ui.GlassButton;
import com.example.rpgmenu.ui.ThemeConfig;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Редактор расположения кнопок главного меню: кнопки перетаскиваются мышью с прилипанием к краям и друг к другу,
 * за правый нижний угол меняется размер, стрелки двигают выбранную кнопку.
 */
public class LayoutEditorScreen extends Screen {
    private static final int SNAP = 5;
    private static final int HANDLE = 9;

    private final Screen parent;
    private final Minecraft mc = Minecraft.getInstance();

    private List<RpgTitleScreen.Slot> defaults = List.of();
    /** Рабочие прямоугольники {x, y, w, h}; порядок = порядок рисования. */
    private final Map<String, int[]> cur = new LinkedHashMap<>();
    private final Map<String, RpgTitleScreen.Slot> slotById = new LinkedHashMap<>();
    private final List<int[]> guides = new ArrayList<>(); // {0 = вертикальная линия / 1 = горизонтальная, позиция}
    private int lastW = -1;
    private int lastH = -1;

    private String sel;
    private String dragId;
    private boolean resizing;
    private int offX;
    private int offY;

    public LayoutEditorScreen(Screen parent) {
        super(Component.literal("Расположение кнопок"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        // при смене размера окна сохраняем правки: переводим в доли и обратно
        Map<String, ButtonLayout.Rect> keep = new LinkedHashMap<>();
        if (lastW > 0) {
            for (Map.Entry<String, int[]> e : cur.entrySet()) {
                int[] r = e.getValue();
                keep.put(e.getKey(), ButtonLayout.fromPixels(r[0], r[1], r[2], r[3], lastW, lastH));
            }
        }
        defaults = RpgTitleScreen.defaultSlots(width, height);
        cur.clear();
        slotById.clear();
        for (RpgTitleScreen.Slot d : defaults) {
            slotById.put(d.id(), d);
            ButtonLayout.Rect saved = keep.containsKey(d.id()) ? keep.get(d.id()) : ButtonLayout.get(d.id());
            int[] r;
            if (saved != null) {
                r = ButtonLayout.resolve(saved, width, height);
            } else {
                r = new int[] {d.x(), d.y(), d.w(), d.h()};
            }
            cur.put(d.id(), r);
        }
        lastW = width;
        lastH = height;

        int bw = 104;
        int gap = 6;
        int x = (width - (bw * 3 + gap * 2)) / 2;
        addRenderableWidget(new GlassButton(x, 8, bw, 20, Component.literal("Готово"), this::saveAndClose)
                .slide(0).centered().accent());
        addRenderableWidget(new GlassButton(x + bw + gap, 8, bw, 20, Component.literal("Сбросить всё"), this::resetAll)
                .slide(0).centered().danger(0xE03030));
        addRenderableWidget(new GlassButton(x + 2 * (bw + gap), 8, bw, 20, Component.literal("Отмена"), this::onClose)
                .slide(0).centered());
    }

    private void resetAll() {
        for (RpgTitleScreen.Slot d : defaults) cur.put(d.id(), new int[] {d.x(), d.y(), d.w(), d.h()});
        sel = null;
    }

    private void resetOne(String id) {
        RpgTitleScreen.Slot d = slotById.get(id);
        if (d != null) cur.put(id, new int[] {d.x(), d.y(), d.w(), d.h()});
    }

    private void saveAndClose() {
        for (RpgTitleScreen.Slot d : defaults) {
            int[] r = cur.get(d.id());
            if (r == null || (r[0] == d.x() && r[1] == d.y() && r[2] == d.w() && r[3] == d.h())) {
                ButtonLayout.remove(d.id());
            } else {
                ButtonLayout.set(d.id(), ButtonLayout.fromPixels(r[0], r[1], r[2], r[3], width, height));
            }
        }
        ButtonLayout.save();
        mc.setScreen(parent);
    }

    @Override
    public void onClose() {
        mc.setScreen(parent);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    // ---------- drawing ----------

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        if (mc.level == null) Backdrop.render(g, width, height, mx, my, false);
        else g.fill(0, 0, width, height, 0xAA000000);
        Font font = mc.font;

        // рамка экрана и центр — ориентиры
        g.fill(width / 2, 0, width / 2 + 1, height, 0x14FFFFFF);
        g.fill(0, height / 2, width, height / 2 + 1, 0x14FFFFFF);

        int acc = ThemeConfig.accentArgb();
        int idle = (Mth.clamp(ThemeConfig.borderAlpha, 0, 255) << 24) | ThemeConfig.border;
        for (Map.Entry<String, int[]> e : cur.entrySet()) {
            if (e.getKey().equals(sel)) continue;
            drawMock(g, font, e.getKey(), e.getValue(), mx, my, false, acc, idle);
        }
        if (sel != null && cur.containsKey(sel)) drawMock(g, font, sel, cur.get(sel), mx, my, true, acc, idle);

        for (int[] gd : guides) {
            if (gd[0] == 0) g.fill(gd[1], 0, gd[1] + 1, height, 0xCC000000 | (acc & 0xFFFFFF));
            else g.fill(0, gd[1], width, gd[1] + 1, 0xCC000000 | (acc & 0xFFFFFF));
        }

        g.drawCenteredString(font, "Тяни кнопки мышью · угол — размер · стрелки — сдвиг (Shift — крупнее) · R — вернуть кнопку · Alt — без прилипания",
                width / 2, 34, 0xFFCCCCCC);
        if (sel != null && cur.containsKey(sel)) {
            int[] r = cur.get(sel);
            String info = slotById.get(sel).label() + "   x " + r[0] + "  y " + r[1] + "   " + r[2] + " × " + r[3];
            g.drawCenteredString(font, info, width / 2, 46, acc);
        }
        super.render(g, mx, my, pt);
    }

    private void drawMock(GuiGraphics g, Font font, String id, int[] r, int mx, int my, boolean selected, int acc, int idle) {
        RpgTitleScreen.Slot s = slotById.get(id);
        boolean hov = inside(mx, my, r[0], r[1], r[2], r[3]);
        int rad = Math.min(ThemeConfig.radius, Math.min(r[2], r[3]) / 2);
        int fill;
        int kind = s.kind();
        if (kind == 3) fill = 0x88000000 | 0xE03030;
        else if (kind == 1 || kind == 4) fill = 0x99000000 | Gfx.scale(ThemeConfig.accent, 0.7f);
        else fill = (Mth.clamp(ThemeConfig.fillAlpha, 40, 255) << 24) | ThemeConfig.panel;
        Gfx.roundRect(g, r[0], r[1], r[2], r[3], rad, fill);
        Gfx.roundOutline(g, r[0], r[1], r[2], r[3], rad, selected ? 0xFFFFFFFF : hov ? acc : idle);
        if (selected) Gfx.roundOutline(g, r[0] - 1, r[1] - 1, r[2] + 2, r[3] + 2, rad, acc);

        String text = font.plainSubstrByWidth(s.label(), Math.max(8, r[2] - 8));
        int ty = r[1] + (r[3] - 8) / 2;
        if (kind >= 2) g.drawString(font, text, r[0] + (r[2] - font.width(text)) / 2, ty, 0xFFFFFFFF, false);
        else g.drawString(font, text, r[0] + 12, ty, 0xFFFFFFFF, false);

        if (selected) { // уголок изменения размера
            g.fill(r[0] + r[2] - HANDLE, r[1] + r[3] - 2, r[0] + r[2] - 1, r[1] + r[3] - 1, acc);
            g.fill(r[0] + r[2] - 2, r[1] + r[3] - HANDLE, r[0] + r[2] - 1, r[1] + r[3] - 1, acc);
            g.fill(r[0] + r[2] - 5, r[1] + r[3] - 5, r[0] + r[2] - 3, r[1] + r[3] - 3, acc);
        }
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---------- input ----------

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (super.mouseClicked(mx, my, btn)) return true; // кнопки панели сверху
        if (btn != 0) return false;
        if (sel != null && cur.containsKey(sel)) {
            int[] r = cur.get(sel);
            if (inside(mx, my, r[0] + r[2] - HANDLE - 2, r[1] + r[3] - HANDLE - 2, HANDLE + 4, HANDLE + 4)) {
                dragId = sel;
                resizing = true;
                return true;
            }
        }
        // верхняя кнопка — та, что нарисована последней (выбранная всегда сверху)
        String hit = null;
        if (sel != null && cur.containsKey(sel) && inside(mx, my, cur.get(sel)[0], cur.get(sel)[1], cur.get(sel)[2], cur.get(sel)[3])) {
            hit = sel;
        } else {
            for (Map.Entry<String, int[]> e : cur.entrySet()) {
                int[] r = e.getValue();
                if (inside(mx, my, r[0], r[1], r[2], r[3])) hit = e.getKey();
            }
        }
        sel = hit;
        if (hit != null) {
            int[] r = cur.get(hit);
            dragId = hit;
            resizing = false;
            offX = (int) mx - r[0];
            offY = (int) my - r[1];
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
        if (btn != 0 || dragId == null) return super.mouseDragged(mx, my, btn, dx, dy);
        int[] r = cur.get(dragId);
        guides.clear();
        boolean snap = !hasAltDown();
        if (resizing) {
            int w = Mth.clamp((int) mx - r[0] + 3, 24, Math.min(420, width - r[0]));
            int h = Mth.clamp((int) my - r[1] + 3, 14, Math.min(80, height - r[1]));
            if (snap) { // выравниваем размер по соседним кнопкам
                for (Map.Entry<String, int[]> e : cur.entrySet()) {
                    if (e.getKey().equals(dragId)) continue;
                    int[] o = e.getValue();
                    if (Math.abs(w - o[2]) <= SNAP && o[2] <= width - r[0]) w = o[2];
                    if (Math.abs(h - o[3]) <= SNAP && o[3] <= height - r[1]) h = o[3];
                }
            }
            r[2] = w;
            r[3] = h;
        } else {
            int nx = (int) mx - offX;
            int ny = (int) my - offY;
            if (snap) {
                nx = snapAxis(nx, r[2], 0);
                ny = snapAxis(ny, r[3], 1);
            }
            r[0] = Mth.clamp(nx, 0, Math.max(0, width - r[2]));
            r[1] = Mth.clamp(ny, 0, Math.max(0, height - r[3]));
        }
        return true;
    }

    /** Прилипание по одной оси: левый/центр/правый край кнопки к краям экрана, его центру и другим кнопкам. */
    private int snapAxis(int pos, int size, int axis) {
        int total = axis == 0 ? width : height;
        List<Integer> targets = new ArrayList<>();
        targets.add(16);
        targets.add(total - 16);
        targets.add(total / 2);
        for (Map.Entry<String, int[]> e : cur.entrySet()) {
            if (e.getKey().equals(dragId)) continue;
            int[] o = e.getValue();
            int p = o[axis];
            int s = o[axis + 2];
            targets.add(p);
            targets.add(p + s);
            targets.add(p + s / 2);
        }
        int[] mine = {pos, pos + size / 2, pos + size};
        int best = Integer.MAX_VALUE;
        int bestLine = 0;
        for (int m : mine) {
            for (int t : targets) {
                int d = t - m;
                if (Math.abs(d) <= SNAP && Math.abs(d) < Math.abs(best)) {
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
        dragId = null;
        resizing = false;
        guides.clear();
        return super.mouseReleased(mx, my, btn);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (sel != null && cur.containsKey(sel)) {
            int[] r = cur.get(sel);
            int step = hasShiftDown() ? 8 : 1;
            switch (key) {
                case GLFW.GLFW_KEY_LEFT -> r[0] = Mth.clamp(r[0] - step, 0, Math.max(0, width - r[2]));
                case GLFW.GLFW_KEY_RIGHT -> r[0] = Mth.clamp(r[0] + step, 0, Math.max(0, width - r[2]));
                case GLFW.GLFW_KEY_UP -> r[1] = Mth.clamp(r[1] - step, 0, Math.max(0, height - r[3]));
                case GLFW.GLFW_KEY_DOWN -> r[1] = Mth.clamp(r[1] + step, 0, Math.max(0, height - r[3]));
                case GLFW.GLFW_KEY_R -> resetOne(sel);
                default -> {
                    return super.keyPressed(key, scan, mods);
                }
            }
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sel != null && cur.containsKey(sel) && inside(mx, my, cur.get(sel)[0], cur.get(sel)[1], cur.get(sel)[2], cur.get(sel)[3])) {
            int[] r = cur.get(sel); // колесо над выбранной кнопкой меняет ширину
            r[2] = Mth.clamp(r[2] + (sy > 0 ? 4 : -4), 24, Math.min(420, width - r[0]));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }
}
