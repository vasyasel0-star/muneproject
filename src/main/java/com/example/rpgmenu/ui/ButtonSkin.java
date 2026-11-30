package com.example.rpgmenu.ui;

import com.example.rpgmenu.RpgTitleScreen;
import com.example.rpgmenu.ThemeSettingsScreen;
import com.example.rpgmenu.WorldExtrasScreen;
import com.example.rpgmenu.WorldSelectScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Paints vanilla buttons (pause menu, options, other mods' screens) in the current theme colors.
 * Vanilla sprites are static textures and cannot follow the theme, so the button is redrawn over itself.
 */
public class ButtonSkin {
    @SubscribeEvent
    public void onRender(ScreenEvent.Render.Post e) {
        if (!ThemeConfig.themeVanillaButtons) return;
        Screen s = e.getScreen();
        if (s instanceof RpgTitleScreen || s instanceof WorldSelectScreen
                || s instanceof ThemeSettingsScreen || s instanceof WorldExtrasScreen) return;
        GuiGraphics g = e.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        for (GuiEventListener c : s.children()) {
            if (!(c instanceof AbstractButton b)) continue;
            if (!(b instanceof Button) && !(b instanceof CycleButton<?>)) continue;
            if (!b.visible || b.getWidth() < 10) continue;
            String name = b.getClass().getSimpleName();
            if (name.contains("Icon") || name.contains("Image") || name.contains("PlainText")) continue;
            String text = b.getMessage().getString();
            if (text.isEmpty()) {
                int rr = Math.min(ThemeConfig.radius, b.getHeight() / 2);
                Gfx.roundOutline(g, b.getX(), b.getY(), b.getWidth(), b.getHeight(), rr,
                        b.isHoveredOrFocused() ? ThemeConfig.accentArgb() : (Math.max(90, ThemeConfig.borderAlpha) << 24) | ThemeConfig.border);
                continue;
            }

            boolean hov = b.active && b.isHoveredOrFocused();
            int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight();
            int r = Math.min(ThemeConfig.radius, h / 2);
            int base = 0xFF000000 | (hov ? Gfx.brighten(ThemeConfig.panel, 22) : Gfx.brighten(ThemeConfig.panel, 6));
            if (!b.active) base = 0xFF000000 | Gfx.scale(ThemeConfig.panel, 0.7f);
            Gfx.roundRect(g, x, y, w, h, r, base);
            int idle = (Math.max(90, ThemeConfig.borderAlpha) << 24) | ThemeConfig.border;
            Gfx.roundOutline(g, x, y, w, h, r, hov ? ThemeConfig.accentArgb() : idle);
            int color = !b.active ? 0xFF888888 : hov ? ThemeConfig.accentArgb() : 0xFFFFFFFF;
            g.drawCenteredString(font, b.getMessage(), x + w / 2, y + (h - 8) / 2, color);
        }
    }
}
