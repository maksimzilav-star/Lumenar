package dev.lumenar.render;

import dev.lumenar.config.LumenarConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderTickCounter;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

public final class HudRenderer {
    private HudRenderer() {}

    private static final Deque<Long> LEFT_CLICKS = new ArrayDeque<>();
    private static final Deque<Long> RIGHT_CLICKS = new ArrayDeque<>();
    private static boolean lastLeft, lastRight;

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;

        LumenarConfig cfg = LumenarConfig.get();
        TextRenderer tr = mc.textRenderer;
        pollClicks(mc);

        int x = 6;
        int y = 6;

        if (cfg.watermark) {
            int w = tr.getWidth("Lumenar") + 14;
            Draw.panel(ctx, x, y, w, 16);
            Draw.gradientText(ctx, tr, "Lumenar", x + 8, y + 4, 0f);
            y += 16 + 4;
        }

        List<String[]> rows = new ArrayList<>();
        if (cfg.fps) rows.add(new String[]{"FPS", String.valueOf(mc.getCurrentFps())});
        if (cfg.ping) rows.add(new String[]{"Ping", getPing(mc) + " ms"});
        if (cfg.coords) rows.add(new String[]{"XYZ", String.format(Locale.ROOT, "%.1f %.1f %.1f",
                mc.player.getX(), mc.player.getY(), mc.player.getZ())});
        if (cfg.cps) rows.add(new String[]{"CPS", cps(LEFT_CLICKS) + " | " + cps(RIGHT_CLICKS)});

        if (!rows.isEmpty()) {
            int labelW = 0, valueW = 0;
            for (String[] r : rows) {
                labelW = Math.max(labelW, tr.getWidth(r[0]));
                valueW = Math.max(valueW, tr.getWidth(r[1]));
            }
            int w = 8 + labelW + 8 + valueW + 6;
            int h = rows.size() * 11 + 5;
            Draw.panel(ctx, x, y, w, h);
            int ry = y + 4;
            for (String[] r : rows) {
                ctx.drawText(tr, r[0], x + 8, ry, Aurora.TEXT_DIM, true);
                ctx.drawText(tr, r[1], x + 8 + labelW + 8, ry, Aurora.TEXT, true);
                ry += 11;
            }
            y += h + 4;
        }

        if (cfg.keystrokes) {
            drawKeystrokes(ctx, mc, tr, x, y);
        }
    }

    private static void drawKeystrokes(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int x, int y) {
        key(ctx, tr, "W", x + 22, y, 20, 20, mc.options.forwardKey.isPressed(), 0.00f);
        key(ctx, tr, "A", x, y + 22, 20, 20, mc.options.leftKey.isPressed(), 0.08f);
        key(ctx, tr, "S", x + 22, y + 22, 20, 20, mc.options.backKey.isPressed(), 0.16f);
        key(ctx, tr, "D", x + 44, y + 22, 20, 20, mc.options.rightKey.isPressed(), 0.24f);
        key(ctx, tr, "LMB", x, y + 44, 31, 20, lastLeft, 0.32f);
        key(ctx, tr, "RMB", x + 33, y + 44, 31, 20, lastRight, 0.40f);
    }

    private static void key(DrawContext ctx, TextRenderer tr, String label, int x, int y, int w, int h,
                            boolean pressed, float phase) {
        float t = Aurora.time();
        ctx.fill(x, y, x + w, y + h, pressed ? Aurora.at(t + phase, 0xA0) : Aurora.BG);
        ctx.fill(x, y, x + w, y + 1, Aurora.at(t + phase, pressed ? 255 : 0x80));
        int tw = tr.getWidth(label);
        ctx.drawText(tr, label, x + (w - tw) / 2, y + (h - 8) / 2 + 1,
                pressed ? 0xFF0B1020 : Aurora.TEXT, !pressed);
    }

    private static int getPing(MinecraftClient mc) {
        if (mc.getNetworkHandler() == null || mc.player == null) return 0;
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 0 : entry.getLatency();
    }

    private static void pollClicks(MinecraftClient mc) {
        long window = mc.getWindow().getHandle();
        boolean inWorld = mc.currentScreen == null;
        boolean left = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean right = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        long now = System.currentTimeMillis();
        if (inWorld && left && !lastLeft) LEFT_CLICKS.addLast(now);
        if (inWorld && right && !lastRight) RIGHT_CLICKS.addLast(now);
        lastLeft = left;
        lastRight = right;
    }

    private static int cps(Deque<Long> clicks) {
        long cutoff = System.currentTimeMillis() - 1000L;
        while (!clicks.isEmpty() && clicks.peekFirst() < cutoff) clicks.pollFirst();
        return clicks.size();
    }
}
