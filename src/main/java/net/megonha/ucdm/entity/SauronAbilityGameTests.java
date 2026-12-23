package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SauronAbilityGameTests {
    private static Pig target(GameTestHelper helper) {
        Pig pig = helper.spawn(EntityType.PIG, new BlockPos(8, 2, 5));
        pig.setNoAi(true);
        pig.setNoGravity(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        pig.setHealth(1000);
        return pig;
    }

    private static MadeInSauronEntity boss(GameTestHelper helper, Pig target) {
        MadeInSauronEntity boss = helper.spawn(UCDM.SAURON.get(), new BlockPos(5, 2, 5));
        boss.setNoAi(true);
        boss.setNoGravity(true);
        boss.setTarget(target);
        return boss;
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void thunderDamagesTargetButNotBoss(GameTestHelper helper) {
        Pig target = target(helper);
        MadeInSauronEntity boss = boss(helper, target);
        boss.begin(6, 300);
        helper.runAtTickTime(36, () -> helper.assertTrue(target.getHealth() == 1000, "The storm only strikes when its head comes down"));
        helper.runAtTickTime(44, () -> {
            helper.assertTrue(target.getHealth() == 900, "Thunder must deal exactly 100 damage");
            helper.assertTrue(boss.getHealth() == 4000, "Thunder must not damage its caster");
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 130, batch = "quake")
    public static void quakeBreaksShelterAndPreservesBedrock(GameTestHelper helper) {
        Pig target = target(helper);
        MadeInSauronEntity boss = boss(helper, target);
        boss.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 32))));
        target.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(47, 2, 32))));
        BlockPos shelter = new BlockPos(47, 4, 32);
        BlockPos bedrock = new BlockPos(47, 4, 33);
        BlockPos outside = new BlockPos(49, 4, 32);
        helper.setBlock(shelter, Blocks.OBSIDIAN);
        helper.setBlock(bedrock, Blocks.BEDROCK);
        helper.setBlock(outside, Blocks.OBSIDIAN);
        boss.begin(3, 300);
        helper.runAtTickTime(40, () -> helper.assertTrue(target.getHealth() == 1000, "The quake waits for both front paws"));
        helper.runAtTickTime(50, () -> boss.setTarget(null));
        helper.runAtTickTime(100, () -> {
            helper.assertBlockNotPresent(Blocks.OBSIDIAN, shelter);
            helper.assertBlockPresent(Blocks.BEDROCK, bedrock);
            helper.assertBlockPresent(Blocks.OBSIDIAN, outside);
            helper.assertTrue(target.getHealth() == 800, "Quake must deal 200 area damage: health=" + target.getHealth() + ", boss=" + boss.position() + ", target=" + target.position());
            helper.assertTrue(boss.getHealth() == 4000, "Quake must not damage its caster");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "leap")
    public static void devastatingLeapReachesTargetAndLevelsTerrain(GameTestHelper helper) {
        for (int x = 10; x <= 58; x++) for (int z = 24; z <= 40; z++)
            helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
        Pig target = target(helper);
        MadeInSauronEntity boss = boss(helper, target);
        boss.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(12, 2, 32))));
        target.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(44, 2, 32))));
        boss.setNoGravity(false);
        BlockPos shelter = new BlockPos(54, 4, 32);
        BlockPos bedrock = new BlockPos(54, 4, 33);
        BlockPos outside = new BlockPos(58, 4, 32);
        helper.setBlock(shelter, Blocks.OBSIDIAN);
        helper.setBlock(bedrock, Blocks.BEDROCK);
        helper.setBlock(outside, Blocks.OBSIDIAN);
        double initialY = boss.getY();
        double initialX = boss.getX();
        boss.begin(8, 200);
        helper.runAtTickTime(50, () -> {
            helper.assertTrue(boss.getY() > initialY + 25, "Leap must rise high above the terrain: initialY=" + initialY + ", position=" + boss.position() + ", velocity=" + boss.getDeltaMovement() + ", grounded=" + boss.onGround() + ", collision=" + boss.horizontalCollision);
            helper.assertTrue(boss.getX() > initialX + 12, "Leap must travel horizontally toward the target");
            helper.assertTrue(target.getHealth() == 1000, "Leap must not deal damage before impact");
        });
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(Math.abs(boss.getX() - target.getX()) < 4, "Leap must reach the target's position");
            helper.assertTrue(target.getHealth() == 500, "Leap impact must deal exactly 500 damage");
            helper.assertTrue(boss.getHealth() == 4000, "Leap impact must not damage its caster");
            helper.assertTrue(!boss.isNoGravity(), "Leap must restore normal gravity after impact");
            helper.assertBlockNotPresent(Blocks.OBSIDIAN, shelter);
            helper.assertBlockPresent(Blocks.BEDROCK, bedrock);
            helper.assertBlockPresent(Blocks.OBSIDIAN, outside);
            helper.assertTrue(boss.isCasting(), "It braces and roars before moving on");
        });
        helper.runAtTickTime(135, () -> {
            helper.assertTrue(!boss.isCasting(), "And then the leap is over");
            helper.succeed();
        });
    }

    /** Where a pig goes, how it is hit and when: each attack wounds on the tick its animation touches, and only what it reaches. */
    private static void attack(GameTestHelper helper, int kind, BlockPos prey, BlockPos spared) {
        Pig hit = target(helper), safe = target(helper);
        MadeInSauronEntity boss = boss(helper, null);
        boss.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 32))));
        boss.setYRot(0); boss.yBodyRot = 0;   // facing +z: its right is -x
        hit.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(prey)));
        safe.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(spared)));
        boss.startAttack(kind, hit);
        int beat = MadeInSauronEntity.ATTACK_HIT[kind];
        float[] before = new float[1];
        helper.runAfterDelay(beat - 4, () -> before[0] = hit.getHealth());
        helper.runAfterDelay(beat + 6, () -> {
            helper.assertTrue(before[0] == 1000, "Attack " + kind + " must not wound before the animation touches");
            helper.assertTrue(hit.getHealth() == 700, "Attack " + kind + " must deal 300 on contact, left " + hit.getHealth());
            helper.assertTrue(safe.getHealth() == 1000, "Attack " + kind + " must spare what it does not reach");
        });
        helper.runAfterDelay(45, () -> { helper.assertTrue(boss.attack() == 0, "The attack ends with its animation"); helper.succeed(); });
    }
    @GameTest(template = "large", timeoutTicks = 60, batch = "sauron_bite")
    public static void theBiteReachesTheJawsOnly(GameTestHelper helper) { attack(helper, MadeInSauronEntity.BITE, new BlockPos(32, 2, 37), new BlockPos(32, 2, 26)); }
    @GameTest(template = "large", timeoutTicks = 60, batch = "sauron_horns")
    public static void theHornsRunThroughWhatIsAhead(GameTestHelper helper) { attack(helper, MadeInSauronEntity.HORNS, new BlockPos(32, 2, 38), new BlockPos(38, 2, 32)); }
    @GameTest(template = "large", timeoutTicks = 60, batch = "sauron_claw")
    public static void theClawComesFromTheSideOfItsPrey(GameTestHelper helper) { attack(helper, MadeInSauronEntity.CLAW, new BlockPos(34, 2, 34), new BlockPos(28, 2, 32)); }
    @GameTest(template = "large", timeoutTicks = 60, batch = "sauron_tail")
    public static void theTailSweepsBehindIt(GameTestHelper helper) { attack(helper, MadeInSauronEntity.TAIL, new BlockPos(33, 2, 25), new BlockPos(32, 2, 38)); }
    @GameTest(template = "large", timeoutTicks = 60, batch = "sauron_stomp")
    public static void theStompShakesTheGroundUnderItsPaws(GameTestHelper helper) { attack(helper, MadeInSauronEntity.STOMP, new BlockPos(35, 2, 35), new BlockPos(32, 2, 24)); }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "sauron_dash")
    public static void theDashClosesTheGapAndRamsItsPrey(GameTestHelper helper) {
        for (int x = 26; x <= 38; x++) for (int z = 8; z <= 56; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
        Pig target = target(helper);
        MadeInSauronEntity boss = boss(helper, target);
        boss.setNoAi(false); boss.setNoGravity(false);
        boss.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 14))));
        target.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 30))));
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", target.getUUID());
        boss.setYRot(0); boss.yBodyRot = 0;
        double from = boss.getZ();
        helper.runAfterDelay(3, () -> { boss.setTarget(target); boss.begin(9, 160); });
        helper.runAfterDelay(7, () -> helper.assertTrue(Math.abs(boss.getZ() - from) < 3 && target.getHealth() == 1000, "It crouches first"));
        helper.runAfterDelay(18, () -> {
            helper.assertTrue(boss.getZ() - from > 9, "Then it springs across the gap, got " + (boss.getZ() - from));
            helper.assertTrue(target.getHealth() <= 700, "And rams its prey, left " + target.getHealth());
            helper.succeed();
        });
    }

    /** With its mind on: prey at its side. It must bring the tail round to it, and not be dragged about by its own look. */
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "sauron_tail_side")
    public static void theTailFindsPreyAtItsSide(GameTestHelper helper) {
        for (int x = 20; x <= 44; x++) for (int z = 20; z <= 44; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
        Pig target = target(helper);
        MadeInSauronEntity boss = boss(helper, target);
        boss.setNoAi(false); boss.setNoGravity(false);
        boss.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 32))));
        target.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(38, 2, 32))));
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", target.getUUID());
        boss.setYRot(0); boss.yBodyRot = 0; boss.setYHeadRot(0);
        helper.runAfterDelay(2, () -> { boss.setTarget(target); boss.startAttack(MadeInSauronEntity.TAIL, target); });
        helper.runAfterDelay(26, () -> {
            helper.assertTrue(target.getHealth() <= 700, "The tail must reach it, left " + target.getHealth() + ", body " + boss.yBodyRot + ", prey " + target.position().subtract(boss.position()) + ", target " + boss.getTarget());
            helper.succeed();
        });
    }

    /** The breath follows the snout: it sweeps over what stands to both sides of its prey, and never behind it. */
    @GameTest(template = "large", timeoutTicks = 100, batch = "sauron_flame")
    public static void theFlameSweepsWithTheHead(GameTestHelper helper) {
        Pig ahead = target(helper), right = target(helper), left = target(helper), behind = target(helper);
        MadeInSauronEntity boss = boss(helper, ahead);
        BlockPos at = new BlockPos(32, 2, 24);
        boss.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(at)));
        boss.setYRot(0); boss.yBodyRot = 0;
        Pig[] pigs = {ahead, right, left, behind};
        BlockPos[] places = {at.offset(0, 0, 16), at.offset(-7, 0, 14), at.offset(7, 0, 14), at.offset(0, 0, -10)};
        for (int i = 0; i < 4; i++) pigs[i].setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(places[i])));
        boss.begin(1, 120);
        helper.runAtTickTime(19, () -> helper.assertTrue(ahead.getHealth() == 1000, "It inhales first"));
        helper.runAtTickTime(75, () -> {
            helper.assertTrue(ahead.getHealth() < 1000 && right.getHealth() < 1000 && left.getHealth() < 1000, "The jet sweeps from side to side: " + ahead.getHealth() + ", " + right.getHealth() + ", " + left.getHealth());
            helper.assertTrue(behind.getHealth() == 1000, "But not behind it");
            helper.assertTrue(!boss.isCasting(), "And ends with the animation");
            helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "meteor_debris")
    public static void meteorDebrisIsMostlyMagmaWithoutLava(GameTestHelper helper) {
        for (int x = 27; x <= 37; x++) for (int z = 27; z <= 37; z++)
            helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
        MeteorEntity meteor = helper.spawn(UCDM.METEOR.get(), new BlockPos(32, 2, 32));
        meteor.scatterDebris(helper.getLevel());
        int magma = 0, blackstone = 0, basalt = 0;
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(27, 1, 27), new BlockPos(37, 3, 37))) {
            var state = helper.getLevel().getBlockState(helper.absolutePos(pos));
            helper.assertTrue(!state.is(Blocks.LAVA), "Meteor debris must not place lava");
            if (state.is(Blocks.MAGMA_BLOCK)) magma++;
            if (state.is(Blocks.BLACKSTONE)) blackstone++;
            if (state.is(Blocks.BASALT)) basalt++;
        }
        helper.assertTrue(blackstone > 0 && basalt > 0, "Meteor debris must contain blackstone and basalt: magma=" + magma + ", blackstone=" + blackstone + ", basalt=" + basalt + ", meteor=" + meteor.position());
        helper.assertTrue(magma > blackstone + basalt, "Magma must remain the majority of meteor debris");
        meteor.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void fireballsSpawnSeparatedAndIgnoreEachOther(GameTestHelper helper) {
        Pig target = target(helper);
        MadeInSauronEntity boss = boss(helper, target);
        boss.fireballs(helper.getLevel(), target, 3);
        var fireballs = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.projectile.LargeFireball.class,
                boss.getBoundingBox().inflate(15), entity -> entity.getOwner() == boss);
        helper.assertTrue(fireballs.size() == 3, "The last spit is a fan of three fireballs");
        for (int i = 0; i < fireballs.size(); i++) for (int j = i + 1; j < fireballs.size(); j++) {
            helper.assertTrue(fireballs.get(i).distanceToSqr(fireballs.get(j)) >= 8.99, "Fireballs must spawn at least 3 blocks apart");
        }
        var impact = new net.neoforged.neoforge.event.entity.ProjectileImpactEvent(fireballs.get(0),
                new net.minecraft.world.phys.EntityHitResult(fireballs.get(1)));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(impact);
        helper.assertTrue(impact.isCanceled(), "Sauron fireballs must not impact each other");
        helper.assertTrue(boss.getAmbientSound() == UCDM.SAURON_AMBIENT.get(), "Boss must use its registered ambient sound");
        helper.assertTrue(boss.getHurtSound(boss.damageSources().generic()) == net.minecraft.sounds.SoundEvents.WITHER_HURT,
                "Boss must use Wither hurt sound");
        helper.succeed();
    }
}
