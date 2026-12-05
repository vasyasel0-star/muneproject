package com.example.rpgmenu;

import com.example.rpgmenu.ui.Backdrop;
import com.example.rpgmenu.ui.ThemeConfig;
import com.example.rpgmenu.ui.Gfx;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = RpgMenuMod.MOD_ID, dist = Dist.CLIENT)
public class RpgMenuMod {
    public static final String MOD_ID = "rpgmenu";

    public RpgMenuMod(IEventBus modBus, ModContainer container) {
        NeoForge.EVENT_BUS.register(this);
        NeoForge.EVENT_BUS.register(new CreateWorldHook());
        NeoForge.EVENT_BUS.register(new com.example.rpgmenu.ui.ButtonSkin());
        NeoForge.EVENT_BUS.register(new ChatTweaks());
        // Mods -> RPG Menu -> Config opens our settings screen
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (modContainer, parent) -> new ThemeSettingsScreen(parent));
    }

    /** Ctrl+K opens the command palette on any menu screen (and on the pause screen in a world). */
    @SubscribeEvent
    public void onKey(ScreenEvent.KeyPressed.Pre event) {
        if ((event.getModifiers() & GLFW.GLFW_MOD_CONTROL) == 0 || event.getKeyCode() != GLFW.GLFW_KEY_K) return;
        Screen s = event.getScreen();
        if (s instanceof PaletteScreen) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && !(s instanceof net.minecraft.client.gui.screens.PauseScreen)) return;
        event.setCanceled(true);
        mc.setScreen(new PaletteScreen(s));
    }

    @SubscribeEvent
    public void onScreenOpening(ScreenEvent.Opening event) {
        Screen next = event.getNewScreen();
        if (next == null) return;
        // exact class match: do not touch subclasses from other mods
        if (next.getClass() == TitleScreen.class) {
            event.setNewScreen(new RpgTitleScreen());
        } else if (next.getClass() == SelectWorldScreen.class) {
            event.setNewScreen(new WorldSelectScreen(event.getCurrentScreen()));
        }
    }

    /** Gives all other out-of-world screens (options, language, create world...) the same background. */
    @SubscribeEvent
    public void onBackground(ScreenEvent.BackgroundRendered event) {
        if (!ThemeConfig.backdropEverywhere) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) return;
        Screen s = event.getScreen();
        if (s instanceof RpgTitleScreen || s instanceof WorldSelectScreen || s instanceof PaletteScreen
                || s instanceof ThemeSettingsScreen || s instanceof WorldExtrasScreen) return;
        int mx = (int) (mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth());
        int my = (int) (mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight());
        Backdrop.render(event.getGuiGraphics(), s.width, s.height, mx, my, false);
    }

    private static final java.util.Set<String> LOADING = java.util.Set.of("LevelLoadingScreen", "ProgressScreen", "ReceivingLevelScreen");

    /**
     * World loading screens paint the stock Minecraft dirt/blur background themselves. They only show a
     * label, so we replace their drawing (logic and ticking stay vanilla) with our backdrop + a progress bar.
     */
    @SubscribeEvent
    public void onRenderPre(ScreenEvent.Render.Pre event) {
        if (!ThemeConfig.backdropEverywhere) return;
        Screen s = event.getScreen();
        if (!LOADING.contains(s.getClass().getSimpleName())) return;
        event.setCanceled(true);

        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = event.getGuiGraphics();
        int w = s.width, h = s.height;
        Backdrop.render(g, w, h, event.getMouseX(), event.getMouseY(), false);

        String text = s.getClass().getSimpleName().equals("ReceivingLevelScreen") ? "Загрузка местности…" : "Загрузка мира…";
        g.drawCenteredString(mc.font, text, w / 2, h / 2 - 14, 0xFFFFFFFF);

        int bw = 180, bh = 6, bx = (w - bw) / 2, by = h / 2 + 2;
        Gfx.roundRect(g, bx, by, bw, bh, Math.min(ThemeConfig.radius, 3), 0x66000000 | ThemeConfig.panel);
        float t = (Util.getMillis() % 1400L) / 1400f;
        int seg = 56;
        int sx = bx + Math.round((bw + seg) * Gfx.outCubic(t)) - seg;
        int x1 = Math.max(bx, sx), x2 = Math.min(bx + bw, sx + seg);
        if (x2 > x1) Gfx.roundRect(g, x1, by, x2 - x1, bh, Math.min(ThemeConfig.radius, 3), ThemeConfig.accentArgb());
        Gfx.roundOutline(g, bx, by, bw, bh, Math.min(ThemeConfig.radius, 3), (ThemeConfig.borderAlpha << 24) | ThemeConfig.border);

        // buttons of the screen (e.g. cancel) keep working
        for (var c : s.children()) {
            if (c instanceof net.minecraft.client.gui.components.AbstractWidget wd) {
                wd.render(g, event.getMouseX(), event.getMouseY(), event.getPartialTick());
            }
        }
    }
}
