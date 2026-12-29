package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Arkarnis's stealth and its roar, its bite, claws, tail and dash, its body and its death; and the potion its hide brews. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class ArkarnisGameTests {
    private static final int BITE = ArkarnisEntity.BITE, HIT = ArkarnisEntity.BITE_HIT, CLAWS = ArkarnisEntity.CLAWS, ROAR = ArkarnisEntity.ROAR, TAIL_R = ArkarnisEntity.TAIL_R, TAIL_L = ArkarnisEntity.TAIL_L, CROUCH = ArkarnisEntity.CROUCH, DASH = ArkarnisEntity.DASH, BRAKE = ArkarnisEntity.BRAKE, STUN = ArkarnisEntity.STUN;
    private static void floor(GameTestHelper helper) { fill(helper, Blocks.OBSIDIAN, 1, 1, 1, 62, 1, 62); }
    private static void fill(GameTestHelper helper, Block block, int x0, int y0, int z0, int x1, int y1, int z1) { for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) helper.setBlock(new BlockPos(x, y, z), block); }
    /** Facing south (+z). */
    private static ArkarnisEntity beast(GameTestHelper helper, double x, double y, double z, boolean free) {
        Vec3 at = new Vec3(x, y, z); ArkarnisEntity beast = free ? helper.spawn(MonsterUpdate3.ARKARNIS.get(), at) : helper.spawnWithNoFreeWill(MonsterUpdate3.ARKARNIS.get(), at);
        beast.targetSelector.removeAllGoals(goal -> true); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    private static ArkarnisEntity beast(GameTestHelper helper, double x, double y, double z) { return beast(helper, x, y, z, false); }
    /** Its brain is on, so that it moves as it does in the game, but it decides nothing. */
    private static ArkarnisEntity led(GameTestHelper helper, double x, double y, double z) { ArkarnisEntity beast = beast(helper, x, y, z, true); beast.goalSelector.removeAllGoals(goal -> true); return beast; }
    /** Still, and hard to kill. */
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, double x, double y, double z) {
        Mob mob = helper.spawnWithNoFreeWill(type, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.setHealth(1000); return mob;
    }
    private static Mob villager(GameTestHelper helper, double x, double y, double z) { return victim(helper, EntityType.VILLAGER, x, y, z); }
    /** That much, give or take what the wither does meanwhile. */
    private static boolean lost(Mob mob, double damage) { double gone = 1000 - mob.getHealth(); return gone > damage - 0.1 && gone < damage + (mob.hasEffect(MobEffects.WITHER) ? 6.1 : 0.1); }
    private static boolean withered(Mob mob) { return mob.hasEffect(MobEffects.WITHER) && mob.getEffect(MobEffects.WITHER).getAmplifier() == 1 && mob.hasEffect(MobEffects.WEAKNESS) && mob.getEffect(MobEffects.WEAKNESS).getAmplifier() == 1; }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "arkarnis_bite")
    public static void theBiteOnlyHurtsAsTheJawsShut(GameTestHelper helper) {
        floor(helper);
        double[] at = {1.7, 3.6, 2.5, 1.8, 3}; int[] up = {0, 0, 0, 4, 2}; Mob[] stay = new Mob[5];
        for (int i = 0; i < 5; i++) {   // near, far, a small one, high up, on a ledge
            if (up[i] > 0) helper.setBlock(new BlockPos(6 + i * 12, 1 + up[i], 6 + (int) (at[i] + 0.5)), Blocks.OBSIDIAN);
            ArkarnisEntity beast = beast(helper, 6.5 + i * 12, 2, 6.5); stay[i] = victim(helper, i == 2 ? EntityType.CHICKEN : EntityType.VILLAGER, 6.5 + i * 12, 2 + up[i], 6.5 + at[i]); beast.setTarget(stay[i]); beast.act(BITE);
        }
        ArkarnisEntity other = beast(helper, 30.5, 2, 36.5); Mob leaves = villager(helper, 30.5, 2, 39.5); other.setTarget(leaves); other.act(BITE);
        helper.runAfterDelay(HIT - 2, () -> { for (Mob mob : stay) helper.assertTrue(mob.getHealth() == 1000, "It opens its mouth first"); leaves.setPos(leaves.getX() + 3, leaves.getY(), leaves.getZ()); });
        helper.runAfterDelay(HIT + 3, () -> {
            for (int i = 0; i < 5; i++) helper.assertTrue(lost(stay[i], 12) && withered(stay[i]), "It bites, 12, wither and weakness, number " + i + ": " + stay[i].getHealth());
            helper.assertTrue(leaves.getHealth() == 1000, "Its jaws shut on nothing if they stepped aside: " + leaves.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "arkarnis_claws")
    public static void theClawsAndTheTailHurtWhereTheyAre(GameTestHelper helper) {
        floor(helper);
        ArkarnisEntity claws = beast(helper, 10.5, 2, 10.5), right = beast(helper, 30.5, 2, 20.5), left = beast(helper, 50.5, 2, 20.5);
        Mob chest = villager(helper, 10.5, 2, 12.2), farther = villager(helper, 10.5, 2, 15), rear = villager(helper, 10.5, 2, 8), a = villager(helper, 30.5, 2, 18.2), b = villager(helper, 50.5, 2, 18.2), front = villager(helper, 30.5, 2, 22.3);
        claws.setTarget(chest); claws.act(CLAWS); right.act(TAIL_R); left.act(TAIL_L);
        helper.runAfterDelay(ArkarnisEntity.CLAW_RIGHT - 2, () -> helper.assertTrue(chest.getHealth() == 1000 && a.getHealth() == 1000 && b.getHealth() == 1000, "Nothing hurts at once"));
        helper.runAfterDelay(ArkarnisEntity.CLAW_RIGHT + 2, () -> helper.assertTrue(lost(chest, 6), "One claw, 6: " + chest.getHealth()));
        helper.runAfterDelay(ArkarnisEntity.TAIL_TICKS + 1, () -> {
            helper.assertTrue(lost(chest, 12) && !withered(chest), "Then the other, and it does not wither: " + chest.getHealth());
            helper.assertTrue(lost(a, 7.2) && lost(b, 7.2) && !withered(a), "Its tail, 7.2, once, either way: " + a.getHealth() + " " + b.getHealth());
            helper.assertTrue(farther.getHealth() == 1000 && rear.getHealth() == 1000 && front.getHealth() == 1000, "Nobody anywhere else"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "arkarnis_behind")
    public static void whoAttacksItFromBehindMeetsItsTail(GameTestHelper helper) {
        floor(helper); ArkarnisEntity beast = beast(helper, 30.5, 2, 30.5, true); Mob sneaks = villager(helper, 30.9, 2, 28.2); beast.setTarget(sneaks);
        helper.succeedWhen(() -> helper.assertTrue((beast.action() == TAIL_R || beast.action() == TAIL_L) && sneaks.getHealth() < 1000, "Its tail"));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "arkarnis_dash")
    public static void theDashIsStraightAndAWallStunsIt(GameTestHelper helper) {
        floor(helper);
        ArkarnisEntity open = led(helper, 10.5, 2, 6.5), wall = led(helper, 30.5, 2, 6.5), cliff = led(helper, 50.5, 12, 4.5);
        fill(helper, Blocks.COBBLESTONE, 24, 2, 18, 37, 9, 18); fill(helper, Blocks.OBSIDIAN, 45, 11, 1, 56, 11, 14);
        Mob prey = villager(helper, 10.5, 2, 20.5), beside = villager(helper, 11.6, 2, 15.5), aside = villager(helper, 14.5, 2, 15.5), beyond = villager(helper, 30.5, 2, 21.5), across = villager(helper, 50.5, 12, 20.5); across.setNoGravity(true);
        for (Mob mob : new Mob[]{prey, beside}) { mob.setNoAi(false); mob.goalSelector.removeAllGoals(g -> true); }
        double z = prey.getZ(), start = open.getZ(), x = open.getX(); boolean[] ran = {false}; int[] stunned = {0}, braked = {0}; double[] low = {99};
        for (var pair : new Mob[][]{{open, prey}, {wall, beyond}, {cliff, across}}) { ((ArkarnisEntity) pair[0]).setTarget(pair[1]); ((ArkarnisEntity) pair[0]).act(CROUCH); }
        helper.runAfterDelay(ArkarnisEntity.CROUCH_TICKS - 2, () -> helper.assertTrue(open.action() == CROUCH && Math.abs(open.getZ() - start) < 0.2, "It crouches first"));
        helper.onEachTick(() -> { ran[0] |= open.action() == DASH; if (wall.action() == STUN) stunned[0]++; if (cliff.action() == BRAKE) braked[0]++; low[0] = Math.min(low[0], cliff.getY()); });
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(ran[0] && lost(prey, 12) && lost(beside, 12) && withered(prey) && withered(beside), "12, wither and weakness to everyone in the way, once: " + prey.getHealth() + " " + beside.getHealth());
            helper.assertTrue(aside.getHealth() == 1000 && Math.abs(open.getX() - x) < 0.3, "in a straight line: " + aside.getHealth() + " " + (open.getX() - x));
            helper.assertTrue(prey.getZ() > z + 2 && open.getZ() - start > 12, "and off they go: " + (prey.getZ() - z) + " " + (open.getZ() - start));
            helper.assertTrue(stunned[0] >= 39 && stunned[0] <= 41 && beyond.getHealth() == 1000 && wall.getZ() - start > 5 && wall.getZ() - start < 9.5, "A wall stops it, stunned two seconds: " + stunned[0] + " " + (wall.getZ() - start) + " " + beyond.getHealth());
            for (int i = 24; i <= 37; i++) helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(i, 4, 18));
            helper.assertTrue(braked[0] > 0 && low[0] > helper.absoluteVec(new Vec3(0, 11.9, 0)).y, "It never throws itself off a cliff: " + braked[0] + " " + low[0]); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "arkarnis_stare")
    public static void itStandsStillWhileSomeoneLooks(GameTestHelper helper) {
        floor(helper); ArkarnisEntity beast = beast(helper, 20.5, 2, 6.5, true); Mob prey = villager(helper, 20.5, 2, 44.5); beast.setTarget(prey);
        ServerPlayer player = helper.makeMockServerPlayerInLevel(); player.setGameMode(GameType.SURVIVAL); double[] at = new double[2]; boolean[] looks = {false};
        helper.onEachTick(() -> {   // from its side, 14 blocks away
            Vec3 eye = helper.absoluteVec(new Vec3(34.5, 2, 12.5)); player.setPos(eye); Vec3 to = beast.position().add(0, 1.7, 0).subtract(player.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90 + (looks[0] ? 0 : 180); player.setYRot(yaw); player.setYHeadRot(yaw); player.setXRot(0);
        });
        helper.runAfterDelay(50, () -> { helper.assertTrue(beast.stalking() && !beast.frozen() && beast.getZ() > helper.absoluteVec(new Vec3(0, 0, 8)).z, "Nobody looks: it creeps on"); looks[0] = true; });
        helper.runAfterDelay(65, () -> { helper.assertTrue(beast.frozen() && beast.stalking(), "Somebody looks: it freezes"); at[0] = beast.getZ(); });
        helper.runAfterDelay(110, () -> { helper.assertTrue(beast.frozen() && Math.abs(beast.getZ() - at[0]) < 0.05, "for as long as they do: " + (beast.getZ() - at[0])); looks[0] = false; });
        helper.runAfterDelay(170, () -> { player.discard(); helper.assertTrue(!beast.frozen() && beast.getZ() > at[0] + 2, "and comes on once they look away: " + (beast.getZ() - at[0])); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "arkarnis_reveal")
    public static void itsRoarGivesItAwayAndSendsTheAnimalsRunning(GameTestHelper helper) {
        floor(helper); ArkarnisEntity beast = beast(helper, 30.5, 2, 20.5, true); Mob prey = villager(helper, 30.5, 2, 32.5); beast.setTarget(prey);
        Mob[] herd = new Mob[4]; double[] far = new double[4]; boolean[] crept = {false};
        for (int i = 0; i < 4; i++) { { Vec3 at = new Vec3(22.5 + i * 5, 2, 29.5); herd[i] = i % 2 == 0 ? helper.spawn(EntityType.COW, at) : helper.spawn(EntityType.SHEEP, at); } herd[i].goalSelector.removeAllGoals(g -> true); }
        helper.onEachTick(() -> {
            if (beast.action() == 0 && beast.stalking()) { crept[0] = true; for (Mob mob : herd) helper.assertTrue(mob.getNavigation().isDone(), "While it stalks no animal runs"); }
            if (beast.action() == ROAR && beast.ticks() == ArkarnisEntity.ROAR_AT - 2) for (int i = 0; i < 4; i++) far[i] = herd[i].distanceTo(beast);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(crept[0] && far[0] > 0 && !beast.stalking(), "It creeps up, and then roars"); int gone = 0;
            for (int i = 0; i < 4; i++) if (herd[i].distanceTo(beast) > far[i] + 3) gone++;
            helper.assertTrue(gone >= 3, "They run: " + gone);
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 2400, batch = "arkarnis_fight")
    public static void itHuntsWithEverythingItHas(GameTestHelper helper) {
        floor(helper); ArkarnisEntity beast = beast(helper, 12.5, 2, 12.5, true); Mob prey = villager(helper, 30.5, 2, 30.5); beast.setTarget(prey); int[] seen = new int[10], was = {0};
        helper.onEachTick(() -> { if (beast.getTarget() != prey) beast.setTarget(prey); int now = beast.action(); if (now != was[0]) seen[now]++; was[0] = now; });
        helper.succeedWhen(() -> { helper.assertTrue(seen[ROAR] + seen[DASH] > 0, "It roars, or dashes"); helper.assertTrue(seen[BITE] > 3 && seen[CLAWS] > 1, "It bites and claws: " + java.util.Arrays.toString(seen)); helper.assertTrue(prey.getHealth() < 900, "and they land: " + prey.getHealth()); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "arkarnis_low")
    public static void itReachesASmallPreyAndAHatchlingDoesToo(GameTestHelper helper) {
        floor(helper); ArkarnisEntity beast = beast(helper, 12.5, 2, 12.5, true); Mob prey = victim(helper, EntityType.CHICKEN, 12.5, 2, 18.5);
        ArkarnisEntity small = (ArkarnisEntity) Hatchling.hatch(helper.getLevel(), MonsterUpdate3.ARKARNIS.get(), helper.absolutePos(new BlockPos(40, 2, 12))); small.targetSelector.removeAllGoals(goal -> true); Mob other = victim(helper, EntityType.CHICKEN, 40.5, 2, 14);
        helper.onEachTick(() -> { if (beast.getTarget() != prey) beast.setTarget(prey); if (small.getTarget() != other) small.setTarget(other); });
        helper.succeedWhen(() -> helper.assertTrue(prey.getHealth() < 970 && other.getHealth() < 998, "Both of them bite: " + prey.getHealth() + " " + other.getHealth()));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "arkarnis_body")
    public static void allOfItsBodyIsHurtAndAWoundGivesItAway(GameTestHelper helper) {
        floor(helper); var level = helper.getLevel(); var shooter = helper.makeMockPlayer(GameType.SURVIVAL); ArkarnisEntity beast = beast(helper, 30.5, 2, 30.5), hidden = beast(helper, 12.5, 2, 8.5, true); Mob prey = villager(helper, 12.5, 2, 44.5); hidden.setTarget(prey);
        helper.runAfterDelay(3, () -> {
            double ahead = -99, behind = 99, high = -99;
            for (PartEntity<?> part : beast.getParts()) { ahead = Math.max(ahead, part.getBoundingBox().maxZ - beast.getZ()); behind = Math.min(behind, part.getBoundingBox().minZ - beast.getZ()); high = Math.max(high, part.getBoundingBox().maxY - beast.getY()); beast.invulnerableTime = 0; float before = beast.getHealth(); part.hurt(level.damageSources().playerAttack(shooter), 5); helper.assertTrue(beast.getHealth() == before - 5, "Every part of it"); }
            helper.assertTrue(ahead > 2.1 && behind < -2.9 && high > 4.7 && high < 5.4, "From its snout to its tail, but for its horns: " + behind + " to " + ahead + ", " + high);
            beast.setHealth(1); beast.invulnerableTime = 0; beast.hurt(level.damageSources().playerAttack(shooter), 50);
        });
        helper.runAfterDelay(20, () -> { helper.assertTrue(hidden.stalking(), "It hides"); hidden.hurt(level.damageSources().playerAttack(shooter), 5); helper.assertTrue(!hidden.stalking(), "until it is hurt"); });
        helper.runAfterDelay(3 + ArkarnisEntity.DEATH_TICKS - 6, () -> helper.assertTrue(!beast.isRemoved() && beast.isDeadOrDying() && !hidden.stalking(), "It falls first, and the other does not hide yet"));
        helper.runAfterDelay(3 + ArkarnisEntity.DEATH_TICKS + 4, () -> { helper.assertTrue(beast.isRemoved(), "and it is gone"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "arkarnis_potion")
    public static void itsHideBrewsItsStealth(GameTestHelper helper) {
        floor(helper);
        var brewing = helper.getLevel().potionBrewing(); ItemStack awkward = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD), brewed = brewing.mix(new ItemStack(MonsterUpdate3.ARKARNIS_HIDE.get()), awkward), longer = brewing.mix(new ItemStack(Items.REDSTONE), brewed);
        helper.assertTrue(brewed.get(DataComponents.POTION_CONTENTS).is(MonsterUpdate3.STALK_POTION) && longer.get(DataComponents.POTION_CONTENTS).is(MonsterUpdate3.LONG_STALK_POTION), "The hide brews it, and redstone makes it last");
        ServerPlayer player = helper.makeMockServerPlayerInLevel(); player.setGameMode(GameType.SURVIVAL); player.setPos(helper.absoluteVec(new Vec3(30.5, 2, 30.5))); double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        Mob zombie = victim(helper, EntityType.ZOMBIE, 32.5, 2, 30.5), cow = victim(helper, EntityType.COW, 30.5, 2, 33.5); double seen = player.getVisibilityPercent(zombie);
        player.addEffect(new MobEffectInstance(MonsterUpdate3.STALK, 400));
        helper.assertTrue(Math.abs(player.getVisibilityPercent(zombie) - seen / 2) < 1e-6 && player.getVisibilityPercent(cow) == seen, "Monsters notice them from half as far, and only monsters: " + player.getVisibilityPercent(zombie));
        helper.assertTrue(StalkEffect.has(player) && player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "Everyone sees through them, and they are no faster");
        player.hurt(helper.getLevel().damageSources().mobAttack(zombie), 1); helper.assertTrue(StalkEffect.has(player), "A wound does not undo it");
        cow.hurt(helper.getLevel().damageSources().playerAttack(player), 1); boolean gone = !StalkEffect.has(player) && !player.hasEffect(MonsterUpdate3.STALK); player.discard();
        helper.assertTrue(gone, "To attack does"); helper.succeed();
    }
}
