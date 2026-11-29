package com.example.rpgmenu.ui;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Random;

/** Lightweight firefly particles: primitive arrays, no allocation per frame, only fill() calls. */
public class FireflySystem {
    private final int count;
    private final float[] x, y, vx, vy, phase, size;
    private final Random rnd = new Random();
    private float time;

    public FireflySystem(int count, int w, int h) {
        this.count = count;
        x = new float[count]; y = new float[count]; vx = new float[count];
        vy = new float[count]; phase = new float[count]; size = new float[count];
        for (int i = 0; i < count; i++) {
            x[i] = rnd.nextFloat() * w;
            y[i] = rnd.nextFloat() * h;
            reset(i);
        }
    }

    private void reset(int i) {
        vx[i] = (rnd.nextFloat() - 0.5f) * 12f;
        vy[i] = -4f - rnd.nextFloat() * 10f;
        phase[i] = rnd.nextFloat() * 6.283f;
        size[i] = 1f + rnd.nextInt(2);
    }

    public void render(GuiGraphics g, float dt, int w, int h) {
        dt = Math.min(dt, 0.1f);
        time += dt;
        for (int i = 0; i < count; i++) {
            x[i] += (vx[i] + (float) Math.sin(time * 0.8f + phase[i]) * 8f) * dt;
            y[i] += vy[i] * dt;
            if (y[i] < -4) { y[i] = h + 4; x[i] = rnd.nextFloat() * w; reset(i); }
            if (x[i] < -4) x[i] = w + 4;
            if (x[i] > w + 4) x[i] = -4;

            float a = 0.5f + 0.5f * (float) Math.sin(time * 2f + phase[i]);
            int px = (int) x[i], py = (int) y[i], s = (int) size[i];
            g.fill(px - 2, py - 2, px + s + 2, py + s + 2, ((int) (a * 40) << 24) | 0xFFE680);
            g.fill(px, py, px + s, py + s, ((int) (a * 200) << 24) | 0xFFF2A0);
        }
    }
}
