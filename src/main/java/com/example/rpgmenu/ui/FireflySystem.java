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
    private final Random rnd = new Random();
    private float time;

    public FireflySystem(int count, int mode, int w, int h) {
        this.count = count;
        this.mode = mode;
        x = new float[count]; y = new float[count]; vx = new float[count];
        vy = new float[count]; phase = new float[count]; size = new float[count];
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
            case 1 -> { // snow: falls down
                vx[i] = (rnd.nextFloat() - 0.5f) * 8f;
                vy[i] = 10f + rnd.nextFloat() * 18f;
                size[i] = 1f + rnd.nextInt(2);
            }
            case 2 -> { // embers: rise fast
                vx[i] = (rnd.nextFloat() - 0.3f) * 14f;
                vy[i] = -14f - rnd.nextFloat() * 24f;
                size[i] = 1f + rnd.nextInt(2);
            }
            case 3 -> { // stars: stand still and twinkle
                vx[i] = 0;
                vy[i] = 0;
                size[i] = 1f;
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
            if (mode == 1) a = 0.55f + 0.25f * a;
            int px = (int) x[i], py = (int) y[i], s = (int) size[i];
            if (mode != 3) g.fill(px - 2, py - 2, px + s + 2, py + s + 2, ((int) (a * 40) << 24) | rgb);
            g.fill(px, py, px + s, py + s, ((int) (a * 200) << 24) | rgb);
        }
    }
}
