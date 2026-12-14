package dev.lumenar.render;

import dev.lumenar.config.LumenarConfig;
import dev.lumenar.module.Effects;
import dev.lumenar.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.List;
import java.util.Locale;

/** 3D things drawn through our own projection: hitboxes, rings, trails, markers. */
public final class WorldOverlay {
    private WorldOverlay() {}

    private static DrawContext C;
    private static int SW, SH;
    private static TextRenderer TR;

    private static final double[] A = new double[3], B = new double[3];
    private static final double[] PA = new double[3], PB = new double[3];
    private static final double[] POS = new double[3];

    public static void render(DrawContext c, MinecraftClient mc, int sw, int sh) {
        if (mc.player == null || mc.world == null) return;
        if (!Proj.begin(mc, sw, sh)) return;
        C = c;
        SW = sw;
        SH = sh;
        TR = mc.textRenderer;
        long now = System.currentTimeMillis();

        if (Modules.on("Hitboxes")) hitboxes(mc);
        if (Modules.on("TargetESP")) targetEsp(mc, now);
        if (Modules.on("JumpCircles")) jumpCircles(now);
        if (Modules.on("Trails")) trails(now);
        if (Modules.on("ChinaHat")) hat(mc);
        if (Modules.on("Waypoints")) beacons(mc);
        popups(now);
    }

    // ------------------------------------------------------------ primitives

    /** 3D segment. Lines with thickness >= 2 get a soft neon glow underneath. */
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
        int ax = (int) PA[0], ay = (int) PA[1], bx = (int) PB[0], by = (int) PB[1];
        if (thick >= 2) {
            int glow = Aurora.withAlpha(color, ((color >>> 24) & 255) / 5);
            Draw.line(C, ax - 1, ay - 1, bx - 1, by - 1, glow, thick + 2, SW, SH);
        }
        Draw.line(C, ax, ay, bx, by, color, thick, SW, SH);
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

    private static void orbAt(double x, double y, double z, int rgb, int alpha, int radius) {
        if (!Proj.project(x, y, z, PA)) return;
        Draw.orb(C, (int) PA[0], (int) PA[1], radius, rgb, alpha);
    }

    // ------------------------------------------------------------ hitboxes (only what you can see)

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
            if (!mc.player.canSee(e)) continue;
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
            for (int k = 0; k < 6; k++) {
                double ph = time * 2.0 - k * 0.2;
                double yy = y + h * (0.5 + 0.5 * Math.sin(ph));
                int a = k == 0 ? 255 : Math.max(20, 180 - k * 36);
                ring(x, yy, z, r, Aurora.at(ct + k * 0.05f, a), k < 2 ? 2 : 1, 32);
            }
        } else {
            for (int k = 0; k < 3; k++) {
                double a0 = time * 3.0 + k * Math.PI * 2 / 3;
                for (int s = 0; s < 16; s++) {
                    double a1 = a0 - s * 0.09, a2 = a0 - (s + 1) * 0.09;
                    double y1 = y + h * (0.5 + 0.38 * Math.sin(a1 * 1.3));
                    double y2 = y + h * (0.5 + 0.38 * Math.sin(a2 * 1.3));
                    int alpha = (int) (255 * (1 - s / 16.0));
                    seg(x + Math.cos(a1) * r, y1, z + Math.sin(a1) * r,
                            x + Math.cos(a2) * r, y2, z + Math.sin(a2) * r,
                            Aurora.at(ct + k * 0.1f, alpha), s < 6 ? 2 : 1);
                }
                double hy = y + h * (0.5 + 0.38 * Math.sin(a0 * 1.3));
                orbAt(x + Math.cos(a0) * r, hy, z + Math.sin(a0) * r, Aurora.at(ct + k * 0.1f, 255) & 0xFFFFFF, 160, 7);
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
            ring(g[0], g[1], g[2], radius, Aurora.at(t, alpha), 2, 36);
            ring(g[0], g[1], g[2], radius * 0.72, Aurora.at(t + 0.2f, alpha / 2), 1, 30);
            ring(g[0], g[1], g[2], radius * 0.45, Aurora.at(t + 0.4f, alpha / 3), 1, 24);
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
            int col = Aurora.at(t + i * 0.01f, (int) (235 * life));
            seg(a[0], a[1] + 0.08, a[2], b[0], b[1] + 0.08, b[2], col, 2);
            if (ribbon) {
                seg(a[0], a[1] + 0.9, a[2], b[0], b[1] + 0.9, b[2], Aurora.withAlpha(col, (int) (170 * life)), 1);
                if (i % 2 == 0) {
                    seg(b[0], b[1] + 0.08, b[2], b[0], b[1] + 0.9, b[2], Aurora.withAlpha(col, (int) (90 * life)), 1);
                }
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
            ring(x, base, z, rad, Aurora.at(t, 235), 2, 40);
            ring(x, base + (apex - base) * 0.5, z, rad * 0.5, Aurora.at(t + 0.15f, 130), 1, 28);
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI * 2 / 24;
                seg(x, apex, z, x + Math.cos(a) * rad, base, z + Math.sin(a) * rad,
                        Aurora.at(t + i * 0.02f, 120), 1);
            }
            orbAt(x, apex, z, Aurora.at(t, 255) & 0xFFFFFF, 120, 6);
        } else {
            ring(x, head + 0.28, z, 0.36, Aurora.at(t, 255), 2, 36);
            ring(x, head + 0.28, z, 0.30, Aurora.at(t + 0.2f, 130), 1, 30);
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
            seg(wp.x, wp.y, wp.z, wp.x, wp.y + 50, wp.z, Aurora.at(t, 110), 2);
            if (!Proj.project(wp.x, wp.y + 1.6, wp.z, PA)) continue;
            int sx = (int) PA[0], sy = (int) PA[1];
            if (sx < -40 || sx > SW + 40 || sy < -40 || sy > SH + 40) continue;

            Draw.orb(C, sx, sy, 9, Aurora.at(t, 255) & 0xFFFFFF, 90);
            Draw.diamond(C, sx, sy, 5, 0xFF000000);
            Draw.diamond(C, sx, sy, 4, Aurora.at(t, 255));
            String label = wp.name;
            if (m.bool("Distance")) {
                double d = Math.sqrt((wp.x - px) * (wp.x - px) + (wp.y - py) * (wp.y - py) + (wp.z - pz) * (wp.z - pz));
                label += " " + (int) d + "m";
            }
            int tw = TR.getWidth(label);
            Ui.cardFlat(C, sx - tw / 2 - 5, sy + 10, tw + 10, 14, 5, 0xA0);
            C.drawText(TR, label, sx - tw / 2, sy + 13, Ui.TEXT, false);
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
            int rgb = p.amount >= 6f ? 0xFFB347 : p.amount >= 3f ? 0xFFE08A : 0xFFFFFF;
            int tw = TR.getWidth(s);
            C.drawText(TR, s, (int) PA[0] - tw / 2, (int) PA[1], (alpha << 24) | rgb, true);
        }
    }
}
