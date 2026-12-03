package org.example.azheng.anticheat.prediction;

/**
 * The outcome of predicting one movement packet.
 *
 * Either the engine simulated the tick ({@link #isSupported()}), in which case
 * {@link #offset} is how far the closest legal input landed from where the client said
 * it went, or it skipped the tick for {@link #skipReason} and checks must ignore it.
 */
public final class PredictionResult {
    /** Closest input, or null when the tick was skipped before simulating. */
    public final Input input;
    /** Distance between the closest prediction and the reported position, in blocks. */
    public final double offset;
    /** State after the closest prediction, or null when skipped before simulating. */
    public final PlayerState predicted;
    /** Why the tick was not checked, or null when it was. */
    public final String skipReason;
    /** Position the client reported. */
    public final double actualX, actualY, actualZ;

    public PredictionResult(Input input, double offset, PlayerState predicted, String skipReason,
                            double actualX, double actualY, double actualZ) {
        this.input = input;
        this.offset = offset;
        this.predicted = predicted;
        this.skipReason = skipReason;
        this.actualX = actualX;
        this.actualY = actualY;
        this.actualZ = actualZ;
    }

    public static PredictionResult skipped(String reason, double x, double y, double z) {
        return new PredictionResult(null, 0.0D, null, reason, x, y, z);
    }

    public boolean isSupported() {
        return skipReason == null;
    }

    /** Same result, now marked as skipped (used when the engine finds a reason after simulating). */
    public PredictionResult withSkipReason(String reason) {
        return new PredictionResult(input, offset, predicted, reason, actualX, actualY, actualZ);
    }
}
