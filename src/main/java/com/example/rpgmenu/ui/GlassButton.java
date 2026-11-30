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

    public GlassButton(int x, int y, int w, int h, Component label, Runnable action) {
        super(x, y, w, h, label);
        this.action = action;
    }

    /** Text follows the "button size" setting (80..120 %). */
    public GlassButton scaled() { this.textScale = Mth.clamp(ThemeConfig.buttonScale / 100f, 0.8f, 1.2f); return this; }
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
        int r = ThemeConfig.radius;

        int acc = ThemeConfig.accent;
        int baseA = Mth.clamp(ThemeConfig.fillAlpha, 0, 255);
        int fill;
        if (danger != 0) {
            fill = Gfx.lerpColor(0x66000000 | danger, 0xAA000000 | danger, e);
        } else if (accentFill) {
            fill = Gfx.lerpColor(0x99000000 | Gfx.scale(acc, 0.7f), 0xCC000000 | acc, e);
        } else {
            fill = Gfx.lerpColor((baseA << 24) | ThemeConfig.panel,
                    (Math.min(255, baseA + 50) << 24) | Gfx.brighten(ThemeConfig.panel, 16), e);
        }
        if (!active) fill = 0x44000000;

        Gfx.roundRect(g, ox, getY(), w, ht, r, fill);
        int idle = (Mth.clamp(ThemeConfig.borderAlpha, 0, 255) << 24) | ThemeConfig.border;
        int target = danger != 0 ? (0xFF000000 | danger) : (0xFF000000 | acc);
        Gfx.roundOutline(g, ox, getY(), w, ht, r, Gfx.lerpColor(idle, target, e));

        if (ThemeConfig.liquid && active) {
            // "liquid glass": specular top highlight, soft inner glow, bright rim
            int ia = Math.round(0x50 + 0x30 * e);
            g.fillGradient(ox + r, getY() + 1, ox + w - r, getY() + ht / 2, (ia << 24) | 0xFFFFFF, 0x00FFFFFF);
            g.fill(ox + r, getY() + 1, ox + w - r, getY() + 2, 0x90FFFFFF);
            g.fillGradient(ox + r, getY() + ht - 1 - ht / 4, ox + w - r, getY() + ht - 1, 0x00FFFFFF, 0x28FFFFFF);
        }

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
