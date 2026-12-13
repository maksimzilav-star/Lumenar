package dev.lumenar.render;

import dev.lumenar.config.LumenarConfig;
import dev.lumenar.module.Effects;
import dev.lumenar.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;

import java.util.List;
import java.util.Locale;

/** 3D things drawn through our own projection: ESP, hitboxes, rings, trails, markers. */
public final class WorldOverlay {
    private WorldOverlay() {}

    private static DrawContext C;
    private static int SW, SH;
    private static TextRenderer TR;

    private static final double[] A = new double[3], B = new double[3];
    private static final double[] PA = new double[3], PB = new double[3];
    private static final double[] POS = new double[3];
    private static final double[] RECT = new double[4];

    public static void render(DrawContext c, MinecraftClient mc, int sw, int sh) {
        if (mc.player == null || mc.world == null) return;
        if (!Proj.begin(mc, sw, sh)) return;
        C = c;
        SW = sw;
        SH = sh;
        TR = mc.textRenderer;
        long now = System.currentTimeMillis();

        if (Modules.on("Hitboxes")) hitboxes(mc);
        if (Modules.on("ESP")) esp(mc);
        if (Modules.on("TargetESP")) targetEsp(mc, now);
        if (Modules.on("JumpCircles")) jumpCircles(now);
        if (Modules.on("Trails")) trails(now);
        if (Modules.on("ChinaHat")) hat(mc);
        if (Modules.on("Waypoints")) beacons(mc);
        popups(now);
    }

    // ------------------------------------------------------------ primitives

    private static void seg(double x1, double y1, double z1, double x2, double y2, double z2, int color, int thick) {
        Proj.cam(x1, y1, z1, A);
        Proj.cam(x2, y2, z2, B);
        double near = 0.05;
        if (A[2] < near && B[2] < near) return;
        if (A[2] < near) {
            double t = (near - A[2]) / (B[2] - A[2]);
            A[0] += (B[0] - A[0]) * t;
            A[1] += (B[1] - A[1]) * t;
            A[2] = near;
        } else if (B[2] < near) {
            double t = (near - B[2]) / (A[2] - B[2]);
            B[0] += (A[0] - B[0]) * t;
            B[1] += (A[1] - B[1]) * t;
            B[2] = near;
        }
        if (!Proj.screen(A[0], A[1], A[2], PA) || !Proj.screen(B[0], B[1], B[2], PB)) return;
        Draw.line(C, (int) PA[0], (int) PA[1], (int) PB[0], (int) PB[1], color, thick, SW, SH);
    }

    private static void box3d(double x, double y, double z, double hw, double h, int color, int thick) {
        double x0 = x - hw, x1 = x + hw, y0 = y, y1 = y + h, z0 = z - hw, z1 = z + hw;
        seg(x0, y0, z0, x1, y0, z0, color, thick);
        seg(x1, y0, z0, x1, y0, z1, color, thick);
        seg(x1, y0, z1, x0, y0, z1, color, thick);
        seg(x0, y0, z1, x0, y0, z0, color, thick);
        seg(x0, y1, z0, x1, y1, z0, color, thick);
        seg(x1, y1, z0, x1, y1, z1, color, thick);
        seg(x1, y1, z1, x0, y1, z1, color, thick);
        seg(x0, y1, z1, x0, y1, z0, color, thick);
        seg(x0, y0, z0, x0, y1, z0, color, thick);
        seg(x1, y0, z0, x1, y1, z0, color, thick);
        seg(x1, y0, z1, x1, y1, z1, color, thick);
        seg(x0, y0, z1, x0, y1, z1, color, thick);
    }

    private static void ring(double cx, double y, double cz, double r, int color, int thick, int n) {
        double px = cx + r, pz = cz;
        for (int i = 1; i <= n; i++) {
            double a = i * Math.PI * 2 / n;
            double nx = cx + Math.cos(a) * r, nz = cz + Math.sin(a) * r;
            seg(px, y, pz, nx, y, nz, color, thick);
            px = nx;
            pz = nz;
        }
    }

    private static boolean rect2d(double x, double y, double z, double hw, double h) {
        double minX = 1e9, minY = 1e9, maxX = -1e9, maxY = -1e9;
        for (int i = 0; i < 8; i++) {
            double px = x + ((i & 1) == 0 ? -hw : hw);
            double py = y + ((i & 2) == 0 ? 0 : h);
            double pz = z + ((i & 4) == 0 ? -hw : hw);
            if (!Proj.project(px, py, pz, PA)) return false;
            minX = Math.min(minX, PA[0]);
            minY = Math.min(minY, PA[1]);
            maxX = Math.max(maxX, PA[0]);
            maxY = Math.max(maxY, PA[1]);
        }
        RECT[0] = minX;
        RECT[1] = minY;
        RECT[2] = maxX;
        RECT[3] = maxY;
        return true;
    }

    private static void frame(int x1, int y1, int x2, int y2, int col) {
        C.fill(x1, y1, x2, y1 + 1, col);
        C.fill(x1, y2 - 1, x2, y2, col);
        C.fill(x1, y1, x1 + 1, y2, col);
        C.fill(x2 - 1, y1, x2, y2, col);
    }

    // ------------------------------------------------------------ ESP

    private static void esp(MinecraftClient mc) {
        Modules.Mod m = Modules.get("ESP");
        int style = m.idx("Style");
        double range = m.num("Range");
        boolean names = m.bool("Names"), health = m.bool("Health"), dist = m.bool("Distance");
        float t = Aurora.time();
        int count = 0;

        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || !(e instanceof LivingEntity le)) continue;
            boolean isPlayer = e instanceof PlayerEntity;
            if (isPlayer ? !m.bool("Players") : !m.bool("Mobs")) continue;
            float d = mc.player.distanceTo(e);
            if (d > range) continue;
            if (++count > 48) break;

            Effects.lerp(e, POS);
            double hw = e.getWidth() / 2.0 + 0.02, h = e.getHeight() + 0.05;
            if (!rect2d(POS[0], POS[1], POS[2], hw, h)) continue;
            int x1 = (int) RECT[0], y1 = (int) RECT[1], x2 = (int) RECT[2], y2 = (int) RECT[3];
            if (x2 - x1 < 2 || y2 - y1 < 2) continue;

            int col = isPlayer ? Aurora.at(t, 255) : (e instanceof Monster ? 0xFFFF7A6B : 0xFF7CFFB2);

            if (style == 2) {
                box3d(POS[0], POS[1], POS[2], hw, h, col, 1);
            } else if (style == 1) {
                frame(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xFF000000);
                frame(x1, y1, x2, y2, col);
                frame(x1 + 1, y1 + 1, x2 - 1, y2 - 1, 0xFF000000);
            } else {
                int len = Math.max(3, Math.min(12, (int) (Math.min(x2 - x1, y2 - y1) * 0.3)));
                int[][] s = {
                        {x1, y1, x1 + len, y1 + 1}, {x1, y1, x1 + 1, y1 + len},
                        {x2 - len, y1, x2, y1 + 1}, {x2 - 1, y1, x2, y1 + len},
                        {x1, y2 - 1, x1 + len, y2}, {x1, y2 - len, x1 + 1, y2},
                        {x2 - len, y2 - 1, x2, y2}, {x2 - 1, y2 - len, x2, y2}
                };
                for (int[] q : s) C.fill(q[0] - 1, q[1] - 1, q[2] + 1, q[3] + 1, 0xFF000000);
                for (int[] q : s) C.fill(q[0], q[1], q[2], q[3], col);
            }

            if (health) {
                float frac = Math.max(0f, Math.min(1f, le.getHealth() / Math.max(1f, le.getMaxHealth())));
                int bx = x1 - 5;
                C.fill(bx - 1, y1 - 1, bx + 3, y2 + 1, 0xCC000000);
                int top = y2 - (int) ((y2 - y1) * frac);
                C.fill(bx, top, bx + 2, y2, Aurora.mix(0xFFFF5C6B, 0xFF7CFFB2, frac));
            }

            if (names) {
                String label = le.getName().getString();
                if (dist) label += " " + (int) d + "m";
                int tw = TR.getWidth(label);
                int cx = (x1 + x2) / 2;
                Draw.rrect(C, cx - tw / 2 - 4, y1 - 14, tw + 8, 12, 4, 0xB00B0E17);
                C.drawText(TR, label, cx - tw / 2, y1 - 12, Ui.TEXT, false);
            }
        }
    }

    // ------------------------------------------------------------ hitboxes

    private static void hitboxes(MinecraftClient mc) {
        Modules.Mod m = Modules.get("Hitboxes");
        double range = m.num("Range");
        float t = Aurora.time();
        int count = 0;
        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || !(e instanceof LivingEntity)) continue;
            boolean isPlayer = e instanceof PlayerEntity;
            if (isPlayer ? !m.bool("Players") : !m.bool("Mobs")) continue;
            if (mc.player.distanceTo(e) > range) continue;
            if (++count > 20) break;

            Effects.lerp(e, POS);
            double hw = e.getWidth() / 2.0, h = e.getHeight();
            double x = POS[0], y = POS[1], z = POS[2];
            box3d(x, y, z, hw, h, Aurora.at(t, 255), 1);

            double eye = y + (e.getEyeY() - e.getY());
            if (m.bool("Eye line")) {
                int red = 0xFFFF4D4D;
                seg(x - hw, eye, z - hw, x + hw, eye, z - hw, red, 1);
                seg(x + hw, eye, z - hw, x + hw, eye, z + hw, red, 1);
                seg(x + hw, eye, z + hw, x - hw, eye, z + hw, red, 1);
                seg(x - hw, eye, z + hw, x - hw, eye, z - hw, red, 1);
            }
            if (m.bool("Look vector")) {
                double yr = Math.toRadians(e.getYaw()), pr = Math.toRadians(e.getPitch());
                double lx = -Math.sin(yr) * Math.cos(pr), ly = -Math.sin(pr), lz = Math.cos(yr) * Math.cos(pr);
                seg(x, eye, z, x + lx * 2.0, eye + ly * 2.0, z + lz * 2.0, 0xFF4D7DFF, 1);
            }
        }
    }

    // ------------------------------------------------------------ target ring

    private static void targetEsp(MinecraftClient mc, long now) {
        LivingEntity t = Effects.currentTarget(mc);
        if (t == null || t == mc.player) return;
        Modules.Mod m = Modules.get("TargetESP");
        double speed = m.num("Speed");
        Effects.lerp(t, POS);
        double x = POS[0], y = POS[1], z = POS[2];
        double r = t.getWidth() * 0.9 + 0.2, h = t.getHeight();
        double time = now / 1000.0 * speed;
        float ct = Aurora.time();

        if (m.idx("Style") == 0) {
            for (int k = 0; k < 5; k++) {
                double ph = time * 2.0 - k * 0.18;
                double yy = y + h * (0.5 + 0.5 * Math.sin(ph));
                int a = k == 0 ? 255 : Math.max(24, 190 - k * 45);
                ring(x, yy, z, r, Aurora.at(ct + k * 0.05f, a), k == 0 ? 2 : 1, 28);
            }
        } else {
            for (int k = 0; k < 3; k++) {
                double a0 = time * 3.0 + k * Math.PI * 2 / 3;
                for (int s = 0; s < 14; s++) {
                    double a1 = a0 - s * 0.1, a2 = a0 - (s + 1) * 0.1;
                    double y1 = y + h * (0.5 + 0.38 * Math.sin(a1 * 1.3));
                    double y2 = y + h * (0.5 + 0.38 * Math.sin(a2 * 1.3));
                    int alpha = (int) (255 * (1 - s / 14.0));
                    seg(x + Math.cos(a1) * r, y1, z + Math.sin(a1) * r,
                            x + Math.cos(a2) * r, y2, z + Math.sin(a2) * r,
                            Aurora.at(ct + k * 0.1f, alpha), s < 5 ? 2 : 1);
                }
            }
        }
    }

    // ------------------------------------------------------------ jump circles / trails

    private static void jumpCircles(long now) {
        Modules.Mod m = Modules.get("JumpCircles");
        double R = m.num("Radius");
        float t = Aurora.time();
        for (double[] g : Effects.RINGS) {
            double age = (now - (long) g[3]) / 800.0;
            if (age < 0 || age >= 1) continue;
            double eased = 1 - Math.pow(1 - age, 3);
            double radius = R * eased;
            int alpha = (int) (255 * Math.pow(1 - age, 1.5));
            ring(g[0], g[1], g[2], radius, Aurora.at(t, alpha), 2, 32);
            ring(g[0], g[1], g[2], radius * 0.75, Aurora.at(t + 0.2f, alpha / 2), 1, 28);
        }
    }

    private static void trails(long now) {
        Modules.Mod m = Modules.get("Trails");
        boolean ribbon = m.idx("Mode") == 0;
        double maxAge = m.num("Length") * 50.0;
        float t = Aurora.time();
        List<double[]> pts = Effects.TRAIL;
        for (int i = 1; i < pts.size(); i++) {
            double[] a = pts.get(i - 1), b = pts.get(i);
            double life = 1.0 - (now - b[3]) / maxAge;
            if (life <= 0) continue;
            int col = Aurora.at(t + i * 0.01f, (int) (230 * life));
            seg(a[0], a[1] + 0.08, a[2], b[0], b[1] + 0.08, b[2], col, 2);
            if (ribbon) {
                seg(a[0], a[1] + 0.9, a[2], b[0], b[1] + 0.9, b[2], col, 1);
                if (i % 3 == 0) seg(b[0], b[1] + 0.08, b[2], b[0], b[1] + 0.9, b[2], Aurora.withAlpha(col, (int) (110 * life)), 1);
            }
        }
    }

    // ------------------------------------------------------------ hat

    private static void hat(MinecraftClient mc) {
        Modules.Mod m = Modules.get("ChinaHat");
        if (m.bool("Third person only") && mc.options.getPerspective().isFirstPerson()) return;
        Effects.lerp(mc.player, POS);
        double x = POS[0], z = POS[2];
        double head = POS[1] + mc.player.getHeight();
        float t = Aurora.time();

        if (m.idx("Shape") == 0) {
            double apex = head + 0.42, base = head + 0.04, rad = 0.66;
            ring(x, base, z, rad, Aurora.at(t, 230), 1, 36);
            ring(x, base + (apex - base) * 0.5, z, rad * 0.5, Aurora.at(t + 0.15f, 120), 1, 24);
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI * 2 / 16;
                seg(x, apex, z, x + Math.cos(a) * rad, base, z + Math.sin(a) * rad,
                        Aurora.at(t + i * 0.03f, 130), 1);
            }
        } else {
            ring(x, head + 0.28, z, 0.36, Aurora.at(t, 255), 2, 32);
            ring(x, head + 0.28, z, 0.30, Aurora.at(t + 0.2f, 120), 1, 28);
        }
    }

    // ------------------------------------------------------------ waypoints

    private static void beacons(MinecraftClient mc) {
        Modules.Mod m = Modules.get("Waypoints");
        if (!m.bool("Beacons")) return;
        List<LumenarConfig.Waypoint> wps = LumenarConfig.get().waypoints;
        if (wps.isEmpty()) return;
        String dim = mc.world.getRegistryKey().getValue().toString();
        float t = Aurora.time();
        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();

        for (LumenarConfig.Waypoint wp : wps) {
            if (!dim.equals(wp.dim)) continue;
            seg(wp.x, wp.y, wp.z, wp.x, wp.y + 50, wp.z, Aurora.at(t, 90), 1);
            if (!Proj.project(wp.x, wp.y + 1.6, wp.z, PA)) continue;
            int sx = (int) PA[0], sy = (int) PA[1];
            if (sx < -40 || sx > SW + 40 || sy < -40 || sy > SH + 40) continue;

            Draw.diamond(C, sx, sy, 5, 0xFF000000);
            Draw.diamond(C, sx, sy, 4, Aurora.at(t, 255));
            String label = wp.name;
            if (m.bool("Distance")) {
                double d = Math.sqrt((wp.x - px) * (wp.x - px) + (wp.y - py) * (wp.y - py) + (wp.z - pz) * (wp.z - pz));
                label += " " + (int) d + "m";
            }
            int tw = TR.getWidth(label);
            Draw.rrect(C, sx - tw / 2 - 4, sy + 9, tw + 8, 12, 4, 0xB00B0E17);
            C.drawText(TR, label, sx - tw / 2, sy + 11, Ui.TEXT, false);
        }
    }

    // ------------------------------------------------------------ damage numbers

    private static void popups(long now) {
        Effects.POPUPS.removeIf(p -> now - p.time > 900);
        for (Effects.Popup p : Effects.POPUPS) {
            double age = (now - p.time) / 900.0;
            if (!Proj.project(p.x, p.y + age * 0.9, p.z, PA)) continue;
            String s = "-" + String.format(Locale.ROOT, "%.1f", p.amount);
            int alpha = Math.max(8, (int) (255 * (1 - age)));
            int tw = TR.getWidth(s);
            C.drawText(TR, s, (int) PA[0] - tw / 2, (int) PA[1], (alpha << 24) | 0xFF6B7C, true);
        }
    }
}
