package dev.lumenar.module;

import com.mojang.authlib.GameProfile;
import dev.lumenar.config.LumenarConfig;
import net.minecraft.client.MinecraftClient;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Switch the in-game nickname (offline account) without restarting the launcher. */
public final class Accounts {
    private Accounts() {}

    private static Object original;
    private static final List<Field> PROFILE_FIELDS = new ArrayList<>();
    private static final List<Object> PROFILE_ORIGINALS = new ArrayList<>();

    private static final String[] A = {"Frost", "Aurora", "Polar", "Lumen", "Ice", "Night", "Snow", "Star", "Nova", "Luna", "Arctic", "Silver"};
    private static final String[] B = {"Wolf", "Fox", "Owl", "Lynx", "Hawk", "Bear", "Wisp", "Spirit", "Drift", "Rune", "Flare", "Echo"};

    public static String current(MinecraftClient mc) {
        try {
            return mc.getSession().getUsername();
        } catch (Throwable t) {
            return "?";
        }
    }

    public static boolean valid(String nick) {
        return nick != null && nick.matches("[A-Za-z0-9_]{3,16}");
    }

    public static String randomNick() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        String s = A[r.nextInt(A.length)] + B[r.nextInt(B.length)];
        if (s.length() > 13) s = s.substring(0, 13);
        return s + r.nextInt(10, 100);
    }

    /** Returns null on success, otherwise a short error text. */
    public static String apply(MinecraftClient mc, String nick) {
        try {
            if (!valid(nick)) return "Nickname: 3-16 letters, digits or _";
            Object cur = mc.getSession();
            if (original == null) original = cur;
            Class<?> sc = cur.getClass();
            UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(StandardCharsets.UTF_8));

            Object ns = build(sc, nick, id);
            int n = setAll(mc, sc, ns);
            if (n == 0) return "Session field not found in this game version";
            setProfiles(mc, id, nick);

            String now = mc.getSession().getUsername();
            if (!nick.equals(now)) return "Not applied: session is still " + now;
            remember(nick);
            return null;
        } catch (Throwable t) {
            return t.getClass().getSimpleName() + ": " + t.getMessage();
        }
    }

    public static String restore(MinecraftClient mc) {
        try {
            if (original == null) return null;
            setAll(mc, original.getClass(), original);
            for (int i = 0; i < PROFILE_FIELDS.size(); i++) {
                put(mc, PROFILE_FIELDS.get(i), PROFILE_ORIGINALS.get(i));
            }
            LumenarConfig.get().lastNick = "";
            LumenarConfig.save();
            return null;
        } catch (Throwable t) {
            return t.getClass().getSimpleName() + ": " + t.getMessage();
        }
    }

    private static void remember(String nick) {
        LumenarConfig cfg = LumenarConfig.get();
        List<String> list = cfg.accounts;
        list.remove(nick);
        list.add(0, nick);
        while (list.size() > 3) list.remove(list.size() - 1);
        cfg.lastNick = nick;
        LumenarConfig.save();
    }

    private static Object build(Class<?> sc, String nick, UUID id) throws Exception {
        Constructor<?> best = null;
        for (Constructor<?> c : sc.getDeclaredConstructors()) {
            if (best == null || c.getParameterCount() > best.getParameterCount()) best = c;
        }
        if (best == null) throw new IllegalStateException("no Session constructor");
        best.setAccessible(true);

        Class<?>[] pt = best.getParameterTypes();
        Object[] args = new Object[pt.length];
        int strings = 0;
        for (int i = 0; i < pt.length; i++) {
            Class<?> t = pt[i];
            if (t == String.class) {
                args[i] = strings++ == 0 ? nick : "0";
            } else if (t == UUID.class) {
                args[i] = id;
            } else if (t == Optional.class) {
                args[i] = Optional.empty();
            } else if (t.isEnum()) {
                Object[] cs = t.getEnumConstants();
                Object pick = cs[0];
                for (Object c : cs) if (c.toString().equalsIgnoreCase("LEGACY")) pick = c;
                args[i] = pick;
            } else if (t == boolean.class) {
                args[i] = false;
            } else if (t == int.class) {
                args[i] = 0;
            } else if (t == long.class) {
                args[i] = 0L;
            } else {
                args[i] = null;
            }
        }
        return best.newInstance(args);
    }

    /** Replace every Session-typed field of the client (normally exactly one). */
    private static int setAll(MinecraftClient mc, Class<?> sc, Object value) throws Exception {
        int n = 0;
        for (Field f : MinecraftClient.class.getDeclaredFields()) {
            if (f.getType() != sc || Modifier.isStatic(f.getModifiers())) continue;
            put(mc, f, value);
            n++;
        }
        return n;
    }

    /** Replace cached GameProfile fields too, so every part of the client agrees on the name. */
    private static void setProfiles(MinecraftClient mc, UUID id, String nick) {
        for (Field f : MinecraftClient.class.getDeclaredFields()) {
            if (f.getType() != GameProfile.class || Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                if (!PROFILE_FIELDS.contains(f)) {
                    PROFILE_FIELDS.add(f);
                    PROFILE_ORIGINALS.add(f.get(mc));
                }
                put(mc, f, new GameProfile(id, nick));
            } catch (Throwable ignored) {
                // not critical
            }
        }
    }

    private static void put(MinecraftClient mc, Field f, Object value) throws Exception {
        f.setAccessible(true);
        try {
            f.set(mc, value);
        } catch (Throwable t) {
            // ignore, verified below
        }
        if (f.get(mc) != value) {
            unsafePut(mc, f, value);
        }
    }

    /** Fallback for final fields: sun.misc.Unsafe via reflection. */
    private static void unsafePut(Object target, Field f, Object value) throws Exception {
        Field uf = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        Object unsafe = uf.get(null);
        long off = (long) unsafe.getClass().getMethod("objectFieldOffset", Field.class).invoke(unsafe, f);
        unsafe.getClass().getMethod("putObject", Object.class, long.class, Object.class).invoke(unsafe, target, off, value);
    }
}
