package com.example.rpgmenu;

import com.example.rpgmenu.ui.GlassButton;
import com.example.rpgmenu.ui.ThemeConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Our world creation screen opens first; the vanilla CreateWorldScreen stays alive underneath it
 * (so world type / mod customization / datapacks keep working) and is reachable via "Стандартное меню".
 */
public class CreateWorldHook {
    private static final Set<CreateWorldScreen> HANDLED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<CreateWorldScreen, Button> CREATE = new WeakHashMap<>();

    /** The vanilla "Create New World" button of that screen (null if not found). */
    public static Button createButton(CreateWorldScreen s) {
        return CREATE.get(s);
    }

    @SubscribeEvent
    public void onInit(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof CreateWorldScreen s)) return;

        Button create = null;
        for (GuiEventListener c : s.children()) {
            if (c instanceof Button b && b.getMessage().getContents() instanceof TranslatableContents tc
                    && tc.getKey().equals("selectWorld.create")) {
                create = b;
            }
        }
        CREATE.put(s, create);

        // vanilla footer buttons occupy ~310px in the center; use the free space on the left
        int avail = (s.width - 310) / 2 - 14;
        int bw = Math.max(24, Math.min(130, avail));
        String label = bw >= 100 ? "Наше меню" : "Наше";
        e.addListener(new GlassButton(8, s.height - 26, bw, 20, Component.literal(label),
                () -> Minecraft.getInstance().setScreen(new WorldExtrasScreen(s, true)))
                .slide(0).centered().accent()
                .tip(Component.literal("Понятное меню создания мира: режим, сложность, правила, пресеты, сид")));

        if (ThemeConfig.createWorldFirst && HANDLED.add(s)) {
            Minecraft mc = Minecraft.getInstance();
            mc.tell(() -> {
                if (mc.screen == s) mc.setScreen(new WorldExtrasScreen(s, false));
            });
        }
    }
}
