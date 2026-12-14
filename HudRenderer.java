package dev.lumenar.render;

import dev.lumenar.LumenarClient;
import dev.lumenar.config.LumenarConfig;
import dev.lumenar.module.Effects;
import dev.lumenar.module.Modules;
import dev.lumenar.module.Zoom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

public final class HudRenderer {
    private HudRenderer() {}

    private static final Deque<Long> LEFT_CLICKS = new ArrayDeque<>();
    private static final Deque<Long> RIGHT_CLICKS = new ArrayDeque<>();
    private static boolean lastLeft, lastRight;
    private static ItemStack[] cdStacks;

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.options.hudHidden) return;

        Zoom.update(mc, LumenarClient.zoomDown());

        TextRenderer tr = mc.textRenderer;
        pollClicks(mc);
        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();

        Modules.Mod nr = Modules.get("NoRender");
        if (nr.enabled && nr.bool("No hurt cam")) mc.player.hurtTime = 0;

        Atmosphere.render(ctx, sw, sh);
        WorldOverlay.render(ctx, mc, sw, sh);

        float t = Aurora.time();
        int x = 8;
        int y = 8;

        if (Modules.on("Watermark")) {
            String name = "Lumenar";
            int w = tr.getWidth(name) + 30;
            Ui.card(ctx, x, y, w, 20);
            Draw.rrect(ctx, x + 9, y + 8, 4, 4, 2, Aurora.at(t, 255));
            Draw.gradientText(ctx, tr, name, x + 18, y + 6, 0f, false);
            y += 26;
        }

        List<String[]> rows = new ArrayList<>();
        if (Modules.on("FPS")) rows.add(new String[]{"FPS", String.valueOf(mc.getCurrentFps())});
        if (Modules.on("Ping")) rows.add(new String[]{"Ping", getPing(mc) + " ms"});
        if (Modules.on("Coordinates")) rows.add(new String[]{"XYZ", String.format(Locale.ROOT, "%.1f  %.1f  %.1f",
                mc.player.getX(), mc.player.getY(), mc.player.getZ())});
        if (Modules.on("CPS")) rows.add(new String[]{"CPS", cps(LEFT_CLICKS) + "  |  " + cps(RIGHT_CLICKS)});

        if (!rows.isEmpty()) {
            int labelW = 0, valueW = 0;
            for (String[] r : rows) {
                labelW = Math.max(labelW, tr.getWidth(r[0]));
                valueW = Math.max(valueW, tr.getWidth(r[1]));
            }
            int w = 10 + labelW + 16 + valueW + 10;
            int h = rows.size() * 12 + 8;
            Ui.card(ctx, x, y, w, h);
            int ry = y + 5;
            for (String[] r : rows) {
                ctx.drawText(tr, r[0], x + 10, ry, Ui.DIM, false);
                ctx.drawText(tr, r[1], x + w - 10 - tr.getWidth(r[1]), ry, Ui.TEXT, false);
                ry += 12;
            }
            y += h + 6;
        }

        if (Modules.on("Keystrokes")) {
            drawKeystrokes(ctx, mc, tr, x, y);
            y += 78;
        }

        if (Modules.on("ArmorHUD")) y = armor(ctx, mc, tr, x, y);

        int ry = 8;
        if (Modules.on("PotionHUD")) ry = potions(ctx, mc, tr, sw, ry);
        if (Modules.on("Cooldowns")) ry = cooldowns(ctx, mc, tr, sw, ry);

        if (Modules.on("TargetInfo")) targetInfo(ctx, mc, tr, sw, sh);
        if (Modules.on("Waypoints")) compass(ctx, mc, tr, sw);
    }

    // ------------------------------------------------------------ crosshair

    public static void crosshair(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || !mc.options.getPerspective().isFirstPerson()) return;
        Modules.Mod m = Modules.get("Crosshair");
        int size = (int) m.num("Size");
        int gap = (int) m.num("Gap");
        int cx = c.getScaledWindowWidth() / 2;
        int cy = c.getScaledWindowHeight() / 2;
        int col = Aurora.at(Aurora.time(), 255);
        int dark = 0xAA000000;

        int lx1 = cx - gap - size, lx2 = cx - gap;
        c.fill(lx1 - 1, cy - 1, lx2 + 1, cy + 2, dark);
        c.fill(lx1, cy, lx2, cy + 1, col);
        int rx1 = cx + gap + 1, rx2 = cx + gap + 1 + size;
        c.fill(rx1 - 1, cy - 1, rx2 + 1, cy + 2, dark);
        c.fill(rx1, cy, rx2, cy + 1, col);
        int uy1 = cy - gap - size, uy2 = cy - gap;
        c.fill(cx - 1, uy1 - 1, cx + 2, uy2 + 1, dark);
        c.fill(cx, uy1, cx + 1, uy2, col);
        int dy1 = cy + gap + 1, dy2 = cy + gap + 1 + size;
        c.fill(cx - 1, dy1 - 1, cx + 2, dy2 + 1, dark);
        c.fill(cx, dy1, cx + 1, dy2, col);

        if (m.bool("Dot")) {
            c.fill(cx - 1, cy - 1, cx + 2, cy + 2, dark);
            c.fill(cx, cy, cx + 1, cy + 1, col);
        }

        if (m.bool("Attack indicator")) {
            float prog = mc.player.getAttackCooldownProgress(0f);
            if (prog < 1f) {
                int bw = 24;
                int by = dy2 + 5;
                Draw.rrect(c, cx - bw / 2 - 1, by - 1, bw + 2, 5, 2, 0xB00B0E17);
                Draw.rrect(c, cx - bw / 2, by, Math.max(2, (int) (bw * prog)), 3, 1, col);
            }
        }
    }

    // ------------------------------------------------------------ keystrokes

    private static final float[] KEYANIM = new float[6];

    private static void drawKeystrokes(DrawContext ctx, MinecraftClient mc, TextRenderer tr, int x, int y) {
        key(ctx, tr, 0, "W", x + 25, y, 22, 22, mc.options.forwardKey.isPressed());
        key(ctx, tr, 1, "A", x, y + 25, 22, 22, mc.options.leftKey.isPressed());
        key(ctx, tr, 2, "S", x + 25, y + 25, 22, 22, mc.options.backKey.isPressed());
        key(ctx, tr, 3, "D", x + 50, y + 25, 22, 22, mc.options.rightKey.isPressed());
        key(ctx, tr, 4, "LMB", x, y + 50, 35, 22, lastLeft);
        key(ctx, tr, 5, "RMB", x + 37, y + 50, 35, 22, lastRight);
    }

    private static void key(DrawContext ctx, TextRenderer tr, int i, String label, int x, int y, int w, int h,
                            boolean pressed) {
        KEYANIM[i] += ((pressed ? 1f : 0f) - KEYANIM[i]) * 0.4f;
        float k = KEYANIM[i];
        float t = Aurora.time();
        Draw.glass(ctx, x, y, w, h, 5, Ui.alpha(), false);
        if (k > 0.03f) {
            Draw.rrect(ctx, x + 1, y + 1, w - 2, h - 2, 4, Aurora.at(t + i * 0.06f, (int) (225 * k)));
        }
        int tw = tr.getWidth(label);
        int col = Aurora.mix(Ui.TEXT, 0xFF0B0E17, k);
        ctx.drawText(tr, label, x + (w - tw) / 2, y + (h - 8) / 2, col, false);
    }

    // ------------------------------------------------------------ armor

    private static int armor(DrawContext c, MinecraftClient mc, TextRenderer tr, int x, int y) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        boolean dur = Modules.get("ArmorHUD").bool("Durability");
        List<ItemStack> list = new ArrayList<>();
        for (EquipmentSlot slot : slots) {
            ItemStack s = mc.player.getEquippedStack(slot);
            if (!s.isEmpty()) list.add(s);
        }
        if (list.isEmpty()) return y;

        int w = dur ? 104 : 32;
        int h = list.size() * 20 + 6;
        Ui.card(c, x, y, w, h);
        int iy = y + 4;
        float t = Aurora.time();
        for (ItemStack s : list) {
            c.drawItem(s, x + 8, iy);
            if (dur && s.isDamageable()) {
                int max = Math.max(1, s.getMaxDamage());
                int pct = (max - s.getDamage()) * 100 / max;
                int col = pct > 50 ? Aurora.at(t, 255) : pct > 20 ? 0xFFFFD166 : 0xFFFF6B6B;
                Draw.rrect(c, x + 30, iy + 6, 40, 4, 2, Ui.TRACK);
                Draw.rrect(c, x + 30, iy + 6, Math.max(3, 40 * pct / 100), 4, 2, col);
                String ts = pct + "%";
                c.drawText(tr, ts, x + w - 8 - tr.getWidth(ts), iy + 4, Ui.TEXT, false);
            } else if (dur) {
                c.drawText(tr, "-", x + 32, iy + 4, Ui.DIM, false);
            }
            iy += 20;
        }
        return y + h + 6;
    }

    // ------------------------------------------------------------ potions

    private static String fmt(int ticks) {
        int sec = ticks / 20;
        return String.format(Locale.ROOT, "%d:%02d", sec / 60, sec % 60);
    }

    private static int potions(DrawContext c, MinecraftClient mc, TextRenderer tr, int sw, int y) {
        Collection<StatusEffectInstance> effs = mc.player.getStatusEffects();
        boolean fb = Modules.on("Fullbright");
        List<String[]> rows = new ArrayList<>();
        for (StatusEffectInstance e : effs) {
            if (fb && e.getEffectType().equals(StatusEffects.NIGHT_VISION)) continue;
            String name = e.getEffectType().value().getName().getString();
            if (e.getAmplifier() > 0) name += " " + (e.getAmplifier() + 1);
            rows.add(new String[]{name, e.isInfinite() ? "inf" : fmt(e.getDuration())});
        }
        if (rows.isEmpty()) return y;

        int nameW = 0, timeW = 0;
        for (String[] r : rows) {
            nameW = Math.max(nameW, tr.getWidth(r[0]));
            timeW = Math.max(timeW, tr.getWidth(r[1]));
        }
        int w = 10 + nameW + 16 + timeW + 10;
        int h = rows.size() * 12 + 8;
        int x = sw - w - 8;
        Ui.card(c, x, y, w, h);
        float t = Aurora.time();
        int ry = y + 5;
        for (String[] r : rows) {
            c.drawText(tr, r[0], x + 10, ry, Ui.TEXT, false);
            c.drawText(tr, r[1], x + w - 10 - tr.getWidth(r[1]), ry, Aurora.at(t, 255), false);
            ry += 12;
        }
        return y + h + 6;
    }

    // ------------------------------------------------------------ cooldowns

    private static int cooldowns(DrawContext c, MinecraftClient mc, TextRenderer tr, int sw, int y) {
        if (cdStacks == null) {
            cdStacks = new ItemStack[]{
                    new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.CHORUS_FRUIT),
                    new ItemStack(Items.SHIELD), new ItemStack(Items.ENCHANTED_GOLDEN_APPLE),
                    new ItemStack(Items.GOLDEN_APPLE), new ItemStack(Items.WIND_CHARGE)
            };
        }
        List<ItemStack> active = new ArrayList<>();
        List<Float> prog = new ArrayList<>();
        for (ItemStack s : cdStacks) {
            float pr = mc.player.getItemCooldownManager().getCooldownProgress(s, 0f);
            if (pr > 0f) {
                active.add(s);
                prog.add(pr);
            }
        }
        if (active.isEmpty()) return y;

        int w = 108;
        int h = active.size() * 20 + 6;
        int x = sw - w - 8;
        Ui.card(c, x, y, w, h);
        float t = Aurora.time();
        int iy = y + 4;
        for (int i = 0; i < active.size(); i++) {
            float pr = prog.get(i);
            c.drawItem(active.get(i), x + 8, iy);
            Draw.rrect(c, x + 30, iy + 6, 44, 4, 2, Ui.TRACK);
            Draw.rrect(c, x + 30, iy + 6, Math.max(3, (int) (44 * pr)), 4, 2, Aurora.at(t + i * 0.1f, 255));
            String ts = (int) (pr * 100) + "%";
            c.drawText(tr, ts, x + w - 8 - tr.getWidth(ts), iy + 4, Ui.TEXT, false);
            iy += 20;
        }
        return y + h + 6;
    }

    // ------------------------------------------------------------ target

    private static void targetInfo(DrawContext c, MinecraftClient mc, TextRenderer tr, int sw, int sh) {
        LivingEntity t = Effects.currentTarget(mc);
        if (t == null) {
            Effects.shownHealth = -1f;
            return;
        }
        Modules.Mod m = Modules.get("TargetInfo");
        float hp = t.getHealth();
        float max = Math.max(1f, t.getMaxHealth());
        if (Effects.shownHealth < 0f) Effects.shownHealth = hp;
        else Effects.shownHealth += (hp - Effects.shownHealth) * 0.15f;

        int w = 156, h = 52;
        int x = sw / 2 + 28;
        int y = sh / 2 + 16;
        Ui.card(c, x, y, w, h);

        String name = tr.trimToWidth(t.getName().getString(), w - 60);
        c.drawText(tr, name, x + 10, y + 8, Ui.TEXT, false);
        String hpText = String.format(Locale.ROOT, "%.0f / %.0f", hp, max);
        c.drawText(tr, hpText, x + w - 10 - tr.getWidth(hpText), y + 8, Ui.DIM, false);

        float frac = Math.max(0f, Math.min(1f, Effects.shownHealth / max));
        int bw = w - 20;
        Draw.rrect(c, x + 10, y + 21, bw, 5, 2, Ui.TRACK);
        Draw.rrect(c, x + 10, y + 21, Math.max(4, (int) (bw * frac)), 5, 2,
                Aurora.mix(0xFFFF5C6B, Aurora.at(Aurora.time(), 255), frac));

        if (m.bool("Show armor")) {
            c.drawText(tr, "Armor", x + 10, y + 34, Ui.DIM, false);
            c.drawText(tr, String.valueOf(t.getArmor()), x + 10 + tr.getWidth("Armor ") + 2, y + 34, Ui.TEXT, false);
        }
        if (m.bool("Show item")) {
            ItemStack s = t.getMainHandStack();
            if (!s.isEmpty()) c.drawItem(s, x + w - 26, y + 30);
        }
    }

    // ------------------------------------------------------------ compass

    private static void compass(DrawContext c, MinecraftClient mc, TextRenderer tr, int sw) {
        int cw = Math.min(280, sw - 40);
        int cx = sw / 2;
        int y = 8;
        float t = Aurora.time();
        Ui.card(c, cx - cw / 2, y, cw, 18);
        c.fill(cx, y + 13, cx + 1, y + 18, Ui.TEXT);

        float yaw = MathHelper.wrapDegrees(mc.player.getYaw());
        float half = cw / 2f - 10;

        for (int a = -180; a < 180; a += 15) {
            if (a % 90 == 0) continue;
            float diff = MathHelper.wrapDegrees(a - yaw);
            if (Math.abs(diff) > 90f) continue;
            int mx = cx + (int) (diff / 90f * half);
            c.fill(mx, y + 7, mx + 1, y + 10, 0x66FFFFFF);
        }
        String[] names = {"S", "W", "N", "E"};
        float[] yaws = {0f, 90f, 180f, -90f};
        for (int i = 0; i < 4; i++) {
            float diff = MathHelper.wrapDegrees(yaws[i] - yaw);
            if (Math.abs(diff) > 90f) continue;
            int mx = cx + (int) (diff / 90f * half);
            c.drawText(tr, names[i], mx - tr.getWidth(names[i]) / 2, y + 5,
                    names[i].equals("N") ? Aurora.at(t, 255) : Ui.DIM, false);
        }

        List<LumenarConfig.Waypoint> wps = LumenarConfig.get().waypoints;
        if (wps.isEmpty() || mc.world == null) return;
        String dim = mc.world.getRegistryKey().getValue().toString();
        boolean showDist = Modules.get("Waypoints").bool("Distance");
        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
        for (LumenarConfig.Waypoint wp : wps) {
            if (!dim.equals(wp.dim)) continue;
            double dx = wp.x - px, dz = wp.z - pz;
            double ang = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
            float diff = MathHelper.wrapDegrees((float) (ang - yaw));
            if (Math.abs(diff) > 90f) continue;
            int mx = cx + (int) (diff / 90f * half);
            Draw.diamond(c, mx, y + 9, 3, Aurora.at(t + diff * 0.004f, 255));
            double dist = Math.sqrt(dx * dx + (wp.y - py) * (wp.y - py) + dz * dz);
            String label = showDist ? wp.name + " " + (int) dist + "m" : wp.name;
            int tw = tr.getWidth(label);
            c.drawText(tr, label, mx - tw / 2, y + 23, Ui.TEXT, true);
        }
    }

    // ------------------------------------------------------------ misc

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
