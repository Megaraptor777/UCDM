package net.megonha.ucdm.entity;

import java.util.function.Supplier;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** On land the big beasts and the amphibious ones reach their prey, in place of going round it. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class CloseInGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN); }
    private static Mob prey(GameTestHelper helper, double x, double y, double z) {
        Mob prey = helper.spawn(EntityType.VILLAGER, new Vec3(x, y, z)); prey.setNoAi(true); prey.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); prey.setHealth(1000); return prey;
    }
    /** Its prey keeps stepping sideways round it at a player's walk, now one way, now the other, and it still gets to strike time after time. */
    private static void dodger(GameTestHelper helper, Supplier<? extends EntityType<? extends Mob>> type, int least) {
        floor(helper);
        Mob mob = helper.spawn(type.get(), new Vec3(30.5, 2, 16.5)), prey = prey(helper, 30.5, 2, 32.5); mob.targetSelector.removeAllGoals(goal -> true); Vec3 home = prey.position(); int[] t = {0, 0};
        helper.onEachTick(() -> {
            if (mob.getTarget() != prey) mob.setTarget(prey);
            Vec3 off = prey.position().subtract(mob.position()); double away = Math.atan2(off.z, off.x), far = off.horizontalDistance();
            double way = far > 9 ? away + Math.PI : prey.position().distanceTo(home) > 20 ? Math.atan2(home.z - prey.getZ(), home.x - prey.getX()) : away + (t[0] / 60 % 2 == 0 ? 1 : -1) * (far < 3.5 ? 1.2 : 1.7);
            prey.setPos(prey.getX() + Math.cos(way) * 0.2, home.y, prey.getZ() + Math.sin(way) * 0.2); t[0]++;
            if (prey.getHealth() < 999.5F) { t[1]++; prey.setHealth(1000); prey.invulnerableTime = 0; } prey.clearFire(); prey.removeAllEffects();
        });
        helper.runAfterDelay(400, () -> { helper.assertTrue(t[1] >= least, "It strikes at least " + least + " times in twenty seconds: " + t[1]); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 420, batch = "close_in") public static void theTerrasharkReachesWhoSidesteps(GameTestHelper helper) { dodger(helper, MonsterUpdate3.TERRASHARK, 13); }
    @GameTest(template = "leap_arena", timeoutTicks = 420, batch = "close_in") public static void theBogarasReachesWhoSidesteps(GameTestHelper helper) { dodger(helper, UCDM.BOGARAS, 2); }   // no faster than its prey, and a second of rest after every bite
    @GameTest(template = "leap_arena", timeoutTicks = 420, batch = "close_in") public static void theBananosaurusReachesWhoSidesteps(GameTestHelper helper) { dodger(helper, MonsterUpdate3.BANANOSAURUS, 11); }
    @GameTest(template = "leap_arena", timeoutTicks = 420, batch = "close_in") public static void theGigaLurkerReachesWhoSidesteps(GameTestHelper helper) { dodger(helper, MonsterUpdate4.GIGA_LURKER, 10); }
    @GameTest(template = "leap_arena", timeoutTicks = 420, batch = "close_in") public static void theSauronyxReachesWhoSidesteps(GameTestHelper helper) { dodger(helper, MonsterUpdate8.SAURONYX, 12); }
    @GameTest(template = "leap_arena", timeoutTicks = 420, batch = "close_in") public static void theFireLurkerReachesWhoSidesteps(GameTestHelper helper) { dodger(helper, MonsterUpdate7.FIRE_LURKER, 9); }

    /** Between them, a wall as long as the pond beside it: the way is round its dry end, though the water is nearer. */
    private static void dryWay(GameTestHelper helper, Supplier<? extends EntityType<? extends Mob>> type) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) for (int y = 1; y < 5; y++) helper.setBlock(new BlockPos(x, y, z), y > 1 && x < 28 ? Blocks.WATER : Blocks.OBSIDIAN);
        for (int x = 28; x < 38; x++) for (int y = 5; y < 12; y++) helper.setBlock(new BlockPos(x, y, 30), Blocks.OBSIDIAN);
        Mob mob = helper.spawn(type.get(), new Vec3(34.5, 5, 22.5)), prey = prey(helper, 34.5, 5, 37.5); mob.targetSelector.removeAllGoals(goal -> true); int[] wet = {0};
        helper.onEachTick(() -> { if (mob.getTarget() != prey) mob.setTarget(prey); if (mob.isInWater()) wet[0]++; });
        helper.succeedWhen(() -> { helper.assertTrue(prey.getHealth() < 1000, "It gets to its prey"); helper.assertTrue(wet[0] == 0, "Without going round through the water: " + wet[0]); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "close_in_shore") public static void theTerrasharkKeepsToTheLand(GameTestHelper helper) { dryWay(helper, MonsterUpdate3.TERRASHARK); }
    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "close_in_shore") public static void theBogarasKeepsToTheLand(GameTestHelper helper) { dryWay(helper, UCDM.BOGARAS); }
    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "close_in_shore") public static void theBananosaurusKeepsToTheLand(GameTestHelper helper) { dryWay(helper, MonsterUpdate3.BANANOSAURUS); }
}
