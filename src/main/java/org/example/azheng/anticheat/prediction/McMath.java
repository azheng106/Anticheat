package org.example.azheng.anticheat.prediction;

/**
 * Port of the 1.8 client's {@code MathHelper}.
 *
 * The client does not use {@link Math#sin}. It looks the value up in a 65,536-entry
 * table of floats, so its sin/cos are slightly "wrong", and the prediction has to be
 * wrong in exactly the same way. With Math.sin instead, a player strafing at an angle
 * drifts away from the prediction by about 1e-4 per tick.
 */
public final class McMath {
    private static final float[] SIN_TABLE = new float[65536];

    static {
        for (int i = 0; i < 65536; i++) {
            SIN_TABLE[i] = (float) Math.sin((double) i * Math.PI * 2.0D / 65536.0D);
        }
    }

    /**
     * Debug switch for the video: when true, use the real {@link Math#sin}/{@link Math#cos}
     * instead of the client's table, to show the offset drift it causes. Global, so only
     * flip it on a test server.
     */
    public static volatile boolean useJavaMath = false;

    private McMath() {}

    public static float sin(float value) {
        if (useJavaMath) return (float) Math.sin(value);
        return SIN_TABLE[(int) (value * 10430.378F) & 65535];
    }

    public static float cos(float value) {
        if (useJavaMath) return (float) Math.cos(value);
        return SIN_TABLE[(int) (value * 10430.378F + 16384.0F) & 65535];
    }

    public static float sqrt(float value) {
        return (float) Math.sqrt(value);
    }

    public static int floor(double value) {
        int i = (int) value;
        return value < (double) i ? i - 1 : i;
    }
}
