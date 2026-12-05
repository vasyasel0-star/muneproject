package com.example.rpgmenu;

import com.example.rpgmenu.ui.ButtonStyles;
import com.example.rpgmenu.ui.Gfx;
import com.example.rpgmenu.ui.ThemeConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelSummary;
import net.neoforged.fml.ModList;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Alternative layouts of the main menu (ThemeConfig.menuStyle): 1 dock, 2 cards + recent worlds, 3 ring around the
 * character, 4 side rail. The entries are the same visible buttons as in the classic list, drawn with item icons.
 * Not widgets: RpgTitleScreen forwards render / click / key events here.
 */
final class MenuModes {
    record Entry(String id, String label) {}

    private static final class E {
        final Entry def;
        final ItemStack stack;
        float hv, sc = 1f;
        int x, y, w, h;

        E(Entry d) {
            def = d;
            stack = new ItemStack(iconFor(d.id()));
        }
    }

    private static Item iconFor(String id) {
        return switch (id) {
            case "continue" -> Items.DIAMOND_SWORD;
            case "single" -> Items.GRASS_BLOCK;
            case "multi" -> Items.COMPASS;
            case "mods" -> Items.PISTON;
            case "options" -> Items.COMPARATOR;
            case "create" -> Items.CRAFTING_TABLE;
            case "random" -> Items.ENDER_PEARL;
            case "stats" -> Items.BOOK;
            case "palette" -> Items.SPYGLASS;
            case "screens" -> Items.PAINTING;
            case "modsdir" -> Items.CHEST;
            case "cfgdir" -> Items.BARREL;
            case "packs" -> Items.ITEM_FRAME;
            case "saves" -> Items.ENDER_CHEST;
            case "logs" -> Items.WRITABLE_BOOK;
            case "video" -> Items.ENDER_EYE;
            default -> Items.PAPER;
        };
    }

    private final RpgTitleScreen scr;
    private final Minecraft mc = Minecraft.getInstance();
    private final List<E> es = new ArrayList<>();
    private final long born = Util.getMillis();
    private int w, h, sel = -1, hover = -1, lastHover = -1;
    private String serversCached;

    // dock
    private int dockBase, dockCell, dockX0, dockBy;
    // cards + recents
    private int recX, recW, recY, recHeaderY, recCount, recHover = -1;
    private static final int REC_H = 30;
    private final float[] recHv = new float[3];
    // ring
    private int radCx, radCy, radR, radNode;
    // rail
    private int railX, railCell, railTop, railH, railCurW;
    private float railExp;

    MenuModes(RpgTitleScreen scr, List<Entry> entries) {
        this.scr = scr;
        for (Entry e : entries) es.add(new E(e));
    }

    // ------------------------------------------------------------------ layout

    void layout(int w, int h) {
        this.w = w;
        this.h = h;
        float k = Math.min(1.15f, Math.max(0.8f, ThemeConfig.bs()));
        int n = es.size();
        switch (ThemeConfig.menuStyle) {
            case 1 -> {
                dockBase = Math.round(34 * k);
                dockCell = dockBase + 14;
                dockX0 = (w - n * dockCell) / 2;
                dockBy = h - 56;
                for (int i = 0; i < n; i++) {
                    E e = es.get(i);
                    e.x = dockX0 + i * dockCell;
                    e.w = dockCell;
                    e.y = dockBy - dockBase * 2;
                    e.h = dockBase * 2 + 10;
                }
            }
            case 2 -> {
                int cw = Math.round(150 * k), ch = Math.round(56 * k), gap = 8, heroH = Math.round(72 * k);
                int x0 = 40;
                int y = Math.max(96, (int) (26 + 9 * ThemeConfig.logoScale / 10f + 34));
                int col = 0;
                E lastSmall = null;
                for (int i = 0; i < n; i++) {
                    E e = es.get(i);
                    if (i == 0 && e.def.id().equals("continue")) {
                        e.x = x0;
                        e.y = y;
                        e.w = cw * 2 + gap;
                        e.h = heroH;
                        y += heroH + gap;
                        continue;
                    }
                    e.x = x0 + col * (cw + gap);
                    e.y = y;
                    e.w = cw;
                    e.h = ch;
                    lastSmall = e;
                    col++;
                    if (col == 2) {
                        col = 0;
                        y += ch + gap;
                    }
                }
                if (col == 1) {
                    if (lastSmall != null) lastSmall.w = cw * 2 + gap;
                    y += ch + gap;
                }
                recX = x0;
                recW = cw * 2 + gap;
                recHeaderY = y + 6;
                recY = y + 22;
            }
            case 3 -> {
                float[] pc = ThemeConfig.showPlayer ? RpgTitleScreen.playerCenter(w, h) : new float[] {w * 0.68f, h * 0.5f};
                radR = Math.round(Math.max(90f, Math.min(Math.min(h * 0.36f, w * 0.3f), 260f)));
                radNode = Math.round(22 * k);
                int margin = radR + radNode + 20;
                radCx = w > 2 * margin ? Math.max(margin, Math.min(w - margin, Math.round(pc[0]))) : w / 2;
                radCy = h > 2 * margin ? Math.max(margin, Math.min(h - margin, Math.round(pc[1]))) : h / 2;
            }
            default -> {
                railX = 14;
                railCell = Math.round(36 * k);
                railH = n * (railCell + 6) - 6;
                railTop = Math.max(100, (h - railH) / 2);
                railCurW = railCell + 16;
                for (int i = 0; i < n; i++) {
                    E e = es.get(i);
                    e.x = railX;
                    e.y = railTop + i * (railCell + 6);
                    e.h = railCell;
                    e.w = railCell + 16;
                }
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private float enter(int i, long now) {
        if (ThemeConfig.animStyle == 0) return 1f;
        long t = now - born - (long) i * 60L;
        if (t <= 0) return 0f;
        return Gfx.outCubic(Math.min(1f, t / 450f));
    }

    private void drawIcon(GuiGraphics g, ItemStack st, float cx, float cy, float size) {
        float s = size / 16f;
        g.pose().pushPose();
        g.pose().translate(cx - size / 2f, cy - size / 2f, 0);
        g.pose().scale(s, s, 1f);
        g.renderItem(st, 0, 0);
        g.pose().popPose();
    }

    private static String plural(int n, String one, String few, String many) {
        int a = n % 100, b = n % 10;
        if (a >= 11 && a <= 14) return many;
        if (b == 1) return one;
        if (b >= 2 && b <= 4) return few;
        return many;
    }

    private String servers() {
        if (serversCached == null) {
            try {
                ServerList sl = new ServerList(mc);
                sl.load();
                int n = sl.size();
                serversCached = n == 0 ? "Список пуст" : n + " " + plural(n, "сервер", "сервера", "серверов") + "  ·  " + sl.get(0).name;
            } catch (Exception ex) {
                serversCached = "";
            }
        }
        return serversCached;
    }

    private String sub(String id) {
        return switch (id) {
            case "continue" -> scr.hasWorld() ? scr.lastWorldName() : "Нет сохранённых миров";
            case "single" -> scr.worlds().size() + " " + plural(scr.worlds().size(), "мир", "мира", "миров");
            case "multi" -> servers();
            case "mods" -> ModList.get().size() + " установлено";
            case "options" -> "Графика, звук, управление";
            case "random" -> "Сюрприз из твоих миров";
            case "stats" -> "Статистика, как в GTA SA";
            case "palette" -> "Ctrl+K";
            default -> null;
        };
    }

    private void hoverSound() {
        if (ThemeConfig.hoverSound) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.7f, 0.25f));
        }
    }

    private void clickSound() {
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.5f));
    }

    private String trim(String s, int maxW) {
        Font f = mc.font;
        if (s == null) return "";
        return f.width(s) <= maxW ? s : f.plainSubstrByWidth(s, Math.max(0, maxW - 8)) + "…";
    }

    // ------------------------------------------------------------------ hit testing

    private int hit(int mx, int my) {
        int n = es.size();
        switch (ThemeConfig.menuStyle) {
            case 3 -> {
                for (int i = 0; i < n; i++) {
                    double a = -Math.PI / 2 + 2 * Math.PI * i / n;
                    double dx = mx - (radCx + Math.cos(a) * radR), dy = my - (radCy + Math.sin(a) * radR);
                    if (dx * dx + dy * dy <= (radNode * 1.25) * (radNode * 1.25)) return i;
                }
            }
            case 4 -> {
                for (int i = 0; i < n; i++) {
                    E e = es.get(i);
                    if (mx >= e.x && mx < e.x + railCurW && my >= e.y && my < e.y + e.h) return i;
                }
            }
            default -> {
                for (int i = 0; i < n; i++) {
                    E e = es.get(i);
                    if (mx >= e.x && mx < e.x + e.w && my >= e.y && my < e.y + e.h) return i;
                }
            }
        }
        return -1;
    }

    private int recHit(int mx, int my) {
        if (ThemeConfig.menuStyle != 2) return -1;
        for (int j = 0; j < recCount; j++) {
            int y = recY + j * (REC_H + 4);
            if (mx >= recX && mx < recX + recW && my >= y && my < y + REC_H) return j;
        }
        return -1;
    }

    // ------------------------------------------------------------------ input

    boolean click(double mx, double my, int btn) {
        if (btn != 0) return false;
        int i = hit((int) mx, (int) my);
        if (i >= 0) {
            clickSound();
            scr.action(es.get(i).def.id()).run();
            return true;
        }
        int j = recHit((int) mx, (int) my);
        if (j >= 0) {
            List<LevelSummary> ws = scr.worlds();
            if (j + 1 < ws.size()) {
                clickSound();
                scr.launchWorld(ws.get(j + 1).getLevelId());
                return true;
            }
        }
        return false;
    }

    boolean key(int key) {
        int n = es.size();
        if (n == 0) return false;
        int d = 0;
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_DOWN) d = 1;
        else if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_UP) d = -1;
        if (d == 0) return false;
        sel = sel < 0 ? (d > 0 ? 0 : n - 1) : Math.floorMod(sel + d, n);
        lastHover = hover; // keep keyboard selection until the mouse moves to another entry
        hoverSound();
        return true;
    }

    boolean activateSelected() {
        if (sel < 0 || sel >= es.size()) return false;
        clickSound();
        scr.action(es.get(sel).def.id()).run();
        return true;
    }

    // ------------------------------------------------------------------ render

    void render(GuiGraphics g, int mx, int my, float dt) {
        long now = Util.getMillis();
        g.pose().pushPose();
        g.pose().translate(0, 0, 200); // above the 3D character, which is drawn at z=150
        hover = hit(mx, my);
        if (hover != lastHover) {
            lastHover = hover;
            sel = hover;
            if (hover >= 0) hoverSound();
        }
        float k = Math.min(1f, dt * 14f);
        for (int i = 0; i < es.size(); i++) {
            E e = es.get(i);
            e.hv += ((i == sel ? 1f : 0f) - e.hv) * k;
        }
        switch (ThemeConfig.menuStyle) {
            case 1 -> drawDock(g, mx, my, dt, now);
            case 2 -> drawCards(g, mx, my, k, now);
            case 3 -> drawRing(g, now);
            default -> drawRail(g, mx, my, dt, now);
        }
        g.pose().popPose();
    }

    private void drawHotkey(GuiGraphics g, int i, int x, int y) {
        if (ThemeConfig.menuHotkeys && i < 9) g.drawString(mc.font, String.valueOf(i + 1), x, y, 0x99FFFFFF, false);
    }

    // ---- cards

    private void drawCards(GuiGraphics g, int mx, int my, float k, long now) {
        Font f = mc.font;
        for (int i = 0; i < es.size(); i++) {
            E e = es.get(i);
            float p = enter(i, now);
            if (p <= 0f) continue;
            float eh = Gfx.outCubic(e.hv);
            int x = e.x + Math.round(7 * eh) - Math.round((1f - p) * 60f), y = e.y, cw = e.w, ch = e.h;
            boolean hero = i == 0 && e.def.id().equals("continue");
            boolean active = !hero || scr.hasWorld();
            ButtonStyles.draw(g, x, y, cw, ch, eh, active, hero, 0, -1);
            boolean dark = hero && eh > 0.5f;
            int tc = !active ? 0xFF888888 : dark ? 0xFF1A1A1A : 0xFFFFFFFF;
            int sc = dark ? 0xFF333333 : 0xFFCCCCCC;
            if (hero) {
                int pad = 8, sz = ch - 2 * pad;
                ResourceLocation ic = scr.lastIcon();
                if (ic != null) {
                    g.blit(ic, x + pad, y + pad, sz, sz, 0, 0, 64, 64, 64, 64);
                    Gfx.roundOutline(g, x + pad - 1, y + pad - 1, sz + 2, sz + 2, 2, 0x66FFFFFF);
                } else {
                    drawIcon(g, e.stack, x + pad + sz / 2f, y + ch / 2f, sz * 0.7f);
                }
                int tx = x + pad * 2 + sz, maxW = cw - (tx - x) - 24;
                int top = y + (ch - 36) / 2;
                g.drawString(f, e.def.label(), tx, top, tc, false);
                if (scr.hasWorld()) {
                    g.drawString(f, trim(scr.lastWorldName(), maxW), tx, top + 13, tc, false);
                    long ps = scr.lastPlaySec();
                    String info = RpgTitleScreen.ago(scr.lastPlayed()) + (ps > 0 ? "  ·  " + WorldSelectScreen.formatPlaytime(ps) : "");
                    g.drawString(f, trim(info, maxW), tx, top + 25, sc, false);
                } else {
                    g.drawString(f, "Нет сохранённых миров", tx, top + 13, tc, false);
                }
            } else {
                drawIcon(g, e.stack, x + 24, y + ch / 2f, 26);
                String s = sub(e.def.id());
                int maxW = cw - 54 - 8;
                if (s != null && !s.isEmpty()) {
                    g.drawString(f, trim(e.def.label(), maxW), x + 44, y + ch / 2 - 10, tc, false);
                    g.drawString(f, trim(s, maxW), x + 44, y + ch / 2 + 2, sc, false);
                } else {
                    g.drawString(f, trim(e.def.label(), maxW), x + 44, y + (ch - 8) / 2, tc, false);
                }
            }
            drawHotkey(g, i, x + cw - 11, y + 5);
        }
        // recent worlds
        List<LevelSummary> ws = scr.worlds();
        recCount = Math.max(0, Math.min(3, Math.min(ws.size() - 1, (h - recY - 56) / (REC_H + 4))));
        recHover = recHit(mx, my);
        if (recCount > 0) {
            g.drawString(f, "Недавние миры", recX + 2, recHeaderY, 0xFFAAAAAA, false);
            for (int j = 0; j < recCount; j++) {
                recHv[j] += ((j == recHover ? 1f : 0f) - recHv[j]) * k;
                float eh = Gfx.outCubic(recHv[j]);
                LevelSummary s = ws.get(j + 1);
                int y = recY + j * (REC_H + 4), x = recX + Math.round(6 * eh);
                float p = enter(es.size() + j, now);
                if (p <= 0f) continue;
                x -= Math.round((1f - p) * 60f);
                ButtonStyles.draw(g, x, y, recW, REC_H, eh, true, false, 0, -1);
                ResourceLocation ic = scr.worldIcon(s.getLevelId());
                if (ic != null) g.blit(ic, x + 6, y + 4, 22, 22, 0, 0, 64, 64, 64, 64);
                else drawIcon(g, new ItemStack(Items.GRASS_BLOCK), x + 17, y + REC_H / 2f, 18);
                String ago = RpgTitleScreen.ago(s.getLastPlayed());
                int aw = f.width(ago);
                g.drawString(f, trim(s.getLevelName(), recW - 40 - aw - 16), x + 36, y + (REC_H - 8) / 2, 0xFFFFFFFF, false);
                g.drawString(f, ago, x + recW - aw - 10, y + (REC_H - 8) / 2, 0xFFAAAAAA, false);
            }
        }
    }

    // ---- dock

    private void drawDock(GuiGraphics g, int mx, int my, float dt, long now) {
        int n = es.size();
        if (n == 0) return;
        Font f = mc.font;
        int totalW = n * dockCell;
        boolean near = my > dockBy - dockBase * 2 - 20 && mx > dockX0 - 50 && mx < dockX0 + totalW + 50;
        int bx = dockX0 - 12, bw = totalW + 24, bh = dockBase + 24, top = dockBy - dockBase - 12;
        int rr = Math.min(ThemeConfig.radius + 6, bh / 2);
        Gfx.roundRect(g, bx, top, bw, bh, rr, (Math.max(70, ThemeConfig.fillAlpha) << 24) | ThemeConfig.panel);
        Gfx.roundOutline(g, bx, top, bw, bh, rr, (ThemeConfig.borderAlpha << 24) | ThemeConfig.border);
        if (ThemeConfig.liquid) Gfx.liquidGloss(g, bx, top, bw, bh, rr, 0f);
        float k = Math.min(1f, dt * 16f);
        for (int i = 0; i < n; i++) {
            E e = es.get(i);
            float cx = dockX0 + i * dockCell + dockCell / 2f;
            float target = 1f;
            if (near) target = 1f + 0.75f * Math.max(0f, 1f - Math.abs(mx - cx) / 120f);
            else if (i == sel) target = 1.4f;
            e.sc += (target - e.sc) * k;
            float size = dockBase * e.sc;
            float cy = dockBy - size / 2f + (1f - enter(i, now)) * 60f;
            drawIcon(g, e.stack, cx, cy, size);
            if (e.def.id().equals("continue") && scr.hasWorld()) {
                g.fill(Math.round(cx) - 1, dockBy + 6, Math.round(cx) + 2, dockBy + 9, ThemeConfig.accentArgb());
            }
        }
        if (sel >= 0 && sel < n) {
            E e = es.get(sel);
            float cx = dockX0 + sel * dockCell + dockCell / 2f;
            String s = sub(e.def.id());
            String text = (ThemeConfig.menuHotkeys && sel < 9 ? "[" + (sel + 1) + "] " : "") + e.def.label()
                    + (s != null && !s.isEmpty() ? "  ·  " + s : "");
            int tw = f.width(text) + 16;
            int px = Math.max(8, Math.min(w - tw - 8, Math.round(cx - tw / 2f)));
            int py = dockBy - Math.round(dockBase * 1.75f) - 28;
            Gfx.roundRect(g, px, py, tw, 18, Math.min(9, ThemeConfig.radius), 0xCC000000);
            Gfx.roundOutline(g, px, py, tw, 18, Math.min(9, ThemeConfig.radius), (ThemeConfig.borderAlpha << 24) | ThemeConfig.border);
            g.drawString(f, text, px + 8, py + 5, 0xFFFFFFFF, false);
        }
    }

    // ---- ring

    private void drawRing(GuiGraphics g, long now) {
        int n = es.size();
        if (n == 0) return;
        Font f = mc.font;
        for (int t = 0; t < 96; t++) {
            double a = 2 * Math.PI * t / 96;
            int px = (int) Math.round(radCx + Math.cos(a) * radR), py = (int) Math.round(radCy + Math.sin(a) * radR);
            g.fill(px, py, px + 1, py + 1, 0x38FFFFFF);
        }
        for (int i = 0; i < n; i++) {
            E e = es.get(i);
            float p = enter(i, now);
            if (p <= 0f) continue;
            double a = -Math.PI / 2 + 2 * Math.PI * i / n;
            double ca = Math.cos(a), sa = Math.sin(a);
            float nx = (float) (radCx + ca * radR), ny = (float) (radCy + sa * radR);
            float eh = Gfx.outCubic(e.hv);
            float r = radNode * (0.4f + 0.6f * p) * (1f + 0.22f * eh);
            ButtonStyles.draw(g, Math.round(nx - r), Math.round(ny - r), Math.round(2 * r), Math.round(2 * r), eh, true,
                    e.def.id().equals("continue"), 0, 8);
            drawIcon(g, e.stack, nx, ny, r * 1.1f);
            String lab = e.def.label();
            int tw = f.width(lab);
            int lx = (int) (nx + ca * (r + 8)), ly = (int) (ny + sa * (r + 6)) - 4;
            if (ca > 0.3) lx += 0;
            else if (ca < -0.3) lx -= tw;
            else lx -= tw / 2;
            if (sa < -0.7) ly -= 6;
            else if (sa > 0.7) ly += 6;
            g.drawString(f, lab, lx, ly, i == sel ? ThemeConfig.accentArgb() : 0xFFCCCCCC, true);
            if (i == sel) {
                String s = sub(e.def.id());
                if (s != null && !s.isEmpty()) g.drawString(f, trim(s, 170), lx, ly + 10, 0xFF999999, false);
            }
        }
    }

    // ---- rail

    private void drawRail(GuiGraphics g, int mx, int my, float dt, long now) {
        int n = es.size();
        if (n == 0) return;
        Font f = mc.font;
        int collapsed = railCell + 16, expanded = 210;
        boolean over = mx >= 0 && mx < railX + railCurW + 14 && my >= railTop - 10 && my <= railTop + railH + 10;
        railExp += ((over ? 1f : 0f) - railExp) * Math.min(1f, dt * 10f);
        float ee = Gfx.outCubic(Math.max(0f, Math.min(1f, railExp)));
        railCurW = Math.round(collapsed + (expanded - collapsed) * ee);
        int rr = Math.min(ThemeConfig.radius + 4, 16);
        Gfx.roundRect(g, railX, railTop - 8, railCurW, railH + 16, rr, (Math.max(70, ThemeConfig.fillAlpha) << 24) | ThemeConfig.panel);
        Gfx.roundOutline(g, railX, railTop - 8, railCurW, railH + 16, rr, (ThemeConfig.borderAlpha << 24) | ThemeConfig.border);
        int ac = ThemeConfig.accent;
        for (int i = 0; i < n; i++) {
            E e = es.get(i);
            float p = enter(i, now);
            if (p <= 0f) continue;
            float eh = Gfx.outCubic(e.hv);
            int shift = -Math.round((1f - p) * 60f);
            int ry = e.y, x = railX + shift;
            if (eh > 0.01f) {
                Gfx.roundRect(g, x + 4, ry, railCurW - 8, railCell, Math.min(8, ThemeConfig.radius), (Math.round(0x20 + 0x40 * eh) << 24) | ac);
                g.fill(x + 3, ry + 8, x + 5, ry + railCell - 8, (Math.round(0xFF * eh) << 24) | ac);
            }
            drawIcon(g, e.stack, x + 8 + railCell / 2f - 4, ry + railCell / 2f, railCell * 0.58f);
            if (ee > 0.4f) {
                int a = Math.round(255 * Math.min(1f, (ee - 0.4f) / 0.6f));
                if (a >= 8) {
                    int tx = x + railCell + 8, maxW = railCurW - railCell - 30;
                    String s = sub(e.def.id());
                    int base = (a << 24);
                    if (s != null && !s.isEmpty()) {
                        g.drawString(f, trim(e.def.label(), maxW), tx, ry + railCell / 2 - 10, base | 0xFFFFFF, false);
                        g.drawString(f, trim(s, maxW), tx, ry + railCell / 2 + 2, base | 0xAAAAAA, false);
                    } else {
                        g.drawString(f, trim(e.def.label(), maxW), tx, ry + (railCell - 8) / 2, base | 0xFFFFFF, false);
                    }
                    if (ThemeConfig.menuHotkeys && i < 9) g.drawString(f, String.valueOf(i + 1), x + railCurW - 14, ry + (railCell - 8) / 2, base | 0x888888, false);
                }
            }
        }
    }
}
