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
        helper.runAtTickTime(32, () -> {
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
        helper.runAtTickTime(45, () -> boss.setTarget(null));
        helper.runAtTickTime(100, () -> {
            helper.assertBlockNotPresent(Blocks.OBSIDIAN, shelter);
            helper.assertBlockPresent(Blocks.BEDROCK, bedrock);
            helper.assertBlockPresent(Blocks.OBSIDIAN, outside);
            helper.assertTrue(target.getHealth() == 800, "Quake must deal 200 area damage: health=" + target.getHealth() + ", boss=" + boss.position() + ", target=" + target.position());
            helper.assertTrue(boss.getHealth() == 4000, "Quake must not damage its caster");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "leap")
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
        boss.fireballs(helper.getLevel(), target);
        var fireballs = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.projectile.LargeFireball.class,
                boss.getBoundingBox().inflate(15), entity -> entity.getOwner() == boss);
        helper.assertTrue(fireballs.size() >= 3 && fireballs.size() <= 5, "Salvo must contain 3 to 5 fireballs");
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
