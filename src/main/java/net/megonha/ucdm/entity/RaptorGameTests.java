package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.structure.MonsterEgg;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Megaloraptor's blows, its dash, its hunting in pairs and its calls; and the Ultravenator's chain, streak, roar and overload. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class RaptorGameTests {
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 50; x++) for (int z = 1; z < 50; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    private static <T extends MegaloraptorEntity> T raptor(GameTestHelper helper, EntityType<T> type, double x, double z, boolean free) {
        T raptor = free ? helper.spawn(type, new Vec3(x, 2, z)) : helper.spawnWithNoFreeWill(type, new Vec3(x, 2, z));
        raptor.targetSelector.removeAllGoals(goal -> true); raptor.setYRot(0); raptor.setYBodyRot(0); raptor.setYHeadRot(0); return raptor;
    }
    private static MegaloraptorEntity green(GameTestHelper helper, double x, double z, boolean free) { return raptor(helper, MonsterUpdate7.MEGALORAPTOR.get(), x, z, free); }
    private static UltravenatorEntity red(GameTestHelper helper, double x, double z, boolean free) { return raptor(helper, MonsterUpdate7.ULTRAVENATOR.get(), x, z, free); }
    /** Still, without armour and with a thousand health. */
    private static Mob foe(GameTestHelper helper, Mob after, double x, double z) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(x, 2, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.getAttribute(Attributes.ARMOR).setBaseValue(0); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.targetSelector.removeAllGoals(goal -> true); mob.setHealth(1000); mob.setTarget(after); return mob;
    }
    private static double lost(Mob mob) { return mob.getMaxHealth() - mob.getHealth(); }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "raptor_blows")
    public static void theBlowLandsWhenTheJawsClose(GameTestHelper helper) {
        floor(helper); MegaloraptorEntity raptor = green(helper, 20.5, 10.5, false); Mob foe = foe(helper, raptor, 20.5, 12.3); raptor.setTarget(foe);
        raptor.act(MegaloraptorEntity.BITE);
        helper.runAfterDelay(MegaloraptorEntity.HIT - 2, () -> helper.assertTrue(lost(foe) == 0, "Nothing before the jaws close"));
        helper.runAfterDelay(MegaloraptorEntity.HIT + 2, () -> { helper.assertTrue(Math.abs(lost(foe) - 9) < 0.01, "The bite takes 9: " + lost(foe)); foe.setPos(foe.getX() + 4, foe.getY(), foe.getZ()); });
        helper.runAfterDelay(25, () -> { raptor.setTarget(null); raptor.act(MegaloraptorEntity.CLAW_RIGHT); });
        helper.runAfterDelay(45, () -> { helper.assertTrue(Math.abs(lost(foe) - 9) < 0.01, "A claw that passes nobody hurts nobody"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "raptor_melee")
    public static void itAlternatesJawsAndClaws(GameTestHelper helper) {
        floor(helper); MegaloraptorEntity raptor = green(helper, 20.5, 10.5, true); Mob foe = foe(helper, raptor, 20.5, 14.5); raptor.setTarget(foe); raptor.dashCooldown = 1000;
        java.util.Set<Integer> seen = new java.util.HashSet<>(); helper.onEachTick(() -> seen.add(raptor.action()));
        helper.runAfterDelay(90, () -> { helper.assertTrue(seen.contains(MegaloraptorEntity.BITE) && seen.contains(MegaloraptorEntity.CLAW_RIGHT) && seen.contains(MegaloraptorEntity.CLAW_LEFT) && lost(foe) >= 27, "Jaws and both claws: " + seen + ", " + lost(foe)); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "raptor_dash")
    public static void theDashBurstsOnTheFirstItHits(GameTestHelper helper) {
        floor(helper); MegaloraptorEntity raptor = green(helper, 20.5, 10.5, true); Mob foe = foe(helper, raptor, 20.5, 20.5), first = foe(helper, raptor, 20.5, 16.5), mate = green(helper, 22.5, 16.5, false); mate.setNoAi(true); raptor.setTarget(foe); raptor.dashCooldown = 0;
        boolean[] crouched = {false}; helper.onEachTick(() -> { crouched[0] |= raptor.action() == MegaloraptorEntity.CROUCH; if (raptor.action() == MegaloraptorEntity.CROUCH) helper.assertTrue(lost(first) == 0, "Nothing yet"); });
        helper.runAfterDelay(MegaloraptorEntity.CROUCHED + 12, () -> {
            helper.assertTrue(crouched[0] && Math.abs(lost(first) - 25) < 0.01, "It crouches, and bursts on whoever is in the way: " + lost(first));
            helper.assertTrue(lost(foe) == 0 && lost(mate) == 0, "It never reached the one behind, and spares its own kind: " + lost(foe) + " " + lost(mate));
            helper.assertTrue(raptor.dashCooldown > 60 && raptor.getHealth() == raptor.getMaxHealth(), "And has to wait for the next"); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "raptor_miss")
    public static void itSkidsWhenItMisses(GameTestHelper helper) {
        floor(helper); MegaloraptorEntity raptor = green(helper, 20.5, 6.5, true); Mob foe = foe(helper, raptor, 20.5, 14.5); raptor.setTarget(foe); raptor.dashCooldown = 0;
        int[] open = {0}; double[] speed = {0};
        helper.onEachTick(() -> {
            if (raptor.action() == MegaloraptorEntity.DASH && foe.getX() < helper.absoluteVec(new Vec3(26, 0, 0)).x) foe.setPos(foe.getX() + 8, foe.getY(), foe.getZ());
            if (raptor.action() == MegaloraptorEntity.SKID) { open[0]++; raptor.setTarget(null); }
        });
        helper.runAfterDelay(65, () -> { helper.assertTrue(open[0] >= 19 && open[0] <= 21, "It is open for a second: " + open[0]); helper.assertTrue(lost(foe) == 0, "and nothing burst: " + lost(foe)); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "raptor_wall")
    public static void wallsStopTheBurst(GameTestHelper helper) {
        floor(helper); MegaloraptorEntity raptor = green(helper, 20.5, 10.5, false); Mob open = foe(helper, raptor, 22.5, 10.5), behind = foe(helper, raptor, 18.5, 10.5);
        for (int z = 8; z <= 12; z++) for (int y = 2; y <= 5; y++) helper.setBlock(new BlockPos(19, y, z), Blocks.STONE);
        raptor.burst();
        helper.assertTrue(Math.abs(lost(open) - 25) < 0.01 && lost(behind) == 0, "In the open, 25; behind a wall, nothing: " + lost(open) + " " + lost(behind)); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "raptor_pair")
    public static void oneHoldsThePreyAndTheOtherGoesRound(GameTestHelper helper) {
        floor(helper); MegaloraptorEntity front = green(helper, 24.5, 12.5, true), flank = green(helper, 26.5, 10.5, true); Mob foe = foe(helper, front, 25.5, 24.5);
        front.setTarget(foe); flank.setTarget(foe); front.dashCooldown = 500; flank.dashCooldown = 30; boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0] || flank.action() != MegaloraptorEntity.CROUCH) return;
            done[0] = true; Vec3 a = flank.position().subtract(foe.position()).normalize(), b = front.position().subtract(foe.position()).normalize();
            helper.assertTrue(a.dot(b) < 0.1, "It dashes from the other side of the prey: " + a + " " + b); helper.assertTrue(lost(foe) > 0 && front.action() != MegaloraptorEntity.DASH, "while its mate holds it");
        });
        helper.runAfterDelay(190, () -> { helper.assertTrue(done[0], "It dashed"); helper.assertTrue(lost(foe) >= 25 + 9, "Both hit it: " + lost(foe)); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "raptor_call")
    public static void itTellsItsMateOfThePrey(GameTestHelper helper) {
        floor(helper); MegaloraptorEntity one = green(helper, 10.5, 10.5, false), two = green(helper, 20.5, 10.5, false); Mob foe = foe(helper, one, 10.5, 30.5); one.setTarget(foe);
        helper.runAfterDelay(4, () -> { helper.assertTrue(one.action() == MegaloraptorEntity.CALL && two.getTarget() == foe, "It calls, and the other comes"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "ultra_chain")
    public static void theChainGoesFromOneToTheNext(GameTestHelper helper) {
        floor(helper); UltravenatorEntity ultra = red(helper, 8.5, 25.5, true); Mob a = foe(helper, ultra, 16.5, 25.5), b = foe(helper, ultra, 26.5, 25.5), c = foe(helper, ultra, 32.5, 31.5); ultra.setTarget(a); ultra.dashCooldown = 0;
        int[] dashes = {0, 0}, before = {0}; helper.onEachTick(() -> { int now = ultra.action(); if (now == MegaloraptorEntity.DASH && before[0] != now) dashes[0]++; if (now == MegaloraptorEntity.PANT) { dashes[1]++; ultra.setTarget(null); } before[0] = now; });
        helper.runAfterDelay(170, () -> {
            helper.assertTrue(dashes[0] == 3, "One dash for each: " + dashes[0]); helper.assertTrue(dashes[1] >= 38 && dashes[1] <= 41, "and then two seconds to breathe: " + dashes[1]);
            for (Mob mob : new Mob[]{a, b, c}) helper.assertTrue(lost(mob) >= 35 && lost(mob) < 35 * 3, "Each gets its burst: " + lost(mob)); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "ultra_trail")
    public static void theStreakGoesOffASecondLater(GameTestHelper helper) {
        floor(helper); UltravenatorEntity ultra = red(helper, 20.5, 8.5, true); Mob foe = foe(helper, ultra, 20.5, 21.5), late = foe(helper, null, 40.5, 40.5); ultra.setTarget(foe); ultra.dashCooldown = 0; int[] t = {-1, -1};
        helper.onEachTick(() -> {
            if (ultra.action() == MegaloraptorEntity.BURST && t[0] < 0) { t[0] = (int) helper.getTick(); helper.assertTrue(ultra.embers() >= 4, "A streak of " + ultra.embers()); ultra.setTarget(null); late.moveTo(helper.absoluteVec(new Vec3(20.5, 2, 12.5))); }
            if (t[1] < 0 && lost(late) > 0) t[1] = (int) helper.getTick();
        });
        helper.runAfterDelay(80, () -> { helper.assertTrue(t[1] - t[0] >= 8 && t[1] - t[0] <= 24, "Whoever steps on it is hurt when it goes off: " + t[0] + " " + t[1]); helper.assertTrue(Math.abs(lost(late) - 8) < 0.01 && ultra.embers() == 0, "8, once: " + lost(late)); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "ultra_roar")
    public static void theRoarLeadsThePack(GameTestHelper helper) {
        floor(helper); UltravenatorEntity ultra = red(helper, 25.5, 25.5, false); MegaloraptorEntity near = green(helper, 35.5, 25.5, false); Mob foe = foe(helper, ultra, 25.5, 40.5); near.dashCooldown = 100; ultra.setTarget(foe);
        helper.runAfterDelay(MegaloraptorEntity.ROARED - 2, () -> helper.assertTrue(ultra.action() == MegaloraptorEntity.ROAR && near.getTarget() == null, "It rears first"));
        helper.runAfterDelay(MegaloraptorEntity.ROARED + 12, () -> { helper.assertTrue(near.getTarget() == foe && near.led(), "They hunt with it"); helper.assertTrue(near.dashCooldown <= 40, "and are ready sooner: " + near.dashCooldown); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "ultra_overload")
    public static void overloadedItBlowsUpAsItDies(GameTestHelper helper) {
        floor(helper); UltravenatorEntity ultra = red(helper, 25.5, 25.5, false); Mob foe = foe(helper, ultra, 27.5, 25.5);
        helper.assertTrue(!ultra.overloaded() && ultra.haste() == 1, "Healthy"); ultra.setHealth(30);
        helper.runAfterDelay(3, () -> { helper.assertTrue(ultra.overloaded() && ultra.haste() > 1.3F, "Under 30%, overloaded"); ultra.hurt(helper.getLevel().damageSources().generic(), 1000); });
        helper.runAfterDelay(UltravenatorEntity.OVERLOAD_DEATH - 2, () -> helper.assertTrue(lost(foe) == 0 && !ultra.isRemoved(), "It flashes first"));
        helper.runAfterDelay(UltravenatorEntity.OVERLOAD_DEATH + 10, () -> { helper.assertTrue(ultra.isRemoved() && Math.abs(lost(foe) - 35) < 0.01, "and takes 35 from who is near: " + lost(foe)); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "ultra_kind")
    public static void whatAnUltravenatorIs(GameTestHelper helper) {
        floor(helper); UltravenatorEntity ultra = red(helper, 25.5, 25.5, false); MegaloraptorEntity green = green(helper, 10.5, 10.5, false);
        helper.assertTrue(ultra.getMaxHealth() == 120 && ultra.getAttributeValue(Attributes.ATTACK_DAMAGE) == 14 && Math.abs(ultra.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.5) < 1e-6, "120 health, 14 damage, 0.5 speed");
        helper.assertTrue(ultra.size() == green.size() * 1.3F && ultra.getParts().length == 6 && !ultra.hurt(helper.getLevel().damageSources().fall(), 20), "A third bigger, and never hurt by a fall");
        int others = green.mates(60).size(); ultra.escort(helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(ultra.blockPosition()));
        helper.assertTrue(green.mates(60).size() == others + 2, "Two follow it in the plains");
        ultra.setTarget(null); green.hurt(helper.getLevel().damageSources().mobAttack(foe(helper, green, 12.5, 10.5)), 1);
        var thief = net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("ucdm_red_thief".getBytes()), "ucdm_red_thief"));
        thief.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); BlockPos egg = new BlockPos(27, 2, 27); helper.setBlock(egg, MonsterEgg.EGGS.get("ultravenator").get()); thief.moveTo(helper.absoluteVec(new Vec3(28, 2, 28)));
        thief.gameMode.destroyBlock(helper.absolutePos(egg)); helper.assertTrue(ultra.getTarget() == thief && green.getTarget() == thief, "Both kinds look after the eggs of either"); thief.discard(); helper.succeed();
    }
}
