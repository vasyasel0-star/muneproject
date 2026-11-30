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

        // vanilla footer buttons occupy ~310px in the center: use the free space at the bottom left,
        // on narrow windows put the button in the top left corner instead
        int avail = (s.width - 310) / 2 - 14;
        int bx, by, bw;
        if (avail >= 110) {
            bw = Math.min(150, avail);
            bx = 8;
            by = s.height - 28;
        } else {
            bw = 130;
            bx = 6;
            by = 6;
        }
        e.addListener(new GlassButton(bx, by, bw, 22, Component.literal("Новое меню мира"),
                () -> Minecraft.getInstance().setScreen(new WorldExtrasScreen(s, true)))
                .slide(0).centered().accent()
                .tip(Component.literal("Меню создания мира в стиле Bedrock: режим, сложность, правила, пресеты, сид")));

        if (ThemeConfig.createWorldFirst && HANDLED.add(s)) {
            Minecraft mc = Minecraft.getInstance();
            mc.tell(() -> {
                if (mc.screen == s) mc.setScreen(new WorldExtrasScreen(s, false));
            });
        }
    }
}
