package org.example.azheng.anticheat.prediction;

/**
 * Axis-aligned bounding box. A port of 1.8 {@code AxisAlignedBB}: the same strict
 * comparisons and the same offset math, so collisions resolve to the same doubles
 * the client gets.
 */
public final class AABB {
    /** A player is 0.6F wide and 1.8F tall. The client builds its box from these floats. */
    public static final double PLAYER_HALF_WIDTH = 0.6F / 2.0F;
    public static final double PLAYER_HEIGHT = 1.8F;

    public final double minX, minY, minZ, maxX, maxY, maxZ;

    public AABB(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        this.minX = Math.min(minX, maxX);
        this.minY = Math.min(minY, maxY);
        this.minZ = Math.min(minZ, maxZ);
        this.maxX = Math.max(minX, maxX);
        this.maxY = Math.max(minY, maxY);
        this.maxZ = Math.max(minZ, maxZ);
    }

    /** The box of a player standing at (x, y, z), as {@code Entity.setPosition} builds it. */
    public static AABB forPlayer(double x, double y, double z) {
        return new AABB(x - PLAYER_HALF_WIDTH, y, z - PLAYER_HALF_WIDTH,
                x + PLAYER_HALF_WIDTH, y + PLAYER_HEIGHT, z + PLAYER_HALF_WIDTH);
    }

    public AABB offset(double x, double y, double z) {
        return new AABB(minX + x, minY + y, minZ + z, maxX + x, maxY + y, maxZ + z);
    }

    /** Grows the box on both sides of each axis. */
    public AABB expand(double x, double y, double z) {
        return new AABB(minX - x, minY - y, minZ - z, maxX + x, maxY + y, maxZ + z);
    }

    /** Stretches the box in the direction of a movement (vanilla {@code addCoord}). */
    public AABB addCoord(double x, double y, double z) {
        double nMinX = minX, nMinY = minY, nMinZ = minZ, nMaxX = maxX, nMaxY = maxY, nMaxZ = maxZ;
        if (x < 0) nMinX += x; else if (x > 0) nMaxX += x;
        if (y < 0) nMinY += y; else if (y > 0) nMaxY += y;
        if (z < 0) nMinZ += z; else if (z > 0) nMaxZ += z;
        return new AABB(nMinX, nMinY, nMinZ, nMaxX, nMaxY, nMaxZ);
    }

    public AABB union(AABB o) {
        return new AABB(Math.min(minX, o.minX), Math.min(minY, o.minY), Math.min(minZ, o.minZ),
                Math.max(maxX, o.maxX), Math.max(maxY, o.maxY), Math.max(maxZ, o.maxZ));
    }

    /** Strict overlap: boxes that only touch do not intersect, same as vanilla. */
    public boolean intersects(AABB o) {
        return o.maxX > minX && o.minX < maxX
                && o.maxY > minY && o.minY < maxY
                && o.maxZ > minZ && o.minZ < maxZ;
    }

    // The three methods below are called on the OBSTACLE with the moving entity's box as
    // the argument, exactly like Entity.moveEntity does. They shrink the movement so the
    // entity stops at the obstacle's face.

    public double calculateXOffset(AABB entity, double offsetX) {
        if (entity.maxY > minY && entity.minY < maxY && entity.maxZ > minZ && entity.minZ < maxZ) {
            if (offsetX > 0 && entity.maxX <= minX) {
                double d = minX - entity.maxX;
                if (d < offsetX) offsetX = d;
            } else if (offsetX < 0 && entity.minX >= maxX) {
                double d = maxX - entity.minX;
                if (d > offsetX) offsetX = d;
            }
        }
        return offsetX;
    }

    public double calculateYOffset(AABB entity, double offsetY) {
        if (entity.maxX > minX && entity.minX < maxX && entity.maxZ > minZ && entity.minZ < maxZ) {
            if (offsetY > 0 && entity.maxY <= minY) {
                double d = minY - entity.maxY;
                if (d < offsetY) offsetY = d;
            } else if (offsetY < 0 && entity.minY >= maxY) {
                double d = maxY - entity.minY;
                if (d > offsetY) offsetY = d;
            }
        }
        return offsetY;
    }

    public double calculateZOffset(AABB entity, double offsetZ) {
        if (entity.maxX > minX && entity.minX < maxX && entity.maxY > minY && entity.minY < maxY) {
            if (offsetZ > 0 && entity.maxZ <= minZ) {
                double d = minZ - entity.maxZ;
                if (d < offsetZ) offsetZ = d;
            } else if (offsetZ < 0 && entity.minZ >= maxZ) {
                double d = maxZ - entity.minZ;
                if (d > offsetZ) offsetZ = d;
            }
        }
        return offsetZ;
    }

    @Override
    public String toString() {
        return String.format("AABB[%.3f,%.3f,%.3f -> %.3f,%.3f,%.3f]", minX, minY, minZ, maxX, maxY, maxZ);
    }
}
