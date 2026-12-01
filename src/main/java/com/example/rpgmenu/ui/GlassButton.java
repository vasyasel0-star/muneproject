package com.example.rpgmenu.ui;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/** Frosted-glass button: eased slide on hover, border color fade, soft hover sound. Colors come from ThemeConfig. */
public class GlassButton extends AbstractWidget {
    private final Runnable action;
    private int slide = -1; // -1 = use ThemeConfig.slide
    private boolean centered = false;
    private boolean accentFill = false;
    private int danger = 0;
    private String subtitle;
    private float textScale = 1f;
    private float hover;
    private boolean wasHovered;
    private long last = Util.getMillis();

    /** Normal button: follows the global "button size" setting (it shrinks around the center of the box it was given). */
    public GlassButton(int x, int y, int w, int h, Component label, Runnable action) {
        this(x, y, w, h, label, action, false);
    }

    /** raw = true: exactly the given rectangle, no automatic scaling (the caller already applied the size setting). */
    public GlassButton(int x, int y, int w, int h, Component label, Runnable action, boolean raw) {
        super(raw ? x : fit(x, y, w, h)[0], raw ? y : fit(x, y, w, h)[1],
                raw ? w : fit(x, y, w, h)[2], raw ? h : fit(x, y, w, h)[3], label);
        this.action = action;
        if (!raw) this.textScale = Mth.clamp(Math.min(1f, ThemeConfig.bs()), 0.75f, 1f);
    }

    private static int[] fit(int x, int y, int w, int h) {
        float k = Math.min(1f, ThemeConfig.bs());
        if (k >= 0.999f) return new int[] {x, y, w, h};
        int nw = Math.max(Math.min(w, 20), Math.round(w * k));
        int nh = Math.max(Math.min(h, 14), Math.round(h * k));
        return new int[] {x + (w - nw) / 2, y + (h - nh) / 2, nw, nh};
    }

    /** Text follows the "button size" setting (80..120 %). */
    public GlassButton scaled() { this.textScale = Mth.clamp(ThemeConfig.buttonScale / 100f, 0.75f, 1.2f); return this; }
    public GlassButton slide(int px) { this.slide = px; return this; }
    public GlassButton centered() { this.centered = true; return this; }
    public GlassButton accent() { this.accentFill = true; return this; }
    public GlassButton danger(int rgb) { this.danger = rgb; return this; }
    public GlassButton tip(Component c) { setTooltip(Tooltip.create(c)); return this; }
    public void setSubtitle(String s) { this.subtitle = s; }

    @Override
    public void onClick(double mx, double my) {
        if (active) action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float partial) {
        long now = Util.getMillis();
        float dt = Math.min((now - last) / 1000f, 0.1f);
        last = now;

        boolean h = active && isHoveredOrFocused();
        if (h && !wasHovered && ThemeConfig.hoverSound) {
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.7f, 0.25f));
        }
        wasHovered = h;
        hover = Mth.clamp(hover + (h ? 1 : -1) * dt * 6f, 0f, 1f);
        float e = Gfx.outCubic(hover);

        int sl = slide < 0 ? ThemeConfig.slide : slide;
        int ox = getX() + Math.round(sl * e);
        int w = getWidth(), ht = getHeight();
        ButtonStyles.draw(g, ox, getY(), w, ht, e, active, accentFill, danger);

        Font font = Minecraft.getInstance().font;
        int textColor = !active ? 0xFF888888 : (accentFill && e > 0.5f ? 0xFF1A1A1A : 0xFFFFFFFF);
        float ts = textScale;
        g.pose().pushPose();
        if (centered) {
            float tw = font.width(getMessage()) * ts;
            g.pose().translate(ox + (w - tw) / 2f, getY() + (ht - 8 * ts) / 2f, 0);
            g.pose().scale(ts, ts, 1f);
            g.drawString(font, getMessage(), 0, 0, textColor, false);
        } else if (subtitle != null) {
            float lh = 12 * ts;
            float top = getY() + (ht - (8 * ts + lh)) / 2f;
            g.pose().translate(ox + 14 * ts, top, 0);
            g.pose().scale(ts, ts, 1f);
            g.drawString(font, getMessage(), 0, 0, textColor, false);
            g.drawString(font, subtitle, 0, 12, accentFill && e > 0.5f ? 0xFF333333 : 0xFFCCCCCC, false);
        } else {
            g.pose().translate(ox + 14 * ts, getY() + (ht - 8 * ts) / 2f, 0);
            g.pose().scale(ts, ts, 1f);
            g.drawString(font, getMessage(), 0, 0, textColor, false);
        }
        g.pose().popPose();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
