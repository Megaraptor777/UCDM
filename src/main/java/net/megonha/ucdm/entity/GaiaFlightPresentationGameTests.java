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
        for (int x = 40; x <= 48; x++) for (int z = 28; z <= 36; z++) helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(20, 14, 32)); gaia.setNoAi(true);
        var grounded = helper.spawn(UCDM.GAIA.get(), new BlockPos(44, 2, 32)); grounded.setNoAi(true);
        Vec3 start = gaia.position();
        helper.runAtTickTime(5, () -> helper.assertTrue(gaia.stance().equals("pairar"), "In the air she must be hovering from the start: " + gaia.stance()));
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(gaia.position().distanceToSqr(start) < 0.0001 && gaia.stance().equals("pairar") && gaia.standing(1) == 0, "Stationary Gaia must continue flapping her wings: " + gaia.stance());
            helper.assertTrue(grounded.stance().equals("parada") && grounded.standing(1) == 1, "With a floor under her and nothing to do, she must stand on her paws: " + grounded.stance());
            helper.succeed();
        });
    }

    /** The jaws bite and the claws swipe on the tick the model reaches the prey, not when the attack starts. */
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "gaia_melee")
    public static void meleeWoundsWhenTheBlowLands(GameTestHelper helper) {
        meadow(helper);
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32));
        var prey = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(38, 2, 32)); prey.setNoAi(true); prey.setNoGravity(true);
        prey.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000); prey.setHealth(1000);
        gaia.hurt(gaia.damageSources().mobAttack(prey), 10);
        int[] ticks = {-1, -1};   // when the first blow started, and when it hurt
        helper.onEachTick(() -> {
            if (ticks[0] < 0 && gaia.animation() != null && gaia.animation().contains("ataque_")) ticks[0] = gaia.tickCount;
            if (ticks[1] < 0 && prey.getHealth() < 1000) ticks[1] = gaia.tickCount;
        });
        helper.runAtTickTime(24, () -> {
            int delay = ticks[1] - ticks[0];
            helper.assertTrue(ticks[0] >= 0 && ticks[1] >= 0 && delay >= 7 && delay <= 9, "The blow must wound 8 or 9 ticks into its animation: started " + ticks[0] + ", hurt " + ticks[1]);
            helper.assertTrue(prey.getHealth() == 500, "A single blow, for its 500 damage: " + prey.getHealth());
            helper.succeed();
        });
    }

    /** Blow after blow, she must still find the moment for her abilities, and never start one in the middle of a blow. */
    @GameTest(template = "leap_arena", timeoutTicks = 900, batch = "gaia_melee_abilities")
    public static void meleeLeavesRoomForAbilities(GameTestHelper helper) {
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32));
        var prey = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(38, 2, 32)); prey.setNoAi(true); prey.setNoGravity(true);
        prey.setInvulnerable(true); gaia.hurt(gaia.damageSources().mobAttack(prey), 10);
        String[] last = {null}; int[] seen = {0, 0};
        helper.onEachTick(() -> {
            String now = gaia.animation();
            if (now != null && !now.equals(last[0])) seen[now.contains("ataque_") ? 0 : 1]++;
            last[0] = now;
        });
        helper.succeedWhen(() -> helper.assertTrue(seen[0] >= 3 && seen[1] >= 2, "Side by side with her prey she must alternate blows and abilities: " + seen[0] + " and " + seen[1]));
    }

    private static net.minecraft.world.entity.animal.Cow prey(GameTestHelper helper, MaterNaturaGaiaEntity gaia, BlockPos at) {
        var prey = helper.spawnWithNoFreeWill(EntityType.COW, at); prey.setNoAi(true); prey.setNoGravity(true); prey.setInvulnerable(true);
        gaia.hurt(gaia.damageSources().mobAttack(prey), 10);
        return prey;
    }
    private static void meadow(GameTestHelper helper) {
        for (int x = 6; x <= 58; x++) for (int z = 18; z <= 46; z++) helper.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
    }

    /** To prey close by and on the same ground she goes on foot, up a step in her way, and never leaves the ground. */
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "gaia_walks")
    public static void walksToPreyOnTheGround(GameTestHelper helper) {
        meadow(helper);
        for (int x = 24; x <= 58; x++) for (int z = 18; z <= 46; z++) helper.setBlock(new BlockPos(x, 2, z), net.minecraft.world.level.block.Blocks.STONE);   // a step up
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(16, 2, 32)); prey(helper, gaia, new BlockPos(38, 3, 32));
        Vec3 start = gaia.position(); boolean[] walked = {false}; double[] top = {0};
        helper.onEachTick(() -> { walked[0] |= gaia.stance().equals("andar") && gaia.animation() == null; top[0] = Math.max(top[0], gaia.getY() - start.y); });
        helper.runAtTickTime(58, () -> {
            helper.assertTrue(walked[0] && gaia.isGrounded(), "She must be walking: " + gaia.stance() + ", " + gaia.isGrounded());
            helper.assertTrue(gaia.getX() > start.x + 7, "And getting there: " + (gaia.getX() - start.x));
            helper.assertTrue(top[0] < 1.6 && gaia.getY() > start.y + 0.9, "On the ground, up the step and no higher: " + top[0]);
            helper.succeed();
        });
    }

    /** Prey up high, out of reach of her jaws, is worth opening the wings for: she leaps off the ground and flies up to it. */
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "gaia_takes_off")
    public static void takesOffForPreyUpHigh(GameTestHelper helper) {
        meadow(helper);
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(20, 2, 32)); prey(helper, gaia, new BlockPos(36, 26, 32));
        double start = gaia.getY(); boolean[] seen = {false, false};
        helper.onEachTick(() -> { seen[0] |= gaia.isGrounded(); seen[1] |= "decolagem".equals(gaia.animation()); });
        helper.succeedWhen(() -> helper.assertTrue(seen[0] && seen[1] && !gaia.isGrounded() && gaia.getY() > start + 8, "From the ground, through her take-off, into the air: " + seen[0] + ", " + seen[1] + ", " + (gaia.getY() - start)));
    }

    /** In the air with her prey down there on the ground, she lands beside it and goes on on foot. */
    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "gaia_lands")
    public static void landsNearPreyOnTheGround(GameTestHelper helper) {
        meadow(helper);
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(20, 20, 32)); prey(helper, gaia, new BlockPos(31, 2, 32));
        double floor = helper.absolutePos(new BlockPos(20, 2, 32)).getY(); boolean[] landed = {false};
        helper.onEachTick(() -> {
            landed[0] |= "pouso".equals(gaia.animation());
            helper.assertTrue(gaia.animation() == null || !gaia.animation().startsWith("ataque_"), "She lands before she strikes, not hanging in the air over her prey");
        });
        helper.succeedWhen(() -> helper.assertTrue(landed[0] && gaia.isGrounded() && gaia.animation() == null && Math.abs(gaia.getY() - floor) < 0.1, "She must land on her paws: " + landed[0] + ", " + (gaia.getY() - floor)));
    }

    /** Only the dragon can be hit, head to tail; not the empty air of the box that keeps her out of walls. */
    @GameTest(template = "leap_arena", timeoutTicks = 30, batch = "gaia_hitboxes")
    public static void hitboxesFollowTheBody(GameTestHelper helper) {
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 10, 32)); gaia.setNoAi(true); gaia.setYRot(0); gaia.setYBodyRot(0); gaia.setYHeadRot(0);
        helper.runAtTickTime(15, () -> {
            var parts = gaia.getParts();
            helper.assertTrue(!gaia.isPickable() && parts.length == GaiaPaths.PARTS.length, "The hitboxes must be her body parts");
            Vec3 head = parts[0].position().subtract(gaia.position()), tail = parts[parts.length - 1].position().subtract(gaia.position());
            helper.assertTrue(head.z > 4 && head.y > 8 && tail.z < -8, "Turned south, her head is ahead and up and her tail behind: head " + head + ", tail " + tail);
            helper.assertTrue(parts[0].getBoundingBox().inflate(1.2).contains(gaia.getHeadEmitterPosition(1)), "The jaws must be at the head's hitbox: " + gaia.getHeadEmitterPosition(1) + " in " + parts[0].getBoundingBox());
            float before = gaia.getHealth();
            parts[7].hurt(gaia.damageSources().magic(), 10);
            helper.assertTrue(gaia.getHealth() == before - 10, "Hitting the tail must hurt her");
            helper.succeed();
        });
    }
}
