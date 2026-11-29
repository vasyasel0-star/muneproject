package com.example.rpgmenu;

import com.example.rpgmenu.ui.FireflySystem;
import com.example.rpgmenu.ui.GlassButton;
import com.example.rpgmenu.ui.Gfx;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.ModListScreen;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DateFormat;
import java.util.Comparator;
import java.util.Date;
import java.util.Optional;
import java.util.stream.Stream;

public class RpgTitleScreen extends Screen {
    private static final ResourceLocation BG_ID = ResourceLocation.fromNamespaceAndPath(RpgMenuMod.MOD_ID, "title_bg");
    private static final int PAD = 24;

    // background cache (loaded once per game session)
    private static boolean bgLoaded;
    private static DynamicTexture bgTex;
    private static int bgW, bgH;

    private final Minecraft mc = Minecraft.getInstance();
    private FireflySystem fireflies;
    private PlayerModel<LivingEntity> playerModel;
    private boolean playerSlim;
    private GlassButton continueBtn;

    private volatile String lastWorldId;
    private volatile String lastWorldInfo;

    private float parX, parY, bodyYaw;
    private long lastMs = Util.getMillis();

    public RpgTitleScreen() {
        super(Component.literal("RPG Menu"));
        loadBackground(Minecraft.getInstance());
        loadLastWorld();
    }

    // ---------- data loading ----------

    private static void loadBackground(Minecraft mc) {
        if (bgLoaded) return;
        bgLoaded = true;
        Path dir = mc.gameDirectory.toPath().resolve("screenshots");
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> s = Files.list(dir)) {
            Optional<Path> newest = s.filter(f -> f.toString().toLowerCase().endsWith(".png"))
                    .max(Comparator.comparingLong(f -> f.toFile().lastModified()));
            if (newest.isPresent()) {
                try (InputStream in = Files.newInputStream(newest.get())) {
                    NativeImage img = NativeImage.read(in);
                    bgW = img.getWidth();
                    bgH = img.getHeight();
                    bgTex = new DynamicTexture(img);
                    mc.getTextureManager().register(BG_ID, bgTex);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void loadLastWorld() {
        try {
            LevelStorageSource src = mc.getLevelSource();
            src.loadLevelSummaries(src.findLevelCandidates()).thenAccept(list -> {
                list.stream().filter(s -> !s.isDisabled())
                        .max(Comparator.comparingLong(LevelSummary::getLastPlayed))
                        .ifPresent(s -> {
                            lastWorldId = s.getLevelId();
                            lastWorldInfo = s.getLevelName() + "  ·  "
                                    + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                    .format(new Date(s.getLastPlayed()));
                            mc.execute(this::applyContinueState);
                        });
            });
        } catch (Exception ignored) {
        }
    }

    private void applyContinueState() {
        if (continueBtn == null) return;
        if (lastWorldId != null) {
            continueBtn.active = true;
            continueBtn.setSubtitle(lastWorldInfo);
        } else {
            continueBtn.active = false;
            continueBtn.setSubtitle("Нет сохранённых миров");
        }
    }

    // ---------- layout ----------

    @Override
    protected void init() {
        fireflies = new FireflySystem(40, width, height);

        int left = 40, bw = 220, y = 80;
        continueBtn = new GlassButton(left, y, bw, 40, Component.literal("Продолжить"), this::continueGame).accent();
        addRenderableWidget(continueBtn);
        applyContinueState();
        y += 52;

        addRenderableWidget(new GlassButton(left, y, bw, 26, Component.literal("Одиночная игра"),
                () -> mc.setScreen(new SelectWorldScreen(this))));
        y += 32;
        addRenderableWidget(new GlassButton(left, y, bw, 26, Component.literal("Сетевая игра"),
                () -> mc.setScreen(new JoinMultiplayerScreen(this))));
        y += 32;
        addRenderableWidget(new GlassButton(left, y, bw, 26, Component.literal("Моды"),
                () -> mc.setScreen(new ModListScreen(this))));
        y += 32;
        addRenderableWidget(new GlassButton(left, y, bw, 26, Component.literal("Настройки"),
                () -> mc.setScreen(new OptionsScreen(this, mc.options))));

        // icon row, bottom right
        int s = 24, gap = 6, ry = height - 16 - s;
        int rx = width - 16 - s;
        addRenderableWidget(new GlassButton(rx, ry, s, s, Component.literal("X"), mc::stop)
                .slide(0).centered().danger(0xE03030).tip(Component.literal("Выход из игры")));
        rx -= s + gap;
        addRenderableWidget(new GlassButton(rx, ry, s, s, Component.literal("Dir"),
                () -> Util.getPlatform().openFile(mc.gameDirectory))
                .slide(0).centered().tip(Component.literal("Открыть папку .minecraft")));
        rx -= s + gap;
        addRenderableWidget(new GlassButton(rx, ry, s, s, Component.literal("Ac"),
                () -> mc.setScreen(new AccessibilityOptionsScreen(this, mc.options)))
                .slide(0).centered().tip(Component.literal("Специальные возможности")));
        rx -= s + gap;
        addRenderableWidget(new GlassButton(rx, ry, s, s, Component.literal("Lg"),
                () -> mc.setScreen(new LanguageSelectScreen(this, mc.options, mc.getLanguageManager())))
                .slide(0).centered().tip(Component.literal("Язык")));
    }

    private void continueGame() {
        String id = lastWorldId;
        if (id == null) return;
        mc.createWorldOpenFlows().openWorld(id, () -> mc.setScreen(new RpgTitleScreen()));
    }

    // ---------- rendering ----------

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // intentionally empty: we draw our own background in render()
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = Util.getMillis();
        float dt = Math.min((now - lastMs) / 1000f, 0.1f);
        lastMs = now;

        float k = Math.min(1f, dt * 6f);
        parX += ((width / 2f - mx) / (width / 2f) * 12f - parX) * k;
        parY += ((height / 2f - my) / (height / 2f) * 8f - parY) * k;

        drawBackground(g);
        fireflies.render(g, dt, width, height);
        drawVignette(g);
        renderPlayer(g, mx, my, k);
        drawLogo(g);
        drawBadge(g);

        super.render(g, mx, my, pt); // buttons
    }

    private void drawBackground(GuiGraphics g) {
        if (bgTex == null) {
            g.fillGradient(0, 0, width, height, 0xFF1B2A41, 0xFF0B1020);
            return;
        }
        float scale = Math.max((width + PAD * 2f) / bgW, (height + PAD * 2f) / bgH);
        int dw = Math.round(bgW * scale), dh = Math.round(bgH * scale);
        int x = Math.round((width - dw) / 2f + parX);
        int y = Math.round((height - dh) / 2f + parY);
        g.blit(BG_ID, x, y, dw, dh, 0, 0, bgW, bgH, bgW, bgH);
    }

    private void drawVignette(GuiGraphics g) {
        g.fillGradient(0, 0, width, height / 4, 0x90000000, 0x00000000);
        g.fillGradient(0, height * 3 / 4, width, height, 0x00000000, 0xA0000000);
        // darkening behind left panel, fading to the right
        int total = 320, strips = 32, sw = total / strips;
        for (int i = 0; i < strips; i++) {
            int a = (int) (0xA0 * (1f - i / (float) strips));
            g.fill(i * sw, 0, (i + 1) * sw, height, a << 24);
        }
    }

    private void drawLogo(GuiGraphics g) {
        Font font = mc.font;
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(40, 26, 0);
        ps.scale(2.4f, 2.4f, 1f);
        g.drawString(font, "MINECRAFT", 0, 0, 0xFFFFC857, true);
        ps.popPose();
        g.drawString(font, "RPG EDITION", 42, 50, 0xFFCCCCCC, false);
    }

    private void drawBadge(GuiGraphics g) {
        Font font = mc.font;
        String text = "Minecraft " + SharedConstants.getCurrentVersion().getName()
                + "  |  Модов: " + ModList.get().size();
        int w = font.width(text) + 16, h = 18, x = width - 16 - w, y = 12;
        Gfx.roundRect(g, x, y, w, h, 6, 0x66000000);
        Gfx.roundOutline(g, x, y, w, h, 6, 0x44FFFFFF);
        g.drawString(font, text, x + 8, y + 5, 0xFFFFFFFF, false);
    }

    private void ensureModel(PlayerSkin skin) {
        boolean slim = skin.model() == PlayerSkin.Model.SLIM;
        if (playerModel == null || slim != playerSlim) {
            playerSlim = slim;
            playerModel = new PlayerModel<>(
                    mc.getEntityModels().bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
        }
    }

    private void renderPlayer(GuiGraphics g, int mx, int my, float k) {
        PlayerSkin skin = mc.getSkinManager().getInsecureSkin(mc.getGameProfile());
        ensureModel(skin);

        float cx = width * 0.72f, cy = height * 0.5f;
        float s = height * 0.55f / 32f; // model is ~32 units tall

        bodyYaw += (Mth_clamp((mx - cx) / width * 60f, -35f, 35f) - bodyYaw) * k;

        // head follows cursor (flip the sign of yRot if it turns the wrong way)
        float headY = cy - 8 * s;
        playerModel.head.yRot = (float) Math.atan((mx - cx) / 220f) - (float) Math.toRadians(bodyYaw);
        playerModel.head.xRot = (float) Math.atan((my - headY) / 220f);
        playerModel.hat.copyFrom(playerModel.head);

        Lighting.setupForEntityInInventory();
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy, 150);
        ps.scale(s, s, s);
        ps.mulPose(Axis.YP.rotationDegrees(180f + bodyYaw)); // if the model faces away, use bodyYaw only
        ps.translate(0, -8, 0);
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.entityTranslucent(skin.texture()));
        playerModel.renderToBuffer(ps, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, -1);
        g.flush();
        ps.popPose();
        Lighting.setupFor3DItems();
    }

    private static float Mth_clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
