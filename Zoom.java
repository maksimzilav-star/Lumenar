package dev.lumenar.module;

import net.minecraft.client.MinecraftClient;

/** Hold the zoom key: smooth FOV zoom using the game's own FOV option. */
public final class Zoom {
    private Zoom() {}

    private static float anim;
    private static int origFov = -1;
    private static boolean active;

    public static void update(MinecraftClient mc, boolean pressed) {
        Modules.Mod m = Modules.get("Zoom");
        if (m == null || mc.options == null) return;
        boolean want = m.enabled && pressed && mc.currentScreen == null && mc.player != null;
        float target = want ? 1f : 0f;
        if (!active && target == 0f) return;

        if (!active) {
            origFov = mc.options.getFov().getValue();
            active = true;
            anim = 0f;
        }
        anim += (target - anim) * (m.bool("Smooth") ? 0.22f : 1f);
        if (Math.abs(target - anim) < 0.01f) anim = target;

        int zoomTo = Math.min(origFov, Math.max(30, (int) m.num("FOV")));
        int fov = Math.round(origFov + (zoomTo - origFov) * anim);
        if (fov != mc.options.getFov().getValue()) mc.options.getFov().setValue(fov);

        if (anim == 0f && target == 0f) {
            mc.options.getFov().setValue(origFov);
            active = false;
        }
    }

    public static void restore(MinecraftClient mc) {
        if (active && mc.options != null && origFov > 0) {
            mc.options.getFov().setValue(origFov);
        }
        active = false;
        anim = 0f;
    }
}
