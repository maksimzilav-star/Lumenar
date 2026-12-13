package dev.lumenar.render;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.HashMap;
import java.util.Map;

public final class Draw {
    private Draw() {}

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

    /** 1px border along the straight parts of a rounded rect (no corners). */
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

    /** Pixel line for world overlays. */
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

    /** Layered aurora ribbons across the top of the screen. */
    public static void aurora(DrawContext c, int w, int h, float strength) {
        float t = Aurora.time();
        int step = 3;
        for (int layer = 0; layer < 3; layer++) {
            float ph = layer * 0.33f;
            for (int x = 0; x < w; x += step) {
                double wave = Math.sin(x * 0.011 * (1 + layer * 0.35) + t * 6.2832 * (1 + layer) + layer * 2.1);
                double wave2 = Math.sin(x * 0.004 - t * 6.2832 * 0.5 + layer);
                int top = (int) (h * (0.05 + 0.09 * layer + 0.07 * wave));
                int len = (int) (h * (0.18 + 0.10 * (wave2 * 0.5 + 0.5)));
                int mid = top + len / 2;
                int bot = top + len;
                int alpha = (int) (0x5A * strength / (1 + layer * 0.45f));
                int col = Aurora.at(t + ph + x / (float) w * 0.6f, alpha);
                int clear = col & 0x00FFFFFF;
                c.fillGradient(x, top, x + step, mid, clear, col);
                c.fillGradient(x, mid, x + step, bot, col, clear);
            }
        }
    }

    public static void curtains(DrawContext c, int w, int h) {
        aurora(c, w, h, 0.8f);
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
            {"..XXXXX..", ".X.....X.", "X..XXX..X", "X.XXXXX.X", "X.XXXXX.X", "X.XXXXX.X", "X..XXX..X", ".X.....X.", "..XXXXX.."}
    };

    public static int iconId(String category) {
        switch (category) {
            case "Combat": return 1;
            case "Render": return 2;
            case "HUD": return 3;
            case "Visual": return 4;
            case "Client": return 5;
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
        // soft glow underneath
        int cx = x;
        for (char ch : s.toCharArray()) {
            String[] g = FONT.get(ch);
            if (g != null) {
                for (int row = 0; row < g.length; row++) {
                    for (int col = 0; col < 5; col++) {
                        if (g[row].charAt(col) == 'X') {
                            int gx = cx + col * px;
                            int gy = y + row * px;
                            c.fill(gx - 1, gy - 1, gx + px, gy + px, Aurora.at(t + (gx - x) * 0.0025f, 0x22));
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
                            c.fill(gx, gy, gx + px - 1, gy + px - 1, color);
                        }
                    }
                }
            }
            cx += 6 * px;
        }
    }
}
