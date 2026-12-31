package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.StegasStakesBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Stegas made anew (0.106.0): its tail, its spikes, its warning, its young, its hitboxes, its meat and the stakes made of its plates. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class StegasGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    private static <T extends Mob> T still(GameTestHelper helper, EntityType<T> type, double x, double z) {
        T mob = helper.spawnWithNoFreeWill(type, (float) x, 2, (float) z); mob.targetSelector.removeAllGoals(goal -> true); return mob;
    }
    private static Mob dummy(GameTestHelper helper, double x, double z) {
        Mob mob = still(helper, EntityType.PIG, x, z); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.setHealth(1000); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return mob;
    }
    /** Facing +x. */
    private static StegasEntity stegas(GameTestHelper helper, double x, double z, boolean free) {
        StegasEntity it = free ? helper.spawn(MonsterUpdate8.STEGAS.get(), (float) x, 2, (float) z) : still(helper, MonsterUpdate8.STEGAS.get(), x, z);
        it.setBaby(false); it.setYRot(-90); it.yBodyRot = it.yHeadRot = -90; return it;
    }
    private static float lost(LivingEntity e) { return e.getMaxHealth() - e.getHealth(); }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "stegas_sweep")
    public static void itsTailStrikesAllItTouchesAsItTouchesThem(GameTestHelper helper) {
        floor(helper); var beast = stegas(helper, 32, 32, false);
        Mob front = dummy(helper, 37, 32), right = dummy(helper, 32, 37), left = dummy(helper, 32, 27), far = dummy(helper, 41, 32); var kin = stegas(helper, 26, 38, false);
        List<Mob> order = new ArrayList<>(); beast.act(StegasEntity.SWEEP);
        helper.onEachTick(() -> {
            if (beast.isRemoved()) return;
            for (Mob mob : List.of(front, right, left)) if (lost(mob) > 0 && !order.contains(mob)) { order.add(mob); helper.assertTrue(beast.ticks() > StegasEntity.SWEEP_FROM, "Nobody is hurt before the tail comes: tick " + beast.ticks()); }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(beast.action() == StegasEntity.NONE, "It has finished");
            helper.assertTrue(order.equals(List.of(right, front, left)), "It whirls to its left: the tail strikes its right, its front and its left, got " + order.stream().map(m -> m == front ? "front" : m == right ? "right" : "left").toList());
            for (Mob mob : order) helper.assertTrue(lost(mob) == 20, "20 damage, once; lost " + lost(mob));
            helper.assertTrue(lost(far) == 0 && lost(kin) == 0, "Nobody out of its reach, nor its kind");
            for (Mob mob : new Mob[]{beast, front, right, left, far, kin}) mob.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "stegas_spikes")
    public static void itsFourSpikesLeaveTheTipOfItsRaisedTail(GameTestHelper helper) {
        floor(helper); var beast = stegas(helper, 20, 32, false); Mob target = dummy(helper, 36, 32); beast.setTarget(target);
        boolean[] seen = {false}; beast.act(StegasEntity.THROW);
        helper.onEachTick(() -> {
            var spikes = beast.isRemoved() ? List.<StegasSpikeEntity>of() : helper.getLevel().getEntitiesOfClass(StegasSpikeEntity.class, helper.getBounds());
            if (seen[0] || spikes.isEmpty()) return;
            seen[0] = true;
            helper.assertTrue(beast.ticks() == StegasEntity.THROW_RELEASE || beast.ticks() == StegasEntity.THROW_RELEASE + 1, "They leave as the tail cracks: tick " + beast.ticks());
            helper.assertTrue(spikes.size() == 4, "Four spikes, got " + spikes.size());
            for (var spike : spikes) helper.assertTrue(spike.getY() > beast.getY() + 4, "From high over its back: " + (spike.getY() - beast.getY()));
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[0] && lost(target) >= 22 && lost(target) % 11 == 0 && lost(target) <= 44, "Each spike 11, up to 44; lost " + lost(target));
            helper.assertTrue(beast.getHealth() == beast.getMaxHealth(), "Not itself");
            beast.discard(); target.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "stegas_warning")
    public static void itWarnsBeforeItAttacks(GameTestHelper helper) {
        floor(helper); var beast = stegas(helper, 32, 32, true); Mob zombie = still(helper, EntityType.HUSK, 40.5, 32); int[] warned = {-1};
        helper.onEachTick(() -> {
            if (beast.isRemoved()) return;
            if (warned[0] < 0 && beast.action() == StegasEntity.WARN) warned[0] = beast.tickCount;
            if (warned[0] >= 0 && beast.tickCount == warned[0] + 60) {
                helper.assertTrue(beast.action() == StegasEntity.WARN && beast.getTarget() == null, "It only warns who stays at a distance");
                float off = Math.abs(net.minecraft.util.Mth.degreesDifference(beast.yBodyRot, -90)); helper.assertTrue(Math.abs(off - 90) < 15, "Its side to the stranger: " + off);
                zombie.teleportTo(beast.getX() + 5, zombie.getY(), beast.getZ());
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(warned[0] >= 0 && beast.tickCount > warned[0] + 60 && (beast.getTarget() == zombie || !zombie.isAlive()), "It attacks who insists");
            beast.discard(); zombie.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "stegas_calm")
    public static void itCalmsDownIfTheStrangerLeaves(GameTestHelper helper) {
        floor(helper); var beast = stegas(helper, 32, 32, true); Mob zombie = still(helper, EntityType.HUSK, 40.5, 32); boolean[] warned = {false};
        helper.succeedWhen(() -> {
            if (!warned[0] && beast.action() == StegasEntity.WARN) { warned[0] = true; zombie.teleportTo(zombie.getX() + 16, zombie.getY(), zombie.getZ()); }
            helper.assertTrue(warned[0] && beast.action() == StegasEntity.NONE && beast.getTarget() == null, "It lets who leaves go");
            beast.discard(); zombie.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 240, batch = "stegas_young")
    public static void theAdultsStandBetweenTheirYoungAndAThreat(GameTestHelper helper) {
        floor(helper); var a = stegas(helper, 20, 28, true); var b = stegas(helper, 20, 37, true); Mob zombie = still(helper, EntityType.HUSK, 42, 32);
        var young = still(helper, MonsterUpdate8.STEGAS.get(), 31, 32); young.setBaby(true);
        helper.succeedWhen(() -> {
            for (var adult : new StegasEntity[]{a, b}) {
                Vec3 way = zombie.position().subtract(young.position()).normalize(); double ahead = adult.position().subtract(young.position()).dot(way);
                helper.assertTrue(ahead > 1.5 && adult.distanceTo(young) < 9, "Ahead of the young one: " + ahead);
            }
            for (Mob mob : new Mob[]{a, b, young, zombie}) mob.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "stegas_hides")
    public static void theYoungOneHidesBehindAnAdult(GameTestHelper helper) {
        floor(helper); var adult = stegas(helper, 30, 32, false); Mob zombie = still(helper, EntityType.HUSK, 40, 32);
        var young = helper.spawn(MonsterUpdate8.STEGAS.get(), new BlockPos(32, 2, 38)); young.setBaby(true);
        helper.succeedWhen(() -> {
            helper.assertTrue(young.distanceTo(zombie) > adult.distanceTo(zombie) + 2, "Farther from the threat than the adult");
            for (Mob mob : new Mob[]{adult, young, zombie}) mob.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "stegas_parts")
    public static void itsHeadAndTailCanBeHitAndHayMakesFriends(GameTestHelper helper) {
        floor(helper); var beast = stegas(helper, 32, 32, false);
        helper.runAfterDelay(5, () -> {
            var parts = beast.getParts(); helper.assertTrue(parts.length == 6, "Six hitboxes besides the trunk");
            helper.assertTrue(parts[0].getX() - beast.getX() > 4.3 && Math.abs(parts[0].getY() + 0.6 - beast.getY() - 3) < 0.8, "Its head, far ahead of it");
            helper.assertTrue(beast.getX() - parts[5].getX() > 5, "The tip of its tail, far behind");
            parts[5].hurt(helper.getLevel().damageSources().generic(), 10); helper.assertTrue(lost(beast) > 0, "Hit on the tail, it is hurt");
            float before = beast.getHealth(); helper.assertTrue(!parts[0].hurt(helper.getLevel().damageSources().arrow(null, null), 30) && beast.getHealth() == before, "Arrows glance off its head too");
            var player = helper.makeMockPlayer(GameType.SURVIVAL); player.setPos(beast.getX() + 4, beast.getY(), beast.getZ()); helper.assertTrue(beast.tooClose(player), "A stranger");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.HAY_BLOCK)); beast.mobInteract(player, InteractionHand.MAIN_HAND); helper.assertTrue(!beast.stranger(player), "Not after the hay");
            player.discard(); beast.discard(); helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "stegas_stakes")
    public static void theStakesHurtWhoStepsOnThemButNotAStegas(GameTestHelper helper) {
        for (int x = 1; x < 11; x++) for (int z = 1; z < 11; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        for (int x = 2; x < 10; x++) for (int z = 2; z < 10; z++) helper.setBlock(new BlockPos(x, 2, z), MonsterUpdate8.STEGAS_STAKES.get());
        Mob pig = dummy(helper, 3.5, 3.5); var young = still(helper, MonsterUpdate8.STEGAS.get(), 7, 7); young.setBaby(true);
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(lost(pig) >= StegasStakesBlock.PRICK && lost(pig) <= 6 * StegasStakesBlock.PRICK, "Pricked, 5 at a time; lost " + lost(pig));
            helper.assertTrue(lost(young) == 0, "Never a Stegas");
            helper.setBlock(new BlockPos(3, 1, 9), Blocks.AIR); helper.assertBlockNotPresent(MonsterUpdate8.STEGAS_STAKES.get(), new BlockPos(3, 2, 9));
            pig.discard(); young.discard(); helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "stegas_meat")
    public static void itsMeatIsCookedAndItsPlatesMakeStakes(GameTestHelper helper) {
        var level = helper.getLevel(); var raw = new ItemStack(MonsterUpdate8.STEGAS_MEAT.get());
        for (var type : List.of(RecipeType.SMELTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING))
            helper.assertTrue(level.getRecipeManager().getRecipeFor(type, new SingleRecipeInput(raw), level).map(r -> r.value().getResultItem(level.registryAccess()).is(MonsterUpdate8.COOKED_STEGAS_MEAT.get())).orElse(false), "It cooks: " + type);
        helper.assertTrue(new ItemStack(MonsterUpdate8.COOKED_STEGAS_MEAT.get()).get(DataComponents.FOOD).nutrition() == 11, "Cooked, it fills 5 and a half drumsticks");
        var grid = CraftingInput.of(1, 2, List.of(new ItemStack(MonsterUpdate8.STEGAS_PLATE_FRAGMENT.get()), new ItemStack(Items.OAK_PLANKS)));
        var made = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).map(r -> r.value().assemble(grid, level.registryAccess())).orElse(ItemStack.EMPTY);
        helper.assertTrue(made.is(MonsterUpdate8.STEGAS_STAKES_ITEM.get()) && made.getCount() == 4, "A fragment on a plank makes 4 stakes, got " + made);
        var beast = MonsterUpdate8.STEGAS.get().create(level); beast.setPos(helper.absoluteVec(new Vec3(5, 2, 5)));
        var table = level.getServer().reloadableRegistries().getLootTable(beast.getLootTable());
        var params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, beast).withParameter(LootContextParams.ORIGIN, beast.position()).withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic()).create(LootContextParamSets.ENTITY);
        var drops = table.getRandomItems(params);
        helper.assertTrue(drops.stream().anyMatch(s -> s.is(MonsterUpdate8.STEGAS_MEAT.get()) && s.getCount() >= 2) && drops.stream().noneMatch(s -> s.is(Items.BEEF)), "It drops its own meat, not beef: " + drops);
        helper.succeed();
    }
}
