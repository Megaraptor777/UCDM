package net.megonha.ucdm.entity;

import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What the bosses with a planned fight share (see {@link Onslaught}). */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class OnslaughtGameTests {
    /** As fast as a player sprints, in blocks per tick. */
    private static final double SPRINT = 0.28;
    private static final int BEGINS = PyrotitanGameTests.SPAWN_SHIELD;

    private static void floor(GameTestHelper helper) { for (int x = 2; x <= 61; x++) for (int z = 2; z <= 61; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE); }
    /** One that moves, but only does what the test tells it to. */
    private static <T extends Mob> T live(GameTestHelper helper, EntityType<T> type, double x, double z) {
        T boss = helper.spawn(type, new BlockPos((int) x, 2, (int) z)); boss.goalSelector.removeAllGoals(goal -> true); boss.targetSelector.removeAllGoals(goal -> true); return boss;
    }
    /** Of the size of a player, and with nothing on. */
    private static Zombie prey(GameTestHelper helper, double x, double z) {
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos((int) x, 2, (int) z)); zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000); zombie.setHealth(5000);
        zombie.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); zombie.getAttribute(Attributes.ARMOR).setBaseValue(0); zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.STONE_BUTTON)); return zombie;
    }
    private static void face(Mob boss, LivingEntity target) {
        float yaw = (float) Math.toDegrees(Math.atan2(target.getZ() - boss.getZ(), target.getX() - boss.getX())) - 90; boss.setYRot(yaw); boss.setYBodyRot(yaw); boss.setYHeadRot(yaw);
    }

    /** How the prey moves: straight away from it, or round it. */
    private static final BiFunction<Vec3, Integer, Vec3> BACK = (away, t) -> away.scale(SPRINT), ASIDE = (away, t) -> new Vec3(-away.z, 0, away.x).scale(SPRINT);
    /** One blow at a prey three blocks away that moves so from the start. Whether it is struck within so many ticks must be as said. */
    private static <T extends Mob> void blow(GameTestHelper helper, EntityType<T> type, Consumer<T> blow, BiFunction<Vec3, Integer, Vec3> moves, int within, boolean struck, String what) {
        floor(helper); var boss = live(helper, type, 32, 24); var prey = prey(helper, 32, 27); int[] t = {0};
        helper.runAfterDelay(BEGINS, () -> { prey.setPos(boss.getX(), boss.getY(), boss.getZ() + 3); boss.setTarget(prey); face(boss, prey); prey.setHealth(5000); blow.accept(boss); t[0] = 1; });
        helper.onEachTick(() -> {
            if (t[0] == 0 || t[0]++ > within) return;
            Vec3 away = prey.position().subtract(boss.position()).multiply(1, 0, 1).normalize(), to = prey.position().add(moves.apply(away, t[0])); prey.setPos(to.x, to.y, to.z); prey.setDeltaMovement(Vec3.ZERO);
        });
        helper.runAfterDelay(BEGINS + within, () -> {
            helper.assertTrue(prey.getHealth() < 5000 == struck, what + ": lost " + (5000 - prey.getHealth()) + ", now " + prey.position().subtract(boss.position()).horizontalDistance() + " away");
            boss.discard(); prey.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_kakareko_back")
    public static void kakarekoFollowsWhoeverBacksAway(GameTestHelper helper) { blow(helper, UCDM.KAKAREKO.get(), b -> b.attack(KakarekoEntity.CLAW), BACK, 9, true, "Backing away from its claws is not enough"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_kakareko_aside")
    public static void kakarekoMissesWhoeverStepsAside(GameTestHelper helper) { blow(helper, UCDM.KAKAREKO.get(), b -> b.attack(KakarekoEntity.CLAW), ASIDE, 9, false, "Going round it is"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_kakareko_slam_back")
    public static void kakarekoSlamsWhoeverBacksAway(GameTestHelper helper) { blow(helper, UCDM.KAKAREKO.get(), b -> b.attack(KakarekoEntity.SLAM), BACK, 24, true, "Nor from its slam"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_kakareko_slam_aside")
    public static void kakarekoSlamMissesWhoeverStepsAside(GameTestHelper helper) { blow(helper, UCDM.KAKAREKO.get(), b -> b.attack(KakarekoEntity.SLAM), ASIDE, 24, false, "Going round it is, for the slam too"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_penasyd_back")
    public static void penasydFollowsWhoeverBacksAway(GameTestHelper helper) { blow(helper, UCDM.PENASYD.get(), b -> b.attack(PenasydEntity.CLAWS), BACK, 9, true, "Backing away from its claws is not enough"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_penasyd_aside")
    public static void penasydMissesWhoeverStepsAside(GameTestHelper helper) { blow(helper, UCDM.PENASYD.get(), b -> b.attack(PenasydEntity.CLAWS), ASIDE, 9, false, "Going round it is"); }
    /** The club goes all the way round: that one, and only that one, is to be fled. */
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_penasyd_tail_back")
    public static void penasydTailIsToBeFled(GameTestHelper helper) { blow(helper, UCDM.PENASYD.get(), b -> b.attack(PenasydEntity.TAIL), BACK, 24, false, "Its tail is swept where it stands"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_penasyd_tail_aside")
    public static void penasydTailReachesAllAround(GameTestHelper helper) { blow(helper, UCDM.PENASYD.get(), b -> b.attack(PenasydEntity.TAIL), ASIDE, 24, true, "And going round it does not help there"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_scathrax_back")
    public static void scathraxFollowsWhoeverBacksAway(GameTestHelper helper) { blow(helper, UCDM.SCATHRAX.get(), b -> b.startAttack(ScathraxEntity.CLAW, b.getTarget()), BACK, 10, true, "Backing away from his claw is not enough"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_scathrax_aside")
    public static void scathraxMissesWhoeverStepsAside(GameTestHelper helper) { blow(helper, UCDM.SCATHRAX.get(), b -> b.startAttack(ScathraxEntity.CLAW, b.getTarget()), ASIDE, 10, false, "Going round him is"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_scathrax_both_back")
    public static void scathraxBothClawsFollowWhoeverBacksAway(GameTestHelper helper) { blow(helper, UCDM.SCATHRAX.get(), b -> b.startAttack(ScathraxEntity.CLAWS, b.getTarget()), BACK, 17, true, "Nor from both of them"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_scathrax_both_aside")
    public static void scathraxBothClawsMissWhoeverStepsAside(GameTestHelper helper) { blow(helper, UCDM.SCATHRAX.get(), b -> b.startAttack(ScathraxEntity.CLAWS, b.getTarget()), ASIDE, 17, false, "Going round him is, for both too"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_dryoskel_back")
    public static void dryoskelFollowsWhoeverBacksAway(GameTestHelper helper) { blow(helper, UCDM.DRYOSKEL.get(), b -> b.startAttack(DryoskelEntity.CLAW, b.getTarget()), BACK, 11, true, "Backing away from his claw is not enough"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_dryoskel_aside")
    public static void dryoskelMissesWhoeverStepsAside(GameTestHelper helper) { blow(helper, UCDM.DRYOSKEL.get(), b -> b.startAttack(DryoskelEntity.CLAW, b.getTarget()), ASIDE, 11, false, "Going round him is"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_dryoskel_slam_back")
    public static void dryoskelSlamsWhoeverBacksAway(GameTestHelper helper) { blow(helper, UCDM.DRYOSKEL.get(), b -> b.startAttack(DryoskelEntity.SLAM, b.getTarget()), BACK, 24, true, "Nor from both his hands"); }
    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "onslaught_dryoskel_slam_aside")
    public static void dryoskelSlamMissesWhoeverStepsAside(GameTestHelper helper) { blow(helper, UCDM.DRYOSKEL.get(), b -> b.startAttack(DryoskelEntity.SLAM, b.getTarget()), ASIDE, 24, false, "Going round him is, for both too"); }
    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "onslaught_rocket_back")
    public static void rocketFollowsWhoeverBacksAway(GameTestHelper helper) { blow(helper, BossUpdate.ROCKET_TYRANT.get(), b -> b.begin(RocketTyrantEntity.BLOWS), BACK, 46, true, "Backing away from his fists is not enough"); }
    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "onslaught_rocket_aside")
    public static void rocketMissesWhoeverStepsAside(GameTestHelper helper) { blow(helper, BossUpdate.ROCKET_TYRANT.get(), b -> b.begin(RocketTyrantEntity.BLOWS), ASIDE, 46, false, "Going round him is, for all three"); }

    /** Nothing goes through armour by itself; but if a quarter is asked for, on Hard a blow of 16 is one of 24 for a player: whoever wears netherite with Protection IV takes 8.2 of it, not 3.4. */
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "onslaught_pierce")
    public static void asMuchAsIsAskedForGoesThroughAnyArmour(GameTestHelper helper) {
        floor(helper); var level = helper.getLevel(); var protection = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.PROTECTION);
        var knight = prey(helper, 32, 40); var bare = prey(helper, 36, 40); knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20); knight.setHealth(20);
        var worn = new ItemStack[]{new ItemStack(Items.NETHERITE_HELMET), new ItemStack(Items.NETHERITE_CHESTPLATE), new ItemStack(Items.NETHERITE_LEGGINGS), new ItemStack(Items.NETHERITE_BOOTS)};
        var slots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) { worn[i].enchant(protection, 4); knight.setItemSlot(slots[i], worn[i]); }
        var kakareko = live(helper, UCDM.KAKAREKO.get(), 20, 20); kakareko.setNoAi(true); var tyrant = live(helper, BossUpdate.ROCKET_TYRANT.get(), 28, 20); tyrant.setNoAi(true); var other = live(helper, UCDM.VANKYU.get(), 40, 12); other.setNoAi(true);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(knight.getArmorValue() == 20, "Full netherite, not " + knight.getArmorValue());
            helper.assertTrue(Math.abs(took(knight, kakareko, 24) - took(knight, other, 24)) < 0.01F, "By itself nothing goes through"); BossConfigGameTests.loadConfig(helper);
            var his = Config.KAKAREKO.skills.get("armor_pierce"); var theirs = Config.ROCKET_TYRANT.skills.get("armor_pierce"); double was = his.get(), were = theirs.get(); his.set(25.0); theirs.set(20.0); try {
            float[][] promised = {{24, 8.2F}, {33, 11.8F}, {45, 17}};
            for (float[] blow : promised) {
                float took = took(knight, kakareko, blow[0]);
                helper.assertTrue(Math.abs(took - blow[1]) < 0.1F, blow[0] + " must take " + blow[1] + ", took " + took);
            }
            float through = took(knight, tyrant, 24), closed = took(knight, other, 24);
            helper.assertTrue(through > closed * 1.7F && through < took(knight, kakareko, 24), "A fifth of what Rocket Tyrant does goes through: " + through + " against " + closed);
            float all = took(bare, kakareko, 24); helper.assertTrue(Math.abs(all - 24) < 0.1F, "Without armour nothing changes: " + all);
            } finally { his.set(was); theirs.set(were); }
            helper.succeed();
        });
    }
    private static float took(LivingEntity victim, Mob boss, float damage) {
        victim.setHealth(victim.getMaxHealth()); victim.invulnerableTime = 0; float before = victim.getHealth(); victim.hurt(boss.damageSources().mobAttack(boss), damage); return before - victim.getHealth();
    }

    /** Whoever keeps going the same way is met there. */
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "onslaught_lead")
    public static void theirAimGoesAheadOfThePreyButNotThroughWalls(GameTestHelper helper) {
        floor(helper); var prey = prey(helper, 20, 32); var lead = new Lead();
        for (int i = 0; i < 12; i++) { prey.setPos(prey.getX() + SPRINT, prey.getY(), prey.getZ()); lead.watch(prey, i); }
        Vec3 there = lead.in(prey, 10).subtract(prey.position()); helper.assertTrue(Math.abs(there.x - SPRINT * 10) < 0.1 && Math.abs(there.z) < 0.01, "Ten ticks ahead of it, not " + there);
        helper.assertTrue(lead.in(prey, 100).distanceTo(prey.position()) < 8.1, "But never further than eight blocks");
        for (int y = 2; y < 6; y++) helper.setBlock(BlockPos.containing(helper.relativeVec(prey.position())).offset(2, y - 2, 0), Blocks.STONE);
        helper.assertTrue(lead.in(prey, 20).distanceTo(prey.position()) < 2.1, "Nor through a wall");
        lead.watch(prey, 40); helper.assertTrue(lead.in(prey, 10).equals(prey.position()), "After losing sight of it, it starts again"); helper.succeed();
    }

    private static boolean casting(Mob boss) {
        return switch (boss) { case KakarekoEntity one -> one.cast() != 0; case PenasydEntity one -> one.cast() != 0; case ScathraxEntity one -> one.cast() != 0; case DryoskelEntity one -> one.cast() != 0; default -> true; };
    }
    /** How much one skill does to whoever runs in a straight line, across and then so; and to whoever turns round once it has aimed (never, for what follows its prey until it is shattered). */
    private static <T extends Mob> void runner(GameTestHelper helper, EntityType<T> type, Consumer<T> skill, int turnsAt, int lasts, String what) { runner(helper, type, skill, turnsAt, lasts, what, 1); }
    /** So many times each, added up: for what scatters at random, of which one alone says little. */
    private static <T extends Mob> void runner(GameTestHelper helper, EntityType<T> type, Consumer<T> skill, int turnsAt, int lasts, String what, int times) {
        floor(helper); var boss = live(helper, type, 32, 14); var prey = prey(helper, 20, 28); int[] t = {-1}; float[] lost = {0, 0};
        helper.onEachTick(() -> {
            if (t[0] < 0) return; int now = t[0]++, round = now / (lasts + 10), at = now % (lasts + 10); if (round >= 2 * times) return;
            if (at == 0) { prey.setHealth(5000); prey.setPos(helper.absoluteVec(new Vec3(22, 2, 28))); boss.setPos(helper.absoluteVec(new Vec3(32, 2, 14))); boss.setDeltaMovement(Vec3.ZERO); boss.setTarget(prey); face(boss, prey); }
            Vec3 way = helper.absoluteVec(new Vec3(1, 0, 0)).subtract(helper.absoluteVec(Vec3.ZERO)).scale(round % 2 == 1 && turnsAt > 0 && at >= 6 + turnsAt ? -SPRINT : SPRINT); prey.setPos(prey.position().add(way)); prey.setDeltaMovement(Vec3.ZERO);
            if (at == 0) boss.setNoAi(false); else if (at > 7 && !casting(boss)) boss.setNoAi(true);   // only this skill, and not what it would draw next
            if (at == 6) skill.accept(boss);
            if (at == lasts + 5) lost[round % 2] += 5000 - prey.getHealth();
        });
        helper.runAfterDelay(BEGINS, () -> t[0] = 0);
        helper.runAfterDelay(BEGINS + 2 * times * (lasts + 10) + 2, () -> {
            com.mojang.logging.LogUtils.getLogger().info("[runner] {}: straight {}, turning {}", what, lost[0], lost[1]);
            helper.assertTrue(lost[0] > 0, what + " must reach whoever keeps running straight"); helper.assertTrue(turnsAt == 0 || lost[1] < lost[0], what + " must miss whoever turns: " + lost[1] + " of " + lost[0]); boss.discard(); prey.discard(); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "onslaught_run_dagger")
    public static void daggerMeetsWhoeverRunsStraight(GameTestHelper helper) { runner(helper, UCDM.KAKAREKO.get(), b -> b.begin(KakarekoEntity.DAGGER), 14, 40, "Kakareko: Dagger"); }
    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "onslaught_run_charge")
    public static void chargeMeetsWhoeverRunsStraight(GameTestHelper helper) { runner(helper, UCDM.KAKAREKO.get(), b -> b.begin(KakarekoEntity.CHARGE), 14, 40, "Kakareko: Charge"); }
    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "onslaught_run_spears")
    public static void spearsMeetsWhoeverRunsStraight(GameTestHelper helper) { runner(helper, UCDM.PENASYD.get(), b -> b.begin(PenasydEntity.SPEARS), 22, 58, "Penasyd: Spears"); }
    @GameTest(template = "leap_arena", timeoutTicks = 800, batch = "onslaught_run_bloodspears")
    public static void bloodSpearsMeetsWhoeverRunsStraight(GameTestHelper helper) { runner(helper, UCDM.SCATHRAX.get(), b -> b.begin(ScathraxEntity.SPEARS, 0), 26, 50, "Scathrax: BloodSpears", 5); }
    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "onslaught_run_greatspear")
    public static void greatSpearMeetsWhoeverRunsStraight(GameTestHelper helper) { runner(helper, UCDM.SCATHRAX.get(), b -> b.begin(ScathraxEntity.GREAT, 0), 0, 62, "Scathrax: GreatSpear"); }
    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "onslaught_run_slashes")
    public static void slashesMeetsWhoeverRunsStraight(GameTestHelper helper) { runner(helper, UCDM.SCATHRAX.get(), b -> b.begin(ScathraxEntity.SLASH, 0), 9, 44, "Scathrax: Slashes"); }
    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "onslaught_run_glide")
    public static void glideMeetsWhoeverRunsStraight(GameTestHelper helper) { runner(helper, UCDM.SCATHRAX.get(), b -> b.begin(ScathraxEntity.GLIDE, 0), 12, 42, "Scathrax: Glide"); }
    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "onslaught_run_noose")
    public static void nooseMeetsWhoeverRunsStraight(GameTestHelper helper) { runner(helper, UCDM.DRYOSKEL.get(), b -> b.begin(DryoskelEntity.NOOSE, 0), 16, 90, "Dryoskel: Noose"); }
    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "onslaught_run_maw")
    public static void mouthMeetsWhoeverRunsStraight(GameTestHelper helper) { runner(helper, UCDM.DRYOSKEL.get(), b -> b.begin(DryoskelEntity.MAW, 0), 12, 90, "Dryoskel: Mouth"); }
    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "onslaught_run_vines")
    public static void vinesMeetWhoeverRunsStraight(GameTestHelper helper) { runner(helper, UCDM.DRYOSKEL.get(), b -> b.begin(DryoskelEntity.VINES, 0), 0, 80, "Dryoskel: Vines"); }
    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "onslaught_run_roots")
    public static void rootsMeetWhoeverRunsStraight(GameTestHelper helper) { runner(helper, UCDM.DRYOSKEL.get(), b -> b.begin(DryoskelEntity.ROOTS, 0), 46, 90, "Dryoskel: Hungry Roots"); }
    /** Eating in its face: half a second of warning, and a blow that crosses the distance. */
    private static <T extends Mob> void meal(GameTestHelper helper, EntityType<T> type) {
        floor(helper); var boss = live(helper, type, 32, 24); var player = ElectroniteGameTests.player(helper, new BlockPos(32, 2, 30)); boolean[] eats = {false};
        helper.runAfterDelay(BEGINS, () -> {
            for (int i = 0; i < 70; i++) player.doTick();
            player.setPos(boss.getX(), boss.getY(), boss.getZ() + 6.5); boss.setTarget(player); face(boss, player); player.setHealth(2000);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE, 8)); player.startUsingItem(InteractionHand.MAIN_HAND); eats[0] = true; helper.assertTrue(player.isUsingItem(), "It must be eating");
        });
        helper.runAfterDelay(BEGINS + 9, () -> helper.assertTrue(player.getHealth() == 2000, "Half a second of warning first"));
        helper.runAfterDelay(BEGINS + 24, () -> {
            helper.assertTrue(player.getHealth() < 2000, "Whoever eats is struck; lost " + (2000 - player.getHealth()) + " at " + player.distanceTo(boss));
            player.discard(); boss.discard(); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "onslaught_meal_kakareko")
    public static void nobodyEatsBeforeKakareko(GameTestHelper helper) { meal(helper, UCDM.KAKAREKO.get()); }
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "onslaught_meal_penasyd")
    public static void nobodyEatsBeforePenasyd(GameTestHelper helper) { meal(helper, UCDM.PENASYD.get()); }
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "onslaught_meal_scathrax")
    public static void nobodyEatsBeforeScathrax(GameTestHelper helper) { meal(helper, UCDM.SCATHRAX.get()); }
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "onslaught_meal_dryoskel")
    public static void nobodyEatsBeforeDryoskel(GameTestHelper helper) { meal(helper, UCDM.DRYOSKEL.get()); }
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "onslaught_meal_rocket")
    public static void nobodyEatsBeforeRocketTyrant(GameTestHelper helper) { meal(helper, BossUpdate.ROCKET_TYRANT.get()); }
    /** Below 30% of its health its blows come a fifth sooner. */
    @GameTest(template = "leap_arena", timeoutTicks = 70, batch = "onslaught_last_stand")
    public static void aboutToFallTheyHurry(GameTestHelper helper) {
        floor(helper); var calm = live(helper, UCDM.KAKAREKO.get(), 16, 24); var pressed = live(helper, UCDM.KAKAREKO.get(), 48, 24); calm.setNoAi(true); pressed.setNoAi(true);
        pressed.setHealth(pressed.getMaxHealth() * 0.25F); int[] slam = {0, 0};
        helper.onEachTick(() -> { int i = 0; for (var boss : new KakarekoEntity[]{calm, pressed}) { if ("esmagar".equals(boss.animation())) slam[i]++; i++; } });
        helper.runAfterDelay(4, () -> { calm.attack(KakarekoEntity.SLAM); pressed.attack(KakarekoEntity.SLAM); });
        helper.runAfterDelay(50, () -> { helper.assertTrue(slam[0] > 10 && Math.abs(slam[1] - slam[0] * 0.8) <= 1.5, "A fifth less, not " + slam[0] + " and " + slam[1]); helper.succeed(); });
    }
    /** What comes next: a few blows four times in ten, and never the same thing twice in a row. */
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "onslaught_whim")
    public static void nobodyCanTellWhatComesNext(GameTestHelper helper) {
        var random = net.minecraft.util.RandomSource.create(7); int last = Whim.BLOWS, blows = 0, turns = 10000; var follows = new java.util.HashSet<Integer>(); int[] skills = {1, 2, 3, 4, 5};
        for (int i = 0; i < turns; i++) {
            int next = Whim.next(random, last, skills); helper.assertTrue(next != last, "Never the same twice: " + next); if (next == Whim.BLOWS) blows++; follows.add(last * 100 + next); last = next;
            int count = Whim.blows(random); helper.assertTrue(count >= 2 && count <= 5, "Two to five blows, not " + count);
        }
        helper.assertTrue(blows > turns * 0.25 && blows < turns * 0.33, "Two turns in seven are blows: " + blows); helper.assertTrue(follows.size() == 5 + 5 + 5 * 4, "Anything may follow anything else: " + follows.size()); helper.succeed();
    }
}
