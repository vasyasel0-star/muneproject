package com.example.rpgmenu.ui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

/** Shared animated background: newest screenshot + parallax + fireflies + vignette. */
public final class Backdrop {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("rpgmenu", "title_bg");
    private static final int PAD = 24;

    private static boolean loaded;
    private static DynamicTexture tex;
    private static int texW, texH, visH;

    private static float parX, parY;
    private static long lastMs = Util.getMillis();
    private static FireflySystem flies;
    private static int fw, fh;

    private Backdrop() {}

    public static void load(Minecraft mc) {
        if (loaded) return;
        loaded = true;
        Path dir = mc.gameDirectory.toPath().resolve("screenshots");
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> s = Files.list(dir)) {
            Optional<Path> newest = s.filter(f -> f.toString().toLowerCase().endsWith(".png"))
                    .max(Comparator.comparingLong(f -> f.toFile().lastModified()));
            if (newest.isPresent()) {
                try (InputStream in = Files.newInputStream(newest.get())) {
                    NativeImage img = NativeImage.read(in);
                    removeCrosshair(img);
                    texW = img.getWidth();
                    texH = img.getHeight();
                    visH = (int) (texH * 0.85f); // crop the bottom: hearts, hotbar, xp
                    tex = new DynamicTexture(img);
                    mc.getTextureManager().register(ID, tex);
                }
            }
        } catch (Exception ignored) {
        }
    }

    /** Paints over the crosshair in the screenshot center with pixels from just above it. */
    private static void removeCrosshair(NativeImage img) {
        int cx = img.getWidth() / 2, cy = img.getHeight() / 2, r = Math.max(12, img.getHeight() / 36);
        for (int y = cy - r; y <= cy + r; y++) {
            for (int x = cx - r; x <= cx + r; x++) {
                int sy = y - 2 * r - 1;
                if (x >= 0 && x < img.getWidth() && sy >= 0 && y < img.getHeight()) {
                    img.setPixelRGBA(x, y, img.getPixelRGBA(x, sy));
                }
            }
        }
    }

    /** @param leftPanel true = dark gradient on the left (title screen), false = light overall dim. */
    public static void render(GuiGraphics g, int w, int h, int mx, int my, boolean leftPanel) {
        load(Minecraft.getInstance());
        long now = Util.getMillis();
        float dt = Math.min((now - lastMs) / 1000f, 0.1f);
        lastMs = now;
        float k = Math.min(1f, dt * 6f);
        parX += ((w / 2f - mx) / (w / 2f) * 12f - parX) * k;
        parY += ((h / 2f - my) / (h / 2f) * 8f - parY) * k;

        if (tex == null) {
            g.fillGradient(0, 0, w, h, 0xFF1B2A41, 0xFF0B1020);
        } else {
            float scale = Math.max((w + PAD * 2f) / texW, (h + PAD * 2f) / visH);
            int dw = Math.round(texW * scale), dh = Math.round(visH * scale);
            int x = Math.round((w - dw) / 2f + parX);
            int y = Math.round((h - dh) / 2f + parY);
            g.blit(ID, x, y, dw, dh, 0, 0, texW, visH, texW, texH);
        }

        if (flies == null || fw != w || fh != h) {
            flies = new FireflySystem(40, w, h);
            fw = w;
            fh = h;
        }
        flies.render(g, dt, w, h);

        g.fillGradient(0, 0, w, h / 4, 0x90000000, 0x00000000);
        g.fillGradient(0, h * 3 / 4, w, h, 0x00000000, 0xA0000000);
        if (leftPanel) {
            int total = 320, strips = 32, sw = total / strips;
            for (int i = 0; i < strips; i++) {
                int a = (int) (0xA0 * (1f - i / (float) strips));
                g.fill(i * sw, 0, (i + 1) * sw, h, a << 24);
            }
        } else {
            g.fill(0, 0, w, h, 0x55000000);
        }
    }
}
