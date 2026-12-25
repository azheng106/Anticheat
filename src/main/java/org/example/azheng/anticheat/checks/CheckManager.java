package org.example.azheng.anticheat.checks;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.example.azheng.anticheat.checks.combat.*;
import org.example.azheng.anticheat.checks.movement.NoFallA;
import org.example.azheng.anticheat.checks.movement.PredictionA;
import org.example.azheng.anticheat.checks.movement.SpeedA;
import org.example.azheng.anticheat.checks.packet.Blink;
import org.example.azheng.anticheat.checks.packet.InvalidPitch;
import org.example.azheng.anticheat.checks.packet.Timer;
import org.example.azheng.anticheat.checks.packet.TransactionSpoof;
import org.example.azheng.anticheat.data.PlayerData;
import org.example.azheng.anticheat.prediction.PredictionResult;

import java.util.ArrayList;
import java.util.List;

public class CheckManager {
    private final Plugin plugin;

    public CheckManager(Plugin plugin) {
        this.plugin = plugin;
    }

    private final List<PredictionCheck> predictionChecks = new ArrayList<>();

    /** Called by listeners.PredictionListener after every predicted movement packet. */
    public void onPrediction(Player player, PlayerData data, PredictionResult result) {
        for (PredictionCheck check : predictionChecks) {
            check.onPrediction(player, data, result);
        }
    }

    public void registerChecks() {
        // PREDICTION (fed by listeners.PredictionListener, not registered with PacketEvents)
        predictionChecks.add(new PredictionA("Prediction (A)"));

        // COMBAT
        PacketEvents.getAPI().getEventManager().registerListener(
                new KillauraA("Aura (A)"), PacketListenerPriority.NORMAL);
        PacketEvents.getAPI().getEventManager().registerListener(
                new KillauraB("Aura (B)"), PacketListenerPriority.NORMAL);
//        PacketEvents.getAPI().getEventManager().registerListener(
//                new AimA("Aim (A)"), PacketListenerPriority.NORMAL);

        // Reach (A) is the old check that doesn't accoutn for movement interpolation or lag.
        // Reach (B) is its replacement
        PacketEvents.getAPI().getEventManager().registerListener(
                new ReachA("Reach (A)"), PacketListenerPriority.NORMAL);
        PacketEvents.getAPI().getEventManager().registerListener(
                new ReachB("Reach (B)"), PacketListenerPriority.NORMAL);

        // MOVEMENT
        PacketEvents.getAPI().getEventManager().registerListener(
                new SpeedA("Speed (A)"), PacketListenerPriority.NORMAL);
        Bukkit.getPluginManager().registerEvents(new NoFallA("NoFall (A)"), plugin);
        //Bukkit.getPluginManager().registerEvents(new NoFallB("NoFall (B)"), plugin);

        // PACKET
        PacketEvents.getAPI().getEventManager().registerListener(
                new Timer("Timer"), PacketListenerPriority.NORMAL);
        PacketEvents.getAPI().getEventManager().registerListener(
                new InvalidPitch("InvalidPitch"), PacketListenerPriority.NORMAL);
//        PacketEvents.getAPI().getEventManager().registerListener(
//                new Blink("Blink"), PacketListenerPriority.NORMAL);
        PacketEvents.getAPI().getEventManager().registerListener(
                new TransactionSpoof("TransactionSpoof"), PacketListenerPriority.NORMAL);
    }
}
