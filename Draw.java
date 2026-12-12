package dev.lumenar.render;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

public final class Draw {
    private Draw() {}

    /** Dark panel with an animated aurora accent bar on the left. */
    public static void panel(DrawContext c, int x, int y, int w, int h) {
        float t = Aurora.time();
        c.fill(x, y, x + w, y + h, Aurora.BG);
        c.fillGradient(x, y, x + 2, y + h, Aurora.at(t, 255), Aurora.at(t + 0.3f, 255));
    }

    /** Text with a flowing aurora gradient. Returns the drawn width. */
    public static int gradientText(DrawContext c, TextRenderer tr, String s, int x, int y, float phase) {
        float t = Aurora.time();
        int cx = x;
        for (int i = 0; i < s.length(); i++) {
            String ch = String.valueOf(s.charAt(i));
            c.drawText(tr, ch, cx, y, Aurora.at(t + phase + i * 0.07f, 255), true);
            cx += tr.getWidth(ch);
        }
        return cx - x;
    }

    /** Horizontal animated gradient line. */
    public static void hLine(DrawContext c, int x, int y, int w, int thickness) {
        float t = Aurora.time();
        for (int i = 0; i < w; i += 2) {
            c.fill(x + i, y, Math.min(x + i + 2, x + w), y + thickness,
                    Aurora.at(t + i / (float) Math.max(w, 1) * 0.8f, 255));
        }
    }

    /** Soft animated aurora curtains across the top of the screen. */
    public static void curtains(DrawContext c, int width, int height) {
        float t = Aurora.time();
        int step = 4;
        for (int x = 0; x < width; x += step) {
            float wave = (float) (Math.sin(x * 0.018 + t * 6.2832 * 2) * 0.5 + 0.5);
            float wave2 = (float) (Math.sin(x * 0.007 - t * 6.2832) * 0.5 + 0.5);
            int bottom = (int) (height * (0.18f + 0.30f * wave * (0.5f + 0.5f * wave2)));
            int color = Aurora.at(t + x / (float) width * 0.7f, 0x66);
            int clear = color & 0x00FFFFFF;
            c.fillGradient(x, 0, x + step, bottom, clear, color);
        }
    }
}
