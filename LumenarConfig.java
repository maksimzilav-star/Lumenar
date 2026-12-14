package dev.lumenar.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class LumenarConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static LumenarConfig instance = new LumenarConfig();

    public static final class Waypoint {
        public String name = "WP";
        public String dim = "minecraft:overworld";
        public double x, y, z;
        public Waypoint() {}
    }

    /** "Module" -> enabled (0/1), "Module.Setting" -> value. */
    public Map<String, Float> values = new HashMap<>();
    public List<Waypoint> waypoints = new ArrayList<>();
    /** Recently used nicknames in the account screen. */
    public List<String> accounts = new ArrayList<>();
    /** Nickname applied automatically on start (empty = keep launcher account). */
    public String lastNick = "";

    public static LumenarConfig get() {
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("lumenar.json");
    }

    public static void load() {
        Path p = path();
        if (!Files.exists(p)) return;
        try (Reader r = Files.newBufferedReader(p)) {
            LumenarConfig loaded = GSON.fromJson(r, LumenarConfig.class);
            if (loaded != null) {
                if (loaded.values == null) loaded.values = new HashMap<>();
                if (loaded.waypoints == null) loaded.waypoints = new ArrayList<>();
                if (loaded.accounts == null) loaded.accounts = new ArrayList<>();
                if (loaded.lastNick == null) loaded.lastNick = "";
                instance = loaded;
            }
        } catch (Exception e) {
            System.err.println("[Lumenar] Failed to read config, using defaults: " + e);
        }
    }

    public static void save() {
        try (Writer w = Files.newBufferedWriter(path())) {
            GSON.toJson(instance, w);
        } catch (IOException e) {
            System.err.println("[Lumenar] Failed to save config: " + e);
        }
    }
}
