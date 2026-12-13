package dev.lumenar.render;

/** Aurora borealis palette + animated gradient sampling. */
public final class Aurora {
    private Aurora() {}

    public static final int[] PALETTE = {0x5CFFB0, 0x3DE0E8, 0x7FB7FF, 0xA98BFF, 0xF28BFF};
    public static final String[] THEME_NAMES = {"Aurora", "Mint", "Cyan", "Ice", "Violet", "Orchid"};

    public static final int BG = 0xB00B1020;
    public static final int TEXT = 0xFFF2F5FF;
    public static final int TEXT_DIM = 0xFF7F8AA3;

    /** 0 = animated aurora, 1..5 = fixed palette color. */
    public static int theme = 0;

    public static float time() {
        return (System.currentTimeMillis() % 16000L) / 16000f;
    }

    private static int lerp(int a, int b, float f) {
        int r = (int) (((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f);
        int g = (int) (((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f);
        int bl = (int) ((a & 255) * (1 - f) + (b & 255) * f);
        return (r << 16) | (g << 8) | bl;
    }

    public static int at(float t, int alpha) {
        float p = t - (float) Math.floor(t);
        float tri = 1f - Math.abs(2f * p - 1f);
        int rgb;
        if (theme <= 0) {
            float s = tri * (PALETTE.length - 1);
            int i = Math.min((int) s, PALETTE.length - 2);
            rgb = lerp(PALETTE[i], PALETTE[i + 1], s - i);
        } else {
            int base = PALETTE[theme - 1];
            int next = PALETTE[theme % PALETTE.length];
            rgb = lerp(base, next, tri * 0.45f);
        }
        return (Math.max(0, Math.min(255, alpha)) << 24) | rgb;
    }

    public static int mix(int a, int b, float f) {
        int aa = (int) (((a >>> 24) & 255) * (1 - f) + ((b >>> 24) & 255) * f);
        return (aa << 24) | lerp(a & 0xFFFFFF, b & 0xFFFFFF, f);
    }

    public static int withAlpha(int color, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (color & 0xFFFFFF);
    }
}
