package cocp;

/** Shared eight-color art direction with four precomputed material value steps. */
public final class Palette {
    public static final int BURGUNDY = 0x783546,
            CREAM = 0xeee1c5,
            GOLD = 0xb58a49,
            TEAL = 0x376b70,
            INK = 0x191c24,
            SHADOW = 0x343748,
            SKIN = 0xc48f70,
            UMBER = 0x6e493b;
    private static final int[] BASE = {BURGUNDY, CREAM, GOLD, TEAL, INK, SHADOW, SKIN, UMBER};
    public static final int[][] RAMPS = new int[8][4];

    static {
        for (int i = 0; i < 8; i++)
            for (int j = 0; j < 4; j++)
                RAMPS[i][j] = mix(SHADOW, BASE[i], new double[] {.30, .57, .80, 1}[j]);
    }

    public static int material(int rgb) {
        int best = 0;
        double score = 1e20;
        for (int i = 0; i < 8; i++) {
            double dr = ((rgb >> 16) & 255) - ((BASE[i] >> 16) & 255),
                    dg = ((rgb >> 8) & 255) - ((BASE[i] >> 8) & 255),
                    db = (rgb & 255) - (BASE[i] & 255),
                    d = dr * dr + dg * dg + db * db;
            if (d < score) {
                score = d;
                best = i;
            }
        }
        return best;
    }

    public static int mix(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t),
                g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t),
                v = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | v;
    }
}
