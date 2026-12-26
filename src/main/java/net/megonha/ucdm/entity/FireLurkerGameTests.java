package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Fire Lurker's bites, claws and breath, its body, how it climbs, swims in lava and dies. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class FireLurkerGameTests {
    private static final int BITE = FireLurkerEntity.BITE, HIT = FireLurkerEntity.BITE_HIT, BOTH = FireLurkerEntity.BREATH + 2;
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN); }
    /** Facing south (+z). */
    private static FireLurkerEntity beast(GameTestHelper helper, double x, double y, double z, boolean free) {
        var type = MonsterUpdate7.FIRE_LURKER.get(); Vec3 at = new Vec3(x, y, z);
        FireLurkerEntity beast = free ? helper.spawn(type, at) : helper.spawnWithNoFreeWill(type, at);
        beast.targetSelector.removeAllGoals(goal -> true); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    /** Still, and hard to kill. */
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, double x, double y, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); mob.setHealth(1000); return mob;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "fire_lurker_bite")
    public static void theBiteOnlyHurtsAsTheJawsShut(GameTestHelper helper) {
        floor(helper);
        double[] at = {1.8, 2.8, 3.6, 2.8, 2.5}; Mob[] stay = new Mob[5];
        for (int i = 0; i < 5; i++) {   // near, far, farther, on a ledge, a small one
            if (i == 3) for (int y = 2; y < 4; y++) for (int z = 8; z < 11; z++) helper.setBlock(new BlockPos(6 + i * 12, y, z), Blocks.OBSIDIAN);
            FireLurkerEntity beast = beast(helper, 6.5 + i * 12, 2, 6.5, false); stay[i] = victim(helper, i == 4 ? EntityType.CHICKEN : EntityType.VILLAGER, 6.5 + i * 12, i == 3 ? 4 : 2, 6.5 + at[i]); beast.setTarget(stay[i]); beast.act(BITE + i % 2);
        }
        FireLurkerEntity other = beast(helper, 30.5, 2, 36.5, false); Mob leaves = victim(helper, EntityType.VILLAGER, 30.5, 2, 39.3); other.setTarget(leaves); other.act(BITE);
        helper.runAfterDelay(HIT - 2, () -> { for (Mob mob : stay) helper.assertTrue(mob.getHealth() == 1000, "It rears its head first"); leaves.setPos(leaves.getX() + 3, leaves.getY(), leaves.getZ()); });
        helper.runAfterDelay(HIT + 3, () -> {
            for (int i = 0; i < 5; i++) helper.assertTrue(stay[i].getHealth() <= 984.01F && stay[i].getHealth() > 978 && stay[i].isOnFire(), "It bites, 16 and fire, number " + i + ": " + stay[i].getHealth());
            helper.assertTrue(leaves.getHealth() == 1000, "Its jaws shut on nothing if they stepped aside: " + leaves.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "fire_lurker_claw")
    public static void theClawsRendWhoIsUnderIt(GameTestHelper helper) {
        floor(helper);
        FireLurkerEntity beast = beast(helper, 12.5, 2, 12.5, false); Mob near = victim(helper, EntityType.VILLAGER, 12.5, 2, 13.6), behind = victim(helper, EntityType.VILLAGER, 12.5, 2, 9.5); beast.setTarget(near); beast.act(FireLurkerEntity.CLAW);
        FireLurkerEntity walled = beast(helper, 40.5, 2, 12.5, false); Mob safe = victim(helper, EntityType.VILLAGER, 40.5, 2, 16); for (int x = 36; x < 46; x++) for (int y = 2; y < 9; y++) helper.setBlock(new BlockPos(x, y, 14), Blocks.OBSIDIAN); walled.setTarget(safe); walled.act(BITE);
        helper.runAfterDelay(FireLurkerEntity.CLAW_HIT - 2, () -> helper.assertTrue(near.getHealth() == 1000, "It raises its hands first"));
        helper.runAfterDelay(HIT + 4, () -> {
            helper.assertTrue(near.getHealth() <= 984.01F && near.getHealth() > 978 && near.isOnFire(), "16 and fire: " + near.getHealth());
            helper.assertTrue(behind.getHealth() == 1000 && safe.getHealth() == 1000, "Not what is behind it, nor behind a wall"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "fire_lurker_fight")
    public static void itsHeadsTakeTurns(GameTestHelper helper) {
        floor(helper);
        FireLurkerEntity beast = beast(helper, 30.5, 2, 12.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 20.5); int[] was = {0, 0}, seen = new int[8]; Vec3[] from = {null};
        helper.onEachTick(() -> {
            if (beast.getTarget() != prey) beast.setTarget(prey); prey.setHealth(1000); prey.clearFire();
            int now = beast.action(); if (now >= FireLurkerEntity.BREATH && beast.ticks() == 6) from[0] = beast.position(); if (now >= FireLurkerEntity.BREATH && beast.ticks() > 6) helper.assertTrue(from[0] != null && beast.position().distanceTo(from[0]) < 0.3, "It stands still as it breathes"); if (now == was[0]) return; was[0] = now; seen[now]++;
            if (now != BITE && now != BITE + 1) return; helper.assertTrue(now != was[1], "Never the same head twice running"); was[1] = now;
        });
        helper.succeedWhen(() -> helper.assertTrue(seen[BITE] >= 2 && seen[BITE + 1] >= 2, "Both heads bite"));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "fire_lurker_breath")
    public static void theBreathWarnsAndStopsAtWallsAndSparesItsKin(GameTestHelper helper) {
        floor(helper);
        Mob[] prey = new Mob[5]; float[] lost = new float[5]; int[] t = {0, 0};
        for (int i = 0; i < 5; i++) {   // in the open, with Fire Resistance, behind a wall, one that runs, one head only
            FireLurkerEntity beast = beast(helper, 6.5 + i * 12, 2, 8.5, false); prey[i] = victim(helper, EntityType.VILLAGER, 6.5 + i * 12, 2, 14); beast.setTarget(prey[i]); beast.breathe(i == 4 ? 1 : 3);
        }
        prey[1].addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1000)); for (int x = 26; x < 36; x++) for (int y = 2; y < 9; y++) helper.setBlock(new BlockPos(x, y, 12), Blocks.OBSIDIAN);
        FireLurkerEntity kin = beast(helper, 6.5, 2, 18.5, false);
        helper.onEachTick(() -> {
            t[0]++; if (t[0] > FireLurkerEntity.BREATH_WINDUP) { double a = (t[0] - FireLurkerEntity.BREATH_WINDUP) * 0.038; prey[3].setPos(helper.absolutePos(BlockPos.ZERO).getX() + 42.5 + 5.6 * Math.sin(a), prey[3].getY(), helper.absolutePos(BlockPos.ZERO).getZ() + 8.5 + 5.6 * Math.cos(a)); }   // round it, as fast as a player walks
            for (int i = 0; i < 5; i++) { float now = 1000 - prey[i].getHealth(); if (now > 0 && t[1] == 0) t[1] = t[0]; lost[i] += now; prey[i].setHealth(1000); if (i != 1) prey[i].clearFire(); }
        });
        helper.runAfterDelay(FireLurkerEntity.BREATH_LENGTH + 3, () -> {
            String all = java.util.Arrays.toString(lost) + " first at " + t[1];
            helper.assertTrue(t[1] > FireLurkerEntity.BREATH_WINDUP, "Nothing burns before its throat has been lit 0.8 s: " + all);
            helper.assertTrue(lost[0] >= 150, "Both heads burn who stays: " + all); helper.assertTrue(Math.abs(lost[1] - lost[0] / 2) < 16, "Fire Resistance halves it: " + all);
            helper.assertTrue(lost[2] == 0, "Walls stop it: " + all); helper.assertTrue(lost[3] < lost[0] * 0.35, "Who runs round it gets away: " + all); helper.assertTrue(Math.abs(lost[4] - lost[0] / 2) < 16, "One head, half: " + all);
            helper.assertTrue(kin.getHealth() == kin.getMaxHealth(), "Never another Fire Lurker"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "fire_lurker_other_breaths")
    public static void wallsStopTheOtherBreathsToo(GameTestHelper helper) {
        floor(helper);
        for (int x = 1; x < 63; x++) for (int y = 2; y < 8; y++) helper.setBlock(new BlockPos(x, y, 14), Blocks.OBSIDIAN);
        IceLurkerEntity ice = helper.spawnWithNoFreeWill(MonsterUpdate7.ICE_LURKER.get(), new Vec3(12.5, 2, 9.5)); BoongalongEntity newt = helper.spawnWithNoFreeWill(MonsterUpdate7.BOONGALONG.get(), new Vec3(40.5, 2, 12.2));
        for (Mob mob : new Mob[]{ice, newt}) { mob.setYRot(0); mob.setYBodyRot(0); mob.setYHeadRot(0); }
        Mob one = victim(helper, EntityType.VILLAGER, 12.5, 2, 15.5), other = victim(helper, EntityType.VILLAGER, 40.5, 2, 15.5);
        ice.breathe(1); ice.puff(one); newt.spit(other);
        helper.assertTrue(one.getHealth() == 1000 && other.getHealth() == 1000, "Neither the Ice Lurker's nor the Boongalong's goes through a wall: " + one.getHealth() + " " + other.getHealth());
        for (int x = 1; x < 63; x++) for (int y = 2; y < 8; y++) helper.setBlock(new BlockPos(x, y, 14), Blocks.AIR);
        ice.puff(one); newt.spit(other);
        helper.assertTrue(one.getHealth() < 1000 && other.getHealth() < 1000, "Without the wall, they do"); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "fire_lurker_climb")
    public static void itClimbsWithItsBellyAgainstTheWall(GameTestHelper helper) {
        floor(helper);
        for (int x = 20; x < 41; x++) for (int z = 24; z < 40; z++) for (int y = 2; y < 14; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.OBSIDIAN);
        FireLurkerEntity beast = beast(helper, 30.5, 2, 18.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 14, 27.5); float[] most = {0}; double[] head = {0};
        helper.onEachTick(() -> {
            if (beast.getTarget() != prey) beast.setTarget(prey); prey.setHealth(1000);
            if (beast.wall(1) > most[0]) most[0] = beast.wall(1);
            if (beast.wall(1) == 1) { Vec3 mouth = beast.worldMouth(0); head[0] = Math.max(head[0], mouth.y - beast.getY()); helper.assertTrue(mouth.z < helper.absolutePos(BlockPos.ZERO).getZ() + 24, "Its head is outside the wall: " + (mouth.z - helper.absolutePos(BlockPos.ZERO).getZ())); }
        });
        helper.succeedWhen(() -> { helper.assertTrue(most[0] == 1 && head[0] > 4.5, "On the wall it is turned nose up: " + most[0] + " " + head[0]); helper.assertTrue(beast.onGround() && beast.getY() > helper.absolutePos(new BlockPos(0, 13, 0)).getY() && beast.wall(1) == 0, "And it gets to the top, on its feet again"); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "fire_lurker_lava")
    public static void itSwimsInLavaAndClimbsOut(GameTestHelper helper) {
        for (int x = 14; x < 48; x++) for (int z = 4; z < 60; z++) for (int y = 1; y < 6; y++) helper.setBlock(new BlockPos(x, y, z), y > 1 && x > 14 && x < 47 && z > 4 && z < 40 ? Blocks.LAVA : Blocks.OBSIDIAN);
        FireLurkerEntity beast = beast(helper, 30.5, 5, 10.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 6, 46.5); double[] low = {99}, mouth = {99}; int[] t = {0};
        helper.onEachTick(() -> {
            if (beast.getTarget() != prey) beast.setTarget(prey); prey.setHealth(1000); t[0]++;
            if (t[0] > 12 && beast.isInLava() && beast.getZ() < helper.absolutePos(new BlockPos(0, 0, 36)).getZ()) { low[0] = Math.min(low[0], beast.getY() - helper.absolutePos(new BlockPos(0, 6, 0)).getY()); mouth[0] = Math.min(mouth[0], beast.worldMouth(0).y - helper.absolutePos(new BlockPos(0, 6, 0)).getY()); }
        });
        helper.succeedWhen(() -> { helper.assertTrue(!beast.isInLava() && beast.onGround() && prey.isOnFire(), "It crosses the lava and gets to its prey: z " + (beast.getZ() - helper.absolutePos(BlockPos.ZERO).getZ()) + " t " + t[0]); 
            helper.assertTrue(low[0] > -1.8 && low[0] < -0.5 && mouth[0] > 0.4, "Half of it under and its heads out: " + low[0] + " " + mouth[0]); helper.assertTrue(beast.getHealth() == beast.getMaxHealth(), "Unharmed"); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "fire_lurker_body")
    public static void allOfItCanBeHitAndItDiesSlowly(GameTestHelper helper) {
        floor(helper);
        FireLurkerEntity beast = beast(helper, 30.5, 2, 30.5, false); int[] t = {0};
        helper.runAfterDelay(5, () -> {
            PartEntity<?>[] parts = beast.getParts(); helper.assertTrue(parts.length == 7, "Two heads, two necks, its chest and its abdomen");
            for (PartEntity<?> part : parts) { beast.setHealth(120); beast.invulnerableTime = 0; part.hurt(helper.getLevel().damageSources().generic(), 10); helper.assertTrue(beast.getHealth() < 120, "Each of them hurts it"); }
            helper.assertTrue(parts[0].getY() > beast.getY() + 1.8 && parts[0].getZ() > beast.getZ() + 1.2 && parts[6].getZ() < beast.getZ() - 1.2, "Where they are drawn: " + parts[0].position().subtract(beast.position()) + " " + parts[6].position().subtract(beast.position()));
            helper.assertTrue(parts[0].getX() > beast.getX() && parts[1].getX() < beast.getX(), "The first head is the one on its left"); beast.kill();
        });
        helper.onEachTick(() -> { if (beast.isDeadOrDying() && !beast.isRemoved()) t[0]++; });
        helper.runAfterDelay(100, () -> { helper.assertTrue(beast.isRemoved() && t[0] >= FireLurkerEntity.DEATH_TICKS - 2 && t[0] <= FireLurkerEntity.DEATH_TICKS + 2, "One head goes out, then the other: " + t[0]); helper.succeed(); });
    }
}
