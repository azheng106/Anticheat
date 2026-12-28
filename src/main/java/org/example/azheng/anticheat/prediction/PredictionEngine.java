package org.example.azheng.anticheat.prediction;

import java.util.List;

/**
 * Brute-force movement prediction.
 *
 * For every input a vanilla client could have had this tick (9 key combinations, jump,
 * sprint, item use, sprint-hits), copy the player's state, run one tick of the client's
 * physics, and measure how far the result lands from the position the client reported.
 * The closest one is the best explanation of what the player did. If even the closest
 * one is off, no legal input explains the movement.
 */
public class PredictionEngine {
    /** Stop searching once a candidate is this close; nothing will beat it meaningfully. */
    private static final double EXACT = 1.0E-9;

    /**
     * Ticks where a box is closer than this to the player's sides count as touching a
     * wall. Stepping up and wall sliding are not simulated yet (episode 13), so those
     * ticks are skipped instead of guessed.
     */
    private static final double WALL_MARGIN = 0.05;

    public PredictionResult predict(PlayerState start, double actualX, double actualY, double actualZ,
                                    int attacks, CollisionWorld world) {
        AABB startBox = start.box();
        AABB actualBox = AABB.forPlayer(actualX, actualY, actualZ);

        // One world lookup per tick: every candidate reuses these boxes. One block of
        // margin covers a jump, a fall and the block under the player's feet.
        List<AABB> boxes = world.getCollisionBoxes(startBox.union(actualBox).expand(1.0, 1.0, 1.0));

        if (touchesWall(startBox, actualBox, boxes)) {
            return PredictionResult.skipped("collision", actualX, actualY, actualZ);
        }

        // The block under the middle of the player's feet sets ground friction.
        float slipperiness = MovementPhysics.DEFAULT_SLIPPERINESS;
        if (start.onGround) {
            slipperiness = world.getSlipperiness(McMath.floor(start.x),
                    McMath.floor(startBox.minY) - 1, McMath.floor(start.z));
        }

        Input bestInput = null;
        PlayerState best = null;
        double[] bestAttempt = null;
        double bestDistSq = Double.MAX_VALUE;

        for (Input in : Input.candidates(start.onGround, start.sneaking, attacks)) {
            PlayerState s = start.copy();
            double[] attempt = MovementPhysics.tick(s, in, slipperiness, boxes);

            double dx = s.x - actualX, dy = s.y - actualY, dz = s.z - actualZ;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                bestInput = in;
                best = s;
                bestAttempt = attempt;
                if (distSq < EXACT * EXACT) break;
            }
        }

        PredictionResult result = new PredictionResult(bestInput, Math.sqrt(bestDistSq), best, null,
                actualX, actualY, actualZ);

        if (best.collidedHorizontally) {
            return result.withSkipReason("collision");
        }
        if (start.sneaking && start.onGround && nearEdge(startBox, bestAttempt, boxes)) {
            // The client would have clamped the movement to stop at the edge (episode 13).
            return result.withSkipReason("sneak edge");
        }
        return result;
    }

    /**
     * Is there a block next to the player's body (above the floor) along the path from the
     * old position to the new one? The floor itself is excluded by starting just above
     * the lower of the two foot heights.
     */
    private boolean touchesWall(AABB startBox, AABB actualBox, List<AABB> boxes) {
        AABB path = startBox.union(actualBox).expand(WALL_MARGIN, 0.0, WALL_MARGIN);
        AABB body = new AABB(path.minX, path.minY + 1.0E-3, path.minZ, path.maxX, path.maxY, path.maxZ);
        for (AABB b : boxes) {
            if (b.intersects(body)) return true;
        }
        return false;
    }

    /**
     * Mirrors the condition of the sneak edge-clamp in {@code Entity.moveEntity}: the clamp
     * only kicks in when the box moved by the attempted movement and lowered by one block
     * would no longer touch anything.
     */
    private boolean nearEdge(AABB startBox, double[] attempt, List<AABB> boxes) {
        return !anyIntersect(startBox.offset(attempt[0], -1.0, 0.0), boxes)
                || !anyIntersect(startBox.offset(0.0, -1.0, attempt[2]), boxes)
                || !anyIntersect(startBox.offset(attempt[0], -1.0, attempt[2]), boxes);
    }

    private boolean anyIntersect(AABB box, List<AABB> boxes) {
        for (AABB b : boxes) {
            if (b.intersects(box)) return true;
        }
        return false;
    }
}
