package dev.lumenar.render;

/** Aurora borealis palette + animated gradient sampling. */
public final class Aurora {
    private Aurora() {}

    /** mint -> cyan -> ice blue -> violet -> orchid */
    public static final int[] PALETTE = {
            0x5CFFB0, 0x3DE0E8, 0x7FB7FF, 0xA98BFF, 0xF28BFF
    };

    public static final int BG = 0xB00B1020;        // night sky panel
    public static final int TEXT = 0xFFE8F4FF;      // snow white
    public static final int TEXT_DIM = 0xFF8FA3C4;  // frosted grey-blue

    /** Slow global animation phase in [0,1). */
    public static float time() {
        return (System.currentTimeMillis() % 16000L) / 16000f;
    }

    /** Sample the palette, ping-pong so there is no hard seam. */
    public static int at(float t, int alpha) {
        float p = t - (float) Math.floor(t);
        float tri = 1f - Math.abs(2f * p - 1f);
        float s = tri * (PALETTE.length - 1);
        int i = Math.min((int) s, PALETTE.length - 2);
        float f = s - i;
        int a = PALETTE[i], b = PALETTE[i + 1];
        int r = (int) (((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f);
        int g = (int) (((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f);
        int bl = (int) ((a & 255) * (1 - f) + (b & 255) * f);
        return (alpha << 24) | (r << 16) | (g << 8) | bl;
    }
}
