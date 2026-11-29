package com.example.rpgmenu;

import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = RpgMenuMod.MOD_ID, dist = Dist.CLIENT)
public class RpgMenuMod {
    public static final String MOD_ID = "rpgmenu";

    public RpgMenuMod(IEventBus modBus, ModContainer container) {
        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onScreenOpening(ScreenEvent.Opening event) {
        // getClass() == TitleScreen.class: do not touch subclasses from other mods
        if (event.getNewScreen() != null && event.getNewScreen().getClass() == TitleScreen.class) {
            event.setNewScreen(new RpgTitleScreen());
        }
    }
}
