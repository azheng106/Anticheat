package org.example.azheng.anticheat.prediction;

import java.util.List;

/**
 * The engine's view of the world. Keeping it an interface keeps the engine free of
 * Bukkit, so it can later run in unit tests against a fake world.
 */
public interface CollisionWorld {
    /** Collision boxes of every block whose box strictly intersects {@code region}. */
    List<AABB> getCollisionBoxes(AABB region);

    /** Block slipperiness: 0.6 for normal blocks, 0.98 for ice and packed ice, 0.8 for slime. */
    float getSlipperiness(int x, int y, int z);
}
