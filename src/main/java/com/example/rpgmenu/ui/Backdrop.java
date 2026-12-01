package com.example.rpgmenu.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.CubeMap;
import net.minecraft.client.renderer.PanoramaRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * Shared animated background: screenshot / slideshow / custom image / gradient,
 * parallax, particles, vignette. Everything is driven by ThemeConfig.
 */
public final class Backdrop {
    private static final int PAD = 24;

    private static final class Img {
        ResourceLocation id;
        int w, h, vis;
    }

    private static List<Path> sources = new ArrayList<>();
    private static int scannedMode = -1;
    private static int sourceIdx;
    private static boolean loading;
    private static int texCounter;
    private static Img cur, prev;
    private static float fade = 1f, slideTimer;

    private static float parX, parY;
    private static long lastMs = Util.getMillis();
    private static FireflySystem flies;
    private static PanoramaRenderer panorama;
    private static int fw, fh;

    private Backdrop() {}

    /** Called when the background settings change: rescans sources on next frame. */
    public static void reload() {
        scannedMode = -1;
    }

    public static void load(Minecraft mc) {
        if (scannedMode == ThemeConfig.bgMode) return;
        scannedMode = ThemeConfig.bgMode;
        sources = new ArrayList<>();
        sourceIdx = 0;
        slideTimer = 0;
        if (ThemeConfig.bgMode == 3 || ThemeConfig.bgMode == 4 || ThemeConfig.bgMode == 5 || ThemeConfig.bgMode == 7) {
            release(cur);
            release(prev);
            cur = null;
            prev = null;
            return;
        }
        Path custom = ThemeConfig.configDir().resolve("rpgmenu_bg.png");
        if (ThemeConfig.bgMode == 6) {
            Path dir = ThemeConfig.configDir().resolve("rpgmenu_backgrounds");
            try {
                Files.createDirectories(dir);
            } catch (Exception ignored) {
            }
            try (Stream<Path> s = Files.list(dir)) {
                List<Path> all = new ArrayList<>(s.filter(f -> f.toString().toLowerCase().endsWith(".png")).sorted().toList());
                Collections.shuffle(all);
                sources.addAll(all);
            } catch (Exception ignored) {
            }
        } else if (ThemeConfig.bgMode == 2 && Files.isRegularFile(custom)) {
            sources.add(custom);
        } else {
            Path dir = mc.gameDirectory.toPath().resolve("screenshots");
            if (Files.isDirectory(dir)) {
                try (Stream<Path> s = Files.list(dir)) {
                    List<Path> all = new ArrayList<>(s.filter(f -> f.toString().toLowerCase().endsWith(".png"))
                            .sorted(Comparator.comparingLong((Path f) -> f.toFile().lastModified()).reversed())
                            .limit(ThemeConfig.bgMode == 1 ? 30 : 1)
                            .toList());
                    if (ThemeConfig.bgMode == 1) Collections.shuffle(all);
                    sources.addAll(all);
                } catch (Exception ignored) {
                }
            }
        }
        if (!sources.isEmpty()) requestNext(mc, true);
    }

    private static void requestNext(Minecraft mc, boolean crop) {
        if (loading || sources.isEmpty()) return;
        loading = true;
        Path p = sources.get(sourceIdx % sources.size());
        sourceIdx++;
        boolean screenshot = ThemeConfig.bgMode != 6 && !p.getFileName().toString().equals("rpgmenu_bg.png");
        CompletableFuture.supplyAsync(() -> {
            try (InputStream in = Files.newInputStream(p)) {
                NativeImage img = NativeImage.read(in);
                if (screenshot) removeCrosshair(img);
                return img;
            } catch (Exception e) {
                return null;
            }
        }).thenAccept(img -> mc.execute(() -> {
            loading = false;
            if (img == null) return;
            Img n = new Img();
            n.w = img.getWidth();
            n.h = img.getHeight();
            n.vis = screenshot ? (int) (n.h * 0.85f) : n.h; // crop hearts / hotbar / xp from screenshots
            n.id = ResourceLocation.fromNamespaceAndPath("rpgmenu", "bg/" + (texCounter++));
            mc.getTextureManager().register(n.id, new DynamicTexture(img));
            release(prev);
            prev = cur;
            cur = n;
            fade = prev == null ? 1f : 0f;
        }));
    }

    private static void release(Img i) {
        if (i != null && i.id != null) Minecraft.getInstance().getTextureManager().release(i.id);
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

    private static void drawImg(GuiGraphics g, Img im, int w, int h, float alpha) {
        if (w <= 0 || h <= 0) return;
        float scale = Math.max((w + PAD * 2f) / im.w, (h + PAD * 2f) / im.vis);
        int dw = Math.round(im.w * scale), dh = Math.round(im.vis * scale);
        int x = Math.round((w - dw) / 2f + parX);
        int y = Math.round((h - dh) / 2f + parY);
        if (alpha < 1f) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.setColor(1f, 1f, 1f, alpha);
        }
        g.blit(im.id, x, y, dw, dh, 0, 0, im.w, im.vis, im.w, im.h);
        if (alpha < 1f) g.setColor(1f, 1f, 1f, 1f);
    }

    /** @param leftPanel true = dark gradient on the left (title screen). */
    public static void render(GuiGraphics g, int w, int h, int mx, int my, boolean leftPanel) {
        Minecraft mc = Minecraft.getInstance();
        load(mc);
        long now = Util.getMillis();
        float dt = Math.min((now - lastMs) / 1000f, 0.1f);
        lastMs = now;
        float k = Math.min(1f, dt * 6f);
        float pw = Math.min(ThemeConfig.parallax, PAD - 2);
        // The cursor can be far outside the window (alt-tab, second monitor): clamp, otherwise the
        // picture slides past its padding and shows empty edges for a moment.
        float nx = Math.max(-1f, Math.min(1f, (w / 2f - mx) / (w / 2f)));
        float ny = Math.max(-1f, Math.min(1f, (h / 2f - my) / (h / 2f)));
        parX += (nx * pw - parX) * k;
        parY += (ny * pw * 0.66f - parY) * k;

        if ((ThemeConfig.bgMode == 1 || ThemeConfig.bgMode == 6) && sources.size() > 1) {
            slideTimer += dt;
            if (slideTimer >= ThemeConfig.slideshowSec && !loading) {
                slideTimer = 0;
                requestNext(mc, true);
            }
        }
        if (fade < 1f) fade = Math.min(1f, fade + dt / 1.2f);

        if (ThemeConfig.bgMode == 4) {
            if (panorama == null) panorama = new PanoramaRenderer(new CubeMap(ResourceLocation.withDefaultNamespace("textures/gui/title/background/panorama")));
            panorama.render(g, w, h, 1f, dt * 20f);
        } else if (ThemeConfig.bgMode == 5) {
            Screen.renderMenuBackgroundTexture(g, Screen.MENU_BACKGROUND, 0, 0, 0f, 0f, w, h);
        } else if (ThemeConfig.bgMode == 7) {
            ProcBg.render(g, w, h, parX, parY);
        } else if (cur == null) {
            g.fillGradient(0, 0, w, h, 0xFF000000 | Gfx.scale(ThemeConfig.accent, 0.22f), 0xFF05060A);
        } else {
            if (prev != null && fade < 1f) {
                drawImg(g, prev, w, h, 1f);
                drawImg(g, cur, w, h, fade);
            } else {
                drawImg(g, cur, w, h, 1f);
            }
        }

        if (ThemeConfig.fireflies && ThemeConfig.fireflyCount > 0) {
            if (flies == null || fw != w || fh != h || flies.count() != ThemeConfig.fireflyCount
                    || flies.mode() != ThemeConfig.particleMode) {
                flies = new FireflySystem(ThemeConfig.fireflyCount, ThemeConfig.particleMode, w, h);
                fw = w;
                fh = h;
            }
            flies.render(g, dt, w, h, ThemeConfig.fireflyColor);
        }

        if (ThemeConfig.dim > 0) g.fill(0, 0, w, h, (ThemeConfig.dim * 255 / 100) << 24);
        if (ThemeConfig.vignette) {
            g.fillGradient(0, 0, w, h / 4, 0x90000000, 0x00000000);
            g.fillGradient(0, h * 3 / 4, w, h, 0x00000000, 0xA0000000);
            int sides = 24, sw = Math.max(2, w / 40);
            for (int i = 0; i < sides; i++) {
                int a = (int) (0x70 * (1f - i / (float) sides) * (1f - i / (float) sides));
                int x0 = i * sw / 3;
                g.fill(x0, 0, x0 + Math.max(1, sw / 3), h, a << 24);
                g.fill(w - x0 - Math.max(1, sw / 3), 0, w - x0, h, a << 24);
            }
        }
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
