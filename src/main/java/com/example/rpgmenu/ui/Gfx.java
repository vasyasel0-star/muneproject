package com.example.rpgmenu.ui;

import net.minecraft.client.gui.GuiGraphics;

public final class Gfx {
    private Gfx() {}

    public static float outCubic(float t) {
        float f = 1f - t;
        return 1f - f * f * f;
    }

    public static int lerpColor(int a, int b, float t) {
        int aa = (a >>> 24), ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = (b >>> 24), br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t) << 24) | ((int) (ar + (br - ar) * t) << 16)
                | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    /** Multiplies the RGB channels, returns RGB without alpha. */
    public static int scale(int rgb, float f) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 255) * f));
        int g = Math.min(255, Math.round(((rgb >> 8) & 255) * f));
        int b = Math.min(255, Math.round((rgb & 255) * f));
        return (r << 16) | (g << 8) | b;
    }

    /** Adds the same amount to every channel, returns RGB without alpha. */
    public static int brighten(int rgb, int add) {
        int r = Math.max(0, Math.min(255, ((rgb >> 16) & 255) + add));
        int g = Math.max(0, Math.min(255, ((rgb >> 8) & 255) + add));
        int b = Math.max(0, Math.min(255, (rgb & 255) + add));
        return (r << 16) | (g << 8) | b;
    }

    /** h in 0..1, s in 0..1, v in 0..1 -> RGB. */
    public static int hsv(float h, float s, float v) {
        h = h - (float) Math.floor(h);
        float c = v * s;
        float x = c * (1f - Math.abs((h * 6f) % 2f - 1f));
        float m = v - c;
        float r, g, b;
        int sector = (int) (h * 6f);
        switch (sector) {
            case 0 -> { r = c; g = x; b = 0; }
            case 1 -> { r = x; g = c; b = 0; }
            case 2 -> { r = 0; g = c; b = x; }
            case 3 -> { r = 0; g = x; b = c; }
            case 4 -> { r = x; g = 0; b = c; }
            default -> { r = c; g = 0; b = x; }
        }
        int ri = Math.round((r + m) * 255), gi = Math.round((g + m) * 255), bi = Math.round((b + m) * 255);
        return (ri << 16) | (gi << 8) | bi;
    }

    /** RGB -> {h, s, v}. */
    public static float[] toHsv(int rgb) {
        float r = ((rgb >> 16) & 255) / 255f, g = ((rgb >> 8) & 255) / 255f, b = (rgb & 255) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        float d = max - min, h;
        if (d == 0) h = 0;
        else if (max == r) h = (((g - b) / d) % 6f) / 6f;
        else if (max == g) h = ((b - r) / d + 2f) / 6f;
        else h = ((r - g) / d + 4f) / 6f;
        if (h < 0) h += 1f;
        return new float[]{h, max == 0 ? 0 : d / max, max};
    }

    /** Supersampling factor for anti-aliased round shapes (1 GUI pixel = SS sub-pixels). */
    private static final int SS = 3;

    private static int withAlpha(int color, float k) {
        int a = Math.round((color >>> 24) * Math.max(0f, Math.min(1f, k)));
        return (a << 24) | (color & 0xFFFFFF);
    }

    /** Anti-aliased rounded rectangle: true circular corners, smooth edge (sub-pixel coverage). */
    public static void roundRect(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(1f / SS, 1f / SS, 1f);
        int W = w * SS, H = h * SS, R = r * SS;
        g.fill(0, R, W, H - R, color);
        for (int i = 0; i < R; i++) {
            double dy = R - i - 0.5;
            double xo = R - Math.sqrt(R * R - dy * dy);
            int xi = (int) Math.ceil(xo);
            if (xi < W - xi) {
                g.fill(xi, i, W - xi, i + 1, color);
                g.fill(xi, H - 1 - i, W - xi, H - i, color);
            }
            float cov = (float) (xi - xo);
            if (cov > 0.03f && xi > 0) {
                int pc = withAlpha(color, cov);
                g.fill(xi - 1, i, xi, i + 1, pc);
                g.fill(W - xi, i, W - xi + 1, i + 1, pc);
                g.fill(xi - 1, H - 1 - i, xi, H - i, pc);
                g.fill(W - xi, H - 1 - i, W - xi + 1, H - i, pc);
            }
        }
        g.pose().popPose();
    }

    /** Anti-aliased 1px rounded outline following the same circular corners as roundRect. */
    public static void roundOutline(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            g.fill(x, y, x + w, y + 1, color);
            g.fill(x, y + h - 1, x + w, y + h, color);
            g.fill(x, y + 1, x + 1, y + h - 1, color);
            g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(1f / SS, 1f / SS, 1f);
        int W = w * SS, H = h * SS, R = r * SS, T = SS, Rin = R - T;
        g.fill(R, 0, W - R, T, color);
        g.fill(R, H - T, W - R, H, color);
        g.fill(0, R, T, H - R, color);
        g.fill(W - T, R, W, H - R, color);
        for (int i = 0; i < R; i++) {
            double dy = R - i - 0.5;
            double xo = R - Math.sqrt(R * R - dy * dy);
            int a = (int) Math.ceil(xo);
            int b = dy >= Rin ? R : (int) Math.ceil(R - Math.sqrt(Rin * Rin - dy * dy));
            if (b > a) {
                g.fill(a, i, b, i + 1, color);
                g.fill(W - b, i, W - a, i + 1, color);
                g.fill(a, H - 1 - i, b, H - i, color);
                g.fill(W - b, H - 1 - i, W - a, H - i, color);
            }
            float cov = (float) (a - xo);
            if (cov > 0.03f && a > 0) {
                int pc = withAlpha(color, cov);
                g.fill(a - 1, i, a, i + 1, pc);
                g.fill(W - a, i, W - a + 1, i + 1, pc);
                g.fill(a - 1, H - 1 - i, a, H - i, pc);
                g.fill(W - a, H - 1 - i, W - a + 1, H - i, pc);
            }
        }
        g.pose().popPose();
    }

    private static int cornerInset(int r, int row) {
        if (r <= 0 || row >= r) return 0;
        double dy = r - row - 0.5;
        return (int) Math.round(r - Math.sqrt(r * r - dy * dy));
    }

    /**
     * "Liquid glass" gloss that follows the rounded shape, so round icon buttons get it too
     * (a plain rectangle inset by the radius has zero width on a fully round 24px button).
     */
    public static void liquidGloss(GuiGraphics g, int x, int y, int w, int h, int r, float e) {
        r = Math.min(r, Math.min(w, h) / 2);
        int half = Math.max(2, h / 2);
        int topA = Math.round(0x50 + 0x30 * e);
        for (int i = 1; i < half; i++) {
            int in = cornerInset(r, i) + 1;
            int a = i == 1 ? 0x90 : Math.round(topA * (1f - i / (float) half));
            if (a <= 0 || x + in >= x + w - in) continue;
            g.fill(x + in, y + i, x + w - in, y + i + 1, (a << 24) | 0xFFFFFF);
        }
        int q = Math.max(1, h / 4);
        for (int i = 0; i < q; i++) {
            int in = cornerInset(r, i + 1) + 1;
            int a = Math.round(0x28 * (1f - i / (float) q));
            if (a <= 0 || x + in >= x + w - in) continue;
            g.fill(x + in, y + h - 2 - i, x + w - in, y + h - 1 - i, (a << 24) | 0xFFFFFF);
        }
    }
}
