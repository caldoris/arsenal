package caldoris.arsenal.util;

public final class GlowGate {
    private GlowGate() {}

    public static volatile boolean seen = false;
    private static int depth = 0;

    public static void enter() { seen = true; depth++; }
    public static void exit() { if (depth > 0) depth--; }

    public static boolean open() { return !seen || depth > 0; }
}
