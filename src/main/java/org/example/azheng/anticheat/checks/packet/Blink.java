package org.example.azheng.anticheat.checks.packet;

import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import org.bukkit.entity.Player;
import org.example.azheng.anticheat.Anticheat;
import org.example.azheng.anticheat.checks.Check;
import org.example.azheng.anticheat.data.PlayerData;
import org.example.azheng.anticheat.utils.ServerTick;

import java.util.Arrays;
import java.util.HashSet;

/**
 * Detects Blink and FakeLag. They work in the same way:
 * outgoing flying packets are withheld, then arrive bunched in a burst after silence.
 * Blink = one huge gap flushed at once; FakeLag = shorter bounded gaps, repeated.
 *
 * A vanilla client sends a flying packet ~every 50ms (one per tick). Real lag keeps
 * that spacing (packets resume ~50ms apart); a queued flush dumps several within a
 * few ms. The gap length is used only to label which module it likely was.
 */
public class Blink extends Check {
    public Blink(String name) {
        super(name);
    }

    private static final long GAP_MS          = 100; // silence longer than ~2 ticks
    private static final long BURST_WINDOW_MS = 50;  // a flush lands within this window
    private static final int  BURST_MIN       = 3;   // floor for the scaled burst requirement
    private static final int  BURST_CAP       = 10;  // enough evidence; don't demand a full flush

    private final HashSet<PacketTypeCommon> flyingPackets = new HashSet<>(Arrays.asList(
            PacketType.Play.Client.PLAYER_FLYING,
            PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION,
            PacketType.Play.Client.PLAYER_POSITION,
            PacketType.Play.Client.PLAYER_ROTATION
    ));

    @Override
    public void onPacketReceive(PacketReceiveEvent e) {
        if (!flyingPackets.contains(e.getPacketType())) return;

        Player p = e.getPlayer();
        PlayerData data = Anticheat.instance.dataManager.getPlayerData(p);
        if (data == null) return;

        long now = System.currentTimeMillis();
        long gap = now - data.lastFlyingMs;
        data.lastFlyingMs = now;

        if (gap > GAP_MS) {
            // Server-process freeze (GC etc.) also bunches packets on the netty thread.
            // If the process stalled during this silence, the gap isn't the client's fault.
            if (ServerTick.lastStallMs >= now - gap) {
                data.watchingRelease = false;
                return;
            }
            // Silence ended cleanly -> watch whether packets now arrive bunched (flush)
            // or resume at a normal ~50ms cadence (just network lag / AFK).
            data.blinkGap = gap;
            data.blinkReleaseStart = now;
            data.blinkReleaseCount = 1;
            data.watchingRelease = true;
            return;
        }

        if (!data.watchingRelease) return;

        if (now - data.blinkReleaseStart <= BURST_WINDOW_MS) {
            data.blinkReleaseCount++;
            // A queued hold of N ms should flush roughly N/50 flying packets; requiring
            // most of that keeps short FakeLag holds detectable without loosening Blink.
            int required = (int) Math.max(BURST_MIN, Math.min(BURST_CAP, data.blinkGap / 50 - 1));
            if (data.blinkReleaseCount >= required) {
                data.watchingRelease = false;
                data.blinkBuffer++;
                String mode = data.blinkGap > 1000 ? "Blink" : "FakeLag";
                // FakeLag pulses every few hundred ms, so evidence accumulates fast and
                // a lower threshold is safe; Blink toggles are rarer, keep it stricter.
                int flagAt = mode.equals("Blink") ? 3 : 2;
                if (data.blinkBuffer > flagAt) {
                    flag(p, mode + ": flushed " + data.blinkReleaseCount + " flying packets in "
                            + (now - data.blinkReleaseStart) + "ms after " + data.blinkGap + "ms silence");
                }
            }
        } else {
            // Packets resumed spaced out -> genuine lag, not a queued flush.
            data.watchingRelease = false;
            data.blinkBuffer = Math.max(0, data.blinkBuffer - 1);
        }
    }
}
