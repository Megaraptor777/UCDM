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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Pyrotitan, the Elemental Guardian of Fire: numbers, fires, passives, skills, drop and summoning. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class PyrotitanGameTests {
    private static PyrotitanEntity titan(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.PYROTITAN.get(), pos); boss.setNoAi(true); boss.setYRot(0); boss.setYBodyRot(0); boss.setYHeadRot(0); return boss;
    }
    /** A sturdy pig that has provoked him (Pyrotitan, a Guardian, otherwise only hunts players). */
    private static Pig provoker(GameTestHelper helper, PyrotitanEntity boss, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", pig.getUUID()); boss.setTarget(pig);
        return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "pyrotitan_attributes")
    public static void attributesFamilySizeAndImmunities(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 6500 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 550 && boss.getArmorValue() == 60
                && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.45) < 1e-6 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 512 && boss.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 3,
                "Pyrotitan: 6500 health, 550 damage, 60 armor, 0.45 speed, full knockback resistance, 512 tracking, 3 reach");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ELEMENTAL_GUARDIANS && boss.getBbHeight() > UCDM.GAIA.get().getHeight(),
                "An Elemental Guardian, a little taller than Mater Natura Gaia");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.explosion(null, null), 100)
                && !boss.hurt(sources.inFire(), 100) && !boss.hurt(sources.lava(), 100) && boss.fireImmune()
                && !boss.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100)), "Immune to falls, cacti, explosions, fire and potions");
        helper.assertTrue(Config.PYROTITAN.regeneration() == Config.GAIA.regeneration(), "He regenerates as fast as Gaia");
        boss.setHealth(1000);
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(boss.getHealth() >= 1019, "Continuous regeneration, 20 health per second, got " + boss.getHealth());
            boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "pyrotitan_fires")
    public static void hotterFiresAsHeWeakensAndAgainstStrongFoes(GameTestHelper helper) {
        float[] mult = PyrotitanEntity.MULTIPLIER;
        helper.assertTrue(mult[0] == 1 && Math.abs(mult[1] - 1.4F) < 1e-6 && Math.abs(mult[2] - 2.2F) < 1e-6 && Math.abs(mult[3] - 3.5F) < 1e-6,
                "Blue +40%, green +120%, black +250%");
        int highest = 0;
        for (float roll = 0; roll < 1; roll += 0.005F) highest = Math.max(highest, PyrotitanEntity.pickFlame(0.9F, false, roll));
        helper.assertTrue(highest == PyrotitanEntity.BLUE, "Above 75% only the blue fire is unlocked");
        helper.assertTrue(PyrotitanEntity.pickFlame(0.9F, false, 0.99F) == PyrotitanEntity.COMMON && PyrotitanEntity.pickFlame(0.9F, false, 0.1F) == PyrotitanEntity.BLUE,
                "The common fire is the rule, the blue one the exception");
        highest = 0;
        for (float roll = 0; roll < 1; roll += 0.005F) highest = Math.max(highest, PyrotitanEntity.pickFlame(0.6F, false, roll));
        helper.assertTrue(highest == PyrotitanEntity.GREEN, "Below 75% the green fire too, but not yet the black");
        helper.assertTrue(PyrotitanEntity.pickFlame(0.2F, false, 0.01F) == PyrotitanEntity.BLACK, "Below 25% even the black fire");
        helper.assertTrue(PyrotitanEntity.pickFlame(0.9F, true, 0.05F) == PyrotitanEntity.GREEN, "Against a strong foe he reaches one fire further, twice as often");
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 32));
        Pig weak = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(10, 2, 10));
        Pig strong = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(12, 2, 10)); strong.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);
        helper.assertTrue(!PyrotitanEntity.strongFoe(weak) && PyrotitanEntity.strongFoe(strong) && PyrotitanEntity.strongFoe(boss), "Strong: 300 health or more, or a boss");
        boss.setHealth(boss.getMaxHealth() * 0.6F);
        helper.assertTrue(boss.phase() == 2 && boss.restingFlame() == PyrotitanEntity.BLUE && boss.veins() == 1, "At 60%: the air, blue skin, the first veins");
        boss.setHealth(boss.getMaxHealth() * 0.2F);
        helper.assertTrue(boss.phase() == 3 && boss.restingFlame() == PyrotitanEntity.BLACK && boss.veins() == 3, "At 20%: both, black skin, veins everywhere");
        boss.discard(); weak.discard(); strong.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "pyrotitan_heat")
    public static void heatAbsorptionAndTheThermalAura(GameTestHelper helper) {
        floor(helper);
        for (int x = 28; x <= 36; x++) for (int z = 28; z <= 36; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.MAGMA_BLOCK);
        var boss = titan(helper, new BlockPos(32, 2, 32));
        helper.setBlock(new BlockPos(32, 2, 40), Blocks.WATER); helper.setBlock(new BlockPos(33, 2, 40), Blocks.ICE);
        helper.setBlock(new BlockPos(34, 2, 40), Blocks.SNOW_BLOCK); helper.setBlock(new BlockPos(32, 2, 56), Blocks.WATER);
        Pig pig = provoker(helper, boss, new BlockPos(26, 2, 32), 1000);
        int changed = boss.thermalAura(helper.getLevel());
        helper.assertTrue(changed >= 3 && helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(32, 2, 40))).isAir()
                && helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(33, 2, 40))).isAir()
                && helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(34, 2, 40))).isAir(), "The water boils away, the ice and snow melt away");
        helper.assertBlockPresent(Blocks.WATER, new BlockPos(32, 2, 56));
        helper.assertTrue(1000 - pig.getHealth() >= 39.9F && pig.isOnFire(), "Whoever is near burns: 40 and set alight");
        boss.setHealth(1000);
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(boss.getHealth() >= 1000 + 6500 * 0.04F + 10, "Standing on magma heals 4% of his health; got " + boss.getHealth());
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "pyrotitan_piston")
    public static void pistonFistHurlsThroughWalls(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 6));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 12), 50000);
        for (int y = 2; y <= 4; y++) for (int x = 31; x <= 33; x++) helper.setBlock(new BlockPos(x, y, 20), Blocks.STONE);
        Vec3 start = pig.position();
        boss.begin(PyrotitanEntity.PISTON, 160);
        helper.runAfterDelay(PyrotitanEntity.PISTON_CHARGE + PyrotitanEntity.PISTON_FLIGHT + 5, () -> {
            float lost = 50000 - pig.getHealth();
            helper.assertTrue(lost >= 1100 + 80, "1100 from the fist and 80 more for each block it ploughed through; lost " + lost);
            helper.assertTrue(pig.position().distanceTo(start) >= 20, "Hurled far in a straight line, moved " + pig.position().distanceTo(start));
            helper.assertBlockNotPresent(Blocks.STONE, new BlockPos(32, 2, 20));
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    /** New players are shielded for their first 3 s in the world (spawn protection): the tests wait it out. */
    static final int SPAWN_SHIELD = 65;

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "pyrotitan_seismic")
    public static void seismicHammerSparesWhoeverIsInTheAir(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 32));
        var grounded = ElectroniteGameTests.player(helper, new BlockPos(32, 2, 48));
        var flying = ElectroniteGameTests.player(helper, new BlockPos(48, 6, 32)); flying.setNoGravity(true);
        helper.runAfterDelay(SPAWN_SHIELD, () -> {
            grounded.setOnGround(true); flying.setOnGround(false); flying.setDeltaMovement(Vec3.ZERO);
            for (double r = 0; r <= PyrotitanEntity.SEISMIC_RADIUS; r += 0.9) boss.wave(helper.getLevel(), boss.position(), r);
            helper.assertTrue(2000 - grounded.getHealth() >= 449, "On the ground: 450, lost " + (2000 - grounded.getHealth()));
            helper.assertTrue(flying.getHealth() == 2000, "In the air: nothing");
            boss.discard(); grounded.discard(); flying.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "pyrotitan_supernova")
    public static void supernovaSparesOnlyThoseBehindObsidian(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 32));
        var hidden = ElectroniteGameTests.player(helper, new BlockPos(32, 2, 52));
        var exposed = ElectroniteGameTests.player(helper, new BlockPos(12, 2, 32));
        for (int x = 26; x <= 38; x++) for (int y = 2; y <= 22; y++) helper.setBlock(new BlockPos(x, y, 48), Blocks.OBSIDIAN);
        helper.runAfterDelay(SPAWN_SHIELD, () -> {
            int hit = boss.supernova(helper.getLevel());
            helper.assertTrue(hit >= 1 && (!exposed.isAlive() || exposed.getHealth() <= 0), "3000 to everyone in the open");
            helper.assertTrue(hidden.isAlive() && hidden.getHealth() == 2000, "Nothing to whoever is behind obsidian");
            boss.discard(); hidden.discard(); exposed.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "pyrotitan_interrupt")
    public static void interruptedSupernovaExposesTheCore(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 32));
        boss.begin(PyrotitanEntity.SUPERNOVA, 1200);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(boss.countdown() == 8 && boss.isFlying(), "He rises and counts down 8 seconds");
            boss.hurt(helper.getLevel().damageSources().magic(), 700);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(boss.cast() == 0 && boss.exposed(), "650 damage interrupts it and leaves his core exposed");
                float before = boss.getHealth();
                boss.invulnerableTime = 0;
                boss.hurt(helper.getLevel().damageSources().magic(), 100);
                helper.assertTrue(before - boss.getHealth() >= 199, "Double damage while exposed, lost " + (before - boss.getHealth()));
                boss.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "pyrotitan_drag")
    public static void asphaltRideGrabsAndDrags(GameTestHelper helper) {
        floor(helper);
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        var boss = titan(helper, new BlockPos(32, 3, 10));
        Pig pig = provoker(helper, boss, new BlockPos(32, 3, 15), 100000);
        boss.begin(PyrotitanEntity.DRAG, 400);
        double floorTop = helper.absolutePos(new BlockPos(0, 3, 0)).getY();
        helper.runAfterDelay(24, () -> {
            helper.assertTrue(boss.grabbing(), "He grabbed it");
            helper.assertTrue(100000 - pig.getHealth() >= 2000, "500 every 2 ticks while held, lost " + (100000 - pig.getHealth()));
            onTheGroundAtTheFist(helper, boss, pig, floorTop);
            boss.discard(); pig.discard(); helper.succeed();
        });
    }
    /** The prey is pressed into the ground (never held in the air), right where one of his fists is. */
    private static void onTheGroundAtTheFist(GameTestHelper helper, PyrotitanEntity boss, Pig pig, double floorTop) {
        double ground = boss.dragsDown() ? boss.getY() : floorTop;   // down a pit, its floor is the surface
        double depth = ground - pig.getY();
        helper.assertTrue(depth >= 0 && depth <= 1.5, "Dragged pressed into the surface, not through the air: " + depth + " below it");
        double fist = Math.min(pig.position().subtract(boss.grip(true)).horizontalDistance(), pig.position().subtract(boss.grip(false)).horizontalDistance());
        helper.assertTrue(fist < 1.5, "Held at his fist, " + fist + " blocks from it");
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "pyrotitan_drag_air")
    public static void asphaltRideFromTheAirLandsFirst(GameTestHelper helper) {
        floor(helper);
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        var boss = titan(helper, new BlockPos(32, 14, 10));
        boss.setFlying(true);
        Pig pig = provoker(helper, boss, new BlockPos(32, 3, 16), 100000);
        boss.begin(PyrotitanEntity.DRAG, 400);
        double floorTop = helper.absolutePos(new BlockPos(0, 3, 0)).getY();
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(boss.grabbing() && !boss.isFlying(), "He grabbed it and came down to the ground with it");
            helper.assertTrue(boss.dragsDown() ? boss.getY() < floorTop + 0.5 : Math.abs(boss.getY() - floorTop) < 1.5, "His feet on the ground, at " + (boss.getY() - floorTop));
            onTheGroundAtTheFist(helper, boss, pig, floorTop);
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "pyrotitan_projectiles")
    public static void fireballAndBoulderInTheirFire(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 6));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 40), 100000);
        var level = helper.getLevel();
        var ball = UCDM.PYROTITAN_PROJECTILE.get().create(level);
        ball.setup(boss, PyrotitanProjectileEntity.FIREBALL, PyrotitanEntity.BLUE, Vec3.ZERO, false);
        ball.moveTo(pig.getX(), pig.getY() + 3, pig.getZ()); level.addFreshEntity(ball);
        ball.impact(level, pig);
        float first = 100000 - pig.getHealth();
        helper.assertTrue(new ItemStack(UCDM.CHAOTIC_ORB.get()).getBurnTime(RecipeType.SMELTING) == 0, "The Chaotic Orb is no fuel");
        var eggs = UCDM.byHealth(java.util.List.of(UCDM.PYROTITAN_EGG, UCDM.KAKAREKO_EGG, BossUpdate.ROCKET_TYRANT_EGG));
        helper.assertTrue(eggs.get(0) == BossUpdate.ROCKET_TYRANT_EGG && eggs.get(1) == UCDM.KAKAREKO_EGG && eggs.get(2) == UCDM.PYROTITAN_EGG, "Eggs from least to most health: " + eggs.stream().map(e -> e.getId().getPath()).toList());
        helper.assertTrue(first >= 75 * 1.4F - 0.1F, "A blue fireball: 75 + 40%, lost " + first);
        var rock = UCDM.PYROTITAN_PROJECTILE.get().create(level);
        rock.setup(boss, PyrotitanProjectileEntity.BOULDER, PyrotitanEntity.COMMON, Vec3.ZERO, false);
        rock.moveTo(pig.getX(), pig.getY() + 1, pig.getZ()); level.addFreshEntity(rock);
        pig.invulnerableTime = 0;
        rock.impact(level, null);
        float second = 100000 - pig.getHealth() - first;
        int fragments = level.getEntitiesOfClass(PyrotitanProjectileEntity.class, pig.getBoundingBox().inflate(8), p -> p.kind() == PyrotitanProjectileEntity.FRAGMENT).size();
        helper.assertTrue(second >= 699 && fragments >= 6, "The boulder: 700 and 6 to 10 fragments; lost " + second + ", " + fragments + " fragments");
        level.getEntitiesOfClass(PyrotitanProjectileEntity.class, pig.getBoundingBox().inflate(30)).forEach(PyrotitanProjectileEntity::discard);
        boss.discard(); pig.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "pyrotitan_dive")
    public static void nuclearDiveOpensACrater(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 32));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 42), 100000);
        boss.impact(helper.getLevel());
        helper.assertTrue(100000 - pig.getHealth() >= 799, "800 to everything in the crater, lost " + (100000 - pig.getHealth()));
        helper.assertBlockNotPresent(Blocks.STONE, new BlockPos(32, 1, 44));
        helper.assertBlockNotPresent(Blocks.STONE, new BlockPos(20, 1, 32));
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(32, 1, 52));
        boss.discard(); pig.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "pyrotitan_summon")
    public static void bathingInLavaCallsHim(GameTestHelper helper) {
        floor(helper);
        var player = ElectroniteGameTests.player(helper, new BlockPos(32, 2, 10));
        player.setYRot(0); player.setXRot(0);
        for (int y = 2; y <= 6; y++) helper.setBlock(new BlockPos(32, y, 30), Blocks.STONE);
        helper.assertTrue(PyrotitanCall.summon(player), "He comes");
        var bosses = helper.getLevel().getEntitiesOfClass(PyrotitanEntity.class, player.getBoundingBox().inflate(40));
        helper.assertTrue(bosses.size() == 1 && bosses.get(0).getTarget() == player, "Right in front of the player, after them");
        helper.assertTrue(!PyrotitanCall.summon(player), "Only one at a time");
        bosses.forEach(PyrotitanEntity::discard); player.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "boss_beam_armor")
    public static void flamesAndEnergyBeamsRespectArmor(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 32));
        var bare = ElectroniteGameTests.player(helper, new BlockPos(10, 2, 10));
        var armoured = ElectroniteGameTests.player(helper, new BlockPos(14, 2, 10));
        // Full netherite: 20 armour and 12 toughness (set outright: the test players are never ticked, so worn gear would not count).
        armoured.getAttribute(Attributes.ARMOR).setBaseValue(20); armoured.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(12);
        helper.runAfterDelay(SPAWN_SHIELD, () -> {
            for (var source : new net.minecraft.world.damagesource.DamageSource[]{SaurophaganaxEntity.flame(boss), EnergyBeams.source(boss)}) {
                float bareBefore = bare.getHealth(), armouredBefore = armoured.getHealth();
                bare.invulnerableTime = 0; armoured.invulnerableTime = 0;
                bare.hurt(source, 25); armoured.hurt(source, 25);
                float bareLoss = bareBefore - bare.getHealth(), armouredLoss = armouredBefore - armoured.getHealth();
                helper.assertTrue(Math.abs(bareLoss - 25) < 0.01, source.getMsgId() + ": 25 to a bare player, not scaled by difficulty; lost " + bareLoss);
                helper.assertTrue(armouredLoss > 0 && armouredLoss <= 25 * 0.4F, source.getMsgId() + ": full netherite takes most of it; lost " + armouredLoss);
            }
            boss.discard(); bare.discard(); armoured.discard(); helper.succeed();
        });
    }
}
