package dev.colorsetp.mistep;

/** Portable perceptual curve, bounded by the display's reported accessible brightness range. */
public final class ColorOsBrightnessCurve {
    public static final int GAMMA_SPACE_MAX = 65535;
    public static int convertLinearToGammaFloat(float value, float min, float max) {
        check(min, max);
        double fraction = Math.max(0, Math.min(1, (value - min) / (max - min)));
        return (int)Math.round(Math.sqrt(fraction) * GAMMA_SPACE_MAX);
    }
    public static float convertGammaToLinearFloat(int value, float min, float max) {
        check(min, max);
        double fraction = Math.max(0, Math.min(1, value / (double)GAMMA_SPACE_MAX));
        return (float)(min + fraction * fraction * (max - min));
    }
    private static void check(float min, float max) {
        if (!Float.isFinite(min) || !Float.isFinite(max) || min < 0 || max > 1 || max <= min)
            throw new IllegalArgumentException("Invalid display brightness range");
    }
}
