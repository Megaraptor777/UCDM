package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.item.StuffedCrabItem;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Turcrab's pinch, theft and jet, how it circles, swims and stops at a ledge, its young, its body and what is cooked with it. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class TurcrabGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    private static TurcrabEntity crab(GameTestHelper helper, double x, double y, double z, boolean free) {
        TurcrabEntity crab = free ? helper.spawn(MonsterUpdate11.TURCRAB.get(), new Vec3(x, y, z)) : helper.spawnWithNoFreeWill(MonsterUpdate11.TURCRAB.get(), new Vec3(x, y, z));
        crab.targetSelector.removeAllGoals(goal -> true); crab.setYRot(0); crab.setYBodyRot(0); crab.setYHeadRot(0); return crab;
    }
    private static void noJet(TurcrabEntity crab) { var tag = new net.minecraft.nbt.CompoundTag(); crab.saveWithoutId(tag); tag.putInt("UcdmJetCooldown", 9999); crab.readAdditionalSaveData(tag); }
    /** Still, and hard to kill. */
    private static Mob victim(GameTestHelper helper, double x, double y, double z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); mob.setHealth(500); return mob;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "turcrab_pinch")
    public static void thePincerOnlyHurtsAsItShuts(GameTestHelper helper) {
        floor(helper);
        TurcrabEntity one = crab(helper, 10.5, 2, 10.5, false), other = crab(helper, 30.5, 2, 10.5, false); Mob stays = victim(helper, 10.5, 2, 12.5), leaves = victim(helper, 30.5, 2, 12.5);
        one.startPinch(stays, TurcrabEntity.PINCH_RIGHT); other.startPinch(leaves, TurcrabEntity.PINCH_LEFT);
        helper.runAfterDelay(TurcrabEntity.SNAP - 2, () -> {
            helper.assertTrue(stays.getHealth() == 500 && leaves.getHealth() == 500, "It draws back first, for half a second");
            leaves.setPos(leaves.getX() + 1.6, leaves.getY(), leaves.getZ());
        });
        helper.runAfterDelay(TurcrabEntity.SNAP + 2, () -> {
            helper.assertTrue(stays.getHealth() == 489, "It hurts as it shuts: " + stays.getHealth());
            helper.assertTrue(leaves.getHealth() == 500, "It shuts on nothing if they stepped aside: " + leaves.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "turcrab_fight")
    public static void itWalksUpPinchesAtOnceAndCirclesSideways(GameTestHelper helper) {
        floor(helper);
        TurcrabEntity crab = crab(helper, 30.5, 2, 20.5, true); noJet(crab); Mob pig = victim(helper, 30.5, 2, 32.5); crab.setTarget(pig);
        int[] pinches = {0, 0, 0}; double[] went = {0, 0}; boolean[] was = {false};
        helper.onEachTick(() -> {
            boolean pinches1 = crab.action() != TurcrabEntity.NONE; if (pinches1 && !was[0]) pinches[0]++; was[0] = pinches1;
            if (pig.getHealth() < 500 && pinches[1] == 0) { pinches[1] = crab.tickCount; helper.assertTrue(pinches[0] == 1, "Its first pinch lands on one who stands still: " + pinches[0]); }
            if (pinches[1] > 0 && !pinches1) {
                Vec3 step = crab.position().subtract(crab.xo, crab.yo, crab.zo); went[0] += Math.abs(step.dot(BodyPart.offset(crab.getYRot(), 1, 0, 0))); went[1] += Math.abs(step.dot(BodyPart.offset(crab.getYRot(), 0, 0, 1)));
                float off = Math.abs(net.minecraft.util.Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(pig.getZ() - crab.getZ(), pig.getX() - crab.getX())) - 90 - crab.getYRot())); helper.assertTrue(off < 45, "It keeps facing its foe: " + off);
            }
        });
        helper.runAfterDelay(255, () -> {
            helper.assertTrue(pig.getHealth() <= 500 - 33, "It pinches again and again: " + pig.getHealth());
            helper.assertTrue(went[0] > 2.5 && went[0] > went[1], "Between pinches it goes sideways: " + went[0] + " against " + went[1]); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "turcrab_shoots")
    public static void itPlantsItsFeetToShoot(GameTestHelper helper) {
        floor(helper);
        TurcrabEntity crab = crab(helper, 30.5, 2, 20.5, true); Mob pig = victim(helper, 30.5, 2, 29.5); crab.setTarget(pig); Vec3[] at = {null}; int[] shot = {0};
        helper.onEachTick(() -> {
            if (!crab.jets()) { at[0] = null; return; }
            shot[0]++; if (shot[0] == 5) at[0] = crab.position(); if (at[0] != null) helper.assertTrue(crab.position().distanceTo(at[0]) < 0.15, "It stays put as it shoots: " + crab.position().distanceTo(at[0]) + " zza " + crab.zza + " xxa " + crab.xxa + " nav " + crab.getNavigation().isDone() + " op " + crab.getMoveControl().hasWanted());
        });
        helper.succeedWhen(() -> helper.assertTrue(shot[0] >= TurcrabEntity.JET_TICKS && !crab.jets() && pig.getHealth() < 490, "It shoots: " + shot[0] + " " + pig.getHealth()));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "turcrab_ledge")
    public static void circlingItStaysOnItsLedge(GameTestHelper helper) {
        for (int x = 28; x < 33; x++) for (int z = 10; z < 40; z++) helper.setBlock(new BlockPos(x, 30, z), Blocks.STONE);
        TurcrabEntity crab = crab(helper, 30.5, 31, 20.5, true); noJet(crab); Mob pig = victim(helper, 30.5, 31, 24.5); crab.setTarget(pig); double y = crab.getY();
        helper.onEachTick(() -> helper.assertTrue(crab.getY() > y - 0.5, "It does not walk off the ledge as it sidles"));
        helper.runAfterDelay(55, helper::succeed);
    }

    /** Its legs count their steps backwards: that must not take its hitboxes out of the animation. */
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "turcrab_backs")
    public static void itCanBackAway(GameTestHelper helper) {
        floor(helper); TurcrabEntity crab = crab(helper, 30.5, 2, 40.5, false); float[] least = {0};
        helper.onEachTick(() -> { crab.setDeltaMovement(0, crab.getDeltaMovement().y, -0.2); crab.setYRot(0); crab.setYBodyRot(0); least[0] = Math.min(least[0], crab.stride(1)); });
        helper.runAfterDelay(60, () -> { helper.assertTrue(least[0] < -0.5F && crab.isAlive() && crab.pace(1) > 0.5F, "It walked backwards: " + least[0]); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "turcrab_grab")
    public static void itTakesTheItemAsItShutsAndThenUsesTheOtherClaw(GameTestHelper helper) {
        floor(helper);
        TurcrabEntity crab = crab(helper, 10.5, 2, 10.5, false); Player player = helper.makeMockPlayer(GameType.SURVIVAL); Vec3 at = helper.absoluteVec(new Vec3(10.5, 2, 12.5)); player.setPos(at.x, at.y, at.z);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD)); crab.startPinch(player, TurcrabEntity.GRAB);
        helper.runAfterDelay(TurcrabEntity.SNAP - 2, () -> helper.assertTrue(crab.stolen().isEmpty() && player.getMainHandItem().is(Items.DIAMOND_SWORD), "Not before its pincer shuts"));
        helper.runAfterDelay(TurcrabEntity.SNAP + 2, () -> helper.assertTrue(crab.stolen().is(Items.DIAMOND_SWORD) && player.getMainHandItem().isEmpty(), "It snatches the sword"));
        helper.runAfterDelay(TurcrabEntity.GRAB_TICKS + 4, () -> {
            helper.assertTrue(crab.action() == TurcrabEntity.NONE, "The theft is over");
            for (int i = 0; i < 12; i++) {
                crab.startPinch(player); helper.assertTrue(crab.action() == TurcrabEntity.PINCH_LEFT, "With its right claw full it pinches with the left");
                crab.startJet(player); helper.assertTrue(crab.action() == TurcrabEntity.JET_LEFT, "and shoots from it");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "turcrab_jet")
    public static void whoeverRunsAsideEscapesTheJet(GameTestHelper helper) {
        floor(helper);
        TurcrabEntity[] crabs = {crab(helper, 10.5, 2, 6.5, false), crab(helper, 25.5, 2, 6.5, false), crab(helper, 45.5, 2, 6.5, false)}; Mob[] pigs = {victim(helper, 10.5, 2, 14.5), victim(helper, 25.5, 2, 14.5), victim(helper, 45.5, 2, 14.5)};
        helper.setBlock(new BlockPos(45, 2, 11), Blocks.STONE); helper.setBlock(new BlockPos(45, 3, 11), Blocks.STONE); helper.setBlock(new BlockPos(44, 2, 11), Blocks.STONE); helper.setBlock(new BlockPos(44, 3, 11), Blocks.STONE); helper.setBlock(new BlockPos(46, 2, 11), Blocks.STONE); helper.setBlock(new BlockPos(46, 3, 11), Blocks.STONE);
        for (int i = 0; i < 3; i++) crabs[i].startJet(pigs[i]);
        helper.onEachTick(() -> { if (crabs[1].jets()) pigs[1].setPos(pigs[1].getX() + 0.21, pigs[1].getY(), pigs[1].getZ()); });   // as fast as a player walks
        helper.runAfterDelay(TurcrabEntity.JET_END + 6, () -> {
            float still = 500 - pigs[0].getHealth(), ran = 500 - pigs[1].getHealth();
            helper.assertTrue(still >= 13 && still <= 14, "1 damage every 2 ticks to one who stands still: " + still);
            helper.assertTrue(ran <= 4, "Next to nothing to one who runs aside: " + ran);
            helper.assertTrue(pigs[2].getHealth() == 500, "And nothing through a wall"); helper.assertTrue(!crabs[0].jets(), "The jet is over"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "turcrab_swim")
    public static void itSwimsUpAndDownAfterItsFoeAndOutOfTheWater(GameTestHelper helper) {
        for (int x = 9; x <= 25; x++) for (int y = 1; y < 12; y++) for (int z = 9; z <= 41; z++) helper.setBlock(new BlockPos(x, y, z), y == 1 || x == 9 || x == 25 || z == 9 || z == 41 ? Blocks.STONE : y == 11 ? Blocks.AIR : Blocks.WATER);
        TurcrabEntity crab = crab(helper, 17.5, 2, 13.5, true); noJet(crab); Mob pig = victim(helper, 17.5, 8, 34.5); pig.setNoGravity(true); pig.setNoAi(true); crab.setTarget(pig); int[] stage = {0, 0}; double[] fast = {0};
        helper.onEachTick(() -> {
            crab.setAirSupply(300); pig.setAirSupply(300); pig.setDeltaMovement(Vec3.ZERO); fast[0] = Math.max(fast[0], crab.position().distanceTo(new Vec3(crab.xo, crab.yo, crab.zo)));
            if (stage[0] == 0 && pig.getHealth() < 500) { helper.assertTrue(crab.getY() > helper.absoluteVec(new Vec3(0, 6, 0)).y, "It swims up to them: " + crab.getY()); stage[0] = 1; stage[1] = crab.tickCount; helper.assertTrue(stage[1] < 200, "Soon: " + stage[1]); helper.assertTrue(fast[0] > 0.22, "Fast: " + fast[0]); Vec3 low = helper.absoluteVec(new Vec3(17.5, 2, 16.5)); pig.setPos(low.x, low.y, low.z); pig.setHealth(500); }
            else if (stage[0] == 1 && pig.getHealth() < 500) { helper.assertTrue(crab.getY() < helper.absoluteVec(new Vec3(0, 4, 0)).y, "and down: " + crab.getY()); stage[0] = 2; crab.setTarget(null); }
            if (stage[0] == 2) { Vec3 bank = helper.absoluteVec(new Vec3(25.5, 12, 25.5)); if (crab.tickCount % 20 == 0) crab.getNavigation().stop(); crab.getMoveControl().setWantedPosition(bank.x, bank.y, bank.z, 1); }
        });
        helper.succeedWhen(() -> { helper.assertTrue(stage[0] == 2, "Stage " + stage[0] + " at " + helper.relativeVec(crab.position())); helper.assertTrue(crab.onGround() && !crab.isInWater() && crab.getY() > helper.absoluteVec(new Vec3(0, 11.5, 0)).y, "It climbs out onto the bank: " + helper.relativeVec(crab.position())); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "turcrab_young")
    public static void theYoungFleeAndTheGrownDefendThem(GameTestHelper helper) {
        floor(helper);
        TurcrabEntity young = helper.spawn(MonsterUpdate11.TURCRAB.get(), new Vec3(30.5, 2, 30.5)), grown = helper.spawn(MonsterUpdate11.TURCRAB.get(), new Vec3(34.5, 2, 30.5)); young.setBaby(true); Mob pig = victim(helper, 30.5, 2, 28.5);
        helper.runAfterDelay(2, () -> young.hurt(helper.getLevel().damageSources().mobAttack(pig), 1));
        helper.onEachTick(() -> helper.assertTrue(young.getTarget() == null && young.action() == TurcrabEntity.NONE, "A young one does not fight"));
        helper.succeedWhen(() -> { helper.assertTrue(young.distanceTo(pig) > 7, "It runs away: " + young.distanceTo(pig)); helper.assertTrue(pig.getHealth() < 500, "and the grown one defends it"); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "turcrab_body")
    public static void itsWholeBodyTakesDamageAndItDropsItsMeat(GameTestHelper helper) {
        floor(helper);
        TurcrabEntity crab = crab(helper, 30.5, 2, 30.5, false); Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.runAfterDelay(3, () -> {
            var parts = crab.getParts(); helper.assertTrue(parts.length == 4, "Its head, its claws and its tail");
            Vec3 head = parts[0].position().subtract(crab.position()), right = parts[1].position().subtract(crab.position()), left = parts[2].position().subtract(crab.position()), tail = parts[3].position().subtract(crab.position());
            helper.assertTrue(head.z > 0.6 && right.z > 0.9 && left.z > 0.9 && tail.z < -0.7 && right.x < -0.4 && left.x > 0.4, "Each where it is drawn: " + List.of(head, right, left, tail));
            for (var part : parts) { crab.invulnerableTime = 0; float before = crab.getHealth(); part.hurt(helper.getLevel().damageSources().playerAttack(player), 10); helper.assertTrue(crab.getHealth() < before, "A blow there hurts it"); }
            crab.invulnerableTime = 0; crab.hurt(helper.getLevel().damageSources().playerAttack(player), 1000);
            helper.runAfterDelay(TurcrabEntity.DEATH_TICKS - 4, () -> helper.assertTrue(!crab.isRemoved(), "It collapses before it goes"));
            helper.runAfterDelay(TurcrabEntity.DEATH_TICKS + 3, () -> {
                helper.assertTrue(crab.isRemoved(), "Then it is gone"); var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, crab.getBoundingBox().inflate(4));
                helper.assertTrue(drops.stream().filter(item -> item.getItem().is(MonsterUpdate11.TURCRAB_MEAT)).mapToInt(item -> item.getItem().getCount()).sum() >= 1 && drops.stream().anyMatch(item -> item.getItem().is(MonsterUpdate11.TURCRAB_CARAPACE)), "Its meat and its carapace"); helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "turcrab_food")
    public static void itsMeatCooksAndFillsAPieceOfItsCarapace(GameTestHelper helper) {
        var level = helper.getLevel(); var recipes = level.getRecipeManager(); var raw = new SingleRecipeInput(new ItemStack(MonsterUpdate11.TURCRAB_MEAT.get()));
        helper.assertTrue(recipes.getRecipeFor(RecipeType.SMELTING, raw, level).isPresent() && recipes.getRecipeFor(RecipeType.SMOKING, raw, level).isPresent() && recipes.getRecipeFor(RecipeType.CAMPFIRE_COOKING, raw, level).isPresent(), "It cooks in a furnace, a smoker and on a campfire");
        var grid = CraftingInput.of(3, 1, List.of(new ItemStack(Items.KELP), new ItemStack(MonsterUpdate11.COOKED_TURCRAB_MEAT.get()), new ItemStack(MonsterUpdate11.TURCRAB_CARAPACE.get())));
        ItemStack shell = recipes.getRecipeFor(RecipeType.CRAFTING, grid, level).map(recipe -> recipe.value().assemble(grid, level.registryAccess())).orElse(ItemStack.EMPTY);
        helper.assertTrue(shell.is(MonsterUpdate11.STUFFED_TURCRAB), "Kelp, its cooked meat and a piece of its carapace: " + shell);
        LivingEntity player = helper.makeMockPlayer(GameType.SURVIVAL); shell.finishUsingItem(level, player);
        for (var effect : List.of(MobEffects.WATER_BREATHING, MobEffects.DOLPHINS_GRACE)) helper.assertTrue(player.hasEffect(effect) && player.getEffect(effect).getDuration() == StuffedCrabItem.SWIM_TICKS, "Two minutes of " + effect);
        helper.succeed();
    }
}
