package org.example.azheng.anticheat.checks.movement;

import org.bukkit.entity.Player;
import org.example.azheng.anticheat.checks.PredictionCheck;
import org.example.azheng.anticheat.data.PlayerData;
import org.example.azheng.anticheat.prediction.PredictionResult;

/**
 * Flags movement that no legal input explains.
 *
 * A legit tick lands within about 1e-14 of the prediction (rounding). Anything past
 * 0.001 blocks means even the closest key combination could not produce the movement:
 * too fast (speed), too high (fly / high jump), or sprinting in a direction a vanilla
 * client cannot sprint in (omni-sprint).
 */
public class PredictionA extends PredictionCheck {
    private static final double MAX_OFFSET = 1.0E-3;
    private static final double FLAG_BUFFER = 5.0;
    private static final double BUFFER_DECAY = 0.05;

    public PredictionA(String name) {
        super(name);
    }

    @Override
    public void onPrediction(Player p, PlayerData data, PredictionResult result) {
        if (!result.isSupported()) return;

        if (result.offset > MAX_OFFSET) {
            data.predictionABuffer = Math.min(FLAG_BUFFER * 2, data.predictionABuffer + 1.0);
            if (data.predictionABuffer > FLAG_BUFFER) {
                flag(p, String.format("offset=%.4f closest=%s, b=%.1f",
                        result.offset, result.input.describe(), data.predictionABuffer));
            }
        } else {
            data.predictionABuffer = Math.max(0.0, data.predictionABuffer - BUFFER_DECAY);
        }
    }
}
