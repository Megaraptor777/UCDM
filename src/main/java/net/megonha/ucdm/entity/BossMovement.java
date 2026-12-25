package net.megonha.ucdm.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class BossMovement {
    private BossMovement() { }

    public static Vec3 nearbyLanding(ServerLevel level, Entity boss, Vec3 around) {
        BlockPos column = BlockPos.containing(around);
        if (!level.hasChunkAt(column) || boss.isAddedToLevel() && !level.isPositionEntityTicking(column)) return null;   // where nothing ticks he would freeze
        for (int offset = 0; offset <= 16; offset++) {
            for (int sign : new int[]{1, -1}) {
                BlockPos feet = column.offset(0, offset * sign, 0);
                Vec3 point = Vec3.atBottomCenterOf(feet);
                if (safe(level, boss, point)) return point;
            }
        }
        Vec3 surface = Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column));
        return safe(level, boss, surface) ? surface : null;
    }

    /** Where a creature that is called rises: near that point or, with no room at hand, right on it; never up on the surface, away from the fight. */
    public static Vec3 beside(ServerLevel level, Entity called, Vec3 around) {
        Vec3 spot = nearbyLanding(level, called, around);
        return spot == null || Math.abs(spot.y - around.y) > 17 ? around : spot;
    }

    public static boolean safe(ServerLevel level, Entity boss, Vec3 feet) {
        double halfWidth = boss.getBbWidth() / 2.0;
        AABB body = new AABB(feet.x - halfWidth, feet.y, feet.z - halfWidth,
                feet.x + halfWidth, feet.y + boss.getBbHeight(), feet.z + halfWidth);
        BlockPos below = BlockPos.containing(feet).below();
        return feet.y >= level.getMinBuildHeight() && feet.y + boss.getBbHeight() < level.getMaxBuildHeight()
                && level.getWorldBorder().isWithinBounds(body) && level.noCollision(boss, body)
                && level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP);
    }
}
