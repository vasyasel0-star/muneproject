package com.example.rpgmenu;

import com.example.rpgmenu.ui.Backdrop;
import com.example.rpgmenu.ui.ThemeConfig;
import net.minecraft.client.Minecraft;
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

@Mod(value = RpgMenuMod.MOD_ID, dist = Dist.CLIENT)
public class RpgMenuMod {
    public static final String MOD_ID = "rpgmenu";

    public RpgMenuMod(IEventBus modBus, ModContainer container) {
        NeoForge.EVENT_BUS.register(this);
        NeoForge.EVENT_BUS.register(new CreateWorldHook());
        NeoForge.EVENT_BUS.register(new com.example.rpgmenu.ui.ButtonSkin());
        // Mods -> RPG Menu -> Config opens our settings screen
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (modContainer, parent) -> new ThemeSettingsScreen(parent));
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
        if (s instanceof RpgTitleScreen || s instanceof WorldSelectScreen
                || s instanceof ThemeSettingsScreen || s instanceof WorldExtrasScreen) return;
        int mx = (int) (mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth());
        int my = (int) (mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight());
        Backdrop.render(event.getGuiGraphics(), s.width, s.height, mx, my, false);
    }
}
