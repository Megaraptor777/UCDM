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

    private static net.minecraft.world.phys.Vec3 at(GameTestHelper helper, int x, int y, int z) { return net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(x, y, z))); }
    private static Pig target(GameTestHelper helper, int x, int y, int z) { Pig pig = target(helper); pig.setPos(at(helper, x, y, z)); return pig; }
    /** The boss, still, at that spot and facing +z. */
    private static MadeInSauronEntity boss(GameTestHelper helper, Pig target, int x, int z) {
        MadeInSauronEntity boss = boss(helper, target);
        boss.setPos(at(helper, x, 2, z)); boss.setYRot(0); boss.yBodyRot = 0; boss.setYHeadRot(0);
        return boss;
    }
    private static void floor(GameTestHelper helper, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
    }

    /** The current leaps from its prey to whoever is near, and on, weaker each time; not through walls nor across a wide gap. */
    @GameTest(template = "large", timeoutTicks = 80, batch = "sauron_shock")
    public static void theCurrentLeapsFromOneVictimToTheNext(GameTestHelper helper) {
        Pig first = target(helper, 32, 2, 34), second = target(helper, 32, 2, 41), third = target(helper, 38, 2, 45), hidden = target(helper, 26, 2, 34), far = target(helper, 32, 2, 58);
        for (int z = 29; z <= 39; z++) for (int y = 1; y <= 8; y++) helper.setBlock(new BlockPos(29, y, z), Blocks.STONE);
        for (int x = 22; x <= 29; x++) for (int y = 1; y <= 8; y++) { helper.setBlock(new BlockPos(x, y, 29), Blocks.STONE); helper.setBlock(new BlockPos(x, y, 39), Blocks.STONE); }
        MadeInSauronEntity boss = boss(helper, first, 32, 24);
        boss.begin(6, 300);
        helper.runAtTickTime(36, () -> helper.assertTrue(first.getHealth() == 1000, "The current only leaps when its fists come down"));
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(Math.abs(first.getHealth() - (1000 - 5 * 35)) < 0.1, "Five pulses of 35 on its prey, left " + first.getHealth());
            helper.assertTrue(Math.abs(second.getHealth() - (1000 - 5 * 35 * 0.85)) < 0.1, "A little less on the next, left " + second.getHealth());
            helper.assertTrue(Math.abs(third.getHealth() - (1000 - 5 * 35 * 0.85 * 0.85)) < 0.1, "And less again, left " + third.getHealth());
            helper.assertTrue(hidden.getHealth() == 1000, "Walls stop it, left " + hidden.getHealth());
            helper.assertTrue(far.getHealth() == 1000, "It does not leap that far, left " + far.getHealth());
            helper.assertTrue(boss.getHealth() == 4000 && !boss.isCasting(), "Nor does it hurt him, and it is over");
            helper.succeed();
        });
    }

    /** The quake goes off under its prey, not under him. */
    @GameTest(template = "large", timeoutTicks = 130, batch = "quake")
    public static void quakeOpensTheShelterOfItsPreyAndPreservesBedrock(GameTestHelper helper) {
        Pig target = target(helper, 47, 2, 32);
        MadeInSauronEntity boss = boss(helper, target, 20, 32);
        BlockPos shelter = new BlockPos(47, 4, 32), bedrock = new BlockPos(47, 4, 33), beyond = new BlockPos(60, 4, 32), outside = new BlockPos(28, 4, 32);
        helper.setBlock(shelter, Blocks.OBSIDIAN); helper.setBlock(beyond, Blocks.OBSIDIAN); helper.setBlock(outside, Blocks.OBSIDIAN);
        helper.setBlock(bedrock, Blocks.BEDROCK);
        boss.begin(3, 300);
        helper.runAtTickTime(40, () -> helper.assertTrue(target.getHealth() == 1000, "The quake waits for both front paws"));
        helper.runAtTickTime(50, () -> boss.setTarget(null));
        helper.runAtTickTime(75, () -> {
            helper.assertBlockNotPresent(Blocks.OBSIDIAN, shelter);
            helper.assertBlockNotPresent(Blocks.OBSIDIAN, beyond);
            helper.assertBlockPresent(Blocks.BEDROCK, bedrock);
            helper.assertBlockPresent(Blocks.OBSIDIAN, outside);
            helper.assertTrue(target.getHealth() == 800, "Quake must deal 200 area damage, left " + target.getHealth());
            helper.assertTrue(boss.getHealth() == 4000, "Quake must not damage its caster");
            helper.succeed();
        });
    }

    /** 32 blocks: a second and a half in the air. */
    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "leap")
    public static void devastatingLeapReachesTargetAndLevelsTerrain(GameTestHelper helper) {
        floor(helper, 10, 58, 24, 40);
        Pig target = target(helper, 44, 2, 32);
        MadeInSauronEntity boss = boss(helper, target, 12, 32);
        boss.setNoGravity(false);
        BlockPos shelter = new BlockPos(54, 4, 32), bedrock = new BlockPos(54, 4, 33), outside = new BlockPos(58, 4, 32);
        helper.setBlock(shelter, Blocks.OBSIDIAN);
        helper.setBlock(bedrock, Blocks.BEDROCK);
        helper.setBlock(outside, Blocks.OBSIDIAN);
        double initialY = boss.getY(), initialX = boss.getX();
        boss.begin(8, 200);
        helper.runAtTickTime(33, () -> {
            helper.assertTrue(boss.getY() > initialY + 13, "Leap must rise high above the terrain, got " + (boss.getY() - initialY));
            helper.assertTrue(boss.getX() > initialX + 12, "Leap must travel horizontally toward the target");
            helper.assertTrue(target.getHealth() == 1000, "Leap must not deal damage before impact");
        });
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(Math.abs(boss.getX() - target.getX()) < 4, "Leap must reach the target's position");
            helper.assertTrue(target.getHealth() == 500, "Leap impact must deal exactly 500 damage");
            helper.assertTrue(boss.getHealth() == 4000, "Leap impact must not damage its caster");
            helper.assertTrue(!boss.isNoGravity(), "Leap must restore normal gravity after impact");
            helper.assertBlockNotPresent(Blocks.OBSIDIAN, shelter);
            helper.assertBlockPresent(Blocks.BEDROCK, bedrock);
            helper.assertBlockPresent(Blocks.OBSIDIAN, outside);
            helper.assertTrue(boss.isCasting(), "It braces and roars before moving on");
        });
        helper.runAtTickTime(105, () -> {
            helper.assertTrue(!boss.isCasting(), "And then the leap is over");
            helper.succeed();
        });
    }

    /** The push takes everyone inside the red sphere, and drops them within 40 blocks or so. */
    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "sauron_push")
    public static void thePushHurlsEveryoneInTheSphereAndNoFurtherThanFortyBlocks(GameTestHelper helper) {
        floor(helper, 14, 50, 4, 60);
        Pig near = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(32, 2, 14)), other = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(36, 2, 16)), out = target(helper, 32, 2, 26);
        for (Pig pig : new Pig[]{near, other}) { pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); pig.setHealth(1000); }
        MadeInSauronEntity boss = boss(helper, near, 32, 8);
        var start = near.position(); var startOther = other.position(); double[] most = new double[1];
        boss.begin(5, 240);
        helper.onEachTick(() -> most[0] = Math.max(most[0], near.position().subtract(start).horizontalDistance()));
        helper.runAtTickTime(16, () -> helper.assertTrue(near.getHealth() == 1000, "It gathers first"));
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(near.getHealth() <= 990 && other.getHealth() <= 990 && out.getHealth() == 1000, "Everyone in the sphere takes it: " + near.getHealth() + ", " + other.getHealth() + ", " + out.getHealth());
            helper.assertTrue(most[0] > 25 && most[0] < 46, "Thrown " + most[0]);
            helper.assertTrue(other.position().subtract(startOther).horizontalDistance() > 20, "And so is the other");
            helper.succeed();
        });
    }

    /** Dragged through a stone wall, the prey lands before its jaws, which follow; obsidian holds it. */
    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "sauron_pull")
    public static void thePullTearsWeakWallsAndIsFollowedByABlow(GameTestHelper helper) {
        floor(helper, 14, 50, 4, 60);
        for (int x = 24; x <= 40; x++) for (int y = 2; y <= 14; y++) helper.setBlock(new BlockPos(x, y, 36), Blocks.STONE);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(32, 2, 46));
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); pig.setHealth(1000);
        MadeInSauronEntity boss = boss(helper, pig, 32, 10);
        boss.setNoAi(false); boss.setNoGravity(false);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", pig.getUUID());
        boss.setPersistenceRequired();
        helper.runAfterDelay(3, () -> { java.util.Arrays.fill(boss.cooldowns, 10000); boss.setTarget(pig); boss.begin(4, 200); });   // nothing but his jaws, horns and claws after the pull
        helper.runAfterDelay(36, () -> helper.assertTrue(pig.getHealth() == 1000 && pig.distanceTo(boss) > 20, "It sucks in first"));
        int[] swapped = {0, 0};
        helper.onEachTick(() -> { if (swapped[1] != 0 && boss.attack() != 0 && boss.attack() != swapped[1]) swapped[0]++; swapped[1] = boss.attack(); });
        helper.succeedWhen(() -> {
            helper.assertTrue(pig.getHealth() <= 600, "Pulled over and bitten or gored: " + pig.getHealth() + " at " + pig.distanceTo(boss) + ", after " + boss.getTarget());
            helper.assertTrue(swapped[0] == 0, "A blow, once begun, is not swapped for another: " + swapped[0]);
            helper.assertTrue(pig.distanceTo(boss) < 20, "Close to it");
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "sauron_pull_obsidian")
    public static void thePullLetsGoOfWhomObsidianHolds(GameTestHelper helper) {
        floor(helper, 14, 50, 4, 60);
        for (int x = 31; x <= 33; x++) for (int z = 45; z <= 47; z++) for (int y = 2; y <= 4; y++) if (x != 32 || z != 46 || y == 4) helper.setBlock(new BlockPos(x, y, z), Blocks.OBSIDIAN);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(32, 2, 46));
        MadeInSauronEntity boss = boss(helper, pig, 32, 10);
        boss.begin(4, 200);
        helper.runAtTickTime(80, () -> {
            helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(32, 4, 46));
            helper.assertTrue(pig.position().distanceTo(at(helper, 32, 2, 46)) < 1.5 && pig.getDeltaMovement().y < 0.1, "Obsidian holds, and after a moment it lets go: " + pig.getDeltaMovement());
            helper.succeed();
        });
    }

    /** Head first into titanium: it stands dazed for two seconds and never reaches what is behind. */
    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "sauron_dash_titanium")
    public static void titaniumStunsItsDash(GameTestHelper helper) {
        floor(helper, 14, 50, 4, 60);
        for (int x = 24; x <= 40; x++) for (int y = 2; y <= 6; y++) helper.setBlock(new BlockPos(x, y, 24), net.megonha.ucdm.material.Materials.TITANIUM_BLOCK.get());
        Pig pig = target(helper, 32, 2, 27);
        MadeInSauronEntity boss = boss(helper, pig, 32, 12);
        boss.setNoAi(false); boss.setNoGravity(false);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", pig.getUUID());
        helper.runAfterDelay(3, () -> { boss.setTarget(pig); boss.begin(9, 160); });
        helper.runAfterDelay(22, () -> {
            helper.assertTrue(boss.isDazed(), "It must be dazed");
            helper.assertTrue(boss.getZ() + boss.getBbWidth() / 2 < at(helper, 32, 3, 24).z - 1.5, "Its head hits the wall, not its chest: " + (at(helper, 32, 3, 24).z - boss.getZ()));
        });
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(boss.isDazed() && pig.getHealth() == 1000, "Still dazed, and its prey is safe behind the wall: " + pig.getHealth());
            helper.assertBlockPresent(net.megonha.ucdm.material.Materials.TITANIUM_BLOCK.get(), new BlockPos(32, 3, 24));
        });
        helper.runAfterDelay(66, () -> { helper.assertTrue(!boss.isDazed(), "Then it comes round"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "sauron_dash_obsidian")
    public static void itsDashSmashesThroughObsidianAndNetherite(GameTestHelper helper) {
        floor(helper, 14, 50, 4, 60);
        for (int x = 24; x <= 40; x++) for (int y = 2; y <= 6; y++) helper.setBlock(new BlockPos(x, y, 22), x % 2 == 0 ? Blocks.OBSIDIAN : Blocks.NETHERITE_BLOCK);
        Pig pig = target(helper, 32, 2, 28);
        MadeInSauronEntity boss = boss(helper, pig, 32, 12);
        boss.setNoAi(false); boss.setNoGravity(false);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", pig.getUUID());
        double from = boss.getZ();
        helper.runAfterDelay(3, () -> { boss.setTarget(pig); boss.begin(9, 160); });
        helper.runAfterDelay(19, () -> {
            helper.assertTrue(!boss.isDazed() && boss.getZ() - from > 9, "Obsidian and netherite do not stop it, went " + (boss.getZ() - from));
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(32, 3, 22));
            helper.assertTrue(pig.getHealth() <= 600, "And it rams its prey behind them, left " + pig.getHealth());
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
            helper.assertTrue(hit.getHealth() == 600, "Attack " + kind + " must deal 400 on contact, left " + hit.getHealth());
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
            helper.assertTrue(target.getHealth() <= 600, "And rams its prey, left " + target.getHealth());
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
            helper.assertTrue(target.getHealth() <= 600, "The tail must reach it, left " + target.getHealth() + ", body " + boss.yBodyRot + ", prey " + target.position().subtract(boss.position()) + ", target " + boss.getTarget());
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

    /** The breath takes its time to get there, and stops at walls. */
    @GameTest(template = "large", timeoutTicks = 100, batch = "sauron_flame_wall")
    public static void wallsStopTheFlame(GameTestHelper helper) {
        Pig prey = target(helper, 32, 2, 38), hidden = target(helper, 32, 2, 42);
        for (int x = 22; x <= 42; x++) for (int y = 1; y <= 12; y++) helper.setBlock(new BlockPos(x, y, 40), Blocks.OBSIDIAN);
        MadeInSauronEntity boss = boss(helper, prey, 32, 24);
        boss.begin(1, 120);
        helper.runAtTickTime(75, () -> {
            helper.assertTrue(prey.getHealth() <= 920 && prey.hasEffect(UCDM.CARBONIZED), "It burns and carbonizes its prey, left " + prey.getHealth());
            helper.assertTrue(hidden.getHealth() == 1000, "But not through a wall, left " + hidden.getHealth());
            helper.succeed();
        });
    }

    /** A meteor spares whom he would (another Anomaly) and falls when its mark says. */
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "sauron_meteor")
    public static void meteorsSpareOtherAnomaliesAndFallOnTime(GameTestHelper helper) {
        floor(helper, 20, 44, 20, 44);
        Pig pig = target(helper, 34, 2, 32);
        MadeInSauronEntity boss = boss(helper, pig, 32, 8);
        var drake = helper.spawn(UCDM.NEXUS_DRAKE.get(), new BlockPos(30, 2, 32)); drake.setNoAi(true); drake.setNoGravity(true);
        float whole = drake.getHealth();
        MeteorEntity meteor = helper.spawn(UCDM.METEOR.get(), new BlockPos(32, 24, 32));
        meteor.setOwner(boss); meteor.setDeltaMovement(0, -MeteorEntity.START_SPEED, 0);
        int fall = MeteorEntity.fall(22), born = (int) helper.getTick();
        int[] landed = new int[1];
        helper.onEachTick(() -> { if (meteor.isRemoved() && landed[0] == 0) landed[0] = (int) helper.getTick() - born; });
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(landed[0] > 0 && Math.abs(landed[0] - fall) <= 2, "The mark closes as it lands: " + landed[0] + " against " + fall);
            helper.assertTrue(pig.getHealth() < 1000, "It wounds his prey");
            helper.assertTrue(drake.getHealth() == whole, "And spares another Anomaly, left " + drake.getHealth());
            drake.discard(); helper.succeed();
        });
    }

    @GameTest(template = "large", timeoutTicks = 20, batch = "sauron_fireballs")
    public static void fireballsSpawnSeparatedAndIgnoreEachOther(GameTestHelper helper) {
        Pig target = target(helper, 32, 2, 44);
        MadeInSauronEntity boss = boss(helper, target, 32, 24);
        boss.fireballs(helper.getLevel(), target, 3);
        var fireballs = helper.getLevel().getEntitiesOfClass(SauronFireballEntity.class, boss.getBoundingBox().inflate(15), entity -> entity.getOwner() == boss);
        helper.assertTrue(fireballs.size() == 3, "The last spit is a fan of three fireballs");
        for (int i = 0; i < fireballs.size(); i++) for (int j = i + 1; j < fireballs.size(); j++)
            helper.assertTrue(fireballs.get(i).distanceToSqr(fireballs.get(j)) >= 8.99, "Fireballs must spawn at least 3 blocks apart");
        var ball = fireballs.get(0);
        helper.assertTrue(!ball.canHitEntity(fireballs.get(1)) && !ball.canHitEntity(boss) && !ball.canHitEntity(boss.getParts()[0]) && ball.canHitEntity(target), "They pass through each other and him, not through his prey");
        ball.impact(helper.getLevel(), target);
        helper.assertTrue(target.getHealth() <= 900 && target.getHealth() > 850, "100 on contact, left " + target.getHealth());
        helper.assertTrue(boss.getAmbientSound() == UCDM.SAURON_AMBIENT.get(), "Boss must use its registered ambient sound");
        helper.assertTrue(boss.getHurtSound(boss.damageSources().generic()) == net.minecraft.sounds.SoundEvents.WITHER_HURT, "Boss must use Wither hurt sound");
        helper.succeed();
    }

    /** Struck back by a player, his own fire wounds him: once, with the ball, and not with its explosion. */
    @GameTest(template = "large", timeoutTicks = 60, batch = "sauron_fireball_back")
    public static void aFireballStruckBackWoundsHim(GameTestHelper helper) {
        MadeInSauronEntity boss = boss(helper, null, 32, 24);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(at(helper, 32, 2, 44)); player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.position().add(0, 2.5, 0));
        SauronFireballEntity ball = UCDM.SAURON_FIREBALL.get().create(helper.getLevel());
        ball.setup(boss, new net.minecraft.world.phys.Vec3(0, 0, 1)); ball.setPos(at(helper, 32, 3, 42));
        helper.assertTrue(ball.isPickable(), "A player can aim at it");
        helper.getLevel().addFreshEntity(ball);
        ball.impact(helper.getLevel(), boss);
        helper.assertTrue(boss.getHealth() == 4000, "His own ball does nothing to him");
        SauronFireballEntity back = UCDM.SAURON_FIREBALL.get().create(helper.getLevel());
        back.setup(boss, new net.minecraft.world.phys.Vec3(0, 0, 1)); back.setPos(at(helper, 32, 3, 42));
        helper.getLevel().addFreshEntity(back);
        player.attack(back);
        helper.assertTrue(back.isReturned() && back.getOwner() == player && back.getDeltaMovement().z < -1.5, "A blow sends it back: " + back.getDeltaMovement());
        helper.succeedWhen(() -> {
            helper.assertTrue(back.isRemoved(), "It must arrive");
            helper.assertTrue(Math.abs(boss.getHealth() - 3900) < 3, "And wound him by 100, once, left " + boss.getHealth());
        });
    }
}
