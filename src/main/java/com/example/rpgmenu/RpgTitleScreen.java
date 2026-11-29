package com.example.rpgmenu;

import com.example.rpgmenu.ui.Backdrop;
import com.example.rpgmenu.ui.GlassButton;
import com.example.rpgmenu.ui.Gfx;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.SharedConstants;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.ModListScreen;

import java.text.DateFormat;
import java.util.Comparator;
import java.util.Date;

public class RpgTitleScreen extends Screen {
    private final Minecraft mc = Minecraft.getInstance();
    private PlayerModel<LivingEntity> playerModel;
    private boolean playerSlim;
    private GlassButton continueBtn;

    private volatile String lastWorldId;
    private volatile String lastWorldInfo;

    private float bodyYaw;
    private long lastMs = Util.getMillis();

    public RpgTitleScreen() {
        super(Component.literal("RPG Menu"));
        Backdrop.load(Minecraft.getInstance());
        loadLastWorld();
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

    @Override
    protected void init() {
        int left = 40, bw = 220, y = 80;
        continueBtn = new GlassButton(left, y, bw, 40, Component.literal("Продолжить"), this::continueGame).accent();
        addRenderableWidget(continueBtn);
        applyContinueState();
        y += 52;

        addRenderableWidget(new GlassButton(left, y, bw, 26, Component.literal("Одиночная игра"),
                () -> mc.setScreen(new WorldSelectScreen(this))));
        y += 32;
        addRenderableWidget(new GlassButton(left, y, bw, 26, Component.literal("Сетевая игра"),
                () -> mc.setScreen(new JoinMultiplayerScreen(this))));
        y += 32;
        addRenderableWidget(new GlassButton(left, y, bw, 26, Component.literal("Моды"),
                () -> mc.setScreen(new ModListScreen(this))));
        y += 32;
        addRenderableWidget(new GlassButton(left, y, bw, 26, Component.literal("Настройки"),
                () -> mc.setScreen(new OptionsScreen(this, mc.options))));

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

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = Util.getMillis();
        float dt = Math.min((now - lastMs) / 1000f, 0.1f);
        lastMs = now;

        Backdrop.render(g, width, height, mx, my, true);
        renderPlayer(g, mx, my, Math.min(1f, dt * 6f));
        drawLogo(g);
        drawBadge(g);
        super.render(g, mx, my, pt);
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

        float cx = width * 0.72f, cy = height * 0.52f;
        float s = height * 0.8f / 2f; // model is 2 blocks tall; s = pixels per block

        float targetYaw = Math.max(-35f, Math.min(35f, (mx - cx) / width * 60f));
        bodyYaw += (targetYaw - bodyYaw) * k;

        float headY = cy - 0.5f * s;
        playerModel.head.yRot = (float) Math.atan((mx - cx) / 220f) - (float) Math.toRadians(bodyYaw);
        playerModel.head.xRot = (float) Math.atan((my - headY) / 220f);
        playerModel.hat.copyFrom(playerModel.head);

        Lighting.setupForEntityInInventory();
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy, 150);
        ps.scale(s, s, s);
        ps.mulPose(Axis.YP.rotationDegrees(180f + bodyYaw));
        ps.translate(0, -0.5f, 0);
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.entityTranslucent(skin.texture()));
        playerModel.renderToBuffer(ps, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, -1);
        g.flush();
        ps.popPose();
        Lighting.setupFor3DItems();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
