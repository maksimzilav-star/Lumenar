package dev.lumenar.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.particle.ParticlesMode;

/** FPS presets. Only ever lowers settings and restores the originals when turned off. */
public final class Perf {
    private Perf() {}

    private static boolean saved;
    private static int applied = -1;
    private static int sView, sSim, sBlend, sWeather;
    private static double sEnt;
    private static int sParticles, sClouds;
    private static boolean sShadows;

    public static void tick(MinecraftClient mc) {
        if (mc.options == null) return;
        Modules.Mod m = Modules.get("Performance");
        if (m == null) return;
        if (!m.enabled) {
            if (saved) restore(mc);
            return;
        }
        int preset = m.idx("Preset");
        if (applied == preset) return;
        if (!saved) save(mc);
        apply(mc, preset);
        applied = preset;
    }

    private static void save(MinecraftClient mc) {
        sView = mc.options.getViewDistance().getValue();
        sSim = mc.options.getSimulationDistance().getValue();
        sEnt = mc.options.getEntityDistanceScaling().getValue();
        sBlend = mc.options.getBiomeBlendRadius().getValue();
        sWeather = mc.options.getWeatherRadius().getValue();
        sShadows = mc.options.getEntityShadows().getValue();
        sParticles = mc.options.getParticles().getValue().ordinal();
        sClouds = mc.options.getCloudRenderMode().getValue().ordinal();
        saved = true;
    }

    private static void apply(MinecraftClient mc, int preset) {
        int[] view = {12, 8, 6};
        int[] sim = {8, 6, 5};
        double[] ent = {1.0, 0.75, 0.5};
        int[] blend = {3, 1, 0};
        int[] weather = {7, 5, 3};
        int[] particles = {1, 1, 2};
        int p = Math.max(0, Math.min(2, preset));

        mc.options.getViewDistance().setValue(Math.max(2, Math.min(sView, view[p])));
        mc.options.getSimulationDistance().setValue(Math.max(5, Math.min(sSim, sim[p])));
        mc.options.getEntityDistanceScaling().setValue(Math.max(0.5, Math.min(sEnt, ent[p])));
        mc.options.getBiomeBlendRadius().setValue(Math.min(sBlend, blend[p]));
        mc.options.getWeatherRadius().setValue(Math.max(3, Math.min(sWeather, weather[p])));
        if (p >= 1) mc.options.getEntityShadows().setValue(false);

        ParticlesMode[] pm = ParticlesMode.values();
        mc.options.getParticles().setValue(pm[Math.min(pm.length - 1, Math.max(sParticles, particles[p]))]);

        CloudRenderMode[] cm = CloudRenderMode.values();
        int cloud = p == 0 ? Math.min(sClouds, 1) : 0;
        mc.options.getCloudRenderMode().setValue(cm[Math.min(cm.length - 1, cloud)]);
    }

    public static void restore(MinecraftClient mc) {
        if (!saved || mc.options == null) return;
        mc.options.getViewDistance().setValue(sView);
        mc.options.getSimulationDistance().setValue(sSim);
        mc.options.getEntityDistanceScaling().setValue(sEnt);
        mc.options.getBiomeBlendRadius().setValue(sBlend);
        mc.options.getWeatherRadius().setValue(sWeather);
        mc.options.getEntityShadows().setValue(sShadows);
        ParticlesMode[] pm = ParticlesMode.values();
        mc.options.getParticles().setValue(pm[Math.min(pm.length - 1, sParticles)]);
        CloudRenderMode[] cm = CloudRenderMode.values();
        mc.options.getCloudRenderMode().setValue(cm[Math.min(cm.length - 1, sClouds)]);
        saved = false;
        applied = -1;
    }
}
