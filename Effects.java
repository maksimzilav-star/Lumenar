package dev.lumenar.module;

import dev.lumenar.config.LumenarConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/** World-side logic: tracking, kill effect, glow, fullbright, no-render, trails... */
public final class Effects {
    private Effects() {}

    public static final class Popup {
        public final float amount;
        public final long time;
        public final double x, y, z;

        Popup(float amount, long time, double x, double y, double z) {
            this.amount = amount;
            this.time = time;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    public static final List<Popup> POPUPS = new ArrayList<>();
    public static final List<double[]> RINGS = new ArrayList<>();   // x, y, z, startMs
    public static final List<double[]> TRAIL = new ArrayList<>();   // x, y, z, ms
    public static float shownHealth = -1f;

    private static final Map<Integer, double[]> TRACK = new HashMap<>();
    private static long tickMs = System.currentTimeMillis();

    private static Entity target;
    private static long targetTime;
    private static float lastHealth;
    private static double lx, ly, lz;
    private static boolean killDone = true;
    private static boolean wasOnGround = true;
    private static boolean fbApplied;
    private static boolean deathMarked;
    private static final Set<Integer> GLOWING = new HashSet<>();

    private static boolean tiltSaved, fovSaved;
    private static double savedTilt, savedFov;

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

    // ------------------------------------------------------------ helpers for rendering

    public static double frac() {
        return Math.max(0.0, Math.min(1.0, (System.currentTimeMillis() - tickMs) / 50.0));
    }

    /** Smoothly interpolated entity position between ticks. */
    public static void lerp(Entity e, double[] out) {
        double[] a = TRACK.get(e.getId());
        if (a == null) {
            out[0] = e.getX();
            out[1] = e.getY();
            out[2] = e.getZ();
            return;
        }
        double f = frac();
        out[0] = a[0] + (a[3] - a[0]) * f;
        out[1] = a[1] + (a[4] - a[1]) * f;
        out[2] = a[2] + (a[5] - a[2]) * f;
    }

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

    // ------------------------------------------------------------ no render options

    private static void applyNoRender(MinecraftClient mc, boolean on) {
        Modules.Mod nr = Modules.get("NoRender");
        boolean tilt = on && nr.bool("No hurt cam");
        boolean fov = on && nr.bool("No FOV effects");

        if (tilt) {
            if (!tiltSaved) {
                savedTilt = mc.options.getDamageTiltStrength().getValue();
                tiltSaved = true;
            }
            mc.options.getDamageTiltStrength().setValue(0.0);
        } else if (tiltSaved) {
            mc.options.getDamageTiltStrength().setValue(savedTilt);
            tiltSaved = false;
        }

        if (fov) {
            if (!fovSaved) {
                savedFov = mc.options.getFovEffectScale().getValue();
                fovSaved = true;
            }
            mc.options.getFovEffectScale().setValue(0.0);
        } else if (fovSaved) {
            mc.options.getFovEffectScale().setValue(savedFov);
            fovSaved = false;
        }
    }

    public static void restore(MinecraftClient mc) {
        applyNoRender(mc, false);
    }

    // ------------------------------------------------------------ tick

    private static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        Modules.sync();

        if (p == null || w == null) {
            target = null;
            GLOWING.clear();
            RINGS.clear();
            TRAIL.clear();
            TRACK.clear();
            fbApplied = false;
            deathMarked = false;
            return;
        }

        long now = System.currentTimeMillis();
        ThreadLocalRandom r = ThreadLocalRandom.current();

        // ---- smooth position tracking for overlays
        Set<Integer> seen = new HashSet<>();
        for (Entity e : w.getEntities()) {
            int id = e.getId();
            seen.add(id);
            double[] a = TRACK.get(id);
            if (a == null) {
                TRACK.put(id, new double[]{e.getX(), e.getY(), e.getZ(), e.getX(), e.getY(), e.getZ()});
            } else {
                a[0] = a[3];
                a[1] = a[4];
                a[2] = a[5];
                a[3] = e.getX();
                a[4] = e.getY();
                a[5] = e.getZ();
            }
        }
        TRACK.keySet().retainAll(seen);
        tickMs = now;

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

        // ---- ESP glow outline (optional)
        Set<Integer> glowNow = new HashSet<>();
        Modules.Mod esp = Modules.get("ESP");
        if (esp.enabled && esp.bool("Outline glow")) {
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

        // ---- Fullbright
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
        applyNoRender(mc, nr.enabled);
        if (nr.enabled && nr.bool("No hurt cam")) p.hurtTime = 0;

        // ---- Trails
        Modules.Mod tr = Modules.get("Trails");
        double vx = p.getVelocity().x;
        double vz = p.getVelocity().z;
        if (tr.enabled) {
            if (vx * vx + vz * vz > 0.0008) {
                TRAIL.add(new double[]{p.getX(), p.getY(), p.getZ(), now});
            }
            long maxAge = (long) (tr.num("Length") * 50);
            TRAIL.removeIf(t -> now - (long) t[3] > maxAge);
        } else {
            TRAIL.clear();
        }

        // ---- JumpCircles
        Modules.Mod jc = Modules.get("JumpCircles");
        boolean ground = p.isOnGround();
        if (jc.enabled && wasOnGround && !ground && p.getVelocity().y > 0.1) {
            RINGS.add(new double[]{p.getX(), p.getY() + 0.03, p.getZ(), now});
        }
        wasOnGround = ground;
        RINGS.removeIf(g -> now - (long) g[3] > 800);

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
        if (m.bool("Numbers")) {
            POPUPS.add(new Popup(amount, now, le.getX(), le.getY() + le.getHeight() + 0.3, le.getZ()));
        }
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
            mc.player.playSound(s, 1.0f, 0.8f);
        }
    }
}
