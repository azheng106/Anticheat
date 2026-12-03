package org.example.azheng.anticheat.commands;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.example.azheng.anticheat.Anticheat;
import org.example.azheng.anticheat.data.PlayerData;
import org.example.azheng.anticheat.prediction.McMath;

/**
 * /ac debug          toggles the prediction overlay (offset and guessed keys) on your actionbar
 * /ac debug mathsin  switches the engine between the client's sin table and Math.sin, for
 *                    every player (test servers only)
 */
public class DebugCommand implements CommandExecutor {

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0 || !args[0].equalsIgnoreCase("debug")) {
            sender.sendMessage(ChatColor.RED + "Usage: /ac debug [mathsin]");
            return true;
        }

        if (args.length > 1 && args[1].equalsIgnoreCase("mathsin")) {
            McMath.useJavaMath = !McMath.useJavaMath;
            sender.sendMessage(ChatColor.GRAY + "Prediction now uses " + ChatColor.AQUA
                    + (McMath.useJavaMath ? "Math.sin (wrong on purpose)" : "the client's sin table"));
            return true;
        }

        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Only players can see the overlay.");
            return true;
        }
        PlayerData data = Anticheat.instance.dataManager.getPlayerData((Player) sender);
        if (data == null) return true;

        data.predictionDebug = !data.predictionDebug;
        sender.sendMessage(ChatColor.GRAY + "Prediction overlay " + (data.predictionDebug
                ? ChatColor.GREEN + "on" : ChatColor.RED + "off"));
        return true;
    }
}
