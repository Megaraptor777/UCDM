package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Terrashark's bite, its lunges, its frenzy, its body and what is in its belly. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class TerrasharkGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 40; x++) for (int z = 1; z < 40; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    /** A pool with its surface at the top of y = 1 + deep, and a rim of stone. */
    private static void pool(GameTestHelper helper, int deep) {
        floor(helper);
        for (int x = 10; x <= 30; x++) for (int z = 4; z <= 32; z++) for (int y = 2; y <= 1 + deep; y++)
            helper.setBlock(new BlockPos(x, y, z), x == 10 || x == 30 || z == 4 || z == 32 ? Blocks.STONE : Blocks.WATER);
    }
    private static TerrasharkEntity shark(GameTestHelper helper, int x, int y, int z, boolean free) {
        TerrasharkEntity shark = free ? helper.spawn(MonsterUpdate3.TERRASHARK.get(), new BlockPos(x, y, z)) : helper.spawnWithNoFreeWill(MonsterUpdate3.TERRASHARK.get(), new BlockPos(x, y, z));
        shark.setYRot(0); shark.setYBodyRot(0); shark.setYHeadRot(0); return shark;
    }
    /** Still, and hard to kill. */
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, int x, int y, int z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new BlockPos(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); mob.setHealth(200); return mob;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "terrashark_bite")
    public static void itBitesWhenTheJawsClose(GameTestHelper helper) {
        floor(helper);
        TerrasharkEntity shark = shark(helper, 20, 2, 10, false); Mob pig = victim(helper, EntityType.PIG, 20, 2, 13);
        shark.setTarget(pig); shark.startBite(pig);
        helper.runAfterDelay(TerrasharkEntity.SNAP - 2, () -> helper.assertTrue(pig.getHealth() == 200, "Nothing hurts before the jaws close"));
        helper.runAfterDelay(TerrasharkEntity.SNAP + 3, () -> { helper.assertTrue(pig.getHealth() == 188, "The bite takes 12, health " + pig.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "terrashark_dodge")
    public static void steppingAsideDodgesTheBite(GameTestHelper helper) {
        floor(helper);
        TerrasharkEntity shark = shark(helper, 20, 2, 10, false); Mob pig = victim(helper, EntityType.PIG, 20, 2, 13);
        shark.setTarget(pig); shark.startBite(pig);
        helper.runAfterDelay(TerrasharkEntity.COMMIT + 1, () -> pig.setPos(pig.getX() + 5, pig.getY(), pig.getZ()));
        helper.runAfterDelay(TerrasharkEntity.SNAP + 4, () -> { helper.assertTrue(pig.getHealth() == 200, "Out of its way, nobody is bitten"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "terrashark_leap")
    public static void itCrouchesBeforeItLeaps(GameTestHelper helper) {
        floor(helper);
        TerrasharkEntity shark = shark(helper, 20, 2, 8, true); Mob golem = victim(helper, EntityType.IRON_GOLEM, 20, 2, 16);
        shark.setTarget(golem); double z = shark.getZ();
        helper.runAfterDelay(2, () -> helper.assertTrue(shark.startLunge(golem), "Eight blocks away, it can lunge"));
        helper.runAfterDelay(TerrasharkEntity.CROUCH_TICKS, () -> helper.assertTrue(shark.action() == TerrasharkEntity.CROUCH && shark.onGround() && Math.abs(shark.getZ() - z) < 0.8, "It warns first, on the spot"));
        helper.runAfterDelay(TerrasharkEntity.CROUCH_TICKS + 6, () -> helper.assertTrue(shark.action() == TerrasharkEntity.LEAP && !shark.onGround() && golem.getHealth() == 200, "Then it is in the air, and nothing hurts yet: " + shark.action()));
        helper.onEachTick(() -> { if (golem.hurtTime == golem.hurtDuration && golem.hurtTime > 0) helper.assertTrue(shark.action() == TerrasharkEntity.LAND, "The leap itself gets to its prey, not a bite after it: " + shark.action()); });
        helper.succeedWhen(() -> helper.assertTrue(golem.getHealth() == 188, "The jaws close on its prey, once: health " + golem.getHealth()));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "terrashark_dart")
    public static void inWaterItCoilsAndDarts(GameTestHelper helper) {
        pool(helper, 7);
        TerrasharkEntity shark = shark(helper, 20, 4, 8, true); Mob squid = victim(helper, EntityType.SQUID, 20, 5, 16);
        shark.setTarget(squid);
        helper.runAfterDelay(2, () -> helper.assertTrue(shark.startLunge(squid), "It can lunge in water"));
        helper.runAfterDelay(2 + TerrasharkEntity.COIL_TICKS - 2, () -> helper.assertTrue(shark.action() == TerrasharkEntity.COIL && squid.getHealth() == 200, "It coils first: " + shark.action()));
        helper.succeedWhen(() -> helper.assertTrue(squid.getHealth() == 188, "It darts and bites, once: health " + squid.getHealth()));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "terrashark_fin")
    public static void itComesWithOnlyItsFinShowing(GameTestHelper helper) {
        pool(helper, 8);
        double top = helper.absolutePos(new BlockPos(20, 9, 8)).getY() + 0.89;
        TerrasharkEntity shark = shark(helper, 20, 3, 7, true); Mob squid = victim(helper, EntityType.SQUID, 20, 8, 29);
        shark.setTarget(squid); double z = shark.getZ();
        helper.onEachTick(() -> helper.assertTrue(top - shark.getY() > 1.9, "It never swims with its back out of the water: " + (top - shark.getY())));
        int[] out = {0};
        helper.onEachTick(() -> { double feet = top - shark.getY(); if (shark.getZ() - z > 3 && feet > 2.15 && feet < 2.75) out[0]++; });
        helper.succeedWhen(() -> {
            helper.assertTrue(squid.getHealth() < 200, "It gets to its prey and bites it, it is " + (shark.getZ() - z) + " blocks on");
            helper.assertTrue(out[0] > 15, "with its fin (3 blocks over its feet) out of the water most of the way, for " + out[0] + " ticks");
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "terrashark_bank")
    public static void itClimbsOutAfterItsPrey(GameTestHelper helper) {
        pool(helper, 5);
        for (int x = 4; x <= 36; x++) for (int z = 32; z <= 38; z++) for (int y = 2; y <= 6; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        TerrasharkEntity shark = shark(helper, 20, 3, 20, true); Mob golem = victim(helper, EntityType.IRON_GOLEM, 20, 7, 36);
        shark.setTarget(golem);
        helper.succeedWhen(() -> helper.assertTrue(golem.getHealth() < 200, "It gets out of the water and bites, it is at " + helper.relativeVec(shark.position())));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "terrashark_frenzy")
    public static void bloodMakesItFaster(GameTestHelper helper) {
        floor(helper);
        TerrasharkEntity shark = shark(helper, 20, 2, 8, true); Mob golem = victim(helper, EntityType.IRON_GOLEM, 20, 2, 18);
        shark.setTarget(golem);
        helper.runAfterDelay(4, () -> { helper.assertTrue(!shark.frenzied(), "Calm while its prey is healthy"); golem.setHealth(90); });
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(shark.frenzied() && Math.abs(shark.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.35 * 1.35) < 1e-3, "35% faster at the smell of blood"); golem.setHealth(200);
        });
        helper.runAfterDelay(12, () -> { helper.assertTrue(!shark.frenzied() && Math.abs(shark.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.35) < 1e-3, "and calm again after"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "terrashark_parts")
    public static void itsHeadAndItsTailFeelHits(GameTestHelper helper) {
        floor(helper);
        TerrasharkEntity shark = shark(helper, 20, 2, 20, false);
        helper.runAfterDelay(3, () -> {
            var parts = shark.getParts();
            helper.assertTrue(parts.length == 4 && parts[0].getZ() - shark.getZ() > 1.5 && parts[2].getZ() - shark.getZ() < -2, "The head is ahead of the body and the tail behind it");
            helper.assertTrue(parts[0].getBoundingBox().intersects(shark.getBoundingBox()), "with no gap between the head and the body");
            parts[2].hurt(helper.getLevel().damageSources().generic(), 10);
            helper.assertTrue(shark.getHealth() == 40, "A hit on the tail counts in full, health " + shark.getHealth());
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "terrashark_deaths")
    public static void itDiesOnLandAndInWater(GameTestHelper helper) {
        pool(helper, 6);
        TerrasharkEntity dry = shark(helper, 5, 2, 20, false), wet = shark(helper, 20, 3, 18, true); double y = wet.getY();
        helper.runAfterDelay(3, () -> { dry.kill(); wet.kill(); });
        helper.runAfterDelay(3 + TerrasharkEntity.DEATH_LAND + 3, () -> {
            helper.assertTrue(dry.isRemoved() && !dry.drowned(), "On land it is gone after falling on its side");
            helper.assertTrue(!wet.isRemoved() && wet.drowned() && wet.getY() > y + 0.3, "In water its body floats up: " + (wet.getY() - y));
        });
        helper.runAfterDelay(3 + TerrasharkEntity.DEATH_WATER + 3, () -> { helper.assertTrue(wet.isRemoved(), "and then is gone too"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "terrashark_drops")
    public static void everyOneHasDiamondFragmentsInItsBelly(GameTestHelper helper) {
        floor(helper);
        for (int i = 0; i < 12; i++) shark(helper, 4 + 10 * (i % 4), 2, 6 + 12 * (i / 4), false).kill();
        helper.runAfterDelay(2, () -> {
            var fragments = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), Entity::isAlive).stream().map(ItemEntity::getItem).filter(stack -> stack.is(UCDM.DIAMOND_FRAGMENT.get())).toList();
            int all = fragments.stream().mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(all >= 12 && all <= 36 && fragments.stream().allMatch(stack -> stack.getCount() <= 36), "One to three each, got " + all + " from 12");
            ItemStack one = new ItemStack(UCDM.DIAMOND_FRAGMENT.get()); var grid = CraftingInput.of(2, 2, List.of(one, one, one, one));
            var made = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel()).map(recipe -> recipe.value().assemble(grid, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
            helper.assertTrue(made.is(Items.DIAMOND) && made.getCount() == 1, "Four fragments make one diamond");
            helper.succeed();
        });
    }
}
