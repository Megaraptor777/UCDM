package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Sauronyx's bite, claws, tail, ram, spit and roar, its body and its death; and its brown kin of the deserts, the Rusted. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SauronyxGameTests {
    private static final int BITE = SauronyxEntity.BITE, HIT = SauronyxEntity.BITE_HIT, CLAWS = SauronyxEntity.CLAWS, SPIT = SauronyxEntity.SPIT, ROAR = SauronyxEntity.ROAR, TAIL_R = SauronyxEntity.TAIL_R, TAIL_L = SauronyxEntity.TAIL_L, BRACE = SauronyxEntity.BRACE, RAM = SauronyxEntity.RAM;
    private static void floor(GameTestHelper helper) { fill(helper, Blocks.OBSIDIAN, 1, 1, 1, 62, 1, 62); }
    private static void fill(GameTestHelper helper, Block block, int x0, int y0, int z0, int x1, int y1, int z1) { for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) helper.setBlock(new BlockPos(x, y, z), block); }
    /** Facing south (+z). */
    private static <T extends SauronyxEntity> T beast(GameTestHelper helper, EntityType<T> type, double x, double y, double z, boolean free) {
        Vec3 at = new Vec3(x, y, z); T beast = free ? helper.spawn(type, at) : helper.spawnWithNoFreeWill(type, at);
        beast.targetSelector.removeAllGoals(goal -> true); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    private static SauronyxEntity beast(GameTestHelper helper, double x, double y, double z) { return beast(helper, MonsterUpdate8.SAURONYX.get(), x, y, z, false); }
    /** Its brain is on, so that it moves as it does in the game, but it decides nothing. */
    private static SauronyxEntity led(GameTestHelper helper, double x, double y, double z) { SauronyxEntity beast = beast(helper, MonsterUpdate8.SAURONYX.get(), x, y, z, true); beast.goalSelector.removeAllGoals(goal -> true); return beast; }
    /** Still, and hard to kill. */
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, double x, double y, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.setHealth(1000); return mob;
    }
    private static Mob villager(GameTestHelper helper, double x, double y, double z) { return victim(helper, EntityType.VILLAGER, x, y, z); }
    private static boolean lost(Mob mob, double damage) { return Math.abs(1000 - mob.getHealth() - damage) < 0.1; }
    private static boolean poisoned(Mob mob) { return mob.hasEffect(MonsterUpdate8.THERMOJURASSIC_VENOM); }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "sauronyx_bite")
    public static void theBiteOnlyHurtsAsTheJawsShut(GameTestHelper helper) {
        floor(helper);
        double[] at = {3.8, 7.6, 5.2, 4.5, 5}; int[] up = {0, 0, 0, 6, 3}; Mob[] stay = new Mob[5];
        for (int i = 0; i < 5; i++) {   // near, far, a small one, high up, on a ledge
            if (up[i] > 0) helper.setBlock(new BlockPos(6 + i * 12, 1 + up[i], 6 + (int) (at[i] + 0.5)), Blocks.OBSIDIAN);
            SauronyxEntity beast = beast(helper, 6.5 + i * 12, 2, 6.5); stay[i] = victim(helper, i == 2 ? EntityType.CHICKEN : EntityType.VILLAGER, 6.5 + i * 12, 2 + up[i], 6.5 + at[i]); beast.setTarget(stay[i]); beast.act(BITE);
        }
        SauronyxEntity other = beast(helper, 30.5, 2, 36.5); Mob leaves = villager(helper, 30.5, 2, 41.8); other.setTarget(leaves); other.act(BITE);
        helper.runAfterDelay(HIT - 2, () -> { for (Mob mob : stay) helper.assertTrue(mob.getHealth() == 1000, "It rears its head first"); leaves.setPos(leaves.getX() + 3.5, leaves.getY(), leaves.getZ()); });
        helper.runAfterDelay(HIT + 3, () -> {
            for (int i = 0; i < 5; i++) helper.assertTrue(lost(stay[i], 25) && poisoned(stay[i]), "It bites, 25 and venom, number " + i + ": " + stay[i].getHealth());
            helper.assertTrue(leaves.getHealth() == 1000, "Its jaws shut on nothing if they stepped aside: " + leaves.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "sauronyx_claws")
    public static void theClawsAndTheTailHurtWhereTheyAre(GameTestHelper helper) {
        floor(helper);
        SauronyxEntity claws = beast(helper, 10.5, 2, 10.5), right = beast(helper, 30.5, 2, 20.5), left = beast(helper, 50.5, 2, 20.5);
        Mob chest = villager(helper, 10.5, 2, 14.2), farther = villager(helper, 10.5, 2, 18.5), rear = villager(helper, 10.5, 2, 5.5), a = villager(helper, 30.5, 2, 15.8), b = villager(helper, 50.5, 2, 15.8), front = villager(helper, 30.5, 2, 24.5);
        claws.setTarget(chest); claws.act(CLAWS); right.act(TAIL_R); left.act(TAIL_L);
        helper.runAfterDelay(SauronyxEntity.CLAW_RIGHT - 2, () -> helper.assertTrue(chest.getHealth() == 1000 && a.getHealth() == 1000 && b.getHealth() == 1000, "Nothing hurts at once"));
        helper.runAfterDelay(SauronyxEntity.CLAW_RIGHT + 2, () -> helper.assertTrue(lost(chest, 12.5), "One claw, 12.5: " + chest.getHealth()));
        helper.runAfterDelay(SauronyxEntity.TAIL_TICKS + 1, () -> {
            helper.assertTrue(lost(chest, 25) && !poisoned(chest), "Then the other, and no venom: " + chest.getHealth());
            helper.assertTrue(lost(a, 15) && lost(b, 15) && !poisoned(a), "Its tail, 15, once, either way: " + a.getHealth() + " " + b.getHealth());
            helper.assertTrue(farther.getHealth() == 1000 && rear.getHealth() == 1000 && front.getHealth() == 1000, "Nobody anywhere else"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "sauronyx_behind")
    public static void whoAttacksItFromBehindMeetsItsTail(GameTestHelper helper) {
        floor(helper); SauronyxEntity beast = beast(helper, MonsterUpdate8.SAURONYX.get(), 30.5, 2, 30.5, true); Mob sneaks = villager(helper, 31, 2, 25.8); beast.setTarget(sneaks);
        helper.succeedWhen(() -> helper.assertTrue((beast.action() == TAIL_R || beast.action() == TAIL_L) && sneaks.getHealth() < 1000, "Its tail"));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "sauronyx_ram")
    public static void theRamThrowsEveryoneAsideAndOpensAHoleItsSize(GameTestHelper helper) {
        floor(helper);
        SauronyxEntity open = led(helper, 10.5, 2, 8.5), wall = led(helper, 32.5, 2, 8.5), hard = led(helper, 54.5, 2, 8.5);
        fill(helper, Blocks.COBBLESTONE, 25, 2, 20, 40, 11, 21); fill(helper, Blocks.DEEPSLATE, 48, 2, 20, 61, 11, 20);
        Mob prey = villager(helper, 10.5, 2, 24.5), beside = villager(helper, 11.9, 2, 20.5), beyond = villager(helper, 32.5, 2, 32.5), safe = villager(helper, 54.5, 2, 24.5); SauronyxEntity kin = beast(helper, 10.5, 2, 40.5);
        for (Mob mob : new Mob[]{prey, beside}) { mob.setNoAi(false); mob.goalSelector.removeAllGoals(g -> true); }
        double z = prey.getZ(), start = open.getZ(); boolean[] ran = {false};
        for (var pair : new Mob[][]{{open, prey}, {wall, beyond}, {hard, safe}}) { ((SauronyxEntity) pair[0]).setTarget(pair[1]); ((SauronyxEntity) pair[0]).act(BRACE); }
        helper.runAfterDelay(SauronyxEntity.BRACE_TICKS - 2, () -> helper.assertTrue(open.action() == BRACE && Math.abs(open.getZ() - start) < 0.2, "It lowers its head first"));
        helper.onEachTick(() -> ran[0] |= open.action() == RAM);
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(ran[0] && lost(prey, 25) && lost(beside, 25) && !poisoned(prey) && !poisoned(beside), "25 to everyone in the way, once, without venom: " + prey.getHealth() + " " + beside.getHealth());
            helper.assertTrue(prey.getZ() > z + 3, "and off they go: " + (prey.getZ() - z));
            int hole = 0; for (int x = 25; x <= 40; x++) for (int y = 2; y <= 11; y++) if (helper.getBlockState(new BlockPos(x, y, 20)).isAir() && helper.getBlockState(new BlockPos(x, y, 21)).isAir()) hole++;
            helper.assertTrue(hole >= 35 && hole <= 56, "A hole its size through the wall, no more: " + hole);
            for (int x = 31; x <= 34; x++) for (int y = 2; y <= 8; y++) helper.assertBlockNotPresent(Blocks.COBBLESTONE, new BlockPos(x, y, 20));
            helper.assertTrue(wall.getZ() - start > 12, "and it goes through: " + (wall.getZ() - start));
            for (int x = 48; x <= 61; x++) for (int y = 2; y <= 11; y++) helper.assertBlockPresent(Blocks.DEEPSLATE, new BlockPos(x, y, 20));
            helper.assertTrue(safe.getHealth() == 1000 && hard.action() == 0 && kin.getHealth() == 200, "Deepslate stops it: " + safe.getHealth() + " " + hard.action() + " " + hard.getZ() + " " + kin.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "sauronyx_spit")
    public static void theNeonLeavesAPuddleAndWhoMovesGetsAway(GameTestHelper helper) {
        floor(helper);
        SauronyxEntity green = beast(helper, 8.5, 2, 8.5), brown = beast(helper, MonsterUpdate8.RUSTED.get(), 28.5, 2, 8.5, false), third = beast(helper, 48.5, 2, 8.5);
        Mob stays = villager(helper, 8.5, 2, 22.5), too = villager(helper, 28.5, 2, 28.5), runs = villager(helper, 48.5, 2, 26.5); SauronyxEntity kin = beast(helper, 8.5, 2, 24.8);
        for (var pair : new Mob[][]{{green, stays}, {brown, too}, {third, runs}}) { ((SauronyxEntity) pair[0]).setTarget(pair[1]); ((SauronyxEntity) pair[0]).act(SPIT); }
        int[] t = {0}; float[] hit = {0, 0};
        helper.onEachTick(() -> { if (t[0]++ > SauronyxEntity.SPIT_HIT && t[0] < 70) runs.setPos(runs.getX() + 0.2, runs.getY(), runs.getZ()); if (hit[0] == 0) hit[0] = 1000 - stays.getHealth(); if (hit[1] == 0) hit[1] = 1000 - too.getHealth(); });
        helper.runAfterDelay(SauronyxEntity.SPIT_HIT - 2, () -> helper.assertTrue(helper.getLevel().getEntitiesOfClass(NeonSpitEntity.class, helper.getBounds()).isEmpty(), "Its throat fills up first"));
        helper.runAfterDelay(SauronyxEntity.SPIT_HIT + 45, () -> {
            helper.assertTrue(Math.abs(hit[0] - 12.5) < 0.1 && Math.abs(hit[1] - 12.5) < 0.1 && poisoned(stays) && poisoned(too), "12.5 and venom: " + hit[0] + " " + hit[1]);
            helper.assertTrue(runs.getHealth() == 1000 && !poisoned(runs), "It falls where they were: " + runs.getHealth());
            var puddles = helper.getLevel().getEntitiesOfClass(NeonPuddleEntity.class, helper.getBounds());
            helper.assertTrue(puddles.size() == 3 && puddles.stream().filter(NeonPuddleEntity::rusted).count() == 1, "Three puddles, one of them orange: " + puddles.size());
            helper.assertTrue(kin.getHealth() == 200 && !poisoned(kin), "Never its own kind");
            NeonPuddleEntity last = puddles.stream().max(java.util.Comparator.comparingDouble(Mob -> Mob.getX())).orElseThrow(); runs.setPos(last.getX() + 1, last.getY(), last.getZ());
        });
        helper.runAfterDelay(SauronyxEntity.SPIT_HIT + 55, () -> helper.assertTrue(poisoned(runs), "Whoever steps in one is poisoned"));
        helper.runAfterDelay(SauronyxEntity.SPIT_HIT + 200, () -> { helper.assertTrue(helper.getLevel().getEntitiesOfClass(NeonPuddleEntity.class, helper.getBounds()).isEmpty(), "They dry up in six seconds"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 900, batch = "sauronyx_fight")
    public static void itRoarsThenHuntsWithEverythingItHas(GameTestHelper helper) {
        floor(helper); SauronyxEntity beast = beast(helper, MonsterUpdate8.RUSTED.get(), 12.5, 2, 12.5, true); Mob prey = villager(helper, 40.5, 2, 40.5); beast.setTarget(prey); int[] first = {0}, seen = new int[10], was = {0};
        helper.onEachTick(() -> { if (beast.getTarget() != prey) beast.setTarget(prey); int now = beast.action(); if (now != was[0] && now != 0) { seen[now]++; if (first[0] == 0) first[0] = now; } was[0] = now; });
        helper.succeedWhen(() -> { helper.assertTrue(first[0] == ROAR && seen[ROAR] == 1, "It roars first, once: " + first[0]); helper.assertTrue(seen[BITE] > 2 && seen[CLAWS] > 1, "Bites and claws: " + java.util.Arrays.toString(seen)); helper.assertTrue(prey.getHealth() < 850, "and they land: " + prey.getHealth()); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "sauronyx_body")
    public static void allOfItsBodyIsHurtAndTheRustedIsItsEqual(GameTestHelper helper) {
        floor(helper); var level = helper.getLevel(); var shooter = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL); int i = 0; SauronyxEntity[] both = new SauronyxEntity[2];
        for (var type : List.of(MonsterUpdate8.SAURONYX.get(), MonsterUpdate8.RUSTED.get())) {
            SauronyxEntity beast = both[i] = beast(helper, type, 14.5 + 30 * i++, 2, 30.5, false);
            helper.assertTrue(beast.rusted() == (i == 2) && beast.getParts().length == 7, "Its parts");
            for (var at : List.of(Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.MOVEMENT_SPEED, Attributes.STEP_HEIGHT, Attributes.FOLLOW_RANGE, Attributes.KNOCKBACK_RESISTANCE, Attributes.ARMOR)) helper.assertTrue(beast.getAttributeValue(at) == both[0].getAttributeValue(at), "Just as strong");
        }
        helper.runAfterDelay(3, () -> {
            for (SauronyxEntity beast : both) {
                double ahead = -99, behind = 99;
                for (PartEntity<?> part : beast.getParts()) { ahead = Math.max(ahead, part.getBoundingBox().maxZ - beast.getZ()); behind = Math.min(behind, part.getBoundingBox().minZ - beast.getZ()); beast.invulnerableTime = 0; float before = beast.getHealth(); part.hurt(level.damageSources().playerAttack(shooter), 5); helper.assertTrue(Math.abs(before - beast.getHealth() - 5) < 0.01, "Every part of it is hurt"); }
                helper.assertTrue(ahead > 6.5 && behind < -6.3, "From its snout to its tail: " + behind + " to " + ahead);
                beast.setHealth(1); beast.invulnerableTime = 0; beast.hurt(level.damageSources().playerAttack(shooter), 50);
            }
        });
        helper.runAfterDelay(3 + SauronyxEntity.DEATH_TICKS - 4, () -> helper.assertTrue(!both[0].isRemoved() && both[0].isDeadOrDying(), "It takes its time to fall"));
        helper.runAfterDelay(3 + SauronyxEntity.DEATH_TICKS + 4, () -> { helper.assertTrue(both[0].isRemoved() && both[1].isRemoved(), "and is gone"); for (int k = 0; k < 2; k++) helper.assertItemEntityPresent(MonsterUpdate8.SAURONYX_SCALE_ITEM.get(), new BlockPos(14 + 30 * k, 2, 30), 8); helper.succeed(); });
    }

    /** The brown ones of older worlds were Sauronyxes of another colour. */
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "sauronyx_old")
    public static void theOldBrownOnesBecomeRusteds(GameTestHelper helper) {
        floor(helper); var level = helper.getLevel(); SauronyxEntity old = beast(helper, 20.5, 2, 20.5), same = beast(helper, 44.5, 2, 20.5); old.setHealth(77); old.setPersistenceRequired(); Hatchling.setAge(same, 6000);
        for (SauronyxEntity one : new SauronyxEntity[]{old, same}) { CompoundTag tag = new CompoundTag(); one.save(tag); tag.putInt("Variant", one == old ? 1 : 0); one.discard(); level.addFreshEntity(EntityType.create(tag, level).orElseThrow()); }
        helper.runAfterDelay(5, () -> {
            var now = level.getEntitiesOfClass(SauronyxEntity.class, helper.getBounds()); helper.assertTrue(now.size() == 2, "Still two: " + now.size());
            for (SauronyxEntity one : now) helper.assertTrue(one.rusted() ? one.getHealth() == 77 && one.isPersistenceRequired() : Hatchling.is(one), "Each as it was");
            helper.assertTrue(now.stream().filter(SauronyxEntity::rusted).count() == 1, "One is a Rusted now"); helper.succeed();
        });
    }

    /** Green in the jungles and in most of the plains; brown in the deserts. */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void eachLivesWhereItShould(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        record Home(ResourceKey<Biome> biome, int green, int brown) { }
        for (var home : List.of(new Home(Biomes.JUNGLE, 10, 0), new Home(Biomes.BAMBOO_JUNGLE, 10, 0), new Home(Biomes.PLAINS, 9, 1), new Home(Biomes.SUNFLOWER_PLAINS, 9, 1), new Home(Biomes.DESERT, 1, 9), new Home(Biomes.FOREST, 0, 0))) {
            var mobs = biomes.getOrThrow(home.biome).getMobSettings().getMobs(MobCategory.MONSTER).unwrap(); int[] weight = {0, 0};
            for (var data : mobs) if (data.type == MonsterUpdate8.SAURONYX.get()) weight[0] += data.getWeight().asInt(); else if (data.type == MonsterUpdate8.RUSTED.get()) weight[1] += data.getWeight().asInt();
            helper.assertTrue(weight[0] == home.green && weight[1] == home.brown, home.biome.location() + " has " + weight[0] + " and " + weight[1]);
        }
        var structures = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (String nest : List.of("sauronyx_nest", "rusted_nest")) { var where = structures.get(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, nest)).biomes(); helper.assertTrue(where.contains(biomes.getHolderOrThrow(Biomes.DESERT)) == nest.startsWith("rusted") && where.contains(biomes.getHolderOrThrow(Biomes.PLAINS)) == nest.startsWith("sauronyx"), nest + " is where its owner lives"); }
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "rusted_spawn_egg")), "It has its own spawn egg"); helper.succeed();
    }
}
