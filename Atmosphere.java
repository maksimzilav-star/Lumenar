package dev.lumenar.render;

import dev.lumenar.module.Modules;
import net.minecraft.client.gui.DrawContext;

/** "Custom Sky": sunset, dusk, space and aurora color grading over the sky area. */
public final class Atmosphere {
    private Atmosphere() {}

    // top, middle, horizon (RGB)
    private static final int[][] STYLES = {
            {0x2B1B5E, 0xFF6A3D, 0xFFC36B},   // Sunset
            {0x1B1440, 0x8A4FD6, 0xF28BFF},   // Dusk
            {0x03010F, 0x1A1062, 0x2D5BD6},   // Space
            {0x062A33, 0x1FA88A, 0x7CFFB2}    // Aurora
    };

    public static void render(DrawContext c, int w, int h) {
        Modules.Mod m = Modules.get("CustomSky");
        if (m == null || !m.enabled) return;
        int[] s = STYLES[Math.max(0, Math.min(STYLES.length - 1, m.idx("Style")))];
        float k = m.num("Intensity") / 100f;

        int a = (int) (0x80 * k);
        int a2 = (int) (a * 0.75f);
        int a3 = (int) (a * 0.30f);
        int yMid = (int) (h * 0.30f);
        int yLow = (int) (h * 0.56f);

        c.fillGradient(0, 0, w, yMid, (a << 24) | s[0], (a2 << 24) | s[1]);
        c.fillGradient(0, yMid, w, yLow, (a2 << 24) | s[1], (a3 << 24) | s[2]);
        c.fillGradient(0, yLow, w, (int) (h * 0.75f), (a3 << 24) | s[2], s[2]);

        // very light overall grade so the whole picture feels consistent
        c.fill(0, 0, w, h, ((int) (0x22 * k) << 24) | s[1]);
    }
}
