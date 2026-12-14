package dev.lumenar.render;

import dev.lumenar.module.Modules;
import net.minecraft.client.gui.DrawContext;

/** Shared look of HUD cards: frosted glass. */
public final class Ui {
    private Ui() {}

    public static final int TEXT = 0xFFF4F7FF;
    public static final int DIM = 0xFF8D98B3;
    public static final int TRACK = 0x66202838;

    public static int alpha() {
        Modules.Mod m = Modules.get("Interface");
        float o = m == null ? 55f : m.num("HUD opacity");
        return Math.max(0x28, Math.min(255, (int) (o / 100f * 255)));
    }

    public static int bg() {
        return (alpha() << 24) | 0x0B0E17;
    }

    public static void card(DrawContext c, int x, int y, int w, int h) {
        Draw.glass(c, x, y, w, h, 6, alpha(), true);
    }

    public static void cardFlat(DrawContext c, int x, int y, int w, int h, int r, int alpha) {
        Draw.glass(c, x, y, w, h, r, alpha, false);
    }
}
