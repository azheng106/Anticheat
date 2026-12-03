package org.example.azheng.anticheat.checks;

import org.bukkit.entity.Player;
import org.example.azheng.anticheat.data.PlayerData;
import org.example.azheng.anticheat.prediction.PredictionResult;

/**
 * A check that reads the prediction engine's result instead of parsing packets itself.
 * Called by CheckManager.onPrediction once per movement packet with a position.
 */
public abstract class PredictionCheck extends Check {
    public PredictionCheck(String name) {
        super(name);
    }

    public abstract void onPrediction(Player player, PlayerData data, PredictionResult result);
}
