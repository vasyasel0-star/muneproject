package com.example.rpgmenu.ui;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Animated procedural backgrounds for the themes. Only g.fill / g.fillGradient are used (no textures),
 * everything is derived from the theme colors: accent = main neon, border = second color,
 * fireflyColor = third color, panel = base (dark) color.
 */
public final class ProcBg {
    private ProcBg() {}

    private static int cityW = -1, cityH = -1;
    private static int[][][] city; // [layer][building]{x, w, h}

    private static int c(int rgb, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF);
    }

    private static float hash(int n) {
        n ^= n >>> 16;
        n *= 0x7feb352d;
        n ^= n >>> 15;
        n *= 0x846ca68b;
        n ^= n >>> 16;
        return (n & 0xFFFFFF) / (float) 0x1000000;
    }

    /** Soft glowing disc built from horizontal strips (no textures, so any size is cheap to change). */
    private static void glow(GuiGraphics g, int cx, int cy, int r, int rgb, int alpha) {
        if (r < 3) return;
        for (int pass = 0; pass < 3; pass++) {
            int rr = Math.round(r * (1f - pass * 0.28f));
            int a = Math.round(alpha * (0.45f + pass * 0.3f) / 3f);
            for (int dy = -rr; dy < rr; dy += 2) {
                float f = 1f - Math.abs(dy) / (float) rr;
                int half = (int) (Math.sqrt((double) rr * rr - (double) dy * dy));
                g.fill(cx - half, cy + dy, cx + half, cy + dy + 2, c(rgb, Math.round(a * f)));
            }
        }
    }

    public static void render(GuiGraphics g, int w, int h, float px, float py) {
        float t = (Util.getMillis() % 3600000L) / 1000f;
        switch (ThemeConfig.procStyle) {
            case 1 -> synthwave(g, w, h, t, px);
            case 2 -> city(g, w, h, t, px);
            case 3 -> aurora(g, w, h, t, px);
            case 4 -> blueprint(g, w, h, t, px, py);
            case 5 -> blobs(g, w, h, t, px, py);
            default -> g.fillGradient(0, 0, w, h, 0xFF000000 | Gfx.scale(ThemeConfig.accent, 0.22f), 0xFF05060A);
        }
    }

    // ---------------------------------------------------------------- synthwave

    private static void synthwave(GuiGraphics g, int w, int h, float t, float px) {
        int acc = ThemeConfig.accent, sec = ThemeConfig.border, ter = ThemeConfig.fireflyColor, pan = ThemeConfig.panel;
        int hy = Math.round(h * 0.58f);
        int top = 0xFF000000 | Gfx.scale(pan, 0.55f);
        int mid = Gfx.lerpColor(0xFF000000 | Gfx.scale(pan, 1.2f), 0xFF000000 | acc, 0.55f);
        g.fillGradient(0, 0, w, hy, top, mid);
        g.fillGradient(0, hy, w, h, 0xFF000000 | Gfx.scale(pan, 0.45f), 0xFF000000 | Gfx.scale(pan, 0.95f));

        for (int i = 0; i < 45; i++) {
            int x = (int) (hash(i * 3) * w), y = (int) (hash(i * 3 + 1) * hy * 0.75f);
            float a = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * 1.5f + i));
            g.fill(x, y, x + 1, y + 1, c(0xFFFFFF, Math.round(a * 200)));
        }

        int R = Math.max(20, Math.round(h * 0.2f));
        int cx = Math.round(w / 2f + px * 0.4f), cy = hy - Math.round(R * 0.15f);
        glow(g, cx, cy, Math.round(R * 1.7f), acc, 90);
        int period = Math.max(4, R / 7);
        for (int dy = -R; dy <= R; dy++) {
            int y = cy + dy;
            if (y >= hy) break;
            float f = (dy + R) / (2f * R);
            if (f > 0.5f) {
                int gap = (int) (period * (f - 0.45f) * 1.6f);
                if (((y % period) + period) % period < gap) continue;
            }
            int half = (int) Math.sqrt((double) R * R - (double) dy * dy);
            g.fill(cx - half, y, cx + half, y + 1, Gfx.lerpColor(0xFF000000 | ter, 0xFF000000 | acc, f));
        }

        // floor grid, horizontal lines rush towards the viewer
        int n = 10;
        float shift = (t * 0.5f) % 1f;
        for (int i = 0; i < n; i++) {
            float z = (i + shift) / n;
            int yy = hy + Math.round((h - hy) * z * z);
            g.fill(0, yy, w, yy + 1, c(sec, Math.round(40 + 150 * z)));
        }
        float vx = w / 2f + px * 0.4f;
        int step = Math.max(3, (h - hy) / 40);
        for (int k = -12; k <= 12; k++) {
            float bx = vx + k * (w / 8f);
            for (int y = hy; y < h; y += step) {
                float f = (y - hy) / (float) (h - hy);
                int x = Math.round(vx + (bx - vx) * f);
                g.fill(x, y, x + 1, y + step, c(sec, Math.round(30 + 120 * f)));
            }
        }
        g.fill(0, hy, w, hy + 2, c(acc, 0xB0));
    }

    // ---------------------------------------------------------------- neon city

    private static void buildCity(int w, int h) {
        cityW = w;
        cityH = h;
        Random r = new Random(7);
        city = new int[3][][];
        for (int L = 0; L < 3; L++) {
            List<int[]> l = new ArrayList<>();
            int x = -20;
            while (x < w + 40) {
                int bw = Math.round((16 + r.nextInt(30)) * (0.8f + 0.3f * L));
                int bh = Math.round(h * (0.2f + r.nextFloat() * 0.3f + (L == 0 ? 0.1f : 0f)));
                l.add(new int[] {x, bw, bh});
                x += bw + (r.nextInt(3) == 0 ? 3 : 0);
            }
            city[L] = l.toArray(new int[0][]);
        }
    }

    private static void city(GuiGraphics g, int w, int h, float t, float px) {
        if (city == null || cityW != w || cityH != h) buildCity(w, h);
        int acc = ThemeConfig.accent, sec = ThemeConfig.border, ter = ThemeConfig.fireflyColor, pan = ThemeConfig.panel;
        g.fillGradient(0, 0, w, h, 0xFF000000 | Gfx.scale(pan, 0.5f), Gfx.lerpColor(0xFF000000 | pan, 0xFF000000 | ter, 0.38f));
        glow(g, Math.round(w * 0.3f + px * 0.2f), Math.round(h * 0.62f), Math.round(h * 0.45f), ter, 70);

        int[] pals = {acc, sec, ter};
        for (int L = 0; L < 3; L++) {
            float par = L == 0 ? 0.3f : L == 1 ? 0.6f : 1f;
            int ox = Math.round(px * par);
            int body = L == 0 ? Gfx.lerpColor(0xFF000000 | Gfx.scale(pan, 1.5f), 0xFF000000 | acc, 0.16f)
                    : L == 1 ? 0xFF000000 | Gfx.scale(pan, 1.0f) : 0xFF000000 | Gfx.scale(pan, 0.55f);
            int[][] bs = city[L];
            for (int bi = 0; bi < bs.length; bi++) {
                int bx = bs[bi][0] + ox, bw = bs[bi][1], bh = bs[bi][2], by = h - bh;
                if (bx + bw < 0 || bx > w) continue;
                g.fill(bx, by, bx + bw, h, body);
                g.fill(bx, by, bx + bw, by + 1, c(pals[(bi + L) % 3], L == 0 ? 40 : 90)); // lit roof edge
                if (L == 0) continue;
                int seed = bi * 131 + L * 7919;
                int cols = (bw - 4) / 5, rows = (bh - 8) / 7;
                int base = L == 1 ? 120 : 230;
                for (int rr = 0; rr < rows; rr++) {
                    for (int cc = 0; cc < cols; cc++) {
                        int id = seed + rr * 53 + cc * 17;
                        if (hash(id) > (L == 1 ? 0.16f : 0.24f)) continue;
                        int a = base;
                        if (hash(id + 999) < 0.12f) a = Math.round(base * (0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * 3f + id))));
                        int wx = bx + 3 + cc * 5, wy = by + 5 + rr * 7;
                        g.fill(wx, wy, wx + 2, wy + 3, c(pals[(int) (hash(id + 5) * 3) % 3], a));
                    }
                }
                if (L == 2 && hash(seed + 3) > 0.62f && bh > h * 0.25f) { // neon sign on the edge of the building
                    int col = pals[(int) (hash(seed + 11) * 3) % 3];
                    int sy = by + 10, sh = Math.min(bh / 2, 46);
                    g.fill(bx + bw - 4, sy, bx + bw - 1, sy + sh, c(col, 40));
                    g.fill(bx + bw - 3, sy, bx + bw - 2, sy + sh, c(col, 230));
                }
                if (L == 2 && hash(seed + 21) > 0.7f && ((int) (t * 1.2f + bi)) % 2 == 0) { // roof beacon
                    g.fill(bx + bw / 2, by - 3, bx + bw / 2 + 2, by - 1, 0xFFFF3030);
                }
            }
        }
        g.fillGradient(0, Math.round(h * 0.72f), w, h, 0x00000000, c(Gfx.scale(pan, 0.5f), 0xD0));

        // rain
        for (int i = 0; i < 70; i++) {
            float spd = 200f * (0.7f + hash(i + 100));
            float y = (t * spd + hash(i + 200) * h) % (h + 30f) - 15f;
            float x = hash(i) * (w + 40f) - y * 0.12f;
            g.fill(Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 7, 0x30BFD8FF);
        }
    }

    // ---------------------------------------------------------------- aurora

    private static void aurora(GuiGraphics g, int w, int h, float t, float px) {
        int pan = ThemeConfig.panel;
        g.fillGradient(0, 0, w, h, 0xFF000000 | Gfx.scale(pan, 0.35f), 0xFF000000 | Gfx.scale(pan, 1.1f));
        for (int i = 0; i < 60; i++) {
            int x = (int) (hash(i * 5) * w), y = (int) (hash(i * 5 + 1) * h * 0.6f);
            float a = 0.3f + 0.7f * (0.5f + 0.5f * (float) Math.sin(t * 1.1f + i * 1.7f));
            g.fill(x, y, x + 1, y + 1, c(0xFFFFFF, Math.round(a * 190)));
        }
        int[] cols = {ThemeConfig.accent, ThemeConfig.border, ThemeConfig.fireflyColor};
        int strip = Math.max(4, w / 110);
        for (int k = 0; k < 3; k++) {
            for (int x = 0; x < w; x += strip) {
                double xs = x + px * (0.3 + 0.2 * k);
                float base = h * (0.32f + 0.07f * k)
                        + (float) (Math.sin(xs * 0.012 + t * 0.4 + k * 2.1) * h * 0.07 + Math.sin(xs * 0.031 - t * 0.3 + k) * h * 0.03);
                float hh = h * 0.30f * (0.6f + 0.4f * (float) Math.sin(xs * 0.02 + t * 0.2 + k));
                int y = Math.round(base), up = Math.round(hh), alpha = 120 - k * 20;
                g.fillGradient(x, y - up, x + strip, y, c(cols[k], 0), c(cols[k], alpha));
                g.fillGradient(x, y, x + strip, y + Math.round(hh * 0.22f), c(cols[k], alpha), c(cols[k], 0));
            }
        }
        int dark = 0xFF000000 | Gfx.scale(pan, 0.22f);
        for (int x = 0; x < w; x += strip) {
            double xs = x + px * 0.8;
            int top = Math.round(h * 0.84f - (float) (Math.sin(xs * 0.01) * h * 0.05 + Math.sin(xs * 0.027 + 1) * h * 0.03));
            g.fill(x, top, x + strip, h, dark);
        }
    }

    // ---------------------------------------------------------------- blueprint

    private static void blueprint(GuiGraphics g, int w, int h, float t, float px, float py) {
        int pan = ThemeConfig.panel, line = ThemeConfig.border, acc = ThemeConfig.accent;
        g.fillGradient(0, 0, w, h, 0xFF000000 | Gfx.brighten(pan, 8), 0xFF000000 | Gfx.scale(pan, 0.7f));
        int ox = Math.round(px * 0.6f + t * 2f), oy = Math.round(py * 0.6f);
        int minor = 12, major = 60;
        for (int gx = Math.floorMod(ox, minor); gx < w; gx += minor) {
            boolean mj = Math.floorMod(gx - ox, major) == 0;
            g.fill(gx, 0, gx + 1, h, c(line, mj ? 46 : 18));
        }
        for (int gy = Math.floorMod(oy, minor); gy < h; gy += minor) {
            boolean mj = Math.floorMod(gy - oy, major) == 0;
            g.fill(0, gy, w, gy + 1, c(line, mj ? 46 : 18));
        }
        // dashed axes with ticks
        int ax = Math.round(w * 0.72f), ay = Math.round(h * 0.5f);
        for (int x = 0; x < w; x += 10) g.fill(x, ay, x + 5, ay + 1, c(acc, 120));
        for (int y = 0; y < h; y += 10) g.fill(ax, y, ax + 1, y + 5, c(acc, 120));
        for (int x = 0; x < w; x += 30) g.fill(x, ay - 3, x + 1, ay + 4, c(acc, 160));
        for (int y = 0; y < h; y += 30) g.fill(ax - 3, y, ax + 4, y + 1, c(acc, 160));
        // slowly turning radar sweep
        float ang = t * 0.5f;
        int r = Math.round(h * 0.34f);
        for (int i = 0; i < r; i += 2) {
            int x = ax + Math.round((float) Math.cos(ang) * i), y = ay + Math.round((float) Math.sin(ang) * i);
            g.fill(x, y, x + 2, y + 2, c(acc, Math.round(150 * (1f - i / (float) r))));
        }
        g.fill(ax - 2, ay - 2, ax + 3, ay + 3, c(acc, 230));
    }

    // ---------------------------------------------------------------- soft blobs ("mesh gradient")

    private static void blobs(GuiGraphics g, int w, int h, float t, float px, float py) {
        int pan = ThemeConfig.panel;
        g.fillGradient(0, 0, w, h, 0xFF000000 | Gfx.scale(pan, 0.9f), 0xFF000000 | Gfx.scale(pan, 0.45f));
        int[] cols = {ThemeConfig.accent, ThemeConfig.border, ThemeConfig.fireflyColor};
        int r = Math.round(h * 0.34f);
        for (int i = 0; i < 4; i++) {
            float cx = w * (0.5f + 0.38f * (float) Math.sin(t * 0.13f + i * 1.9f)) + px * (0.4f + 0.2f * i);
            float cy = h * (0.5f + 0.34f * (float) Math.cos(t * 0.11f + i * 2.4f)) + py * 0.4f;
            glow(g, Math.round(cx), Math.round(cy), r, cols[i % 3], 150);
        }
    }
}
