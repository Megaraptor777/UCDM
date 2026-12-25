package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Chupacabra as remade in 0.70.0: its bite, its pounce, how it stalks, what it drinks and how it shuns the day. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class ChupacabraGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    private static <T extends Mob> T prey(GameTestHelper helper, EntityType<T> type, BlockPos pos, float yaw) {
        T mob = helper.spawnWithNoFreeWill(type, pos); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.setHealth(1000); turn(mob, yaw); return mob;
    }
    private static void turn(Mob mob, float yaw) { mob.setYRot(yaw); mob.setYBodyRot(yaw); mob.setYHeadRot(yaw); }
    /** One that does only what it is told, looking south (+z). */
    private static ChupacabraEntity tame(GameTestHelper helper, BlockPos pos) {
        ChupacabraEntity beast = helper.spawnWithNoFreeWill(UCDM.CHUPACABRA.get(), pos); beast.targetSelector.removeAllGoals(goal -> true); turn(beast, 0); return beast;
    }
    /** One that hunts whoever it is told to. */
    private static ChupacabraEntity hunter(GameTestHelper helper, BlockPos pos) {
        ChupacabraEntity beast = helper.spawn(UCDM.CHUPACABRA.get(), pos); beast.targetSelector.removeAllGoals(goal -> true); turn(beast, 0); return beast;
    }
    private static float lost(LivingEntity victim) { return 1000 - victim.getHealth(); }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "chupacabra_bite")
    public static void theBiteHurtsWhenTheJawsClose(GameTestHelper helper) {
        floor(helper);
        var beast = tame(helper, new BlockPos(32, 2, 30)); var pig = prey(helper, EntityType.PIG, new BlockPos(32, 2, 32), 180); var behind = prey(helper, EntityType.PIG, new BlockPos(32, 2, 28), 0);
        var kin = tame(helper, new BlockPos(33, 2, 32));
        beast.startBite(pig);
        helper.runAfterDelay(ChupacabraEntity.SNAP - 2, () -> helper.assertTrue(lost(pig) == 0, "Nothing hurts before the jaws close"));
        helper.runAfterDelay(ChupacabraEntity.SNAP + 2, () -> { helper.assertTrue(lost(pig) == 7 && lost(behind) == 0 && kin.getHealth() == 40, "Only the one in front is bitten, never its own kind: " + lost(pig) + ", " + lost(behind)); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "chupacabra_dodge")
    public static void theBiteCanBeDodged(GameTestHelper helper) {
        floor(helper);
        var beast = tame(helper, new BlockPos(32, 2, 30)); var pig = prey(helper, EntityType.PIG, new BlockPos(32, 2, 32), 180);
        beast.setTarget(pig); beast.startBite(pig);
        helper.runAfterDelay(ChupacabraEntity.COMMIT, () -> pig.moveTo(pig.getX() + 2.5, pig.getY(), pig.getZ()));
        helper.runAfterDelay(18, () -> { helper.assertTrue(lost(pig) == 0 && beast.action() == ChupacabraEntity.NONE, "A step to the side in time and it bites the air: " + lost(pig)); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "chupacabra_pounce")
    public static void thePounceBitesInTheAir(GameTestHelper helper) {
        floor(helper);
        var beast = tame(helper, new BlockPos(32, 2, 22)); var cow = prey(helper, EntityType.COW, new BlockPos(32, 2, 28), 0); beast.setHealth(20);
        beast.setTarget(cow); helper.assertTrue(beast.startPounce(cow), "Open ground, prey in sight: it pounces");
        helper.runAfterDelay(8, () -> helper.assertTrue(beast.action() == ChupacabraEntity.CROUCH && beast.onGround(), "It crouches for half a second first"));
        boolean[] skidded = {false}; helper.onEachTick(() -> skidded[0] |= beast.action() == ChupacabraEntity.SKID);
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(lost(cow) == 7 && beast.getHealth() == 23.5F, "It bit once and drank: " + lost(cow) + ", " + beast.getHealth());
            helper.assertTrue(!skidded[0] && beast.action() == ChupacabraEntity.NONE && beast.distanceTo(cow) < 3, "And came down by its side, at " + beast.distanceTo(cow)); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "chupacabra_miss")
    public static void missingLeavesItOpenForASecond(GameTestHelper helper) {
        floor(helper);
        var beast = tame(helper, new BlockPos(32, 2, 22)); var cow = prey(helper, EntityType.COW, new BlockPos(32, 2, 28), 0);
        beast.setTarget(cow); beast.startPounce(cow); int[] open = {0};
        helper.onEachTick(() -> { if (beast.action() == ChupacabraEntity.LEAP) cow.moveTo(helper.absolutePos(BlockPos.ZERO).getX() + 40.5, cow.getY(), cow.getZ()); if (beast.action() == ChupacabraEntity.SKID) open[0]++; });
        helper.runAfterDelay(70, () -> { helper.assertTrue(lost(cow) == 0 && open[0] >= 20 && open[0] <= 24, "It missed and stood open for a second: " + open[0] + " ticks"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "chupacabra_wall")
    public static void itOnlyPouncesWithAClearWay(GameTestHelper helper) {
        floor(helper);
        var beast = tame(helper, new BlockPos(32, 2, 22)); var cow = prey(helper, EntityType.COW, new BlockPos(32, 2, 28), 0);
        helper.assertTrue(beast.leapAt(cow) != null, "In the open it can");
        for (int x = 28; x < 37; x++) for (int y = 2; y < 9; y++) if (y != 3) helper.setBlock(new BlockPos(x, y, 25), Blocks.STONE);   // a slit to see through
        helper.assertTrue(beast.leapAt(cow) == null, "Not through a wall it can only see past");
        var far = prey(helper, EntityType.COW, new BlockPos(32, 2, 10), 0); helper.assertTrue(beast.leapAt(far) == null, "Nor from twelve blocks away");
        helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "chupacabra_stalk")
    public static void itStalksUntilItIsSeen(GameTestHelper helper) {
        floor(helper);
        var beast = hunter(helper, new BlockPos(32, 2, 12)); var cow = prey(helper, EntityType.COW, new BlockPos(32, 2, 28), 0); beast.setTarget(cow); double from = beast.getZ();
        helper.runAfterDelay(20, () -> helper.assertTrue(beast.stalking() && beast.getAmbientSound() == null && beast.getZ() - from > 0.8 && beast.getZ() - from < 4, "Behind its prey it creeps, silent: " + (beast.getZ() - from)));
        double[] at = {0};
        helper.runAfterDelay(22, () -> { turn(cow, 180); at[0] = beast.getZ(); });
        helper.runAfterDelay(30, () -> helper.assertTrue(!beast.stalking(), "Looked at, it stops hiding"));
        helper.runAfterDelay(42, () -> { helper.assertTrue(beast.getZ() - at[0] > 3.5, "and runs: " + (beast.getZ() - at[0])); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "chupacabra_blood")
    public static void itOnlyDrinksWhereThereIsBlood(GameTestHelper helper) {
        floor(helper);
        int x = 8;
        for (var type : java.util.List.of(EntityType.IRON_GOLEM, EntityType.SKELETON, EntityType.SNOW_GOLEM, UCDM.REPOLHISO.get(), MonsterUpdate4.APPLENITE.get(), UCDM.NEXUS_DRONE.get())) {
            var beast = tame(helper, new BlockPos(x, 2, 20)); beast.setHealth(10); var victim = prey(helper, (EntityType<? extends Mob>) type, new BlockPos(x, 2, 23), 0);
            helper.assertTrue(!MonsterUpdate.hasBlood(victim) && beast.doHurtTarget(victim) && beast.getHealth() == 10, "Nothing to drink in " + EntityType.getKey(type)); x += 8;
        }
        var beast = tame(helper, new BlockPos(8, 2, 40)); beast.setHealth(10); var villager = prey(helper, EntityType.VILLAGER, new BlockPos(8, 2, 43), 0);
        helper.assertTrue(beast.doHurtTarget(villager) && beast.getHealth() == 13.5F, "A villager has blood: " + beast.getHealth());
        helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "chupacabra_drink")
    public static void itStopsToDrinkFromAnAnimalItKilled(GameTestHelper helper) {
        floor(helper);
        var beast = tame(helper, new BlockPos(32, 2, 30)); var pig = prey(helper, EntityType.PIG, new BlockPos(32, 2, 32), 180); pig.setHealth(5); beast.setTarget(pig); beast.startBite(pig);
        int[] drank = {0}; helper.onEachTick(() -> { if (beast.action() == ChupacabraEntity.DRINK) drank[0]++; });
        var zombie = tame(helper, new BlockPos(10, 2, 10)); var other = prey(helper, EntityType.ZOMBIE, new BlockPos(10, 2, 12), 180); other.setHealth(3); zombie.startBite(other);
        helper.runAfterDelay(75, () -> { helper.assertTrue(!pig.isAlive() && drank[0] >= 38 && drank[0] <= 42, "Two seconds over the animal: " + drank[0]); helper.assertTrue(!other.isAlive() && zombie.action() == ChupacabraEntity.NONE, "None over a zombie"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "chupacabra_day")
    public static void byDayItRunsForTheShade(GameTestHelper helper) {
        floor(helper); helper.setDayTime(1000);
        for (int x = 36; x < 43; x++) for (int z = 28; z < 35; z++) helper.setBlock(new BlockPos(x, 6, z), Blocks.STONE);
        var beast = hunter(helper, new BlockPos(28, 2, 31)); var cow = prey(helper, EntityType.COW, new BlockPos(20, 2, 31), 0);
        helper.succeedWhen(() -> { helper.assertTrue(!beast.inSun() && !helper.getLevel().canSeeSky(beast.blockPosition()), "Out of the sun, under the roof"); helper.assertTrue(lost(cow) == 0 && beast.getTarget() == null, "and it hunts nobody out in the open"); });
    }
}
