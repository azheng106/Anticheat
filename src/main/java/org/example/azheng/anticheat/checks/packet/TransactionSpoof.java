package org.example.azheng.anticheat.checks.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientWindowConfirmation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowConfirmation;
import org.bukkit.entity.Player;
import org.example.azheng.anticheat.Anticheat;
import org.example.azheng.anticheat.checks.Check;
import org.example.azheng.anticheat.data.PlayerData;

import java.util.Arrays;
import java.util.HashSet;

/**
 * The server sends transaction (window confirmation) probes to the client; a vanilla client answers each one
 * immediately. TCP ordering guarantees that any flying packet the client sends
 * AFTER receiving a probe arrives after its response. So if flying packets keep
 * streaming in while the response never shows up, the client is holding or eating
 * transaction packets, which is the trick used to spoof ping and dodge timer/velocity
 * checks. Real lag can't produce this signature: it delays the flying packets
 * and the transaction response equally.
 */
public class TransactionSpoof extends Check {
    public TransactionSpoof(String name) {
        super(name);
    }

    private static final int FLYING_MAX   = 5; // ~250ms of movement with a probe unanswered
    private static final int REFLAG_EVERY = 20; // re-alert cadence while it stays unanswered

    private final HashSet<PacketTypeCommon> flyingPackets = new HashSet<>(Arrays.asList(
            PacketType.Play.Client.PLAYER_FLYING,
            PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION,
            PacketType.Play.Client.PLAYER_POSITION,
            PacketType.Play.Client.PLAYER_ROTATION
    ));

    @Override
    public void onPacketReceive(PacketReceiveEvent e) {
        PacketTypeCommon type = e.getPacketType();

        Player p = e.getPlayer();
        PlayerData data = Anticheat.instance.dataManager.getPlayerData(p);
        if (data == null) return;

        if (type == PacketType.Play.Client.WINDOW_CONFIRMATION) {
            short action = new WrapperPlayClientWindowConfirmation(e).getActionId();
            // Only accept our own probe ids; vanilla inventory transactions
            // (positive action numbers) also pass through here.
            if (data.pendingTransAction != null && data.pendingTransAction == action) {
                data.pendingTransAction = null;
                data.flyingSinceTransResponse = 0;
            }
            return;
        }

        if (!flyingPackets.contains(type)) return;

        data.flyingSinceTransResponse++;

        // Keep exactly one probe in flight; send a new probe as soon as the
        // previous response arrives, so the check is clocked by the client's RTT.
        if (data.pendingTransAction == null) {
            short action = data.transActionCounter--;
            if (data.transActionCounter < -32000) data.transActionCounter = (short) -30000;
            data.pendingTransAction = action;
            PacketEvents.getAPI().getPlayerManager().sendPacket(p,
                    new WrapperPlayServerWindowConfirmation(0, action, false));
        }

        if (data.flyingSinceTransResponse > FLYING_MAX) {
            data.transactionSpoofBuffer++;
            if ((data.flyingSinceTransResponse - FLYING_MAX - 1) % REFLAG_EVERY == 0) {
                if (data.transactionSpoofBuffer > 6) {
                    flag(p, data.flyingSinceTransResponse + " flying packets since last transaction response, b=" + data.transactionSpoofBuffer);
                }
            }
        } else {
            data.transactionSpoofBuffer = Math.max(0, data.transactionSpoofBuffer - 1);
        }
    }
}
