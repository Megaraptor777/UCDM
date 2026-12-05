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

/** Aerocolossus, the Elemental Guardian of the Air: numbers, immunities, its six skills and its summoning. */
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
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 512 && boss.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 3,
                "Aerocolossus: 5000 health, 430 damage, 50 armor, 0.5 speed, full knockback resistance, 512 tracking, 3 reach");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ELEMENTAL_GUARDIANS, "An Elemental Guardian");
        helper.assertTrue(Math.abs(AerocolossusEntity.SCALE * 151.4F / 16 - 4 * 84F / 16) < 0.2F, "Its wingspan is four times a Flighter's");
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
        Vec3 from = new Vec3(c.x - 8, c.y - 3.2, c.z - 10), to = new Vec3(c.x - 8, c.y - 3.2, c.z + 10);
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
        boss.discard(); pig.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "aerocolossus_drill")
    public static void drillHitsEveryTick(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = colossus(helper, new BlockPos(32, 2, 32));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 35), 100000);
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

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "aerocolossus_summon")
    public static void flyingHighInTheStormCallsIt(GameTestHelper helper) {
        floor(helper);
        var player = ElectroniteGameTests.player(helper, new BlockPos(32, 2, 10));
        player.setYRot(0); player.setXRot(0);
        helper.assertTrue(!AerocolossusCall.trespassing(player), "Walking on the ground does not call it");
        helper.assertTrue(Config.number(Config.AEROCOLOSSUS_FLIGHT_SECONDS) == 30, "Half a minute of flight in the storm, by default");
        helper.assertTrue(AerocolossusCall.summon(player), "It comes");
        var bosses = helper.getLevel().getEntitiesOfClass(AerocolossusEntity.class, player.getBoundingBox().inflate(80));
        helper.assertTrue(bosses.size() == 1 && bosses.get(0).getTarget() == player && bosses.get(0).getY() > player.getY() + 6, "Out of the sky in front of the player, after them");
        helper.assertTrue(!AerocolossusCall.summon(player), "Only one at a time");
        bosses.forEach(AerocolossusEntity::discard); player.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "aerocolossus_ground")
    public static void landsWalksThroughWallsAndTakesOffAgain(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = colossus(helper, new BlockPos(32, 12, 8));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 58), 100000);
        double floorY = helper.absoluteVec(new Vec3(0, 2, 0)).y;
        for (int i = 0; i < 120 && !boss.grounded(); i++) boss.descend(level, pig);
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
            helper.assertTrue(!boss.grounded(), "Off the ground");
            boss.discard(); pig.discard(); helper.succeed();
        });
    }
}
