package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.item.GigaLurkerTrumpetItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Giga Lurker's bite and what it swallows, its hands and feet, its spit and the pool, the terror it spreads, its body and its death; its trumpet and its flasks. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class GigaLurkerGameTests {
    private static final int BITE = GigaLurkerEntity.BITE, HIT = GigaLurkerEntity.BITE_HIT, SWALLOW = GigaLurkerEntity.SWALLOW, CLAW = GigaLurkerEntity.CLAW, SPIT = GigaLurkerEntity.SPIT, ROAR = GigaLurkerEntity.ROAR;
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN); }
    /** Facing south (+z). */
    private static GigaLurkerEntity beast(GameTestHelper helper, double x, double y, double z, boolean free) {
        var type = MonsterUpdate4.GIGA_LURKER.get(); Vec3 at = new Vec3(x, y, z);
        GigaLurkerEntity beast = free ? helper.spawn(type, at) : helper.spawnWithNoFreeWill(type, at);
        beast.targetSelector.removeAllGoals(goal -> true); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    /** Still, hard to kill, and looking that way. */
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, double x, double y, double z, float yaw) {
        Mob mob = helper.spawnWithNoFreeWill(type, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); mob.setHealth(1000); mob.setYRot(yaw); mob.setYBodyRot(yaw); mob.setYHeadRot(yaw); mob.setXRot(0); return mob;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "giga_lurker_bite")
    public static void theBiteHurtsAllThatIsInItsJawsAsTheyShut(GameTestHelper helper) {
        floor(helper);
        double[] at = {5.8, 7.2, 8.6, 7.6}; Mob[] stay = new Mob[4]; GigaLurkerEntity[] beasts = new GigaLurkerEntity[4];
        for (int i = 0; i < 4; i++) {   // near, farther, as far as it reaches, on a ledge six blocks high
            double x = 8.5 + i * 15; if (i == 3) for (int bx = 52; bx < 56; bx++) for (int by = 2; by < 8; by++) for (int bz = 20; bz < 22; bz++) helper.setBlock(new BlockPos(bx, by, bz), Blocks.OBSIDIAN);
            beasts[i] = beast(helper, x, 2, 12.5, false); stay[i] = victim(helper, EntityType.VILLAGER, x, i == 3 ? 8 : 2, 12.5 + at[i], 0); beasts[i].setTarget(stay[i]); beasts[i].act(BITE);
        }
        Mob beside = victim(helper, EntityType.VILLAGER, 24.6, 2, 19.7, 0);   // next to the second
        GigaLurkerEntity other = beast(helper, 30.5, 2, 40.5, false); Mob leaves = victim(helper, EntityType.VILLAGER, 30.5, 2, 47.5, 0); other.setTarget(leaves); other.act(BITE);
        helper.runAfterDelay(HIT - 2, () -> { for (Mob mob : stay) helper.assertTrue(mob.getHealth() == 1000, "It raises its head, and waits"); leaves.setPos(leaves.getX() + 5, leaves.getY(), leaves.getZ()); });
        helper.runAfterDelay(HIT + 3, () -> {
            for (int i = 0; i < 4; i++) helper.assertTrue(stay[i].getHealth() <= 970.01F && stay[i].getHealth() > 964 && stay[i].hasEffect(MobEffects.POISON) && stay[i].getEffect(MobEffects.POISON).getAmplifier() == 2, "It bites, 30 and Poison III, number " + i + ": " + stay[i].getHealth());
            helper.assertTrue(beside.getHealth() <= 970.01F, "And whoever is next to its prey: " + beside.getHealth());
            helper.assertTrue(leaves.getHealth() == 1000, "Its jaws shut on nothing if they stepped aside: " + leaves.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "giga_lurker_swallow")
    public static void itSwallowsWhatFitsInItsMouthAndHeals(GameTestHelper helper) {
        floor(helper);
        GigaLurkerEntity beast = beast(helper, 14.5, 2, 12.5, false), other = beast(helper, 44.5, 2, 12.5, false); beast.setHealth(200);
        Mob pig = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(14.5, 2, 19.5)); beast.setTarget(pig); beast.act(BITE);
        Mob villager = victim(helper, EntityType.VILLAGER, 44.5, 2, 19.5, 0); other.setTarget(villager); other.act(BITE);
        double[] most = {0};
        helper.onEachTick(() -> { if (pig.isAlive()) most[0] = Math.max(most[0], pig.getY() - beast.getY()); });
        helper.runAfterDelay(HIT + 3, () -> { helper.assertTrue(pig.isAlive() && pig.getVehicle() == beast && beast.action() == SWALLOW, "It has it in its jaws"); helper.assertTrue(other.action() == BITE && villager.getHealth() < 1000 && !villager.isPassenger(), "Villagers are only bitten"); });
        helper.runAfterDelay(HIT + GigaLurkerEntity.SNAP + 4, () -> {
            helper.assertTrue(pig.isRemoved() && !beast.isVehicle(), "Swallowed whole"); helper.assertTrue(most[0] > 11, "After being thrown up above its head: " + most[0]);
            helper.assertTrue(beast.getHealth() == 220, "And it heals it: " + beast.getHealth());
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, beast.getBoundingBox().inflate(14)).isEmpty(), "Nothing is left of it");
        });
        helper.runAfterDelay(HIT + GigaLurkerEntity.SWALLOW_TICKS + 4, () -> {
            helper.assertTrue(beast.action() == GigaLurkerEntity.NONE, "And it is over");
            helper.assertTrue(beast.swallows(helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(30, 2, 50))) && !beast.swallows(helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(34, 2, 50))) && !beast.swallows(helper.spawnWithNoFreeWill(EntityType.RAVAGER, new BlockPos(40, 2, 50))), "Small monsters too; not what does not fit"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "giga_lurker_claw")
    public static void itsHandsRendWhoIsUnderItsChest(GameTestHelper helper) {
        floor(helper);
        Mob[] near = new Mob[2];
        for (int i = 0; i < 2; i++) { GigaLurkerEntity beast = beast(helper, 16.5 + i * 26, 2, 20.5, false); near[i] = victim(helper, EntityType.VILLAGER, 16.5 + i * 26, 2, 23.6, 0); beast.setTarget(near[i]); beast.act(CLAW + i); }
        Mob behind = victim(helper, EntityType.VILLAGER, 16.5, 2, 12.5, 0);
        helper.runAfterDelay(GigaLurkerEntity.CLAW_HIT - 2, () -> { for (Mob mob : near) helper.assertTrue(mob.getHealth() == 1000, "It raises its hand first"); });
        helper.runAfterDelay(GigaLurkerEntity.CLAW_HIT + 2, () -> { for (Mob mob : near) helper.assertTrue(mob.getHealth() == 985, "One hand, 15: " + mob.getHealth()); });
        helper.runAfterDelay(GigaLurkerEntity.CLAW_NEXT + GigaLurkerEntity.CLAW_HIT + 3, () -> { for (Mob mob : near) helper.assertTrue(mob.getHealth() == 970, "And the other, 30 in all: " + mob.getHealth()); helper.assertTrue(behind.getHealth() == 1000, "Not who is behind it"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "giga_lurker_spit")
    public static void theBallBurstsOverAllAroundAndLeavesAPool(GameTestHelper helper) {
        floor(helper);
        GigaLurkerEntity beast = beast(helper, 30.5, 2, 12.5, false); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 38.5, 180), beside = victim(helper, EntityType.COW, 32.7, 2, 38.5, 0), far = victim(helper, EntityType.COW, 30.5, 2, 48.5, 0), late = victim(helper, EntityType.COW, 12.5, 2, 50.5, 0);
        beast.setTarget(prey); beast.act(SPIT); boolean[] seen = {false}; float[] left = {0};
        helper.onEachTick(() -> { if (!helper.getLevel().getEntitiesOfClass(VenomBallEntity.class, beast.getBoundingBox().inflate(40)).isEmpty()) seen[0] = true; });
        helper.runAfterDelay(GigaLurkerEntity.SPIT_WINDUP - 2, () -> helper.assertTrue(!seen[0], "Its throat swells first"));
        helper.runAfterDelay(GigaLurkerEntity.SPIT_WINDUP + 30, () -> {
            helper.assertTrue(seen[0] && prey.getHealth() <= 985 && prey.hasEffect(MobEffects.POISON), "The ball gets there: " + seen[0] + " " + prey.getHealth());
            helper.assertTrue(beside.getHealth() <= 985 && far.getHealth() == 1000, "On all around, no farther: " + beside.getHealth() + " " + far.getHealth());
            var pools = helper.getLevel().getEntitiesOfClass(VenomPoolEntity.class, prey.getBoundingBox().inflate(6)); helper.assertTrue(pools.size() == 1 && Math.abs(pools.get(0).getY() - prey.getY()) < 0.01, "It leaves a pool on the ground: " + pools);
            late.setPos(pools.get(0).position().add(1, 0, -1)); left[0] = late.getHealth(); beast.setPos(pools.get(0).position().add(0, 0, -5)); beast.setHealth(300);
        });
        helper.runAfterDelay(GigaLurkerEntity.SPIT_WINDUP + 60, () -> {
            helper.assertTrue(late.getHealth() <= left[0] - 4 && late.hasEffect(MobEffects.POISON), "Who steps in it later is hurt too: " + late.getHealth()); helper.assertTrue(beast.getHealth() == 300, "But no Giga Lurker");
            helper.assertTrue(PrimordialEnergy.of(helper.getLevel().damageSources().source(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC, helper.getLevel().getEntitiesOfClass(VenomPoolEntity.class, late.getBoundingBox().inflate(6)).get(0), beast)) == Release.POISON, "It is venom");
        });
        helper.runAfterDelay(GigaLurkerEntity.SPIT_WINDUP + 30 + VenomPoolEntity.LIFE + 5, () -> { helper.assertTrue(helper.getLevel().getEntitiesOfClass(VenomPoolEntity.class, late.getBoundingBox().inflate(8)).isEmpty(), "Eight seconds later it has dried up"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "giga_lurker_roar")
    public static void itRoarsAtNewPreyAndSmallMonstersRun(GameTestHelper helper) {
        floor(helper);
        GigaLurkerEntity beast = beast(helper, 30.5, 2, 10.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 34.5, 180);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(24, 2, 33)); zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); zombie.targetSelector.removeAllGoals(goal -> true); zombie.setTarget(prey);
        PathfinderMob ravager = (PathfinderMob) helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(42, 2, 30)); beast.setTarget(prey); int[] roared = {0}; double[] was = {0};
        helper.assertTrue(GigaLurkerEntity.fears(zombie, beast) && !GigaLurkerEntity.fears(ravager, beast) && !GigaLurkerEntity.fears(beast(helper, 55.5, 2, 55.5, false), beast), "Small monsters fear it; golems and its own kind do not");
        helper.onEachTick(() -> { prey.setHealth(1000); if (beast.getTarget() != prey) beast.setTarget(prey); if (beast.action() == ROAR && beast.ticks() == 1) roared[0]++; if (beast.action() == ROAR && beast.ticks() == GigaLurkerEntity.ROAR_FROM - 1) was[0] = zombie.distanceTo(beast); });
        helper.runAfterDelay(30, () -> { helper.assertTrue(roared[0] == 1, "It roars as it finds its prey: " + roared[0]); helper.assertTrue(Terror.terrified(zombie) && zombie.getTarget() == null, "The zombie forgets what it was doing"); });
        helper.runAfterDelay(80, () -> { helper.assertTrue(zombie.distanceTo(beast) > was[0] + 4, "And runs: " + was[0] + " " + zombie.distanceTo(beast)); helper.assertTrue(zombie.goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.getGoal() instanceof GigaLurkerEntity.FleeGoal), "It is afraid of the sight of it, too"); });
        helper.runAfterDelay(190, () -> { helper.assertTrue(roared[0] == 1, "It roars once: " + roared[0]); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "giga_lurker_walk")
    public static void itWalksUpThreeBlocksThroughLeavesAndTramples(GameTestHelper helper) {
        floor(helper);
        for (int x = 14; x < 48; x++) for (int z = 26; z < 62; z++) for (int y = 2; y < 5; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.OBSIDIAN);   // three blocks at once
        var grown = Blocks.OAK_LEAVES.defaultBlockState(); var placed = grown.setValue(LeavesBlock.PERSISTENT, true);
        for (int x = 22; x < 40; x++) for (int y = 5; y < 13; y++) for (int z = 36; z < 38; z++) helper.setBlock(new BlockPos(x, y, z), grown);
        helper.setBlock(new BlockPos(20, 5, 32), placed);
        GigaLurkerEntity beast = beast(helper, 30.5, 2, 12.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 5, 55.5, 180); double[] lost = {0};
        Mob[] row = new Mob[9]; for (int i = 0; i < 9; i++) row[i] = victim(helper, EntityType.CHICKEN, 26.5 + i, 2, 20.5, 0);
        helper.onEachTick(() -> { if (beast.getTarget() != prey) beast.setTarget(prey); prey.setHealth(1000); beast.hear(prey); if (beast.action() == SPIT) helper.assertTrue(true, ""); });
        helper.succeedWhen(() -> {
            float hurt = 0; for (Mob mob : row) hurt += 1000 - mob.getHealth(); lost[0] = Math.max(lost[0], hurt);
            helper.assertTrue(beast.getY() > prey.getY() - 0.1 && beast.getZ() > helper.absolutePos(new BlockPos(0, 0, 40)).getZ(), "Up the step and past the leaves: " + (beast.getY() - prey.getY()) + " " + (beast.getZ() - helper.absolutePos(BlockPos.ZERO).getZ()));
            helper.assertTrue(helper.getBlockState(new BlockPos(30, 6, 36)).isAir() && helper.getBlockState(new BlockPos(20, 5, 32)).is(Blocks.OAK_LEAVES), "It tore its way through the leaves; what somebody placed stays");
            helper.assertTrue(lost[0] >= GigaLurkerEntity.TRAMPLE_DAMAGE, "And it trod on somebody: " + lost[0]);
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "giga_lurker_fight")
    public static void itUsesAllItHas(GameTestHelper helper) {
        floor(helper);
        GigaLurkerEntity beast = beast(helper, 30.5, 2, 10.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 30.5, 180); int[] seen = new int[7]; int[] was = {0, 0};
        helper.onEachTick(() -> {
            if (beast.getTarget() != prey) beast.setTarget(prey); prey.setHealth(1000); int now = beast.action(); if (now != was[0]) seen[now]++; was[0] = now;
            if (seen[BITE] == 1 && now == 0 && was[1] == 0) { Vec3 under = BodyPart.offset(beast.yBodyRot, 0, 0, 3.4); prey.setPos(beast.getX() + under.x, beast.getY(), beast.getZ() + under.z); if (seen[CLAW] + seen[CLAW + 1] > 0) was[1] = 1; }   // it lets it get over it
        });
        helper.succeedWhen(() -> helper.assertTrue(seen[ROAR] == 1 && seen[BITE] > 0 && seen[CLAW] + seen[CLAW + 1] > 0, "It roars, bites and rends: " + java.util.Arrays.toString(seen)));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 170, batch = "giga_lurker_body")
    public static void allOfItCanBeHitAndItDiesSlowly(GameTestHelper helper) {
        floor(helper);
        GigaLurkerEntity beast = beast(helper, 30.5, 2, 30.5, false); int[] t = {0};
        helper.runAfterDelay(5, () -> {
            PartEntity<?>[] parts = beast.getParts(); helper.assertTrue(parts.length == 5, "Its head, neck, chest and abdomen");
            for (PartEntity<?> part : parts) { beast.setHealth(300); beast.invulnerableTime = 0; part.hurt(helper.getLevel().damageSources().generic(), 20); helper.assertTrue(beast.getHealth() < 300, "Each of them hurts it"); }
            helper.assertTrue(parts[0].getY() > beast.getY() + 5.5 && parts[0].getZ() > beast.getZ() + 6 && parts[4].getZ() < beast.getZ() - 6, "Where they are drawn: " + parts[0].position().subtract(beast.position()) + " " + parts[4].position().subtract(beast.position())); beast.kill();
        });
        helper.onEachTick(() -> { if (beast.isDeadOrDying() && !beast.isRemoved()) t[0]++; });
        helper.runAfterDelay(5 + GigaLurkerEntity.HEAD_FALLS + 6, () -> helper.assertTrue(helper.getLevel().getEntitiesOfClass(VenomPoolEntity.class, beast.getBoundingBox().inflate(10)).size() == 1, "The venom runs out of its abdomen"));
        helper.runAfterDelay(125, () -> { helper.assertTrue(beast.isRemoved() && Math.abs(t[0] - GigaLurkerEntity.DEATH_TICKS) <= 2, "It curls up before it is gone: " + t[0]); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "giga_lurker_trumpet")
    public static void theTrumpetFrightensTheSmallAndCallsTheBig(GameTestHelper helper) {
        floor(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL); player.setPos(helper.absoluteVec(new Vec3(30.5, 2, 30.5))); helper.getLevel().addFreshEntity(player);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(36, 2, 30)); zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); zombie.targetSelector.removeAllGoals(goal -> true); zombie.setTarget(player);
        GigaLurkerEntity giga = beast(helper, 30.5, 2, 8.5, false); double before = zombie.distanceTo(player);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(MonsterUpdate4.GIGA_LURKER_TRUMPET.get()));
        MonsterUpdate4.GIGA_LURKER_TRUMPET.get().use(helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getCooldowns().isOnCooldown(MonsterUpdate4.GIGA_LURKER_TRUMPET.get()), "It needs a rest between one blast and the next");
        helper.assertTrue(Terror.terrified(zombie) && zombie.getTarget() == null && giga.getTarget() == player, "The zombie is frightened and the Giga Lurker comes for who played it: " + giga.getTarget());
        helper.runAfterDelay(60, () -> helper.assertTrue(zombie.distanceTo(player) > before + 4, "It runs: " + before + " " + zombie.distanceTo(player)));
        helper.runAfterDelay(GigaLurkerTrumpetItem.FEAR + 5, () -> { helper.assertTrue(!Terror.terrified(zombie), "For ten seconds"); player.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "giga_lurker_flask")
    public static void theFlaskLeavesThePoolAndItsDropsMakeIt(GameTestHelper helper) {
        floor(helper);
        Mob mob = victim(helper, EntityType.VILLAGER, 30.5, 2, 30.5, 0); VenomFlaskEntity flask = MonsterUpdate4.VENOM_FLASK_ENTITY.get().create(helper.getLevel()); flask.setPos(helper.absoluteVec(new Vec3(31.8, 5, 30.5))); flask.setDeltaMovement(0, -0.6, 0); helper.getLevel().addFreshEntity(flask);
        GigaLurkerEntity beast = beast(helper, 50.5, 2, 50.5, false); var level = helper.getLevel(); int[] got = new int[3];
        var loot = level.getServer().reloadableRegistries().getLootTable(beast.getLootTable());
        var with = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, beast).withParameter(LootContextParams.ORIGIN, beast.position()).withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic()).create(LootContextParamSets.ENTITY);
        for (int i = 0; i < 80; i++) { int hides = 0; for (ItemStack stack : loot.getRandomItems(with)) { if (stack.is(MonsterUpdate3.LURKER_HIDE.get())) hides += stack.getCount(); if (stack.is(MonsterUpdate4.GIGA_LURKER_HORN.get())) got[1]++; if (stack.is(MonsterUpdate4.VENOM_GLAND.get())) got[2]++; } helper.assertTrue(hides >= 3 && hides <= 6, "Three to six hides: " + hides); }
        helper.assertTrue(got[1] > 5 && got[1] < 60 && got[2] == 80, "A horn now and then, a gland always: " + got[1] + " " + got[2]);
        for (String name : List.of("venom_flask", "giga_lurker_trumpet")) { var recipe = level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, name)); helper.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(level.registryAccess()).is(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, name))), "There is a recipe for " + name); }
        helper.runAfterDelay(30, () -> { helper.assertTrue(flask.isRemoved() && mob.hasEffect(MobEffects.POISON) && mob.getHealth() < 1000, "It breaks, and the pool poisons: " + mob.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "giga_lurker_tremor")
    public static void theTremorsAreFelt(GameTestHelper helper) {
        var step = new net.megonha.ucdm.network.PyrotitanShakePayload(Vec3.ZERO, 20.8F, 0.22F, 9); var blow = new net.megonha.ucdm.network.PyrotitanShakePayload(Vec3.ZERO, 64, 1.6F, 30);
        helper.assertTrue(step.degrees(8) > 2 && step.degrees(8) < 4, "A step turns the camera more than two degrees: " + step.degrees(8));
        helper.assertTrue(blow.degrees(15) > 3 * step.degrees(8) && blow.degrees(50) < blow.degrees(15), "A blow far more, the more the closer: " + blow.degrees(15));
        helper.assertTrue(step.degrees(20.8) == 0 && blow.degrees(80) == 0, "And nothing past its reach"); helper.succeed();
    }
}
