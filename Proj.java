package dev.lumenar.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/** Own world -> screen projection (no access to render matrices needed). */
public final class Proj {
    private Proj() {}

    private static double cx, cy, cz;
    private static double fx, fy, fz;
    private static double rx, rz;
    private static double ux, uy, uz;
    private static double tanHalf, aspect;
    private static int W, H;

    public static boolean begin(MinecraftClient mc, int sw, int sh) {
        if (mc.player == null || mc.gameRenderer == null) return false;
        Vec3d cp = mc.gameRenderer.getCamera().getCameraPos();
        cx = cp.x;
        cy = cp.y;
        cz = cp.z;

        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        if (mc.options.getPerspective().isFrontView()) {
            yaw += 180f;
            pitch = -pitch;
        }
        double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
        fx = -Math.sin(yr) * Math.cos(pr);
        fy = -Math.sin(pr);
        fz = Math.cos(yr) * Math.cos(pr);
        rx = -Math.cos(yr);
        rz = -Math.sin(yr);
        ux = -rz * fy;
        uy = rz * fx - rx * fz;
        uz = rx * fy;

        double fov = mc.options.getFov().getValue();
        tanHalf = Math.tan(Math.toRadians(fov) / 2.0);
        W = sw;
        H = sh;
        aspect = sw / (double) Math.max(1, sh);
        return true;
    }

    /** Camera-space coordinates: out = {right, up, depth}. */
    public static void cam(double x, double y, double z, double[] out) {
        double dx = x - cx, dy = y - cy, dz = z - cz;
        out[0] = dx * rx + dz * rz;
        out[1] = dx * ux + dy * uy + dz * uz;
        out[2] = dx * fx + dy * fy + dz * fz;
    }

    public static boolean screen(double xc, double yc, double depth, double[] out) {
        if (depth < 0.02) return false;
        double sx = (xc / (depth * tanHalf * aspect)) * 0.5 + 0.5;
        double sy = 0.5 - (yc / (depth * tanHalf)) * 0.5;
        out[0] = Math.max(-30000, Math.min(30000, sx * W));
        out[1] = Math.max(-30000, Math.min(30000, sy * H));
        out[2] = depth;
        return true;
    }

    private static final double[] TMP = new double[3];

    public static boolean project(double x, double y, double z, double[] out) {
        cam(x, y, z, TMP);
        return screen(TMP[0], TMP[1], TMP[2], out);
    }
}
