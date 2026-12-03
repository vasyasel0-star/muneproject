package com.example.rpgmenu.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

public final class Gfx {
    private Gfx() {}

    /** Ease with a small overshoot (spring-like). */
    public static float outBack(float t) {
        float c1 = 1.4f, c3 = c1 + 1f, u = t - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }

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

    private static final int K = 2; // texels per GUI pixel in the baked corner textures
    private static final java.util.Map<Integer, ResourceLocation> TEX = new java.util.HashMap<>();

    /** Bakes (once per radius) an anti-aliased rounded rect / ring texture; drawing it costs 9 quads instead of hundreds of fills. */
    private static ResourceLocation tex(int r, boolean ring) {
        int key = r * 2 + (ring ? 1 : 0);
        ResourceLocation id = TEX.get(key);
        if (id != null) return id;
        int R = r * K, T = 2 * R + 4;
        NativeImage img = new NativeImage(T, T, true);
        double half = T / 2.0, inner = half - R;
        for (int y = 0; y < T; y++) {
            for (int x = 0; x < T; x++) {
                double qx = Math.abs(x + 0.5 - half) - inner, qy = Math.abs(y + 0.5 - half) - inner;
                double sd = Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - R;
                double cov = Math.max(0, Math.min(1, 0.5 - sd));
                if (ring) cov = Math.max(0, cov - Math.max(0, Math.min(1, 0.5 - (sd + K))));
                img.setPixelRGBA(x, y, ((int) Math.round(cov * 255) << 24) | 0xFFFFFF);
            }
        }
        id = ResourceLocation.fromNamespaceAndPath("rpgmenu", "rr/" + key);
        DynamicTexture dt = new DynamicTexture(img);
        dt.setFilter(true, false);
        Minecraft.getInstance().getTextureManager().register(id, dt);
        TEX.put(key, id);
        return id;
    }

    private static void nine(GuiGraphics g, int x, int y, int w, int h, int r, int color, boolean ring) {
        ResourceLocation t = tex(r, ring);
        int R = r * K, T = 2 * R + 4, mw = w - 2 * r, mh = h - 2 * r;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
        g.blit(t, x, y, r, r, 0, 0, R, R, T, T);
        g.blit(t, x + w - r, y, r, r, T - R, 0, R, R, T, T);
        g.blit(t, x, y + h - r, r, r, 0, T - R, R, R, T, T);
        g.blit(t, x + w - r, y + h - r, r, r, T - R, T - R, R, R, T, T);
        if (mw > 0) {
            g.blit(t, x + r, y, mw, r, R, 0, 4, R, T, T);
            g.blit(t, x + r, y + h - r, mw, r, R, T - R, 4, R, T, T);
        }
        if (mh > 0) {
            g.blit(t, x, y + r, r, mh, 0, R, R, 4, T, T);
            g.blit(t, x + w - r, y + r, r, mh, T - R, R, R, 4, T, T);
        }
        if (!ring && mw > 0 && mh > 0) g.blit(t, x + r, y + r, mw, mh, R, R, 4, 4, T, T);
        g.setColor(1f, 1f, 1f, 1f);
    }

    /** Anti-aliased rounded rectangle with truly circular corners. */
    public static void roundRect(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        nine(g, x, y, w, h, r, color, false);
    }

    /** Anti-aliased 1px rounded outline. */
    public static void roundOutline(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            g.fill(x, y, x + w, y + 1, color);
            g.fill(x, y + h - 1, x + w, y + h, color);
            g.fill(x, y + 1, x + 1, y + h - 1, color);
            g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
            return;
        }
        nine(g, x, y, w, h, r, color, true);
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
