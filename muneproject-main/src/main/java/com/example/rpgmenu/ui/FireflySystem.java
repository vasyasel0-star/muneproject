package com.example.rpgmenu.ui;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Random;

/**
 * Lightweight particles: primitive arrays, no allocation per frame, only fill() calls.
 * Modes: 0 fireflies, 1 snow, 2 embers, 3 stars.
 */
public class FireflySystem {
    private final int count, mode;
    private final float[] x, y, vx, vy, phase, size;
    private final int[] tint;
    private static final int[] STAR_TINTS = {0xFFFFFF, 0xCFE0FF, 0xFFF1CC, 0xFFD9B0, 0xBFD4FF};
    private final Random rnd = new Random();
    private float time;

    public FireflySystem(int count, int mode, int w, int h) {
        this.count = count;
        this.mode = mode;
        x = new float[count]; y = new float[count]; vx = new float[count];
        vy = new float[count]; phase = new float[count]; size = new float[count];
        tint = new int[count];
        for (int i = 0; i < count; i++) {
            x[i] = rnd.nextFloat() * w;
            y[i] = rnd.nextFloat() * h;
            reset(i);
        }
    }

    public int count() {
        return count;
    }

    public int mode() {
        return mode;
    }

    private void reset(int i) {
        phase[i] = rnd.nextFloat() * 6.283f;
        switch (mode) {
            case 1 -> { // snow: white flakes, bigger ones fall faster (depth)
                size[i] = 1f + rnd.nextInt(3);
                vx[i] = (rnd.nextFloat() - 0.5f) * 8f;
                vy[i] = 8f + size[i] * 7f + rnd.nextFloat() * 10f;
            }
            case 2 -> { // embers: rise fast
                vx[i] = (rnd.nextFloat() - 0.3f) * 14f;
                vy[i] = -14f - rnd.nextFloat() * 24f;
                size[i] = 1f + rnd.nextInt(2);
            }
            case 3 -> { // stars: stand still and twinkle, real star colors
                vx[i] = 0;
                vy[i] = 0;
                int r = rnd.nextInt(100);
                size[i] = r < 6 ? 3f : (r < 25 ? 2f : 1f); // few bright stars, many faint ones
                tint[i] = STAR_TINTS[rnd.nextInt(STAR_TINTS.length)];
            }
            default -> { // fireflies
                vx[i] = (rnd.nextFloat() - 0.5f) * 12f;
                vy[i] = -4f - rnd.nextFloat() * 10f;
                size[i] = 1f + rnd.nextInt(2);
            }
        }
    }

    public void render(GuiGraphics g, float dt, int w, int h, int rgb) {
        dt = Math.min(dt, 0.1f);
        time += dt;
        rgb &= 0xFFFFFF;
        for (int i = 0; i < count; i++) {
            float sway = mode == 3 ? 0f : (float) Math.sin(time * 0.8f + phase[i]) * (mode == 1 ? 12f : 8f);
            x[i] += (vx[i] + sway) * dt;
            y[i] += vy[i] * dt;
            if (vy[i] < 0 && y[i] < -4) { y[i] = h + 4; x[i] = rnd.nextFloat() * w; reset(i); }
            if (vy[i] > 0 && y[i] > h + 4) { y[i] = -4; x[i] = rnd.nextFloat() * w; reset(i); }
            if (x[i] < -4) x[i] = w + 4;
            if (x[i] > w + 4) x[i] = -4;

            float speed = mode == 3 ? 1.4f : (mode == 2 ? 5f : 2f);
            float a = 0.5f + 0.5f * (float) Math.sin(time * speed + phase[i]);
            int px = (int) x[i], py = (int) y[i], s = (int) size[i];
            if (mode == 1) {
                // snow: pure white, no glow; big flakes get a tiny cross shape
                int al = (int) ((0.60f + 0.30f * a) * 255) << 24;
                if (s >= 3) {
                    g.fill(px, py + 1, px + 3, py + 2, al | 0xFFFFFF);
                    g.fill(px + 1, py, px + 2, py + 3, al | 0xFFFFFF);
                    g.fill(px + 1, py + 1, px + 2, py + 2, 0xFFFFFFFF);
                } else {
                    g.fill(px, py, px + s, py + s, al | 0xFFFFFF);
                }
            } else if (mode == 3) {
                // stars: tiny white-ish dots, bright ones get a 4-ray sparkle
                float tw = 0.35f + 0.65f * a;
                int c = tint[i];
                int core = ((int) (tw * 255) << 24) | c;
                if (s >= 3) {
                    int ray = ((int) (tw * 150) << 24) | c;
                    g.fill(px - 3, py, px + 4, py + 1, ray);
                    g.fill(px, py - 3, px + 1, py + 4, ray);
                    g.fill(px - 1, py - 1, px + 2, py + 2, core);
                } else if (s == 2) {
                    int ray = ((int) (tw * 110) << 24) | c;
                    g.fill(px - 1, py, px + 2, py + 1, ray);
                    g.fill(px, py - 1, px + 1, py + 2, ray);
                    g.fill(px, py, px + 1, py + 1, core);
                } else {
                    g.fill(px, py, px + 1, py + 1, core);
                }
            } else {
                g.fill(px - 2, py - 2, px + s + 2, py + s + 2, ((int) (a * 40) << 24) | rgb);
                g.fill(px, py, px + s, py + s, ((int) (a * 200) << 24) | rgb);
            }
        }
    }
}
