package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Aerocolossus, the Elemental Guardian of the Air: numbers, immunities, its blows, its twelve skills, its second phase and the kite that calls it. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class AerocolossusGameTests {
    private static AerocolossusEntity colossus(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.AEROCOLOSSUS.get(), pos); boss.setNoAi(true); boss.setYRot(0); boss.setYBodyRot(0); boss.setYHeadRot(0); return boss;
    }
    /** A sturdy pig that has provoked it (a Guardian otherwise only hunts players). */
    private static Pig provoker(GameTestHelper helper, AerocolossusEntity boss, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", pig.getUUID()); boss.setTarget(pig);
        return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "aerocolossus_attributes")
    public static void attributesFamilyAndImmunities(GameTestHelper helper) {
        floor(helper);
        var boss = colossus(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 5000 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 430 && boss.getArmorValue() == 50
                && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.5) < 1e-6 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 3,
                "Aerocolossus: 5000 health, 430 damage, 50 armor, 0.5 speed, full knockback resistance, 128 tracking, 3 reach");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ELEMENTAL_GUARDIANS, "An Elemental Guardian");
        helper.assertTrue(Math.abs(AerocolossusEntity.HALF_SPAN * 2 - 4 * 84F / 16) < 0.2F, "Its wingspan is four times a Flighter's");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.explosion(null, null), 100)
                && !boss.hurt(sources.inFire(), 100) && !boss.hurt(sources.lava(), 100) && boss.fireImmune()
                && !boss.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100)), "Immune to falls, cacti, explosions, fire and potions");
        var tornado = UCDM.AEROCOLOSSUS_TORNADO.get().create(helper.getLevel());
        tornado.setupCyclone(boss, null, new Vec3(0, 0, 1), 200);
        tornado.moveTo(boss.getX(), boss.getY(), boss.getZ()); helper.getLevel().addFreshEntity(tornado);
        helper.assertTrue(!boss.hurt(sources.thrown(tornado, boss), 200) && !boss.hurt(sources.mobAttack(boss), 40) && !boss.hurt(sources.fallingBlock(boss), 50)
                && !boss.hurt(sources.inWall(), 10), "Its own tornadoes, the blocks they throw and its own blows never hurt it");
        helper.assertTrue(Config.AEROCOLOSSUS.regeneration() == Config.GAIA.regeneration(), "It regenerates as fast as Gaia");
        helper.assertTrue(boss.isNoGravity(), "It flies: no gravity while alive");
        boss.setHealth(1000);
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(boss.getHealth() >= 1019, "Continuous regeneration, 20 health per second, got " + boss.getHealth());
            tornado.discard(); boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "aerocolossus_beam")
    public static void eyeRayIgnoresInvulnerabilityAndBoresThroughAllButBedrock(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = colossus(helper, new BlockPos(32, 2, 6));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 30), 100000);
        Vec3 eye = boss.eye(), at = pig.getBoundingBox().getCenter();
        boss.fireBeam(level, eye, at); boss.fireBeam(level, eye, at);
        float lost = 100000 - pig.getHealth();
        helper.assertTrue(lost >= 249, "125 a tick, twice in a row (ignoring invulnerability); lost " + lost);
        // a wall straight ahead of the eye: the ray disintegrates the stone, never the bedrock
        Vec3 ahead = eye.add(0, 0, 14);
        BlockPos centre = BlockPos.containing(ahead), bedrock = centre.east(2);
        for (int dx = -5; dx <= 5; dx++) for (int dy = -5; dy <= 5; dy++) level.setBlockAndUpdate(centre.offset(dx, dy, 0), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(bedrock, Blocks.BEDROCK.defaultBlockState());
        boss.fireBeam(level, eye, eye.add(0, 0, 40));
        helper.assertTrue(level.getBlockState(centre).isAir() && level.getBlockState(centre.west(2)).isAir(), "The wall is bored through, across the beam's width");
        helper.assertTrue(level.getBlockState(bedrock).is(Blocks.BEDROCK), "Bedrock holds");
        helper.assertTrue(AerocolossusEntity.BEAM_RADIUS > 2 && AerocolossusEntity.BEAM_RANGE >= 96, "Wider and longer than Lord Golem's Concentrated Ray");
        boss.discard(); pig.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "aerocolossus_wings")
    public static void steelWingsCutOncePerPass(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = colossus(helper, new BlockPos(32, 20, 6));
        Pig pig = provoker(helper, boss, new BlockPos(40, 2, 32), 100000);
        Vec3 c = pig.getBoundingBox().getCenter();
        // a pass running past the pig 8 blocks to its side: still under the 21-block span
        Vec3 from = new Vec3(c.x - 8, c.y - AerocolossusEntity.WING_HEIGHT, c.z - 10), to = new Vec3(c.x - 8, c.y - AerocolossusEntity.WING_HEIGHT, c.z + 10);
        helper.assertTrue(boss.slice(level, from, to) == 1 && Math.abs(100000 - pig.getHealth() - 300) < 0.5, "300 per pass under the wings; lost " + (100000 - pig.getHealth()));
        helper.assertTrue(boss.slice(level, from, to) == 0, "Only once per pass");
        boss.discard(); pig.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "aerocolossus_scream")
    public static void notOneMoreStepParalysesTheCone(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = colossus(helper, new BlockPos(32, 2, 6));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 30), 100000);
        helper.assertTrue(boss.scream(level, pig) == 1, "The scream reaches it");
        helper.assertTrue(Paralysis.paralyzed(pig) && pig.hasEffect(MobEffects.WEAKNESS) && pig.hasEffect(MobEffects.CONFUSION)
                && pig.getEffect(MobEffects.WEAKNESS).getDuration() == 200, "Paralysed for 10 seconds, with weakness and nausea");
        helper.assertTrue(pig.getDeltaMovement().z > 0.3, "Hurled away from it, " + pig.getDeltaMovement());
        // glass is no shelter: it shatters. Stone is.
        for (int x = 24; x <= 40; x++) for (int y = 2; y <= 14; y++) helper.setBlock(new BlockPos(x, y, 24), Blocks.GLASS);
        helper.assertTrue(boss.scream(level, pig) == 1 && helper.getBlockState(new BlockPos(32, 4, 24)).isAir(), "The scream shatters the glass and goes through");
        for (int x = 24; x <= 40; x++) for (int y = 2; y <= 14; y++) helper.setBlock(new BlockPos(x, y, 24), Blocks.STONE);
        helper.assertTrue(boss.scream(level, pig) == 0, "Behind a stone wall it is only a noise");
        boss.discard(); pig.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "aerocolossus_drill")
    public static void drillHitsEveryTick(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = colossus(helper, new BlockPos(32, 2, 32));
        Pig pig = provoker(helper, boss, new BlockPos(32, 4, 35), 100000);
        helper.assertTrue(boss.drillContact(level) == 1 && boss.drillContact(level) == 1, "It strikes on every tick of contact");
        float lost = 100000 - pig.getHealth();
        helper.assertTrue(Math.abs(lost - 80) < 0.5, "40 a tick, twice; lost " + lost);
        boss.discard(); pig.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "aerocolossus_tornadoes")
    public static void cyclonesThrowAndTheSoulTornadoFeedsOnDeaths(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = colossus(helper, new BlockPos(32, 20, 6));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 32), 100000);
        var cyclone = UCDM.AEROCOLOSSUS_TORNADO.get().create(level);
        cyclone.setupCyclone(boss, pig, new Vec3(0, 0, 1), Config.AEROCOLOSSUS.skill("cyclones"));
        cyclone.moveTo(pig.getX(), pig.getY(), pig.getZ()); level.addFreshEntity(cyclone);
        cyclone.lift(level, boss, false, cyclone.radius(), cyclone.height());
        helper.assertTrue(Math.abs(100000 - pig.getHealth() - 200) < 0.5 && pig.getDeltaMovement().y > 1, "A cyclone: 200 and up into the air");
        cyclone.lift(level, boss, false, cyclone.radius(), cyclone.height());
        helper.assertTrue(Math.abs(100000 - pig.getHealth() - 200) < 0.5, "Only once per cyclone");
        var soul = UCDM.AEROCOLOSSUS_TORNADO.get().create(level);
        soul.setupSoul(boss, pig, Config.AEROCOLOSSUS.skill("soul_tornado"), Config.AEROCOLOSSUS.skill("soul_heal_percent") / 100F);
        soul.moveTo(pig.getX(), pig.getY(), pig.getZ()); level.addFreshEntity(soul);
        float start = soul.radius();
        boss.setHealth(1000);
        float dealt = soul.soulStrike(boss, pig, boss);
        helper.assertTrue(Math.abs(dealt - 500) < 0.5 && Math.abs(boss.getHealth() - 1200) < 0.5, "500 a second inside, 40% of it heals it; healed to " + boss.getHealth());
        Pig victim = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(34, 2, 32));
        soul.soulStrike(boss, victim, boss);
        helper.assertTrue(soul.kills() == 1, "Every death feeds it");
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(soul.radius() > start, "And it grows: " + start + " -> " + soul.radius());
            cyclone.discard(); soul.discard(); boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "aerocolossus_ground")
    public static void landsWalksThroughWallsAndTakesOffAgain(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = colossus(helper, new BlockPos(32, 12, 8));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 58), 100000);
        double floorY = helper.absoluteVec(new Vec3(0, 2, 0)).y;
        for (int i = 0; i < 200 && !boss.grounded(); i++) { if (boss.cast() == 0) boss.approachGround(level, pig); else boss.landForTest(level, pig); }
        helper.assertTrue(boss.grounded() && Math.abs(boss.getY() - floorY) < 0.01, "It comes down out of the sky onto the ground, at " + boss.getY());
        helper.assertTrue(boss.getZ() > helper.absoluteVec(new Vec3(0, 0, 8.5)).z, "Gliding toward its prey as it lands");
        // a stone wall across its path: it walks on and smashes through it
        for (int x = 20; x <= 44; x++) for (int y = 2; y <= 6; y++) helper.setBlock(new BlockPos(x, y, 36), Blocks.STONE);
        double start = boss.getZ();
        for (int i = 0; i < 120; i++) boss.walkTo(level, pig);
        helper.assertTrue(boss.getZ() > helper.absoluteVec(new Vec3(0, 0, 40)).z && boss.getZ() - start > 12, "It walked through the wall: from " + start + " to " + boss.getZ());
        helper.assertTrue(boss.grounded() && Math.abs(boss.getY() - floorY) < 0.01, "On its feet the whole way, at " + boss.getY());
        helper.assertTrue(helper.getBlockState(new BlockPos(32, 4, 36)).isAir() && helper.getBlockState(new BlockPos(32, 2, 36)).is(Blocks.STONE),
                "The wall is smashed above the step it can climb, the bottom course left");
        // its prey goes up out of reach: back to the sky
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(boss.grounded() && !boss.shouldTakeOff(level, pig), "It stays down while its prey stays on the ground nearby");
            pig.teleportTo(pig.getX(), pig.getY() + 12, pig.getZ());
            helper.assertTrue(boss.shouldTakeOff(level, pig), "It takes off when its prey climbs out of reach");
            boss.takeOff();
            helper.runAfterDelay(AerocolossusEntity.LEAP + 2, () -> {
                helper.assertTrue(!boss.grounded() && boss.getY() > floorY + 0.5, "Off the ground, once its legs have pushed");
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }

    /** Runs {@code each} on every one of the next {@code ticks}, then {@code after}. */
    private static void every(GameTestHelper helper, int ticks, java.util.function.IntConsumer each, Runnable after) {
        for (int i = 1; i <= ticks; i++) { int at = i; helper.runAfterDelay(i, () -> each.accept(at)); }
        helper.runAfterDelay(ticks + 1, after);
    }
    private static float lost(Pig pig) { return 100000 - pig.getHealth(); }

    @GameTest(template = "leap_arena", timeoutTicks = 330, batch = "aerocolossus_blows")
    public static void everyBlowLandsWhenTheModelStrikes(GameTestHelper helper) {
        floor(helper);
        var boss = colossus(helper, new BlockPos(32, 2, 32)); boss.landNow();
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 37), 100000);
        blow(helper, boss, pig, AerocolossusEntity.BITE);
    }
    private static void blow(GameTestHelper helper, AerocolossusEntity boss, Pig pig, int kind) {
        if (kind > AerocolossusEntity.AIR_BUFFET) { boss.discard(); pig.discard(); helper.succeed(); return; }
        boolean flying = kind >= AerocolossusEntity.AIR_CLAWS; if (flying) boss.flyNow();
        Vec3 at = helper.absoluteVec(new Vec3(32.5, 2, 32.5)); boss.setPos(at.x, at.y, at.z); boss.setYRot(0); boss.setYBodyRot(0);
        pig.setPos(at.x + 0.5, at.y, at.z + 5); pig.setDeltaMovement(Vec3.ZERO); pig.resetFallDistance(); pig.setHealth(100000);
        boss.startAttack(kind); int hit = AerocolossusEntity.ATTACK_HIT[kind];
        helper.runAfterDelay(hit - 1, () -> helper.assertTrue(lost(pig) == 0, "Blow " + kind + ": nothing before the model strikes, but lost " + lost(pig)));
        helper.runAfterDelay(hit + 2, () -> {
            float wanted = kind == AerocolossusEntity.BUFFET || kind == AerocolossusEntity.AIR_BUFFET ? 215 : 430;
            helper.assertTrue(Math.abs(lost(pig) - wanted) < 0.5, "Blow " + kind + ": " + wanted + ", but lost " + lost(pig));
        });
        helper.runAfterDelay(30, () -> { helper.assertTrue(boss.attack() == 0, "Blow " + kind + " is over"); blow(helper, boss, pig, kind + 1); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "aerocolossus_eye")
    public static void anArrowInTheEyeBreaksOffTheRay(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = colossus(helper, new BlockPos(32, 2, 10)); boss.landNow();
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 40), 100000);
        boss.begin(AerocolossusEntity.EYE_BEAM, 100);
        helper.runAfterDelay(15, () -> {
            var arrow = EntityType.ARROW.create(level); Vec3 eye = boss.eye();
            arrow.setPos(eye.add(0, 0, 0.6)); arrow.setDeltaMovement(0, 0, -2);
            Vec3 foot = boss.position().add(0, 0.5, 0); var low = EntityType.ARROW.create(level); low.setPos(foot.add(0, 0, 3)); low.setDeltaMovement(0, 0, -2);
            helper.assertTrue(!boss.inTheEye(low) && boss.inTheEye(arrow), "Only a shot in the eye counts");
            boss.hurt(level.damageSources().arrow(low, pig), 60);
            helper.assertTrue(boss.cast() == AerocolossusEntity.EYE_BEAM, "An arrow in the leg changes nothing");
            boss.invulnerableTime = 0; boss.hurt(level.damageSources().arrow(arrow, pig), 60);
            helper.assertTrue(boss.cast() == AerocolossusEntity.STUNNED, "One in the eye stuns it");
        });
        helper.runAfterDelay(50, () -> { helper.assertTrue(lost(pig) == 0, "And the ray never came"); boss.discard(); pig.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 180, batch = "aerocolossus_burst")
    public static void drillVanishesUndergroundAndBurstsOutBeneath(GameTestHelper helper) {
        floor(helper);
        var boss = colossus(helper, new BlockPos(32, 14, 20));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 32), 100000);
        helper.runAfterDelay(4, () -> boss.begin(AerocolossusEntity.DRILL, 100));   // its prey must be standing on the ground
        boolean[] seen = new boolean[1]; float[] before = {-1};
        every(helper, 150, t -> {
            if (boss.buried() && !seen[0]) { seen[0] = true; before[0] = lost(pig); Vec3 at = helper.absoluteVec(new Vec3(44.5, 2, 44.5)); pig.setPos(at.x, at.y, at.z); }
            else if (!boss.buried() && seen[0] && before[0] >= 0 && boss.stage() == 3) {
                helper.assertTrue(Math.abs(lost(pig) - before[0] - 380) < 0.5, "380 when it bursts out under its prey; lost " + (lost(pig) - before[0])); before[0] = -2;
            }
        }, () -> {
            helper.assertTrue(before[0] == -2, "It went into the ground and came out beneath its prey, " + seen[0] + " " + before[0]);
            helper.assertTrue(helper.getBlockState(new BlockPos(44, 1, 44)).isAir() && boss.cast() == 0 && !boss.noPhysics, "Through a hole, and it is whole again");
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "aerocolossus_cyclones")
    public static void cyclonesMergeAndCatchFire(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = colossus(helper, new BlockPos(32, 20, 6)); var pair = new AerocolossusTornadoEntity[2];
        helper.setBlock(new BlockPos(32, 1, 32), Blocks.LAVA);
        for (int i = 0; i < 2; i++) {
            pair[i] = UCDM.AEROCOLOSSUS_TORNADO.get().create(level); pair[i].setupCyclone(boss, null, new Vec3(i == 0 ? 1 : -1, 0, 0), 200);
            Vec3 at = helper.absoluteVec(new Vec3(i == 0 ? 21 : 44, 2, 32.5)); pair[i].moveTo(at.x, at.y, at.z); level.addFreshEntity(pair[i]);
        }
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(pair[0].isRemoved() != pair[1].isRemoved(), "Two cyclones that meet become one");
            var one = pair[0].isRemoved() ? pair[1] : pair[0];
            helper.assertTrue(one.radius() > AerocolossusTornadoEntity.CYCLONE_RADIUS * 1.3 && one.burning(), "A bigger one, on fire from the lava it crossed: " + one.radius() + " " + one.burning());
            one.discard(); boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "aerocolossus_soul")
    public static void woundingItWeakensTheSoulTornado(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = colossus(helper, new BlockPos(32, 20, 6));
        Pig pig = provoker(helper, boss, new BlockPos(50, 2, 50), 100000);
        var soul = UCDM.AEROCOLOSSUS_TORNADO.get().create(level); soul.setupSoul(boss, null, 500, 0.4F);
        Vec3 at = helper.absoluteVec(new Vec3(12, 2, 40)); soul.moveTo(at.x, at.y, at.z); level.addFreshEntity(soul); boss.soul = soul;
        soul.wounded(boss.getMaxHealth() * 0.04F);
        helper.assertTrue(soul.strength(0) == 1, "4% of its health is not enough");
        soul.wounded(boss.getMaxHealth() * 0.02F);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(soul.strength(0) < 1, "A young tornado goes out once 5% of its health is taken from it");
            soul.discard(); boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 190, batch = "aerocolossus_snatch")
    public static void snatchClimbsAndEnoughDamageBreaksIt(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = colossus(helper, new BlockPos(32, 14, 12));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 32), 100000);
        double floorY = pig.getY(), top[] = {0};
        boss.begin(AerocolossusEntity.SNATCH, 100);
        every(helper, 110, t -> { if (boss.held() == pig) top[0] = Math.max(top[0], pig.getY()); }, () -> {
            helper.assertTrue(top[0] - floorY > 25, "It climbed with its prey: " + (top[0] - floorY));
            helper.assertTrue(boss.held() == null && lost(pig) >= 300, "And flung it down; lost " + lost(pig));
            // once more: this time it is hurt while it climbs
            boss.setPos(pig.position().add(0, 0, -4)); boss.flyNow(); boss.begin(AerocolossusEntity.SNATCH, 100); boss.grab(pig);
            helper.runAfterDelay(6, () -> {
                helper.assertTrue(boss.held() == pig, "Held"); float before = boss.getHealth();
                for (int i = 0; i < 40 && before - boss.getHealth() < boss.getMaxHealth() * AerocolossusEntity.SNATCH_ESCAPE; i++) { boss.invulnerableTime = 0; boss.hurt(level.damageSources().mobAttack(pig), 100); }
                helper.runAfterDelay(2, () -> { helper.assertTrue(boss.held() == null, "Wounded enough, it lets go"); boss.discard(); pig.discard(); helper.succeed(); });
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "aerocolossus_hurricane")
    public static void onlyTheEyeOfTheHurricaneIsCalm(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = colossus(helper, new BlockPos(32, 30, 32));
        Pig calm = provoker(helper, boss, new BlockPos(32, 2, 32), 100000), torn = provoker(helper, boss, new BlockPos(44, 2, 32), 100000);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", calm.getUUID());   // it only hurts whoever provoked it: first one, then the other
        var hurricane = UCDM.AEROCOLOSSUS_TORNADO.get().create(level); hurricane.setupHurricane(boss, Config.AEROCOLOSSUS.skill("hurricane"));
        hurricane.moveTo(calm.getX(), calm.getY(), calm.getZ()); level.addFreshEntity(hurricane);
        every(helper, 75, t -> { calm.setPos(hurricane.position()); if (t == 45) boss.getPersistentData().putUUID("UcdmRevealedAggressor", torn.getUUID()); }, () -> {
            helper.assertTrue(lost(calm) == 0, "Whoever goes with the eye is safe; lost " + lost(calm));
            helper.assertTrue(lost(torn) >= 140, "Whoever stays out of it is torn; lost " + lost(torn));
            hurricane.discard(); boss.discard(); calm.discard(); torn.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "aerocolossus_blades")
    public static void windBladesAreJumpedOrSidestepped(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = colossus(helper, new BlockPos(32, 2, 10)); boss.landNow();
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 34), 100000); pig.setNoGravity(true); Vec3 at = pig.position();
        for (int y = 2; y < 6; y++) helper.setBlock(new BlockPos(32, y, 26), Blocks.STONE);
        boss.loose(level, pig, false); pig.setPos(at.add(0, 1.2, 0));
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(lost(pig) == 0, "The flat one is jumped; lost " + lost(pig)); pig.setPos(at);
            helper.assertTrue(helper.getBlockState(new BlockPos(32, 2, 26)).isAir(), "It cut the pillar in its way");
            boss.loose(level, pig, true); pig.setPos(at.add(1.6, 0, 0));
        });
        helper.runAfterDelay(50, () -> { helper.assertTrue(lost(pig) == 0, "The upright one is sidestepped; lost " + lost(pig)); pig.setPos(at); boss.loose(level, pig, true); });
        helper.runAfterDelay(75, () -> { helper.assertTrue(Math.abs(lost(pig) - 220) < 0.5, "Standing still costs 220; lost " + lost(pig)); boss.discard(); pig.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "aerocolossus_feathers")
    public static void feathersCutAgainOnTheirWayBack(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = colossus(helper, new BlockPos(32, 2, 10)); boss.landNow();
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 36), 100000); pig.setNoGravity(true); Vec3 at = pig.position();
        var feather = UCDM.GOLDEN_FEATHER.get().create(level); feather.shoot(boss, boss.on("pena"), at.add(0, 0, 0), 90); level.addFreshEntity(feather); pig.setPos(at.add(8, 0, 0));
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(feather.state() == GoldenFeatherEntity.STUCK && lost(pig) == 0, "It stays stuck in the ground: " + feather.state());
            Vec3 between = feather.position().lerp(boss.on("cauda"), 0.4); pig.setPos(between.x, between.y - 0.4, between.z); feather.stir(); feather.recall();
        });
        helper.runAfterDelay(55, () -> {
            helper.assertTrue(Math.abs(lost(pig) - 90) < 0.5, "Called back, it cuts whoever stands between; lost " + lost(pig));
            helper.assertTrue(feather.isRemoved(), "And it is back in the tail"); pig.setPos(at); boss.begin(AerocolossusEntity.FEATHERS, 100); });
        helper.runAfterDelay(100, () -> { helper.assertTrue(lost(pig) >= 180, "The whole rain; lost " + lost(pig)); boss.discard(); pig.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "aerocolossus_downburst")
    public static void theDownburstCrushesOnlyItsCircle(GameTestHelper helper) {
        floor(helper);
        var boss = colossus(helper, new BlockPos(32, 2, 10)); boss.landNow();
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 34), 100000); Pig out = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(42, 2, 34));
        var flyer = ElectroniteGameTests.player(helper, new BlockPos(33, 24, 34)); flyer.setNoGravity(true); int wait = 62;   // a player who has just joined cannot be hurt
        helper.runAfterDelay(wait, () -> boss.begin(AerocolossusEntity.DOWNBURST, 100));
        helper.runAfterDelay(wait + AerocolossusEntity.DOWNBURST_STRIKE - 3, () -> { helper.assertTrue(lost(pig) == 0, "The circle warns first"); flyer.startFallFlying(); });
        helper.runAfterDelay(wait + AerocolossusEntity.DOWNBURST_STRIKE + 5, () -> {
            helper.assertTrue(Math.abs(lost(pig) - 350) < 0.5, "350 in the circle; lost " + lost(pig));
            helper.assertTrue(out.getHealth() == out.getMaxHealth(), "Nothing outside it");
            helper.assertTrue(flyer.getHealth() < flyer.getMaxHealth() && !flyer.isFallFlying(), "And a flyer above it is knocked out of the sky");
            boss.discard(); pig.discard(); out.discard(); flyer.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "aerocolossus_vacuum")
    public static void theVacuumPullsAndAWallShelters(GameTestHelper helper) {
        floor(helper);
        var boss = colossus(helper, new BlockPos(32, 2, 20)); boss.landNow();
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 38), 100000); pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0); Vec3 at = pig.position();
        double start = pig.distanceTo(boss); boss.begin(AerocolossusEntity.VACUUM, 100);
        helper.runAfterDelay(AerocolossusEntity.VACUUM_BOOM - 6, () -> {
            helper.assertTrue(pig.distanceTo(boss) < start - 3, "Drawn in: " + start + " -> " + pig.distanceTo(boss)); helper.assertTrue(pig.getAirSupply() < 60, "Out of breath: " + pig.getAirSupply()); });
        helper.runAfterDelay(AerocolossusEntity.VACUUM_CAST + 4, () -> {
            helper.assertTrue(lost(pig) > 150, "And all of it back at once; lost " + lost(pig));
            // the same again, with a wall of stone in between
            for (int x = 28; x <= 36; x++) for (int y = 2; y <= 8; y++) helper.setBlock(new BlockPos(x, y, 35), Blocks.STONE);
            pig.setPos(at); pig.setDeltaMovement(Vec3.ZERO); pig.resetFallDistance(); pig.setHealth(100000); pig.setAirSupply(pig.getMaxAirSupply()); boss.begin(AerocolossusEntity.VACUUM, 100);
        });
        helper.runAfterDelay(2 * AerocolossusEntity.VACUUM_CAST + 10, () -> {
            helper.assertTrue(lost(pig) == 0, "Behind a wall, nothing; lost " + lost(pig)); boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 320, batch = "aerocolossus_hunt")
    public static void itWheelsStoopsStrikesAndLeavesThenTheStormClosesIn(GameTestHelper helper) {
        floor(helper);
        var boss = colossus(helper, new BlockPos(32, 20, 20)); boss.setNoAi(false);
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 32), 100000); Vec3 at = pig.position();
        double[] far = {0}; int[] blows = {0}; boolean[] roared = {false};
        every(helper, 300, t -> {   // a blow or a landing begun before tick 200 ends first
            pig.setPos(at); pig.setDeltaMovement(Vec3.ZERO); boss.holdSkills(t < 200); far[0] = Math.max(far[0], boss.distanceTo(pig)); if (boss.attack() != 0) blows[0]++;
            if (t == 200) { boss.flyNow(); boss.setHealth(2000); } if (boss.cast() == AerocolossusEntity.STORM) roared[0] = true;
        }, () -> {
            helper.assertTrue(blows[0] > 0 && lost(pig) >= 215, "It stooped and struck; lost " + lost(pig));
            helper.assertTrue(far[0] > 12, "And it does not stay over its prey: as far as " + far[0]);
            helper.assertTrue(roared[0] && boss.storming(), "Below half its health, the storm closes in");
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "aerocolossus_summon")
    public static void theKiteCallsIt(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var player = ElectroniteGameTests.player(helper, new BlockPos(32, 2, 20));
        helper.assertTrue(level.getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ucdm", "storm_kite")).isPresent(), "The kite can be crafted");
        helper.assertTrue(Config.number(Config.AEROCOLOSSUS_KITE_HEIGHT) == 110 && "height".equals(KiteEntity.missing(player)), "Down here the sky does not answer: " + KiteEntity.missing(player));
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND; player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(UCDM.STORM_KITE.get()));
        player.getMainHandItem().use(level, player, hand); KiteEntity kite = KiteEntity.of(player);
        helper.assertTrue(kite != null && kite.holder() == player, "Used, it goes up");
        player.getCooldowns().removeCooldown(UCDM.STORM_KITE.get()); player.getMainHandItem().use(level, player, hand);
        helper.assertTrue(kite.isRemoved() && KiteEntity.of(player) == null, "Used again, it is reeled in");
        KiteEntity up = KiteEntity.launch(player); up.strikeForTest(level);
        helper.runAfterDelay(KiteEntity.BITE_AT + 4, () -> {
            var bosses = level.getEntitiesOfClass(AerocolossusEntity.class, player.getBoundingBox().inflate(120));
            helper.assertTrue(bosses.size() == 1 && bosses.get(0).getTarget() == player && bosses.get(0).cast() == AerocolossusEntity.ARRIVAL, "Something comes out of the clouds");
            helper.assertTrue(player.getMainHandItem().isEmpty(), "The kite is lost to it"); bosses.get(0).setNoAi(true);
            helper.runAfterDelay(AerocolossusEntity.ARRIVAL_BITE + 2, () -> {
                helper.assertTrue(up.isRemoved(), "And its jaws close on the kite"); bosses.forEach(AerocolossusEntity::discard); player.discard(); helper.succeed();
            });
        });
    }
}
