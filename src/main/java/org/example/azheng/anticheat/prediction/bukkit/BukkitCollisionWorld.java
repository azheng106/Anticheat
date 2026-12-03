package org.example.azheng.anticheat.prediction.bukkit;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.example.azheng.anticheat.prediction.AABB;
import org.example.azheng.anticheat.prediction.CollisionWorld;
import org.example.azheng.anticheat.utils.ReflectionUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Reads collision boxes from the server's world through NMS, so stairs, slabs, fences and
 * every other odd shape come out exactly as the game defines them.
 *
 * This runs on the netty thread while the main thread may be changing blocks, so a read
 * can be one tick stale. Good enough for now; a packet-built copy of the world, which also
 * matches what the client sees, is a later episode.
 */
public class BukkitCollisionWorld implements CollisionWorld {
    private final Player player;
    private final World world;

    public BukkitCollisionWorld(Player player) {
        this.player = player;
        this.world = player.getWorld();
    }

    @Override
    public List<AABB> getCollisionBoxes(AABB region) {
        Object nmsRegion = ReflectionUtils.newBoundingBox(region.minX, region.minY, region.minZ,
                region.maxX, region.maxY, region.maxZ);
        Collection<?> nmsBoxes = ReflectionUtils.getCollidingBlocks(player, nmsRegion);

        List<AABB> out = new ArrayList<>();
        if (nmsBoxes == null) return out;
        for (Object nmsBox : nmsBoxes) {
            double[] b = ReflectionUtils.readBoundingBox(nmsBox);
            out.add(new AABB(b[0], b[1], b[2], b[3], b[4], b[5]));
        }
        return out;
    }

    @Override
    public float getSlipperiness(int x, int y, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return 0.6F;
        Material type = world.getBlockAt(x, y, z).getType();
        switch (type) {
            case ICE:
            case PACKED_ICE:
                return 0.98F;
            case SLIME_BLOCK:
                return 0.8F;
            default:
                return 0.6F;
        }
    }
}
