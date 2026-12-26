package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.item.GreensBrothItem;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Snakarrot's strike and its venom, its body, its leaves and the broth they make. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SnakarrotGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 40; x++) for (int z = 1; z < 40; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    private static SnakarrotEntity snake(GameTestHelper helper, int x, int z, boolean free) {
        SnakarrotEntity snake = free ? helper.spawn(MonsterUpdate5.SNAKARROT.get(), new BlockPos(x, 2, z)) : helper.spawnWithNoFreeWill(MonsterUpdate5.SNAKARROT.get(), new BlockPos(x, 2, z));
        snake.setYRot(0); snake.setYBodyRot(0); snake.setYHeadRot(0); return snake;
    }
    /** Still, and hard to kill. */
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, double x, double y, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); mob.setHealth(200); return mob;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "snakarrot_strike")
    public static void itBitesOnlyWhenItsMouthCloses(GameTestHelper helper) {
        floor(helper);
        SnakarrotEntity snake = snake(helper, 20, 10, false); Mob pig = victim(helper, EntityType.PIG, 20.5, 2, 14), beside = victim(helper, EntityType.PIG, 22.8, 2, 11);
        snake.setTarget(pig); snake.startStrike(pig, false); helper.runAfterDelay(3, () -> snake.setTarget(beside));
        helper.runAfterDelay(SnakarrotEntity.SNAP - 2, () -> helper.assertTrue(pig.getHealth() == 200, "Nothing hurts before its mouth closes"));
        helper.runAfterDelay(SnakarrotEntity.SNAP + 3, () -> {
            helper.assertTrue(pig.getHealth() == 189 && !pig.hasEffect(MobEffects.POISON), "The bite takes 11 and, with no venom shown, does not poison: " + pig.getHealth());
            helper.assertTrue(beside.getHealth() == 200, "Who is not where its mouth goes is not hurt"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "snakarrot_dodge")
    public static void steppingAsideDodgesTheStrike(GameTestHelper helper) {
        floor(helper);
        SnakarrotEntity snake = snake(helper, 20, 10, false); Mob pig = victim(helper, EntityType.PIG, 20.5, 2, 13.5);
        snake.setTarget(pig); snake.startStrike(pig, true);
        helper.runAfterDelay(SnakarrotEntity.COMMIT + 1, () -> pig.setPos(pig.getX() + 2, pig.getY(), pig.getZ()));
        helper.runAfterDelay(SnakarrotEntity.SNAP + 4, () -> { helper.assertTrue(pig.getHealth() == 200 && !pig.hasEffect(MobEffects.POISON), "Two blocks aside, nobody is bitten"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "snakarrot_venom")
    public static void venomShowsBeforeItIsFeltAndItStrikesAbove(GameTestHelper helper) {
        floor(helper);
        SnakarrotEntity snake = snake(helper, 20, 10, false); Mob pig = victim(helper, EntityType.PIG, 20.5, 4.2, 13); pig.setNoGravity(true);
        snake.setTarget(pig); snake.startStrike(pig, true);
        helper.runAfterDelay(4, () -> helper.assertTrue(snake.action() == SnakarrotEntity.VENOM_STRIKE, "A venomous strike shows as it begins"));
        helper.runAfterDelay(SnakarrotEntity.SNAP + 3, () -> {
            var poison = pig.getEffect(MobEffects.POISON);
            helper.assertTrue(pig.getHealth() <= 189 && poison != null && poison.getAmplifier() == 1 && poison.getDuration() > 120, "It reaches prey above the ground and poisons it: Poison II for 7 s"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "snakarrot_hunt")
    public static void itGoesAfterItsPreyAndBitesIt(GameTestHelper helper) {
        floor(helper);
        SnakarrotEntity snake = snake(helper, 20, 8, true); Mob golem = victim(helper, EntityType.IRON_GOLEM, 20.5, 2, 24); snake.setTarget(golem);
        helper.succeedWhen(() -> helper.assertTrue(golem.getHealth() < 200 && snake.isAggressive(), "It gets there and bites, health " + golem.getHealth()));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "snakarrot_body")
    public static void itsBodyGoesWhereItsHeadWentAndCanBeHurt(GameTestHelper helper) {
        floor(helper);
        for (int x = 1; x < 40; x++) for (int z = 20; z < 40; z++) helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);   // a step up
        SnakarrotEntity snake = snake(helper, 10, 12, true); snake.goalSelector.removeAllGoals(goal -> true); snake.targetSelector.removeAllGoals(goal -> true);
        Vec3 corner = helper.absoluteVec(new Vec3(20.5, 2, 12.5)), end = helper.absoluteVec(new Vec3(20.5, 3, 24.5)); double low = snake.getY();
        helper.onEachTick(() -> { if (snake.tickCount % 5 == 0) { Vec3 to = snake.getX() < corner.x - 1.5 ? corner : end; snake.getNavigation().moveTo(to.x, to.y, to.z, 1); } });
        helper.succeedWhen(() -> {
            helper.assertTrue(snake.position().distanceTo(end) < 1.5, "It gets there");
            Vec3 first = snake.body.joint(1), tail = snake.body.joint(SnakarrotEntity.SEGMENTS.length);
            helper.assertTrue(Math.abs(first.y - low - 1) < 0.1 && Math.abs(tail.y - low) < 0.25, "The front of its body is on the step, its tail still below: " + (first.y - low) + ", " + (tail.y - low));
            helper.assertTrue(tail.distanceTo(end) > 3.5, "Its body lies behind it");
            Vec3[] joints = snake.body.joints(1);
            for (int i = 1; i < joints.length; i++) helper.assertTrue(Math.abs(joints[i].distanceTo(joints[i - 1]) - SnakarrotEntity.SEGMENTS[i - 1]) < 0.02, "No segment stretches: " + i);
            float health = snake.getHealth(); Entity last = snake.getParts()[snake.getParts().length - 1];
            helper.assertTrue(last.distanceTo(snake) > 3 && last.hurt(helper.getLevel().damageSources().generic(), 5) && snake.getHealth() == health - 5, "A blow to its tail hurts it");
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "snakarrot_death")
    public static void itCoilsUpAsItDies(GameTestHelper helper) {
        floor(helper);
        SnakarrotEntity snake = snake(helper, 20, 10, false); helper.runAfterDelay(2, snake::kill);
        helper.runAfterDelay(2 + SnakarrotEntity.DEATH_TICKS - 4, () -> helper.assertTrue(!snake.isRemoved(), "It has the time to fall and coil up"));
        helper.runAfterDelay(2 + SnakarrotEntity.DEATH_TICKS + 4, () -> { helper.assertTrue(snake.isRemoved(), "and then is gone"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "snakarrot_drops")
    public static void itsLeavesMakeABrothThatWardsOffPoison(GameTestHelper helper) {
        floor(helper);
        for (int i = 0; i < 12; i++) snake(helper, 4 + 10 * (i % 4), 6 + 12 * (i / 4), false).kill();
        helper.runAfterDelay(2, () -> {
            int greens = drops(helper, UCDM.SNAKARROT_GREENS.get()), carrots = drops(helper, Items.CARROT);
            helper.assertTrue(greens >= 12 && greens <= 24 && carrots >= 24, "One or two greens each, and its carrots: " + greens + ", " + carrots + " from 12");
            var grid = CraftingInput.of(2, 2, List.of(new ItemStack(UCDM.SNAKARROT_GREENS.get()), new ItemStack(Items.CARROT), new ItemStack(Items.BOWL), ItemStack.EMPTY));
            ItemStack broth = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel()).map(recipe -> recipe.value().assemble(grid, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
            helper.assertTrue(broth.is(UCDM.GREENS_BROTH.get()) && broth.getCount() == 1, "Greens, a carrot and a bowl make the broth");
            Player player = helper.makeMockPlayer(GameType.SURVIVAL); player.addEffect(new MobEffectInstance(MobEffects.POISON, 400, 1)); player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 400));
            helper.assertTrue(player.hasEffect(MobEffects.POISON), "Poisoned at first");
            ItemStack left = broth.finishUsingItem(helper.getLevel(), player);
            helper.assertTrue(left.is(Items.BOWL) && !player.hasEffect(MobEffects.POISON) && player.hasEffect(MobEffects.WEAKNESS), "The broth cures poison, and only that, and leaves the bowl");
            helper.assertTrue(player.hasEffect(UCDM.ANTIDOTE) && player.getEffect(UCDM.ANTIDOTE).getDuration() == GreensBrothItem.WARD_TICKS && GreensBrothItem.WARD_TICKS == 2400, "It lasts two minutes");
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 400, 1)); helper.assertTrue(!player.hasEffect(MobEffects.POISON), "No poison takes hold meanwhile");
            player.removeEffect(UCDM.ANTIDOTE); player.addEffect(new MobEffectInstance(MobEffects.POISON, 400, 1)); helper.assertTrue(player.hasEffect(MobEffects.POISON), "It does again afterwards");
            helper.succeed();
        });
    }
    private static int drops(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), Entity::isAlive).stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }
}
