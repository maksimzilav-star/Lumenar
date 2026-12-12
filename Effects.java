package dev.lumenar.module;

import dev.lumenar.config.LumenarConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** World-side visual logic: kill effect, glow, fullbright, trails, rings, hat... */
public final class Effects {
    private Effects() {}

    public static final class Popup {
        public final float amount;
        public final long time;

        Popup(float amount, long time) {
            this.amount = amount;
            this.time = time;
        }
    }

    public static final List<Popup> POPUPS = new ArrayList<>();
    public static float shownHealth = -1f;

    private static Entity target;
    private static long targetTime;
    private static float lastHealth;
    private static double lx, ly, lz;
    private static boolean killDone = true;
    private static float ringAngle;
    private static final List<double[]> RINGS = new ArrayList<>();
    private static boolean wasOnGround = true;
    private static boolean fbApplied;
    private static boolean deathMarked;
    private static final Set<Integer> GLOWING = new HashSet<>();
    private static int tickCount;

    public static void init() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() && entity instanceof LivingEntity le) {
                target = entity;
                targetTime = System.currentTimeMillis();
                lastHealth = le.getHealth();
                lx = entity.getX();
                ly = entity.getY();
                lz = entity.getZ();
                killDone = false;
            }
            return ActionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(Effects::tick);
    }

    /** Current enemy for the target card: last attacked, or what you aim at. */
    public static LivingEntity currentTarget(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        if (!killDone && target instanceof LivingEntity le && le.isAlive() && now - targetTime < 8000) {
            return le;
        }
        if (mc.targetedEntity instanceof LivingEntity le2 && le2.isAlive()) {
            return le2;
        }
        return null;
    }

    public static void addWaypoint(MinecraftClient mc, String name) {
        if (mc.player == null || mc.world == null) return;
        LumenarConfig.Waypoint wp = new LumenarConfig.Waypoint();
        wp.name = name;
        wp.x = mc.player.getX();
        wp.y = mc.player.getY();
        wp.z = mc.player.getZ();
        wp.dim = mc.world.getRegistryKey().getValue().toString();
        LumenarConfig.get().waypoints.add(wp);
        LumenarConfig.save();
    }

    private static void spawn(MinecraftClient mc, ParticleEffect e, double x, double y, double z,
                              double vx, double vy, double vz) {
        mc.particleManager.addParticle(e, x, y, z, vx, vy, vz);
    }

    private static ParticleEffect particleFor(int i) {
        if (i == 1) return ParticleTypes.END_ROD;
        if (i == 2) return ParticleTypes.SOUL_FIRE_FLAME;
        return ParticleTypes.SNOWFLAKE;
    }

    private static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        Modules.sync();

        if (p == null || w == null) {
            target = null;
            GLOWING.clear();
            RINGS.clear();
            fbApplied = false;
            deathMarked = false;
            return;
        }

        tickCount++;
        long now = System.currentTimeMillis();
        ThreadLocalRandom r = ThreadLocalRandom.current();

        // ---- target tracking (kill effect + damage indicators)
        if (!killDone && target instanceof LivingEntity le) {
            if (le.isDead() || le.getHealth() <= 0f) {
                killDone = true;
                if (Modules.on("KillEffect") && now - targetTime < 10000) {
                    killEffect(mc, lx, ly, lz);
                }
            } else {
                lx = le.getX();
                ly = le.getY();
                lz = le.getZ();
                float h = le.getHealth();
                if (h < lastHealth - 0.01f) onDamage(mc, le, lastHealth - h, now);
                lastHealth = h;
            }
        }
        if (target != null && now - targetTime > 10000) target = null;

        // ---- ESP / glow
        Set<Integer> glowNow = new HashSet<>();
        Modules.Mod esp = Modules.get("ESP");
        if (esp.enabled) {
            double range = esp.num("Range");
            double r2 = range * range;
            for (Entity e : w.getEntities()) {
                if (e == p || !(e instanceof LivingEntity)) continue;
                boolean isPlayer = e instanceof PlayerEntity;
                if (isPlayer ? !esp.bool("Players") : !esp.bool("Mobs")) continue;
                if (p.squaredDistanceTo(e) > r2) continue;
                e.setGlowing(true);
                glowNow.add(e.getId());
            }
        }
        for (Integer id : GLOWING) {
            if (!glowNow.contains(id)) {
                Entity e = w.getEntityById(id);
                if (e != null) e.setGlowing(false);
            }
        }
        GLOWING.clear();
        GLOWING.addAll(glowNow);

        // ---- Fullbright (client-side night vision)
        if (Modules.on("Fullbright")) {
            StatusEffectInstance cur = p.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (cur == null || cur.getDuration() < 400) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 100000, 0, true, false, false));
            }
            fbApplied = true;
        } else if (fbApplied) {
            p.removeStatusEffect(StatusEffects.NIGHT_VISION);
            fbApplied = false;
        }

        // ---- NoRender
        Modules.Mod nr = Modules.get("NoRender");
        if (nr.enabled && nr.bool("No hurt cam")) {
            p.hurtTime = 0;
        }

        // ---- Trails
        Modules.Mod tr = Modules.get("Trails");
        double vx = p.getVelocity().x;
        double vz = p.getVelocity().z;
        if (tr.enabled && vx * vx + vz * vz > 0.003) {
            int n = (int) tr.num("Density");
            ParticleEffect pe = particleFor(tr.idx("Particle"));
            for (int i = 0; i < n; i++) {
                spawn(mc, pe, p.getX() + (r.nextDouble() - 0.5) * 0.4, p.getY() + 0.1,
                        p.getZ() + (r.nextDouble() - 0.5) * 0.4, 0, 0.01, 0);
            }
        }

        // ---- JumpCircles
        Modules.Mod jc = Modules.get("JumpCircles");
        boolean ground = p.isOnGround();
        if (jc.enabled && wasOnGround && !ground && p.getVelocity().y > 0.1) {
            RINGS.add(new double[]{p.getX(), p.getY() + 0.05, p.getZ(), 0});
        }
        wasOnGround = ground;
        Iterator<double[]> it = RINGS.iterator();
        while (it.hasNext()) {
            double[] g = it.next();
            g[3] += 1;
            double radius = g[3] / 12.0 * jc.num("Radius");
            ParticleEffect pe = particleFor(jc.idx("Particle"));
            int pts = 24;
            for (int i = 0; i < pts; i++) {
                double a = i * Math.PI * 2 / pts;
                spawn(mc, pe, g[0] + Math.cos(a) * radius, g[1], g[2] + Math.sin(a) * radius, 0, 0, 0);
            }
            if (g[3] >= 12) it.remove();
        }

        // ---- ChinaHat / halo
        Modules.Mod ch = Modules.get("ChinaHat");
        if (ch.enabled && tickCount % 3 == 0
                && (!ch.bool("Third person only") || !mc.options.getPerspective().isFirstPerson())) {
            double top = p.getY() + p.getHeight() + 0.1;
            boolean hat = ch.idx("Shape") == 0;
            int rings = hat ? 3 : 1;
            for (int k = 0; k < rings; k++) {
                double rad = hat ? 0.6 * (1 - k / 3.0) : 0.45;
                double yy = top + (hat ? k * 0.1 : 0.15);
                int pts = 10;
                for (int i = 0; i < pts; i++) {
                    double a = i * Math.PI * 2 / pts + tickCount * 0.05;
                    spawn(mc, ParticleTypes.END_ROD, p.getX() + Math.cos(a) * rad, yy,
                            p.getZ() + Math.sin(a) * rad, 0, 0, 0);
                }
            }
        }

        // ---- TargetESP ring
        Modules.Mod te = Modules.get("TargetESP");
        if (te.enabled && !killDone && target instanceof LivingEntity cur2
                && cur2.isAlive() && now - targetTime < 8000) {
            ringAngle += te.num("Speed") * 0.18f;
            double rad = cur2.getWidth() * 0.9 + 0.25;
            double hgt = cur2.getHeight();
            int copies = te.idx("Style") == 1 ? 2 : 1;
            for (int c = 0; c < copies; c++) {
                for (int j = 0; j < 3; j++) {
                    double a = ringAngle + c * Math.PI + j * 0.35;
                    double yy = cur2.getY() + hgt * (0.5 + 0.45 * Math.sin(ringAngle * 0.5));
                    spawn(mc, ParticleTypes.END_ROD, cur2.getX() + Math.cos(a) * rad, yy,
                            cur2.getZ() + Math.sin(a) * rad, 0, 0, 0);
                }
            }
        }

        // ---- Waypoint on death
        if (Modules.on("Waypoints")) {
            if (p.getHealth() <= 0f) {
                if (!deathMarked) {
                    deathMarked = true;
                    addWaypoint(mc, "Death");
                }
            } else {
                deathMarked = false;
            }
        }
    }

    private static void onDamage(MinecraftClient mc, LivingEntity le, float amount, long now) {
        Modules.Mod m = Modules.get("DamageIndicators");
        if (m == null || !m.enabled) return;
        if (m.bool("Numbers")) POPUPS.add(new Popup(amount, now));
        if (m.bool("Particles")) {
            ThreadLocalRandom r = ThreadLocalRandom.current();
            for (int i = 0; i < 8; i++) {
                spawn(mc, ParticleTypes.CRIT,
                        le.getX() + (r.nextDouble() - 0.5) * 0.6,
                        le.getY() + le.getHeight() * 0.6,
                        le.getZ() + (r.nextDouble() - 0.5) * 0.6,
                        (r.nextDouble() - 0.5) * 0.3, 0.15, (r.nextDouble() - 0.5) * 0.3);
            }
        }
    }

    private static void killEffect(MinecraftClient mc, double x, double y, double z) {
        Modules.Mod m = Modules.get("KillEffect");
        int style = m.idx("Style");
        ThreadLocalRandom r = ThreadLocalRandom.current();

        if (style == 0) {
            for (int i = 0; i < 40; i++) {
                double yy = y + i * 0.4;
                spawn(mc, ParticleTypes.ELECTRIC_SPARK, x + (r.nextDouble() - 0.5) * 0.4, yy,
                        z + (r.nextDouble() - 0.5) * 0.4, 0, 0, 0);
                if (i % 2 == 0) spawn(mc, ParticleTypes.END_ROD, x, yy, z, 0, -0.02, 0);
            }
            for (int i = 0; i < 24; i++) {
                spawn(mc, ParticleTypes.ELECTRIC_SPARK, x, y + 0.5, z,
                        (r.nextDouble() - 0.5) * 0.6, r.nextDouble() * 0.3, (r.nextDouble() - 0.5) * 0.6);
            }
        } else if (style == 1) {
            for (int i = 0; i < 70; i++) {
                spawn(mc, ParticleTypes.FIREWORK, x, y + 1, z,
                        (r.nextDouble() - 0.5) * 0.5, (r.nextDouble() - 0.3) * 0.5, (r.nextDouble() - 0.5) * 0.5);
            }
        } else {
            for (int i = 0; i < 80; i++) {
                spawn(mc, ParticleTypes.SNOWFLAKE, x, y + 1, z,
                        (r.nextDouble() - 0.5) * 0.4, (r.nextDouble() - 0.2) * 0.4, (r.nextDouble() - 0.5) * 0.4);
            }
            for (int i = 0; i < 30; i++) {
                spawn(mc, ParticleTypes.END_ROD, x, y + 1, z,
                        (r.nextDouble() - 0.5) * 0.3, r.nextDouble() * 0.3, (r.nextDouble() - 0.5) * 0.3);
            }
        }

        if (m.bool("Sound")) {
            SoundEvent s = style == 0 ? SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER
                    : style == 1 ? SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST
                    : SoundEvents.ENTITY_PLAYER_LEVELUP;
            mc.getSoundManager().play(PositionedSoundInstance.master(s, 1.0f, 0.8f));
        }
    }
}
