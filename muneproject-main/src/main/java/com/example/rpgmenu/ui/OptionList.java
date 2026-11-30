package com.example.rpgmenu.ui;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Scrollable list of settings rows (toggle / slider / stepper / choice / color / button) in glass style.
 * Not a widget: the owning screen forwards render and mouse events.
 */
public final class OptionList {
    public static final int GAP = 3;

    public abstract static class Row {
        int h = 24;
        String hint = "";
        float anim;

        public Row hint(String s) {
            this.hint = s;
            return this;
        }

        abstract void draw(GuiGraphics g, Font f, int x, int y, int w, int mx, int my, boolean hov, float dt);

        boolean press(double mx, double my, int btn, int x, int w) {
            return false;
        }

        void drag(double mx, int x, int w) {}
    }

    private final List<Row> rows = new ArrayList<>();
    private int x, y, w, h;
    private float scroll, target;
    private Row active;
    private int activeX, activeW;
    private long lastMs = Util.getMillis();
    private String hoveredHint = "";

    public void setBounds(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    public void clear() {
        rows.clear();
        scroll = 0;
        target = 0;
        active = null;
    }

    public OptionList add(Row r) {
        rows.add(r);
        return this;
    }

    public String hoveredHint() {
        return hoveredHint;
    }

    private int content() {
        int s = 0;
        for (Row r : rows) s += r.h;
        return s;
    }

    private void clampScroll() {
        float max = Math.max(0, content() - h);
        target = Math.max(0, Math.min(max, target));
        scroll = Math.max(0, Math.min(max, scroll));
    }

    private boolean inside(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---------- rendering ----------

    public void render(GuiGraphics g, int mx, int my) {
        long now = Util.getMillis();
        float dt = Math.min((now - lastMs) / 1000f, 0.1f);
        lastMs = now;
        clampScroll();
        scroll += (target - scroll) * Math.min(1f, dt * 14f);

        Font font = Minecraft.getInstance().font;
        int rowW = w - 8;
        hoveredHint = "";
        g.enableScissor(x, y, x + w, y + h);
        int ry = y - Math.round(scroll);
        for (Row r : rows) {
            if (ry + r.h >= y && ry <= y + h) {
                boolean hov = inside(mx, my) && mx < x + rowW && my >= ry && my < ry + r.h - GAP;
                if (hov && !r.hint.isEmpty()) hoveredHint = r.hint;
                r.draw(g, font, x, ry, rowW, mx, my, hov, dt);
            }
            ry += r.h;
        }
        g.disableScissor();

        int content = content();
        if (content > h) {
            int barH = Math.max(20, h * h / content);
            int barY = y + (int) ((h - barH) * (scroll / (content - h)));
            Gfx.roundRect(g, x + w - 4, barY, 3, barH, 1, 0x88FFFFFF);
        }
    }

    // ---------- input ----------

    public boolean mouseClicked(double mx, double my, int btn) {
        if (!inside(mx, my) || mx >= x + w - 8) return false;
        int ry = y - Math.round(scroll);
        for (Row r : rows) {
            if (my >= ry && my < ry + r.h - GAP) {
                active = r;
                activeX = x;
                activeW = w - 8;
                return r.press(mx, my, btn, x, w - 8);
            }
            ry += r.h;
        }
        return false;
    }

    public boolean mouseDragged(double mx, double my) {
        if (active == null) return false;
        active.drag(mx, activeX, activeW);
        return true;
    }

    public void mouseReleased() {
        active = null;
    }

    public boolean mouseScrolled(double mx, double my, double sy) {
        if (!inside(mx, my)) return false;
        target -= (float) sy * 30f;
        clampScroll();
        return true;
    }

    // ---------- row factories ----------

    private static int acc() {
        return 0xFF000000 | ThemeConfig.accent;
    }

    private static void bg(GuiGraphics g, int x, int y, int w, int h, boolean hov) {
        Gfx.roundRect(g, x, y, w, h - GAP, 5, hov ? 0x66202030 : 0x44101018);
    }

    private static int textY(Row r, int y) {
        return y + (r.h - GAP - 8) / 2;
    }

    public static Row header(String text) {
        Row r = new Row() {
            @Override
            void draw(GuiGraphics g, Font f, int x, int y, int w, int mx, int my, boolean hov, float dt) {
                g.drawString(f, text, x + 4, y + 9, acc(), false);
                g.fill(x + 8 + f.width(text), y + 13, x + w, y + 14, 0x33FFFFFF);
            }
        };
        r.h = 22;
        return r;
    }

    public static Row info(String text) {
        Row r = new Row() {
            @Override
            void draw(GuiGraphics g, Font f, int x, int y, int w, int mx, int my, boolean hov, float dt) {
                g.drawString(f, f.plainSubstrByWidth(text, w - 8), x + 4, y + 4, 0xFF999999, false);
            }
        };
        r.h = 16;
        return r;
    }

    public static Row toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
        return new Row() {
            @Override
            void draw(GuiGraphics g, Font f, int x, int y, int w, int mx, int my, boolean hov, float dt) {
                bg(g, x, y, w, h, hov);
                boolean on = get.getAsBoolean();
                anim += ((on ? 1f : 0f) - anim) * Math.min(1f, dt * 14f);
                g.drawString(f, label, x + 10, textY(this, y), 0xFFFFFFFF, false);
                int tw = 26, th = 12, tx = x + w - tw - 10, ty = y + (h - GAP - th) / 2;
                Gfx.roundRect(g, tx, ty, tw, th, 6, Gfx.lerpColor(0xFF3A3A48, acc(), anim));
                int kx = tx + 2 + Math.round((tw - th) * anim);
                Gfx.roundRect(g, kx, ty + 2, th - 4, th - 4, 4, 0xFFFFFFFF);
            }

            @Override
            boolean press(double mx, double my, int btn, int x, int w) {
                set.accept(!get.getAsBoolean());
                return true;
            }
        };
    }

    /** Click = next value, right click = previous. */
    public static Row choice(String label, Supplier<String> value, IntConsumer step) {
        return new Row() {
            @Override
            void draw(GuiGraphics g, Font f, int x, int y, int w, int mx, int my, boolean hov, float dt) {
                bg(g, x, y, w, h, hov);
                g.drawString(f, label, x + 10, textY(this, y), 0xFFFFFFFF, false);
                String v = "‹ " + value.get() + " ›";
                g.drawString(f, v, x + w - 10 - f.width(v), textY(this, y), acc(), false);
            }

            @Override
            boolean press(double mx, double my, int btn, int x, int w) {
                step.accept(btn == 1 ? -1 : 1);
                return true;
            }
        };
    }

    public static Row slider(String label, int min, int max, IntSupplier get, IntConsumer set, String suffix) {
        return new Row() {
            private int trackX(int x, int w) {
                return x + w - 10 - trackW(w) - 52;
            }

            private int trackW(int w) {
                return Math.min(150, w / 3);
            }

            private void setFrom(double mx, int x, int w) {
                double t = (mx - trackX(x, w)) / trackW(w);
                t = Math.max(0, Math.min(1, t));
                set.accept((int) Math.round(min + t * (max - min)));
            }

            @Override
            void draw(GuiGraphics g, Font f, int x, int y, int w, int mx, int my, boolean hov, float dt) {
                bg(g, x, y, w, h, hov);
                g.drawString(f, label, x + 10, textY(this, y), 0xFFFFFFFF, false);
                int v = get.getAsInt();
                int tx = trackX(x, w), tw = trackW(w), cy = y + (h - GAP) / 2;
                float t = (v - min) / (float) Math.max(1, max - min);
                Gfx.roundRect(g, tx, cy - 2, tw, 4, 2, 0xFF3A3A48);
                Gfx.roundRect(g, tx, cy - 2, Math.max(4, Math.round(tw * t)), 4, 2, acc());
                Gfx.roundRect(g, tx + Math.round(tw * t) - 3, cy - 5, 6, 10, 3, 0xFFFFFFFF);
                String s = v + suffix;
                g.drawString(f, s, x + w - 10 - f.width(s), textY(this, y), 0xFFDDDDDD, false);
            }

            @Override
            boolean press(double mx, double my, int btn, int x, int w) {
                setFrom(mx, x, w);
                return true;
            }

            @Override
            void drag(double mx, int x, int w) {
                setFrom(mx, x, w);
            }
        };
    }

    /** [-] value [+]; Shift = x10, Ctrl = x100. */
    public static Row stepper(String label, int min, int max, IntSupplier get, IntConsumer set) {
        return new Row() {
            @Override
            void draw(GuiGraphics g, Font f, int x, int y, int w, int mx, int my, boolean hov, float dt) {
                bg(g, x, y, w, h, hov);
                g.drawString(f, label, x + 10, textY(this, y), 0xFFFFFFFF, false);
                int bx = x + w - 122, by = y + 2, bh = h - GAP - 4;
                boolean hm = hov && mx >= bx && mx < bx + 18;
                boolean hp = hov && mx >= bx + 104 && mx < bx + 122;
                Gfx.roundRect(g, bx, by, 18, bh, 4, hm ? 0xFF4A4A60 : 0xFF3A3A48);
                Gfx.roundRect(g, bx + 104, by, 18, bh, 4, hp ? 0xFF4A4A60 : 0xFF3A3A48);
                g.drawCenteredString(f, "-", bx + 9, by + (bh - 8) / 2, 0xFFFFFFFF);
                g.drawCenteredString(f, "+", bx + 113, by + (bh - 8) / 2, 0xFFFFFFFF);
                g.drawCenteredString(f, String.valueOf(get.getAsInt()), bx + 61, by + (bh - 8) / 2, acc());
            }

            @Override
            boolean press(double mx, double my, int btn, int x, int w) {
                int bx = x + w - 122;
                int step = Screen.hasControlDown() ? 100 : (Screen.hasShiftDown() ? 10 : 1);
                int v = get.getAsInt();
                if (mx >= bx && mx < bx + 18) v -= step;
                else if (mx >= bx + 104 && mx < bx + 122) v += step;
                else return true;
                set.accept(Math.max(min, Math.min(max, v)));
                return true;
            }
        };
    }

    /** Hue strip + brightness/white strip. */
    public static Row color(String label, IntSupplier get, IntConsumer set) {
        return new ColorRow(label, get, set);
    }

    /** Color row: top strip = hue, bottom strip = dark -> color -> white. */
    private static final class ColorRow extends Row {
        private final String label;
        private final IntSupplier get;
        private final IntConsumer set;
        private float hue = -1f;
        private boolean upper = true;
        private int rowTop;

        ColorRow(String label, IntSupplier get, IntConsumer set) {
            this.label = label;
            this.get = get;
            this.set = set;
            this.h = 36;
        }

        private int stripX(int x, int w) {
            return x + w - 10 - 150;
        }

        private float lightT(int rgb) {
            float[] hsv = Gfx.toHsv(rgb);
            return hsv[2] < 0.995f ? hsv[2] / 2f : 0.5f + (1f - hsv[1]) / 2f;
        }

        private static int shade(float hh, float t) {
            return t < 0.5f ? Gfx.hsv(hh, 1f, t * 2f) : Gfx.hsv(hh, 1f - (t - 0.5f) * 2f, 1f);
        }

        private void syncHue(int rgb) {
            float[] hsv = Gfx.toHsv(rgb);
            if (hsv[1] > 0.05f && hsv[2] > 0.05f) {
                if (hue < 0 || Math.abs(hsv[0] - hue) > 0.02f) hue = hsv[0];
            } else if (hue < 0) {
                hue = 0f;
            }
        }

        private void apply(double mx, int x, int w) {
            float t = (float) Math.max(0, Math.min(1, (mx - stripX(x, w)) / 150.0));
            int rgb = get.getAsInt();
            syncHue(rgb);
            if (upper) {
                hue = Math.min(0.9999f, t);
                float lt = lightT(rgb);
                set.accept(shade(hue, lt));
            } else {
                set.accept(shade(hue, t));
            }
        }

        @Override
        void draw(GuiGraphics g, Font f, int x, int y, int w, int mx, int my, boolean hov, float dt) {
            rowTop = y;
            bg(g, x, y, w, h, hov);
            int rgb = get.getAsInt();
            syncHue(rgb);
            g.drawString(f, label, x + 10, y + 7, 0xFFFFFFFF, false);
            g.drawString(f, String.format("#%06X", rgb & 0xFFFFFF), x + 10, y + 19, 0xFF999999, false);
            int sx = stripX(x, w);
            Gfx.roundRect(g, sx - 32, y + 5, 22, 22, 5, 0xFF000000 | rgb);
            Gfx.roundOutline(g, sx - 32, y + 5, 22, 22, 5, 0x88FFFFFF);
            int seg = 75, segW = 2;
            for (int i = 0; i < seg; i++) {
                g.fill(sx + i * segW, y + 4, sx + (i + 1) * segW, y + 14, 0xFF000000 | Gfx.hsv(i / (float) seg, 1f, 1f));
                g.fill(sx + i * segW, y + 18, sx + (i + 1) * segW, y + 28, 0xFF000000 | shade(hue, i / (float) seg));
            }
            int hx = sx + Math.round(Math.max(0, hue) * 150);
            g.fill(hx - 1, y + 2, hx + 1, y + 16, 0xFFFFFFFF);
            int lx = sx + Math.round(lightT(rgb) * 150);
            g.fill(lx - 1, y + 16, lx + 1, y + 30, 0xFFFFFFFF);
        }

        @Override
        boolean press(double mx, double my, int btn, int x, int w) {
            if (mx < stripX(x, w) - 4) return true;
            upper = my < rowTop + 16;
            apply(mx, x, w);
            return true;
        }

        @Override
        void drag(double mx, int x, int w) {
            apply(mx, x, w);
        }
    }

    public static Row button(String label, Runnable run) {
        return new Row() {
            @Override
            void draw(GuiGraphics g, Font f, int x, int y, int w, int mx, int my, boolean hov, float dt) {
                anim += ((hov ? 1f : 0f) - anim) * Math.min(1f, dt * 14f);
                Gfx.roundRect(g, x, y, w, h - GAP, 5, Gfx.lerpColor(0x55101018, 0x88303048, anim));
                Gfx.roundOutline(g, x, y, w, h - GAP, 5, Gfx.lerpColor(0x44FFFFFF, acc(), anim));
                g.drawCenteredString(f, label, x + w / 2, textY(this, y), 0xFFFFFFFF);
            }

            @Override
            boolean press(double mx, double my, int btn, int x, int w) {
                run.run();
                return true;
            }
        };
    }
}
