package dev.lumenar.module;

import dev.lumenar.config.LumenarConfig;
import dev.lumenar.render.Aurora;
import dev.lumenar.render.Draw;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Registry of all Lumenar modules and their settings. */
public final class Modules {
    private Modules() {}

    public static final List<Mod> ALL = new ArrayList<>();
    private static final Map<String, Mod> MAP = new HashMap<>();
    public static final String[] CATEGORIES = {"Combat", "Movement", "Render", "HUD", "Visual", "Client"};

    public static final class Setting {
        public enum Type { BOOL, SLIDER, CHOICE, SWATCH }

        public final String name;
        public final Type type;
        public final float min, max, step;
        public final String[] options;
        public final float def;
        public float value;

        Setting(String name, Type type, float min, float max, float step, float def, String[] options) {
            this.name = name;
            this.type = type;
            this.min = min;
            this.max = max;
            this.step = step;
            this.def = def;
            this.options = options;
            this.value = def;
        }

        public boolean asBool() {
            return value >= 0.5f;
        }

        public String display() {
            switch (type) {
                case BOOL:
                    return asBool() ? "ON" : "OFF";
                case SLIDER:
                    return step >= 1f ? String.valueOf(Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
                default:
                    int i = Math.max(0, Math.min(options.length - 1, Math.round(value)));
                    return options[i];
            }
        }
    }

    public static final class Mod {
        public final String name, category, desc;
        public final boolean defEnabled;
        public boolean enabled;
        public float anim;
        public final List<Setting> settings = new ArrayList<>();

        Mod(String name, String category, String desc, boolean defEnabled) {
            this.name = name;
            this.category = category;
            this.desc = desc;
            this.defEnabled = defEnabled;
            this.enabled = defEnabled;
            this.anim = defEnabled ? 1f : 0f;
        }

        public Mod bool(String n, boolean d) {
            settings.add(new Setting(n, Setting.Type.BOOL, 0, 1, 1, d ? 1 : 0, null));
            return this;
        }

        public Mod slider(String n, float min, float max, float step, float d) {
            settings.add(new Setting(n, Setting.Type.SLIDER, min, max, step, d, null));
            return this;
        }

        public Mod choice(String n, int d, String... opts) {
            settings.add(new Setting(n, Setting.Type.CHOICE, 0, opts.length - 1, 1, d, opts));
            return this;
        }

        public Mod swatch(String n, int d) {
            settings.add(new Setting(n, Setting.Type.SWATCH, 0, Aurora.THEME_NAMES.length - 1, 1, d, Aurora.THEME_NAMES));
            return this;
        }

        private Setting find(String n) {
            for (Setting s : settings) if (s.name.equals(n)) return s;
            return null;
        }

        public boolean bool(String n) {
            Setting s = find(n);
            return s != null && s.value >= 0.5f;
        }

        public float num(String n) {
            Setting s = find(n);
            return s == null ? 0f : s.value;
        }

        public int idx(String n) {
            return Math.round(num(n));
        }
    }

    private static Mod mod(String name, String cat, String desc, boolean def) {
        Mod m = new Mod(name, cat, desc, def);
        ALL.add(m);
        MAP.put(name, m);
        return m;
    }

    static {
        // ---- Combat
        mod("TargetInfo", "Combat", "Target card with health, armor and held item.", true)
                .bool("Show armor", true).bool("Show item", true);
        mod("KillEffect", "Combat", "Effect and sound where a defeated enemy falls.", false)
                .choice("Style", 0, "Lightning", "Fireworks", "Snow").bool("Sound", true);
        mod("DamageIndicators", "Combat", "Floating damage numbers and hit sparks.", false)
                .bool("Particles", true).bool("Numbers", true);
        mod("TargetESP", "Combat", "Animated ring around your current target.", false)
                .choice("Style", 0, "Ring", "Orbit").slider("Speed", 0.5f, 4f, 0.5f, 1.5f);
        mod("Hitboxes", "Combat", "Exact hitboxes of players and mobs you can see.", false)
                .bool("Players", true).bool("Mobs", true)
                .bool("Eye line", true).bool("Look vector", true)
                .slider("Range", 8, 64, 8, 32);

        // ---- Movement
        mod("AutoSprint", "Movement", "Sprint automatically while you walk forward.", false)
                .bool("Not while using item", true);

        // ---- Render
        mod("Fullbright", "Render", "Maximum brightness in caves and at night.", false);
        mod("Crosshair", "Render", "Custom crosshair with attack indicator.", true)
                .slider("Size", 2, 10, 1, 5).slider("Gap", 0, 8, 1, 2)
                .bool("Dot", false).bool("Attack indicator", true);
        mod("Zoom", "Render", "Hold the zoom key (C) to look closer. Smooth in and out.", true)
                .slider("FOV", 30, 60, 5, 30).bool("Smooth", true);
        mod("NoRender", "Render", "Removes camera shake on damage and sprint zoom.", false)
                .bool("No hurt cam", true).bool("No FOV effects", true);

        // ---- HUD
        mod("Watermark", "HUD", "Lumenar logo in the corner.", true);
        mod("FPS", "HUD", "Frames per second.", true);
        mod("Ping", "HUD", "Your latency to the server.", true);
        mod("Coordinates", "HUD", "Your XYZ position.", true);
        mod("CPS", "HUD", "Left and right clicks per second.", true);
        mod("Keystrokes", "HUD", "WASD and mouse buttons on screen.", true);
        mod("ArmorHUD", "HUD", "Worn armor with exact durability.", true)
                .bool("Durability", true);
        mod("PotionHUD", "HUD", "Active potion effects with timers.", true);
        mod("Cooldowns", "HUD", "Cooldown of pearls, chorus, shield and apples.", true);
        mod("Waypoints", "HUD", "Compass and 3D markers. Key B adds one, death is saved too.", true)
                .bool("Distance", true).bool("Beacons", true);

        // ---- Visual
        mod("Trails", "Visual", "Glowing trail behind you while moving.", false)
                .choice("Mode", 0, "Ribbon", "Line").slider("Length", 10, 60, 5, 30);
        mod("JumpCircles", "Visual", "Expanding circle under your feet on every jump.", false)
                .slider("Radius", 1, 4, 0.5f, 2f);
        mod("CustomSky", "Visual", "Sunset, dusk, space or aurora mood over the sky (color overlay).", false)
                .choice("Style", 0, "Sunset", "Dusk", "Space", "Aurora").slider("Intensity", 10, 100, 5, 55);
        mod("ChinaHat", "Visual", "Light hat or halo above your head.", false)
                .choice("Shape", 0, "Hat", "Halo").bool("Third person only", true);

        // ---- Client
        mod("Performance", "Client", "More FPS: lowers distances, particles and shadows. Your settings return when turned off.", false)
                .choice("Preset", 0, "Balanced", "Fast", "Ultra");
        mod("Interface", "Client", "Theme and look of the whole client.", true)
                .swatch("Theme", 0).slider("HUD opacity", 20, 100, 5, 55)
                .choice("Effects quality", 1, "Low", "Medium", "High")
                .bool("Custom main menu", true);
    }

    public static Mod get(String name) {
        return MAP.get(name);
    }

    public static boolean on(String name) {
        Mod m = MAP.get(name);
        return m != null && m.enabled;
    }

    public static void sync() {
        Mod ui = MAP.get("Interface");
        if (ui != null) {
            Aurora.theme = ui.idx("Theme");
            Draw.lowGlass = ui.idx("Effects quality") == 0;
        }
    }

    public static void load() {
        Map<String, Float> v = LumenarConfig.get().values;
        for (Mod m : ALL) {
            Float e = v.get(m.name);
            m.enabled = e == null ? m.defEnabled : e >= 0.5f;
            m.anim = m.enabled ? 1f : 0f;
            for (Setting s : m.settings) {
                Float sv = v.get(m.name + "." + s.name);
                if (sv != null) s.value = Math.max(s.min, Math.min(s.max, sv));
            }
        }
        sync();
    }

    public static void save() {
        Map<String, Float> v = LumenarConfig.get().values;
        for (Mod m : ALL) {
            v.put(m.name, m.enabled ? 1f : 0f);
            for (Setting s : m.settings) v.put(m.name + "." + s.name, s.value);
        }
        LumenarConfig.save();
    }
}
