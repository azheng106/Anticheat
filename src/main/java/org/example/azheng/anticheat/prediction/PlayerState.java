package org.example.azheng.anticheat.prediction;

/**
 * Everything the 1.8 client's movement code reads at the start of a tick.
 * The engine copies one of these per candidate input and steps the copy forward.
 */
public class PlayerState {
    public double x, y, z;
    public double motionX, motionY, motionZ;
    public boolean onGround;
    public boolean collidedHorizontally, collidedVertically;

    /** The yaw the client moves with this tick (the one in its latest flying packet). */
    public float yaw;

    /** Known from the client's ENTITY_ACTION packets, which arrive in tick order. */
    public boolean sneaking;

    /**
     * Whether the player was sprinting at the END of the previous tick. The client sets its
     * air acceleration (jumpMovementFactor) from isSprinting() AFTER moving, so this tick's
     * air movement uses last tick's sprint state. Ground speed reads the sprint attribute
     * live, so it is not affected.
     */
    public boolean lastSprinting;

    /** Potion levels as amplifier + 1, so 0 means no effect. */
    public int speedLevel, slownessLevel, jumpBoostLevel;

    public PlayerState copy() {
        PlayerState s = new PlayerState();
        s.x = x; s.y = y; s.z = z;
        s.motionX = motionX; s.motionY = motionY; s.motionZ = motionZ;
        s.onGround = onGround;
        s.collidedHorizontally = collidedHorizontally;
        s.collidedVertically = collidedVertically;
        s.yaw = yaw;
        s.sneaking = sneaking;
        s.lastSprinting = lastSprinting;
        s.speedLevel = speedLevel;
        s.slownessLevel = slownessLevel;
        s.jumpBoostLevel = jumpBoostLevel;
        return s;
    }

    public AABB box() {
        return AABB.forPlayer(x, y, z);
    }

    /**
     * Used when the engine could not simulate a tick. Jump to the position the client
     * reported, and estimate the motion it ended the tick with from how far it moved,
     * running that through the same end-of-tick friction and gravity the client applies.
     * The estimate is only exact when exactly one tick passed and nothing collided, which
     * is why the listener also skips the tick after a resync.
     *
     * @param slipperiness slipperiness of the block that was under the player at the
     *                     start of the tick (only used when {@link #onGround} was true)
     */
    public void resync(double newX, double newY, double newZ, boolean clientGround, float slipperiness) {
        float friction = onGround ? slipperiness * 0.91F : 0.91F;
        motionX = (newX - x) * (double) friction;
        motionY = ((newY - y) - 0.08D) * 0.9800000190734863D;
        motionZ = (newZ - z) * (double) friction;
        x = newX;
        y = newY;
        z = newZ;
        onGround = clientGround;
        collidedHorizontally = false;
        collidedVertically = false;
    }
}
