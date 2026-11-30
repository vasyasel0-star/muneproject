package com.example.rpgmenu;

import com.example.rpgmenu.ui.Backdrop;
import com.example.rpgmenu.ui.Gfx;
import com.example.rpgmenu.ui.GlassButton;
import com.example.rpgmenu.ui.OptionList;
import com.example.rpgmenu.ui.ThemeConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.Mth;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Bedrock-style extra options for world creation. It works directly on the UI state of the vanilla
 * CreateWorldScreen, so the vanilla screen (and every mod button on it: world type, Lost Cities
 * customization, datapacks...) stays untouched and keeps working.
 */
public class WorldExtrasScreen extends Screen {
    private static final String[] TABS = {"Основное", "Правила игры", "Пресеты"};
    private static final SelectedGameMode[] MODES = {SelectedGameMode.SURVIVAL, SelectedGameMode.CREATIVE, SelectedGameMode.HARDCORE};
    private static final String[] MODE_NAMES = {"Выживание", "Творчество", "Хардкор"};
    private static final String[] DIFF_NAMES = {"Мирная", "Лёгкая", "Нормальная", "Сложная"};

    private static int page = 0;

    private record Preset(String name, String desc, Runnable apply) {}

    private final CreateWorldScreen parent;
    private final WorldCreationUiState st;
    private final Minecraft mc = Minecraft.getInstance();
    private final OptionList list = new OptionList();
    private EditBox nameBox, seedBox;
    private int listX, listY, listW, listH;

    /** true = opened from the vanilla screen's button, so Esc just goes back there. */
    private final boolean fromVanilla;

    public WorldExtrasScreen(CreateWorldScreen parent, boolean fromVanilla) {
        super(Component.literal("Создание мира"));
        this.parent = parent;
        this.fromVanilla = fromVanilla;
        this.st = parent.getUiState();
    }

    // ---------- layout (Bedrock-style: card + tabs on the left, settings panel on the right) ----------

    private static final int SIDE_W = 150, TOP = 38, MARGIN = 14;
    private int x0, panelX, panelW, panelY, panelH;

    @Override
    protected void init() {
        int total = Math.min(width - 24, 660);
        x0 = (width - total) / 2;
        panelX = x0 + SIDE_W + 10;
        panelW = total - SIDE_W - 10;
        panelY = TOP;
        panelH = Math.max(80, height - TOP - MARGIN);

        // back arrow
        addRenderableWidget(new GlassButton(x0, 10, 74, 20, Component.literal("‹ Назад"), this::onClose)
                .slide(0).centered().tip(Component.literal("Выйти из создания мира")));

        // vertical tabs under the world card
        int ty = TOP + 74;
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            GlassButton b = new GlassButton(x0, ty + i * 26, SIDE_W, 22, Component.literal(TABS[i]), () -> {
                page = idx;
                rebuildWidgets();
            }).slide(0);
            if (i == page) b.accent();
            addRenderableWidget(b);
        }

        // bottom of the sidebar: standard menu + the big Create button
        int createY = height - MARGIN - 32;
        addRenderableWidget(new GlassButton(x0, createY - 28, SIDE_W, 22, Component.literal("Стандартное меню"),
                () -> mc.setScreen(parent)).slide(0).centered()
                .tip(Component.literal("Вернуться к обычному окну создания мира Minecraft")));
        addRenderableWidget(new GlassButton(x0, createY, SIDE_W, 32, Component.literal("Создать мир"),
                this::create).slide(0).centered().accent());

        // settings panel
        int pad = 10;
        int cx = panelX + pad, cw = panelW - pad * 2;
        listX = cx;
        listW = cw;
        listY = panelY + pad;
        nameBox = null;
        seedBox = null;
        if (page == 0) {
            nameBox = new EditBox(mc.font, cx + 100, listY, cw - 100, 18, Component.literal("Название мира"));
            nameBox.setMaxLength(128);
            nameBox.setValue(st.getName());
            nameBox.setResponder(st::setName);
            addRenderableWidget(nameBox);
            seedBox = new EditBox(mc.font, cx + 100, listY + 22, cw - 100, 18, Component.literal("Сид"));
            seedBox.setMaxLength(64);
            seedBox.setHint(Component.literal("пусто = случайный"));
            seedBox.setValue(st.getSeed());
            seedBox.setResponder(st::setSeed);
            addRenderableWidget(seedBox);
            listY += 46;
        }
        listH = Math.max(40, panelY + panelH - listY - 20);
        list.setBounds(listX, listY, listW, listH);
        list.clear();
        switch (page) {
            case 0 -> buildMain();
            case 1 -> buildRules();
            default -> buildPresets();
        }
    }

    // ---------- pages ----------

    private int modeIdx() {
        SelectedGameMode m = st.getGameMode();
        for (int i = 0; i < MODES.length; i++) if (MODES[i] == m) return i;
        return -1;
    }

    private void buildMain() {
        list.add(OptionList.header("Игра"));
        list.add(OptionList.choice("Режим игры", () -> {
            int i = modeIdx();
            return i < 0 ? "Отладка" : MODE_NAMES[i];
        }, d -> {
            int i = Math.floorMod(modeIdx() + d, MODES.length);
            st.setGameMode(MODES[i]);
        }).hint("Хардкор: одна жизнь, сложность фиксируется на «Сложная»"));
        list.add(OptionList.choice("Сложность", () -> DIFF_NAMES[Math.max(0, Math.min(3, st.getDifficulty().getId()))],
                d -> st.setDifficulty(Difficulty.byId(Math.floorMod(st.getDifficulty().getId() + d, 4)))));
        list.add(OptionList.toggle("Читы (команды)", st::isAllowCommands, st::setAllowCommands));
        list.add(OptionList.header("Мир"));
        list.add(OptionList.toggle("Генерировать структуры", st::isGenerateStructures, st::setGenerateStructures)
                .hint("Деревни, крепости, руины и структуры из модов"));
        list.add(OptionList.toggle("Бонусный сундук", st::isBonusChest, st::setBonusChest));
        list.add(OptionList.info("Тип мира, настройки модов (Lost Cities и др.) и датапаки — в стандартном меню."));
        list.add(OptionList.button("Тип мира и моды → стандартное меню", () -> mc.setScreen(parent)));
        list.add(OptionList.header("Сид"));
        list.add(OptionList.button("Случайный сид", () -> {
            String s = String.valueOf(new Random().nextLong());
            st.setSeed(s);
            if (seedBox != null) seedBox.setValue(s);
        }));
        list.add(OptionList.button("Копировать сид в буфер", () -> mc.keyboardHandler.setClipboard(st.getSeed())));
        list.add(OptionList.button("Вставить сид из буфера", () -> {
            String s = mc.keyboardHandler.getClipboard();
            if (s != null) {
                s = s.trim();
                st.setSeed(s);
                if (seedBox != null) seedBox.setValue(s);
            }
        }));
    }

    private void buildRules() {
        GameRules rules = st.getGameRules();
        Map<GameRules.Category, List<OptionList.Row>> byCat = new EnumMap<>(GameRules.Category.class);

        // Walks every registered rule, including the ones added by other mods.
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key, GameRules.Type<GameRules.BooleanValue> type) {
                boolean def = type.createRule().get();
                OptionList.Row row = OptionList.toggle(Component.translatable(key.getDescriptionId()).getString(),
                                () -> rules.getRule(key).get(),
                                v -> {
                                    try {
                                        rules.getRule(key).set(v, null);
                                    } catch (Exception ignored) {
                                    }
                                })
                        .hint(key.getId() + "  ·  по умолчанию: " + (def ? "вкл" : "выкл"));
                byCat.computeIfAbsent(key.getCategory(), c -> new ArrayList<>()).add(row);
            }

            @Override
            public void visitInteger(GameRules.Key<GameRules.IntegerValue> key, GameRules.Type<GameRules.IntegerValue> type) {
                int def = type.createRule().get();
                OptionList.Row row = OptionList.stepper(Component.translatable(key.getDescriptionId()).getString(),
                                0, 1_000_000,
                                () -> rules.getRule(key).get(),
                                v -> {
                                    try {
                                        rules.getRule(key).set(v, null);
                                    } catch (Exception ignored) {
                                    }
                                })
                        .hint(key.getId() + "  ·  по умолчанию: " + def + "  ·  Shift ×10, Ctrl ×100");
                byCat.computeIfAbsent(key.getCategory(), c -> new ArrayList<>()).add(row);
            }
        });

        list.add(OptionList.button("Сбросить все правила по умолчанию", () -> {
            resetRules();
            rebuildWidgets();
        }));
        for (Map.Entry<GameRules.Category, List<OptionList.Row>> e : byCat.entrySet()) {
            list.add(OptionList.header(Component.translatable(e.getKey().getDescriptionId()).getString()));
            for (OptionList.Row r : e.getValue()) list.add(r);
        }
    }

    private void buildPresets() {
        list.add(OptionList.header("Быстрые пресеты (меняют режим, сложность и правила)"));
        for (Preset p : presets()) {
            list.add(OptionList.button(p.name(), () -> p.apply().run()).hint(p.desc()));
        }
        list.add(OptionList.info("Название мира и сид пресеты не трогают. После применения проверь вкладки."));
    }

    private List<Preset> presets() {
        List<Preset> l = new ArrayList<>();
        l.add(new Preset("Классика", "Обычное выживание: нормальная сложность, правила по умолчанию", () -> {
            resetRules();
            st.setGameMode(SelectedGameMode.SURVIVAL);
            st.setDifficulty(Difficulty.NORMAL);
            st.setAllowCommands(false);
            st.setGenerateStructures(true);
            st.setBonusChest(false);
        }));
        l.add(new Preset("Лёгкое выживание", "Лёгкая сложность, инвентарь сохраняется после смерти, без фантомов", () -> {
            resetRules();
            st.setGameMode(SelectedGameMode.SURVIVAL);
            st.setDifficulty(Difficulty.EASY);
            setBool("keepInventory", true);
            setBool("doInsomnia", false);
            setBool("doPatrolSpawning", false);
        }));
        l.add(new Preset("Хардкор+", "Одна жизнь, без естественной регенерации здоровья", () -> {
            resetRules();
            st.setGameMode(SelectedGameMode.HARDCORE);
            st.setDifficulty(Difficulty.HARD);
            setBool("naturalRegeneration", false);
        }));
        l.add(new Preset("Творческая песочница", "Творчество + читы, без мобов, дня-ночи, погоды и огня", () -> {
            resetRules();
            st.setGameMode(SelectedGameMode.CREATIVE);
            st.setAllowCommands(true);
            st.setBonusChest(false);
            setBool("doMobSpawning", false);
            setBool("doDaylightCycle", false);
            setBool("doWeatherCycle", false);
            setBool("doFireTick", false);
            setBool("mobGriefing", false);
        }));
        l.add(new Preset("Мирный строитель", "Выживание без мобов и разрушения мобами", () -> {
            resetRules();
            st.setGameMode(SelectedGameMode.SURVIVAL);
            st.setDifficulty(Difficulty.PEACEFUL);
            setBool("mobGriefing", false);
            setBool("keepInventory", true);
        }));
        l.add(new Preset("Приключение с модами", "Выживание, читы включены, структуры включены, быстрый рост растений", () -> {
            resetRules();
            st.setGameMode(SelectedGameMode.SURVIVAL);
            st.setDifficulty(Difficulty.NORMAL);
            st.setAllowCommands(true);
            st.setGenerateStructures(true);
            setBool("keepInventory", true);
            setInt("randomTickSpeed", 6);
        }));
        return l;
    }

    // ---------- game rule helpers (by rule id, so they compile independent of rule constants) ----------

    private void resetRules() {
        GameRules rules = st.getGameRules();
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key, GameRules.Type<GameRules.BooleanValue> type) {
                try {
                    rules.getRule(key).set(type.createRule().get(), null);
                } catch (Exception ignored) {
                }
            }

            @Override
            public void visitInteger(GameRules.Key<GameRules.IntegerValue> key, GameRules.Type<GameRules.IntegerValue> type) {
                try {
                    rules.getRule(key).set(type.createRule().get(), null);
                } catch (Exception ignored) {
                }
            }
        });
    }

    private void setBool(String id, boolean value) {
        GameRules rules = st.getGameRules();
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key, GameRules.Type<GameRules.BooleanValue> type) {
                if (!key.getId().equals(id)) return;
                try {
                    rules.getRule(key).set(value, null);
                } catch (Exception ignored) {
                }
            }
        });
    }

    private void setInt(String id, int value) {
        GameRules rules = st.getGameRules();
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public void visitInteger(GameRules.Key<GameRules.IntegerValue> key, GameRules.Type<GameRules.IntegerValue> type) {
                if (!key.getId().equals(id)) return;
                try {
                    rules.getRule(key).set(value, null);
                } catch (Exception ignored) {
                }
            }
        });
    }

    // ---------- screen ----------

    private void create() {
        net.minecraft.client.gui.components.Button b = CreateWorldHook.createButton(parent);
        if (b != null && b.active) b.onPress();
        else mc.setScreen(parent);
    }

    /** Esc / "Отмена": leave world creation (or go back to the vanilla screen if we were opened from it). */
    @Override
    public void onClose() {
        if (fromVanilla) mc.setScreen(parent);
        else parent.onClose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    private String modeName() {
        int i = modeIdx();
        return i < 0 ? "Отладка" : MODE_NAMES[i];
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        Backdrop.render(g, width, height, mx, my, false);
        Font font = mc.font;
        int r = Math.min(ThemeConfig.radius, 8);
        int line = (Mth.clamp(ThemeConfig.borderAlpha, 0, 255) << 24) | ThemeConfig.border;

        g.drawString(font, "Создать новый мир", x0 + 74 + 12, 16, ThemeConfig.accentArgb(), true);

        // world card (like the preview tile in Bedrock)
        int cy = TOP;
        Gfx.roundRect(g, x0, cy, SIDE_W, 66, r, (0xB0 << 24) | ThemeConfig.panel);
        Gfx.roundOutline(g, x0, cy, SIDE_W, 66, r, line);
        int ix = x0 + 8, iy = cy + 9, is = 48;
        g.fillGradient(ix, iy, ix + is, iy + is / 2, 0xFF6FA8E8, 0xFFBFDDF5);
        g.fill(ix, iy + is / 2, ix + is, iy + is / 2 + 10, 0xFF5FA23A);
        g.fill(ix, iy + is / 2 + 10, ix + is, iy + is, 0xFF7A5230);
        g.fill(ix + 30, iy + 6, ix + 40, iy + 12, 0xFFFFFFFF);
        Gfx.roundOutline(g, ix - 1, iy - 1, is + 2, is + 2, Math.min(r, 3), 0xAAFFFFFF);
        String nm = st.getName() == null || st.getName().isBlank() ? "Новый мир" : st.getName();
        int tx = ix + is + 8, tw = SIDE_W - (tx - x0) - 6;
        g.drawString(font, font.plainSubstrByWidth(nm, tw), tx, cy + 12, 0xFFFFFFFF, false);
        g.drawString(font, font.plainSubstrByWidth(modeName(), tw), tx, cy + 26, ThemeConfig.accentArgb(), false);
        g.drawString(font, font.plainSubstrByWidth(DIFF_NAMES[Math.max(0, Math.min(3, st.getDifficulty().getId()))], tw),
                tx, cy + 38, 0xFFCCCCCC, false);

        // settings panel
        Gfx.roundRect(g, panelX, panelY, panelW, panelH, r, (0xB0 << 24) | ThemeConfig.panel);
        Gfx.roundOutline(g, panelX, panelY, panelW, panelH, r, line);
        if (page == 0) {
            g.drawString(font, "Название мира", listX + 2, panelY + 10 + 5, 0xFFDDDDDD, false);
            g.drawString(font, "Сид", listX + 2, panelY + 10 + 27, 0xFFDDDDDD, false);
        }
        g.enableScissor(panelX, panelY, panelX + panelW, panelY + panelH);
        list.render(g, mx, my);
        g.disableScissor();
        String hint = list.hoveredHint();
        if (!hint.isEmpty()) {
            g.drawString(font, font.plainSubstrByWidth(hint, panelW - 20), panelX + 10, panelY + panelH - 14, 0xFFBBBBBB, false);
        }
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (list.mouseClicked(mx, my, btn)) {
            setFocused(null);
            return true;
        }
        return super.mouseClicked(mx, my, btn);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
        if (list.mouseDragged(mx, my)) return true;
        return super.mouseDragged(mx, my, btn, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int btn) {
        list.mouseReleased();
        return super.mouseReleased(mx, my, btn);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (list.mouseScrolled(mx, my, sy)) return true;
        return super.mouseScrolled(mx, my, sx, sy);
    }
}
