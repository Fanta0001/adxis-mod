package com.adxis.utilitys.config;

import com.adxis.utilitys.AdxiSUtilityS;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Set;

public class EspConfig {
    /** Einstellungen einer Entity-Gruppe. */
    public static class Group {
        public boolean enabled;
        public int red, green, blue, alpha = 255;

        public Group() {
        }

        public Group(boolean enabled, int red, int green, int blue) {
            this.enabled = enabled;
            this.red = red;
            this.green = green;
            this.blue = blue;
        }

        public int argb() {
            return (alpha << 24) | (red << 16) | (green << 8) | blue;
        }

        private void sanitize() {
            red = clamp(red, 0, 255);
            green = clamp(green, 0, 255);
            blue = clamp(blue, 0, 255);
            alpha = clamp(alpha, 10, 255);
        }
    }

    public boolean master = true;
    public boolean showNames = true;
    public boolean showDistance = true;
    public boolean fill = false;
    public int maxDistance = 128;
    public int lineWidth = 2;
    public int textSize = 100;

    public boolean tBot = false;
    /** Reichweite in Zehntelblöcken (30 = 3,0 Blöcke). */
    public int tBotRange = 30;
    public int tBotChance = 100;
    public boolean maceSwap = false;
    /** 0 = automatisch, 1 = nur bei gehaltenem Linksklick. */
    public int maceSwapTriggerMode = 0;
    public int maceFall = 3;
    public int maceSwapSwitchMs = 50;
    /** Zusätzliche Ziel-Toleranz für Mace Swap in Zentimetern. */
    public int maceSwapTargetTolerance = 0;

    // Click-GUI settings for the requested additional combat modules.
    public boolean stunSlam = false;
    /** 0 = automatisch, 1 = nur bei gehaltenem Linksklick. */
    public int stunSlamTriggerMode = 0;
    public int stunSlamToggleKey = 0;
    public int stunSlamSwitchMs = 50;
    /** Zusätzliche Ziel-Toleranz für Stun Slam in Zentimetern. */
    public int stunSlamTargetTolerance = 0;
    public transient boolean stunSlamKeyWasDown = false;
    public boolean pearlCatch = false;
    public int pearlCatchToggleKey = 0;
    public int pearlCatchSwitchMs = 50;
    public transient boolean pearlCatchKeyWasDown = false;

    /** GLFW key codes; zero means unassigned. Changed only from the Click GUI. */
    public int espToggleKey = 0;
    public int maceSwapToggleKey = 0;
    public transient boolean espKeyWasDown = false;
    public transient boolean maceSwapKeyWasDown = false;

    public Group players = new Group(true, 0, 200, 255);
    public Group monsters = new Group(true, 255, 60, 60);
    public Group animals = new Group(true, 80, 230, 100);
    public Group others = new Group(false, 255, 210, 60);

    /** IDs der abgewählten Kreaturen, z. B. "minecraft:bat". */
    public Set<String> disabledTypes = new HashSet<>();

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static EspConfig instance = new EspConfig();

    public static EspConfig get() {
        return instance;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("adxis-utilitys.json");
    }

    public static void load() {
        if (!Files.exists(file())) {
            return;
        }
        try {
            EspConfig loaded = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), EspConfig.class);
            if (loaded != null) {
                loaded.sanitize();
                instance = loaded;
            }
        } catch (IOException | RuntimeException e) {
            AdxiSUtilityS.LOGGER.warn("Konfiguration nicht lesbar, nutze Standardwerte", e);
        }
    }

    public static void save() {
        try {
            Path temp = file().resolveSibling("adxis-utilitys.json.tmp");
            Files.writeString(temp, GSON.toJson(instance), StandardCharsets.UTF_8);
            Files.move(temp, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            AdxiSUtilityS.LOGGER.error("Konfiguration konnte nicht gespeichert werden", e);
        }
    }

    private void sanitize() {
        if (players == null) players = new Group(true, 0, 200, 255);
        if (monsters == null) monsters = new Group(true, 255, 60, 60);
        if (animals == null) animals = new Group(true, 80, 230, 100);
        if (others == null) others = new Group(false, 255, 210, 60);
        if (disabledTypes == null) disabledTypes = new HashSet<>();
        players.sanitize();
        monsters.sanitize();
        animals.sanitize();
        others.sanitize();
        maxDistance = clamp(maxDistance, 8, 512);
        lineWidth = clamp(lineWidth, 1, 6);
        textSize = clamp(textSize, 50, 200);
        tBotRange = clamp(tBotRange, 10, 30);
        tBotChance = clamp(tBotChance, 1, 100);
        maceFall = clamp(maceFall, 2, 30);
        maceSwapSwitchMs = clamp(maceSwapSwitchMs, 0, 1000);
        maceSwapTargetTolerance = clamp(maceSwapTargetTolerance, 0, 100);
        maceSwapTriggerMode = clamp(maceSwapTriggerMode, 0, 1);
        stunSlamTriggerMode = clamp(stunSlamTriggerMode, 0, 1);
        stunSlamSwitchMs = clamp(stunSlamSwitchMs, 0, 1000);
        stunSlamTargetTolerance = clamp(stunSlamTargetTolerance, 0, 100);
        pearlCatchSwitchMs = clamp(pearlCatchSwitchMs, 0, 1000);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
