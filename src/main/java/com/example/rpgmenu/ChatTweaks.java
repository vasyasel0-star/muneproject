package com.example.rpgmenu;

import com.example.rpgmenu.ui.Gfx;
import com.example.rpgmenu.ui.GlassButton;
import com.example.rpgmenu.ui.ThemeConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Own chat: messages are collected here and drawn by us (the vanilla chat layer is cancelled), the vanilla ChatScreen
 * only provides the input line. Features: time stamps, duplicate collapsing "(x3)", mention marker + sound, fade,
 * scrolling (wheel, PgUp/PgDn), filter all/players/system, Ctrl+click copies a message, clickable links, clear button,
 * unsent text is kept when the chat is closed.
 */
public class ChatTweaks {
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
    private static final String[] FILTERS = {"Все", "Игроки", "Система"};
    private static final int LH = 9, SHOW_MS = 9000, FADE_MS = 1500, MAX_KEEP = 400;

    private static final class Entry {
        Component text;
        String key;
        long time;
        int count = 1;
        boolean player;
    }

    private record Line(FormattedCharSequence seq, Entry entry, float alpha) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final List<Entry> entries = new ArrayList<>();
    private int scroll, filter;
    private String draft = "";
    private boolean sent;

    private Screen btnScreen;
    private final List<GlassButton> buttons = new ArrayList<>();
    private GlassButton filterBtn;

    // panel geometry and lines of the last frame (for clicks)
    private int pX, pTop, pW, pBottom;
    private final List<int[]> hitY = new ArrayList<>();
    private final List<Line> hitLines = new ArrayList<>();

    // ---------------------------------------------------------------- incoming messages

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent e) {
        if (e instanceof ClientChatReceivedEvent.System sys && sys.isOverlay()) return; // action bar stays as is
        Component m = e.getMessage();
        if (ThemeConfig.chatHideJoin && m.getContents() instanceof TranslatableContents tc && tc.getKey().startsWith("multiplayer.player.")) {
            e.setCanceled(true);
            return;
        }
        String raw = m.getString();
        boolean player = !(e instanceof ClientChatReceivedEvent.System) || raw.startsWith("<");

        MutableComponent out = Component.empty();
        if (ThemeConfig.chatTime) {
            out.append(Component.literal("[" + LocalTime.now().format(HM) + "] ").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (ThemeConfig.chatMention && player && mentioned(raw)) {
            out.append(Component.literal("@ ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 1.6f, 0.5f));
        }
        out.append(m);

        if (!ThemeConfig.chatCustom) {
            e.setMessage(out);
            return;
        }
        long now = Util.getMillis();
        Entry last = entries.isEmpty() ? null : entries.get(entries.size() - 1);
        if (last != null && last.key.equals(raw)) {
            last.count++;
            last.time = now;
        } else {
            Entry en = new Entry();
            en.text = out;
            en.key = raw;
            en.time = now;
            en.player = player;
            entries.add(en);
            if (entries.size() > MAX_KEEP) entries.remove(0);
        }
        e.setCanceled(true); // vanilla chat does not get it, we draw it ourselves
    }

    private boolean mentioned(String s) {
        if (mc.player == null) return false;
        String body = s;
        if (s.startsWith("<")) {
            int gt = s.indexOf('>');
            if (gt > 0) body = s.substring(gt + 1);
        }
        String name = mc.player.getGameProfile().getName();
        return !name.isEmpty() && body.toLowerCase().contains(name.toLowerCase());
    }

    // ---------------------------------------------------------------- drawing

    private boolean pass(Entry en) {
        return filter == 0 || (filter == 1) == en.player;
    }

    private Component shown(Entry en) {
        if (en.count <= 1) return en.text;
        return Component.empty().append(en.text).append(Component.literal(" (x" + en.count + ")").withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent
    public void onLayer(RenderGuiLayerEvent.Pre e) {
        if (!ThemeConfig.chatCustom || !e.getName().equals(VanillaGuiLayers.CHAT)) return;
        e.setCanceled(true);
        draw(e.getGuiGraphics());
    }

    private void draw(GuiGraphics g) {
        Font font = mc.font;
        boolean open = mc.screen instanceof ChatScreen;
        int sw = g.guiWidth(), sh = g.guiHeight();
        int wrap = Math.max(100, Math.round(sw * ThemeConfig.chatWidth / 100f));
        int maxLines = ThemeConfig.chatLines;
        long now = Util.getMillis();

        List<Line> all = new ArrayList<>(); // newest first
        for (int i = entries.size() - 1; i >= 0 && all.size() < scroll + maxLines; i--) {
            Entry en = entries.get(i);
            long age = now - en.time;
            if (!open && age >= SHOW_MS) break;
            if (!pass(en)) continue;
            float a = open || age < SHOW_MS - FADE_MS ? 1f : 1f - (age - (SHOW_MS - FADE_MS)) / (float) FADE_MS;
            List<FormattedCharSequence> ls = font.split(shown(en), wrap);
            for (int j = ls.size() - 1; j >= 0; j--) all.add(new Line(ls.get(j), en, a));
        }
        scroll = Math.max(0, Math.min(scroll, all.size() - maxLines));
        int from = scroll, to = Math.min(all.size(), scroll + maxLines);
        hitY.clear();
        hitLines.clear();
        if (to <= from) {
            pW = 0;
            return;
        }
        int n = to - from;
        int base = sh - (open ? 18 : 40);
        int x = 4;
        pX = x - 3;
        pW = wrap + 6;
        pBottom = base + 2;
        pTop = base - n * LH - 2;
        float maxA = 0f;
        for (int k = from; k < to; k++) maxA = Math.max(maxA, all.get(k).alpha());
        int mode = ThemeConfig.chatBg;
        if (mode < 2) {
            int alpha = Math.round((mode == 0 ? 0x78 : 0x34) * maxA);
            Gfx.roundRect(g, pX, pTop, pW, pBottom - pTop, Math.min(ThemeConfig.radius, 6), (alpha << 24) | (ThemeConfig.panel & 0xFFFFFF));
        }
        for (int k = from; k < to; k++) {
            Line ln = all.get(k);
            int y = base - (k - from + 1) * LH;
            int a = Math.round(255 * ln.alpha());
            if (a < 8) continue;
            g.drawString(font, ln.seq(), x, y + 1, (a << 24) | 0xFFFFFF, true);
            hitY.add(new int[] {y});
            hitLines.add(ln);
        }
        if (open && scroll > 0) {
            String t = "прокрутка: " + scroll;
            g.drawString(font, t, pX + pW - font.width(t) - 3, pTop - 10, ThemeConfig.accentArgb(), true);
        }
    }

    // ---------------------------------------------------------------- chat screen: input, buttons, draft

    private static EditBox input(Screen s) {
        for (GuiEventListener c : s.children()) if (c instanceof EditBox eb) return eb;
        return null;
    }

    @SubscribeEvent
    public void onInit(ScreenEvent.Init.Post e) {
        Screen s = e.getScreen();
        if (!(s instanceof ChatScreen)) return;
        EditBox eb = input(s);
        if (eb != null && !draft.isEmpty() && (eb.getValue().isEmpty() || eb.getValue().equals("/"))) {
            eb.setValue(draft); // text that was typed before the chat was closed
        }
        buttons.clear();
        btnScreen = null;
        if (!ThemeConfig.chatFrame) return;
        int y = s.height - 34, wc = 40, wl = 62, wf = 86;
        GlassButton cfg = new GlassButton(s.width - 4 - wc, y, wc, 16, Component.literal("Чат"),
                () -> mc.setScreen(ThemeSettingsScreen.forChat(s)), true)
                .slide(0).centered().tip(Component.literal("Настройки чата"));
        GlassButton clear = new GlassButton(s.width - 8 - wc - wl, y, wl, 16, Component.literal("Очистить"), () -> {
            entries.clear();
            scroll = 0;
            mc.gui.getChat().clearMessages(false);
            refocus(s);
        }, true).slide(0).centered().danger(0xB03030).tip(Component.literal("Очистить окно чата (история ввода остаётся)"));
        filterBtn = new GlassButton(s.width - 12 - wc - wl - wf, y, wf, 16, Component.literal("Показ: " + FILTERS[filter]), () -> {
            filter = (filter + 1) % FILTERS.length;
            scroll = 0;
            filterBtn.setMessage(Component.literal("Показ: " + FILTERS[filter]));
            refocus(s);
        }, true).slide(0).centered().tip(Component.literal("Фильтр: все сообщения, только игроки, только системные"));
        buttons.add(cfg);
        buttons.add(clear);
        buttons.add(filterBtn);
        btnScreen = s;
        for (GlassButton b : buttons) e.addListener(b);
    }

    private static void refocus(Screen s) {
        EditBox eb = input(s);
        if (eb != null) {
            eb.setFocused(true);
            s.setFocused(eb);
        }
    }

    @SubscribeEvent
    public void onClosing(ScreenEvent.Closing e) {
        Screen s = e.getScreen();
        if (!(s instanceof ChatScreen)) return;
        EditBox eb = input(s);
        draft = sent || eb == null ? "" : eb.getValue();
        sent = false;
        scroll = 0;
    }

    @SubscribeEvent
    public void onKey(ScreenEvent.KeyPressed.Pre e) {
        if (!(e.getScreen() instanceof ChatScreen)) return;
        int k = e.getKeyCode();
        if (k == GLFW.GLFW_KEY_ENTER || k == GLFW.GLFW_KEY_KP_ENTER) {
            EditBox eb = input(e.getScreen());
            if (eb != null && !eb.getValue().isEmpty()) sent = true;
        } else if (ThemeConfig.chatCustom && (k == GLFW.GLFW_KEY_PAGE_UP || k == GLFW.GLFW_KEY_PAGE_DOWN)) {
            int step = Math.max(1, ThemeConfig.chatLines - 1);
            scroll = Math.max(0, scroll + (k == GLFW.GLFW_KEY_PAGE_UP ? step : -step));
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onScroll(ScreenEvent.MouseScrolled.Pre e) {
        if (!ThemeConfig.chatCustom || !(e.getScreen() instanceof ChatScreen)) return;
        double dy = e.getScrollDeltaY();
        if (dy == 0) return;
        scroll = Math.max(0, scroll + (int) Math.signum(dy) * (Screen.hasShiftDown() ? 7 : 3));
        e.setCanceled(true);
    }

    @SubscribeEvent
    public void onClick(ScreenEvent.MouseButtonPressed.Pre e) {
        Screen s = e.getScreen();
        if (!ThemeConfig.chatCustom || !(s instanceof ChatScreen) || e.getButton() != 0 || pW <= 0) return;
        double mx = e.getMouseX(), my = e.getMouseY();
        if (s == btnScreen) for (GlassButton b : buttons) if (b.isMouseOver(mx, my)) return;
        if (mx < pX || mx > pX + pW || my < pTop || my > pBottom) return;
        for (int i = 0; i < hitY.size(); i++) {
            int y = hitY.get(i)[0];
            if (my >= y && my < y + LH) {
                Line ln = hitLines.get(i);
                if (Screen.hasControlDown()) {
                    mc.keyboardHandler.setClipboard(ln.entry().key);
                    e.setCanceled(true);
                    return;
                }
                Style st = mc.font.getSplitter().componentStyleAtWidth(ln.seq(), (int) mx - 4);
                if (st != null && s.handleComponentClicked(st)) e.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public void onScreenPost(ScreenEvent.Render.Post e) {
        Screen s = e.getScreen();
        if (!(s instanceof ChatScreen) || !ThemeConfig.chatFrame) return;
        GuiGraphics g = e.getGuiGraphics();
        Font font = mc.font;
        EditBox eb = input(s);
        int x = 2, y = s.height - 14, w = s.width - 4, h = 12;
        boolean focus = eb != null && eb.isFocused();
        int col = focus ? ThemeConfig.accentArgb() : ((Math.max(60, ThemeConfig.borderAlpha) << 24) | ThemeConfig.border);
        Gfx.roundOutline(g, x, y, w, h, Math.min(ThemeConfig.radius, 6), col);
        if (eb != null && !eb.getValue().isEmpty()) {
            int len = eb.getValue().length();
            String cnt = len + "/256";
            g.drawString(font, cnt, x + w - font.width(cnt) - 5, y + 2, len > 230 ? 0xFFE06060 : 0xFF888888, false);
        }
        if (s == btnScreen) {
            for (GlassButton b : buttons) b.render(g, e.getMouseX(), e.getMouseY(), e.getPartialTick());
        }
    }
}
