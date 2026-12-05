package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class GaiaTerrainGameTests {
    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "gaia_ground_protection")
    public static void fallingTargetPredictionDoesNotExcavateTheGround(GameTestHelper helper) {
        for (int x = 10; x <= 60; x++) for (int z = 26; z <= 38; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(12, 2, 32)); gaia.setNoAi(true);
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(56, 2, 32)); target.setNoAi(true); target.setNoGravity(true);
        gaia.hurt(gaia.damageSources().mobAttack(target), 10);
        helper.onEachTick(() -> {
            target.setDeltaMovement(0, -3, 0);
            gaia.flyToward(helper.getLevel(), target, 3.2);
        });
        helper.runAtTickTime(120, () -> {
            helper.assertTrue(gaia.getX() > helper.absolutePos(new BlockPos(46, 2, 32)).getX() && gaia.getY() >= helper.absolutePos(new BlockPos(12, 2, 32)).getY(),
                    "Gaia must approach the target above ground without diving toward its falling velocity");
            for (int x = 10; x <= 60; x++) for (int z = 26; z <= 38; z++) helper.assertBlockPresent(Blocks.STONE, new BlockPos(x, 1, z));
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 280, batch = "gaia_necessary_obstacle")
    public static void enclosedObstacleIsBrokenOnlyAfterDelayWithoutRemovingFloor(GameTestHelper helper) {
        for (int x = 30; x <= 54; x++) for (int z = 29; z <= 35; z++) {
            helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            helper.setBlock(new BlockPos(x, 15, z), Blocks.OBSIDIAN);
        }
        for (int x = 30; x <= 54; x++) for (int y = 2; y <= 14; y++) {
            helper.setBlock(new BlockPos(x, y, 29), Blocks.OBSIDIAN);
            helper.setBlock(new BlockPos(x, y, 35), Blocks.OBSIDIAN);
        }
        for (int y = 2; y <= 14; y++) for (int z = 29; z <= 35; z++) {
            helper.setBlock(new BlockPos(29, y, z), Blocks.OBSIDIAN);
            helper.setBlock(new BlockPos(55, y, z), Blocks.OBSIDIAN);
        }
        for (int y = 2; y <= 14; y++) for (int z = 30; z <= 34; z++) helper.setBlock(new BlockPos(40, y, z), Blocks.OBSIDIAN);
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32)); gaia.setNoAi(true);
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(48, 2, 32)); target.setNoAi(true); target.setNoGravity(true);
        gaia.hurt(gaia.damageSources().mobAttack(target), 10);
        helper.onEachTick(() -> gaia.flyToward(helper.getLevel(), target, 0.4));
        helper.runAtTickTime(55, () -> {
            for (int y = 2; y <= 14; y++) for (int z = 30; z <= 34; z++) helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(40, y, z));
        });
        helper.runAtTickTime(260, () -> {
            int broken = 0;
            for (int y = 2; y <= 14; y++) for (int z = 30; z <= 34; z++)
                if (!helper.getBlockState(new BlockPos(40, y, z)).is(Blocks.OBSIDIAN)) broken++;
            helper.assertTrue(broken > 0, "A genuinely unavoidable barrier must eventually allow limited block breaking: Gaia=" + gaia.position() + ", target=" + target.position());
            for (int x = 30; x <= 54; x++) for (int z = 29; z <= 35; z++) helper.assertBlockPresent(Blocks.STONE, new BlockPos(x, 1, z));
            helper.assertTrue(gaia.getY() >= helper.absolutePos(new BlockPos(32, 2, 32)).getY(), "Gaia must not dig into the protected floor");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "gaia_laser_endpoint")
    public static void solarRayStopsAtTargetInsteadOfDrillingBehindIt(GameTestHelper helper) {
        for (int x = 35; x <= 62; x++) for (int z = 30; z <= 34; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32)); gaia.setNoAi(true);
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(52, 2, 32)); target.setNoGravity(true);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); target.setHealth(1000);
        gaia.hurt(gaia.damageSources().mobAttack(target), 10);
        for (int i = 0; i < 32; i++) gaia.solarRay(helper.getLevel(), target);
        helper.assertTrue(target.getHealth() == 360, "Limiting the laser endpoint must preserve its continuous damage");
        for (int x = 55; x <= 62; x++) for (int z = 30; z <= 34; z++) helper.assertBlockPresent(Blocks.STONE, new BlockPos(x, 1, z));
        helper.succeed();
    }
}
