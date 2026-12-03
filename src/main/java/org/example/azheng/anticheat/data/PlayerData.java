package org.example.azheng.anticheat.data;

import org.bukkit.entity.Player;
import org.example.azheng.anticheat.prediction.PlayerState;
import org.example.azheng.anticheat.prediction.PredictionResult;
import org.example.azheng.anticheat.utils.EvictingList;

import java.util.LinkedList;

public class PlayerData {
    public PlayerData(Player player) {
        this.player = player;
        this.lastX = player.getLocation().getX();
        this.lastY = player.getLocation().getY();
        this.lastZ = player.getLocation().getZ();

        this.predictionState = new PlayerState();
        this.predictionState.x = this.lastX;
        this.predictionState.y = this.lastY;
        this.predictionState.z = this.lastZ;
        this.predictionState.yaw = player.getLocation().getYaw();
        this.predictionState.onGround = player.isOnGround();
    }

    // Prediction engine, maintained by listeners.PredictionListener
    public PlayerState predictionState;
    public PredictionResult lastPrediction;
    public boolean teleportPending = true;  // the first position packet after joining just resyncs
    public boolean uncertainNext = false;   // the tick after a resync starts from an estimated motion
    public int ticksWithoutPosition = 0;    // flying packets without a position since the last one with
    public int attacksThisTick = 0;
    public boolean reportedSprinting = false; // from START/STOP_SPRINTING, state at the end of the client's tick
    public int velocityGraceTicks = 0;
    public boolean predictionDebug = false; // /ac debug actionbar overlay

    // General
    public Player player;
    public Object boundingBox;
    public double lastX, lastY, lastZ;
    public boolean onGround, clientGround, lastClientGround;
    public double deltaXZ, deltaY;

    public boolean inLiquid, onStairSlab, onIce, onClimbable, onSlime, underBlock;
    public int liquidTicks, iceTicks, slimeTicks, underBlockTicks;
    public int airTicks, groundTicks;
    public int speedPotionLevel;

    // Aim
    public float lastYaw = 0, lastPitch = 0;
    public float deltaYaw = 0, deltaPitch = 0, lastDeltaYaw = 0, lastDeltaPitch = 0;
    public float yawGcd = 0, pitchGcd = 0, lastYawGcd = 0, lastPitchGcd = 0;
    public LinkedList<Float> yawGcdList = new EvictingList<>(45);
    public LinkedList<Float> pitchGcdList = new EvictingList<>(45);
    // 0.0603

    // Velocity
    public int velXTicks, velYTicks, velZTicks;

    // Killaura A
    public long lastFlying;

    // NoFall A
    public boolean lastServerGround = true;
    public boolean nearGround;

    // Timer
    public long lastMs = System.currentTimeMillis();
    public int threshold = 250;

    // TransactionSpoof
    public short transActionCounter = (short) -30000; // probe ids, outside vanilla's range
    public Short pendingTransAction = null;           // outstanding probe, null = none in flight
    public int flyingSinceTransResponse = 0;
    public int transactionSpoofBuffer = 0;

    // Blink / FakeLag
    public long lastFlyingMs = System.currentTimeMillis();
    public long blinkGap = 0;              // length of the silence preceding a release
    public long blinkReleaseStart = 0;
    public int blinkReleaseCount = 0;
    public boolean watchingRelease = false;
    public int blinkBuffer = 0;

    // Buffers
    public int auraABuffer = 0, auraBBuffer = 0;
    public int nofallABuffer = 0;
    public int speedABuffer = 0;
    public int aimABuffer = 0;
    public long timerBalance = 0;
    public int reachABuffer = 0;
    public double reachBBuffer = 0f;
    public double predictionABuffer = 0;

    public boolean isVelocityTaken() {
        return velXTicks > 0 || velYTicks > 0 || velZTicks > 0;
    }

    /**
     * Decrements velXTicks, velYTicks, and velZTicks by 1 if they are positive.
     * This function is called every MoveEvent in listeners.MoveListener
     */
    public void reduceVelocity() {
        velXTicks = Math.max(0, velXTicks - 1);
        velYTicks = Math.max(0, velYTicks - 1);
        velZTicks = Math.max(0, velZTicks - 1);
    }
}
