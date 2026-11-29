package com.example.rpgmenu;

import com.example.rpgmenu.ui.GlassButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Adds a "Доп. настройки" button to the vanilla Create World screen. The vanilla screen itself is not
 * replaced, so every mod's world type / customize button (Lost Cities etc.) keeps working.
 */
public class CreateWorldHook {
    @SubscribeEvent
    public void onInit(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof CreateWorldScreen s)) return;
        // vanilla footer buttons occupy ~310px in the center; use the free space on the left
        int avail = (s.width - 310) / 2 - 14;
        int bw = Math.max(24, Math.min(130, avail));
        String label = bw >= 100 ? "Доп. настройки" : "Доп.";
        e.addListener(new GlassButton(8, s.height - 26, bw, 20, Component.literal(label),
                () -> Minecraft.getInstance().setScreen(new WorldExtrasScreen(s)))
                .slide(0).centered().accent()
                .tip(Component.literal("Правила игры, пресеты, сид, режим — как на Bedrock")));
    }
}
