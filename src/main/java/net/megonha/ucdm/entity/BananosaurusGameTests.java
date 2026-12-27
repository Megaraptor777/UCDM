package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Bananosaurus's bite, its tail, its roar, its rest by the sea, its swimming, how it is bribed, and the shake made of its spine. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class BananosaurusGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 50; x++) for (int z = 1; z < 50; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    private static BananosaurusEntity dino(GameTestHelper helper, int x, int y, int z, boolean free) {
        BananosaurusEntity dino = free ? helper.spawn(MonsterUpdate3.BANANOSAURUS.get(), new BlockPos(x, y, z)) : helper.spawnWithNoFreeWill(MonsterUpdate3.BANANOSAURUS.get(), new BlockPos(x, y, z));
        if (!free) dino.targetSelector.removeAllGoals(goal -> true);   // or it might take a cow for its prey
        dino.setYRot(0); dino.setYBodyRot(0); dino.setYHeadRot(0); return dino;
    }
    /** Still, hard to kill, and after it. */
    private static Mob foe(GameTestHelper helper, BananosaurusEntity dino, double x, double z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(x, 2, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); mob.getAttribute(Attributes.ARMOR).setBaseValue(0); mob.setHealth(200); mob.setTarget(dino); return mob;
    }
    private static void is(GameTestHelper helper, double real, double wanted, double off, String what) { helper.assertTrue(Math.abs(real - wanted) <= off, what + ": " + real + ", not " + wanted); }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "banana_bite")
    public static void itBitesWhenTheJawsClose(GameTestHelper helper) {
        floor(helper); BananosaurusEntity dino = dino(helper, 20, 2, 10, false); Mob foe = foe(helper, dino, 20.5, 15.5);
        dino.setTarget(foe); dino.startBite(foe);
        helper.runAfterDelay(BananosaurusEntity.CLOSE - 2, () -> is(helper, foe.getHealth(), 200, 0, "Nothing hurts before the jaws close"));
        helper.runAfterDelay(BananosaurusEntity.CLOSE + 3, () -> { is(helper, foe.getHealth(), 180, 0.01, "The bite takes 20"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "banana_dodge")
    public static void steppingAsideDodgesTheBite(GameTestHelper helper) {
        floor(helper); BananosaurusEntity dino = dino(helper, 20, 2, 10, false); Mob foe = foe(helper, dino, 20.5, 15.5);
        dino.setTarget(foe); dino.startBite(foe);
        helper.runAfterDelay(BananosaurusEntity.COMMIT + 1, () -> foe.setPos(foe.getX() + 5, foe.getY(), foe.getZ()));
        helper.runAfterDelay(BananosaurusEntity.CLOSE + 4, () -> { is(helper, foe.getHealth(), 200, 0, "Out of its way, nobody is bitten"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "banana_sweep")
    public static void theTailHitsEachAsItPasses(GameTestHelper helper) {
        floor(helper); BananosaurusEntity dino = dino(helper, 20, 2, 20, false);
        Mob front = foe(helper, dino, 20.5, 24.5);
        helper.assertTrue(!dino.surrounded(), "One enemy ahead does not surround it");
        Mob left = foe(helper, dino, 24.5, 20.5);   // facing south, its left is east
        helper.assertTrue(dino.surrounded(), "Two do");
        Mob right = foe(helper, dino, 16.5, 20.5), cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(17.5, 2, 23.5));
        List<Mob> foes = List.of(left, front, right); int[] when = new int[3], t = {0};
        dino.act(BananosaurusEntity.SWEEP);
        helper.onEachTick(() -> { t[0]++; for (int i = 0; i < 3; i++) if (when[i] == 0 && foes.get(i).getHealth() < 200) when[i] = t[0]; });
        helper.runAfterDelay(BananosaurusEntity.LASTS[BananosaurusEntity.SWEEP] + 2, () -> {
            for (Mob foe : foes) is(helper, foe.getHealth(), 200 - BananosaurusEntity.SWEEP_DAMAGE - 2, 2.01, "Each is hit once (and falls)");
            helper.assertTrue(when[0] < when[1] && when[1] < when[2], "One after another, as the tail goes round: " + when[0] + " " + when[1] + " " + when[2]);
            helper.assertTrue(cow.getHealth() == cow.getMaxHealth() && dino.action() == BananosaurusEntity.NONE, "And nobody who has nothing to do with it");
            helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "banana_behind")
    public static void whoeverIsBehindMeetsTheTail(GameTestHelper helper) {
        floor(helper); BananosaurusEntity dino = dino(helper, 20, 2, 20, false); foe(helper, dino, 20.5, 16);
        helper.assertTrue(dino.surrounded(), "One enemy at its back is enough"); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "banana_roar")
    public static void itsRoarScaresTheAnimals(GameTestHelper helper) {
        floor(helper); BananosaurusEntity dino = dino(helper, 25, 2, 25, false); Mob cow = helper.spawn(EntityType.COW, new BlockPos(25, 2, 32)); cow.goalSelector.removeAllGoals(goal -> true);
        double before = cow.distanceTo(dino); dino.act(BananosaurusEntity.ROAR);
        helper.succeedWhen(() -> helper.assertTrue(cow.distanceTo(dino) > before + 2, "The cow runs away: " + cow.distanceTo(dino)));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 500, batch = "banana_bribe")
    public static void bananasMakeItForgive(GameTestHelper helper) {
        floor(helper); BananosaurusEntity dino = dino(helper, 20, 2, 10, true); dino.targetSelector.removeAllGoals(goal -> !(goal instanceof HurtByTargetGoal));
        var player = helper.makeMockPlayer(GameType.SURVIVAL); player.setPos(helper.absoluteVec(new Vec3(20.5, 2, 33.5)));
        Vec3 at = helper.absoluteVec(new Vec3(26.5, 2.2, 16.5)); ItemEntity bananas = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(MonsterUpdate3.BANANA.get(), 4), 0, 0, 0);
        bananas.setThrower(player); bananas.setPickUpDelay(600);
        helper.runAfterDelay(5, () -> { dino.hurt(helper.getLevel().damageSources().playerAttack(player), 1); helper.getLevel().addFreshEntity(bananas); });
        helper.runAfterDelay(40, () -> helper.assertTrue(dino.getTarget() == player && bananas.getItem().getCount() == 4, "Just hurt, it goes after whoever did it and does not care for them"));
        int[] calm = {0};
        helper.onEachTick(() -> {
            if (bananas.getItem().getCount() == 4) return;   // the first bite of them is the one that counts
            helper.assertTrue(++calm[0] < 2 || dino.getTarget() == null, "Once it forgives, its grudge does not come back: " + calm[0]);
        });
        helper.succeedWhen(() -> helper.assertTrue(calm[0] > 100, "It eats three of them and forgives: " + bananas.getItem().getCount()));
    }
    /** One banana after another, each a little farther than the last, so that its bites begin on odd and on even ticks alike. */
    @GameTest(template = "leap_arena", timeoutTicks = 1200, batch = "banana_enough")
    public static void withNoBananaLeftItStopsEating(GameTestHelper helper) {
        floor(helper); BananosaurusEntity dino = dino(helper, 30, 2, 30, true); dino.targetSelector.removeAllGoals(goal -> true);
        ItemEntity[] banana = {null}; int[] eaten = {0}, idle = {0};
        helper.onEachTick(() -> {
            if (banana[0] != null && banana[0].isAlive()) { idle[0] = 0; return; }
            helper.assertTrue(++idle[0] < 60 || dino.action() != BananosaurusEntity.EAT, "It goes on eating with nothing to eat, after " + eaten[0]);
            if (banana[0] != null && idle[0] < 70 || eaten[0] == 6) return;
            Vec3 at = dino.position().add(Vec3.directionFromRotation(0, dino.yBodyRot + 9 * eaten[0]).scale(6 + 0.37 * eaten[0]++));
            banana[0] = new ItemEntity(helper.getLevel(), at.x, at.y + 0.2, at.z, new ItemStack(MonsterUpdate3.BANANA.get()), 0, 0, 0); helper.getLevel().addFreshEntity(banana[0]);
        });
        helper.succeedWhen(() -> helper.assertTrue(eaten[0] == 6 && idle[0] > 70, "It eats six: " + eaten[0]));
    }

    private static void sea(GameTestHelper helper, int deep) {
        for (int x = 1; x < 60; x++) for (int z = 1; z < 60; z++) for (int y = 1; y <= 1 + deep; y++) helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), (y > 1 && z < 32 && z > 1 && x > 1 && x < 59 ? Blocks.WATER : Blocks.SANDSTONE).defaultBlockState(), Block.UPDATE_CLIENTS);
    }
    @GameTest(template = "leap_arena", timeoutTicks = 3000, skyAccess = true, batch = "banana_sleep")
    public static void atNightItSleepsByTheSea(GameTestHelper helper) {
        sea(helper, 4); long before = helper.getLevel().getDayTime(); helper.getLevel().setDayTime(15000);
        BananosaurusEntity dino = dino(helper, 30, 6, 48, true); boolean[] done = {false};
        helper.succeedWhen(() -> {
            if (!done[0]) {
                helper.assertTrue(dino.asleep(), "Still awake: " + dino.action() + " at " + helper.relativeVec(dino.position()));
                Vec3 at = helper.relativeVec(dino.position()); helper.assertTrue(at.z < 42 && Math.cos(Math.toRadians(dino.yBodyRot)) < 0.2, "By the sea and facing it: " + at + " " + dino.yBodyRot);
                done[0] = true; dino.hurt(helper.getLevel().damageSources().generic(), 1); helper.getLevel().setDayTime(before); helper.assertTrue(dino.action() == BananosaurusEntity.RISE, "A blow wakes it");
            }
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "banana_swim")
    public static void itSwimsLowAndCatchesFish(GameTestHelper helper) {
        sea(helper, 7); BananosaurusEntity dino = dino(helper, 30, 3, 16, true); dino.targetSelector.removeAllGoals(goal -> true); double surface = helper.absolutePos(new BlockPos(0, 9, 0)).getY() - 0.11;
        helper.runAfterDelay(80, () -> {
            is(helper, surface - dino.getY(), BananosaurusEntity.FLOAT_DEPTH, 0.35, "Its back is under the water, its sail out of it");
            Mob cod = helper.spawnWithNoFreeWill(EntityType.COD, new Vec3(16.5, 4, 14.5)); cod.setNoGravity(true); dino.setTarget(cod);
            helper.succeedWhen(() -> helper.assertTrue(cod.isDeadOrDying(), "It gets to the fish: " + dino.distanceTo(cod)));
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "banana_shake")
    public static void theShakeHealsButNotOnFire(GameTestHelper helper) {
        floor(helper); Mob pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(10, 2, 10)); pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); pig.setHealth(50);
        var input = CraftingInput.of(2, 2, List.of(new ItemStack(UCDM.SAIL_SPINE.get()), new ItemStack(MonsterUpdate3.BANANA.get()), new ItemStack(Items.MILK_BUCKET), new ItemStack(Items.GLASS_BOTTLE)));
        var made = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow().value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(made.is(UCDM.BANANA_SHAKE.get()), "A spine, a banana, milk and a bottle make the shake: " + made);
        MobEffectInstance vigor = made.getFoodProperties(null).effects().getFirst().effect(); helper.assertTrue(vigor.getDuration() == 1200, "For a minute"); pig.addEffect(vigor);
        float[] burnt = {0};
        helper.runAfterDelay(41, () -> { is(helper, pig.getHealth(), 52, 0.51, "It heals one a second"); pig.igniteForSeconds(1); pig.invulnerableTime = 0; });
        helper.runAfterDelay(75, () -> { burnt[0] = pig.getHealth(); helper.assertTrue(!pig.isOnFire(), "The fire is out"); });
        helper.runAfterDelay(110, () -> { helper.assertTrue(pig.getHealth() <= burnt[0], "Burnt, it does not heal for a while"); helper.succeed(); });
    }
}
