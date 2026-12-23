package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class BossVisibilityGameTests {
    @GameTest(template = "large", timeoutTicks = 30, batch = "boss_visibility")
    public static void bothBossesRejectOccludedTargetsAndStopTracking(GameTestHelper helper) {
        // Enclose the scenario so unrelated creatures in other tests cannot become targets.
        for (int x = 1; x <= 40; x++) for (int z = 1; z <= 40; z++) {
            helper.setBlock(new BlockPos(x, 0, z), Blocks.OBSIDIAN);
            helper.setBlock(new BlockPos(x, 16, z), Blocks.OBSIDIAN);
        }
        for (int y = 1; y <= 15; y++) for (int across = 1; across <= 40; across++) {
            helper.setBlock(new BlockPos(1, y, across), Blocks.OBSIDIAN);
            helper.setBlock(new BlockPos(40, y, across), Blocks.OBSIDIAN);
            helper.setBlock(new BlockPos(across, y, 1), Blocks.OBSIDIAN);
            helper.setBlock(new BlockPos(across, y, 40), Blocks.OBSIDIAN);
        }
        check(helper, UCDM.SAURON.get());
        check(helper, UCDM.ZASWORDER.get());
        helper.succeed();
    }

    private static void check(GameTestHelper helper, EntityType<? extends Mob> type) {
        Mob boss = helper.spawn(type, new BlockPos(12, 2, 16));
        boss.setNoGravity(true);
        var hidden = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(24, 2, 16));
        var visible = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(12, 2, 30));
        hidden.setNoGravity(true); visible.setNoGravity(true);
        for (int y = 1; y <= 15; y++) for (int z = 2; z < 40; z++) helper.setBlock(new BlockPos(18, y, z), Blocks.OBSIDIAN);
        helper.assertTrue(!boss.hasLineOfSight(hidden) && boss.hasLineOfSight(visible), "Visibility scenario must have one hidden and one visible creature");
        BossTargeting.acquire(boss, helper.getLevel());
        helper.assertTrue(boss.getTarget() == visible, "Boss must prefer a visible creature over a closer creature behind a wall");

        boss.setTarget(hidden);
        BossTargeting.validateCurrent(boss);
        helper.assertTrue(boss.getTarget() == null && boss.getNavigation().isDone(), "A target it has never seen must be dropped and pursuit stopped");
        boss.invulnerableTime = 0;
        boss.hurt(boss.damageSources().mobAttack(hidden), 1);
        helper.assertTrue(boss.getTarget() == hidden && boss.hasLineOfSight(hidden), "Taking damage must reveal and target the hidden attacker");
        BossTargeting.validateCurrent(boss);
        helper.assertTrue(boss.getTarget() == hidden, "Revealed aggressor must remain trackable behind the wall");
        hidden.discard();
        hidden = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(24, 2, 16));
        hidden.setNoGravity(true);

        boss.setTarget(visible);
        BossTargeting.validateCurrent(boss);
        for (int y = 1; y <= 15; y++) for (int x = 2; x < 18; x++) helper.setBlock(new BlockPos(x, y, 23), Blocks.OBSIDIAN);
        BossTargeting.validateCurrent(boss);
        helper.assertTrue(boss.getTarget() == visible, "A creature it has just seen must still be chased when a wall blocks the view");
        boss.getPersistentData().putLong(BossTargeting.SEEN_AT, helper.getLevel().getGameTime() - BossTargeting.CREATURE_MEMORY - 1);
        BossTargeting.validateCurrent(boss);
        helper.assertTrue(boss.getTarget() == null, "After ten seconds out of sight a creature is given up");
        BossTargeting.acquire(boss, helper.getLevel());
        helper.assertTrue(boss.getTarget() == null, "Boss must not hunt creatures through either wall");

        for (int y = 1; y <= 15; y++) {
            for (int z = 2; z < 40; z++) helper.setBlock(new BlockPos(18, y, z), Blocks.AIR);
            for (int x = 2; x < 18; x++) helper.setBlock(new BlockPos(x, y, 23), Blocks.AIR);
        }
        BossTargeting.acquire(boss, helper.getLevel());
        helper.assertTrue(boss.getTarget() == hidden, "The nearest creature must become eligible again once the wall is removed");
        boss.discard(); hidden.discard(); visible.discard();
    }
}
