package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.SolarBeamPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import io.netty.buffer.Unpooled;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SolarBeamSyncGameTests {
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void beamPacketPreservesCasterTargetAndPreciseCoordinates(GameTestHelper helper) {
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(5, 2, 5)); gaia.setNoAi(true);
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(8, 2, 5));
        var expected = new SolarBeamPayload(gaia.getId(), target.getId(),
                new Vec3(-12500000.125, 83.0625, 13456789.375), new Vec3(-12499982.5, 65.625, 13456770.75));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            SolarBeamPayload.STREAM_CODEC.encode(buffer, expected);
            var decoded = SolarBeamPayload.STREAM_CODEC.decode(buffer);
            helper.assertTrue(expected.equals(decoded), "Beam synchronization must preserve caster, target and sub-block precision");
            helper.assertTrue(decoded.entityId() != decoded.targetId(), "The target must not be confused with Gaia");
        } finally { buffer.release(); }
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "solar_live_endpoint")
    public static void liveEndpointFollowsEyesAndStopsAtObstaclesWithoutDegenerateWidth(GameTestHelper helper) {
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(52, 2, 32)); target.setNoAi(true); target.setNoGravity(true);
        Vec3 start = helper.absoluteVec(new Vec3(32.5, 10, 32.5));
        Vec3 oldEyes = target.getEyePosition(1);
        target.setOldPosAndRot(); target.setPos(target.position().add(4, 0, 0));
        Vec3 currentEyes = target.getEyePosition(0.5F);
        Vec3 endpoint = SolarBeamGeometry.visualEnd(helper.getLevel(), start, currentEyes);
        helper.assertTrue(endpoint.distanceToSqr(currentEyes) < 0.000001 && endpoint.distanceToSqr(oldEyes) > 1,
                "The visible laser must follow interpolated target eyes instead of a stale packet position");
        BlockPos obstacle = BlockPos.containing(start.lerp(currentEyes, 0.5));
        helper.setBlock(obstacle.subtract(helper.absolutePos(BlockPos.ZERO)), Blocks.BEDROCK);
        Vec3 stopped = SolarBeamGeometry.visualEnd(helper.getLevel(), start, currentEyes);
        helper.assertTrue(stopped.distanceTo(start) < currentEyes.distanceTo(start) - 1, "Live aiming must still stop at bedrock");
        helper.assertTrue(Math.abs(SolarBeamGeometry.limitEnd(start, start.add(200, 0, 0)).distanceTo(start) - 64) < 0.000001,
                "Following the target must not extend the beam past 64 blocks");
        for (Vec3 direction : new Vec3[]{new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 1, 0),
                new Vec3(0, -1, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1), new Vec3(1, 1, 1).normalize()}) {
            Vec3 width = SolarBeamGeometry.widthAxis(direction);
            helper.assertTrue(Math.abs(width.length() - 1) < 0.000001 && Math.abs(width.dot(direction)) < 0.000001,
                    "Beam width must remain perpendicular for every viewing direction");
        }
        helper.succeed();
    }
}
