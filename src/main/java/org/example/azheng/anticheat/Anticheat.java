package org.example.azheng.anticheat;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.example.azheng.anticheat.checks.CheckManager;
import org.example.azheng.anticheat.commands.DebugCommand;
import org.example.azheng.anticheat.commands.PingCommand;
import org.example.azheng.anticheat.data.DataManager;
import org.example.azheng.anticheat.listeners.JoinLeaveListener;
import org.example.azheng.anticheat.listeners.MoveListener;
import org.example.azheng.anticheat.listeners.PredictionListener;
import org.example.azheng.anticheat.listeners.RotationListener;
import org.example.azheng.anticheat.utils.ServerTick;
import org.example.azheng.anticheat.utils.TargetTracker;

public final class Anticheat extends JavaPlugin {

    public static Anticheat instance;
    public DataManager dataManager;
    public TargetTracker targetTracker;
    public CheckManager checkManager;

    @Override
    public void onLoad() {
        PacketEvents.setAPI(SpigotPacketEventsBuilder.build(this));
        PacketEvents.getAPI().load();
    }

    @Override
    public void onEnable() {
        instance = this;
        PacketEvents.getAPI().init();
        dataManager = new DataManager();
        targetTracker = new TargetTracker();
        checkManager = new CheckManager(this);

        Bukkit.getPluginManager().registerEvents(new JoinLeaveListener(), this);
        PacketEvents.getAPI().getEventManager().registerListener(
                new RotationListener(), PacketListenerPriority.LOWEST);
        PacketEvents.getAPI().getEventManager().registerListener(
                new MoveListener(), PacketListenerPriority.LOWEST);
        // LOW: after the LOWEST listeners, before the checks at NORMAL
        PacketEvents.getAPI().getEventManager().registerListener(
                new PredictionListener(), PacketListenerPriority.LOW);

        checkManager.registerChecks();

        // Detects server-process freezes so the Blink check can ignore packet bursts
        // that are caused by the server catching up rather than by client withholding.
        Bukkit.getScheduler().runTaskTimer(this, new ServerTick(), 0L, 1L);

        getCommand("ping").setExecutor(new PingCommand());
        getCommand("ac").setExecutor(new DebugCommand());
    }

    @Override
    public void onDisable() {
        PacketEvents.getAPI().terminate();
    }

}
