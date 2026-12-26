package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.item.StormBottleItem;
import net.megonha.ucdm.material.Materials;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Speedon's bite in passing and its bolt, how it runs on water, how it leaves with the storm, its plume and the storm it bottles. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SpeedonGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    private static SpeedonEntity speedon(GameTestHelper helper, double x, double z, boolean free) {
        SpeedonEntity beast = free ? helper.spawn(MonsterUpdate4.SPEEDON.get(), new Vec3(x, 2, z)) : helper.spawnWithNoFreeWill(MonsterUpdate4.SPEEDON.get(), new Vec3(x, 2, z));
        if (free) beast.targetSelector.removeAllGoals(goal -> true);
        beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    /** As one that came by itself: those a test spawns count as kept by someone. */
    private static SpeedonEntity wild(GameTestHelper helper, double x, double z) {
        SpeedonEntity beast = MonsterUpdate4.SPEEDON.get().create(helper.getLevel()); Vec3 at = helper.absoluteVec(new Vec3(x, 2, z)); beast.moveTo(at.x, at.y, at.z, 0, 0); beast.targetSelector.removeAllGoals(goal -> true);
        helper.getLevel().addFreshEntity(beast); return beast;
    }
    /** Still, and hard to kill. */
    private static Mob victim(GameTestHelper helper, double x, double z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(x, 2, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); mob.setHealth(500); return mob;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "speedon_bite")
    public static void itBitesAsItGoesByAndItsBoltSlows(GameTestHelper helper) {
        floor(helper);
        SpeedonEntity beast = speedon(helper, 30.5, 6, true); Mob pig = victim(helper, 30.5, 30.5); beast.setTarget(pig);
        int[] began = {-1, -1, 0}; double[] past = {0}; boolean[] biting = {false};
        helper.onEachTick(() -> {
            int now = beast.tickCount; boolean bites = beast.action() == SpeedonEntity.BITE; if (bites && !biting[0]) began[2]++; biting[0] = bites;
            if (began[0] < 0 && beast.action() == SpeedonEntity.BITE) began[0] = now;
            if (began[1] < 0 && pig.getHealth() < 500) {
                began[1] = now;
                helper.assertTrue(began[0] >= 0 && now - began[0] >= SpeedonEntity.SNAP - 1, "Half a second of warning before the first bite, only " + (now - began[0]) + " ticks");
                helper.assertTrue(began[2] == 1, "It does not miss one who stands still, not even the first time: " + began[2]);
                helper.assertTrue(pig.getHealth() == 500 - 6 - SpeedonEntity.BOLT_DAMAGE, "Its bite and its bolt: " + pig.getHealth());
                helper.assertTrue(pig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && pig.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration() <= SpeedonEntity.SHOCK_TICKS && !pig.isOnFire(), "The bolt slows for two seconds and burns nothing");
                helper.assertTrue(beast.struck() == pig, "The bolt goes from it to its victim");
                helper.assertTrue(helper.getLevel().getEntitiesOfClass(LightningBolt.class, helper.getBounds()).isEmpty(), "No lightning falls from the sky");
            }
            if (began[1] >= 0) {
                past[0] = Math.max(past[0], Math.hypot(beast.getX() - pig.getX(), beast.getZ() - pig.getZ())); if (now - began[1] < 8) helper.assertTrue(Math.hypot(beast.getX() - beast.xo, beast.getZ() - beast.zo) > 0.25 || now - began[1] == 0, "It does not stop as it bites");
            }
        });
        helper.succeedWhen(() -> helper.assertTrue(began[1] >= 0 && past[0] > 5 && pig.getHealth() <= 500 - 22, "It passes, gets " + past[0] + " away, comes back and bites again: " + pig.getHealth()));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "speedon_dodge")
    public static void changingDirectionDodgesIt(GameTestHelper helper) {
        floor(helper);
        SpeedonEntity beast = speedon(helper, 30.5, 6, true); Mob pig = victim(helper, 30.5, 30.5); beast.setTarget(pig); int[] began = {-1};
        helper.onEachTick(() -> {
            if (began[0] < 0 && beast.action() == SpeedonEntity.BITE) began[0] = beast.tickCount;
            int t = began[0] < 0 ? -1 : beast.tickCount - began[0];
            if (t > SpeedonEntity.LOCK && t <= SpeedonEntity.LOCK + 6) {   // away from the side it goes by, as fast as a player sprints
                double side = Math.signum(pig.getX() - beast.getX() == 0 ? 1 : pig.getX() - beast.getX()); pig.setPos(pig.getX() + side * 0.28, pig.getY(), pig.getZ());
            }
            if (t == SpeedonEntity.SNAP + 4) { helper.assertTrue(pig.getHealth() == 500, "Its mouth closes on nothing: " + pig.getHealth()); helper.succeed(); }
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "speedon_cramped")
    public static void withNoRoomToPassItBitesWhereItStands(GameTestHelper helper) {
        floor(helper);
        for (int y = 2; y < 6; y++) for (int i = 0; i < 9; i++) for (int j = 0; j < 9; j++) if (i == 0 || j == 0 || i == 8 || j == 8) helper.setBlock(new BlockPos(20 + i, y, 20 + j), Blocks.STONE);
        SpeedonEntity beast = speedon(helper, 22.5, 22.5, true); Mob pig = victim(helper, 26.5, 26.5); beast.setTarget(pig);
        helper.succeedWhen(() -> { helper.assertTrue(pig.getHealth() <= 500 - 33, "It still bites, over and over: " + pig.getHealth()); helper.assertTrue(helper.getBounds().contains(beast.position()), "and stays there"); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "speedon_water")
    public static void itRunsOnWaterAsFastAsOnLand(GameTestHelper helper) {
        floor(helper);
        for (int x = 28; x < 36; x++) for (int z = 8; z < 60; z++) { helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE); helper.setBlock(new BlockPos(x, 1, z), Blocks.WATER); }
        SpeedonEntity[] runners = {speedon(helper, 14.5, 4.5, false), speedon(helper, 32.5, 4.5, false)}; double[][] at = new double[2][]; int[] took = {0, 0}; double[] low = {9}, high = {-9}, wide = {0, 0}, fast = {0, 0}; double top = helper.absoluteVec(new Vec3(0, 1, 0)).y;
        double from = helper.absoluteVec(new Vec3(0, 0, 14)).z, to = helper.absoluteVec(new Vec3(0, 0, 50)).z;
        helper.onEachTick(() -> {
            for (int i = 0; i < 2; i++) {
                SpeedonEntity beast = runners[i];
                if (beast.tickCount % 5 == 1) { Vec3 end = helper.absoluteVec(new Vec3(i == 0 ? 14.5 : 32.5, 2, 58)); beast.getNavigation().moveTo(end.x, end.y, end.z, 1.2); }
                if (beast.getZ() > from && beast.getZ() < to) { took[i]++; wide[i] = Math.max(wide[i], Math.abs(beast.getX() - helper.absoluteVec(new Vec3(i == 0 ? 14.5 : 32.5, 2, 58)).x)); fast[i] = Math.max(fast[i], beast.getZ() - beast.zo); if (i == 1) { low[0] = Math.min(low[0], beast.getY() - top); high[0] = Math.max(high[0], beast.getY() - top); helper.assertTrue(!beast.isInWater() && beast.onGround(), "It is on the water, not in it"); } }
            }
            if (runners[0].getZ() < to || runners[1].getZ() < to) return;
            helper.assertTrue(took[1] <= took[0] * 1.1 && Math.abs(fast[1] - fast[0]) < 0.01, "On water it is as fast as on land: " + took[1] + " ticks against " + took[0] + ", aside " + wide[1] + "/" + wide[0] + ", fastest " + fast[1] + "/" + fast[0]);
            helper.assertTrue(wide[0] < 0.8 && wide[1] < 0.8, "It runs straight, without swerving: " + wide[0] + " on land, " + wide[1] + " on water");
            helper.assertTrue(low[0] > 0.85 && high[0] - low[0] < 0.1, "It keeps to the surface, without bobbing: from " + low[0] + " to " + high[0]);
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "speedon_deep")
    public static void itComesUpFromTheDeepAndStepsAshore(GameTestHelper helper) {
        floor(helper);
        for (int y = 2; y < 6; y++) for (int x = 20; x < 40; x++) for (int z = 10; z < 40; z++) helper.setBlock(new BlockPos(x, y, z), x == 20 || x == 39 || z == 10 || z >= 30 ? Blocks.STONE : Blocks.WATER);
        SpeedonEntity beast = speedon(helper, 30.5, 15.5, false); Vec3 end = helper.absoluteVec(new Vec3(30.5, 6, 36.5));
        helper.onEachTick(() -> { if (beast.tickCount > 20 && beast.tickCount % 5 == 0) beast.getNavigation().moveTo(end.x, end.y, end.z, 1.2); });
        helper.runAfterDelay(18, () -> helper.assertTrue(!beast.isInWater() && beast.getY() > end.y - 0.3, "From the bottom, it comes up to the surface, y " + (beast.getY() - end.y)));
        helper.succeedWhen(() -> helper.assertTrue(beast.position().distanceTo(end) < 2, "It gets ashore"));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "speedon_leaves")
    public static void itLeavesWithTheRain(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel(); level.setWeatherParameters(0, 6000, true, false); level.setRainLevel(1);
        SpeedonEntity wild = wild(helper, 20.5, 30.5), named = speedon(helper, 44.5, 30.5, true); named.setCustomName(Component.literal("Raio")); named.setPersistenceRequired();
        SpeedonEntity[] dry = {null};
        helper.runAfterDelay(20, () -> { helper.assertTrue(!wild.isRemoved(), "While it rains, it stays"); level.setWeatherParameters(6000, 0, false, false); level.setRainLevel(0); });
        helper.runAfterDelay(26, () -> dry[0] = wild(helper, 32.5, 50.5));
        helper.runAfterDelay(20 + SpeedonEntity.LEAVE_TICKS - 10, () -> helper.assertTrue(!wild.isRemoved(), "It runs off first"));
        helper.runAfterDelay(150, () -> { helper.assertTrue(wild.isRemoved(), "Then it is gone"); helper.assertTrue(!named.isRemoved() && !dry[0].isRemoved(), "One with a name stays, and so does one that never saw rain"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "speedon_body")
    public static void itsWholeBodyIsHurtAndItSkidsAsItDies(GameTestHelper helper) {
        floor(helper);
        SpeedonEntity beast = speedon(helper, 30.5, 20.5, false);
        helper.runAfterDelay(4, () -> {
            Entity head = beast.getParts()[0], tip = beast.getParts()[3]; Vec3 at = beast.position();
            helper.assertTrue(head.getZ() - at.z > 1.2 && head.getZ() - at.z < 2 && head.getY() - at.y > 1.2 && tip.getZ() - at.z < -1.4, "Its head is ahead of it and its tail behind: " + (head.getZ() - at.z) + ", " + (tip.getZ() - at.z));
            helper.assertTrue(tip.hurt(helper.getLevel().damageSources().generic(), 5) && beast.getHealth() == 35, "A blow to its tail hurts it");
            helper.assertTrue(!beast.hurt(helper.getLevel().damageSources().lightningBolt(), 50) && beast.getHealth() == 35, "Lightning never does");
            beast.setDeltaMovement(0, 0, 0.8); beast.kill(); double z = beast.getZ();
            helper.runAfterDelay(SpeedonEntity.DEATH_TICKS - 4, () -> helper.assertTrue(!beast.isRemoved() && beast.getZ() - z > 2, "It skids as it dies: " + (beast.getZ() - z)));
            helper.runAfterDelay(SpeedonEntity.DEATH_TICKS + 4, () -> { helper.assertTrue(beast.isRemoved(), "and then is gone"); helper.succeed(); });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "speedon_storm")
    public static void itsPlumeBottlesAStorm(GameTestHelper helper) {
        floor(helper);
        for (int i = 0; i < 12; i++) speedon(helper, 8 + 14 * (i % 4), 8 + 14 * (i / 4), false).kill();
        helper.runAfterDelay(2, () -> {
            int plumes = drops(helper, UCDM.SPEEDON_PLUME.get()), shards = drops(helper, Materials.LIGHTNING_SHARD.get());
            helper.assertTrue(plumes >= 12 && plumes <= 24 && shards >= 12, "One or two plumes each, and its shards: " + plumes + ", " + shards + " from 12");
            var grid = CraftingInput.of(2, 2, List.of(new ItemStack(UCDM.SPEEDON_PLUME.get()), new ItemStack(Materials.LIGHTNING_SHARD.get()), new ItemStack(Items.GLASS_BOTTLE), ItemStack.EMPTY)); ServerLevel level = helper.getLevel();
            ItemStack storm = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).map(recipe -> recipe.value().assemble(grid, level.registryAccess())).orElse(ItemStack.EMPTY);
            helper.assertTrue(storm.is(UCDM.STORM_BOTTLE.get()) && storm.getCount() == 1, "A plume, a shard and a bottle make a storm in a bottle");
            var cycle = level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE); boolean before = cycle.get(); Player player = helper.makeMockPlayer(GameType.SURVIVAL); player.setItemInHand(InteractionHand.MAIN_HAND, storm);
            cycle.set(false, level.getServer()); storm.use(level, player, InteractionHand.MAIN_HAND); helper.assertTrue(player.getMainHandItem().is(UCDM.STORM_BOTTLE.get()) && !level.getLevelData().isThundering(), "Where the weather never changes it is not spent");
            cycle.set(true, level.getServer()); var used = storm.use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(level.getLevelData().isThundering() && level.getLevelData().isRaining(), "It brings a thunderstorm");
            helper.assertTrue(level.getServer().getWorldData().overworldData().getThunderTime() == StormBottleItem.STORM_TICKS && StormBottleItem.STORM_TICKS == 6000, "for five minutes");
            helper.assertTrue(used.getObject().is(Items.GLASS_BOTTLE), "and leaves the bottle");
            cycle.set(before, level.getServer()); level.setWeatherParameters(6000, 0, false, false); level.setRainLevel(0); level.setThunderLevel(0); helper.succeed();
        });
    }
    private static int drops(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), Entity::isAlive).stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }
}
