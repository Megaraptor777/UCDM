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
import net.minecraft.server.level.ServerPlayer;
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

    /** A wall three blocks thick costs him swipes of one arm on the move, never a blow that roots him to the spot. */
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "pyrotitan_wall")
    public static void opensHisWayWithoutStopping(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        for (int x = 1; x < 63; x++) for (int y = 2; y < 14; y++) for (int z = 36; z <= 38; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        var boss = titan(helper, new BlockPos(32, 2, 32)); boss.setNoAi(false);
        var pig = provoker(helper, boss, new BlockPos(32, 2, 56), 1000);
        boss.globalCooldown = 1000; boss.setTarget(pig); int[] through = {0};   // only the way there is under test, not the skills
        helper.onEachTick(() -> {
            double z = boss.getZ() - helper.absolutePos(BlockPos.ZERO).getZ();
            if (through[0] == 0 && z < 40) helper.assertTrue(boss.attack() == 0, "He never stops to strike at the wall, but did " + boss.attack() + " at " + z);
            if (through[0] == 0 && z > 40) through[0] = (int) helper.getTick();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(through[0] > 0, "Still behind the wall at " + (boss.getZ() - helper.absolutePos(BlockPos.ZERO).getZ()));
            helper.assertTrue(through[0] <= 60, "Through three blocks of stone in time, took " + through[0]);
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "pyrotitan_attributes")
    public static void attributesFamilySizeAndImmunities(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 6500 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 550 && boss.getArmorValue() == 60
                && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.45) < 1e-6 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 3,
                "Pyrotitan: 6500 health, 550 damage, 60 armor, 0.45 speed, full knockback resistance, 128 tracking, 3 reach");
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

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "pyrotitan_blows")
    public static void blowsLandWhenTheFistArrives(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 28));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 34), 100000);
        var parts = boss.getParts();
        helper.assertTrue(boss.isMultipartEntity() && parts.length == 2 && parts[0].getId() == boss.getId() + 1, "His head and his chest can be hit too");
        boss.startAttack(pig, PyrotitanEntity.SLAM);
        int hit = PyrotitanEntity.ATTACK_HIT[PyrotitanEntity.SLAM];
        helper.assertTrue("attack_slam".equals(boss.acting()), "He raises both fists: " + boss.acting());
        helper.runAfterDelay(hit - 4, () -> helper.assertTrue(pig.getHealth() == 100000 && boss.attack() == PyrotitanEntity.SLAM, "Nothing yet: the fists are still up"));
        helper.runAfterDelay(hit + 2, () -> helper.assertTrue(100000 - pig.getHealth() >= 549 && 100000 - pig.getHealth() < 550 * 3.6F, "One blow of 550 (more with a hotter fire), lost " + (100000 - pig.getHealth())));
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(boss.attack() == 0 && boss.acting() == null, "And he is done with it");
            helper.assertTrue(parts[0].getY() > boss.getY() + 9, "The head's box is up where the head is, " + (parts[0].getY() - boss.getY()));
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "pyrotitan_model")
    public static void everyActHasItsAnimation(GameTestHelper helper) {
        var paths = new ModelPaths("pyrotitan");
        for (String name : new String[]{"idle", "fly_idle", "attack_hook", "attack_hook_m", "attack_slam", "attack_horns", "fly_claw", "skill_flame", "fly_flame", "skill_fireballs", "fly_fireballs",
                "skill_pyrodama", "drag_rush", "drag", "drag_throw", "dive_rise", "dive_fall", "dive_land", "skill_piston", "skill_seismic", "skill_mountain", "skill_supernova", "exposed", "skill_roar",
                "charge_wind", "charge", "charge_toss", "dazed", "skill_gale", "fly_gale", "skill_column", "skill_chains"})
            helper.assertTrue(paths.at(name, "peito", 2).y > 1, name + ": his chest is over the ground");
        Vec3 fist = paths.at("drag", "punho_d", 2);
        helper.assertTrue(Math.abs(fist.x - 17 * PyrotitanEntity.PX) < 1 && fist.y < 1.6 && Math.abs(fist.z - (PyrotitanEntity.GRIP_AHEAD - 1.4)) < 1, "The drag holds the prey where the fist is: " + fist);
        Vec3 left = paths.at("attack_hook_m", "punho_e", 10), right = paths.at("attack_hook", "punho_d", 10);
        helper.assertTrue(Math.abs(left.x + right.x) < 0.01 && Math.abs(left.y - right.y) < 0.01, "The left hook is the right one, mirrored");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "pyrotitan_exposed")
    public static void exposedHeKneelsUntilHeRecovers(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 32));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 38), 100000);
        boss.begin(PyrotitanEntity.SUPERNOVA, 1200);
        helper.runAfterDelay(3, () -> boss.hurt(helper.getLevel().damageSources().magic(), 700));
        helper.runAfterDelay(50, () -> helper.assertTrue(boss.exposed() && "exposed".equals(boss.acting()) && boss.cast() == 0 && boss.attack() == 0 && !boss.isFlying(), "On his knees, unable to act"));
        helper.runAfterDelay(3 + PyrotitanEntity.EXPOSED_TICKS + 10, () -> {
            helper.assertTrue(!boss.exposed(), "Up again");
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "pyrotitan_drag_throw")
    public static void theDragEndsWithAThrow(GameTestHelper helper) {
        floor(helper);
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
        var boss = titan(helper, new BlockPos(32, 3, 10));
        Pig pig = provoker(helper, boss, new BlockPos(32, 3, 15), 1000000);
        boss.begin(PyrotitanEntity.DRAG, 400);
        boolean[] thrown = new boolean[1];
        helper.onEachTick(() -> { if ("drag_throw".equals(boss.acting()) && !boss.grabbing()) thrown[0] = true; });
        helper.runAfterDelay(140, () -> {
            helper.assertTrue(thrown[0], "He lifts his prey out of the ground and lets it go");
            helper.assertTrue(boss.cast() == 0 && !boss.noPhysics, "Then the ride is over");
            boss.discard(); pig.discard(); helper.succeed();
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

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "pyrotitan_own_fire")
    public static void hisFireballsPassThroughHim(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 20));
        helper.runAfterDelay(5, () -> {
            Vec3 chest = boss.core();
            var ball = UCDM.PYROTITAN_PROJECTILE.get().create(helper.getLevel());
            ball.setup(boss, PyrotitanProjectileEntity.FIREBALL, PyrotitanEntity.COMMON, new Vec3(0, 0, 1), false);
            ball.moveTo(chest.x, chest.y, chest.z - 6); helper.getLevel().addFreshEntity(ball);
            helper.runAfterDelay(15, () -> {
                helper.assertTrue(ball.isAlive() && ball.getZ() > chest.z + 6, "A ball from the ring behind him goes past his head and chest");
                ball.discard(); boss.discard(); helper.succeed();
            });
        });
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

    @GameTest(template = "leap_arena", timeoutTicks = 280, batch = "pyrotitan_summon")
    public static void blueIceInALavaLakeCallsHim(GameTestHelper helper) {
        floor(helper);
        for (int x = 8; x < 58; x++) for (int z = 18; z < 58; z++) helper.setBlock(new BlockPos(x, 2, z), x >= 20 && x <= 44 && z >= 22 && z <= 46 || x == 10 && z == 20 ? Blocks.LAVA : Blocks.STONE);
        var player = ElectroniteGameTests.player(helper, new BlockPos(32, 3, 8));
        var level = helper.getLevel();
        BlockPos middle = helper.absolutePos(new BlockPos(32, 2, 34));
        helper.assertTrue(!PyrotitanCall.affront(level, helper.absolutePos(new BlockPos(10, 2, 20)), player), "One block of lava is no lake");
        helper.assertTrue(PyrotitanCall.affront(level, middle, player), "The ice begins to freeze the lake");
        helper.assertTrue(!PyrotitanCall.affront(level, middle, player), "Only one at a time");
        helper.runAfterDelay(PyrotitanCall.FROZEN + 3, () -> {
            helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(32, 2, 34)); helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(38, 2, 34));
            helper.assertBlockPresent(Blocks.LAVA, new BlockPos(43, 2, 45));
            helper.assertTrue(level.getEntitiesOfClass(PyrotitanEntity.class, player.getBoundingBox().inflate(80)).isEmpty(), "Not yet: it cracks first");
        });
        helper.runAfterDelay(PyrotitanCall.BURST + 6, () -> {
            var bosses = level.getEntitiesOfClass(PyrotitanEntity.class, player.getBoundingBox().inflate(80));
            helper.assertTrue(bosses.size() == 1 && bosses.get(0).getTarget() == player && bosses.get(0).isFlying(), "He bursts out of it, after whoever threw the ice");
            helper.assertBlockPresent(Blocks.LAVA, new BlockPos(38, 2, 34));
            var boss = bosses.get(0); boss.setNoAi(true);
            helper.runAfterDelay(PyrotitanEntity.EMERGE + 4, () -> {
                helper.assertTrue(boss.cast() == PyrotitanEntity.ROAR && boss.getY() > middle.getY() + 5, "Up in the air over the lake, roaring; at " + (boss.getY() - middle.getY()));
                level.getEntitiesOfClass(net.minecraft.world.entity.item.FallingBlockEntity.class, player.getBoundingBox().inflate(100)).forEach(net.minecraft.world.entity.Entity::discard);
                boss.discard(); player.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "pyrotitan_cold")
    public static void theLavaHeDrinksGoesCold(GameTestHelper helper) {
        floor(helper);
        for (int x = 27; x <= 37; x++) for (int z = 27; z <= 37; z++) helper.setBlock(new BlockPos(x, 1, z), x == 32 ? Blocks.MAGMA_BLOCK : Blocks.LAVA);
        var boss = titan(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.drinkHeat(helper.getLevel()), "Standing on lava, he drinks its heat");
        helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(31, 1, 32)); helper.assertBlockPresent(Blocks.BLACKSTONE, new BlockPos(32, 1, 32));
        helper.assertBlockPresent(Blocks.LAVA, new BlockPos(28, 1, 28));
        helper.assertTrue(!boss.drinkHeat(helper.getLevel()), "And then there is none left there");
        helper.setBlock(new BlockPos(32, 2, 32), Blocks.LAVA.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 2));
        helper.assertTrue(!boss.drinkHeat(helper.getLevel()), "Lava that only runs does not feed him");
        boss.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 300, batch = "pyrotitan_charge")
    public static void minotaurChargeGoresThroughWalls(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 8));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 34), 100000);
        for (int x = 28; x <= 36; x++) for (int y = 2; y <= 7; y++) helper.setBlock(new BlockPos(x, y, 24), Blocks.STONE);
        boss.begin(PyrotitanEntity.CHARGE, 320);
        boolean[] seen = new boolean[4]; double[] top = {0};
        helper.onEachTick(() -> {
            if ("charge_wind".equals(boss.acting())) { seen[0] = true; seen[3] |= boss.position().distanceTo(helper.absoluteVec(new Vec3(32.5, 2, 8.5))) > 1; }
            if ("charge_toss".equals(boss.acting())) seen[1] = true;
            if (helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(32, 2, 16))).is(Blocks.LAVA)) seen[2] = true;
            top[0] = Math.max(top[0], pig.getY() - helper.absolutePos(new BlockPos(0, 2, 0)).getY());
        });
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(seen[0] && !seen[3], "He scrapes the ground, standing still, first");
            helper.assertBlockNotPresent(Blocks.STONE, new BlockPos(32, 4, 24));
            helper.assertTrue(100000 - pig.getHealth() >= 649, "650 from the horns, lost " + (100000 - pig.getHealth()));
            helper.assertTrue(seen[1] && top[0] > 8, "And he tosses it high: " + top[0]);
            helper.assertTrue(seen[2], "Lava wells up in his hoofprints");
            helper.assertTrue(boss.cast() == 0, "Then it is over");
            boss.discard(); pig.discard();
        });
        helper.runAfterDelay(260, () -> {   // and it dries up by itself
            for (int x = 24; x <= 40; x++) for (int z = 4; z <= 60; z++) helper.assertBlockNotPresent(Blocks.LAVA, new BlockPos(x, 2, z));
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "pyrotitan_dazed")
    public static void obsidianStopsTheChargeAndDazesHim(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 8));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 40), 100000);
        for (int y = 2; y <= 5; y++) helper.setBlock(new BlockPos(32, y, 26), Blocks.OBSIDIAN);
        boss.begin(PyrotitanEntity.CHARGE, 320);
        int[] dazed = {0};
        helper.onEachTick(() -> { if ("dazed".equals(boss.acting())) dazed[0]++; });
        helper.runAfterDelay(130, () -> {
            helper.assertTrue(dazed[0] >= PyrotitanEntity.DAZED_CAST - 3 && boss.cast() == 0, "Dazed for 3 s, then himself again; " + dazed[0] + " ticks");
            helper.assertTrue(pig.getHealth() == 100000, "Whoever is behind the obsidian is safe");
            helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(32, 4, 26));
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "pyrotitan_gale")
    public static void galeOfAshesBlowsEveryoneAway(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 32));
        Pig near = provoker(helper, boss, new BlockPos(32, 2, 48), 100000);
        Vec3 start = near.position();
        boss.begin(PyrotitanEntity.GALE, 640);
        helper.runAfterDelay(PyrotitanEntity.GALE_BEAT - 3, () -> helper.assertTrue(near.getHealth() == 100000, "Nothing until the wings come down"));
        helper.runAfterDelay(PyrotitanEntity.GALE_BEAT + 15, () -> {
            helper.assertTrue(100000 - near.getHealth() >= 149 && near.position().distanceTo(start) > 4, "150 and blown away, " + near.position().distanceTo(start) + " blocks");
            near.moveTo(helper.absoluteVec(new Vec3(4.5, 2, 4.5))); near.setDeltaMovement(Vec3.ZERO); float before = near.getHealth();
            helper.assertTrue(boss.gale(helper.getLevel()) == 0 && near.getHealth() == before, "Out of its reach, nothing");
            boss.discard(); near.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "pyrotitan_column")
    public static void volcanicColumnsRiseUnderEveryPrey(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 12));
        Pig one = provoker(helper, boss, new BlockPos(20, 2, 34), 100000);
        boss.begin(PyrotitanEntity.COLUMN, 360);
        int first = PyrotitanEntity.COLUMN_PUMPS[0] + PyrotitanEntity.GEYSER_WARNING;
        helper.runAfterDelay(first - 3, () -> helper.assertTrue(one.getHealth() == 100000, "The ground only glows at first"));
        helper.runAfterDelay(first + 5, () -> {
            helper.assertTrue(100000 - one.getHealth() >= 349 && one.getY() > helper.absolutePos(new BlockPos(0, 4, 0)).getY(), "350 and into the air; lost " + (100000 - one.getHealth()));
            helper.assertBlockPresent(Blocks.MAGMA_BLOCK, new BlockPos(20, 1, 34));
        });
        helper.runAfterDelay(PyrotitanEntity.COLUMN_CAST + 6, () -> { helper.assertTrue(boss.cast() == 0, "Up again"); boss.discard(); one.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "pyrotitan_chains")
    public static void magmaChainsDragThreeToHisFists(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 12));
        Pig target = provoker(helper, boss, new BlockPos(32, 2, 40), 100000), hidden = provoker(helper, boss, new BlockPos(44, 2, 38), 100000);
        ServerPlayer[] players = {ElectroniteGameTests.player(helper, new BlockPos(26, 2, 34)), ElectroniteGameTests.player(helper, new BlockPos(28, 2, 30)), ElectroniteGameTests.player(helper, new BlockPos(24, 2, 38)), ElectroniteGameTests.player(helper, new BlockPos(44, 2, 38))};
        // Three may be caught, but not one behind a wall.
        for (int x = 40; x <= 48; x++) for (int y = 2; y <= 16; y++) helper.setBlock(new BlockPos(x, y, 34), Blocks.STONE);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", target.getUUID()); boss.setTarget(target);
        boss.begin(PyrotitanEntity.CHAINS, 380);
        helper.runAfterDelay(PyrotitanEntity.CHAINS_THROW + 2, () -> {
            helper.assertTrue(boss.chainedNow() == 3, "His prey and two more, not a fourth: " + boss.chainedNow());
            for (var player : players) player.discard();
        });
        helper.runAfterDelay(PyrotitanEntity.CHAINS_SLAM - 1, () -> {
            double far = target.position().subtract(boss.position()).horizontalDistance();
            helper.assertTrue(far < 9.5, "Dragged to his feet, " + far + " blocks away");
            float burnt = 100000 - target.getHealth();
            helper.assertTrue(burnt >= 40 * 7, "Burnt by the chain on the way, lost " + burnt);
        });
        helper.runAfterDelay(PyrotitanEntity.CHAINS_SLAM + 3, () -> helper.assertTrue(100000 - target.getHealth() >= 1100, "And both fists on it: 900; lost " + (100000 - target.getHealth())));
        helper.runAfterDelay(PyrotitanEntity.CHAINS_CAST + 6, () -> {
            helper.assertTrue(boss.cast() == 0 && hidden.getHealth() == 100000, "Done; nothing to the one behind the wall");
            boss.discard(); target.discard(); hidden.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "pyrotitan_jet")
    public static void flamesTakeTheirTimeAndSpreadOverAWall(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(32, 2, 8));
        for (int x = 20; x <= 44; x++) for (int y = 2; y <= 20; y++) helper.setBlock(new BlockPos(x, y, 40), Blocks.OBSIDIAN);
        Pig beside = provoker(helper, boss, new BlockPos(38, 2, 38), 100000);
        Vec3 from = helper.absoluteVec(new Vec3(32.5, 4, 12)), toward = helper.absoluteVec(new Vec3(32.5, 4, 40));
        for (int i = 0; i < 3; i++) boss.jet(helper.getLevel(), from, toward, true);
        helper.assertTrue(beside.getHealth() == 100000, "The fire is not there yet");
        for (int i = 0; i < 4; i++) boss.jet(helper.getLevel(), from, toward, true);
        helper.assertTrue(100000 - beside.getHealth() >= 25, "It blossoms against the wall and burns whoever is beside the spot; lost " + (100000 - beside.getHealth()));
        beside.moveTo(helper.absoluteVec(new Vec3(32.5, 2, 44.5))); float before = beside.getHealth(); beside.clearFire();
        boss.jet(helper.getLevel(), from, toward, true);
        helper.assertTrue(beside.getHealth() == before, "Behind the wall, nothing");
        boss.discard(); beside.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "pyrotitan_mountain")
    public static void hisMountainDwarfsLordGolemsBoulder(GameTestHelper helper) {
        for (int x = 24; x <= 40; x++) for (int z = 8; z <= 34; z++) for (int y = 1; y <= 9; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        var boss = titan(helper, new BlockPos(32, 10, 12));
        int torn = boss.rip(helper.getLevel(), helper.absoluteVec(new Vec3(32.5, 8, 21)));
        helper.assertTrue(torn > 90 * 3, "Lord Golem never takes more than 90 blocks; he took " + torn);
        helper.assertTrue(PyrotitanEntity.ROCK_RADIUS > Math.cbrt(90) * 0.62 * 1.7, "And it is drawn far bigger");
        boss.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "pyrotitan_dive_mark")
    public static void theDiveFallsWhereItWasMarked(GameTestHelper helper) {
        floor(helper);
        var boss = titan(helper, new BlockPos(12, 2, 12));
        Pig pig = provoker(helper, boss, new BlockPos(20, 2, 20), 100000);
        boss.begin(PyrotitanEntity.DIVE, 500);
        helper.runAfterDelay(PyrotitanEntity.DIVE_AIM + 2, () -> pig.moveTo(helper.absoluteVec(new Vec3(50.5, 2, 50.5))));
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(pig.getHealth() == 100000, "Whoever leaves the mark once he dives is not hit");
            helper.assertBlockNotPresent(Blocks.STONE, new BlockPos(20, 1, 20)); helper.assertBlockPresent(Blocks.STONE, new BlockPos(50, 1, 50));
            boss.discard(); pig.discard(); helper.succeed();
        });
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
