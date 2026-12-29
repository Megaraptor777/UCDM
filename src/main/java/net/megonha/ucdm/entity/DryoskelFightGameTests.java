package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Dryoskel's planned fight: its order, and the skills he learnt in 0.102.0. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class DryoskelFightGameTests {
    private static final int BEGINS = PyrotitanGameTests.SPAWN_SHIELD;
    private static void floor(GameTestHelper helper) { for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    private static DryoskelEntity boss(GameTestHelper helper, int x, int z, boolean ai) {   // looking south (+z)
        var boss = helper.spawn(UCDM.DRYOSKEL.get(), new BlockPos(x, 2, z)); boss.setNoAi(!ai); boss.setYRot(0); boss.setYBodyRot(0); boss.setYHeadRot(0); return boss;
    }
    private static Zombie man(GameTestHelper helper, int x, int z) { return DryoskelGameTests.man(helper, new BlockPos(x, 2, z)); }
    private static <T extends Entity> List<T> all(GameTestHelper helper, Class<T> type, Entity around) { return helper.getLevel().getEntitiesOfClass(type, new AABB(around.blockPosition()).inflate(40), e -> !e.isRemoved()); }
    private static void strike(Entity thing, LivingEntity striker) { thing.tickCount += 5; thing.hurt(thing.damageSources().mobAttack(striker), 6); }
    private static float lost(LivingEntity victim) { return 2000 - victim.getHealth(); }

    /** Left to himself, for half a minute: what comes next cannot be told, and he never stops doing something. */
    @GameTest(template = "leap_arena", timeoutTicks = 720, batch = "dryoskel_draw")
    public static void hisFightIsDrawnByLotWithoutRest(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 24, true); var man = man(helper, 32, 32); List<Integer> casts = new ArrayList<>(); int[] idle = {0, 0}, blows = {0}; boss.setTarget(man);
        helper.onEachTick(() -> {
            if (boss.isRemoved()) return; man.setHealth(2000); if (man.distanceTo(boss) > 12) man.setPos(boss.position().add(0, 0, 5));
            int cast = boss.cast(); boolean striking = boss.attack() != 0; idle[0] = cast == 0 && !striking ? idle[0] + 1 : 0; idle[1] = Math.max(idle[1], idle[0]); if (striking) blows[0]++; if (cast != 0 && (casts.isEmpty() || casts.getLast() != cast)) casts.add(cast);
        });
        helper.runAfterDelay(BEGINS + 600, () -> {
            com.mojang.logging.LogUtils.getLogger().info("[draw] dryoskel {} idle {}", casts, idle[1]);
            helper.assertTrue(blows[0] > 20 && new HashSet<>(casts).size() >= 4, "Blows and a good many skills, got " + casts); helper.assertTrue(idle[1] <= Whim.PATIENCE + 20, "He never rests: idle for " + idle[1] + " ticks"); boss.discard(); man.discard(); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "dryoskel_draw_list")
    public static void everySkillIsInTheDraw(GameTestHelper helper) {
        var seen = new HashSet<Integer>(); for (int skill : DryoskelEntity.SKILLS) seen.add(skill);
        for (int skill : new int[]{DryoskelEntity.VINES, DryoskelEntity.JET, DryoskelEntity.SCYTHE, DryoskelEntity.SPORES, DryoskelEntity.TRAPS, DryoskelEntity.SWARM, DryoskelEntity.SUMMON, DryoskelEntity.ABSORB, DryoskelEntity.SWING, DryoskelEntity.TREE_PULL,
                DryoskelEntity.MAW, DryoskelEntity.ROOTS, DryoskelEntity.FALSE_TREES, DryoskelEntity.HUNT, DryoskelEntity.NOOSE, DryoskelEntity.MAZE}) helper.assertTrue(seen.contains(skill), "Skill " + skill + " must be in it");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 170, batch = "dryoskel_maw")
    public static void theMouthSwallowsWhoeverStays(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 20, false); var man = man(helper, 32, 32); boss.setTarget(man); boss.begin(DryoskelEntity.MAW, 0);
        helper.runAfterDelay(38, () -> { helper.assertTrue(man.getHealth() == 2000 && all(helper, DryoskelMawEntity.class, boss).size() == 1, "A second and a half of warning"); });
        helper.runAfterDelay(120, () -> { helper.assertTrue(lost(man) == 108, "Three seconds inside, 18 every half: lost " + lost(man)); boss.discard(); man.discard(); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "dryoskel_maw_out")
    public static void theMouthIsLeftOrCutOpenFromWithin(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 20, false); var man = man(helper, 32, 32); var out = man(helper, 32, 40);
        var maw = DryoskelSpellEntity.cast(helper.getLevel(), UCDM.DRYOSKEL_MAW.get(), boss, man.position(), 60); var empty = DryoskelSpellEntity.cast(helper.getLevel(), UCDM.DRYOSKEL_MAW.get(), boss, out.position(), 60);
        helper.runAfterDelay(20, () -> out.setPos(out.position().add(3, 0, 0)));
        helper.runAfterDelay(35, () -> {
            helper.assertTrue(maw.full() && !empty.full() && lost(out) == 0, "Only whoever stayed is inside"); for (int i = 0; i < 3; i++) { helper.assertTrue(maw.full(), "Three blows"); strike(maw, man); }
            helper.assertTrue(!maw.full(), "set them free"); float then = lost(man); helper.runAfterDelay(30, () -> { helper.assertTrue(lost(man) == then && maw.isRemoved(), "and it withers"); boss.discard(); man.discard(); out.discard(); helper.succeed(); });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 170, batch = "dryoskel_roots")
    public static void threeLinesOfHungryRootsRunAlongTheGround(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 20, false); var man = man(helper, 32, 32); var aside = man(helper, 38, 32); boss.setTarget(man); boss.begin(DryoskelEntity.ROOTS, 0); int[] lines = {0}; var seen = new HashSet<Integer>();
        helper.onEachTick(() -> all(helper, DryoskelRootsEntity.class, boss).forEach(roots -> { if (seen.add(roots.getId())) lines[0]++; }));
        helper.runAfterDelay(110, () -> { helper.assertTrue(lines[0] == 3 && lost(man) == 210 && lost(aside) == 0, lines[0] + " lines of 70, lost " + lost(man) + " and aside " + lost(aside)); boss.discard(); man.discard(); aside.discard(); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "dryoskel_roots_wall")
    public static void aWallStopsTheHungryRoots(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 20, false); var man = man(helper, 32, 32); for (int x = 26; x < 39; x++) for (int y = 2; y < 6; y++) helper.setBlock(new BlockPos(x, y, 28), Blocks.STONE);
        var roots = DryoskelSpellEntity.cast(helper.getLevel(), UCDM.DRYOSKEL_ROOTS.get(), boss, boss.position(), 80); roots.setup(0);
        helper.runAfterDelay(50, () -> { helper.assertTrue(roots.length() < 9 && lost(man) == 0, "They end at the wall, after " + roots.length()); boss.discard(); man.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "dryoskel_noose")
    public static void theNooseHangsWhoeverStaysInside(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 20, false); var man = man(helper, 32, 32); boss.setTarget(man); boss.begin(DryoskelEntity.NOOSE, 0); double[] top = {0}; double y = man.getY(); helper.onEachTick(() -> top[0] = Math.max(top[0], man.getY() - y));
        helper.runAfterDelay(40, () -> helper.assertTrue(lost(man) == 0, "A second and a half of warning"));
        helper.runAfterDelay(110, () -> { helper.assertTrue(lost(man) == 55 && top[0] > 2 && man.getY() - y < 0.1, "Two seconds in the air and 55 in all, lost " + lost(man) + ", up " + top[0]); boss.discard(); man.discard(); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "dryoskel_noose_out")
    public static void theNooseIsLeftOrCut(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 20, false); var man = man(helper, 32, 32); var out = man(helper, 33, 33); var noose = DryoskelSpellEntity.cast(helper.getLevel(), UCDM.DRYOSKEL_NOOSE.get(), boss, man.position(), 40);
        helper.runAfterDelay(15, () -> out.setPos(out.position().add(4, 0, 0)));
        helper.runAfterDelay(36, () -> {
            helper.assertTrue(noose.prey() == man, "It has whoever stayed"); for (int i = 0; i < 3; i++) strike(noose, out); helper.assertTrue(noose.prey() == null, "Three blows cut it"); float then = lost(man);
            helper.runAfterDelay(25, () -> { helper.assertTrue(lost(man) == then && lost(out) == 0, "and that is all"); boss.discard(); man.discard(); out.discard(); helper.succeed(); });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "dryoskel_false")
    public static void strikingTheTrueTreeWakesHimAtOnce(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 22, false); var man = man(helper, 32, 32); boss.setTarget(man); boss.begin(DryoskelEntity.FALSE_IN, 0);
        helper.runAfterDelay(40, () -> {
            var trees = all(helper, DryoskelDecoyEntity.class, man); helper.assertTrue(boss.cast() == DryoskelEntity.FALSE_TREES && boss.isDisguised() && trees.size() == 3, "He and three others, found " + trees.size());
            for (Entity tree : new Entity[]{boss, trees.get(0), trees.get(1), trees.get(2)}) { double far = Math.hypot(tree.getX() - man.getX(), tree.getZ() - man.getZ()); helper.assertTrue(Math.abs(far - DryoskelEntity.FALSE_RING) < 0.1, "All around, as far: " + far); }
            man.setPos(trees.get(0).position().add(2, 0, 0)); strike(trees.get(0), man); helper.assertTrue(trees.get(0).isRemoved() && lost(man) == 45 && boss.cast() == DryoskelEntity.FALSE_TREES, "A false one lets go of its spores: 45, not " + lost(man));
            man.setPos(boss.position().add(3, 0, 0)); boss.invulnerableTime = 0; boss.hurt(boss.damageSources().mobAttack(man), 5); helper.assertTrue(boss.cast() == DryoskelEntity.AMBUSH, "The true one wakes and strikes, doing " + boss.cast());
            helper.runAfterDelay(8, () -> { helper.assertTrue(trees.stream().allMatch(Entity::isRemoved), "and the others fall apart"); boss.discard(); man.discard(); helper.succeed(); });
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 330, batch = "dryoskel_false_late")
    public static void leftAloneHeAmbushesFromAmongTheFalseTrees(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 22, true); var man = man(helper, 32, 32); boss.goalSelector.removeAllGoals(goal -> true); boss.setTarget(man); boss.setNoAi(true);
        helper.runAfterDelay(BEGINS, () -> { boss.setNoAi(false); boss.setTarget(man); boss.begin(DryoskelEntity.FALSE_IN, 0); });
        helper.runAfterDelay(BEGINS + 170, () -> helper.assertTrue(boss.cast() == DryoskelEntity.FALSE_TREES && lost(man) == 0, "He waits for eight seconds: " + boss.cast() + ", " + lost(man)));
        helper.runAfterDelay(BEGINS + 184 + 18, () -> { helper.assertTrue(lost(man) == 135, "and then strikes, 135: lost " + lost(man)); boss.discard(); man.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "dryoskel_beast")
    public static void theHuntSpringsThreeTimes(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 20, false); var man = man(helper, 32, 32); boss.setTarget(man); boss.begin(DryoskelEntity.HUNT, 0); List<Integer> hits = new ArrayList<>(); float[] last = {2000}; int[] t = {0};
        helper.onEachTick(() -> { t[0]++; if (man.getHealth() < last[0]) { hits.add(t[0]); last[0] = man.getHealth(); } });
        helper.runAfterDelay(230, () -> {
            helper.assertTrue(hits.size() == 3 && lost(man) == 240, "Three springs of 80 at whoever stands still, at " + hits + ", lost " + lost(man));
            helper.assertTrue(all(helper, DryoskelGrassEntity.class, man).isEmpty() && all(helper, DryoskelBeastEntity.class, man).isEmpty(), "and the grass is gone"); boss.discard(); man.discard(); helper.succeed();
        });
    }

    /** From the middle of the maze there is always a way out, at least as wide as a player with room to spare. */
    private static boolean wayOut(List<DryoskelThornsEntity> walls, Vec3 from) {
        double grid = 0.5; var seen = new HashSet<Long>(); var next = new ArrayDeque<int[]>(); next.add(new int[]{0, 0});
        while (!next.isEmpty()) {
            int[] at = next.poll(); if (!seen.add(BlockPos.asLong(at[0], 0, at[1]))) continue; if (Math.abs(at[0] * grid) > 14 || Math.abs(at[1] * grid) > 14) return true;
            AABB body = AABB.ofSize(from.add(at[0] * grid, 1, at[1] * grid), 1, 1.8, 1); if (walls.stream().anyMatch(wall -> wall.getBoundingBox().intersects(body))) continue;
            next.add(new int[]{at[0] + 1, at[1]}); next.add(new int[]{at[0] - 1, at[1]}); next.add(new int[]{at[0], at[1] + 1}); next.add(new int[]{at[0], at[1] - 1});
        }
        return false;
    }
    @GameTest(template = "leap_arena", timeoutTicks = 340, batch = "dryoskel_maze")
    public static void theMazeHasAWayOutAndWithersInTwelveSeconds(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 22, false); var man = man(helper, 32, 32); boss.setTarget(man); boss.begin(DryoskelEntity.MAZE, 0); int[] lasted = {0};
        helper.onEachTick(() -> { if (!all(helper, DryoskelThornsEntity.class, man).isEmpty()) lasted[0]++; });
        helper.runAfterDelay(50, () -> {
            var walls = all(helper, DryoskelThornsEntity.class, man); helper.assertTrue(walls.size() > 20 && wayOut(walls, man.position()), "A maze of " + walls.size() + " walls with a way out");
            helper.assertTrue(walls.stream().allMatch(Entity::canBeCollidedWith) && walls.stream().noneMatch(boss::canCollideWith) && walls.stream().allMatch(man::canCollideWith), "Nobody goes through them but him"); helper.assertTrue(lost(man) == 0, "Whoever stands in the middle is not touched");
            var wall = walls.get(0); man.setPos(wall.position().add(wall.east() ? 0 : 0.75, 0, wall.east() ? 0.75 : 0));
        });
        helper.runAfterDelay(62, () -> { helper.assertTrue(lost(man) == 22, "22 for whoever touches one, lost " + lost(man)); man.setPos(helper.absoluteVec(new Vec3(4, 2, 4))); });
        helper.runAfterDelay(300, () -> { helper.assertTrue(Math.abs(lasted[0] - 240) <= 3, "Twelve seconds, not " + lasted[0] + " ticks"); boss.discard(); man.discard(); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "dryoskel_maze_cut")
    public static void thornsAreCutOrBurnt(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 12, false); var level = helper.getLevel(); var player = ElectroniteGameTests.player(helper, new BlockPos(32, 2, 50));
        DryoskelThornsEntity[] wall = new DryoskelThornsEntity[3]; for (int i = 0; i < 3; i++) { wall[i] = DryoskelSpellEntity.cast(level, UCDM.DRYOSKEL_THORNS.get(), boss, helper.absoluteVec(new Vec3(20 + i * 5, 2, 40)), 240); wall[i].setup(true); }
        var alone = DryoskelSpellEntity.cast(level, UCDM.DRYOSKEL_THORNS.get(), boss, helper.absoluteVec(new Vec3(50, 2, 40)), 240); alone.setup(true);
        helper.runAfterDelay(25, () -> {
            for (int i = 0; i < 3; i++) strike(alone, player); helper.assertTrue(alone.isRemoved(), "Three blows cut one");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL)); wall[1].interact(player, InteractionHand.MAIN_HAND); helper.assertTrue(wall[1].litAt() >= 0 && !wall[1].canBeCollidedWith(), "Fire opens it at once");
        });
        helper.runAfterDelay(70, () -> { for (var each : wall) helper.assertTrue(each.isRemoved(), "and spreads to those beside it"); boss.discard(); player.discard(); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 520, batch = "dryoskel_once")
    public static void theMazeComesAtHalfHisHealthAndTheSpringAtAThirdOnlyOnce(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 24, true); var man = man(helper, 32, 32); boss.setTarget(man); int[] mazes = {0, 0, 0, 0};
        helper.onEachTick(() -> { if (boss.isRemoved()) return; if (mazes[3] == 1 && mazes[1] == 0) boss.setHealth(340);   // however much he drinks
            man.setHealth(2000); if (man.distanceTo(boss) > 14) man.setPos(boss.position().add(0, 0, 6)); int cast = boss.cast(); if (cast != mazes[2]) { if (cast == DryoskelEntity.MAZE) mazes[0]++; if (cast == DryoskelEntity.ROOT_IN) mazes[1]++; } mazes[2] = cast; });
        helper.runAfterDelay(BEGINS, () -> boss.setHealth(600));
        helper.runAfterDelay(BEGINS + 160, () -> { helper.assertTrue(mazes[0] == 1 && mazes[1] == 0, "The maze once, and no spring yet: " + mazes[0] + ", " + mazes[1]); mazes[3] = 1; });
        helper.runAfterDelay(BEGINS + 420, () -> { helper.assertTrue(mazes[0] == 1 && mazes[1] == 1, "Each of them once: " + mazes[0] + ", " + mazes[1]); boss.discard(); man.discard(); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "dryoskel_nbt")
    public static void whatHeHasAlreadyDoneIsRemembered(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 24, false); var tag = new net.minecraft.nbt.CompoundTag(); tag.putBoolean("Mazed", true);
        boss.readAdditionalSaveData(tag); var saved = new net.minecraft.nbt.CompoundTag(); boss.addAdditionalSaveData(saved); helper.assertTrue(saved.getBoolean("Mazed"), "Kept in the save"); boss.discard(); helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "dryoskel_maze_chunks")
    public static void fireSpreadsFromOneChunkToTheNext(GameTestHelper helper) {
        floor(helper); var boss = boss(helper, 32, 12, false); var level = helper.getLevel(); var pairs = new java.util.ArrayList<DryoskelThornsEntity[]>();
        for (int i = 0; i < 16; i++) {   // one of them has a border of a chunk between the two
            var two = new DryoskelThornsEntity[3]; for (int j = 0; j < 3; j++) { two[j] = DryoskelSpellEntity.cast(level, UCDM.DRYOSKEL_THORNS.get(), boss, helper.absoluteVec(new Vec3(20 + i + (j == 2 ? 11 : j * 5), 2, 20 + i * 2)), 240); two[j].setup(true); } pairs.add(two);
        }
        helper.runAfterDelay(25, () -> pairs.forEach(two -> two[0].light(true)));
        helper.runAfterDelay(38, () -> {
            boolean all = pairs.stream().allMatch(two -> two[1].litAt() >= 0), far = pairs.stream().anyMatch(two -> two[2].litAt() >= 0); boss.discard(); pairs.forEach(two -> { for (var each : two) each.discard(); });
            helper.assertTrue(all, "Whoever stands beside it burns too, wherever that is"); helper.assertTrue(!far, "But not one further away"); helper.succeed();
        });
    }
}
