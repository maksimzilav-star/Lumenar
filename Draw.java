package dev.lumenar.render;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.HashMap;
import java.util.Map;

public final class Draw {
    private Draw() {}

    // ------------------------------------------------------------ colors

    private static int lerpArgb(int a, int b, float f) {
        int aa = (int) (((a >>> 24) & 255) * (1 - f) + ((b >>> 24) & 255) * f);
        int rr = (int) (((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f);
        int gg = (int) (((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f);
        int bb = (int) ((a & 255) * (1 - f) + (b & 255) * f);
        return (aa << 24) | (rr << 16) | (gg << 8) | bb;
    }

    // ------------------------------------------------------------ text

    public static int gradientText(DrawContext c, TextRenderer tr, String s, int x, int y, float phase) {
        return gradientText(c, tr, s, x, y, phase, true);
    }

    public static int gradientText(DrawContext c, TextRenderer tr, String s, int x, int y, float phase, boolean shadow) {
        float t = Aurora.time();
        int cx = x;
        for (int i = 0; i < s.length(); i++) {
            String ch = String.valueOf(s.charAt(i));
            c.drawText(tr, ch, cx, y, Aurora.at(t + phase + i * 0.07f, 255), shadow);
            cx += tr.getWidth(ch);
        }
        return cx - x;
    }

    // ------------------------------------------------------------ shapes

    public static void hLine(DrawContext c, int x, int y, int w, int thickness) {
        float t = Aurora.time();
        for (int i = 0; i < w; i += 2) {
            c.fill(x + i, y, Math.min(x + i + 2, x + w), y + thickness,
                    Aurora.at(t + i / (float) Math.max(w, 1) * 0.8f, 255));
        }
    }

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

    private static int inset(int i, int h, int r) {
        int k = i < r ? i : (i >= h - r ? h - 1 - i : r);
        if (k >= r) return 0;
        double dy = r - k - 0.5;
        return r - (int) Math.round(Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    /** Smooth frosted-glass panel: gradient body, bright rim, soft shadow. */
    public static void glass(DrawContext c, int x, int y, int w, int h, int r, int alpha, boolean shadow) {
        if (w <= 4 || h <= 4) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (shadow) {
            for (int i = 3; i >= 1; i--) rrect(c, x - i, y - i + 3, w + 2 * i, h + 2 * i, r + i, 0x0A000000);
        }
        int aTop = Math.min(255, alpha + 0x1A);
        int topC = (aTop << 24) | 0x2B3552;
        int botC = (alpha << 24) | 0x070A12;
        float denom = Math.max(1, h - 1);

        // straight middle part in one gradient call
        c.fillGradient(x, y + r, x + w, y + h - r,
                lerpArgb(topC, botC, r / denom), lerpArgb(topC, botC, (h - r) / denom));

        // rounded corner rows
        for (int i = 0; i < r; i++) {
            int ins = inset(i, h, r);
            c.fill(x + ins, y + i, x + w - ins, y + i + 1, lerpArgb(topC, botC, i / denom));
            int bi = h - 1 - i;
            c.fill(x + ins, y + bi, x + w - ins, y + bi + 1, lerpArgb(topC, botC, bi / denom));
        }

        // rim
        int rimTop = 0x7A000000 | 0xC8D8FF;
        int rimMid = 0x4A000000 | 0xBFD2FF;
        int rimBot = 0x1C000000 | 0xBFD2FF;
        c.fillGradient(x, y + r, x + 1, y + h - r, rimMid, rimBot);
        c.fillGradient(x + w - 1, y + r, x + w, y + h - r, rimMid, rimBot);
        for (int i = 0; i < r; i++) {
            int ins = inset(i, h, r);
            int col = i == 0 ? rimTop : rimMid;
            if (i == 0) {
                c.fill(x + ins, y, x + w - ins, y + 1, rimTop);
            } else {
                c.fill(x + ins, y + i, x + ins + 1, y + i + 1, col);
                c.fill(x + w - ins - 1, y + i, x + w - ins, y + i + 1, col);
            }
            int bi = h - 1 - i;
            if (i == 0) {
                c.fill(x + ins, y + bi, x + w - ins, y + bi + 1, 0x2A000000 | 0xBFD2FF);
            } else {
                c.fill(x + ins, y + bi, x + ins + 1, y + bi + 1, rimBot);
                c.fill(x + w - ins - 1, y + bi, x + w - ins, y + bi + 1, rimBot);
            }
        }
        // inner specular line
        c.fill(x + r, y + 1, x + w - r, y + 2, 0x1EFFFFFF);
    }

    public static void glass(DrawContext c, int x, int y, int w, int h, int r, int alpha) {
        glass(c, x, y, w, h, r, alpha, true);
    }

    public static void border(DrawContext c, int x, int y, int w, int h, int r, int color) {
        c.fill(x + r, y - 1, x + w - r, y, color);
        c.fill(x + r, y + h, x + w - r, y + h + 1, color);
        c.fill(x - 1, y + r, x, y + h - r, color);
        c.fill(x + w, y + r, x + w + 1, y + h - r, color);
    }

    public static void gradBar(DrawContext c, int x, int y, int w, int h) {
        float t = Aurora.time();
        for (int i = 0; i < w; i += 2) {
            c.fill(x + i, y, Math.min(x + i + 2, x + w), y + h,
                    Aurora.at(t + i / (float) Math.max(w, 1) * 0.6f, 255));
        }
    }

    public static void diamond(DrawContext c, int cx, int cy, int r, int color) {
        for (int d = -r; d <= r; d++) {
            int w = r - Math.abs(d);
            c.fill(cx - w, cy + d, cx + w + 1, cy + d + 1, color);
        }
    }

    /** Soft glowing orb (stacked translucent circles). */
    public static void orb(DrawContext c, int cx, int cy, int r, int rgb, int alpha) {
        for (int i = 0; i < 5; i++) {
            float k = i / 5f;
            int rr = (int) (r * (1 - k * 0.8f));
            if (rr < 1) break;
            rrect(c, cx - rr, cy - rr, rr * 2, rr * 2, rr, ((alpha / 5) << 24) | (rgb & 0xFFFFFF));
        }
    }

    public static void line(DrawContext c, int x1, int y1, int x2, int y2, int color, int thick, int sw, int sh) {
        if ((x1 < 0 && x2 < 0) || (y1 < 0 && y2 < 0) || (x1 > sw && x2 > sw) || (y1 > sh && y2 > sh)) return;
        int dx = Math.abs(x2 - x1), dy = Math.abs(y2 - y1);
        int n = Math.min(Math.max(dx, dy), 6000);
        if (n == 0) {
            c.fill(x1, y1, x1 + thick, y1 + thick, color);
            return;
        }
        double sx = (x2 - x1) / (double) n, sy = (y2 - y1) / (double) n;
        for (int i = 0; i <= n; i++) {
            int x = (int) Math.round(x1 + sx * i);
            int y = (int) Math.round(y1 + sy * i);
            if (x < -1 || y < -1 || x > sw || y > sh) continue;
            c.fill(x, y, x + thick, y + thick, color);
        }
    }

    // ------------------------------------------------------------ backgrounds

    public static void stars(DrawContext c, int w, int h) {
        float t = Aurora.time();
        long seed = 12345L;
        for (int i = 0; i < 110; i++) {
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            int x = (int) ((seed >>> 33) % Math.max(w, 1));
            seed = seed * 6364136223846793005L + 1442695040888963407L;
            int y = (int) ((seed >>> 33) % Math.max(h * 3 / 4, 1));
            float tw = (float) (Math.sin(t * 6.2832 * 6 + i) * 0.5 + 0.5);
            int a = 50 + (int) (160 * tw);
            c.fill(x, y, x + 1, y + 1, (a << 24) | 0xCFE8FF);
        }
    }

    /** Drifting soft light orbs for depth. */
    public static void orbs(DrawContext c, int w, int h) {
        float t = Aurora.time();
        double a = t * 6.2832;
        orb(c, (int) (w * (0.22 + 0.06 * Math.sin(a))), (int) (h * (0.62 + 0.05 * Math.cos(a * 2))),
                Math.max(20, h / 6), Aurora.PALETTE[0], 46);
        orb(c, (int) (w * (0.78 + 0.05 * Math.cos(a))), (int) (h * (0.34 + 0.06 * Math.sin(a * 2))),
                Math.max(24, h / 5), Aurora.PALETTE[3], 40);
        orb(c, (int) (w * (0.52 + 0.08 * Math.sin(a * 3))), (int) (h * (0.80 + 0.03 * Math.cos(a))),
                Math.max(18, h / 7), Aurora.PALETTE[1], 34);
    }

    /** Smooth aurora curtains: soft vertical rays that flow and fade. */
    public static void aurora(DrawContext c, int w, int h, float strength) {
        float t = Aurora.time();
        for (int layer = 0; layer < 2; layer++) {
            for (int x = 0; x < w; x += 2) {
                double u = x / (double) w;
                double flow = Math.sin(u * 9.0 + t * 6.2832 * (layer == 0 ? 2 : 3) + layer * 1.7) * 0.5 + 0.5;
                double flow2 = Math.sin(u * 23.0 - t * 6.2832 * 5 + layer) * 0.5 + 0.5;
                double inten = Math.pow(flow, 1.6) * (0.55 + 0.45 * flow2);
                if (inten < 0.05) continue;

                int base = (int) (h * (0.34 + 0.05 * layer + 0.05 * Math.sin(u * 5.0 + t * 6.2832)));
                int height = (int) (h * (0.16 + 0.30 * inten));
                int a = Math.max(2, (int) (0x78 * strength * inten / (1 + layer * 0.5)));

                int bottom = Aurora.at(0.03f + layer * 0.05f + (float) u * 0.15f, a);
                int top = Aurora.at(0.62f + (float) u * 0.2f + layer * 0.05f, (int) (a * 0.7));
                int clearTop = top & 0x00FFFFFF;
                int clearBot = bottom & 0x00FFFFFF;

                int y0 = base - height;
                int y1 = base - (int) (height * 0.35);
                int fade = Math.max(4, (int) (h * 0.05));
                c.fillGradient(x, y0, x + 2, y1, clearTop, top);
                c.fillGradient(x, y1, x + 2, base, top, bottom);
                c.fillGradient(x, base, x + 2, base + fade, bottom, clearBot);
            }
        }
    }

    public static void vignette(DrawContext c, int w, int h) {
        c.fillGradient(0, h * 2 / 3, w, h, 0x00000000, 0xB0000000);
    }

    // ------------------------------------------------------------ icons (9x9)

    private static final String[][] ICONS = {
            // 0 All
            {"XXXX.XXXX", "XXXX.XXXX", "XXXX.XXXX", "XXXX.XXXX", ".........", "XXXX.XXXX", "XXXX.XXXX", "XXXX.XXXX", "XXXX.XXXX"},
            // 1 Combat
            {"X.......X", ".X.....X.", "..X...X..", "...X.X...", "....X....", "...X.X...", "..X...X..", ".XX...XX.", "XX.....XX"},
            // 2 Render (eye)
            {".........", "..XXXXX..", ".X.....X.", "X...X...X", "X..XXX..X", "X...X...X", ".X.....X.", "..XXXXX..", "........."},
            // 3 HUD
            {"XXXX.XXXX", "X..X.X..X", "X..X.X..X", "XXXX.XXXX", ".........", "XXXX.XXXX", "X..X.X..X", "X..X.X..X", "XXXX.XXXX"},
            // 4 Visual (sparkle)
            {"....X....", "....X....", "...XXX...", ".XXXXXXX.", "XXXXXXXXX", ".XXXXXXX.", "...XXX...", "....X....", "....X...."},
            // 5 Client
            {"..XXXXX..", ".X.....X.", "X..XXX..X", "X.XXXXX.X", "X.XXXXX.X", "X.XXXXX.X", "X..XXX..X", ".X.....X.", "..XXXXX.."},
            // 6 Movement (arrow)
            {"....X....", "...XXX...", "..XXXXX..", ".XXXXXXX.", "...XXX...", "...XXX...", "...XXX...", "...XXX...", "........."}
    };

    public static int iconId(String category) {
        switch (category) {
            case "Combat": return 1;
            case "Render": return 2;
            case "HUD": return 3;
            case "Visual": return 4;
            case "Client": return 5;
            case "Movement": return 6;
            default: return 0;
        }
    }

    public static void icon(DrawContext c, int id, int x, int y, int color) {
        String[] g = ICONS[Math.max(0, Math.min(ICONS.length - 1, id))];
        for (int row = 0; row < g.length; row++) {
            for (int col = 0; col < g[row].length(); col++) {
                if (g[row].charAt(col) == 'X') c.fill(x + col, y + row, x + col + 1, y + row + 1, color);
            }
        }
    }

    // ------------------------------------------------------------ pixel logo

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
                            c.fill(gx - 1, gy - 1, gx + px + 1, gy + px + 1, Aurora.at(t + (gx - x) * 0.0025f, 0x1C));
                        }
                    }
                }
            }
            cx += 6 * px;
        }
        cx = x;
        for (char ch : s.toCharArray()) {
            String[] g = FONT.get(ch);
            if (g != null) {
                for (int row = 0; row < g.length; row++) {
                    for (int col = 0; col < 5; col++) {
                        if (g[row].charAt(col) == 'X') {
                            int gx = cx + col * px;
                            int gy = y + row * px;
                            int color = Aurora.at(t + (gx - x) * 0.0025f + row * 0.012f, 255);
                            c.fill(gx, gy, gx + px, gy + px, color);
                        }
                    }
                }
            }
            cx += 6 * px;
        }
    }
}
