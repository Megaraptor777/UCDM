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
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Xal'thurion, the Elder of Humanity: numbers, passives, blows and skills. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class XalthurionGameTests {
    private static XalthurionEntity xal(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.XALTHURION.get(), pos); boss.setNoAi(true); boss.setYRot(0); boss.setYBodyRot(0); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    /** A wall three blocks thick costs him swipes of his arms on the move, never a blow that roots him to the spot. */
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "xalthurion_wall")
    public static void opensHisWayWithoutStopping(GameTestHelper helper) {
        floor(helper);
        for (int x = 23; x < 42; x++) for (int y = 2; y < 14; y++) for (int z = 36; z <= 38; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        var boss = helper.spawn(UCDM.XALTHURION.get(), new BlockPos(32, 2, 31)); var pig = pig(helper, new BlockPos(32, 2, 57), 5000);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", pig.getUUID());   // it hurt him: he forgets whoever he has never seen
        boss.globalCooldown = 1000; boss.setYRot(0); boss.setYBodyRot(0); boss.setTarget(pig); int[] through = {0};   // only the way there is under test, not the skills
        helper.onEachTick(() -> {
            double z = boss.getZ() - helper.absolutePos(BlockPos.ZERO).getZ();
            if (through[0] == 0 && z < 40) helper.assertTrue(boss.attack() == 0, "He never stops to strike at the wall, but did " + boss.attack() + " at " + z);
            if (z > 34 && z < 40) helper.assertTrue(Math.abs(boss.getX() - pig.getX()) < 2.5, "Straight through, not round the wall: " + (boss.getX() - pig.getX()));
            if (through[0] == 0 && z > 40) through[0] = (int) helper.getTick();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(through[0] > 0, "Still behind the wall at " + (boss.getZ() - helper.absolutePos(BlockPos.ZERO).getZ()));
            helper.assertTrue(through[0] <= 40, "Through three blocks of stone in time, took " + through[0]);
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "xalthurion_attributes")
    public static void attributesCategorySizeAndImmunities(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 2600 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 280 && boss.getArmorValue() == 20
                && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.45) < 1e-6 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 3,
                "Xal'thurion: 2600 health, 280 damage, 20 armor, 0.45 speed, full knockback resistance, 128 tracking, 3 reach");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ELDERS && boss.getBbHeight() > 11 && boss.getParts().length == 18 && !boss.isPickable(), "An Elder over eleven blocks tall, struck part by part");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.explosion(null, null), 100)
                && !boss.hurt(sources.inFire(), 100) && !boss.hurt(sources.lava(), 100) && boss.fireImmune()
                && !boss.addEffect(new MobEffectInstance(MobEffects.WITHER, 100)), "Immune to falls, cacti, explosions, fire and potions");
        boss.setHealth(1000);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(boss.getHealth() >= 1004, "Continuous regeneration, 10 health per second, got " + boss.getHealth());
            boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "xalthurion_supremacy")
    public static void noDemonEverTargetsOrHurtsHim(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 32));
        var scathrax = helper.spawn(UCDM.SCATHRAX.get(), new BlockPos(50, 2, 50)); scathrax.setNoAi(true);
        var zasworder = helper.spawn(UCDM.ZASWORDER.get(), new BlockPos(12, 2, 50)); zasworder.setNoAi(true);
        scathrax.setTarget(boss); zasworder.setTarget(boss);
        helper.assertTrue(scathrax.getTarget() == null && zasworder.getTarget() == null, "Neither a Pentagon nor a Primordial Demon takes him as a target");
        helper.assertTrue(!BossTargeting.validVictim(scathrax, boss) && !BossTargeting.validVictim(zasworder, boss), "Their skills never pick him");
        helper.assertTrue(!boss.hurt(boss.damageSources().mobAttack(scathrax), 50) && !boss.hurt(boss.damageSources().mobAttack(zasworder), 50)
                && boss.getHealth() == 2600, "No demon can hurt him");
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(40, 2, 32));
        helper.assertTrue(boss.hurt(boss.damageSources().mobAttack(zombie), 50), "Anything else still can");
        boss.discard(); scathrax.discard(); zasworder.discard(); zombie.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "xalthurion_death_ray")
    public static void deathRayBurnsSixFoesWithWither(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 16));
        Pig[] pigs = new Pig[7];
        for (int i = 0; i < 6; i++) pigs[i] = pig(helper, new BlockPos(26 + i * 2, 2, 38), 20000);
        pigs[6] = pig(helper, new BlockPos(32, 2, 60), 20000);
        for (Pig pig : pigs) pig.setNoGravity(true);
        boss.setTarget(pigs[2]);
        boss.begin(XalthurionEntity.DEATH_RAY, 280);
        helper.runAfterDelay(XalthurionEntity.RAY_CAST + 4, () -> {
            for (int i = 0; i < 6; i++) {
                float lost = 20000 - pigs[i].getHealth();
                helper.assertTrue(lost >= 25 * 15 && pigs[i].hasEffect(MobEffects.WITHER), "Whoever stands still burns: 25 a tick and wither on foe " + i + "; lost " + lost);
            }
            helper.assertTrue(pigs[6].getHealth() == 20000, "No more than six foes at once");
            boss.discard(); for (Pig pig : pigs) pig.discard(); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "xalthurion_death_ray_run")
    public static void runningSidewaysEscapesTheDeathRay(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 16));
        Pig pig = pig(helper, new BlockPos(22, 2, 40), 20000); pig.setNoGravity(true); Vec3 start = pig.position();
        boss.setTarget(pig); boss.begin(XalthurionEntity.DEATH_RAY, 280);
        helper.onEachTick(() -> { if (pig.isAlive()) pig.setPos(start.add(Math.max(0, boss.castTicks() - XalthurionEntity.RAY_START) * 0.28, 0, 0)); });
        helper.runAfterDelay(XalthurionEntity.RAY_CAST - 4, () -> {
            float lost = 20000 - pig.getHealth();
            helper.assertTrue(lost <= 25 * 16, "At a run the beams stay behind; lost " + lost);
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "xalthurion_blast")
    public static void demonicExplosionDeals360AndWitherWithinEightBlocks(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 32));
        var near = pig(helper, new BlockPos(37, 2, 32), 5000);
        var far = pig(helper, new BlockPos(32, 2, 48), 5000);
        var sheltered = pig(helper, new BlockPos(26, 2, 32), 5000);
        for (int y = 2; y < 12; y++) for (int z = 28; z < 37; z++) helper.setBlock(new BlockPos(28, y, z), Blocks.OBSIDIAN);
        boss.explode(helper.getLevel());
        helper.assertTrue(sheltered.getHealth() == 5000, "A wall is shelter"); sheltered.discard();
        helper.assertTrue(5000 - near.getHealth() >= 360 && near.hasEffect(MobEffects.WITHER) && far.getHealth() == 5000,
                "360 damage and wither within 8 blocks, nothing beyond; lost " + (5000 - near.getHealth()));
        helper.assertTrue(boss.getHealth() == 2600, "His own explosion never hurts him");
        boss.discard(); near.discard(); far.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "xalthurion_telekinesis")
    public static void telekinesisLiftsHoldsAndHurls(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 16));
        var pig = pig(helper, new BlockPos(32, 2, 32), 5000);
        double startY = pig.getY();
        boss.setTarget(pig);
        boss.begin(XalthurionEntity.TELEKINESIS, 300);
        helper.runAfterDelay(XalthurionEntity.TELE_GRAB + 18, () -> {
            helper.assertTrue(boss.heldVictims().contains(pig) && pig.getY() > startY + 1.5, "His mind lifts it into the air, y " + pig.getY());
            helper.runAfterDelay(XalthurionEntity.TELE_THROW - XalthurionEntity.TELE_GRAB - 18 + 2, () -> {
                helper.assertTrue(pig.getDeltaMovement().length() > 0.8, "Then hurls it; speed " + pig.getDeltaMovement().length());
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "xalthurion_pentagon")
    public static void pentagonCallsOneLoyalDemonThatLeavesNothingBehind(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 20));
        var pig = pig(helper, new BlockPos(32, 2, 56), 2000);
        boss.setTarget(pig);
        boss.begin(XalthurionEntity.PENTAGON, 1500);
        helper.runAfterDelay(XalthurionEntity.PENTAGON_RISE + 2, () -> {
            var servants = helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(boss.blockPosition()).inflate(40), m -> XalthurionRules.isServant(m) && DryoskelRules.serves(m, boss));
            helper.assertTrue(servants.size() == 1, "Exactly one demon answers, got " + servants.size());
            Mob demon = servants.get(0);
            helper.assertTrue(BossCategory.of(demon) == BossCategory.PENTAGON_DEMONS && demon.getTarget() == pig, "One of the five Pentagon Demons, hunting his prey: " + demon.getType());
            demon.setTarget(boss);
            helper.assertTrue(demon.getTarget() == pig && !boss.hurt(boss.damageSources().mobAttack(demon), 50) && !BossTargeting.validVictim(boss, demon),
                    "It never turns on him, and neither side can hurt the other");
            Vec3 at = demon.position();
            demon.kill();
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(demon.isRemoved() && helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(at)).inflate(12)).isEmpty(),
                        "Slain, it dissolves without loot");
                var second = XalthurionRules.summon(boss, helper.getLevel(), pig, boss.position().add(0, 0, 10));
                second.getPersistentData().putLong(XalthurionRules.SERVANT_UNTIL, helper.getLevel().getGameTime());
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(second.isRemoved(), "After its 45 s it dissolves");
                    boss.discard(); pig.discard(); helper.succeed();
                });
            });
        });
    }

    /** Nothing of a summoned demon outlives it. */
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "xalthurion_leftovers")
    public static void whatTheDemonLeftGoesWithIt(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 20)); var level = helper.getLevel();
        var demon = XalthurionRules.summon(boss, level, null, boss.position().add(0, 0, 10));
        var his = UCDM.TERROR_TORNADO.get().create(level); his.setup(demon, new Vec3(1, 0, 0), 1); his.setPos(demon.position().add(6, 0, 0)); level.addFreshEntity(his);
        var other = UCDM.TERROR_TORNADO.get().create(level); other.setup(boss, new Vec3(-1, 0, 0), 1); other.setPos(demon.position().add(-6, 0, 0)); level.addFreshEntity(other);
        XalthurionRules.dissolve(demon, level);
        helper.assertTrue(demon.isRemoved() && his.isRemoved() && !other.isRemoved(), "What the demon left vanishes with it, and nothing else does");
        boss.discard(); other.discard(); helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "xalthurion_star")
    public static void puttingOutTheFivePointsStopsTheDemon(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 20)); var pig = pig(helper, new BlockPos(32, 2, 56), 2000); boss.setTarget(pig);
        boss.begin(XalthurionEntity.PENTAGON, 1500);
        helper.runAfterDelay(XalthurionEntity.PENTAGON_STAR + 6, () -> {
            var points = helper.getLevel().getEntitiesOfClass(XalWorkEntity.class, boss.getBoundingBox().inflate(30), w -> w.kind() == XalWorkEntity.POINT);
            helper.assertTrue(points.size() == 5, "A star has five points, got " + points.size());
            for (int i = 0; i < 5; i++) helper.assertTrue(points.get(i).hurt(boss.damageSources().mobAttack(pig), 1) && (i == 4 || boss.cast() == XalthurionEntity.PENTAGON), "Any blow puts a point out");
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(boss.cast() == XalthurionEntity.STUNNED && XalthurionRules.servant(boss, helper.getLevel()) == null, "With all five out nobody comes, and he reels");
                helper.assertTrue(helper.getLevel().getEntitiesOfClass(XalWorkEntity.class, boss.getBoundingBox().inflate(30)).isEmpty(), "The star is gone");
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "xalthurion_dissect")
    public static void dissectCutsOnceWithEachArm(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 10));
        var pig = pig(helper, new BlockPos(32, 7, 30), 5000); pig.setNoGravity(true);   // 20 blocks away, past the reach of Scathrax's cuts
        boss.setTarget(pig); boss.begin(XalthurionEntity.DISSECT, 220);
        for (int i = 0; i < 4; i++) {
            int cuts = i + 1;
            helper.runAfterDelay(XalthurionEntity.CUT_AT[i] - 1, () -> helper.assertTrue(5000 - pig.getHealth() < 180 * cuts, "No cut lands before its arm swings"));
            helper.runAfterDelay(XalthurionEntity.CUT_AT[i] + 2, () -> helper.assertTrue(5000 - pig.getHealth() >= 180 * cuts, "Cut " + cuts + " deals 180, up to 24 blocks away; lost " + (5000 - pig.getHealth())));
        }
        helper.runAfterDelay(50, () -> { boss.discard(); pig.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "xalthurion_leap")
    public static void temporalLeapLeavesAnEchoHeCanGoBackTo(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(10, 2, 32));
        var pig = pig(helper, new BlockPos(50, 2, 32), 100);
        Vec3 from = boss.position(); double start = from.distanceTo(pig.position());
        helper.assertTrue(boss.startLeap(helper.getLevel(), pig), "He finds a spot beside his prey");
        helper.runAfterDelay(XalthurionEntity.LEAP_CAST + 2, () -> {
            double now = boss.position().distanceTo(pig.position());
            helper.assertTrue(now < 10 && now < start - 20 && !boss.isLeaping() && !boss.isNoGravity(), "Almost a teleport: he lands right beside it, distance " + now);
            var echoes = helper.getLevel().getEntitiesOfClass(XalWorkEntity.class, new AABB(from, from).inflate(4), w -> w.kind() == XalWorkEntity.ECHO);
            helper.assertTrue(echoes.size() == 1, "A golden outline stays where he stood");
            boss.begin(XalthurionEntity.REWIND, 0);
            helper.runAfterDelay(24, () -> {
                helper.assertTrue(boss.position().distanceTo(from) < 1 && echoes.get(0).isRemoved() && boss.cast() == 0, "Time runs back: he is where the outline was");
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }

    // --- Blows ---
    private static void blow(GameTestHelper helper, int kind, double ahead, double side) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 32));
        Vec3 at = boss.local(side, 0, ahead), beyond = boss.local(side, 0, ahead > 0 ? 14 : -15);
        var pig = pig(helper, new BlockPos(5, 2, 5), 5000); pig.setPos(at.x, at.y, at.z); var far = pig(helper, new BlockPos(8, 2, 5), 5000); far.setPos(beyond.x, beyond.y, beyond.z);
        boss.startAttack(kind); int hit = XalthurionEntity.ATTACK_HIT[kind];
        helper.runAfterDelay(hit - 2, () -> helper.assertTrue(pig.getHealth() == 5000, "Nothing hurts before the blow lands"));
        helper.runAfterDelay(hit + 8, () -> {
            float lost = 5000 - pig.getHealth();
            helper.assertTrue(lost >= 150 && lost <= 330 && far.getHealth() == 5000, "Blow " + kind + " strikes once where it lands and nowhere else; lost " + lost);
        });
        helper.runAfterDelay(50, () -> { helper.assertTrue(boss.attack() == 0, "And it is over"); boss.discard(); pig.discard(); far.discard(); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "xalthurion_hammer") public static void theUpperFistsHammerAhead(GameTestHelper helper) { blow(helper, XalthurionEntity.HAMMER, 6.5, 0); }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "xalthurion_hook") public static void theLowerHandsHookFromTheSides(GameTestHelper helper) { blow(helper, XalthurionEntity.HOOK, 4.6, 1.5); }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "xalthurion_stomp") public static void hisForepawsStomp(GameTestHelper helper) { blow(helper, XalthurionEntity.STOMP, 4, 2); }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "xalthurion_kick") public static void hisHindpawsKickBack(GameTestHelper helper) { blow(helper, XalthurionEntity.KICK, -6.5, 0); }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "xalthurion_tail") public static void hisTailSweepsBehind(GameTestHelper helper) { blow(helper, XalthurionEntity.TAIL, -7, 1); }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "xalthurion_turn")
    public static void heTurnsHisWholeBodyLittleByLittle(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 32)); var pig = pig(helper, new BlockPos(30, 2, 12), 5000);   // right behind him
        boss.setTarget(pig); boss.begin(XalthurionEntity.CONTROL, 0);
        float[] last = {boss.yBodyRot, 0};
        helper.onEachTick(() -> { float step = Math.abs(net.minecraft.util.Mth.degreesDifference(last[0], boss.yBodyRot)); last[0] = boss.yBodyRot; last[1] = Math.max(last[1], step); });
        helper.runAfterDelay(34, () -> {
            helper.assertTrue(last[1] > 1 && last[1] <= 7.01F, "Never more than seven degrees a tick, got " + last[1]);
            helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(boss.yBodyRot)) > 120, "But he comes round, at " + boss.yBodyRot);
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    // --- Six Eyes ---
    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "xalthurion_eyes")
    public static void eachEyePutOutIsABeamLessAndAllSixLeaveHimBlind(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 32)); var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(50, 2, 50));
        helper.runAfterDelay(2, () -> {
            for (int i = 0; i < 6; i++) {
                helper.assertTrue(boss.open(i) && boss.cast() == 0, "Eye " + i + " is still open");
                boss.invulnerableTime = 0;
                helper.assertTrue(boss.getParts()[12 + i].isPickable() && boss.getParts()[12 + i].hurt(boss.damageSources().mobAttack(zombie), 30) && !boss.open(i) && boss.openEyes() == 5 - i, "Struck, eye " + i + " shuts");
                helper.assertTrue(!boss.getParts()[12 + i].isPickable(), "A shut eye is no target");
            }
            helper.assertTrue(boss.cast() == XalthurionEntity.STUNNED, "Blind, he reels");
        });
        helper.runAfterDelay(XalthurionEntity.BLIND_TICKS + 8, () -> {
            helper.assertTrue(boss.openEyes() == 6 && boss.cast() == 0, "Then all six open again");
            boss.discard(); zombie.discard(); helper.succeed();
        });
    }

    // --- Four Hands ---
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "xalthurion_palms")
    public static void theFourRaysSweepRoundButTheGapIsSafe(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 32));
        var still = pig(helper, new BlockPos(32, 2, 42), 20000); var gap = pig(helper, new BlockPos(32, 2, 24), 20000); gap.setNoGravity(true); var far = pig(helper, new BlockPos(2, 2, 2), 20000);
        boss.begin(XalthurionEntity.PALMS, 500);
        helper.onEachTick(() -> { if (gap.isAlive()) { Vec3 at = boss.position().add(BodyPart.offset(boss.yBodyRot, 0, 0, -9)); gap.setPos(at.x, at.y, at.z); } });
        helper.runAfterDelay(XalthurionEntity.PALMS_END + 6, () -> {
            float lost = 20000 - still.getHealth();
            helper.assertTrue(lost >= 70 && lost <= 70 * 8, "A ray passes over whoever stands still; lost " + lost);
            helper.assertTrue(gap.getHealth() == 20000, "Whoever walks with the gap is never touched; lost " + (20000 - gap.getHealth()));
            helper.assertTrue(far.getHealth() == 20000, "And they only run 24 blocks");
            boss.discard(); still.discard(); gap.discard(); far.discard(); helper.succeed();
        });
    }

    // --- Weight of the Mind ---
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "xalthurion_weight")
    public static void theWeightCrushesPinsAndSinksTheGround(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) for (int y = 1; y < 6; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        var boss = xal(helper, new BlockPos(32, 6, 16)); var pig = pig(helper, new BlockPos(32, 6, 36), 5000); var out = pig(helper, new BlockPos(32, 6, 46), 5000);
        pig.setNoAi(false); pig.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0); boss.setTarget(pig); boss.begin(XalthurionEntity.WEIGHT, 420);
        helper.runAfterDelay(XalthurionEntity.WEIGHT_AT + 40, () -> helper.assertTrue(pig.hasEffect(UCDM.CRUSHED), "Under it nobody walks as fast"));
        helper.runAfterDelay(96, () -> {
            float lost = 5000 - pig.getHealth();
            helper.assertTrue(lost >= 40 * 4 && lost <= 40 * 8 && out.getHealth() == 5000, "Crushed for as long as it lasts, only inside; lost " + lost);
            helper.assertTrue(helper.getBlockState(new BlockPos(32, 5, 36)).isAir() && helper.getBlockState(new BlockPos(32, 4, 36)).isAir() && !helper.getBlockState(new BlockPos(32, 1, 36)).isAir(), "The ground has sunk under it");
            var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL); double jump = player.getAttributeValue(Attributes.JUMP_STRENGTH);
            player.addEffect(new MobEffectInstance(UCDM.CRUSHED, 40)); helper.assertTrue(jump > 0 && player.getAttributeValue(Attributes.JUMP_STRENGTH) == 0, "Nobody jumps under it");
            boss.discard(); pig.discard(); out.discard(); helper.succeed();
        });
    }

    // --- Mind Control and terror ---
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "xalthurion_control")
    public static void aBlowOnTheHornCutsTheThread(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 20)); var pig = pig(helper, new BlockPos(32, 2, 40), 5000); boss.setTarget(pig); boss.begin(XalthurionEntity.CONTROL, 0);
        helper.runAfterDelay(XalthurionEntity.CONTROL_AT + 4, () -> {
            helper.assertTrue(boss.puppet() == pig && pig.hasEffect(UCDM.MIND_CONTROL), "The thread holds its mind");
            helper.assertTrue(boss.getParts()[10].hurt(boss.damageSources().mobAttack(pig), 20), "The horn can be struck");
            helper.assertTrue(boss.puppet() == null && !pig.hasEffect(UCDM.MIND_CONTROL), "Struck, it lets go");
            boss.discard(); pig.discard(); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "xalthurion_terror")
    public static void hisLaughWeakensBlowsUntilOneLandsOnHim(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 20)); var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(32, 2, 40)); var pig = pig(helper, new BlockPos(40, 2, 40), 5000);
        boss.laugh(helper.getLevel());
        helper.assertTrue(zombie.hasEffect(UCDM.TERROR) && pig.hasEffect(UCDM.TERROR), "Whoever hears it is afraid");
        pig.hurt(boss.damageSources().mobAttack(zombie), 100);
        helper.assertTrue(Math.abs(5000 - pig.getHealth() - 65) < 0.5, "Their blows land a third weaker; lost " + (5000 - pig.getHealth()));
        helper.assertTrue(boss.hurt(boss.damageSources().mobAttack(zombie), 100) && !zombie.hasEffect(UCDM.TERROR) && !pig.hasEffect(UCDM.TERROR), "One blow on him, and everyone takes heart");
        boss.discard(); zombie.discard(); pig.discard(); helper.succeed();
    }

    // --- Telekinesis: the rest of what it holds ---
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "xalthurion_mind")
    public static void hisMindTearsUpRocksAndTurnsArrowsBack(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) for (int y = 1; y < 4; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        var boss = xal(helper, new BlockPos(32, 4, 20)); var pig = pig(helper, new BlockPos(32, 4, 40), 5000); boss.setTarget(pig); boss.begin(XalthurionEntity.TELEKINESIS, 300);
        var level = helper.getLevel(); var arrow = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, level);
        helper.runAfterDelay(XalthurionEntity.TELE_GRAB + 3, () -> {
            arrow.setOwner(pig); arrow.setPos(boss.position().add(0, 6, 11)); arrow.shoot(0, 0, -1, 1.2F, 0); level.addFreshEntity(arrow);
            helper.assertTrue(level.getEntitiesOfClass(XalWorkEntity.class, boss.getBoundingBox().inflate(20), w -> w.kind() == XalWorkEntity.ROCK).size() == 2, "Two lumps of ground hang in the air");
        });
        helper.runAfterDelay(XalthurionEntity.TELE_THROW - 4, () -> helper.assertTrue(boss.caughtShots().contains(arrow) && arrow.getDeltaMovement().length() < 0.01, "The arrow hangs too"));
        helper.runAfterDelay(XalthurionEntity.TELE_THROW + 4, () -> helper.assertTrue(arrow.isRemoved() || arrow.getDeltaMovement().z > 0.5, "And flies back to whoever shot it"));
        helper.runAfterDelay(XalthurionEntity.TELE_THROW + 34, () -> {
            helper.assertTrue(level.getEntitiesOfClass(XalWorkEntity.class, boss.getBoundingBox().inflate(40)).isEmpty(), "The rocks have come down");
            var id = java.util.UUID.randomUUID(); boolean free = false;
            for (int i = 0; i < 4; i++) { free |= boss.struggle(id, true); free |= boss.struggle(id, true); free |= boss.struggle(id, false); }
            helper.assertTrue(!free && boss.struggle(id, true), "Crouching five times, and only then, breaks free");
            boss.discard(); pig.discard(); arrow.discard(); helper.succeed();
        });
    }

    // --- Human Avatar ---
    @GameTest(template = "leap_arena", timeoutTicks = 180, batch = "xalthurion_avatar")
    public static void theVillagerWithTheHornedShadowIsHim(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 20)); var pig = pig(helper, new BlockPos(32, 2, 40), 5000); boss.setTarget(pig); boss.begin(XalthurionEntity.AVATAR, 0);
        helper.runAfterDelay(26, () -> {
            var faces = java.util.List.copyOf(boss.avatars());
            helper.assertTrue(boss.cast() == XalthurionEntity.HIDDEN && faces.size() == XalthurionEntity.AVATARS && faces.stream().filter(XalAvatarEntity::isTrue).count() == 1, "Six villagers, and one is him");
            helper.assertTrue(!boss.hurt(boss.damageSources().mobAttack(pig), 50), "He himself is nowhere");
            var lie = faces.stream().filter(f -> !f.isTrue()).findFirst().get(); var truth = faces.stream().filter(XalAvatarEntity::isTrue).findFirst().get();
            lie.hurt(boss.damageSources().mobAttack(pig), 5);
            helper.assertTrue(lie.isRemoved() && pig.hasEffect(MobEffects.DARKNESS) && boss.cast() == XalthurionEntity.HIDDEN, "A false one is only smoke");
            truth.hurt(boss.damageSources().mobAttack(pig), 5);
            helper.assertTrue(truth.isRemoved() && boss.cast() == XalthurionEntity.EMERGE && faces.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved), "Struck, he comes out and the others are gone");
            helper.runAfterDelay(34, () -> {
                helper.assertTrue(boss.cast() == XalthurionEntity.STUNNED && !boss.isNoGravity(), "Reeling");
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }

    // --- The seal and the Five Signs ---
    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "xalthurion_chains")
    public static void atHalfHealthTheChainsHoldHimThenHeBreaksFree(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 32)); var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(60, 2, 60)); zombie.setInvulnerable(true);
        float free = boss.getHealth(); boss.hurt(boss.damageSources().mobAttack(zombie), 100); float normal = free - boss.getHealth(); double speed = boss.getAttributeValue(Attributes.MOVEMENT_SPEED);
        boss.setHealth(1200); boss.setNoAi(false);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(boss.cast() == XalthurionEntity.CHAINED && boss.chained(), "Below half, the chains of the elders hold him");
            boss.invulnerableTime = 0; float before = boss.getHealth(); boss.hurt(boss.damageSources().mobAttack(zombie), 100); float now = before - boss.getHealth();
            helper.assertTrue(now > normal * 1.4F, "Held, he takes half as much again: " + normal + " and " + now);
        });
        helper.runAfterDelay(XalthurionEntity.CHAINS_BREAK + 6, () -> {
            helper.assertTrue(!boss.chained() && boss.isUnbound() && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) > speed * 1.1, "He breaks them, and is faster");
            boss.discard(); zombie.discard(); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 290, batch = "xalthurion_signs")
    public static void theFiveSignsLetOutEachDemonsPower(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 26)); var pig = pig(helper, new BlockPos(32, 2, 46), 1000000); boss.setTarget(pig); boss.begin(XalthurionEntity.SIGNS, 0);
        var level = helper.getLevel(); java.util.Set<String> seen = new java.util.HashSet<>(); float[] burn = {0, 0};
        helper.onEachTick(() -> {
            AABB arena = pig.getBoundingBox().inflate(45);
            for (var tornado : level.getEntitiesOfClass(TerrorTornadoEntity.class, arena)) { seen.add("tornado"); tornado.discard(); }   // before it carries the prey away
            if (!level.getEntitiesOfClass(BloodSpikeEntity.class, arena).isEmpty()) seen.add("blood");
            for (var work : level.getEntitiesOfClass(XalWorkEntity.class, arena)) if (work.kind() >= XalWorkEntity.CLOUD) seen.add(work.kind() == XalWorkEntity.CLOUD ? "poison" : work.kind() == XalWorkEntity.ICE ? "ice" : "star");
            if (boss.castTicks() == XalthurionEntity.SIGNS_FIRST + XalthurionEntity.SIGNS_EVERY + 1) burn[0] = pig.getHealth();
            if (boss.castTicks() == XalthurionEntity.SIGNS_FIRST + XalthurionEntity.SIGNS_EVERY + 36) burn[1] = burn[0] - pig.getHealth();
        });
        helper.runAfterDelay(256, () -> {
            helper.assertTrue(seen.containsAll(java.util.Set.of("tornado", "blood", "poison", "ice", "star")), "Each point lets out its demon's power, saw " + seen);
            helper.assertTrue(burn[1] >= 40 * 5, "And the second burns with Penasyd's gold; lost " + burn[1]);
            helper.assertTrue(boss.cast() == 0 && level.getEntitiesOfClass(XalWorkEntity.class, boss.getBoundingBox().inflate(40), w -> w.kind() == XalWorkEntity.SIGIL).isEmpty(), "The pentagram fades");
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "xalthurion_death")
    public static void theChainsDragHimBackAsHeDies(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 32)); boss.kill();
        helper.runAfterDelay(XalthurionEntity.DEATH_SINKS, () -> helper.assertTrue(!boss.isRemoved() && boss.isDeadOrDying(), "He is still being dragged down"));
        helper.runAfterDelay(XalthurionEntity.DEATH_TICKS + 4, () -> { helper.assertTrue(boss.isRemoved(), "Then he is gone"); helper.killAllEntities(); helper.succeed(); });
    }
}
