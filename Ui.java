package dev.lumenar.render;

import dev.lumenar.module.Modules;
import net.minecraft.client.gui.DrawContext;

/** Shared look of HUD cards. */
public final class Ui {
    private Ui() {}

    public static final int TEXT = 0xFFF2F5FF;
    public static final int DIM = 0xFF7F8AA3;
    public static final int TRACK = 0xFF1B2130;

    public static int alpha() {
        Modules.Mod m = Modules.get("Interface");
        float o = m == null ? 85f : m.num("HUD opacity");
        return Math.max(0x30, Math.min(255, (int) (o / 100f * 255)));
    }

    public static int bg() {
        return (alpha() << 24) | 0x0B0E17;
    }

    public static void card(DrawContext c, int x, int y, int w, int h) {
        int r = 5;
        Draw.border(c, x, y, w, h, r, (0x30 << 24) | 0x9FB4FF);
        Draw.rrect(c, x, y, w, h, r, bg());
        c.fill(x + r + 3, y, x + w - r - 3, y + 1, Aurora.at(Aurora.time(), 0xA0));
    }
}
