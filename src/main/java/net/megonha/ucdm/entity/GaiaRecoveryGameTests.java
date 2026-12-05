package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class GaiaRecoveryGameTests {
    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "gaia_close_wall_recovery")
    public static void rangedCastingStillOpensWallInsideMeleeRange(GameTestHelper helper) {
        for (int x = 30; x <= 40; x++) for (int z = 28; z <= 36; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        for (int y = 2; y <= 14; y++) for (int z = 29; z <= 35; z++) helper.setBlock(new BlockPos(35, y, z), Blocks.OBSIDIAN);
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32));
        var attacker = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(36, 2, 32));
        attacker.setNoAi(true); attacker.setNoGravity(true); attacker.setInvulnerable(true);
        gaia.hurt(gaia.damageSources().mobAttack(attacker), 10); gaia.begin(MaterNaturaGaiaEntity.SOLAR, 160);
        helper.runAtTickTime(45, () -> {
            for (int y = 2; y <= 14; y++) for (int z = 29; z <= 35; z++) helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(35, y, z));
        });
        helper.runAtTickTime(100, () -> {
            int openings = 0;
            for (int y = 2; y <= 14; y++) for (int z = 29; z <= 35; z++)
                if (!helper.getBlockState(new BlockPos(35, y, z)).is(Blocks.OBSIDIAN)) openings++;
            helper.assertTrue(gaia.isCastingSolar() && openings > 0 && openings <= 40,
                    "Gaia must open a limited passage while casting even when the blocked target is already in melee range");
            for (int x = 30; x <= 40; x++) for (int z = 28; z <= 36; z++) helper.assertBlockPresent(Blocks.STONE, new BlockPos(x, 1, z));
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "gaia_elevated_target_recovery")
    public static void elevatedTargetDoesNotDisableBreakingAboveGaiasFloor(GameTestHelper helper) {
        for (int x = 29; x <= 55; x++) for (int z = 29; z <= 35; z++) {
            helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            helper.setBlock(new BlockPos(x, 15, z), Blocks.OBSIDIAN);
        }
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32));
        var attacker = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(48, 30, 32));
        attacker.setNoAi(true); attacker.setNoGravity(true); attacker.setInvulnerable(true);
        gaia.hurt(gaia.damageSources().mobAttack(attacker), 10); gaia.begin(MaterNaturaGaiaEntity.SOLAR, 160);
        helper.runAtTickTime(100, () -> {
            int openings = 0;
            for (int x = 30; x <= 36; x++) for (int z = 29; z <= 35; z++)
                if (!helper.getBlockState(new BlockPos(x, 15, z)).is(Blocks.OBSIDIAN)) openings++;
            helper.assertTrue(openings > 0, "A higher or more distant target must not make nearby obstructions unbreakable");
            for (int x = 29; x <= 55; x++) for (int z = 29; z <= 35; z++) helper.assertBlockPresent(Blocks.STONE, new BlockPos(x, 1, z));
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 50, batch = "gaia_stable_solar_head")
    public static void solarHeadRemainsRaisedDuringChargeAndFiring(GameTestHelper helper) {
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 20, 32)); gaia.setNoAi(true);
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(36, 2, 32));
        target.setNoAi(true); target.setNoGravity(true); target.setInvulnerable(true);
        gaia.hurt(gaia.damageSources().mobAttack(target), 10); gaia.begin(MaterNaturaGaiaEntity.SOLAR, 160);
        double[] heights = {Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (int tick : new int[]{1, 5, 10, 20, 30}) helper.runAtTickTime(tick, () -> {
            helper.assertTrue(gaia.isCastingSolar() && Math.abs(gaia.getXRot()) <= 8.001,
                    "Solar aiming must not force the head sharply down into the body");
            double height = gaia.getHeadEmitterPosition(1).y - gaia.getY();
            helper.assertTrue(height > 9.5 && height < 11, "Solar head must remain above the torso during the entire charge and shot");
            heights[0] = Math.min(heights[0], height); heights[1] = Math.max(heights[1], height);
            if (tick == 30) {
                helper.assertTrue(heights[1] - heights[0] < 0.3, "Attack animation translations must not drop the head during charging");
                helper.succeed();
            }
        });
    }
}
