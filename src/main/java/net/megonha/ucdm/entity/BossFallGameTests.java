package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A step of a few blocks is not a fall: only from high up do the walking bosses come down with a stamp. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class BossFallGameTests {
    private static void falls(GameTestHelper helper, Mob boss, BossFall fall) {
        for (int x = 12; x <= 52; x++) for (int z = 12; z <= 52; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        double floor = helper.absolutePos(new BlockPos(0, 2, 0)).getY();
        int[] drops = {1, 2, 4, 9}, stamps = {0, 0, 0, 1};
        for (int i = 0; i < drops.length; i++) {
            int n = i;
            helper.runAtTickTime(5 + 35 * n, () -> { var middle = helper.absolutePos(new BlockPos(32, 2, 32)); boss.setPos(middle.getX() + 0.5, floor + drops[n], middle.getZ() + 0.5); boss.setDeltaMovement(0, 0, 0); });
            helper.runAtTickTime(38 + 35 * n, () -> helper.assertTrue(boss.onGround() && boss.getY() < floor + 0.6 && fall.landings == stamps[n],
                    "A drop of " + drops[n] + " blocks must end in " + stamps[n] + " stamps, not " + fall.landings + " (on the ground: " + boss.onGround() + ")"));
        }
        helper.runAtTickTime(146, helper::succeed);
    }
    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "fall_lushfiend")
    public static void lushfiendStampsOnlyAfterARealFall(GameTestHelper helper) { var boss = helper.spawn(UCDM.LUSHFIEND.get(), new BlockPos(32, 2, 32)); falls(helper, boss, boss.fall); }
    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "fall_sauron")
    public static void sauronStampsOnlyAfterARealFall(GameTestHelper helper) { var boss = helper.spawn(UCDM.SAURON.get(), new BlockPos(32, 2, 32)); falls(helper, boss, boss.fall); }
    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "fall_saurophaganax")
    public static void saurophaganaxStampsOnlyAfterARealFall(GameTestHelper helper) { var boss = helper.spawn(UCDM.SAUROPHAGANAX.get(), new BlockPos(32, 2, 32)); falls(helper, boss, boss.fall); }
    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "fall_zasworder")
    public static void zasworderStampsOnlyAfterARealFall(GameTestHelper helper) { var boss = helper.spawn(UCDM.ZASWORDER.get(), new BlockPos(32, 2, 32)); falls(helper, boss, boss.fall); }
}
