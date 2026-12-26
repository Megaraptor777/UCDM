package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Shogalla's bite, flame, volleys and roar, its sleep, its body, how it wades and rams, and what it leaves. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class ShogallaGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    /** Facing south (+z). */
    private static ShogallaEntity beast(GameTestHelper helper, double x, double y, double z, boolean free) {
        ShogallaEntity beast = free ? helper.spawn(MonsterUpdate8.SHOGALLA.get(), new Vec3(x, y, z)) : helper.spawnWithNoFreeWill(MonsterUpdate8.SHOGALLA.get(), new Vec3(x, y, z));
        beast.targetSelector.removeAllGoals(goal -> true); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    /** Still, and hard to kill. */
    private static Mob victim(GameTestHelper helper, double x, double y, double z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.PIG, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); mob.setHealth(1000); return mob;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "shogalla_bite")
    public static void theBiteOnlyHurtsAsTheJawsShut(GameTestHelper helper) {
        floor(helper);
        double[] at = {4.2, 5.5, 8, 10}; int[] x = {10, 24, 38, 52}; Mob[] stay = new Mob[4]; ShogallaEntity[] beasts = new ShogallaEntity[4];
        for (int i = 0; i < 4; i++) { beasts[i] = beast(helper, x[i] + 0.5, 2, 6.5, false); stay[i] = victim(helper, x[i] + 0.5, 2, 6.5 + at[i]); beasts[i].setTarget(stay[i]); beasts[i].act(ShogallaEntity.BITE); }
        ShogallaEntity other = beast(helper, 30.5, 2, 36.5, false); Mob leaves = victim(helper, 30.5, 2, 44.5); other.setTarget(leaves); other.act(ShogallaEntity.BITE);
        helper.runAfterDelay(ShogallaEntity.BITE_HIT - 2, () -> {
            for (Mob mob : stay) helper.assertTrue(mob.getHealth() == 1000, "It rears its head first");
            leaves.setPos(leaves.getX() + 4, leaves.getY(), leaves.getZ());
        });
        helper.runAfterDelay(ShogallaEntity.BITE_HIT + 3, () -> {
            for (int i = 0; i < 4; i++) helper.assertTrue(stay[i].getHealth() <= 965.01F && stay[i].getHealth() > 960 && stay[i].isOnFire(), "It bites, 35 and fire, what is " + at[i] + " away: " + stay[i].getHealth());
            helper.assertTrue(leaves.getHealth() == 1000, "Its jaws shut on nothing if they stepped aside: " + leaves.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "shogalla_bite_up")
    public static void itBitesWhatStandsAboveIt(GameTestHelper helper) {
        floor(helper);
        for (int y = 2; y < 9; y++) for (int x = 28; x < 34; x++) for (int z = 27; z < 33; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        ShogallaEntity beast = beast(helper, 30.5, 2, 20.5, false); Mob up = victim(helper, 30.5, 9, 28.5); beast.setTarget(up); beast.act(ShogallaEntity.BITE);
        helper.runAfterDelay(ShogallaEntity.BITE_HIT + 2, () -> { helper.assertTrue(up.getHealth() < 970, "It reaches up to 7 blocks above its feet: " + up.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "shogalla_flame")
    public static void theFlameBurnsWhoStaysAndMissesWhoRuns(GameTestHelper helper) {
        floor(helper);
        ShogallaEntity one = beast(helper, 12.5, 2, 10.5, false), other = beast(helper, 40.5, 2, 10.5, false);
        Mob stays = victim(helper, 12.5, 2, 24.5), runs = victim(helper, 40.5, 2, 24.5); ShogallaEntity kin = beast(helper, 20.5, 2, 30.5, false);
        one.setTarget(stays); other.setTarget(runs); one.act(ShogallaEntity.FLAME); other.act(ShogallaEntity.FLAME);
        int[] t = {0}; float[] first = {0};
        helper.onEachTick(() -> {
            t[0]++;
            if (t[0] <= ShogallaEntity.FLAME_WINDUP - 1) helper.assertTrue(stays.getHealth() == 1000 && runs.getHealth() == 1000, "The spines light up first, for a second");
            if (t[0] > ShogallaEntity.FLAME_WINDUP - 4 && t[0] < 62) runs.setPos(runs.getX() + 0.27, runs.getY(), runs.getZ());   // as a player sprints
            if (t[0] == 40) first[0] = stays.getHealth();
        });
        helper.runAfterDelay(66, () -> {
            float burnt = 1000 - stays.getHealth(), singed = 1000 - runs.getHealth();
            helper.assertTrue(burnt >= 36 && burnt <= 3 * 20 + 6 && stays.isOnFire(), "3 damage every 2 ticks to who stays: " + burnt);
            helper.assertTrue(stays.getHealth() < first[0], "It keeps burning, whatever the invulnerability frames");
            helper.assertTrue(singed < burnt / 3, "Who runs sideways outruns it: " + singed + " against " + burnt);
            helper.assertTrue(kin.getHealth() == kin.getMaxHealth(), "Never its kind"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "shogalla_flame_wall")
    public static void theFlameStopsAtAWall(GameTestHelper helper) {
        floor(helper);
        for (int x = 24; x < 38; x++) for (int y = 2; y < 16; y++) helper.setBlock(new BlockPos(x, y, 22), Blocks.OBSIDIAN);
        ShogallaEntity beast = beast(helper, 30.5, 2, 10.5, false); Mob behind = victim(helper, 30.5, 2, 25.5); beast.setTarget(behind); beast.act(ShogallaEntity.FLAME);
        helper.runAfterDelay(66, () -> { helper.assertTrue(behind.getHealth() == 1000, "It does not go through the wall: " + behind.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "shogalla_volley")
    public static void aVolleyLeavesOneByOneWithItsFeetPlanted(GameTestHelper helper) {
        floor(helper);
        ShogallaEntity beast = beast(helper, 30.5, 2, 10.5, true); Mob pig = victim(helper, 30.5, 2, 40.5); beast.setTarget(pig); beast.startSpit(3); Vec3 stood = beast.position();
        int[] t = {0}; var balls = new java.util.HashMap<Integer, Integer>();
        helper.onEachTick(() -> {
            t[0]++;
            for (ShogallaFireballEntity ball : helper.getLevel().getEntitiesOfClass(ShogallaFireballEntity.class, beast.getBoundingBox().inflate(40))) balls.putIfAbsent(ball.getId(), t[0]);
            if (beast.spitting()) helper.assertTrue(beast.position().distanceTo(stood) < 0.3, "Its feet stay planted");
        });
        helper.runAfterDelay(80, () -> {
            var when = balls.values().stream().sorted().toList();
            helper.assertTrue(when.size() == 3 && when.get(0) >= ShogallaEntity.SPIT_WINDUP && when.get(1) - when.get(0) == ShogallaEntity.SPIT_GAP && when.get(2) - when.get(1) == ShogallaEntity.SPIT_GAP, "Three fireballs, one after another: " + when);
            helper.assertTrue(pig.getHealth() <= 980, "The first goes straight at it: " + pig.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "shogalla_roar")
    public static void itRoarsAndOnlyThenTurnsOnTheNearest(GameTestHelper helper) {
        floor(helper);
        ShogallaEntity beast = beast(helper, 30.5, 2, 30.5, false); Mob far = victim(helper, 30.5, 2, 48.5), near = victim(helper, 20.5, 2, 30.5); beast.setTarget(far); beast.rage();
        helper.runAfterDelay(ShogallaEntity.ROAR_TURN - 3, () -> helper.assertTrue(beast.getTarget() == far && beast.action() == ShogallaEntity.ROAR, "It roars first"));
        helper.runAfterDelay(ShogallaEntity.ROAR_TICKS + 3, () -> {
            helper.assertTrue(beast.getTarget() == near && beast.action() == ShogallaEntity.NONE, "Then it turns on the nearest: " + beast.getTarget());
            helper.assertTrue(far.getHealth() == 1000 && near.getHealth() == 1000, "The roar harms no one"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 800, batch = "shogalla_fight")
    public static void itFightsOnItsOwn(GameTestHelper helper) {
        floor(helper);
        ShogallaEntity beast = beast(helper, 30.5, 2, 12.5, true); Mob pig = victim(helper, 30.5, 2, 42.5); beast.setTarget(pig); boolean[] did = {false, false}; double[] nearest = {99};
        helper.onEachTick(() -> {
            did[0] |= beast.action() == ShogallaEntity.BITE; did[1] |= beast.breathing() || beast.spitting(); nearest[0] = Math.min(nearest[0], beast.distanceTo(pig)); if (beast.getTarget() == null) beast.setTarget(pig);
        });
        helper.succeedWhen(() -> helper.assertTrue(did[0] && did[1] && pig.getHealth() < 900 && nearest[0] < 12, "It walks up, bites and breathes fire: " + did[0] + " " + did[1] + " " + pig.getHealth() + " " + nearest[0] + " " + pig.position().subtract(beast.position()) + " action " + beast.action()));
    }

    /** Its fire and its bite aim apart: a bite right after the flames once began with where the fire went, and sank its whole body into the ground. */
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "shogalla_aims")
    public static void aBiteAfterTheFlamesStaysAboveTheGround(GameTestHelper helper) {
        floor(helper);
        ShogallaEntity beast = beast(helper, 30.5, 2, 20.5, false); Mob prey = victim(helper, 30.5, 2, 34.5); beast.setTarget(prey); beast.act(ShogallaEntity.FLAME);
        helper.onEachTick(() -> {
            var aim = beast.biteAim(); helper.assertTrue(aim.x >= 0 && aim.x <= 1 && aim.y >= 0 && aim.y <= 1, "Its bite aims from 0 to 1, whatever its fire does: " + aim);
            helper.assertTrue(beast.mouth().y > beast.getY() + 0.5, "Its mouth stays above the ground: " + (beast.mouth().y - beast.getY()));
        });
        helper.runAfterDelay(50, () -> { prey.setPos(beast.getX(), beast.getY(), beast.getZ() + 2.5); beast.act(ShogallaEntity.BITE); });
        helper.runAfterDelay(100, helper::succeed);
    }

    /** Its own fireballs dig craters: whoever falls into one, or stands between its feet, is not safe there. */
    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "shogalla_hole")
    public static void noOneHidesInAHoleOrUnderIt(GameTestHelper helper) {
        for (int y = 1; y < 6; y++) for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.OBSIDIAN);
        int[][] hole = {{12, 0, 28}, {32, 2, 22}, {52, 2, 16}}; ShogallaEntity[] beasts = new ShogallaEntity[3]; Mob[] preys = new Mob[3];   // where, how deep, and how far along: under it, in a hole ahead, in a hole under it
        for (int i = 0; i < 3; i++) {
            for (int y = 6 - hole[i][1]; y < 6; y++) helper.setBlock(new BlockPos(hole[i][0], y, hole[i][2]), Blocks.AIR);
            beasts[i] = beast(helper, hole[i][0] + 0.5, 6, i == 1 ? 14.5 : hole[i][2] - 0.5, true); preys[i] = victim(helper, hole[i][0] + 0.5, 6 - hole[i][1], hole[i][2] + 0.5); beasts[i].setTarget(preys[i]);
        }
        boolean[] bitten = new boolean[3]; float[] had = {1000, 1000, 1000};
        helper.onEachTick(() -> { for (int i = 0; i < 3; i++) { bitten[i] |= had[i] - preys[i].getHealth() >= 34.9F; had[i] = preys[i].getHealth(); if (beasts[i].getTarget() == null) beasts[i].setTarget(preys[i]); } });
        helper.succeedWhen(() -> { for (int i = 0; i < 3; i++) helper.assertTrue(bitten[i], "It bites them there: " + i + " action " + beasts[i].action() + " away " + preys[i].position().subtract(beasts[i].position()) + " health " + had[i]); });
    }

    private static ShogallaEntity sleeper(GameTestHelper helper, double x, double z) {
        ShogallaEntity beast = helper.spawn(MonsterUpdate8.SHOGALLA.get(), new Vec3(x, 2, z)); var tag = new net.minecraft.nbt.CompoundTag(); beast.saveWithoutId(tag); tag.putBoolean("Sleeping", true); beast.load(tag); return beast;
    }
    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "shogalla_sleep")
    public static void itSleepsUntilSomeoneComesClose(GameTestHelper helper) {
        floor(helper);
        ShogallaEntity beast = sleeper(helper, 30.5, 14.5); Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(30.5, 2, 44.5)); Vec3 at = beast.position();
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(beast.asleep() && beast.getTarget() == null && beast.position().distanceTo(at) < 0.2 && beast.getBbHeight() < 6, "It sleeps, lying down, with someone 30 blocks away");
            Vec3 close = helper.absoluteVec(new Vec3(30.5, 2, 26.5)); zombie.setPos(close.x, close.y, close.z);
        });
        helper.runAfterDelay(56, () -> helper.assertTrue(beast.action() == ShogallaEntity.WAKE && beast.getBbHeight() > 12, "It wakes up when they come within 14 blocks: " + beast.action()));
        helper.succeedWhen(() -> helper.assertTrue(!beast.resting() && beast.getTarget() != null, "And hunts them"));
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "shogalla_wakes")
    public static void aHitWakesIt(GameTestHelper helper) {
        floor(helper);
        ShogallaEntity beast = sleeper(helper, 30.5, 30.5); var tag = new net.minecraft.nbt.CompoundTag();
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(beast.asleep(), "It sleeps"); beast.saveWithoutId(tag); helper.assertTrue(tag.getBoolean("Sleeping") && tag.getBoolean("Resident"), "It is saved asleep");
            beast.hurt(beast.damageSources().generic(), 5); helper.assertTrue(beast.action() == ShogallaEntity.WAKE, "A hit wakes it up"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "shogalla_body")
    public static void itsWholeBodyCanBeHit(GameTestHelper helper) {
        floor(helper);
        ShogallaEntity beast = beast(helper, 30.5, 2, 30.5, false); PartEntity<?>[] parts = beast.getParts();
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(parts.length == 9 && parts[0].getY() > beast.getY() + 9, "Its head is up there: " + (parts[0].getY() - beast.getY()));
            helper.assertTrue(parts[8].getZ() < beast.getZ() - 5, "Its tail is behind it: " + (parts[8].getZ() - beast.getZ()));
            for (PartEntity<?> part : parts) { float before = beast.getHealth(); beast.invulnerableTime = 0; part.hurt(beast.damageSources().generic(), 10); helper.assertTrue(beast.getHealth() == before - 10, "Each part takes the whole damage: " + part); }
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "shogalla_wades")
    public static void itWadesWithItsFeetOnTheBottom(GameTestHelper helper) {
        floor(helper);
        for (int x = 20; x < 42; x++) for (int z = 4; z < 60; z++) for (int y = 2; y < 6; y++) helper.setBlock(new BlockPos(x, y, z), x == 20 || x == 41 || z == 4 || z == 59 ? Blocks.OBSIDIAN : Blocks.WATER);
        ShogallaEntity beast = beast(helper, 31, 2, 12, false); double y = beast.getY(), z = beast.getZ();
        helper.onEachTick(() -> { if (beast.tickCount % 10 == 1) beast.getNavigation().moveTo(beast.getX(), y, helper.absoluteVec(new Vec3(31, 2, 50)).z, 1); helper.assertTrue(beast.getY() < y + 0.3, "It never leaves the bottom: " + (beast.getY() - y)); });
        helper.succeedWhen(() -> helper.assertTrue(beast.getZ() > z + 15, "It walks across: " + (beast.getZ() - z)));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "shogalla_rams")
    public static void itStillChargesThroughWalls(GameTestHelper helper) {
        floor(helper);
        for (int x = 1; x < 63; x++) for (int y = 2; y < 20; y++) helper.setBlock(new BlockPos(x, y, 26), Blocks.DIRT);
        ShogallaEntity beast = beast(helper, 30.5, 2, 12.5, true); Mob pig = victim(helper, 30.5, 2, 40.5); beast.setTarget(pig); boolean[] charged = {false};
        helper.onEachTick(() -> { charged[0] |= beast.charging(); if (beast.getTarget() == null) beast.setTarget(pig); });
        helper.succeedWhen(() -> helper.assertTrue(charged[0] && beast.getZ() > helper.absoluteVec(new Vec3(0, 0, 27)).z, "It breaks through and goes on: " + charged[0]));
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void whatTheShogallaLeaves(GameTestHelper helper) {
        ShogallaEntity beast = MonsterUpdate8.SHOGALLA.get().create(helper.getLevel()); beast.setPos(helper.absoluteVec(new Vec3(1, 2, 1)));
        DamageSource source = beast.damageSources().generic();
        var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(beast.getLootTable());
        for (int i = 0; i < 20; i++) {
            List<ItemStack> drops = table.getRandomItems(new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.THIS_ENTITY, beast).withParameter(LootContextParams.ORIGIN, beast.position()).withParameter(LootContextParams.DAMAGE_SOURCE, source).create(LootContextParamSets.ENTITY));
            int steaks = drops.stream().filter(s -> s.is(MonsterUpdate8.SHOGALLA_STEAK)).mapToInt(ItemStack::getCount).sum(), glands = drops.stream().filter(s -> s.is(MonsterUpdate8.FIRE_GLAND)).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(steaks >= 3 && steaks <= 6 && glands == 1 && drops.stream().noneMatch(s -> s.is(net.minecraft.world.item.Items.COOKED_BEEF)), "3 to 6 steaks, one gland and no beef: " + drops);
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL); new ItemStack(MonsterUpdate8.SHOGALLA_STEAK.get()).finishUsingItem(helper.getLevel(), player);
        var effect = player.getEffect(MobEffects.FIRE_RESISTANCE); helper.assertTrue(effect != null && effect.getDuration() == MonsterUpdate8.STEAK_TICKS, "The steak keeps fire away for a minute: " + effect);
        helper.assertTrue(new ItemStack(MonsterUpdate8.FIRE_GLAND.get()).getBurnTime(RecipeType.SMELTING) == 40000, "The gland smelts 200 items");
        helper.succeed();
    }
}
