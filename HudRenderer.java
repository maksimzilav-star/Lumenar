package dev.lumenar.render;

import dev.lumenar.config.LumenarConfig;
import dev.lumenar.module.Effects;
import dev.lumenar.module.Modules;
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

        TextRenderer tr = mc.textRenderer;
        pollClicks(mc);
        int sw = ctx.getScaledWindowWidth();
        int sh = ctx.getScaledWindowHeight();

        int x = 6;
        int y = 6;

        if (Modules.on("Watermark")) {
            int w = tr.getWidth("Lumenar") + 14;
            Draw.panel(ctx, x, y, w, 16);
            Draw.gradientText(ctx, tr, "Lumenar", x + 8, y + 4, 0f);
            y += 20;
        }

        List<String[]> rows = new ArrayList<>();
        if (Modules.on("FPS")) rows.add(new String[]{"FPS", String.valueOf(mc.getCurrentFps())});
        if (Modules.on("Ping")) rows.add(new String[]{"Ping", getPing(mc) + " ms"});
        if (Modules.on("Coordinates")) rows.add(new String[]{"XYZ", String.format(Locale.ROOT, "%.1f %.1f %.1f",
                mc.player.getX(), mc.player.getY(), mc.player.getZ())});
        if (Modules.on("CPS")) rows.add(new String[]{"CPS", cps(LEFT_CLICKS) + " | " + cps(RIGHT_CLICKS)});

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

        if (Modules.on("Keystrokes")) {
            drawKeystrokes(ctx, mc, tr, x, y);
            y += 68;
        }

        if (Modules.on("ArmorHUD")) y = armor(ctx, mc, tr, x, y);

        int ry = 6;
        if (Modules.on("PotionHUD")) ry = potions(ctx, mc, tr, sw, ry);
        if (Modules.on("Cooldowns")) ry = cooldowns(ctx, mc, tr, sw, ry);

        if (Modules.on("TargetInfo")) targetInfo(ctx, mc, tr, sw, sh);
        if (Modules.on("Waypoints")) compass(ctx, mc, tr, sw);
        popups(ctx, tr, sw, sh);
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

        // left / right
        int lx1 = cx - gap - size, lx2 = cx - gap;
        c.fill(lx1 - 1, cy - 1, lx2 + 1, cy + 2, dark);
        c.fill(lx1, cy, lx2, cy + 1, col);
        int rx1 = cx + gap + 1, rx2 = cx + gap + 1 + size;
        c.fill(rx1 - 1, cy - 1, rx2 + 1, cy + 2, dark);
        c.fill(rx1, cy, rx2, cy + 1, col);
        // up / down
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
                int bw = 22;
                int by = dy2 + 4;
                c.fill(cx - bw / 2 - 1, by - 1, cx + bw / 2 + 1, by + 3, dark);
                c.fill(cx - bw / 2, by, cx + bw / 2, by + 2, 0xFF2A3350);
                c.fill(cx - bw / 2, by, cx - bw / 2 + (int) (bw * prog), by + 2, col);
            }
        }
    }

    // ------------------------------------------------------------ keystrokes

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

        int w = dur ? 66 : 28;
        int h = list.size() * 18 + 4;
        Draw.panel(c, x, y, w, h);
        int iy = y + 2;
        for (ItemStack s : list) {
            c.drawItem(s, x + 6, iy);
            if (dur) {
                String t;
                int color;
                if (s.isDamageable()) {
                    int max = Math.max(1, s.getMaxDamage());
                    int pct = (max - s.getDamage()) * 100 / max;
                    t = pct + "%";
                    color = pct > 50 ? Aurora.at(0f, 255) : pct > 20 ? 0xFFFFD166 : 0xFFFF6B6B;
                } else {
                    t = "-";
                    color = Aurora.TEXT_DIM;
                }
                c.drawText(tr, t, x + 28, iy + 4, color, true);
            }
            iy += 18;
        }
        return y + h + 4;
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
        int w = 8 + nameW + 10 + timeW + 6;
        int h = rows.size() * 11 + 5;
        int x = sw - w - 6;
        Draw.panel(c, x, y, w, h);
        int ry = y + 4;
        for (String[] r : rows) {
            c.drawText(tr, r[0], x + 8, ry, Aurora.TEXT, true);
            c.drawText(tr, r[1], x + 8 + nameW + 10, ry, Aurora.at(0.2f, 255), true);
            ry += 11;
        }
        return y + h + 4;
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

        int w = 96;
        int h = active.size() * 18 + 4;
        int x = sw - w - 6;
        Draw.panel(c, x, y, w, h);
        int iy = y + 2;
        for (int i = 0; i < active.size(); i++) {
            float pr = prog.get(i);
            c.drawItem(active.get(i), x + 6, iy);
            c.fill(x + 28, iy + 6, x + 28 + 40, iy + 10, 0xFF2A3350);
            Draw.gradBar(c, x + 28, iy + 6, (int) (40 * pr), 4);
            c.drawText(tr, (int) (pr * 100) + "%", x + 72, iy + 4, Aurora.TEXT_DIM, true);
            iy += 18;
        }
        return y + h + 4;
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

        int w = 136, h = 46;
        int x = sw / 2 + 26;
        int y = sh / 2 + 18;
        Draw.panel(c, x, y, w, h);

        String name = tr.trimToWidth(t.getName().getString(), w - 40);
        Draw.gradientText(c, tr, name, x + 8, y + 5, 0.1f);

        int bx = x + 8, by = y + 17, bw = w - 16;
        c.fill(bx, by, bx + bw, by + 5, 0xFF2A3350);
        float frac = Math.max(0f, Math.min(1f, Effects.shownHealth / max));
        Draw.gradBar(c, bx, by, (int) (bw * frac), 5);

        String hpText = String.format(Locale.ROOT, "%.1f / %.1f", hp, max);
        c.drawText(tr, hpText, x + 8, y + 25, Aurora.TEXT, true);
        if (m.bool("Show armor")) {
            c.drawText(tr, "Armor " + t.getArmor(), x + 8, y + 35, Aurora.TEXT_DIM, true);
        }
        if (m.bool("Show item")) {
            ItemStack s = t.getMainHandStack();
            if (!s.isEmpty()) c.drawItem(s, x + w - 24, y + 24);
        }
    }

    // ------------------------------------------------------------ waypoints

    private static void compass(DrawContext c, MinecraftClient mc, TextRenderer tr, int sw) {
        List<LumenarConfig.Waypoint> wps = LumenarConfig.get().waypoints;
        if (wps.isEmpty() || mc.world == null) return;
        String dim = mc.world.getRegistryKey().getValue().toString();
        boolean showDist = Modules.get("Waypoints").bool("Distance");

        int cw = Math.min(260, sw - 40);
        int cx = sw / 2;
        int y = 6;
        Draw.panel(c, cx - cw / 2, y, cw, 16);
        c.fill(cx, y + 12, cx + 1, y + 16, Aurora.TEXT);

        float yaw = MathHelper.wrapDegrees(mc.player.getYaw());
        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
        for (LumenarConfig.Waypoint wp : wps) {
            if (!dim.equals(wp.dim)) continue;
            double dx = wp.x - px, dz = wp.z - pz;
            double ang = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
            float diff = MathHelper.wrapDegrees((float) (ang - yaw));
            if (Math.abs(diff) > 90f) continue;
            int mx = cx + (int) (diff / 90f * (cw / 2f - 8));
            int col = Aurora.at(Aurora.time() + diff * 0.004f, 255);
            c.fill(mx - 1, y + 3, mx + 2, y + 13, col);
            double dist = Math.sqrt(dx * dx + (wp.y - py) * (wp.y - py) + dz * dz);
            String label = showDist ? wp.name + " " + (int) dist + "m" : wp.name;
            int tw = tr.getWidth(label);
            c.drawText(tr, label, mx - tw / 2, y + 19, Aurora.TEXT, true);
        }
    }

    // ------------------------------------------------------------ damage numbers

    private static void popups(DrawContext c, TextRenderer tr, int sw, int sh) {
        long now = System.currentTimeMillis();
        Effects.POPUPS.removeIf(p -> now - p.time > 900);
        for (Effects.Popup p : Effects.POPUPS) {
            float age = (now - p.time) / 900f;
            String s = "-" + String.format(Locale.ROOT, "%.1f", p.amount);
            int alpha = Math.max(8, (int) (255 * (1f - age)));
            c.drawText(tr, s, sw / 2 + 14, sh / 2 - 10 - (int) (age * 22), (alpha << 24) | 0xFF8FA3, true);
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
