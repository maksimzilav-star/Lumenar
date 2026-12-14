package dev.lumenar.module;

import dev.lumenar.config.LumenarConfig;
import net.minecraft.client.MinecraftClient;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Switch the in-game nickname (offline account) without restarting the launcher. */
public final class Accounts {
    private Accounts() {}

    private static Object original;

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
            setSession(mc, sc, build(sc, nick));
            remember(nick);
            return null;
        } catch (Throwable t) {
            return t.getClass().getSimpleName() + ": " + t.getMessage();
        }
    }

    public static String restore(MinecraftClient mc) {
        try {
            if (original == null) return null;
            setSession(mc, original.getClass(), original);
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

    private static Object build(Class<?> sc, String nick) throws Exception {
        Constructor<?> best = null;
        for (Constructor<?> c : sc.getDeclaredConstructors()) {
            if (best == null || c.getParameterCount() > best.getParameterCount()) best = c;
        }
        if (best == null) throw new IllegalStateException("no Session constructor");
        best.setAccessible(true);

        UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(StandardCharsets.UTF_8));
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

    private static void setSession(MinecraftClient mc, Class<?> sc, Object value) throws Exception {
        for (Field f : MinecraftClient.class.getDeclaredFields()) {
            if (f.getType() == sc) {
                f.setAccessible(true);
                f.set(mc, value);
                return;
            }
        }
        throw new IllegalStateException("session field not found");
    }
}
