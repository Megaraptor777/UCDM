package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.item.LurkerBootsItem;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Grim Lurker's bite, claws and spit, how it creeps up and climbs, its body and its death; and the boots made of its hide. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class GrimLurkerGameTests {
    private static final int BITE = GrimLurkerEntity.BITE, HIT = GrimLurkerEntity.BITE_HIT, CLAW = GrimLurkerEntity.CLAW, SPIT = GrimLurkerEntity.SPIT;
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN); }
    /** Facing south (+z). */
    private static GrimLurkerEntity beast(GameTestHelper helper, double x, double y, double z, boolean free) {
        var type = UCDM.GRIM_LURKER.get(); Vec3 at = new Vec3(x, y, z);
        GrimLurkerEntity beast = free ? helper.spawn(type, at) : helper.spawnWithNoFreeWill(type, at);
        beast.targetSelector.removeAllGoals(goal -> true); beast.setYRot(0); beast.setYBodyRot(0); beast.setYHeadRot(0); return beast;
    }
    /** Still, hard to kill, and looking that way. */
    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type, double x, double y, double z, float yaw) {
        Mob mob = helper.spawnWithNoFreeWill(type, new Vec3(x, y, z)); mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); mob.setHealth(1000); look(mob, yaw); return mob;
    }
    /** Where it was spat from. */
    private static Vec3 first(PoisonSpitEntity spit) { return spit.position().subtract(spit.getDeltaMovement().scale(spit.tickCount)); }
    private static void look(Mob mob, float yaw) { mob.setYRot(yaw); mob.setYBodyRot(yaw); mob.setYHeadRot(yaw); mob.setXRot(0); }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "grim_lurker_bite")
    public static void theBiteOnlyHurtsAsTheJawsShut(GameTestHelper helper) {
        floor(helper);
        double[] at = {2.2, 3, 3.8, 3, 2.7}; Mob[] stay = new Mob[5];
        for (int i = 0; i < 5; i++) {   // near, far, farther, on a ledge, a small one
            if (i == 3) for (int y = 2; y < 4; y++) for (int z = 8; z < 11; z++) helper.setBlock(new BlockPos(6 + i * 12, y, z), Blocks.OBSIDIAN);
            GrimLurkerEntity beast = beast(helper, 6.5 + i * 12, 2, 6.5, false); stay[i] = victim(helper, i == 4 ? EntityType.CHICKEN : EntityType.VILLAGER, 6.5 + i * 12, i == 3 ? 4 : 2, 6.5 + at[i], 0); beast.setTarget(stay[i]); beast.act(BITE);
        }
        GrimLurkerEntity other = beast(helper, 30.5, 2, 36.5, false); Mob leaves = victim(helper, EntityType.VILLAGER, 30.5, 2, 39.5, 0); other.setTarget(leaves); other.act(BITE);
        helper.runAfterDelay(HIT - 2, () -> { for (Mob mob : stay) helper.assertTrue(mob.getHealth() == 1000, "It rears its head first"); leaves.setPos(leaves.getX() + 3, leaves.getY(), leaves.getZ()); });
        helper.runAfterDelay(HIT + 3, () -> {
            for (int i = 0; i < 5; i++) helper.assertTrue(stay[i].getHealth() <= 986.01F && stay[i].getHealth() > 983 && stay[i].hasEffect(MobEffects.POISON) && stay[i].getEffect(MobEffects.POISON).getAmplifier() == 1, "It bites, 14 and Poison II, number " + i + ": " + stay[i].getHealth());
            helper.assertTrue(leaves.getHealth() == 1000, "Its jaws shut on nothing if they stepped aside: " + leaves.getHealth()); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "grim_lurker_claw")
    public static void oneHandRendsAndThenTheOther(GameTestHelper helper) {
        floor(helper);
        GrimLurkerEntity[] beasts = new GrimLurkerEntity[2]; Mob[] near = new Mob[2];
        for (int i = 0; i < 2; i++) { beasts[i] = beast(helper, 12.5 + i * 14, 2, 12.5, false); near[i] = victim(helper, EntityType.VILLAGER, 12.5 + i * 14, 2, 14, 0); beasts[i].setTarget(near[i]); beasts[i].act(CLAW + i); }
        Mob behind = victim(helper, EntityType.VILLAGER, 12.5, 2, 8.5, 0);
        GrimLurkerEntity walled = beast(helper, 48.5, 2, 12.5, false); Mob safe = victim(helper, EntityType.VILLAGER, 48.5, 2, 15.4, 0); for (int x = 44; x < 54; x++) for (int y = 2; y < 9; y++) helper.setBlock(new BlockPos(x, y, 14), Blocks.OBSIDIAN); walled.setTarget(safe); walled.act(CLAW);
        helper.runAfterDelay(GrimLurkerEntity.CLAW_HIT - 2, () -> { for (Mob mob : near) helper.assertTrue(mob.getHealth() == 1000, "It raises its hand first"); });
        helper.runAfterDelay(GrimLurkerEntity.CLAW_HIT + 3, () -> { for (Mob mob : near) helper.assertTrue(mob.getHealth() == 993 && !mob.hasEffect(MobEffects.POISON), "One hand, 7, no venom: " + mob.getHealth()); });
        helper.runAfterDelay(GrimLurkerEntity.CLAW_NEXT + GrimLurkerEntity.CLAW_HIT + 3, () -> {
            for (Mob mob : near) helper.assertTrue(mob.getHealth() == 986, "And the other, 14 in all: " + mob.getHealth());
            helper.assertTrue(behind.getHealth() == 1000 && safe.getHealth() == 1000, "Not what is behind it, nor behind a wall"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "grim_lurker_spit")
    public static void itsThroatSwellsAndTheVenomComesOutOfItsMouth(GameTestHelper helper) {
        floor(helper);
        GrimLurkerEntity beast = beast(helper, 30.5, 2, 12.5, false); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 26.5, 180); beast.setTarget(prey); beast.act(SPIT); int[] t = {0, 0}; Vec3[] from = {null};
        helper.onEachTick(() -> {
            t[0]++; if (from[0] != null) return;
            var spits = helper.getLevel().getEntitiesOfClass(PoisonSpitEntity.class, beast.getBoundingBox().inflate(8)); if (!spits.isEmpty()) { t[1] = t[0]; from[0] = first(spits.get(0)).subtract(beast.position()); }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(prey.hasEffect(MobEffects.POISON) && prey.getHealth() < 1000, "The venom hits");
            helper.assertTrue(t[1] >= GrimLurkerEntity.SPIT_WINDUP - 1 && t[1] <= GrimLurkerEntity.SPIT_WINDUP + 2, "After 0.8 s: " + t[1]);
            helper.assertTrue(from[0].y > 1.7 && from[0].y < 3.2 && from[0].z > 2 && Math.abs(from[0].x) < 0.4, "Out of its mouth: " + from[0]);
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "grim_lurker_stalk")
    public static void itCreepsUpUntilItIsSeenOrHurt(GameTestHelper helper) {
        floor(helper);
        GrimLurkerEntity[] beasts = new GrimLurkerEntity[3]; Mob[] prey = new Mob[3]; double[] start = new double[3]; int[] t = {0};
        for (int i = 0; i < 3; i++) {   // one never sees it, one turns round, one is defended
            beasts[i] = beast(helper, 10.5 + i * 20, 2, 6.5, true); prey[i] = victim(helper, EntityType.VILLAGER, 10.5 + i * 20, 2, 44.5, 0); start[i] = beasts[i].getZ();
            for (int z = 1; z < 63; z++) for (int y = 2; y < 8; y++) if (i > 0) helper.setBlock(new BlockPos(i * 20, y, z), Blocks.OBSIDIAN);
        }
        helper.onEachTick(() -> {
            t[0]++; for (int i = 0; i < 3; i++) { if (beasts[i].getTarget() != prey[i]) beasts[i].setTarget(prey[i]); prey[i].setHealth(1000); }
            if (t[0] == 5 || t[0] == 60) for (int i = 0; i < 3; i++) helper.assertTrue(beasts[i].stalking() && beasts[i].action() == 0, "Unseen, it creeps, number " + i + " at " + t[0]);
            if (t[0] == 60) { for (int i = 0; i < 3; i++) helper.assertTrue(beasts[i].getZ() - start[i] > 4 && beasts[i].getZ() - start[i] < 60 * 0.2, "Slowly: " + (beasts[i].getZ() - start[i])); look(prey[1], 180); beasts[2].hurt(helper.getLevel().damageSources().generic(), 1); start[1] = beasts[1].getZ(); }
            if (t[0] == 61) helper.assertTrue(!beasts[2].stalking() && beasts[1].stalking(), "Hurt, it charges at once; a glance is not enough");
            if (t[0] == 75) helper.assertTrue(!beasts[1].stalking() && beasts[0].stalking(), "Seen, it charges; the one nobody looks at still creeps");
            if (t[0] == 95) helper.assertTrue(beasts[1].getZ() - start[1] > 8 || beasts[1].distanceTo(prey[1]) < 5, "And fast: " + (beasts[1].getZ() - start[1]));
        });
        helper.succeedWhen(() -> helper.assertTrue(t[0] > 95 && !beasts[0].stalking() && beasts[0].distanceTo(prey[0]) < GrimLurkerEntity.POUNCE + 0.5, "Right behind them, it pounces"));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "grim_lurker_climb")
    public static void itClimbsWithItsBellyAgainstTheWallAndSpitsFromIt(GameTestHelper helper) {
        floor(helper);
        for (int x = 20; x < 41; x++) for (int z = 24; z < 40; z++) for (int y = 2; y < 16; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.OBSIDIAN);
        GrimLurkerEntity beast = beast(helper, 30.5, 2, 18.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 16, 24.6, 180); float[] most = {0}; int[] spat = {0, 0}; double[] held = {0}; Vec3[] from = {null}; double wall = helper.absolutePos(BlockPos.ZERO).getZ() + 24;
        helper.onEachTick(() -> {
            if (beast.getTarget() != prey) beast.setTarget(prey); prey.setHealth(1000); most[0] = Math.max(most[0], beast.wall(1));
            if (beast.wall(1) == 1 && spat[0] == 0 && beast.action() == 0 && beast.getY() > prey.getY() - 10) { beast.act(SPIT); spat[0] = 1; held[0] = beast.getY(); }
            if (spat[0] == 1 && beast.action() == SPIT) { helper.assertTrue(Math.abs(beast.getY() - held[0]) < 0.3 && beast.wall(1) == 1, "It holds on to the wall as it spits: " + (beast.getY() - held[0]) + " " + beast.wall(1)); spat[1]++; }
            if (from[0] == null) for (var spit : helper.getLevel().getEntitiesOfClass(PoisonSpitEntity.class, beast.getBoundingBox().inflate(8))) from[0] = first(spit).subtract(0, beast.getY(), wall);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(most[0] == 1 && spat[1] >= GrimLurkerEntity.SPIT_TICKS - 2, "On the wall, nose up, it spat: " + most[0] + " " + spat[1]);
            helper.assertTrue(from[0] != null && from[0].y > 3 && from[0].z < 0, "Out of its mouth, high up and outside the wall: " + from[0]);
            helper.assertTrue(beast.onGround() && beast.getY() > prey.getY() - 0.5 && beast.wall(1) == 0, "And it gets to the top, on its feet again");
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "grim_lurker_fight")
    public static void itRunsStraightAtItsPreyAndUsesAllItHas(GameTestHelper helper) {
        floor(helper);
        GrimLurkerEntity beast = beast(helper, 30.5, 2, 12.5, true); Mob prey = victim(helper, EntityType.VILLAGER, 30.5, 2, 21.5, 180); int[] seen = new int[5]; int[] was = {0};
        helper.onEachTick(() -> {
            if (beast.getTarget() != prey) beast.setTarget(prey); prey.setHealth(1000); int now = beast.action(); if (now != was[0]) seen[now]++; was[0] = now;
            if (seen[BITE] == 1 && now == 0) prey.setPos(prey.getX(), prey.getY(), beast.getZ() + 1.2);   // it lets it get under its chest
        });
        helper.succeedWhen(() -> helper.assertTrue(seen[BITE] > 0 && seen[CLAW] > 0 && seen[CLAW + 1] > 0, "It bites, and rends with either hand first: " + java.util.Arrays.toString(seen)));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "grim_lurker_body")
    public static void allOfItCanBeHitAndItDiesSlowly(GameTestHelper helper) {
        floor(helper);
        GrimLurkerEntity beast = beast(helper, 30.5, 2, 30.5, false); int[] t = {0};
        helper.runAfterDelay(5, () -> {
            PartEntity<?>[] parts = beast.getParts(); helper.assertTrue(parts.length == 5, "Its head, neck, chest and abdomen");
            for (PartEntity<?> part : parts) { beast.setHealth(100); beast.invulnerableTime = 0; part.hurt(helper.getLevel().damageSources().generic(), 10); helper.assertTrue(beast.getHealth() < 100, "Each of them hurts it"); }
            helper.assertTrue(parts[0].getY() > beast.getY() + 2 && parts[0].getZ() > beast.getZ() + 1.4 && parts[4].getZ() < beast.getZ() - 1.4, "Where they are drawn: " + parts[0].position().subtract(beast.position()) + " " + parts[4].position().subtract(beast.position())); beast.kill();
        });
        helper.onEachTick(() -> { if (beast.isDeadOrDying() && !beast.isRemoved()) t[0]++; });
        helper.runAfterDelay(100, () -> { helper.assertTrue(beast.isRemoved() && Math.abs(t[0] - GrimLurkerEntity.DEATH_TICKS) <= 2, "It curls up before it is gone: " + t[0]); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "grim_lurker_boots")
    public static void theBootsClimbWalls(GameTestHelper helper) {
        floor(helper);
        for (int x = 28; x < 34; x++) for (int z = 32; z < 36; z++) for (int y = 2; y < 9; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.OBSIDIAN);
        var player = helper.makeMockPlayer(GameType.SURVIVAL); Vec3 at = helper.absoluteVec(new Vec3(30.5, 2, 31.7)); var event = new PlayerTickEvent.Post(player); double[] top = new double[2];
        for (int worn = 0; worn < 2; worn++) {
            if (worn == 1) player.setItemSlot(EquipmentSlot.FEET, new ItemStack(LurkerBootsItem.BOOTS.get()));
            player.setPos(at); player.setDeltaMovement(Vec3.ZERO); player.fallDistance = 0;
            for (int i = 0; i < 90; i++) { Vec3 v = player.getDeltaMovement(); player.move(MoverType.SELF, new Vec3(0, v.y, 0.1)); player.setDeltaMovement(0, player.onGround() ? -0.08 : (player.getDeltaMovement().y - 0.08) * 0.98, 0); LurkerBootsItem.climb(event); }
            top[worn] = player.getY() - at.y;
        }
        helper.assertTrue(top[0] < 0.01 && Math.abs(top[1] - 7) < 0.01, "Seven blocks up with them, none without: " + top[0] + " " + top[1]);
        player.setPos(at.add(0, 3, 0)); player.setOnGround(false); player.fallDistance = 5; player.setDeltaMovement(0, -0.5, 0); player.horizontalCollision = false; LurkerBootsItem.climb(event);
        helper.assertTrue(player.getDeltaMovement().y == -0.5, "Letting go, it falls"); player.setShiftKeyDown(true); LurkerBootsItem.climb(event);
        helper.assertTrue(player.getDeltaMovement().y == 0 && player.fallDistance == 0, "Sneaking, it holds on"); player.setPos(at.add(0, 3, -2)); player.setDeltaMovement(0, -0.5, 0); LurkerBootsItem.climb(event);
        helper.assertTrue(player.getDeltaMovement().y == -0.5, "Only on a wall");
        var recipe = helper.getLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "lurker_boots"));
        helper.assertTrue(recipe.isPresent() && recipe.get().value().getResultItem(helper.getLevel().registryAccess()).is(LurkerBootsItem.BOOTS.get()), "Made of lurker hide");
        player.discard(); helper.succeed();
    }
}
