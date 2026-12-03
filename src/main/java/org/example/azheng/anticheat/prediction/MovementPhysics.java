package org.example.azheng.anticheat.prediction;

import java.util.ArrayList;
import java.util.List;

/**
 * The 1.8 client's movement code, ported line by line from
 * {@code EntityLivingBase.onLivingUpdate}, {@code moveEntityWithHeading}, {@code moveFlying},
 * {@code jump} and {@code Entity.moveEntity}.
 *
 * Floats stay floats and doubles stay doubles, because the client mixes them and the
 * rounding is part of the result. Changing a 0.98F to 0.98 is enough to make a legit
 * player drift away from the prediction.
 *
 * Not ported yet (the engine skips ticks where these could matter): stepping up blocks,
 * the sneak edge-clamp, ladders, water and lava, cobwebs, soul sand and slime bounces.
 */
public final class MovementPhysics {
    // Attribute values exactly as the client stores them (floats widened to double).
    public static final double BASE_MOVE_SPEED   = 0.10000000149011612D;
    public static final double SPRINT_MODIFIER   = 0.30000001192092896D;
    public static final double SPEED_MODIFIER    = 0.20000000298023224D;  // per level
    public static final double SLOWNESS_MODIFIER = -0.15000000596046448D; // per level
    public static final float  SPEED_IN_AIR      = 0.02F;
    public static final float  JUMP_MOTION       = 0.42F;
    public static final float  DEFAULT_SLIPPERINESS = 0.6F;

    private MovementPhysics() {}

    /**
     * Simulates one full client tick from {@code s} with {@code in}, mutating {@code s}.
     *
     * @param slipperiness slipperiness of the block under the player at the start of the tick
     * @param boxes        collision boxes around the player, fetched once per tick by the engine
     * @return the movement passed into moveEntity, before collisions clipped it
     */
    public static double[] tick(PlayerState s, Input in, float slipperiness, List<AABB> boxes) {
        // A sprint-hit happens before the tick's movement (the click is handled first).
        for (int i = 0; i < in.hitSlowdowns; i++) {
            s.motionX *= 0.6D;
            s.motionZ *= 0.6D;
        }

        // EntityLivingBase.onLivingUpdate: tiny motion is snapped to zero (0.005 in 1.8).
        if (Math.abs(s.motionX) < 0.005D) s.motionX = 0.0D;
        if (Math.abs(s.motionY) < 0.005D) s.motionY = 0.0D;
        if (Math.abs(s.motionZ) < 0.005D) s.motionZ = 0.0D;

        if (in.jump && s.onGround) {
            jump(s, in.sprint);
        }

        // MovementInputFromOptions: sneaking scales input by 0.3 (computed in double).
        float strafe = in.strafe;
        float forward = in.forward;
        if (s.sneaking) {
            strafe = (float) ((double) strafe * 0.3D);
            forward = (float) ((double) forward * 0.3D);
        }
        // EntityPlayerSP: using an item scales input by 0.2 (computed in float).
        if (in.useItem) {
            strafe *= 0.2F;
            forward *= 0.2F;
        }
        strafe *= 0.98F;
        forward *= 0.98F;

        return moveEntityWithHeading(s, strafe, forward, in.sprint, slipperiness, boxes);
    }

    /** {@code EntityLivingBase.jump}: 0.42 up, plus a 0.2 boost in the facing direction when sprinting. */
    public static void jump(PlayerState s, boolean sprint) {
        s.motionY = JUMP_MOTION;
        if (s.jumpBoostLevel > 0) {
            s.motionY += (double) ((float) s.jumpBoostLevel * 0.1F);
        }
        if (sprint) {
            float f = s.yaw * 0.017453292F;
            s.motionX -= (double) (McMath.sin(f) * 0.2F);
            s.motionZ += (double) (McMath.cos(f) * 0.2F);
        }
    }

    /** {@code EntityLivingBase.moveEntityWithHeading} for walking (not swimming or flying). */
    private static double[] moveEntityWithHeading(PlayerState s, float strafe, float forward, boolean sprint,
                                                  float slipperiness, List<AABB> boxes) {
        float friction = 0.91F;
        if (s.onGround) {
            friction = slipperiness * 0.91F;
        }
        // Ground acceleration is scaled so that faster friction loss is made up for:
        // on normal blocks 0.16277136 / 0.546^3 = 1.0, on ice it is much smaller.
        float accelScale = 0.16277136F / (friction * friction * friction);
        // Ground speed reads the sprint attribute live (this tick's sprint). Air acceleration
        // is a field the client only updates after moving, so it still has last tick's sprint.
        float accel = s.onGround ? aiMoveSpeed(s, sprint) * accelScale : jumpMovementFactor(s.lastSprinting);

        moveFlying(s, strafe, forward, accel);

        double[] attempted = {s.motionX, s.motionY, s.motionZ};
        moveEntity(s, s.motionX, s.motionY, s.motionZ, boxes);

        s.motionY -= 0.08D;
        s.motionY *= 0.9800000190734863D; // 0.98F widened to double
        s.motionX *= (double) friction;
        s.motionZ *= (double) friction;

        // EntityPlayer.onLivingUpdate: jumpMovementFactor is set from isSprinting() here,
        // after the move, so it applies to the next tick.
        s.lastSprinting = sprint;
        return attempted;
    }

    /** {@code Entity.moveFlying}: turns the input into acceleration along the player's yaw. */
    public static void moveFlying(PlayerState s, float strafe, float forward, float friction) {
        float f = strafe * strafe + forward * forward;
        if (f >= 1.0E-4F) {
            f = McMath.sqrt(f);
            if (f < 1.0F) f = 1.0F;
            f = friction / f;
            strafe = strafe * f;
            forward = forward * f;
            float sin = McMath.sin(s.yaw * (float) Math.PI / 180.0F);
            float cos = McMath.cos(s.yaw * (float) Math.PI / 180.0F);
            s.motionX += (double) (strafe * cos - forward * sin);
            s.motionZ += (double) (forward * cos + strafe * sin);
        }
    }

    /**
     * Movement speed attribute: base 0.1, multiplied by (1 + amount) for each active modifier
     * (sprint +30%, Speed +20% per level, Slowness -15% per level), then cast to float.
     */
    public static float aiMoveSpeed(PlayerState s, boolean sprint) {
        double value = BASE_MOVE_SPEED;
        if (s.speedLevel > 0) value *= 1.0D + SPEED_MODIFIER * s.speedLevel;
        if (s.slownessLevel > 0) value *= 1.0D + SLOWNESS_MODIFIER * s.slownessLevel;
        if (sprint) value *= 1.0D + SPRINT_MODIFIER;
        return (float) Math.max(0.0D, value);
    }

    /** {@code EntityPlayer.onLivingUpdate}: air acceleration is 0.02, 30% more when sprinting. */
    public static float jumpMovementFactor(boolean sprint) {
        float f = SPEED_IN_AIR;
        if (sprint) f = (float) ((double) f + (double) SPEED_IN_AIR * 0.3D);
        return f;
    }

    /**
     * {@code Entity.moveEntity} without step-up and without the sneak edge-clamp: clip the
     * movement against every box, Y first, then X, then Z, and zero the motion on any
     * axis that hit something.
     */
    public static void moveEntity(PlayerState s, double x, double y, double z, List<AABB> boxes) {
        double origX = x, origY = y, origZ = z;
        AABB bb = s.box();

        List<AABB> hits = new ArrayList<>();
        AABB swept = bb.addCoord(x, y, z);
        for (AABB b : boxes) {
            if (b.intersects(swept)) hits.add(b);
        }

        for (AABB b : hits) y = b.calculateYOffset(bb, y);
        bb = bb.offset(0.0D, y, 0.0D);
        for (AABB b : hits) x = b.calculateXOffset(bb, x);
        bb = bb.offset(x, 0.0D, 0.0D);
        for (AABB b : hits) z = b.calculateZOffset(bb, z);
        bb = bb.offset(0.0D, 0.0D, z);

        // Entity.resetPositionToBB
        s.x = (bb.minX + bb.maxX) / 2.0D;
        s.y = bb.minY;
        s.z = (bb.minZ + bb.maxZ) / 2.0D;

        s.collidedHorizontally = origX != x || origZ != z;
        s.collidedVertically = origY != y;
        s.onGround = s.collidedVertically && origY < 0.0D;

        if (origX != x) s.motionX = 0.0D;
        if (origZ != z) s.motionZ = 0.0D;
        if (origY != y) s.motionY = 0.0D; // Block.onLanded (slime would bounce instead)
    }
}
