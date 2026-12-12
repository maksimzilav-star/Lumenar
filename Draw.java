package dev.lumenar.render;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.HashMap;
import java.util.Map;

public final class Draw {
    private Draw() {}

    public static void panel(DrawContext c, int x, int y, int w, int h) {
        float t = Aurora.time();
        c.fill(x, y, x + w, y + h, Aurora.BG);
        c.fillGradient(x, y, x + 2, y + h, Aurora.at(t, 255), Aurora.at(t + 0.3f, 255));
    }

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

    public static void hLine(DrawContext c, int x, int y, int w, int thickness) {
        float t = Aurora.time();
        for (int i = 0; i < w; i += 2) {
            c.fill(x + i, y, Math.min(x + i + 2, x + w), y + thickness,
                    Aurora.at(t + i / (float) Math.max(w, 1) * 0.8f, 255));
        }
    }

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

    /** Rounded rectangle (small radius). */
    public static void rrect(DrawContext c, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            c.fill(x, y, x + w, y + h, color);
            return;
        }
        c.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(Math.max(0, r * r - dy * dy)));
            c.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            c.fill(x + inset, y + h - 1 - i, x + w - inset, y + h - i, color);
        }
    }

    public static void gradBar(DrawContext c, int x, int y, int w, int h) {
        float t = Aurora.time();
        for (int i = 0; i < w; i += 2) {
            c.fill(x + i, y, Math.min(x + i + 2, x + w), y + h,
                    Aurora.at(t + i / (float) Math.max(w, 1) * 0.6f, 255));
        }
    }

    public static void stars(DrawContext c, int w, int h) {
        float t = Aurora.time();
        long seed = 12345L;
        for (int i = 0; i < 90; i++) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            int x = (int) ((seed >>> 33) % Math.max(w, 1));
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            int y = (int) ((seed >>> 33) % Math.max(h * 3 / 4, 1));
            float tw = (float) (Math.sin(t * 6.2832 * 6 + i) * 0.5 + 0.5);
            int a = 60 + (int) (150 * tw);
            c.fill(x, y, x + 1, y + 1, (a << 24) | 0xCFE8FF);
        }
    }

    private static final Map<Character, String[]> FONT = new HashMap<>();

    static {
        FONT.put('L', new String[]{"X....", "X....", "X....", "X....", "X....", "X....", "XXXXX"});
        FONT.put('U', new String[]{"X...X", "X...X", "X...X", "X...X", "X...X", "X...X", ".XXX."});
        FONT.put('M', new String[]{"X...X", "XX.XX", "X.X.X", "X...X", "X...X", "X...X", "X...X"});
        FONT.put('E', new String[]{"XXXXX", "X....", "X....", "XXXX.", "X....", "X....", "XXXXX"});
        FONT.put('N', new String[]{"X...X", "XX..X", "X.X.X", "X.X.X", "X..XX", "X...X", "X...X"});
        FONT.put('A', new String[]{".XXX.", "X...X", "X...X", "XXXXX", "X...X", "X...X", "X...X"});
        FONT.put('R', new String[]{"XXXX.", "X...X", "X...X", "XXXX.", "X.X..", "X..X.", "X...X"});
    }

    public static int pixelWidth(String s, int px) {
        return s.length() * 6 * px - px;
    }

    public static void pixelText(DrawContext c, String s, int x, int y, int px) {
        float t = Aurora.time();
        int cx = x;
        for (char ch : s.toCharArray()) {
            String[] g = FONT.get(ch);
            if (g != null) {
                for (int row = 0; row < g.length; row++) {
                    for (int col = 0; col < 5; col++) {
                        if (g[row].charAt(col) == 'X') {
                            int gx = cx + col * px;
                            int gy = y + row * px;
                            int color = Aurora.at(t + (gx - x) * 0.0025f + row * 0.012f, 255);
                            c.fill(gx, gy, gx + px - 1, gy + px - 1, color);
                        }
                    }
                }
            }
            cx += 6 * px;
        }
    }
}
