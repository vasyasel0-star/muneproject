package com.example.rpgmenu.ui;

import net.minecraft.client.gui.GuiGraphics;

/** All button looks in one place. Used by GlassButton, skinned vanilla buttons and the layout editor. */
public final class ButtonStyles {
    public static final String[] NAMES = {"Стекло", "Классика Minecraft", "Bedrock", "Плоский", "Контур", "Неон",
            "Ретро-тень", "Жидкое стекло", "Капсула", "Тёмный металл", "Градиент", "Пиксели", "Подчёркивание"};

    private ButtonStyles() {}

    private static int a(int alpha, int rgb) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    /** e = hover amount 0..1. danger = rgb of a red button (0 = none). */
    public static void draw(GuiGraphics g, int x, int y, int w, int h, float e, boolean active, boolean accentFill, int danger) {
        draw(g, x, y, w, h, e, active, accentFill, danger, -1);
    }

    /** styleOverride: -1 = global style from the theme, otherwise the index in NAMES. */
    public static void draw(GuiGraphics g, int x, int y, int w, int h, float e, boolean active, boolean accentFill, int danger, int styleOverride) {
        int acc = ThemeConfig.accent, panel = ThemeConfig.panel;
        int baseA = Math.max(0, Math.min(255, ThemeConfig.fillAlpha));
        int idleBorder = (Math.max(0, Math.min(255, ThemeConfig.borderAlpha)) << 24) | ThemeConfig.border;
        int tint = danger != 0 ? danger : accentFill ? acc : 0;
        int r = ThemeConfig.radius;
        int style = styleOverride >= 0 && styleOverride < NAMES.length ? styleOverride : ThemeConfig.buttonStyle;
        int borderTarget = 0xFF000000 | (danger != 0 ? danger : acc);

        switch (style) {
            case 1 -> { // classic Minecraft: square, bevel
                int base = Gfx.lerpColor(0xFF6C6C6C, 0xFF7C7C95, e);
                if (tint != 0) base = Gfx.lerpColor(base, 0xFF000000 | tint, 0.45f);
                if (!active) base = 0xFF3A3A3A;
                g.fill(x, y, x + w, y + h, 0xFF000000);
                g.fill(x + 1, y + 1, x + w - 1, y + h - 1, base);
                g.fill(x + 1, y + 1, x + w - 1, y + 3, active ? 0xFFA8A8A8 : 0xFF555555);
                g.fill(x + 1, y + 1, x + 3, y + h - 1, active ? 0xFF9A9A9A : 0xFF4D4D4D);
                g.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, 0xFF3E3E3E);
                g.fill(x + w - 3, y + 1, x + w - 1, y + h - 1, 0xFF444444);
                if (e > 0.5f && active) Gfx.roundOutline(g, x, y, w, h, 0, 0xFFFFFFFF);
            }
            case 2 -> { // Bedrock: flat stone with light top and dark bottom
                int base = tint != 0 ? Gfx.lerpColor(0xFF3C8527, 0xFF000000 | tint, danger != 0 ? 1f : 0.0f) : 0xFF6B6B6B;
                if (accentFill && danger == 0) base = 0xFF3C8527;
                if (e > 0.5f) base = Gfx.brighten(base & 0xFFFFFF, 14) | 0xFF000000;
                if (!active) base = 0xFF404040;
                g.fill(x, y, x + w, y + h, 0xFF1E1E1F);
                g.fill(x + 1, y + 1, x + w - 1, y + h - 1, base);
                g.fill(x + 1, y + 1, x + w - 1, y + 3, 0xFF000000 | Gfx.brighten(base & 0xFFFFFF, 40));
                g.fill(x + 1, y + h - 4, x + w - 1, y + h - 1, 0xFF000000 | Gfx.scale(base & 0xFFFFFF, 0.55f));
            }
            case 3 -> { // flat, no border
                int c = Gfx.lerpColor(a(Math.max(baseA, 150), Gfx.brighten(panel, 10)), a(240, Gfx.brighten(panel, 30)), e);
                if (tint != 0) c = Gfx.lerpColor(a(0xCC, Gfx.scale(tint, 0.7f)), a(0xFF, tint), e);
                if (!active) c = 0x44000000;
                Gfx.roundRect(g, x, y, w, h, r, c);
            }
            case 4 -> { // outline only
                int col = tint != 0 ? 0xFF000000 | tint : Gfx.lerpColor(idleBorder, 0xFF000000 | acc, e);
                Gfx.roundRect(g, x, y, w, h, r, a(Math.round(0x10 + 0x50 * e), tint != 0 ? tint : acc));
                Gfx.roundOutline(g, x, y, w, h, r, active ? col : 0x55FFFFFF);
            }
            case 5 -> { // neon glow
                int col = 0xFF000000 | (tint != 0 ? tint : acc);
                Gfx.roundRect(g, x, y, w, h, r, a(0xDD, Gfx.scale(panel, 0.6f)));
                if (active) {
                    Gfx.roundOutline(g, x - 2, y - 2, w + 4, h + 4, r + 2, (col & 0xFFFFFF) | (Math.round(0x18 + 0x30 * e) << 24));
                    Gfx.roundOutline(g, x - 1, y - 1, w + 2, h + 2, r + 1, (col & 0xFFFFFF) | (Math.round(0x40 + 0x50 * e) << 24));
                }
                Gfx.roundOutline(g, x, y, w, h, r, active ? Gfx.lerpColor(Gfx.lerpColor(col, 0xFF000000, 0.35f), col, e) : 0x55FFFFFF);
            }
            case 6 -> { // retro hard shadow
                int c = tint != 0 ? 0xFF000000 | Gfx.scale(tint, 0.8f + 0.2f * e) : 0xFF000000 | Gfx.brighten(panel, Math.round(14 + 18 * e));
                if (!active) c = 0xFF2A2A2A;
                int o = e > 0.5f ? 1 : 0;
                g.fill(x + 3, y + 3, x + w + 1, y + h + 1, 0x99000000);
                g.fill(x - o, y - o, x + w - 2 - o, y + h - 2 - o, 0xFF000000 | acc);
                g.fill(x + 1 - o, y + 1 - o, x + w - 3 - o, y + h - 3 - o, c);
            }
            case 9 -> { // dark metal: dark body, thin accent line at the bottom
                int c = Gfx.lerpColor(0xFF1B1D22, 0xFF2A2D35, e);
                if (tint != 0) c = Gfx.lerpColor(0xFF000000 | Gfx.scale(tint, 0.5f), 0xFF000000 | Gfx.scale(tint, 0.75f), e);
                if (!active) c = 0xFF15161A;
                int rr = Math.min(r, 6);
                Gfx.roundRect(g, x, y, w, h, rr, c);
                Gfx.roundOutline(g, x, y, w, h, rr, active ? Gfx.lerpColor(0xFF3A3E48, 0xFF000000 | acc, e) : 0xFF2A2C30);
                if (active) g.fill(x + rr, y + h - 2, x + w - rr, y + h - 1, a(Math.round(0x60 + 0x9F * e), acc));
            }
            case 10 -> { // vertical gradient
                int top = tint != 0 ? 0xFF000000 | Gfx.scale(tint, 0.95f) : 0xFF000000 | Gfx.brighten(panel, Math.round(34 + 20 * e));
                int bot = tint != 0 ? 0xFF000000 | Gfx.scale(tint, 0.55f) : 0xFF000000 | Gfx.scale(panel, 0.8f);
                if (!active) { top = 0xFF2A2A2E; bot = 0xFF1A1A1D; }
                int rr = Math.min(r, h / 2);
                Gfx.roundRect(g, x, y, w, h, rr, 0xFF000000 | Gfx.scale(panel, 0.8f));
                g.fillGradient(x + rr / 2, y + 1, x + w - rr / 2, y + h - 1, top, bot);
                Gfx.roundOutline(g, x, y, w, h, rr, active ? Gfx.lerpColor(idleBorder, borderTarget, e) : 0x55FFFFFF);
            }
            case 11 -> { // pixel: notched corners
                int c = tint != 0 ? 0xFF000000 | Gfx.scale(tint, 0.75f + 0.25f * e) : 0xFF000000 | Gfx.brighten(panel, Math.round(16 + 20 * e));
                if (!active) c = 0xFF26262A;
                int bc = active ? Gfx.lerpColor(idleBorder | 0xFF000000, borderTarget, e) : 0xFF3A3A3E;
                g.fill(x + 2, y, x + w - 2, y + h, bc);
                g.fill(x, y + 2, x + w, y + h - 2, bc);
                g.fill(x + 3, y + 1, x + w - 3, y + h - 1, c);
                g.fill(x + 1, y + 3, x + w - 1, y + h - 3, c);
            }
            case 12 -> { // underline: transparent, line grows on hover
                int col = 0xFF000000 | (danger != 0 ? danger : acc);
                Gfx.roundRect(g, x, y, w, h, Math.min(r, 6), a(Math.round(0x14 + 0x30 * e), tint != 0 ? tint : 0xFFFFFF));
                int lw = Math.round(w * (0.25f + 0.75f * e));
                if (active) g.fill(x + (w - lw) / 2, y + h - 2, x + (w + lw) / 2, y + h - 1, col);
            }
            default -> { // 0 glass, 7 liquid glass, 8 capsule
                int rr = style == 8 ? h / 2 : r;
                int fill;
                if (danger != 0) fill = Gfx.lerpColor(0x66000000 | danger, 0xAA000000 | danger, e);
                else if (accentFill) fill = Gfx.lerpColor(0x99000000 | Gfx.scale(acc, 0.7f), 0xCC000000 | acc, e);
                else fill = Gfx.lerpColor((baseA << 24) | panel, (Math.min(255, baseA + 50) << 24) | Gfx.brighten(panel, 16), e);
                if (!active) fill = 0x44000000;
                Gfx.roundRect(g, x, y, w, h, rr, fill);
                Gfx.roundOutline(g, x, y, w, h, rr, Gfx.lerpColor(idleBorder, borderTarget, e));
                if ((ThemeConfig.liquid || style == 7) && active) Gfx.liquidGloss(g, x, y, w, h, rr, e);
            }
        }
    }
}
