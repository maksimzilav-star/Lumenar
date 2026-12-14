package dev.lumenar.render;

import net.minecraft.client.gui.DrawContext;

import java.time.LocalDate;

/** Cozy pixel winter night drawn with plain fills: forest, cabin, tree, glowing year sign, snow. */
public final class Scene {
    private Scene() {}

    private static long seed;

    private static int rnd(int n) {
        seed = seed * 6364136223846793005L + 1442695040888963407L;
        return (int) ((seed >>> 33) % Math.max(1, n));
    }

    private static void pine(DrawContext c, int x, int base, int hgt, int col, int snow) {
        int tiers = 5;
        int th = Math.max(2, hgt / tiers);
        for (int t = 0; t < tiers; t++) {
            int tw = ((int) (th * (1.4 + t * 1.1))) | 1;
            int y = base - hgt + t * th;
            c.fill(x - tw / 2, y, x + tw / 2 + 1, y + th, col);
            c.fill(x - tw / 2, y, x + tw / 2 + 1, y + 1, snow);
        }
    }

    private static void forest(DrawContext c, int w, int base, int offX, int count, int minH, int maxH,
                               int col, int snow, long seedVal) {
        seed = seedVal;
        for (int i = 0; i < count; i++) {
            int x = rnd(w + 60) - 30 + offX;
            int h = minH + rnd(maxH - minH + 1);
            pine(c, x, base, h, col, snow);
        }
    }

    private static void cabin(DrawContext c, int x, int base, int u, double sec, boolean low) {
        int bw = 26 * u, bh = 11 * u;
        c.fill(x, base - bh, x + bw, base, 0xFF3A2315);
        c.fill(x, base - bh, x + bw, base - bh + 1, 0xFF4B2E1C);
        // roof (snow covered)
        int roofH = 8 * u, rw = bw + 4 * u;
        for (int r = 0; r < roofH; r++) {
            int wr = Math.max(2, rw * (r + 1) / roofH);
            int cx = x + bw / 2;
            int col = r < roofH / 3 ? 0xFFC5D3EE : 0xFF8FA3CC;
            c.fill(cx - wr / 2, base - bh - roofH + r, cx + wr / 2, base - bh - roofH + r + 1, col);
        }
        c.fill(x - 2 * u, base - bh, x + bw + 2 * u, base - bh + 1, 0xFF2A180E);
        // windows + warm glow
        int wy = base - bh + 3 * u;
        int[] wxs = {x + 4 * u, x + bw - 8 * u};
        for (int wx : wxs) {
            c.fill(wx - 1, wy - 1, wx + 4 * u + 1, wy + 4 * u + 1, 0xFF1E0F08);
            c.fill(wx, wy, wx + 4 * u, wy + 4 * u, 0xFFFFC857);
            c.fill(wx + 2 * u - 1, wy, wx + 2 * u, wy + 4 * u, 0xFFB5651D);
            if (!low) Draw.orb(c, wx + 2 * u, wy + 2 * u, 8 * u, 0xFFB347, 70);
        }
        // door
        c.fill(x + bw / 2 - u, base - 6 * u, x + bw / 2 + 2 * u, base, 0xFF24130A);
        // string lights under the roof edge
        int[] cols = {0xFFFF6B6B, 0xFFFFD166, 0xFF7CFFB2, 0xFF7FB7FF};
        int n = 0;
        for (int lx = x - 2 * u; lx < x + bw + 2 * u; lx += 3 * u) {
            double tw = 0.6 + 0.4 * Math.sin(sec * 3 + n * 1.3);
            c.fill(lx, base - bh + u, lx + u + 1, base - bh + 2 * u + 1, ((int) (255 * tw) << 24) | (cols[n % 4] & 0xFFFFFF));
            n++;
        }
    }

    private static void xmasTree(DrawContext c, int x, int base, int hgt, double sec, boolean low) {
        int tiers = 7;
        int th = Math.max(3, hgt / tiers);
        int[] cols = {0xFFFF5C6B, 0xFFFFD166, 0xFF7CFFB2, 0xFF7FB7FF, 0xFFF28BFF};
        for (int t = 0; t < tiers; t++) {
            int tw = ((int) (th * (1.2 + t * 0.95))) | 1;
            int y = base - hgt + t * th;
            c.fill(x - tw / 2, y, x + tw / 2 + 1, y + th, 0xFF0B3626);
            c.fill(x - tw / 2, y, x + tw / 2 + 1, y + 1, 0xFF9FB6D8);
            for (int i = 0; i < 4; i++) {
                int lx = x - tw / 2 + 3 + (tw - 6) * i / 3;
                double tw2 = 0.55 + 0.45 * Math.sin(sec * 3.2 + t * 2.1 + i * 1.7);
                int ly = y + th / 2 + ((i + t) % 2) * 2;
                c.fill(lx, ly, lx + 2, ly + 2, ((int) (255 * tw2) << 24) | (cols[(t + i) % 5] & 0xFFFFFF));
            }
        }
        c.fill(x - 2, base, x + 3, base + th / 2 + 1, 0xFF3A2315);
        // star
        int sy = base - hgt - 4;
        Draw.diamond(c, x, sy, 4, 0xFFFFE08A);
        if (!low) Draw.orb(c, x, sy, 14, 0xFFE08A, 90);
        // gifts
        c.fill(x - th * 2, base - 3, x - th * 2 + 6, base + 3, 0xFFD9453A);
        c.fill(x + th * 2 - 4, base - 4, x + th * 2 + 3, base + 3, 0xFF3A8FD9);
    }

    public static void render(DrawContext c, int w, int h, int mx, int my) {
        long now = System.currentTimeMillis();
        double sec = (now % 1_000_000L) / 1000.0;
        boolean low = Draw.lowGlass;
        int u = Math.max(1, h / 180);
        int horizon = (int) (h * 0.70);
        double par = (mx - w / 2.0) / Math.max(1, w);

        // sky + stars + aurora
        c.fillGradient(0, 0, w, horizon, 0xFF040813, 0xFF16294D);
        Draw.stars(c, w, h);
        if (!low) Draw.aurora(c, w, h, 0.85f, 6);

        // far and mid forest
        forest(c, w, horizon, (int) (par * -8), low ? 14 : 24, 9 * u, 15 * u, 0xFF0F1E38, 0xFF52698F, 11);

        // sign with the new year in warm lights
        int year = LocalDate.now().getYear() + (LocalDate.now().getMonthValue() == 12 ? 1 : 0);
        String ys = String.valueOf(year);
        int px = Math.max(2, u * 2);
        int sw = Draw.pixelWidth(ys, px);
        int sx = w / 2 - sw / 2 + (int) (par * -10);
        int sy = horizon - 7 * px - 7 * u;
        if (!low) Draw.orb(c, sx + sw / 2, sy + 3 * px, sw / 2 + 4 * u, 0xFFB347, 60);
        c.fill(sx - 4, sy - 4, sx + sw + 4, sy + 7 * px + 4, 0xFF0A101E);
        c.fill(sx - 4, sy - 4, sx + sw + 4, sy - 3, 0xFF2A3550);
        c.fill(sx + 4, sy + 7 * px + 4, sx + 7, horizon + 4 * u, 0xFF1A2236);
        c.fill(sx + sw - 7, sy + 7 * px + 4, sx + sw - 4, horizon + 4 * u, 0xFF1A2236);
        Draw.pixelLights(c, ys, sx, sy, px, 0xFFB347, sec);

        // cabin (left) and Christmas tree (right)
        cabin(c, (int) (w * 0.10) + (int) (par * -12), horizon + 2 * u, u, sec, low);
        xmasTree(c, (int) (w * 0.86) + (int) (par * -12), horizon + 3 * u, 56 * u, sec, low);

        forest(c, w, horizon + 2 * u, (int) (par * -16), low ? 8 : 14, 14 * u, 22 * u, 0xFF0A1429, 0xFF43587D, 17);

        // snowy ground
        c.fillGradient(0, horizon + 2 * u, w, h, 0xFF2F4670, 0xFF0A1122);
        for (int i = 0; i < (low ? 20 : 50); i++) {
            seed = 777L + i * 31L;
            int gx = rnd(w), gy = horizon + 4 * u + rnd(h - horizon - 4 * u);
            double tw = 0.3 + 0.7 * Math.sin(sec * 2.0 + i);
            if (tw > 0.6) c.fill(gx, gy, gx + 1, gy + 1, ((int) (170 * tw) << 24) | 0xDDEBFF);
        }

        // near trees on both sides
        seed = 31L;
        for (int i = 0; i < (low ? 3 : 6); i++) {
            int xl = rnd(Math.max(1, w / 8)) + (int) (par * -26);
            int xr = w - rnd(Math.max(1, w / 8)) + (int) (par * -26);
            int th = 26 * u + rnd(10 * u);
            pine(c, xl, h - 4 * u, th, 0xFF060C18, 0xFF2F4468);
            pine(c, xr, h - 4 * u, th, 0xFF060C18, 0xFF2F4468);
        }

        // falling snow
        int flakes = low ? 30 : 90;
        for (int i = 0; i < flakes; i++) {
            seed = 9000L + i * 97L;
            double fx = rnd(10000) / 10000.0 * w;
            double fy = rnd(10000) / 10000.0 * h;
            double speed = 14 + rnd(30);
            double drift = 6 + rnd(10);
            double x = (fx + Math.sin(sec * 0.8 + i) * drift + sec * 4) % w;
            double y = (fy + sec * speed) % h;
            int size = (i % 5 == 0) ? 2 : 1;
            int a = 110 + rnd(110);
            c.fill((int) x, (int) y, (int) x + size, (int) y + size, (a << 24) | 0xEAF3FF);
        }
    }
}
