package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Jumpy Lurker's leap, bite, hop and spit, how a pack takes turns, how it climbs, its body and its death; and what its tendon brews. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class JumpyLurkerGameTests {
    private static final int BITE = JumpyLurkerEntity.BITE, HIT = JumpyLurkerEntity.BITE_HIT, SPIT = JumpyLurkerEntity.SPIT, COIL = JumpyLurkerEntity.COIL, LEAP = JumpyLurkerEntity.LEAP, LAND = JumpyLurkerEntity.LAND, BACK = JumpyLurkerEntity.BACK;
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN); }
    private static void fill(GameTestHelper helper, int x0, int y0, int z0, int x1, int y1, int z1) { for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.OBSIDIAN); }
    /** Facing south (+z). */
    private static JumpyLurkerEntity beast(GameTestHelper helper, double x, double y, double z, boolean free) {
        var type = UCDM.JUMPY_LURKER.get(); Vec3 at = new Vec3(x, y, z);
        JumpyLurkerEntity beast = free ? helper.spawn(type, at) : helper.spawnWithNoFreeWill(type, at);
        beast.targetSelector.removeAllGoals(goal -> true); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    /** Its brain is on, so that it moves as it does in the game, but it decides nothing. */
    private static JumpyLurkerEntity led(GameTestHelper helper, double x, double y, double z) { JumpyLurkerEntity beast = beast(helper, x, y, z, true); beast.goalSelector.removeAllGoals(goal -> true); return beast; }
    /** Still, and hard to kill. */
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, double x, double y, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); mob.setHealth(1000); mob.setYRot(180); mob.setYBodyRot(180); mob.setYHeadRot(180); return mob;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "jumpy_lurker_leap")
    public static void itLandsWhereItsPreyWasAndBitesOnlyWhoStayed(GameTestHelper helper) {
        floor(helper);
        double[] far = {4.5, 8, 15, 9, 9}; JumpyLurkerEntity[] beasts = new JumpyLurkerEntity[5]; Mob[] prey = new Mob[5]; Vec3[] was = new Vec3[5]; double[] top = new double[5]; boolean[] landed = new boolean[5];
        fill(helper, 38, 2, 14, 42, 3, 18);   // the fourth stands on a ledge
        for (int i = 0; i < 5; i++) { beasts[i] = led(helper, 6.5 + i * 11 + (i == 3 ? 1 : 0), 2, 6.5); prey[i] = victim(helper, EntityType.VILLAGER, beasts[i].getX() - helper.absolutePos(BlockPos.ZERO).getX(), i == 3 ? 4 : 2, 6.5 + far[i]); beasts[i].setTarget(prey[i]); beasts[i].act(COIL); was[i] = prey[i].position(); }
        helper.runAfterDelay(JumpyLurkerEntity.COIL_TICKS - 2, () -> { for (JumpyLurkerEntity beast : beasts) helper.assertTrue(beast.action() == COIL && beast.onGround(), "It coils first"); });
        helper.runAfterDelay(JumpyLurkerEntity.COIL_TICKS + 3, () -> { helper.assertTrue(beasts[4].action() == LEAP, "Off it goes"); prey[4].setPos(prey[4].getX() + 3, prey[4].getY(), prey[4].getZ()); });
        helper.onEachTick(() -> { for (int i = 0; i < 5; i++) {
            top[i] = Math.max(top[i], beasts[i].getY() - was[i].y);
            if (beasts[i].action() == LEAP) helper.assertTrue(prey[i].getHealth() == 1000, "Nothing hurts until it lands, number " + i);
            if (beasts[i].action() == LAND && !landed[i]) { landed[i] = true; double short0 = beasts[i].position().subtract(was[i]).horizontalDistance(); helper.assertTrue(short0 > 0.9 && short0 < 1.7 && Math.abs(beasts[i].getY() - was[i].y) < 0.1, "It lands right in front of where it was, number " + i + ": " + short0 + " " + (beasts[i].getY() - was[i].y)); }
        } });
        helper.runAfterDelay(55, () -> {
            for (int i = 0; i < 5; i++) helper.assertTrue(landed[i], "It landed, number " + i);
            for (int i = 0; i < 4; i++) helper.assertTrue(Math.abs(prey[i].getHealth() - 993) < 1.5 && prey[i].hasEffect(MobEffects.POISON), "7 and Poison, once, number " + i + ": " + prey[i].getHealth());
            helper.assertTrue(prey[4].getHealth() == 1000, "Who steps aside escapes: " + prey[4].getHealth()); helper.assertTrue(top[2] > top[0] + 0.8, "The farther, the higher: " + top[0] + " " + top[2]); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "jumpy_lurker_roof")
    public static void itLeapsLowUnderACeilingAndNotAtAllThroughAWall(GameTestHelper helper) {
        floor(helper); fill(helper, 8, 5, 4, 14, 5, 30); fill(helper, 28, 2, 12, 34, 14, 12);
        JumpyLurkerEntity low = led(helper, 11.5, 2, 8.5); Mob under = victim(helper, EntityType.VILLAGER, 11.5, 2, 20.5); low.setTarget(under); low.act(COIL);
        JumpyLurkerEntity walled = beast(helper, 31.5, 2, 8.5, true); Mob behind = victim(helper, EntityType.VILLAGER, 31.5, 2, 16.5); boolean[] leapt = {false};
        helper.onEachTick(() -> { if (walled.getTarget() != behind) walled.setTarget(behind); if (walled.getZ() < behind.getZ() - 5 && walled.action() == LEAP) leapt[0] = true; });
        helper.runAfterDelay(45, () -> { helper.assertTrue(under.getHealth() < 1000, "Low, it still gets there: " + low.position().subtract(under.position())); helper.assertTrue(!leapt[0], "It does not leap at a wall"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "jumpy_lurker_bite")
    public static void theBiteOnlyHurtsAsTheJawsShut(GameTestHelper helper) {
        floor(helper);
        double[] at = {1, 1.5, 1.9, 1.3, 1.2}; Mob[] stay = new Mob[5];
        for (int i = 0; i < 5; i++) {   // near, far, farther, on a ledge, a small one
            if (i == 3) helper.setBlock(new BlockPos(6 + i * 12, 2, 7), Blocks.OBSIDIAN);
            JumpyLurkerEntity beast = beast(helper, 6.5 + i * 12, 2, i == 3 ? 6.3 : 6.5, false); stay[i] = victim(helper, i == 4 ? EntityType.CHICKEN : EntityType.VILLAGER, 6.5 + i * 12, i == 3 ? 3 : 2, 6.5 + at[i]); beast.setTarget(stay[i]); beast.act(BITE);
        }
        JumpyLurkerEntity other = beast(helper, 30.5, 2, 36.5, false); Mob leaves = victim(helper, EntityType.VILLAGER, 30.5, 2, 38); other.setTarget(leaves); other.act(BITE);
        helper.runAfterDelay(HIT - 2, () -> { for (Mob mob : stay) helper.assertTrue(mob.getHealth() == 1000, "It rears its head first"); leaves.setPos(leaves.getX() + 2.5, leaves.getY(), leaves.getZ()); });
        helper.runAfterDelay(HIT + 3, () -> {
            for (int i = 0; i < 5; i++) helper.assertTrue(Math.abs(stay[i].getHealth() - 993) < 1.1 && stay[i].hasEffect(MobEffects.POISON) && stay[i].getEffect(MobEffects.POISON).getAmplifier() == 0, "It bites, 7 and Poison, number " + i + ": " + stay[i].getHealth());
            helper.assertTrue(leaves.getHealth() == 1000, "Its jaws shut on nothing if they stepped aside: " + leaves.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "jumpy_lurker_back")
    public static void itBitesAndHopsAwayWhereItIsSafe(GameTestHelper helper) {
        floor(helper);
        JumpyLurkerEntity[] beasts = new JumpyLurkerEntity[3]; Vec3[] from = new Vec3[3]; Mob[] prey = new Mob[3]; boolean[] hopped = new boolean[3];
        for (int i = 0; i < 3; i++) { double z = i == 0 ? 20.5 : 40.5; beasts[i] = led(helper, 10.5 + i * 20, 2, z); prey[i] = victim(helper, EntityType.VILLAGER, 10.5 + i * 20, 2, z + 1.4); from[i] = beasts[i].position(); beasts[i].setTarget(prey[i]); beasts[i].act(BITE); }
        fill(helper, 27, 2, 38, 33, 6, 38); fill(helper, 27, 2, 39, 27, 6, 44); fill(helper, 33, 2, 39, 33, 6, 44);   // the second, in a corner
        for (int x = 44; x < 58; x++) for (int z = 34; z < 40; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.LAVA);   // the third, on the brink of lava
        helper.onEachTick(() -> { for (int i = 0; i < 3; i++) if (beasts[i].action() == BACK) hopped[i] = true; });
        helper.runAfterDelay(JumpyLurkerEntity.BITE_TICKS + JumpyLurkerEntity.BACK_TICKS + 3, () -> {
            Vec3 way = beasts[0].position().subtract(from[0]); helper.assertTrue(hopped[0] && way.z < -2.8 && way.z > -4.2 && Math.abs(way.x) < 0.2 && beasts[0].onGround() && beasts[0].action() == 0, "Three and a half blocks straight back: " + way);
            helper.assertTrue(!hopped[1], "Not into a wall"); helper.assertTrue(!beasts[2].isInLava() && beasts[2].isAlive() && beasts[2].getHealth() == 40, "Not into lava: " + beasts[2].position().subtract(from[2])); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "jumpy_lurker_spit")
    public static void itsThroatSwellsAndTheVenomComesOutOfItsMouth(GameTestHelper helper) {
        floor(helper);
        JumpyLurkerEntity beast = beast(helper, 30.5, 2, 12.5, false); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 24.5); beast.setTarget(prey); beast.act(SPIT); int[] t = {0, 0}; Vec3[] from = {null};
        helper.onEachTick(() -> {
            t[0]++; if (from[0] != null) return;
            var spits = helper.getLevel().getEntitiesOfClass(PoisonSpitEntity.class, beast.getBoundingBox().inflate(8)); if (!spits.isEmpty()) { t[1] = t[0]; var spit = spits.get(0); from[0] = spit.position().subtract(spit.getDeltaMovement().scale(spit.tickCount)).subtract(beast.position()); }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(prey.hasEffect(MobEffects.POISON) && prey.getHealth() < 1000, "The venom hits");
            helper.assertTrue(t[1] >= JumpyLurkerEntity.SPIT_WINDUP - 1 && t[1] <= JumpyLurkerEntity.SPIT_WINDUP + 2, "After 0.6 s: " + t[1]);
            helper.assertTrue(from[0].y > 0.9 && from[0].y < 1.7 && from[0].z > 1.1 && from[0].z < 2.2 && Math.abs(from[0].x) < 0.3, "Out of its mouth: " + from[0]);
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 460, batch = "jumpy_lurker_pack")
    public static void aPackTakesTurnsAndTheOthersGoRound(GameTestHelper helper) {
        floor(helper);
        JumpyLurkerEntity[] pack = new JumpyLurkerEntity[4]; int[] strikes = new int[4], was = new int[4], waits = {0}; double[] away = {0}; Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 30.5); int[] t = {0};
        for (int i = 0; i < 4; i++) pack[i] = beast(helper, 27 + i * 2.4, 2, 20.5, true);
        helper.onEachTick(() -> {
            t[0]++; int busy = 0; prey.setHealth(1000);
            for (int i = 0; i < 4; i++) {
                if (pack[i].getTarget() != prey) pack[i].setTarget(prey); int now = pack[i].action();
                if (now != was[i] && (now == COIL || now == BITE)) strikes[i]++; was[i] = now; if (now == COIL || now == LEAP) busy++;
                if (t[0] > 60 && now == 0 && !pack[i].myTurn()) { waits[0]++; away[0] += pack[i].distanceTo(prey); }
            }
            helper.assertTrue(busy <= 1, "Only one leaps at a time: " + busy);
        });
        helper.runAfterDelay(440, () -> {
            for (int i = 0; i < 4; i++) helper.assertTrue(strikes[i] > 0, "All of them get their turn: " + java.util.Arrays.toString(strikes));
            helper.assertTrue(waits[0] > 300 && away[0] / waits[0] > 3.8 && away[0] / waits[0] < 9, "Meanwhile they keep their distance: " + waits[0] + " " + away[0] / waits[0]); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 1500, batch = "jumpy_lurker_fight")
    public static void aloneItLeapsBitesAndHopsAwayAgainAndAgain(GameTestHelper helper) {
        floor(helper);
        JumpyLurkerEntity beast = beast(helper, 30.5, 2, 12.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 26.5); int[] seen = new int[7]; int[] was = {0};
        helper.onEachTick(() -> { if (beast.getTarget() != prey) beast.setTarget(prey); prey.setHealth(1000); int now = beast.action(); if (now != was[0]) seen[now]++; was[0] = now; });
        helper.succeedWhen(() -> helper.assertTrue(seen[LEAP] > 1 && seen[BITE] > 1 && seen[BACK] > 1, "It leaps, bites and hops away: " + java.util.Arrays.toString(seen)));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "jumpy_lurker_climb")
    public static void itClimbsAndLeapsFromTheWall(GameTestHelper helper) {
        floor(helper); fill(helper, 20, 2, 24, 40, 13, 34);
        JumpyLurkerEntity beast = beast(helper, 30.5, 2, 18.5, true); Mob above = victim(helper, EntityType.VILLAGER, 30.5, 14, 24.6), below = victim(helper, EntityType.VILLAGER, 30.5, 2, 15.5); int[] stage = {0}; double[] held = {0};
        helper.onEachTick(() -> {
            Mob prey = stage[0] < 1 ? above : below; if (beast.getTarget() != prey) beast.setTarget(prey); above.setHealth(1000);
            if (stage[0] == 0 && beast.wall(1) == 1 && beast.action() == 0 && beast.getY() > below.getY() + 4) { stage[0] = 1; beast.setTarget(below); beast.act(COIL); held[0] = beast.getY(); }
            else if (stage[0] == 1 && beast.action() == COIL) helper.assertTrue(Math.abs(beast.getY() - held[0]) < 0.3 && beast.wall(1) == 1, "It holds on to the wall as it coils: " + (beast.getY() - held[0]));
            else if (stage[0] == 1 && beast.action() == LEAP) stage[0] = 2;
            else if (stage[0] == 2 && beast.action() == LAND) { helper.assertTrue(beast.wall(1) == 0 && beast.position().subtract(below.position()).horizontalDistance() < 1.7, "Off the wall and on its prey: " + beast.position().subtract(below.position())); stage[0] = 3; }
        });
        helper.succeedWhen(() -> helper.assertTrue(stage[0] == 3 && below.getHealth() < 1000 && below.hasEffect(MobEffects.POISON), "From the wall it leaps at who is below: " + stage[0]));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "jumpy_lurker_body")
    public static void allOfItCanBeHitAndItDiesSlowly(GameTestHelper helper) {
        floor(helper);
        JumpyLurkerEntity beast = beast(helper, 30.5, 2, 30.5, false); int[] t = {0};
        helper.runAfterDelay(5, () -> {
            PartEntity<?>[] parts = beast.getParts(); helper.assertTrue(parts.length == 5, "Its head, neck, chest and abdomen");
            for (PartEntity<?> part : parts) { beast.setHealth(40); beast.invulnerableTime = 0; part.hurt(helper.getLevel().damageSources().generic(), 10); helper.assertTrue(beast.getHealth() < 40, "Each of them hurts it"); }
            helper.assertTrue(parts[0].getY() > beast.getY() + 1 && parts[0].getZ() > beast.getZ() + 0.9 && parts[4].getZ() < beast.getZ() - 0.9, "Where they are drawn: " + parts[0].position().subtract(beast.position()) + " " + parts[4].position().subtract(beast.position())); beast.kill();
        });
        helper.onEachTick(() -> { if (beast.isDeadOrDying() && !beast.isRemoved()) t[0]++; });
        helper.runAfterDelay(100, () -> { helper.assertTrue(beast.isRemoved() && Math.abs(t[0] - JumpyLurkerEntity.DEATH_TICKS) <= 2, "It curls up before it is gone: " + t[0]); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "jumpy_lurker_baby")
    public static void aHatchlingLeapsToo(GameTestHelper helper) {
        floor(helper);
        Mob baby = Hatchling.hatch(helper.getLevel(), UCDM.JUMPY_LURKER.get(), helper.absolutePos(new BlockPos(30, 2, 12))); JumpyLurkerEntity small = (JumpyLurkerEntity) baby; small.goalSelector.removeAllGoals(goal -> true); small.targetSelector.removeAllGoals(goal -> true);
        Mob prey = victim(helper, EntityType.CHICKEN, 30.5, 2, 15.5); small.setTarget(prey); small.act(COIL);
        helper.runAfterDelay(40, () -> { helper.assertTrue(small.getBbHeight() < 0.5 && prey.getHealth() < 1000 && prey.getHealth() > 998, "A small one, and a small bite: " + prey.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void itsTendonBrewsLeaping(GameTestHelper helper) {
        ItemStack tendon = new ItemStack(UCDM.JUMPY_LURKER_TENDON.get()), awkward = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD); var brewing = helper.getLevel().potionBrewing();
        helper.assertTrue(brewing.isIngredient(tendon) && brewing.hasMix(awkward, tendon), "It can be brewed");
        helper.assertTrue(brewing.mix(tendon, awkward).get(net.minecraft.core.component.DataComponents.POTION_CONTENTS).is(Potions.LEAPING), "Into a Potion of Leaping"); helper.succeed();
    }
}
