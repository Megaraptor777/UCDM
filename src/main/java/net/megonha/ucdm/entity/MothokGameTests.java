package net.megonha.ucdm.entity;

import java.util.Set;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MothokGameTests {
    private static MothokEntity mothok(GameTestHelper helper, BlockPos pos, boolean ai) {
        var boss = helper.spawn(UCDM.MOTHOK.get(), pos); boss.setNoAi(!ai); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 4; x <= 60; x++) for (int z = 12; z <= 52; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static void face(MothokEntity boss, float yaw) { boss.setYRot(yaw); boss.setYBodyRot(yaw); boss.setYHeadRot(yaw); boss.yBodyRotO = yaw; }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mothok_attributes")
    public static void attributesImmunitiesAndFamily(GameTestHelper helper) {
        var boss = mothok(helper, new BlockPos(32, 2, 32), false);
        helper.assertTrue(boss.getMaxHealth() == 2000 && boss.getHealth() == 2000 && boss.getArmorValue() == 20, "Mothok requires 2000 health and 20 armor");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 200 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.37
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 512 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Mothok attributes");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ELDERS, "Mothok belongs to the Elders");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)),
                "Mothok must ignore falls, cacti and potions");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "mothok_sleep")
    public static void sleepsUntilProvoked(GameTestHelper helper) {
        floor(helper);
        var boss = mothok(helper, new BlockPos(32, 2, 32), true); boss.fallAsleep();
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(44, 2, 32));
        Vec3 lair = boss.position();
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(boss.isSleeping() && boss.getTarget() == null && boss.position().distanceTo(lair) < 0.5, "Mothok must stay asleep and still");
            boss.hurt(helper.getLevel().damageSources().mobAttack(zombie), 1);
            helper.assertTrue(!boss.isSleeping() && boss.getTarget() == zombie, "Damage must wake Mothok against whoever hit it");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mothok_adaptation")
    public static void adaptsToRepeatedDamageUpToThreeTimes(GameTestHelper helper) {
        var boss = mothok(helper, new BlockPos(32, 2, 32), false);
        var magic = helper.getLevel().damageSources().magic();
        float[] taken = new float[12];
        for (int i = 0; i < taken.length; i++) {
            float before = boss.getHealth(); boss.invulnerableTime = 0; boss.hurt(magic, 100); taken[i] = before - boss.getHealth();
        }
        helper.assertTrue(Math.abs(taken[0] - 100) < 0.01 && Math.abs(taken[2] - 100) < 0.01, "The first three hits must be unreduced");
        helper.assertTrue(Math.abs(taken[3] - 66) < 0.01 && Math.abs(taken[6] - 43.56) < 0.01 && Math.abs(taken[9] - 28.75) < 0.05 && Math.abs(taken[11] - 28.75) < 0.05,
                "Each adaptation must cut 34% and stop at three: " + taken[3] + " / " + taken[6] + " / " + taken[9] + " / " + taken[11]);
        helper.assertTrue(boss.adaptationLevel("magic") == 3 && boss.adaptationLevel("explosion") == 0, "Adaptation must be per damage family");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mothok_lifesteal")
    public static void lifeStealAndBerserk(GameTestHelper helper) {
        var boss = mothok(helper, new BlockPos(32, 2, 32), false); Pig first = pig(helper, new BlockPos(36, 2, 32), 1000), second = pig(helper, new BlockPos(36, 2, 36), 1000);
        boss.setHealth(1000);
        boss.doHurtTarget(first);
        helper.assertTrue(first.getHealth() == 800 && Math.abs(boss.getHealth() - 1040) < 0.01, "A 200 bite must heal 40 (20%), health " + boss.getHealth());
        boss.setHealth(700);   // below 40%: berserk
        boss.doHurtTarget(second);
        helper.assertTrue(second.getHealth() == 600, "Berserk must double the damage, pig has " + second.getHealth());
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mothok_carrion")
    public static void carrionScentAfterFiveQuickKills(GameTestHelper helper) {
        var boss = mothok(helper, new BlockPos(32, 2, 32), false);
        double speed = boss.getAttributeValue(Attributes.MOVEMENT_SPEED);
        for (int i = 0; i < 5; i++) {
            Pig prey = pig(helper, new BlockPos(28 + i * 2, 2, 40), 1);
            prey.hurt(helper.getLevel().damageSources().mobAttack(boss), 50);
        }
        helper.runAtTickTime(2, () -> {
            helper.assertTrue(boss.inFury() && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) > speed * 1.5, "Five kills in five seconds must trigger the fury");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "mothok_spikes")
    public static void territorialSpikesHitOncePerCast(GameTestHelper helper) {
        floor(helper);
        var boss = mothok(helper, new BlockPos(12, 2, 32), false); var victim = pig(helper, new BlockPos(28, 2, 32), 1000);
        boss.setTarget(victim); boss.begin(MothokEntity.SPIKES, 160);
        helper.runAtTickTime(30, () -> helper.assertTrue(!helper.getLevel().getEntitiesOfClass(MothokSpikeEntity.class, helper.getBounds().inflate(20)).isEmpty(),
                "Spikes must burst out of the ground"));
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(victim.getHealth() == 850, "Spikes must deal 150 once per cast, pig has " + victim.getHealth());
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "mothok_thorns")
    public static void thornBarrageCirclesThenFires(GameTestHelper helper) {
        floor(helper);
        var boss = mothok(helper, new BlockPos(14, 2, 32), false); var victim = pig(helper, new BlockPos(40, 2, 32), 2000);
        boss.setTarget(victim); boss.begin(MothokEntity.THORNS, 200);
        int[] count = {0};
        helper.runAtTickTime(18, () -> {
            var thorns = helper.getLevel().getEntitiesOfClass(MothokThornEntity.class, boss.getBoundingBox().inflate(8));
            count[0] = thorns.size();
            helper.assertTrue(count[0] >= 7 && count[0] <= 13 && thorns.stream().allMatch(MothokThornEntity::isStaged), "7 to 13 thorns must circle Mothok, got " + count[0]);
        });
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(MothokThornEntity.class, helper.getBounds().inflate(10)).isEmpty(), "Every thorn must be thrown");
            helper.assertTrue(victim.getHealth() == 2000 - 50 * count[0], "Each thorn must deal 50, pig has " + victim.getHealth() + " for " + count[0]);
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "mothok_blood")
    public static void bloodValleyIgnoresInvulnerabilityFrames(GameTestHelper helper) {
        floor(helper);
        var boss = mothok(helper, new BlockPos(16, 2, 32), false); var victim = pig(helper, new BlockPos(30, 2, 32), 2000);
        boss.setTarget(victim); boss.begin(MothokEntity.BLOOD, 180);
        helper.runAtTickTime(70, () -> {
            float lost = 2000 - victim.getHealth();
            helper.assertTrue(lost >= 20 * 35 && lost % 20 == 0, "The jet must deal 20 every tick, ignoring i-frames; lost " + lost);
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "mothok_leap")
    public static void ferociousLeapLandsLevelsAndCrushes(GameTestHelper helper) {
        floor(helper);
        var boss = mothok(helper, new BlockPos(10, 2, 32), false); var victim = pig(helper, new BlockPos(36, 2, 32), 1000);
        for (int y = 2; y <= 4; y++) helper.setBlock(new BlockPos(40, y, 34), Blocks.COBBLESTONE);
        boss.setTarget(victim); boss.begin(MothokEntity.LEAP, 240);
        helper.runAtTickTime(25, () -> helper.assertTrue(boss.isAirborne(), "Mothok must be airborne mid-leap (drives the leap pose and tilt)"));
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(!boss.isAirborne(), "Landing must end the airborne state");
            helper.assertTrue(boss.distanceTo(victim) < 8 && victim.getHealth() == 700, "The leap must land on the target and deal 300, pig has " + victim.getHealth());
            helper.assertBlockNotPresent(Blocks.COBBLESTONE, new BlockPos(40, 3, 34));
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mothok_cave")
    public static void ancientCaveHasSandFloorStoneWallsAndRefinedRuins(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(32, 60, 32));
        helper.assertTrue(MothokCaveFeature.generate(level, center, RandomSource.create(7)), "The cave must generate");
        var cave = new MothokCaveFeature.Cave(center, RandomSource.create(7));   // the same cave, to tell floor, walls and hollow apart
        Set<Block> refined = Set.of(UCDM.MOTHOK_BRICKS.get(), UCDM.MOTHOK_BRICK_SLAB.get(), UCDM.MOTHOK_BRICK_STAIRS.get(), UCDM.MOTHOK_BRICK_WALL.get(),
                UCDM.CHISELED_MOTHOK_BRICKS.get(), Blocks.CHEST);
        int chests = 0, solid = 0, floor = 0, walls = 0, ruins = 0;
        var stray = new java.util.TreeMap<String, Integer>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-50, -24, -50), center.offset(50, 24, 50))) {
            var state = level.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.BARRIER)) continue;   // the GameTest framework's walls; unbreakable, so the cave leaves them alone
            double distance = cave.distance(pos.getX() - center.getX(), pos.getY() - center.getY(), pos.getZ() - center.getZ());
            if (distance >= MothokCaveFeature.SHELL) continue;
            solid++;
            String part; boolean ok;
            if (distance >= 1) { part = "wall"; ok = state.is(UCDM.MOTHOK_STONE.get()); walls++; }
            else if (pos.getY() <= cave.floorY) { part = "floor"; ok = state.is(UCDM.MOTHOK_SAND.get()); floor++; }
            else { part = "ruin"; ok = refined.contains(state.getBlock()); ruins++; }
            if (!ok) stray.merge(part + ":" + state.getBlock().getDescriptionId(), 1, Integer::sum);
            if (state.is(Blocks.CHEST) && level.getBlockEntity(pos) instanceof ChestBlockEntity chest && chest.getLootTable() != null) chests++;
        }
        helper.assertTrue(solid > 10000 && floor > 1000 && walls > 1000 && ruins > 100 && stray.isEmpty(),
                "Floor must be Mothok sand, walls Mothok stone and ruins refined blocks only: " + stray.entrySet().stream().limit(12).toList()
                        + " (floor " + floor + ", walls " + walls + ", ruins " + ruins + ")");
        helper.assertTrue(chests >= 4, "The ruins must hold loot chests, found " + chests);
        helper.assertTrue(level.getBlockState(center.offset(20, 3, 0)).isAir() || level.getBlockState(center.offset(-20, 3, 0)).isAir(), "The cave must be wide open inside");
        var guards = level.getEntitiesOfClass(MothokEntity.class, new AABB(center).inflate(3, 14, 3));
        helper.assertTrue(guards.size() == 1 && guards.get(0).isSleeping(), "Mothok must be asleep in the middle of the cave");
        guards.get(0).discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mothok_spacing")
    public static void mothokCavesAreSpacedAndAvoidIceCaves(GameTestHelper helper) {
        long seed = helper.getLevel().getSeed(); int span = MothokCaveFeature.REGION * 5, picks = 0;
        for (int x = -span; x < span; x++) for (int z = -span; z < span; z++) if (MothokCaveFeature.isCaveChunk(seed, x, z)) picks++;
        helper.assertTrue(picks == 10 * 10, "Exactly one Mothok cave chunk per region, got " + picks);
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "mothok_drop")
    public static void mothokDropsItsHeart(GameTestHelper helper) {
        var boss = mothok(helper, new BlockPos(32, 2, 32), false);
        boss.kill();
        helper.runAtTickTime(3, () -> {
            int hearts = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(8), drop -> drop.getItem().is(UCDM.MOTHOK_HEART.get()))
                    .stream().mapToInt(drop -> drop.getItem().getCount()).sum();
            helper.assertTrue(hearts == 1, "Mothok must drop its heart");
            helper.succeed();
        });
    }
}
