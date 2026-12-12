package dev.lumenar.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class LumenarConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static LumenarConfig instance = new LumenarConfig();

    public boolean watermark = true;
    public boolean fps = true;
    public boolean ping = true;
    public boolean coords = true;
    public boolean cps = true;
    public boolean keystrokes = true;

    public static LumenarConfig get() {
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("lumenar.json");
    }

    public static void load() {
        Path p = path();
        if (!Files.exists(p)) {
            save();
            return;
        }
        try (Reader r = Files.newBufferedReader(p)) {
            LumenarConfig loaded = GSON.fromJson(r, LumenarConfig.class);
            if (loaded != null) instance = loaded;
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
