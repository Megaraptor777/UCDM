package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Ulliemurus: its neck strike and its stomp, whom they spare, its meals, rivers, the young, its hitboxes and its meat. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class UlliemurusGameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static UlliemurusEntity giant(GameTestHelper helper, BlockPos pos, boolean free) {
        UlliemurusEntity giant = free ? helper.spawn(MonsterUpdate8.ULLIEMURUS.get(), pos) : helper.spawnWithNoFreeWill(MonsterUpdate8.ULLIEMURUS.get(), pos);
        giant.setYRot(-90); giant.yBodyRot = -90; giant.yHeadRot = -90;   // facing +x
        return giant;
    }
    /** A pig of 5000 health that will not move; it takes part in the fight if it is after that giant. */
    private static Pig pig(GameTestHelper helper, BlockPos pos, UlliemurusEntity after) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000); pig.setHealth(5000); pig.setTarget(after);
        return pig;
    }
    private static float lost(Mob mob) { return mob.getMaxHealth() - mob.getHealth(); }
    private static void clear(Mob... mobs) { for (Mob mob : mobs) mob.discard(); }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "ulliemurus_strike")
    public static void neckWarnsThenHurtsOnlyWhereItPasses(GameTestHelper helper) {
        floor(helper);
        var giant = giant(helper, new BlockPos(20, 2, 32), false);
        var ahead = pig(helper, new BlockPos(32, 2, 32), giant);
        var under = pig(helper, new BlockPos(25, 2, 32), giant);
        var behind = pig(helper, new BlockPos(10, 2, 32), giant);
        var bystander = pig(helper, new BlockPos(32, 2, 35), null);
        giant.act(UlliemurusEntity.STRIKE_R);
        helper.runAfterDelay(UlliemurusEntity.SWEEP_FROM - 2, () -> helper.assertTrue(lost(ahead) == 0, "While it draws its neck back, nobody is hurt yet"));
        helper.runAfterDelay(UlliemurusEntity.STRIKE_TICKS + 4, () -> {
            helper.assertTrue(lost(ahead) == 40, "The neck hits what is in its way once, for 40; it lost " + lost(ahead));
            helper.assertTrue(lost(under) == 0 && lost(behind) == 0, "Nothing under the neck or behind it: " + lost(under) + ", " + lost(behind));
            helper.assertTrue(lost(bystander) == 0, "Whoever is not in the fight is spared");
            helper.assertTrue(giant.action() == UlliemurusEntity.NONE, "And it is over");
            clear(giant, ahead, under, behind, bystander);
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "ulliemurus_stomp")
    public static void stompWaveRunsAlongTheGround(GameTestHelper helper) {
        floor(helper);
        for (int x = 14; x <= 32; x++) for (int y = 2; y <= 4; y++) helper.setBlock(new BlockPos(x, y, 27), Blocks.STONE);
        for (int y = 2; y <= 3; y++) helper.setBlock(new BlockPos(28, y, 35), Blocks.STONE);
        for (int x = 21; x <= 24; x++) for (int z = 37; z <= 40; z++) helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        var giant = giant(helper, new BlockPos(20, 2, 32), false);
        var near = pig(helper, new BlockPos(29, 2, 32), giant);
        var step = pig(helper, new BlockPos(22, 3, 38), giant);
        var high = pig(helper, new BlockPos(28, 4, 35), giant);
        var walled = pig(helper, new BlockPos(23, 2, 25), giant);
        var far = pig(helper, new BlockPos(36, 2, 32), giant);
        var bystander = pig(helper, new BlockPos(28, 2, 29), null);
        var kin = helper.spawnWithNoFreeWill(MonsterUpdate8.ULLIEMURUS.get(), new BlockPos(14, 2, 39));
        giant.act(UlliemurusEntity.STOMP);
        helper.runAfterDelay(UlliemurusEntity.STOMP_HIT - 2, () -> helper.assertTrue(lost(near) == 0, "Rearing up hurts nobody"));
        helper.runAfterDelay(UlliemurusEntity.STOMP_HIT + 14, () -> {
            helper.assertTrue(lost(near) == UlliemurusEntity.STOMP_DAMAGE && lost(step) == UlliemurusEntity.STOMP_DAMAGE, "50 to whoever the wave reaches, over a step too; " + lost(near) + ", " + lost(step));
            helper.assertTrue(lost(high) == 0, "It passes under whoever is above the ground");
            helper.assertTrue(lost(walled) == 0, "A wall stops it");
            helper.assertTrue(lost(far) == 0, "It dies out 9 blocks away");
            helper.assertTrue(lost(bystander) == 0 && lost(kin) == 0, "Bystanders and its own kind are spared");
            clear(giant, near, step, high, walled, far, bystander, kin);
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 500, batch = "ulliemurus_fight")
    public static void provokedItWalksUpAndStrikes(GameTestHelper helper) {
        floor(helper);
        var giant = giant(helper, new BlockPos(14, 2, 32), true);
        var pig = pig(helper, new BlockPos(44, 2, 32), null);
        giant.hurt(helper.getLevel().damageSources().mobAttack(pig), 20);
        helper.succeedWhen(() -> {
            helper.assertTrue(lost(pig) >= 40, "It goes after whoever hurt it and strikes it: " + lost(pig));
            clear(giant, pig);
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 600, batch = "ulliemurus_browse")
    public static void itBendsDownToLowLeaves(GameTestHelper helper) {
        floor(helper);
        for (int y = 2; y <= 5; y++) helper.setBlock(new BlockPos(40, y, 32), Blocks.OAK_LOG);
        for (int x = 39; x <= 41; x++) for (int z = 31; z <= 33; z++) for (int y = 5; y <= 6; y++) if (x != 40 || z != 32 || y > 5) helper.setBlock(new BlockPos(x, y, z), Blocks.OAK_LEAVES);
        var giant = giant(helper, new BlockPos(16, 2, 32), true);
        giant.setHealth(400); giant.hungry = true;
        var leaves = giant.findLeaves();
        helper.assertTrue(leaves == null, "Those leaves are too far to notice");
        giant.moveTo(helper.absoluteVec(new Vec3(26, 2, 32)));
        leaves = giant.findLeaves();
        helper.assertTrue(leaves != null && giant.neckFor(leaves.getY() + 0.5 - giant.getY()) < -0.4F, "Low leaves are within its reach, with its neck down");
        helper.assertTrue(giant.neckFor(17.5) > 0 && Float.isNaN(giant.neckFor(24)), "High ones too, up to a point");
        BlockPos eaten = leaves;
        helper.succeedWhen(() -> {
            helper.assertTrue(giant.isBrowsing() && giant.getHealth() >= 409, "It walks up to them, eats and gets better: " + giant.getHealth());
            helper.assertTrue(helper.getLevel().getBlockState(eaten).is(Blocks.OAK_LEAVES), "The tree keeps its leaves");
            clear(giant);
        });
    }

    /** Two of them walking up to low leaves; it happens to each as its goal runs, before a tick that checks the goal and before one that does not. */
    private static void whileWalkingToLeaves(GameTestHelper helper, int wait, java.util.function.BiConsumer<UlliemurusEntity, BlockPos> what) {
        floor(helper);
        var giants = new UlliemurusEntity[2];
        var meals = new BlockPos[2];
        var since = new int[]{-1, -1};
        for (int i = 0; i < 2; i++) {
            BlockPos leaves = new BlockPos(39, 5, 16 + 32 * i);
            helper.setBlock(leaves, Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
            meals[i] = helper.absolutePos(leaves);
            giants[i] = giant(helper, new BlockPos(23, 2, 16 + 32 * i), true);
            giants[i].hungry = true;
        }
        helper.onEachTick(() -> {
            for (int i = 0; i < 2; i++) {
                if (since[i] >= 0) since[i]++;
                else if (!giants[i].hungry && !giants[i].isBrowsing() && (giants[i].tickCount + giants[i].getId()) % 2 == i) { what.accept(giants[i], meals[i]); since[i] = 0; }
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(since[0] > wait && since[1] > wait, "Not yet");
            helper.assertTrue(giants[0].isAlive() && giants[1].isAlive() && !giants[0].isBrowsing() && !giants[1].isBrowsing(), "They are done with it");
            clear(giants);
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "ulliemurus_full")
    public static void itFinishesItsMeal(GameTestHelper helper) {
        whileWalkingToLeaves(helper, UlliemurusEntity.BROWSE_TICKS + 4, UlliemurusEntity::browse);
    }
    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "ulliemurus_out_of_reach")
    public static void itGivesUpOnLeavesOutOfReach(GameTestHelper helper) {
        whileWalkingToLeaves(helper, 4, (giant, leaves) -> giant.setPos(giant.getX(), giant.getY() + 12, giant.getZ()));
    }

    /** A river 6 blocks deep between two gentle banks. */
    @GameTest(template = "leap_arena", timeoutTicks = 700, batch = "ulliemurus_river")
    public static void itWadesAcrossARiver(GameTestHelper helper) {
        floor(helper);
        for (int x = 1; x < 63; x++) {
            int ground = Math.min(7, 1 + Math.max(0, Math.max((22 - x) / 2, (x - 42) / 2)));
            for (int z = 20; z <= 44; z++) for (int y = 2; y <= 14; y++) {
                boolean bank = y <= ground || z == 20 || z == 44;   // walled in, or it would go round
                if (bank || y <= 6) helper.setBlock(new BlockPos(x, y, z), bank ? Blocks.STONE : Blocks.WATER);
            }
        }
        var giant = giant(helper, new BlockPos(7, 8, 32), true);
        double bank = giant.getY(), beyond = helper.absoluteVec(new Vec3(54, 0, 0)).x;
        double[] deepest = {bank};
        Vec3 to = helper.absoluteVec(new Vec3(58, 8, 32));
        helper.onEachTick(() -> {
            if (giant.isRemoved()) return;
            deepest[0] = Math.min(deepest[0], giant.getY());
            if (giant.getNavigation().isDone()) giant.getNavigation().moveTo(to.x, to.y, to.z, 1.2);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(giant.getX() > beyond, "It gets to the other side; it is at " + helper.relativeVec(giant.position()));
            helper.assertTrue(bank - deepest[0] > 5, "Walking on the bottom, not hopping on the surface: " + (bank - deepest[0]));
            clear(giant);
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "ulliemurus_young")
    public static void aHurtYoungOneRunsToTheAdults(GameTestHelper helper) {
        floor(helper);
        var adult = giant(helper, new BlockPos(44, 2, 32), false);
        var young = giant(helper, new BlockPos(24, 2, 32), true);
        young.setBaby(true);
        var pig = pig(helper, new BlockPos(18, 2, 32), null);
        young.hurt(helper.getLevel().damageSources().mobAttack(pig), 5);
        helper.succeedWhen(() -> {
            helper.assertTrue(adult.getTarget() == pig, "The adult turns on the attacker");
            helper.assertTrue(young.getTarget() == null, "The young one does not");
            helper.assertTrue(young.getX() > adult.getX() - 4, "It runs behind the adult: " + helper.relativeVec(young.position()));
            clear(adult, young, pig);
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "ulliemurus_parts")
    public static void itsNeckHeadAndTailCanBeHit(GameTestHelper helper) {
        floor(helper);
        var giant = giant(helper, new BlockPos(30, 2, 32), false);
        helper.runAfterDelay(3, () -> {
            var parts = giant.getParts();
            Vec3 head = parts[0].getBoundingBox().getCenter().subtract(giant.position()), tail = parts[8].getBoundingBox().getCenter().subtract(giant.position());
            helper.assertTrue(head.y > 14 && head.x > 8 && tail.x < -9, "The head is up in front, the tail behind: " + head + ", " + tail);
            helper.assertTrue(parts[0].hurt(helper.getLevel().damageSources().generic(), 30) && lost(giant) > 0, "Hitting the head hurts it");
            clear(giant);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "ulliemurus_meat")
    public static void itsMeatCooksIntoAFeast(GameTestHelper helper) {
        var level = helper.getLevel();
        var raw = new ItemStack(MonsterUpdate8.ULLIEMURUS_MEAT.get());
        for (var type : List.of(RecipeType.SMELTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING))
            helper.assertTrue(level.getRecipeManager().getRecipeFor(type, new SingleRecipeInput(raw), level).map(r -> r.value().getResultItem(level.registryAccess()).is(MonsterUpdate8.COOKED_ULLIEMURUS_MEAT.get())).orElse(false), "It cooks by " + type);
        helper.assertTrue(new ItemStack(MonsterUpdate8.COOKED_ULLIEMURUS_MEAT.get()).get(DataComponents.FOOD).nutrition() == 14, "Cooked, it fills 7 of the 10 drumsticks");
        var giant = helper.spawnWithNoFreeWill(MonsterUpdate8.ULLIEMURUS.get(), new BlockPos(1, 2, 1));
        var table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "entities/ulliemurus")));
        var params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, giant).withParameter(LootContextParams.ORIGIN, giant.position()).withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic()).create(LootContextParamSets.ENTITY);
        helper.assertTrue(table.getRandomItems(params).stream().anyMatch(s -> s.is(MonsterUpdate8.ULLIEMURUS_MEAT.get()) && s.getCount() >= 4), "It drops at least 4 pieces of raw meat");
        giant.igniteForSeconds(5);
        helper.assertTrue(table.getRandomItems(params).stream().anyMatch(s -> s.is(MonsterUpdate8.COOKED_ULLIEMURUS_MEAT.get())), "Cooked, if it dies on fire");
        giant.discard();
        helper.succeed();
    }
}
