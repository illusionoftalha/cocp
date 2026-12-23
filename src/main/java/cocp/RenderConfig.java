package cocp;

/** Live renderer controls; edit or set these fields from a debugger without rebuilding assets. */
public final class RenderConfig {
    public static volatile double FOV = 55, FOG = .012, DITHER = .06, LIGHT_RADIUS = 180;
    public static volatile int OUTLINE = 1;
    public static volatile boolean GRAIN = true;
    public static final int INTERNAL_WIDTH = 640, INTERNAL_HEIGHT = 360;
}
