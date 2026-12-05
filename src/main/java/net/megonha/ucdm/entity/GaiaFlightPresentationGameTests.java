package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class GaiaFlightPresentationGameTests {
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "gaia_flight_facing")
    public static void fastFlightFacesMovementInEveryCardinalDirection(GameTestHelper helper) {
        for (BlockPos destination : new BlockPos[]{new BlockPos(52, 2, 32), new BlockPos(12, 2, 32), new BlockPos(32, 2, 52), new BlockPos(32, 2, 12)}) {
            var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32)); gaia.setNoAi(true);
            var target = helper.spawnWithNoFreeWill(EntityType.COW, destination); target.setNoAi(true); target.setNoGravity(true);
            Vec3 start = gaia.position();
            gaia.setYRot(180); gaia.setYBodyRot(180); gaia.setYHeadRot(180);
            gaia.flyToward(helper.getLevel(), target, 3.2);
            Vec3 movement = gaia.position().subtract(start).multiply(1, 0, 1).normalize();
            Vec3 facing = gaia.getLookAngle().multiply(1, 0, 1).normalize();
            helper.assertTrue(facing.dot(movement) > 0.999, "Supersonic flight must face forward rather than backwards");
            helper.assertTrue(Math.abs(Mth.wrapDegrees(gaia.yBodyRot - gaia.getYRot())) < 0.001
                    && Math.abs(Mth.wrapDegrees(gaia.getYHeadRot() - gaia.getYRot())) < 0.001, "Body, head and synchronized yaw must agree");
            Vec3 emitter = gaia.getHeadEmitterPosition(1);
            helper.assertTrue(emitter.y > gaia.getY() + 7 && emitter.y < gaia.getY() + 13, "Beam emitter must lie at the animated head height");
            gaia.discard(); target.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "gaia_hover_animation")
    public static void hoveringKeepsTheFlightAnimationRunning(GameTestHelper helper) {
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32)); gaia.setNoAi(true);
        Vec3 start = gaia.position();
        helper.runAtTickTime(5, () -> helper.assertTrue(gaia.flyAnimation.isStarted(), "Flight animation must start while hovering"));
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(gaia.position().distanceToSqr(start) < 0.0001 && gaia.flyAnimation.isStarted(), "Stationary Gaia must continue flapping her wings");
            helper.assertTrue(!gaia.idleAnimation.isStarted(), "Idle pose must not replace the airborne flight pose");
            helper.succeed();
        });
    }
}
