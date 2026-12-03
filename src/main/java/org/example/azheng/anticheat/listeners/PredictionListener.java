package org.example.azheng.anticheat.listeners;

import com.github.retrooper.packetevents.event.PacketListener;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityVelocity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerExplosion;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffectType;
import org.example.azheng.anticheat.Anticheat;
import org.example.azheng.anticheat.data.PlayerData;
import org.example.azheng.anticheat.prediction.AABB;
import org.example.azheng.anticheat.prediction.McMath;
import org.example.azheng.anticheat.prediction.PlayerState;
import org.example.azheng.anticheat.prediction.PredictionEngine;
import org.example.azheng.anticheat.prediction.PredictionResult;
import org.example.azheng.anticheat.prediction.bukkit.BukkitCollisionWorld;
import org.example.azheng.anticheat.utils.PlayerUtils;
import org.example.azheng.anticheat.utils.ReflectionUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Runs the prediction engine on every movement packet and hands the result to the
 * prediction checks (CheckManager.onPrediction).
 *
 * The engine can only simulate plain walking, sprinting and jumping so far. Every tick
 * that involves something it cannot simulate yet is skipped with a reason, and the
 * player's state is resynced to where the client says it is. Later episodes remove
 * these skips one by one.
 */
public class PredictionListener implements PacketListener {
    private final PredictionEngine engine = new PredictionEngine();

    /**
     * Server positions of all online players, refreshed every tick on the main thread.
     * Reading entity lists from the netty thread is not safe, so this snapshot is used
     * to notice players standing close enough to push each other.
     */
    private volatile List<double[]> playerSnapshot = Collections.emptyList();

    public PredictionListener() {
        Bukkit.getScheduler().runTaskTimer(Anticheat.instance, () -> {
            List<double[]> snap = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                snap.add(new double[]{p.getEntityId(), p.getWorld().getUID().hashCode(),
                        p.getLocation().getX(), p.getLocation().getY(), p.getLocation().getZ()});
            }
            playerSnapshot = snap;
        }, 1L, 1L);
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent e) {
        Player p = e.getPlayer();
        if (p == null) return;
        PlayerData data = Anticheat.instance.dataManager.getPlayerData(p);
        if (data == null) return;

        PacketTypeCommon type = e.getPacketType();

        if (type == PacketType.Play.Client.INTERACT_ENTITY) {
            if (new WrapperPlayClientInteractEntity(e).getAction()
                    == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                data.attacksThisTick++;
            }
            return;
        }

        if (type == PacketType.Play.Client.ENTITY_ACTION) {
            // Sent at the end of the tick the sneak key changed, before that tick's
            // position, so the state is right for the movement packet that follows.
            WrapperPlayClientEntityAction.Action action = new WrapperPlayClientEntityAction(e).getAction();
            if (action == WrapperPlayClientEntityAction.Action.START_SNEAKING) data.predictionState.sneaking = true;
            if (action == WrapperPlayClientEntityAction.Action.STOP_SNEAKING) data.predictionState.sneaking = false;
            // Same timing for sprint: this is the sprint state at the end of this tick.
            if (action == WrapperPlayClientEntityAction.Action.START_SPRINTING) data.reportedSprinting = true;
            if (action == WrapperPlayClientEntityAction.Action.STOP_SPRINTING) data.reportedSprinting = false;
            return;
        }

        boolean hasPosition = type == PacketType.Play.Client.PLAYER_POSITION
                || type == PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION;
        boolean hasRotation = type == PacketType.Play.Client.PLAYER_ROTATION
                || type == PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION;
        if (!hasPosition && !hasRotation && type != PacketType.Play.Client.PLAYER_FLYING) return;

        // One flying packet = one client tick.
        WrapperPlayClientPlayerFlying flying = new WrapperPlayClientPlayerFlying(e);
        PlayerState state = data.predictionState;
        if (hasRotation) state.yaw = flying.getLocation().getYaw();
        if (data.velocityGraceTicks > 0) data.velocityGraceTicks--;

        if (!hasPosition) {
            // The client moved less than 0.03 blocks this tick and did not say where it is.
            // Handled properly in episode 11f; for now the next position is just resynced.
            data.ticksWithoutPosition++;
            data.attacksThisTick = 0;
            state.lastSprinting = data.reportedSprinting;
            return;
        }

        double x = flying.getLocation().getX();
        double y = flying.getLocation().getY();
        double z = flying.getLocation().getZ();
        boolean clientGround = flying.isOnGround();

        state.speedLevel = PlayerUtils.getPotionEffectLevel(p, PotionEffectType.SPEED);
        state.slownessLevel = PlayerUtils.getPotionEffectLevel(p, PotionEffectType.SLOW);
        state.jumpBoostLevel = PlayerUtils.getPotionEffectLevel(p, PotionEffectType.JUMP);

        BukkitCollisionWorld world = new BukkitCollisionWorld(p);
        String skip = skipReason(p, data, state, x, y, z);
        PredictionResult result = skip != null
                ? PredictionResult.skipped(skip, x, y, z)
                : engine.predict(state, x, y, z, data.attacksThisTick, world);

        // Carry the state into the next tick.
        if (result.isSupported() && result.offset < 0.03) {
            // Trust our own motion; only snap the position to the client's, so tiny
            // rounding differences can never add up.
            PlayerState next = result.predicted.copy();
            next.x = x;
            next.y = y;
            next.z = z;
            data.predictionState = next;
            data.uncertainNext = false;
        } else {
            // Skipped, or so far off that our motion is meaningless: start over from what
            // the client reported.
            AABB box = state.box();
            float slip = world.getSlipperiness(McMath.floor(state.x), McMath.floor(box.minY) - 1, McMath.floor(state.z));
            state.resync(x, y, z, clientGround, slip);
            // After a skipped tick the estimated motion can be off (several ticks in one
            // delta, or a collision zeroed an axis), so give the next tick a pass too.
            // A pass never causes another pass. Checked ticks that were far off are not
            // given one: one tick of delta is enough to estimate the motion exactly.
            data.uncertainNext = !result.isSupported() && !"resync".equals(result.skipReason);
        }

        // Air acceleration next tick depends on whether the player ended THIS tick sprinting.
        // In the air the engine cannot see that (sprint only changes air movement a tick
        // later), so take it from the client's sprint packets, which describe exactly that.
        data.predictionState.lastSprinting = data.reportedSprinting;

        data.ticksWithoutPosition = 0;
        data.attacksThisTick = 0;
        data.lastPrediction = result;

        if (data.predictionDebug) {
            ReflectionUtils.sendActionBar(p, describe(result));
        }

        Anticheat.instance.checkManager.onPrediction(p, data, result);
    }

    @Override
    public void onPacketSend(PacketSendEvent e) {
        Player p = e.getPlayer();
        if (p == null) return;
        PlayerData data = Anticheat.instance.dataManager.getPlayerData(p);
        if (data == null) return;

        PacketTypeCommon type = e.getPacketType();

        if (type == PacketType.Play.Server.ENTITY_VELOCITY) {
            // Knockback. We do not know which client tick applies it until episode 11g,
            // so skip roughly a round trip of ticks plus the time it takes to settle.
            if (new WrapperPlayServerEntityVelocity(e).getEntityId() == p.getEntityId()) {
                data.velocityGraceTicks = velocityGrace(p);
            }
        } else if (type == PacketType.Play.Server.EXPLOSION) {
            Vector3d kb = new WrapperPlayServerExplosion(e).getKnockback();
            if (kb != null && (kb.getX() != 0 || kb.getY() != 0 || kb.getZ() != 0)) {
                data.velocityGraceTicks = velocityGrace(p);
            }
        } else if (type == PacketType.Play.Server.PLAYER_POSITION_AND_LOOK
                || type == PacketType.Play.Server.RESPAWN) {
            data.teleportPending = true;
        }
    }

    /** Why this tick cannot be simulated yet, or null if it can. */
    private String skipReason(Player p, PlayerData data, PlayerState state, double x, double y, double z) {
        if (data.teleportPending) {
            data.teleportPending = false;
            return "teleport";
        }
        if (p.getAllowFlight() || p.isFlying()
                || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) return "flying";
        if (p.isInsideVehicle()) return "vehicle";
        if (p.isDead()) return "dead";
        if (data.ticksWithoutPosition > 0) return "0.03";
        if (data.velocityGraceTicks > 0) return "velocity";
        if (data.uncertainNext) return "resync";

        String block = unsupportedBlock(p.getWorld(), state.box().union(AABB.forPlayer(x, y, z)));
        if (block != null) return block;

        if (nearOtherPlayer(p, x, y, z)) return "entity push";
        return null;
    }

    /**
     * Blocks with movement rules the engine does not have yet: water, lava, ladders,
     * vines, cobwebs, soul sand and slime (episode 11h). Ice works already, it only
     * changes the friction value.
     */
    private String unsupportedBlock(World world, AABB area) {
        int minX = McMath.floor(area.minX - 0.3), maxX = McMath.floor(area.maxX + 0.3);
        int minY = McMath.floor(area.minY - 1.0), maxY = McMath.floor(area.maxY + 0.3);
        int minZ = McMath.floor(area.minZ - 0.3), maxZ = McMath.floor(area.maxZ + 0.3);

        for (int bx = minX; bx <= maxX; bx++) {
            for (int bz = minZ; bz <= maxZ; bz++) {
                if (!world.isChunkLoaded(bx >> 4, bz >> 4)) return "unloaded chunk";
                for (int by = minY; by <= maxY; by++) {
                    Material m = world.getBlockAt(bx, by, bz).getType();
                    switch (m) {
                        case WATER: case STATIONARY_WATER: case LAVA: case STATIONARY_LAVA:
                            return "liquid";
                        case LADDER: case VINE:
                            return "climbable";
                        case WEB:
                            return "cobweb";
                        case SOUL_SAND:
                            return "soul sand";
                        case SLIME_BLOCK:
                            return "slime";
                        default:
                            break;
                    }
                }
            }
        }
        return null;
    }

    /** Players whose boxes overlap (with the 0.2 the client adds) push each other apart. */
    private boolean nearOtherPlayer(Player p, double x, double y, double z) {
        int self = p.getEntityId();
        int worldId = p.getWorld().getUID().hashCode();
        for (double[] o : playerSnapshot) {
            if ((int) o[0] == self || (int) o[1] != worldId) continue;
            if (Math.abs(o[2] - x) < 1.0 && Math.abs(o[4] - z) < 1.0 && Math.abs(o[3] - y) < 2.0) return true;
        }
        return false;
    }

    private static int velocityGrace(Player p) {
        int ping = 0;
        try {
            ping = Math.max(0, ReflectionUtils.getPing(p));
        } catch (Exception ignored) {
        }
        return (int) Math.ceil(ping / 50.0) + 10;
    }

    /** Actionbar text for /ac debug. */
    private static String describe(PredictionResult r) {
        if (!r.isSupported()) {
            String text = ChatColor.DARK_GRAY + "skip: " + ChatColor.GRAY + r.skipReason;
            if (r.input != null) text += ChatColor.DARK_GRAY + " | " + ChatColor.WHITE + r.input.describe();
            return text;
        }
        ChatColor color = r.offset < 1.0E-4 ? ChatColor.GREEN : r.offset < 1.0E-3 ? ChatColor.YELLOW : ChatColor.RED;
        return ChatColor.GRAY + "offset " + color + String.format("%.2e", r.offset)
                + ChatColor.DARK_GRAY + " | " + ChatColor.WHITE + r.input.describe();
    }
}
