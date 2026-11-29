package com.example.rpgmenu.ui;

import net.minecraft.client.Minecraft;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** World bookmarks, stored in config/rpgmenu_bookmarks.txt (one world folder name per line). */
public final class Bookmarks {
    private static final Set<String> IDS = new HashSet<>();
    private static boolean loaded;

    private Bookmarks() {}

    private static Path file() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("rpgmenu_bookmarks.txt");
    }

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        try {
            Path f = file();
            if (Files.isRegularFile(f)) {
                for (String line : Files.readAllLines(f)) {
                    if (!line.isBlank()) IDS.add(line.trim());
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static boolean has(String id) {
        ensureLoaded();
        return IDS.contains(id);
    }

    public static void toggle(String id) {
        ensureLoaded();
        if (!IDS.remove(id)) IDS.add(id);
        save();
    }

    public static void remove(String id) {
        ensureLoaded();
        if (IDS.remove(id)) save();
    }

    private static void save() {
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            Files.write(f, List.copyOf(IDS));
        } catch (Exception ignored) {
        }
    }
}
