package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Ice Lurker's bite, claws and breath, how its pack takes turns, how it climbs, its body and its death; and the bomb made of its scales. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class IceLurkerGameTests {
    private static final int BITE = IceLurkerEntity.BITE, HIT = IceLurkerEntity.BITE_HIT, CLAW = IceLurkerEntity.CLAW, BREATH = IceLurkerEntity.BREATH;
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN); }
    /** Facing south (+z). */
    private static IceLurkerEntity beast(GameTestHelper helper, double x, double y, double z, boolean free) {
        var type = MonsterUpdate7.ICE_LURKER.get(); Vec3 at = new Vec3(x, y, z);
        IceLurkerEntity beast = free ? helper.spawn(type, at) : helper.spawnWithNoFreeWill(type, at);
        beast.targetSelector.removeAllGoals(goal -> true); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    /** Still, hard to kill, and looking that way. */
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, double x, double y, double z, float yaw) {
        Mob mob = helper.spawnWithNoFreeWill(type, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); mob.setHealth(1000); look(mob, yaw); return mob;
    }
    private static void look(Mob mob, float yaw) { mob.setYRot(yaw); mob.setYBodyRot(yaw); mob.setYHeadRot(yaw); mob.setXRot(0); }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "ice_lurker_bite")
    public static void theBiteOnlyHurtsAsTheJawsShut(GameTestHelper helper) {
        floor(helper);
        double[] at = {2.5, 3.2, 3.9, 3.2, 2.8}; Mob[] stay = new Mob[5];
        for (int i = 0; i < 5; i++) {   // near, far, farther, on a ledge, a small one
            if (i == 3) for (int y = 2; y < 4; y++) for (int z = 8; z < 11; z++) helper.setBlock(new BlockPos(6 + i * 12, y, z), Blocks.OBSIDIAN);
            IceLurkerEntity beast = beast(helper, 6.5 + i * 12, 2, 6.5, false); stay[i] = victim(helper, i == 4 ? EntityType.CHICKEN : EntityType.VILLAGER, 6.5 + i * 12, i == 3 ? 4 : 2, 6.5 + at[i], 0); beast.setTarget(stay[i]); beast.act(BITE);
        }
        IceLurkerEntity other = beast(helper, 30.5, 2, 36.5, false); Mob leaves = victim(helper, EntityType.VILLAGER, 30.5, 2, 39.5, 0); other.setTarget(leaves); other.act(BITE);
        helper.runAfterDelay(HIT - 2, () -> { for (Mob mob : stay) helper.assertTrue(mob.getHealth() == 1000, "It rears its head first"); leaves.setPos(leaves.getX() + 3, leaves.getY(), leaves.getZ()); });
        helper.runAfterDelay(HIT + 3, () -> {
            for (int i = 0; i < 5; i++) helper.assertTrue(stay[i].getHealth() <= 985.01F && stay[i].getHealth() > 981 && stay[i].isFullyFrozen() && stay[i].hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "It bites, 15 and frost, number " + i + ": " + stay[i].getHealth());
            helper.assertTrue(leaves.getHealth() == 1000, "Its jaws shut on nothing if they stepped aside: " + leaves.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "ice_lurker_claw")
    public static void oneHandRendsAndThenTheOther(GameTestHelper helper) {
        floor(helper);
        IceLurkerEntity[] beasts = new IceLurkerEntity[2]; Mob[] near = new Mob[2];
        for (int i = 0; i < 2; i++) { beasts[i] = beast(helper, 12.5 + i * 14, 2, 12.5, false); near[i] = victim(helper, EntityType.VILLAGER, 12.5 + i * 14, 2, 14, 0); beasts[i].setTarget(near[i]); beasts[i].act(CLAW + i); }
        Mob behind = victim(helper, EntityType.VILLAGER, 12.5, 2, 8.5, 0);
        IceLurkerEntity walled = beast(helper, 48.5, 2, 12.5, false); Mob safe = victim(helper, EntityType.VILLAGER, 48.5, 2, 15.4, 0); for (int x = 44; x < 54; x++) for (int y = 2; y < 9; y++) helper.setBlock(new BlockPos(x, y, 14), Blocks.OBSIDIAN); walled.setTarget(safe); walled.act(CLAW);
        helper.runAfterDelay(IceLurkerEntity.CLAW_HIT - 2, () -> { for (Mob mob : near) helper.assertTrue(mob.getHealth() == 1000, "It raises its hand first"); });
        helper.runAfterDelay(IceLurkerEntity.CLAW_HIT + 3, () -> { for (Mob mob : near) helper.assertTrue(mob.getHealth() == 993 && mob.getTicksFrozen() == 0, "One hand, 7, no frost: " + mob.getHealth()); });
        helper.runAfterDelay(IceLurkerEntity.CLAW_NEXT + IceLurkerEntity.CLAW_HIT + 3, () -> {
            for (Mob mob : near) helper.assertTrue(mob.getHealth() == 986, "And the other, 14 in all: " + mob.getHealth());
            helper.assertTrue(behind.getHealth() == 1000 && safe.getHealth() == 1000, "Not what is behind it, nor behind a wall"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "ice_lurker_breath")
    public static void theBreathWarnsAndLeatherAndWallsShelterFromIt(GameTestHelper helper) {
        floor(helper);
        Mob[] prey = new Mob[5]; float[] lost = new float[5]; int[] t = {0, 0}; IceLurkerEntity[] beasts = new IceLurkerEntity[5];
        for (int i = 0; i < 5; i++) {   // in the open, in leather boots, with cold blood, behind a wall, one that runs
            beasts[i] = beast(helper, 6.5 + i * 12, 2, 8.5, false); prey[i] = victim(helper, EntityType.VILLAGER, 6.5 + i * 12, 2, 14, 180); beasts[i].setTarget(prey[i]); beasts[i].act(BREATH);
        }
        prey[1].setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS)); prey[2].addEffect(new MobEffectInstance(MonsterUpdate7.COLD_BLOOD, 1000));
        for (int x = 38; x < 48; x++) for (int y = 2; y < 9; y++) helper.setBlock(new BlockPos(x, y, 12), Blocks.OBSIDIAN);
        IceLurkerEntity kin = beast(helper, 6.5, 2, 17.5, false);
        helper.onEachTick(() -> {
            t[0]++; if (t[0] > IceLurkerEntity.BREATH_WINDUP) { double a = (t[0] - IceLurkerEntity.BREATH_WINDUP) * 0.038; prey[4].setPos(helper.absolutePos(BlockPos.ZERO).getX() + 54.5 - 5.6 * Math.sin(a), prey[4].getY(), helper.absolutePos(BlockPos.ZERO).getZ() + 8.5 + 5.6 * Math.cos(a)); }   // round it, as fast as a player walks
            for (int i = 0; i < 5; i++) { float now = 1000 - prey[i].getHealth(); if (now > 0 && t[1] == 0) t[1] = t[0]; lost[i] += now; prey[i].setHealth(1000); }
            if (t[0] == 40) { helper.assertTrue(prey[0].isFullyFrozen() && prey[0].hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && prey[1].getTicksFrozen() == 0 && prey[2].getTicksFrozen() == 0, "It freezes and slows, but not the warm ones"); helper.assertTrue(prey[0].getLastHurtByMob() == beasts[0], "And they know who did it"); }
        });
        helper.runAfterDelay(IceLurkerEntity.BREATH_LENGTH + 3, () -> {
            String all = java.util.Arrays.toString(lost) + " first at " + t[1];
            helper.assertTrue(t[1] > IceLurkerEntity.BREATH_WINDUP, "Nothing freezes before its throat has been lit 0.8 s: " + all);
            helper.assertTrue(lost[0] >= 48 && lost[0] <= 64, "3 every 2 ticks to who stays: " + all);
            helper.assertTrue(Math.abs(lost[1] - lost[0] / 2) < 6 && lost[2] == 0, "Leather halves it and cold blood stops it: " + all);
            helper.assertTrue(lost[3] == 0, "Walls stop it: " + all); helper.assertTrue(lost[4] < lost[0] * 0.35, "Who runs round it gets away: " + all);
            helper.assertTrue(kin.getHealth() == kin.getMaxHealth(), "Never another Ice Lurker"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 420, batch = "ice_lurker_pack")
    public static void noMoreThanTwoOfThemBreatheOnTheSamePrey(GameTestHelper helper) {
        floor(helper);
        Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 30.5, 0); IceLurkerEntity[] pack = new IceLurkerEntity[5]; int[] t = {0, 0, 0};
        for (int i = 0; i < 5; i++) pack[i] = beast(helper, 30.5 + 9 * Math.cos(i * 1.2566), 2, 30.5 + 9 * Math.sin(i * 1.2566), true);
        helper.onEachTick(() -> {
            t[0]++; int now = 0; prey.setHealth(1000);
            for (IceLurkerEntity beast : pack) { if (beast.getTarget() != prey) beast.setTarget(prey); if (beast.action() == BREATH) { now++; if (beast.ticks() == 1) t[2]++; } }
            t[1] = Math.max(t[1], now); helper.assertTrue(now <= IceLurkerEntity.BREATHERS, "Two at the most: " + now);
            if (t[0] % 80 == 0) prey.setPos(prey.getX(), prey.getY(), helper.absolutePos(BlockPos.ZERO).getZ() + (t[0] % 160 == 0 ? 22.5 : 40.5));   // it keeps getting away from them
        });
        helper.runAfterDelay(400, () -> { helper.assertTrue(t[2] >= 2, "They do breathe: " + t[2] + ", " + t[1] + " at once"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "ice_lurker_fire")
    public static void fireHurtsItMoreAndCutsItsBreathShort(GameTestHelper helper) {
        floor(helper);
        IceLurkerEntity beast = beast(helper, 12.5, 2, 12.5, false), other = beast(helper, 40.5, 2, 12.5, false); Mob prey = victim(helper, EntityType.VILLAGER, 12.5, 2, 18, 180);
        other.hurt(helper.getLevel().damageSources().onFire(), 10); helper.assertTrue(other.getHealth() == 95, "Fire, half as much again: " + other.getHealth());
        helper.assertTrue(!other.hurt(helper.getLevel().damageSources().freeze(), 10), "Cold, nothing");
        beast.setTarget(prey); beast.act(BREATH); float[] left = {0};
        helper.runAfterDelay(24, () -> { helper.assertTrue(beast.breathing() && prey.getHealth() < 1000, "It breathes: " + prey.getHealth()); beast.igniteForSeconds(5); });
        helper.runAfterDelay(27, () -> { helper.assertTrue(beast.action() == IceLurkerEntity.NONE, "It catches fire: no more breath"); left[0] = prey.getHealth(); });
        helper.runAfterDelay(39, () -> { helper.assertTrue(prey.getHealth() > left[0] - 2, "And no more ice: " + left[0] + " " + prey.getHealth()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "ice_lurker_ice")
    public static void itNeitherSlipsNorSinks(GameTestHelper helper) {
        floor(helper);
        for (int x = 4; x < 40; x++) for (int z = 4; z < 40; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.BLUE_ICE);
        for (int x = 45; x < 55; x++) for (int z = 5; z < 15; z++) for (int y = 2; y < 4; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.POWDER_SNOW);
        IceLurkerEntity beast = beast(helper, 10.5, 2, 8.5, false), above = beast(helper, 50.5, 4, 10.5, false); Mob slips = victim(helper, EntityType.VILLAGER, 25.5, 2, 8.5, 0); double[] from = new double[3];
        helper.runAfterDelay(4, () -> { from[0] = beast.getZ(); from[1] = slips.getZ(); from[2] = above.getY(); beast.setDeltaMovement(0, 0, 0.4); slips.setDeltaMovement(0, 0, 0.4); });
        helper.runAfterDelay(40, () -> {
            double its = beast.getZ() - from[0], theirs = slips.getZ() - from[1];
            helper.assertTrue(its < 1.3 && theirs > 3, "It stops where others slide: " + its + " " + theirs);
            helper.assertTrue(above.getY() > from[2] - 0.05 && above.getY() > helper.absolutePos(new BlockPos(0, 3, 0)).getY() + 0.9, "On top of the powder snow: " + (above.getY() - helper.absolutePos(BlockPos.ZERO).getY())); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "ice_bomb")
    public static void theBombFreezesAllAroundItForFiveSeconds(GameTestHelper helper) {
        floor(helper);
        Mob near = victim(helper, EntityType.VILLAGER, 31.5, 2, 30.5, 0), far = victim(helper, EntityType.VILLAGER, 30.5, 2, 35.5, 0), leather = victim(helper, EntityType.VILLAGER, 29.5, 2, 30.5, 0), walled = victim(helper, EntityType.VILLAGER, 30.5, 2, 28.3, 0);
        leather.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS)); for (int x = 26; x < 36; x++) for (int y = 2; y < 7; y++) helper.setBlock(new BlockPos(x, y, 29), Blocks.OBSIDIAN);
        IceBombEntity bomb = MonsterUpdate7.ICE_BOMB_ENTITY.get().create(helper.getLevel()); bomb.setPos(helper.absoluteVec(new Vec3(30.5, 4, 31.2))); bomb.setDeltaMovement(0, -0.6, 0); helper.getLevel().addFreshEntity(bomb);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(bomb.isRemoved(), "It bursts"); helper.assertTrue(near.getHealth() == 1000 - IceBombEntity.DAMAGE && near.isFullyFrozen() && near.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Little damage, but frozen: " + near.getHealth() + " " + near.getTicksFrozen());
            helper.assertTrue(leather.getHealth() == 1000 - IceBombEntity.DAMAGE / 2 && leather.getTicksFrozen() == 0 && !leather.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Leather keeps it out: " + leather.getHealth());
            helper.assertTrue(far.getHealth() == 1000 && walled.getHealth() == 1000, "Not beyond 3 blocks, nor behind a wall: " + far.getHealth() + " " + walled.getHealth());
        });
        helper.runAfterDelay(90, () -> helper.assertTrue(near.isFullyFrozen() && near.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Still, after 4.3 s"));
        helper.runAfterDelay(120, () -> { helper.assertTrue(!near.isFullyFrozen() && !near.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "And no longer after 5: " + near.getTicksFrozen()); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "ice_lurker_drops")
    public static void itsScalesMakeBombsAndItNoLongerRots(GameTestHelper helper) {
        floor(helper);
        IceLurkerEntity beast = beast(helper, 30.5, 2, 30.5, false); var level = helper.getLevel(); int scales = 0;
        var loot = level.getServer().reloadableRegistries().getLootTable(beast.getLootTable());
        var with = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, beast).withParameter(LootContextParams.ORIGIN, beast.position()).withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic()).create(LootContextParamSets.ENTITY);
        for (int i = 0; i < 20; i++) for (ItemStack stack : loot.getRandomItems(with)) { helper.assertTrue(!stack.is(Items.ROTTEN_FLESH), "No rotten flesh"); if (stack.is(MonsterUpdate7.FROZEN_SCALE.get())) scales += stack.getCount(); }
        helper.assertTrue(scales >= 20, "Scales every time: " + scales);
        var recipe = level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "ice_bomb")); ItemStack made = recipe.isPresent() ? recipe.get().value().getResultItem(level.registryAccess()) : ItemStack.EMPTY;
        helper.assertTrue(made.is(MonsterUpdate7.ICE_BOMB.get()) && made.getCount() == 2, "Two bombs of a scale, a snowball and gunpowder"); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "ice_lurker_climb")
    public static void itClimbsWithItsBellyAgainstTheWallAndBreathesFromIt(GameTestHelper helper) {
        floor(helper);
        for (int x = 20; x < 41; x++) for (int z = 24; z < 40; z++) for (int y = 2; y < 16; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.OBSIDIAN);
        IceLurkerEntity beast = beast(helper, 30.5, 2, 18.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 16, 24.6, 180); float[] most = {0}; int[] spat = {0, 0}; double[] held = {0}; boolean[] frozen = {false};
        helper.onEachTick(() -> {
            if (beast.getTarget() != prey) beast.setTarget(prey); prey.setHealth(1000); most[0] = Math.max(most[0], beast.wall(1));
            if (beast.wall(1) == 1 && spat[0] == 0 && beast.action() == 0 && beast.getY() > prey.getY() - 8) { beast.act(BREATH); spat[0] = 1; held[0] = beast.getY(); }
            if (spat[0] == 1 && beast.action() == BREATH) { helper.assertTrue(Math.abs(beast.getY() - held[0]) < 0.3 && beast.wall(1) == 1, "It holds on to the wall as it breathes: " + (beast.getY() - held[0]) + " " + beast.wall(1)); spat[1]++; }
            if (prey.getTicksFrozen() > 0 && beast.wall(1) == 1) frozen[0] = true;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(most[0] == 1 && spat[1] >= IceLurkerEntity.BREATH_LENGTH - 2, "On the wall, nose up, it breathed: " + most[0] + " " + spat[1]);
            helper.assertTrue(frozen[0], "The ice gets to who is on the ledge above it");
            helper.assertTrue(beast.onGround() && beast.getY() > prey.getY() - 0.5 && beast.wall(1) == 0, "And it gets to the top, on its feet again");
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "ice_lurker_fight")
    public static void itRunsStraightAtItsPreyAndUsesAllItHas(GameTestHelper helper) {
        floor(helper);
        IceLurkerEntity beast = beast(helper, 30.5, 2, 12.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 21.5, 180); int[] seen = new int[6]; int[] was = {0};
        helper.onEachTick(() -> {
            if (beast.getTarget() != prey) beast.setTarget(prey); prey.setHealth(1000); int now = beast.action(); if (now != was[0]) seen[now]++; was[0] = now;
            if (seen[BITE] == 1 && now == 0) prey.setPos(prey.getX(), prey.getY(), beast.getZ() + 1.2);   // it lets it get under its chest
        });
        helper.succeedWhen(() -> helper.assertTrue(seen[BITE] > 0 && seen[CLAW] > 0 && seen[CLAW + 1] > 0, "It bites, and rends with either hand first: " + java.util.Arrays.toString(seen)));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "ice_lurker_body")
    public static void allOfItCanBeHitAndItDiesSlowly(GameTestHelper helper) {
        floor(helper);
        IceLurkerEntity beast = beast(helper, 30.5, 2, 30.5, false); int[] t = {0};
        helper.runAfterDelay(5, () -> {
            PartEntity<?>[] parts = beast.getParts(); helper.assertTrue(parts.length == 6, "Its head, neck, chest and abdomen");
            for (PartEntity<?> part : parts) { beast.setHealth(100); beast.invulnerableTime = 0; part.hurt(helper.getLevel().damageSources().generic(), 10); helper.assertTrue(beast.getHealth() < 100, "Each of them hurts it"); }
            helper.assertTrue(parts[0].getY() > beast.getY() + 2 && parts[0].getZ() > beast.getZ() + 1.4 && parts[5].getZ() < beast.getZ() - 2.3, "Where they are drawn: " + parts[0].position().subtract(beast.position()) + " " + parts[5].position().subtract(beast.position())); beast.kill();
        });
        helper.onEachTick(() -> { if (beast.isDeadOrDying() && !beast.isRemoved()) t[0]++; });
        helper.runAfterDelay(100, () -> { helper.assertTrue(beast.isRemoved() && Math.abs(t[0] - IceLurkerEntity.DEATH_TICKS) <= 2, "It curls up before it is gone: " + t[0]); helper.succeed(); });
    }
}
