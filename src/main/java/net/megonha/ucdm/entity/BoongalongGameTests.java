package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Boongalong's bite, stream of fire, charge and leap out of the lava, how a pack surrounds its prey, how it swims, its body and its death; and what its scale brews. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class BoongalongGameTests {
    private static final int BITE = BoongalongEntity.BITE, HIT = BoongalongEntity.BITE_HIT, SPIT = BoongalongEntity.SPIT, BRACE = BoongalongEntity.BRACE, CHARGE = BoongalongEntity.CHARGE, TOSS = BoongalongEntity.TOSS, COIL = BoongalongEntity.COIL, LEAP = BoongalongEntity.LEAP, LAND = BoongalongEntity.LAND;
    private static void floor(GameTestHelper helper) { fill(helper, Blocks.OBSIDIAN, 1, 1, 1, 62, 1, 62); }
    private static void fill(GameTestHelper helper, Block block, int x0, int y0, int z0, int x1, int y1, int z1) { for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) helper.setBlock(new BlockPos(x, y, z), block); }
    /** Facing south (+z). */
    private static BoongalongEntity beast(GameTestHelper helper, double x, double y, double z, boolean free) {
        var type = MonsterUpdate7.BOONGALONG.get(); Vec3 at = new Vec3(x, y, z);
        BoongalongEntity beast = free ? helper.spawn(type, at) : helper.spawnWithNoFreeWill(type, at);
        beast.targetSelector.removeAllGoals(goal -> true); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    /** Its brain is on, so that it moves as it does in the game, but it decides nothing. */
    private static BoongalongEntity led(GameTestHelper helper, double x, double y, double z) { BoongalongEntity beast = beast(helper, x, y, z, true); beast.goalSelector.removeAllGoals(goal -> true); return beast; }
    /** Still, and hard to kill. */
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, double x, double y, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.setHealth(1000); mob.setYRot(180); mob.setYBodyRot(180); mob.setYHeadRot(180); return mob;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "boongalong_bite")
    public static void theBiteOnlyHurtsAsTheJawsShut(GameTestHelper helper) {
        floor(helper);
        double[] at = {1.4, 1.8, 2.2, 1.8, 1.5}; Mob[] stay = new Mob[5];
        for (int i = 0; i < 5; i++) {   // near, far, farther, on a ledge, a small one
            if (i == 3) helper.setBlock(new BlockPos(6 + i * 12, 2, 8), Blocks.OBSIDIAN);
            BoongalongEntity beast = beast(helper, 6.5 + i * 12, 2, 6.5, false); stay[i] = victim(helper, i == 4 ? EntityType.CHICKEN : EntityType.VILLAGER, 6.5 + i * 12, i == 3 ? 3 : 2, 6.5 + at[i]); beast.setTarget(stay[i]); beast.act(BITE);
        }
        BoongalongEntity other = beast(helper, 30.5, 2, 36.5, false); Mob leaves = victim(helper, EntityType.VILLAGER, 30.5, 2, 38.3); other.setTarget(leaves); other.act(BITE);
        helper.runAfterDelay(HIT - 2, () -> { for (Mob mob : stay) helper.assertTrue(mob.getHealth() == 1000, "It rears its head first"); leaves.setPos(leaves.getX() + 2.5, leaves.getY(), leaves.getZ()); });
        helper.runAfterDelay(HIT + 3, () -> {
            for (int i = 0; i < 5; i++) helper.assertTrue(Math.abs(stay[i].getHealth() - 990) < 0.1, "It bites, 10, number " + i + ": " + stay[i].getHealth());
            helper.assertTrue(leaves.getHealth() == 1000, "Its jaws shut on nothing if they stepped aside: " + leaves.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "boongalong_spit")
    public static void itsSailLightsUpAndTheFireComesOutAndTurnsSlowly(GameTestHelper helper) {
        floor(helper);
        fill(helper, Blocks.OBSIDIAN, 26, 2, 10, 32, 8, 10);   // the third, behind a wall
        double[] x = {5.5, 17.5, 29.5, 45.5}; BoongalongEntity[] beasts = new BoongalongEntity[4]; Mob[] prey = new Mob[4]; float[] lost = new float[4]; int[] t = {0, 0};
        for (int i = 0; i < 4; i++) { beasts[i] = beast(helper, x[i], 2, 8.5, false); prey[i] = victim(helper, EntityType.VILLAGER, x[i], 2, 12.5); beasts[i].setTarget(prey[i]); beasts[i].act(SPIT); }
        prey[1].addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 400));
        BoongalongEntity kin = beast(helper, 5.5, 2, 14.5, false); BlockPos zero = helper.absolutePos(BlockPos.ZERO);
        helper.onEachTick(() -> {
            t[0]++; if (t[0] > BoongalongEntity.SPIT_WINDUP) { double a = (t[0] - BoongalongEntity.SPIT_WINDUP) * 0.054; prey[3].setPos(zero.getX() + 45.5 + 4 * Math.sin(a), prey[3].getY(), zero.getZ() + 8.5 + 4 * Math.cos(a)); }   // round it, as fast as a player walks
            for (int i = 0; i < 4; i++) { float now = 1000 - prey[i].getHealth(); if (now > 0 && t[1] == 0) t[1] = t[0]; lost[i] += now; prey[i].setHealth(1000); prey[i].setDeltaMovement(0, 0, 0); if (i != 3) prey[i].setPos(zero.getX() + x[i], prey[i].getY(), zero.getZ() + 12.5); if (i != 1) prey[i].clearFire(); }
        });
        helper.runAfterDelay(BoongalongEntity.SPIT_TICKS + 3, () -> {
            String all = java.util.Arrays.toString(lost) + " first at " + t[1];
            helper.assertTrue(t[1] > BoongalongEntity.SPIT_WINDUP, "Nothing burns before its sail has been lit 0.8 s: " + all);
            helper.assertTrue(lost[0] >= 33 && lost[0] <= 45.5, "3 every 2 ticks for 1.5 s to who stays: " + all); helper.assertTrue(Math.abs(lost[1] - lost[0] / 2) < 3, "Fire Resistance halves it: " + all);
            helper.assertTrue(lost[2] == 0, "Walls stop it: " + all); helper.assertTrue(lost[3] < lost[0] * 0.4, "Who runs round it gets away: " + all);
            helper.assertTrue(kin.getHealth() == kin.getMaxHealth(), "Never another Boongalong"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "boongalong_charge")
    public static void theChargeThrowsUpWhoItCatchesAndMissesWhoStepsAside(GameTestHelper helper) {
        floor(helper);
        BoongalongEntity hits = led(helper, 10.5, 2, 8.5), misses = led(helper, 30.5, 2, 8.5), brink = led(helper, 50.5, 2, 8.5);
        Mob caught = victim(helper, EntityType.VILLAGER, 10.5, 2, 17.5), aside = victim(helper, EntityType.VILLAGER, 30.5, 2, 17.5), beyond = victim(helper, EntityType.VILLAGER, 50.5, 2, 19.5); caught.setNoAi(false); caught.goalSelector.removeAllGoals(g -> true);
        fill(helper, Blocks.OBSIDIAN, 47, 2, 13, 54, 6, 13);   // a wall in the way of the third
        double[] top = {0}, far = {0}; int[] seen = new int[9], was = {0}; Vec3 from = misses.position(); double ground = caught.getY();
        for (var pair : new Mob[][]{{hits, caught}, {misses, aside}, {brink, beyond}}) { ((BoongalongEntity) pair[0]).setTarget(pair[1]); ((BoongalongEntity) pair[0]).act(BRACE); }
        helper.runAfterDelay(BoongalongEntity.BRACE_TICKS - 2, () -> helper.assertTrue(hits.action() == BRACE && hits.position().distanceTo(new Vec3(hits.getX(), hits.getY(), helper.absolutePos(BlockPos.ZERO).getZ() + 8.5)) < 0.3 && caught.getHealth() == 1000, "It paws the ground first"));
        helper.runAfterDelay(BoongalongEntity.BRACE_TICKS + 10, () -> aside.setPos(aside.getX() + 3.4, aside.getY(), aside.getZ()));
        helper.onEachTick(() -> { top[0] = Math.max(top[0], caught.getY() - ground); far[0] = Math.max(far[0], misses.getZ() - from.z); if (hits.action() != was[0]) seen[hits.action()]++; was[0] = hits.action(); });
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(Math.abs(caught.getHealth() - 990) < 0.1 && seen[TOSS] == 1, "10, once: " + caught.getHealth()); helper.assertTrue(top[0] > 1.4 && top[0] < 3.2, "Up it goes, not so high that the fall hurts: " + top[0]);
            helper.assertTrue(aside.getHealth() == 1000 && far[0] > 9.5, "It runs past who steps aside: " + aside.getHealth() + " " + far[0]);
            helper.assertTrue(beyond.getHealth() == 1000 && brink.action() == 0, "A wall stops it"); helper.succeed();
        });
    }

    /** A pool of lava three deep, its shore at y 5. */
    private static void pool(GameTestHelper helper, int x0, int z0, int x1, int z1) { fill(helper, Blocks.OBSIDIAN, x0 - 5, 2, z0 - 2, x1 + 5, 4, Math.min(62, z1 + 14)); fill(helper, Blocks.LAVA, x0, 2, z0, x1, 4, z1); }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "boongalong_ambush")
    public static void fromTheLavaItLeapsAtWhoIsOnTheShore(GameTestHelper helper) {
        floor(helper); pool(helper, 12, 4, 24, 30);
        BoongalongEntity beast = beast(helper, 18.5, 3.3, 7.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 18.5, 5, 34.5); prey.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); int[] seen = new int[9], was = {0}; double surface = helper.absolutePos(BlockPos.ZERO).getY() + 4.89; double[] deep = {0, 0}, lost = {0};
        helper.onEachTick(() -> {
            if (beast.getTarget() != prey) beast.setTarget(prey); int now = beast.action(); if (now != was[0]) seen[now]++; was[0] = now;
            if (now == 0 && beast.lurks() && beast.tickCount > 40) { deep[0] += surface - beast.getY(); deep[1]++; }
            if (now == LEAP) helper.assertTrue(prey.getHealth() == 1000, "Nothing hurts until it lands"); if (now == LAND && lost[0] == 0) lost[0] = 1000 - prey.getHealth();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[LEAP] == 1 && seen[LAND] == 1 && lost[0] > 9.9 && lost[0] < 10.1, "It leaps and bites as it lands, 10: " + java.util.Arrays.toString(seen) + " " + lost[0]);
            helper.assertTrue(deep[1] > 10 && deep[0] / deep[1] > 1.35 && deep[0] / deep[1] < 1.65, "Lying in wait, only its sail is out: " + deep[0] / deep[1]);
            helper.assertTrue(!beast.isInLava() && beast.getHealth() == 60 && beast.position().distanceTo(prey.position()) < 2.6, "And it is on the shore: " + beast.position().distanceTo(prey.position()));
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "boongalong_swim")
    public static void itSwimsFasterThanItWalksAndGetsOutOverTheEdge(GameTestHelper helper) {
        floor(helper); pool(helper, 12, 4, 18, 34);
        BoongalongEntity swims = beast(helper, 15.5, 4, 6.5, true), walks = beast(helper, 45.5, 2, 6.5, true); for (BoongalongEntity beast : new BoongalongEntity[]{swims, walks}) beast.goalSelector.removeAllGoals(goal -> true);
        Vec3 out = helper.absoluteVec(new Vec3(15.5, 5, 44.5)), there = helper.absoluteVec(new Vec3(45.5, 2, 44.5)); double[] at = new double[3];
        helper.onEachTick(() -> { swims.getMoveControl().setWantedPosition(out.x, out.y, out.z, 0.8); walks.getMoveControl().setWantedPosition(there.x, there.y, there.z, 0.8); });
        helper.runAfterDelay(30, () -> { at[0] = swims.getZ(); at[1] = walks.getZ(); at[2] = helper.absolutePos(BlockPos.ZERO).getY() + 4.89 - swims.getY(); });
        helper.runAfterDelay(60, () -> { helper.assertTrue(swims.getZ() - at[0] > (walks.getZ() - at[1]) * 1.2, "Faster in lava than on land: " + (swims.getZ() - at[0]) + " " + (walks.getZ() - at[1])); helper.assertTrue(at[2] > 0.6 && at[2] < 1.1, "Its back is out: " + at[2]); });
        helper.succeedWhen(() -> helper.assertTrue(swims.tickCount > 62 && !swims.isInLava() && swims.onGround() && swims.getZ() > out.z - 8, "Out of the lava on its own"));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 700, batch = "boongalong_pack")
    public static void aPackComesFromAllSidesAndOnlyOneSpitsAtATime(GameTestHelper helper) {
        floor(helper);
        BoongalongEntity[] pack = new BoongalongEntity[3]; int[] strikes = new int[3], was = new int[3], spits = {0}, near = {0, 0}, t = {0}; Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 30.5); prey.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        for (int i = 0; i < 3; i++) pack[i] = beast(helper, 28.5 + i * 2, 2, 18.5, true);
        helper.onEachTick(() -> {
            t[0]++; int busy = 0; prey.setHealth(1000); double[] angle = new double[3]; boolean all = true;
            for (int i = 0; i < 3; i++) {
                if (pack[i].getTarget() != prey) pack[i].setTarget(prey); int now = pack[i].action();
                if (now != was[i] && (now == SPIT || now == BITE || now == BRACE)) { strikes[i]++; if (now == SPIT) spits[0]++; } was[i] = now; if (now == SPIT) busy++;
                angle[i] = Math.toDegrees(Math.atan2(pack[i].getZ() - prey.getZ(), pack[i].getX() - prey.getX())); all &= pack[i].distanceTo(prey) < 6;
            }
            helper.assertTrue(busy <= 1, "Only one spits at a time: " + busy);
            if (t[0] > 160 && all) { java.util.Arrays.sort(angle); double gap = Math.max(angle[2] - angle[1], Math.max(angle[1] - angle[0], 360 - angle[2] + angle[0])); near[1]++; if (gap < 200) near[0]++; }
        });
        helper.runAfterDelay(640, () -> {
            for (int i = 0; i < 3; i++) helper.assertTrue(strikes[i] > 2, "All of them strike: " + java.util.Arrays.toString(strikes)); helper.assertTrue(spits[0] > 1, "They spit: " + spits[0]);
            helper.assertTrue(near[1] > 100 && near[0] > near[1] * 0.6, "It is surrounded: " + near[0] + " of " + near[1]); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 900, batch = "boongalong_fight")
    public static void aloneItBitesSpitsAndCharges(GameTestHelper helper) {
        floor(helper);
        BoongalongEntity beast = beast(helper, 30.5, 2, 12.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 26.5); int[] seen = new int[9], t = {0, 0}; Vec3 home = prey.position();
        helper.onEachTick(() -> {
            if (beast.getTarget() != prey) beast.setTarget(prey); prey.setHealth(1000); int now = beast.action(); if (now != t[0]) seen[now]++; t[0] = now;
            if (++t[1] % 90 == 0) prey.setPos(home.x + (t[1] / 90 % 2 == 0 ? 0 : 9), home.y, home.z + (t[1] / 90 % 3) * 6);   // now here, now there
        });
        helper.succeedWhen(() -> helper.assertTrue(seen[SPIT] > 1 && seen[BITE] > 1 && seen[CHARGE] > 1, "It spits, bites and charges: " + java.util.Arrays.toString(seen)));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "boongalong_body")
    public static void allOfItCanBeHitAndItDiesSlowly(GameTestHelper helper) {
        floor(helper);
        BoongalongEntity beast = beast(helper, 30.5, 2, 30.5, false); int[] t = {0};
        helper.runAfterDelay(5, () -> {
            PartEntity<?>[] parts = beast.getParts(); helper.assertTrue(parts.length == 4, "Its head, neck and tail");
            for (PartEntity<?> part : parts) { beast.setHealth(60); beast.invulnerableTime = 0; part.hurt(helper.getLevel().damageSources().generic(), 10); helper.assertTrue(beast.getHealth() == 50, "Each of them hurts it"); }
            helper.assertTrue(parts[0].getZ() > beast.getZ() + 1.2 && parts[3].getZ() < beast.getZ() - 1.6, "Where they are drawn: " + parts[0].position().subtract(beast.position()) + " " + parts[3].position().subtract(beast.position()));
            for (PartEntity<?> part : parts) helper.assertTrue(part.getBoundingBox().maxY < beast.getY() + 1.65, "Its sail is not a part of it: " + (part.getBoundingBox().maxY - beast.getY()));
            helper.assertTrue(beast.fireImmune() && !beast.hurt(helper.getLevel().damageSources().lava(), 4), "Fire does nothing to it"); beast.kill();
        });
        helper.onEachTick(() -> { if (beast.isDeadOrDying() && !beast.isRemoved()) t[0]++; });
        helper.runAfterDelay(100, () -> { helper.assertTrue(beast.isRemoved() && Math.abs(t[0] - BoongalongEntity.DEATH_TICKS) <= 2, "Its sail goes out before it is gone: " + t[0]); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "boongalong_baby")
    public static void aHatchlingBitesToo(GameTestHelper helper) {
        floor(helper);
        Mob baby = Hatchling.hatch(helper.getLevel(), MonsterUpdate7.BOONGALONG.get(), helper.absolutePos(new BlockPos(30, 2, 12))); BoongalongEntity small = (BoongalongEntity) baby; small.targetSelector.removeAllGoals(goal -> true);
        Mob prey = victim(helper, EntityType.CHICKEN, 30.5, 2, 13.4); helper.onEachTick(() -> { if (small.getTarget() != prey) small.setTarget(prey); });
        helper.succeedWhen(() -> helper.assertTrue(prey.getHealth() < 1000 && prey.getHealth() > 990, "A small bite: " + prey.getHealth()));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "boongalong_salamander")
    public static void itsScaleBrewsTheSalamandersGift(GameTestHelper helper) {
        floor(helper); pool(helper, 12, 4, 24, 30);
        var brewing = helper.getLevel().potionBrewing(); ItemStack awkward = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD), brewed = brewing.mix(new ItemStack(MonsterUpdate7.BOONGALONG_SCALE.get()), awkward), longer = brewing.mix(new ItemStack(Items.REDSTONE), brewed);
        helper.assertTrue(brewed.get(DataComponents.POTION_CONTENTS).is(MonsterUpdate7.SALAMANDER_POTION) && longer.get(DataComponents.POTION_CONTENTS).is(MonsterUpdate7.LONG_SALAMANDER_POTION), "The scale brews it, and redstone makes it last");
        var player = helper.makeMockServerPlayerInLevel(); player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); double[] speed = new double[2];
        for (int with = 0; with < 2; with++) {
            player.setPos(helper.absoluteVec(new Vec3(18.5, 3, 10.5))); player.setYRot(0); player.setXRot(0); player.setDeltaMovement(Vec3.ZERO); player.setHealth(20); player.invulnerableTime = 0;
            if (with == 1) player.addEffect(new MobEffectInstance(MonsterUpdate7.SALAMANDER, 400));
            player.baseTick(); helper.assertTrue(player.isInLava(), "In the lava"); player.zza = 0.98F; double from = player.getZ();
            for (int i = 0; i < 20; i++) { SalamanderEffect.swim(new PlayerTickEvent.Pre(player)); player.travel(new Vec3(0, 0, 0.98)); player.baseTick(); }
            speed[with] = player.getZ() - from;
        }
        boolean burns = player.getRemainingFireTicks() > 0; player.discard();
        helper.assertTrue(speed[1] > speed[0] * 3 && speed[1] / 20 < 0.35, "It swims in lava: " + speed[1] + " in a second against " + speed[0]); helper.assertTrue(burns, "But it burns all the same"); helper.succeed();
    }
}
