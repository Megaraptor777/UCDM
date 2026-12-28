package net.megonha.ucdm.entity;

import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.structure.MonsterEgg;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Arvoris as a bush, its leap, its bite, its sickle claw and its charge, how its pack hunts, whom it fears, its body, its death and its young. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class ArvorisGameTests {
    private static void floor(GameTestHelper helper) { fill(helper, Blocks.OBSIDIAN, 1, 1, 1, 62, 1, 62); }
    private static void fill(GameTestHelper helper, Block block, int x0, int y0, int z0, int x1, int y1, int z1) { for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) helper.setBlock(new BlockPos(x, y, z), block); }
    /** Facing south (+z), with no targets of its own choosing. */
    private static ArvorisEntity beast(GameTestHelper helper, double x, double y, double z, boolean free) {
        Vec3 at = new Vec3(x, y, z); ArvorisEntity beast = free ? helper.spawn(MonsterUpdate3.ARVORIS.get(), at) : helper.spawnWithNoFreeWill(MonsterUpdate3.ARVORIS.get(), at);
        beast.targetSelector.removeAllGoals(goal -> true); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    private static ArvorisEntity beast(GameTestHelper helper, double x, double y, double z) { return beast(helper, x, y, z, false); }
    /** Its brain is on, so that it moves as it does in the game, but it decides nothing. */
    private static ArvorisEntity led(GameTestHelper helper, double x, double y, double z) { ArvorisEntity beast = beast(helper, x, y, z, true); beast.goalSelector.removeAllGoals(goal -> true); return beast; }
    /** Still, and hard to kill. */
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, double x, double y, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.setHealth(1000); return mob;
    }
    private static Mob villager(GameTestHelper helper, double x, double y, double z) { return victim(helper, EntityType.VILLAGER, x, y, z); }
    private static boolean lost(Mob mob, double damage) { return Math.abs(1000 - mob.getHealth() - damage) < 0.1; }
    private static void pack(UUID id, ArvorisEntity... pack) { for (ArvorisEntity beast : pack) { CompoundTag tag = new CompoundTag(); beast.addAdditionalSaveData(tag); tag.putUUID("Pack", id); beast.readAdditionalSaveData(tag); } }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "arvoris_bite")
    public static void theBiteOnlyHurtsAsTheJawsShut(GameTestHelper helper) {
        floor(helper);
        double[] at = {1.1, 1.8, 1.4, 0.9, 1.5}; int[] up = {0, 0, 0, 2, 1}; Mob[] stay = new Mob[5];
        for (int i = 0; i < 5; i++) {   // near, far, a small one, high up, on a ledge
            if (up[i] > 0) helper.setBlock(new BlockPos(6 + i * 12, 1 + up[i], 6 + (int) (at[i] + 0.5)), Blocks.OBSIDIAN);
            ArvorisEntity beast = beast(helper, 6.5 + i * 12, 2, 6.5); stay[i] = victim(helper, i == 2 ? EntityType.CHICKEN : EntityType.VILLAGER, 6.5 + i * 12, 2 + up[i], 6.5 + at[i]); beast.setTarget(stay[i]); beast.act(ArvorisEntity.BITE);
        }
        ArvorisEntity other = beast(helper, 30.5, 2, 36.5); Mob leaves = villager(helper, 30.5, 2, 38); other.setTarget(leaves); other.act(ArvorisEntity.BITE);
        helper.runAfterDelay(ArvorisEntity.BITE_HIT - 2, () -> { for (Mob mob : stay) helper.assertTrue(mob.getHealth() == 1000, "It opens its mouth first"); leaves.setPos(leaves.getX() + 3, leaves.getY(), leaves.getZ()); });
        helper.runAfterDelay(ArvorisEntity.BITE_HIT + 3, () -> {
            for (int i = 0; i < 5; i++) helper.assertTrue(lost(stay[i], 8), "It bites, 8, number " + i + ": " + stay[i].getHealth());
            helper.assertTrue(leaves.getHealth() == 1000, "Its jaws shut on nothing if they stepped aside: " + leaves.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "arvoris_kick")
    public static void theSickleClawHurtsWhoIsAgainstIt(GameTestHelper helper) {
        floor(helper);
        ArvorisEntity beast = beast(helper, 20.5, 2, 20.5), hunter = beast(helper, 40.5, 2, 20.5, true);
        Mob close = villager(helper, 20.5, 2, 21.4), farther = villager(helper, 20.5, 2, 23.6), behind = villager(helper, 20.5, 2, 19.2), prey = villager(helper, 40.5, 2, 21.6);
        beast.setTarget(close); beast.act(ArvorisEntity.KICK); hunter.setTarget(prey); boolean[] kicked = {false}, bitten = {false};
        helper.runAfterDelay(ArvorisEntity.KICK_HIT - 2, () -> helper.assertTrue(close.getHealth() == 1000, "It lifts its foot first"));
        helper.runAfterDelay(ArvorisEntity.KICK_HIT + 3, () -> helper.assertTrue(lost(close, 6) && farther.getHealth() == 1000 && behind.getHealth() == 1000, "6 to whoever is against its chest, and to no one else: " + close.getHealth() + ", " + farther.getHealth() + ", " + behind.getHealth()));
        helper.onEachTick(() -> { kicked[0] |= hunter.action() == ArvorisEntity.KICK; bitten[0] |= hunter.action() == ArvorisEntity.BITE; });
        helper.runAfterDelay(55, () -> { helper.assertTrue(kicked[0] || bitten[0], "It fights by itself"); helper.assertTrue(prey.getHealth() < 1000, "and hurts: " + prey.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "arvoris_leap")
    public static void theLeapLandsOnItsPreyAndHoldsItThere(GameTestHelper helper) {
        floor(helper);
        double[] far = {4, 8, 12.5, 7}; int[] up = {0, 0, 0, 3}; Mob[] prey = new Mob[4]; ArvorisEntity[] beasts = new ArvorisEntity[4];
        for (int i = 0; i < 4; i++) {
            int x = 8 + i * 13; if (up[i] > 0) fill(helper, Blocks.OBSIDIAN, x - 2, 2, 8 + (int) far[i] - 1, x + 2, 1 + up[i], 8 + (int) far[i] + 3);
            beasts[i] = led(helper, x + 0.5, 2, 8.5); prey[i] = villager(helper, x + 0.5, 2 + up[i], 8.5 + far[i]);
        }
        ArvorisEntity under = led(helper, 20.5, 2, 45.5); Mob safe = villager(helper, 20.5, 2, 52.5); fill(helper, Blocks.OAK_LEAVES, 17, 4, 43, 24, 4, 54);   // low branches over both
        helper.runAfterDelay(5, () -> { for (int i = 0; i < 4; i++) { beasts[i].setTarget(prey[i]); beasts[i].act(ArvorisEntity.COIL); } under.setTarget(safe); under.act(ArvorisEntity.COIL); });
        helper.runAfterDelay(5 + ArvorisEntity.COIL_TICKS + 2, () -> { for (ArvorisEntity beast : beasts) helper.assertTrue(beast.action() == ArvorisEntity.LEAP, "It leaps: " + beast.action()); helper.assertTrue(under.action() == ArvorisEntity.NONE, "It does not leap into the branches: " + under.action()); });
        helper.runAfterDelay(50, () -> {
            for (int i = 0; i < 4; i++) {
                helper.assertTrue(lost(prey[i], 8), "It lands on it, 8, number " + i + ": " + prey[i].getHealth() + ", " + beasts[i].distanceTo(prey[i]) + " away");
                helper.assertTrue(beasts[i].distanceTo(prey[i]) < 1.6 && beasts[i].action() != ArvorisEntity.LEAP, "and stays by it, number " + i + ": " + beasts[i].distanceTo(prey[i]));
            }
            helper.assertTrue(prey[0].hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && prey[0].getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 3, "It holds it there");
            helper.assertTrue(safe.getHealth() == 1000 && under.distanceTo(safe) > 6, "Under low branches they are safe from it"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "arvoris_bush")
    public static void theBushWaitsUntilItsPreyIsNear(GameTestHelper helper) {
        floor(helper);
        ArvorisEntity beast = beast(helper, 30.5, 2, 10.5, true); Mob prey = villager(helper, 30.5, 2, 30.5); boolean[] leapt = {false};
        beast.hide(600); beast.setTarget(prey);
        helper.assertTrue(beast.hiding() && !beast.canBeSeenAsEnemy(), "No one takes a bush for an enemy");
        Vec3 there = beast.position();
        helper.onEachTick(() -> leapt[0] |= beast.action() == ArvorisEntity.LEAP);
        helper.runAfterDelay(40, () -> { helper.assertTrue(beast.hiding() && beast.position().distanceTo(there) < 0.2, "It waits, still, with its prey 20 blocks away"); prey.setPos(prey.getX(), prey.getY(), prey.getZ() - 11); });
        helper.runAfterDelay(80, () -> { helper.assertTrue(leapt[0] && !beast.hiding() && beast.canBeSeenAsEnemy(), "It leaps out as its prey comes near"); helper.assertTrue(prey.getHealth() <= 992, "right onto it: " + prey.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "arvoris_charge")
    public static void theChargeHurtsThoseInItsWayAndMindsWallsAndCliffs(GameTestHelper helper) {
        floor(helper);
        ArvorisEntity open = led(helper, 10.5, 2, 10.5), wall = led(helper, 25.5, 2, 10.5), cliff = led(helper, 40.5, 5, 10.5);
        Mob first = villager(helper, 10.5, 2, 15), second = villager(helper, 10.5, 2, 18), aside = villager(helper, 13.5, 2, 16), behindWall = villager(helper, 25.5, 2, 18.5), below = villager(helper, 40.5, 2, 19.5);
        fill(helper, Blocks.OBSIDIAN, 22, 2, 16, 28, 5, 16); fill(helper, Blocks.OBSIDIAN, 38, 2, 8, 42, 4, 15);
        helper.setBlock(new BlockPos(40, 1, 25), Blocks.OBSIDIAN); fill(helper, Blocks.AIR, 36, 1, 16, 45, 1, 24); below.setNoGravity(true);
        helper.runAfterDelay(5, () -> { open.setTarget(second); wall.setTarget(behindWall); cliff.setTarget(below); for (ArvorisEntity beast : List.of(open, wall, cliff)) beast.act(ArvorisEntity.CROUCH); });
        helper.runAfterDelay(5 + ArvorisEntity.CROUCH_TICKS - 2, () -> helper.assertTrue(first.getHealth() == 1000 && open.position().distanceTo(helper.absoluteVec(new Vec3(10.5, 2, 10.5))) < 0.3, "It lowers its head first"));
        helper.runAfterDelay(50, () -> {
            helper.assertTrue(lost(first, 6) && lost(second, 6) && aside.getHealth() == 1000, "6 to each one in its way, and once: " + first.getHealth() + ", " + second.getHealth() + ", " + aside.getHealth());
            helper.assertTrue(behindWall.getHealth() == 1000 && wall.getZ() < helper.absolutePos(new BlockPos(25, 2, 16)).getZ() && !wall.isInWall(), "It stops at the wall");
            helper.assertTrue(cliff.getY() > helper.absolutePos(new BlockPos(40, 4, 15)).getY(), "It does not run off a cliff"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "arvoris_pack")
    public static void thePackTakesTurnsRoundItsPrey(GameTestHelper helper) {
        floor(helper);
        Mob prey = villager(helper, 30.5, 2, 30.5); ArvorisEntity[] pack = new ArvorisEntity[4]; boolean[] had = new boolean[4]; int[] least = {9}, most = {0}; double[] spread = {0};
        for (int i = 0; i < 4; i++) { pack[i] = beast(helper, 27.5 + i * 2, 2, 24.5, true); pack[i].setTarget(prey); } pack(new UUID(7, 7), pack);
        prey.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);   // it stands its ground: mindless, it would only slide away from them to the wall of the arena
        helper.onEachTick(() -> {
            if (helper.getTick() < 20) return;
            int now = 0; for (int i = 0; i < 4; i++) { if (pack[i].action() == ArvorisEntity.NONE && pack[i].myTurn(prey)) { now++; had[i] = true; } if (pack[i].action() != ArvorisEntity.NONE) had[i] = true; }
            most[0] = Math.max(most[0], now); double south = 0, north = 0; for (ArvorisEntity beast : pack) { south = Math.max(south, beast.getZ() - prey.getZ()); north = Math.max(north, prey.getZ() - beast.getZ()); }
            spread[0] = Math.max(spread[0], Math.min(south, north));
        });
        helper.runAfterDelay(180, () -> {
            helper.assertTrue(pack[0].pack(prey).size() == 4, "One pack: " + pack[0].pack(prey).size());
            helper.assertTrue(most[0] <= 2, "Half of them at a time, got " + most[0]); for (boolean one : had) helper.assertTrue(one, "Each has its turn");
            helper.assertTrue(spread[0] > 1, "They surround it, got " + spread[0]); helper.assertTrue(prey.getHealth() < 1000, "and hurt it"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "arvoris_fear")
    public static void itFleesFromAnArkarnis(GameTestHelper helper) {
        floor(helper);
        ArvorisEntity beast = beast(helper, 30.5, 2, 30.5, true); var arkarnis = helper.spawnWithNoFreeWill(MonsterUpdate3.ARKARNIS.get(), new Vec3(30.5, 2, 22.5));
        boolean[] afraid = {false}; double before = beast.distanceTo(arkarnis); beast.setTarget(villager(helper, 30.5, 2, 26.5));
        helper.onEachTick(() -> afraid[0] |= beast.afraid());
        helper.runAfterDelay(60, () -> { helper.assertTrue(afraid[0] && beast.distanceTo(arkarnis) > before + 3, "It runs from it: " + before + ", " + beast.distanceTo(arkarnis)); helper.assertTrue(beast.getTarget() == null, "and forgets its prey"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "arvoris_body")
    public static void allOfItsBodyCanBeHurtAndItDiesInItsOwnTime(GameTestHelper helper) {
        floor(helper);
        ArvorisEntity beast = beast(helper, 30.5, 2, 30.5); var source = helper.getLevel().damageSources().generic();
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(beast.getParts().length == 8, "Head, snout, neck, chest and tail");
            for (PartEntity<?> part : beast.getParts()) {
                float before = beast.getHealth(); beast.invulnerableTime = 0;
                helper.assertTrue(part.position().distanceTo(beast.position()) < 2.6, "It is where its body is: " + part.position().subtract(beast.position()));
                helper.assertTrue(part.hurt(source, 1) && beast.getHealth() < before, "It can be hurt there");
            }
            double head = beast.getParts()[1].getZ() - beast.getZ(), tail = beast.getParts()[7].getZ() - beast.getZ();
            helper.assertTrue(head > 1 && tail < -1, "From its head to its tail: " + head + ", " + tail);
            beast.invulnerableTime = 0; beast.kill();
        });
        helper.runAfterDelay(3 + ArvorisEntity.DEATH_TICKS - 5, () -> helper.assertTrue(!beast.isRemoved(), "It falls first"));
        helper.runAfterDelay(3 + ArvorisEntity.DEATH_TICKS + 5, () -> { helper.assertTrue(beast.isRemoved(), "and then it is gone"); helper.succeed(); });
    }

    @GameTest(template = "large", timeoutTicks = 60, batch = "arvoris_egg")
    public static void whatComesOutOfItsEggCanBeTamed(GameTestHelper helper) {
        MonsterEgg egg = MonsterEgg.EGGS.get("arvoris").get(); BlockPos nest = new BlockPos(6, 2, 6), pos = helper.absolutePos(nest); var level = helper.getLevel();
        fill(helper, Blocks.STONE, 1, 1, 1, 14, 1, 14); helper.setBlock(nest, egg);
        for (int i = 0; i < 3; i++) egg.develop(level.getBlockState(pos), level, pos);
        var young = level.getEntitiesOfClass(ArvorisEntity.class, helper.getBounds());
        helper.assertTrue(young.size() == 1 && young.get(0).isBaby() && young.get(0).getAge() <= -Hatchling.GROWTH + 5 && !Hatchling.is(young.get(0)) && young.get(0).isPersistenceRequired(), "A little Arvoris: " + young);
        ArvorisEntity pet = young.get(0); @SuppressWarnings("removal") var player = helper.makeMockServerPlayerInLevel(); player.setGameMode(GameType.SURVIVAL); player.moveTo(Vec3.atBottomCenterOf(pos.offset(3, 0, 0)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHICKEN, 64));
        for (int i = 0; i < 80 && !pet.isTame(); i++) pet.mobInteract(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(pet.isTame() && pet.isOwnedBy(player) && pet.action() == ArvorisEntity.EAT, "Raw chicken tames it, out of the hand");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        // the one that guards the nest goes after whoever takes an egg; the pet does not, not even grown up
        pet.setAge(0); ArvorisEntity guard = beast(helper, 10.5, 2, 10.5); helper.setBlock(nest, egg);
        var thief = helper.makeMockPlayer(GameType.SURVIVAL); thief.setPos(Vec3.atBottomCenterOf(pos)); pet.setOwnerUUID(thief.getUUID());
        egg.playerWillDestroy(level, pos, level.getBlockState(pos), thief);
        helper.assertTrue(guard.getTarget() == thief && pet.getTarget() == null, "Its kind defends the nest, but not against its own master");
        guard.discard(); pet.discard(); player.discard(); helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void itLivesInForestsAndInJungles(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess(); var biomes = access.registryOrThrow(Registries.BIOME);
        var nest = access.registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "arvoris_nest")).biomes();
        for (var biome : List.of(Biomes.FOREST, Biomes.DARK_FOREST, Biomes.JUNGLE, Biomes.BAMBOO_JUNGLE)) helper.assertTrue(biomes.getHolderOrThrow(biome).is(ArvorisEntity.BIOMES) && nest.contains(biomes.getHolderOrThrow(biome)), "It lives and nests in " + biome.location());
        for (var biome : List.of(Biomes.PLAINS, Biomes.DESERT, Biomes.OCEAN)) helper.assertTrue(!biomes.getHolderOrThrow(biome).is(ArvorisEntity.BIOMES), "but not in " + biome.location());
        helper.succeed();
    }
}
