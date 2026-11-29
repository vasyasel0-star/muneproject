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

/** Frosted-glass button: eased slide to the right on hover, border color fade, soft hover sound. */
public class GlassButton extends AbstractWidget {
    private static final int ACCENT = 0xFFFFC857;
    private static final int BORDER = 0x55FFFFFF;

    private final Runnable action;
    private int slide = 8;
    private boolean centered = false;
    private boolean accentFill = false;
    private int danger = 0; // 0 = none, otherwise ARGB tint
    private String subtitle;
    private float hover;
    private boolean wasHovered;
    private long last = Util.getMillis();

    public GlassButton(int x, int y, int w, int h, Component label, Runnable action) {
        super(x, y, w, h, label);
        this.action = action;
    }

    public GlassButton slide(int px) { this.slide = px; return this; }
    public GlassButton centered() { this.centered = true; return this; }
    public GlassButton accent() { this.accentFill = true; return this; }
    public GlassButton danger(int argb) { this.danger = argb; return this; }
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
        if (h && !wasHovered) {
            Minecraft.getInstance().getSoundManager()
                    .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.7f, 0.25f));
        }
        wasHovered = h;
        hover = Mth.clamp(hover + (h ? 1 : -1) * dt * 6f, 0f, 1f);
        float e = Gfx.outCubic(hover);

        int ox = getX() + Math.round(slide * e);
        int w = getWidth(), ht = getHeight();

        int fill;
        if (danger != 0) fill = Gfx.lerpColor(0x66000000 | (danger & 0xFFFFFF), 0xAA000000 | (danger & 0xFFFFFF), e);
        else if (accentFill) fill = Gfx.lerpColor(0x99B8860B, 0xCCFFC857, e);
        else fill = Gfx.lerpColor(0x55101018, 0x88202030, e);
        if (!active) fill = 0x44000000;

        Gfx.roundRect(g, ox, getY(), w, ht, 6, fill);
        int borderTarget = danger != 0 ? (0xFF000000 | danger) : ACCENT;
        Gfx.roundOutline(g, ox, getY(), w, ht, 6, Gfx.lerpColor(BORDER, borderTarget, e));

        Font font = Minecraft.getInstance().font;
        int textColor = !active ? 0xFF888888 : (accentFill && e > 0.5f ? 0xFF1A1A1A : 0xFFFFFFFF);
        if (centered) {
            g.drawCenteredString(font, getMessage(), ox + w / 2, getY() + (ht - 8) / 2, textColor);
        } else if (subtitle != null) {
            g.drawString(font, getMessage(), ox + 14, getY() + 8, textColor, false);
            g.drawString(font, subtitle, ox + 14, getY() + 8 + 12, accentFill && e > 0.5f ? 0xFF333333 : 0xFFCCCCCC, false);
        } else {
            g.drawString(font, getMessage(), ox + 14, getY() + (ht - 8) / 2, textColor, false);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {
        defaultButtonNarrationText(out);
    }
}
