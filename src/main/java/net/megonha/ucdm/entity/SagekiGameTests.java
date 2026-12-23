package net.megonha.ucdm.entity;

import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Sageki Kyiozaki, the God of Chupacabra, and his Bizarre Amalgam: numbers, passives and the skills that can be checked on a server. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class SagekiGameTests {
    private static SagekiEntity sageki(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.SAGEKI.get(), pos); boss.setNoAi(true); boss.setYRot(0); boss.setYBodyRot(0); boss.setYHeadRot(0); return boss;
    }
    /** A sturdy pig that has provoked him (he otherwise only hunts players). */
    private static Pig provoker(GameTestHelper helper, SagekiEntity boss, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", pig.getUUID()); boss.setTarget(pig);
        return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static int count(GameTestHelper helper, Class<? extends net.minecraft.world.entity.Entity> type, java.util.function.Predicate<net.minecraft.world.entity.Entity> filter) {
        AABB box = new AABB(helper.absolutePos(BlockPos.ZERO).getCenter(), helper.absolutePos(new BlockPos(63, 63, 63)).getCenter());
        return helper.getLevel().getEntitiesOfClass(type, box, filter::test).size();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "sageki_attributes")
    public static void attributesFamilyAndImmunities(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 4200 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 400 && boss.getArmorValue() == 20
                && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.5) < 1e-6 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 512 && boss.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 3,
                "Sageki: 4200 health, 400 damage, 20 armor, 0.5 speed, full knockback resistance, 512 tracking, 3 reach");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ANOMALIES, "An Anomaly");
        // three quarters of Made In Sauron as it was drawn when he was made (49.8 x 91 px at 2.5x); its model of 0.46.0 is as long, but lower
        float height = 73.6F * SagekiEntity.SCALE / (49.8F * 2.5F), length = 146F * SagekiEntity.SCALE / (91F * 2.5F);
        helper.assertTrue(Math.abs((height + length) / 2 - 0.75F) < 0.04F, "Three quarters of Made In Sauron's size, got " + height + " and " + length);
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.explosion(null, null), 100)
                && !boss.hurt(sources.inFire(), 100) && !boss.hurt(sources.lava(), 100) && boss.fireImmune()
                && !boss.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100)), "Immune to falls, cacti, explosions, fire and potions");
        helper.assertTrue(!boss.hurt(sources.mobAttack(boss), 40), "His own skills never hurt him");
        helper.assertTrue(Config.SAGEKI.regeneration() == Config.GAIA.regeneration(), "He regenerates as fast as Gaia");
        boss.setHealth(1000);
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(boss.getHealth() >= 1019, "Continuous regeneration, 20 health per second, got " + boss.getHealth());
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "sageki_hematophagy")
    public static void clawsHealATenthOfTheDamageDealt(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 2, 32));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 28), 10000);
        boss.setHealth(1000);
        float before = boss.getHealth();
        helper.assertTrue(boss.doHurtTarget(pig), "The claw lands");
        float dealt = 10000 - pig.getHealth();
        helper.assertTrue(dealt > 100 && Math.abs(boss.getHealth() - before - dealt * 0.1F) < 1, "He heals 10% of the " + dealt + " dealt, healed " + (boss.getHealth() - before));
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "sageki_pools")
    public static void victimsBecomePoolsHeDrinks(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 2, 32));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 22), 20);
        boss.harm(pig, 1000);
        helper.assertTrue(!pig.isAlive(), "The pig dies");
        helper.assertTrue(count(helper, BloodPoolEntity.class, e -> ((BloodPoolEntity) e).absorbable()) == 1, "It became a pool of blood he can drink");
        boss.setHealth(1000);
        helper.runAfterDelay(12, () -> {   // no regeneration tick yet can explain more than 20; the pool gives 30 every half second
            helper.assertTrue(boss.getHealth() >= 1025, "The pool heals him, got " + boss.getHealth());
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "sageki_transfiguration")
    public static void weakMobsTurnIntoChupacabrasAtHisTouch(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 2, 32));
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(20, 2, 20));
        var golem = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(44, 2, 44));
        golem.setHealth(50);
        Zombie tough = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(20, 2, 44));
        tough.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); tough.setHealth(200);
        helper.assertTrue(boss.transfigurable(cow) && boss.transfigurable(golem) && !boss.transfigurable(tough), "Only mobs with 50 health or less");
        boss.transfigure(cow); boss.transfigure(golem);
        helper.assertTrue(!cow.isAlive() && !golem.isAlive(), "Both are gone");
        int court = count(helper, ChupacabraEntity.class, e -> SagekiRules.serves(e, boss));
        helper.assertTrue(court == 1 + 5, "One chupacabra from the cow, five from the 100-health golem, got " + court);
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "sageki_court")
    public static void chupacabrasJoinHimAndNeverHurtEachOther(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 2, 32));
        var wild = helper.spawnWithNoFreeWill(UCDM.CHUPACABRA.get(), new BlockPos(32, 2, 20));
        helper.runAfterDelay(22, () -> {
            helper.assertTrue(SagekiRules.serves(wild, boss), "A wild chupacabra nearby joins him");
            float health = wild.getHealth();
            boss.harm(wild, 300);
            wild.hurt(helper.getLevel().damageSources().mobAttack(boss), 300);
            helper.assertTrue(wild.getHealth() == health && boss.hurt(helper.getLevel().damageSources().mobAttack(wild), 50) == false,
                    "He and his chupacabras never hurt each other");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "sageki_puddle")
    public static void perfectDefenseDodgesEveryProjectile(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 2, 32));
        boss.startPuddle(helper.getLevel());
        helper.assertTrue(boss.flag(SagekiEntity.PUDDLE), "He melts into a pool");
        var sources = helper.getLevel().damageSources();
        for (int i = 0; i < 20; i++) helper.assertTrue(!boss.hurt(sources.thrown(null, null), 50), "Every projectile slips through the blood");
        int landed = 0;
        for (int i = 0; i < 200; i++) { boss.invulnerableTime = 0; if (boss.hurt(sources.generic(), 1)) landed++; }
        helper.assertTrue(landed > 60 && landed < 140, "Half of the blows land, got " + landed + " of 200");
        helper.assertTrue(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.8, "And he moves 65% faster");
        for (int ability = 1; ability < SagekiEntity.ABILITY_COUNT; ability++) boss.begin(ability, 0);
        helper.assertTrue(!boss.isCasting(), "As a pool he cannot start any special skill");
        helper.runAfterDelay(SagekiEntity.PUDDLE_TICKS + 2, () -> {
            helper.assertTrue(!boss.flag(SagekiEntity.PUDDLE) && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.5) < 1e-6, "Then he takes shape again");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "sageki_flight")
    @SuppressWarnings("removal")
    public static void supersonicFlightOnlyAfterPlayers(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 2, 32));
        Pig pig = provoker(helper, boss, new BlockPos(32, 40, 20), 100);
        pig.setNoGravity(true);
        var player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new Vec3(32.5, 40, 44.5)));
        player.setNoGravity(true);
        helper.runAfterDelay(45, () -> {   // past his first two seconds on the ground
            ServerLevel level = helper.getLevel();
            helper.assertTrue(!boss.shouldTakeOff(level, pig), "A mob high above him is not worth his wings");
            helper.assertTrue(boss.shouldTakeOff(level, player), "A player high above him is");
            player.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "sageki_spikes")
    public static void boneSpikesImpaleAndParalyse(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 2, 32));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 20), 2000);
        var spike = UCDM.BONE_SPIKE.get().create(helper.getLevel());
        spike.setup(boss, 0, 6, 0.9F, 500, false);
        spike.moveTo(pig.getX(), pig.getY(), pig.getZ()); helper.getLevel().addFreshEntity(spike);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(Math.abs(2000 - pig.getHealth() - 500) < 1, "500 damage, got " + (2000 - pig.getHealth()));
            helper.assertTrue(Paralysis.paralyzed(pig), "And paralysis");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "sageki_slash")
    public static void invisibleCutsSliceThroughBlocksAndPrey(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 2, 16));
        Pig pig = provoker(helper, boss, new BlockPos(32, 2, 44), 20000);
        for (int x = 26; x <= 38; x++) for (int y = 2; y <= 8; y++) helper.setBlock(new BlockPos(x, y, 32), Blocks.STONE);
        helper.setBlock(new BlockPos(30, 2, 32), Blocks.BEDROCK);
        for (int x = 29; x <= 35; x++) for (int z = 41; z <= 47; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.BEDROCK);   // the cuts slice the floor too: keep the pig from falling out of their line
        boss.holdAbilities(200);
        boss.begin(SagekiEntity.SLASH, 0);
        helper.runAfterDelay(45, () -> {
            float dealt = 20000 - pig.getHealth();
            helper.assertTrue(dealt >= 500 * 5 && dealt <= 500 * 11 + 1, "5 to 11 cuts of 500 each, got " + dealt);
            int open = 0;
            for (int x = 26; x <= 38; x++) for (int y = 2; y <= 8; y++) if (helper.getBlockState(new BlockPos(x, y, 32)).isAir()) open++;
            helper.assertTrue(open > 5, "The cuts carved through the wall, " + open + " blocks");
            helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(30, 2, 32));
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "sageki_slash_follow")
    public static void invisibleCutsFollowTheirPrey(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 2, 16));
        Pig pig = provoker(helper, boss, new BlockPos(44, 4, 40), 20000);   // off to one side of where he faces
        pig.setNoGravity(true);
        boss.holdAbilities(200);
        boss.begin(SagekiEntity.SLASH, 0);
        float[] before = new float[1];
        helper.runAfterDelay(16, () -> {   // halfway through, the prey dashes to the other side
            helper.assertTrue(pig.getHealth() < 20000, "The first cuts went straight at the pig");
            pig.teleportTo(helper.absoluteVec(new Vec3(18.5, 4, 42.5)).x, helper.absoluteVec(new Vec3(18.5, 4, 42.5)).y, helper.absoluteVec(new Vec3(18.5, 4, 42.5)).z);
            before[0] = pig.getHealth();
        });
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(pig.getHealth() < before[0], "And the later ones followed it, " + (before[0] - pig.getHealth()) + " after the dash");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "sageki_domain")
    public static void idealFormSealsASphereThatVanishesWithItsPrey(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 20, 32));
        boss.setNoGravity(true);
        Pig pig = provoker(helper, boss, new BlockPos(32, 20, 26), 1.0E6F);
        pig.setNoGravity(true);
        helper.setBlock(new BlockPos(38, 14, 32), Blocks.STONE);   // a ledge inside the sphere: its floor turns to nether wart
        boss.holdAbilities(400);
        boss.begin(SagekiEntity.DOMAIN, 0);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(SagekiEntity.SEAL_TICKS + 2, () -> {
            helper.assertTrue(boss.domainOpen() && boss.insideDomain(pig), "The domain is open with the pig inside");
            BlockPos center = BlockPos.containing(boss.position().add(0, 1, 0)), side = center.offset(SagekiEntity.DOMAIN_RADIUS, 0, 0),
                    top = center.above(SagekiEntity.DOMAIN_RADIUS);
            helper.assertTrue(level.getBlockState(side).is(UCDM.BLOODBONE.get()), "The shell starts as a ring of bloodbone at radius 20");
            helper.assertTrue(!level.getBlockState(top).is(UCDM.BLOODBONE.get()), "And it is still closing: the top is open");
            helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) > 519, "30% stronger inside, got " + boss.getAttributeValue(Attributes.ATTACK_DAMAGE));
            float before = boss.getHealth();
            boss.hurt(level.damageSources().generic(), 130);
            helper.assertTrue(before - boss.getHealth() < 101 + 1, "And tougher: 130 becomes 100");
            helper.runAfterDelay(SagekiEntity.SHELL_CLOSE_TICKS, () -> {
                helper.assertTrue(level.getBlockState(top).is(UCDM.BLOODBONE.get()) && level.getBlockState(center.below(SagekiEntity.DOMAIN_RADIUS)).is(UCDM.BLOODBONE.get()),
                        "Then the sphere closes over the top and under the bottom");
                helper.assertBlockPresent(Blocks.NETHER_WART_BLOCK, new BlockPos(38, 14, 32));
                BlockPos wart = helper.absolutePos(new BlockPos(38, 14, 32));
                helper.assertTrue(boss.domainProtects(wart, level.getBlockState(wart)) && boss.domainProtects(side, level.getBlockState(side))
                        && !boss.domainProtects(helper.absolutePos(new BlockPos(5, 1, 5)), Blocks.STONE.defaultBlockState()), "His own skills spare the floor and the shell of his domain");
                pig.kill();
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(!boss.domainOpen() && level.getBlockState(side).isAir() && level.getBlockState(top).isAir(),
                            "With nobody left inside, the sphere falls and the air comes back");
                    helper.assertTrue(level.getBlockState(center.below(SagekiEntity.DOMAIN_RADIUS)).is(Blocks.STONE), "And the floor it replaced is back");
                    helper.assertBlockPresent(Blocks.STONE, new BlockPos(38, 14, 32));
                    helper.assertTrue(Math.abs(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) - 400) < 1e-3, "And his strength returns to normal");
                    helper.succeed();
                });
            });
        });
    }

    /** The far side used to crumble as soon as he left the middle: each block looked for him within 24 blocks of itself. */
    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "sageki_domain_edges")
    public static void theFarSideOfTheDomainHoldsWhereverHeGoes(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 20, 32));
        boss.setNoGravity(true);
        Pig pig = provoker(helper, boss, new BlockPos(32, 20, 26), 1.0E6F);
        pig.setNoGravity(true);
        boss.holdAbilities(400);
        boss.begin(SagekiEntity.DOMAIN, 0);
        ServerLevel level = helper.getLevel();
        Vec3 home = boss.position();
        BlockPos center = BlockPos.containing(home.add(0, 1, 0)), below = center.below(SagekiEntity.DOMAIN_RADIUS);
        int closed = SagekiEntity.SEAL_TICKS + SagekiEntity.SHELL_CLOSE_TICKS + 5;
        java.util.List<BlockPos> shell = new java.util.ArrayList<>();
        helper.onEachTick(() -> { if (!shell.isEmpty() && boss.domainOpen()) boss.setPos(home.add(14, 12, 0)); });   // up against one side
        helper.runAfterDelay(closed, () -> {
            helper.assertTrue(level.getBlockState(below).is(UCDM.BLOODBONE.get()), "The sphere is closed");
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-21, -21, -21), center.offset(21, 21, 21)))
                if (level.getBlockState(pos).is(UCDM.BLOODBONE.get())) shell.add(pos.immutable());
        });
        helper.runAfterDelay(closed + 130, () -> {
            long missing = shell.stream().filter(pos -> !level.getBlockState(pos).is(UCDM.BLOODBONE.get())).count();
            helper.assertTrue(boss.domainOpen() && shell.size() > 4000 && missing == 0, "The whole shell stands: " + missing + " of " + shell.size() + " blocks gone");
            level.setBlockAndUpdate(below, Blocks.AIR.defaultBlockState());   // even a hole torn in it...
            pig.kill();
        });
        helper.runAfterDelay(closed + 140, () -> {
            helper.assertTrue(!boss.domainOpen() && shell.stream().noneMatch(pos -> level.getBlockState(pos).is(UCDM.BLOODBONE.get())), "It all falls with the domain");
            helper.assertTrue(level.getBlockState(below).is(Blocks.STONE), "...gives the ground back");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "sageki_amalgam")
    public static void eightChupacabrasFuseIntoTheAmalgam(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 2, 32));
        for (int i = 0; i < 8; i++) {
            var servant = SagekiRules.spawnServant(helper.getLevel(), boss, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(24 + i * 2, 2, 24))));
            servant.setNoAi(true); servant.setPersistenceRequired();   // no player here, so they would despawn
        }
        boss.holdAbilities(400);
        boss.begin(SagekiEntity.AMALGAM, 0);
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(count(helper, ChupacabraEntity.class, e -> e.isAlive()) == 0, "The eight chupacabras are gone");
            var amalgams = helper.getLevel().getEntitiesOfClass(AmalgamEntity.class, boss.getBoundingBox().inflate(30));
            helper.assertTrue(amalgams.size() == 1, "And one Amalgam rose from them");
            AmalgamEntity amalgam = amalgams.get(0);
            helper.assertTrue(amalgam.getMaxHealth() == 320 && boss.getUUID().equals(amalgam.master()) && SagekiRules.allied(amalgam, boss), "320 health, serving Sageki");
            helper.assertTrue(!amalgam.doHurtTarget(boss), "It has no physical attack");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 220, batch = "sageki_contamination")
    public static void theAmalgamContaminatesAndDragsAnimalsIn(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(52, 2, 52));
        var amalgam = helper.spawn(UCDM.AMALGAM.get(), new BlockPos(20, 2, 20));
        amalgam.serve(boss);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(23, 2, 20));
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); zombie.setHealth(1000);
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(20, 2, 30));
        helper.runAfterDelay(180, () -> {
            helper.assertTrue(zombie.getPersistentData().getLong(SagekiRules.CONTAMINATED) > helper.getLevel().getGameTime(), "The zombie next to it is contaminated");
            zombie.kill();
            helper.assertTrue(count(helper, ChupacabraEntity.class, e -> SagekiRules.serves(e, boss)) >= 1, "Dying contaminated, it rises as a chupacabra of the court");
            helper.assertTrue(!cow.isAlive(), "The cow (under 40 health) was dragged in and absorbed");
            helper.succeed();
        });
    }

    /** The leap: launched only after the crouch, airborne, and then a landing he goes through before doing anything else. */
    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "sageki_leap")
    public static void hisLeapLandsBeforeHeMovesOn(GameTestHelper helper) {
        floor(helper);
        var boss = sageki(helper, new BlockPos(32, 2, 32));
        provoker(helper, boss, new BlockPos(32, 2, 44), 10000);
        boss.setNoAi(false); boss.holdAbilities(200);
        double ground = boss.getY();
        int[] flown = {0}, landed = {0};
        boolean[] started = {false};
        helper.onEachTick(() -> {
            if (!started[0]) { if (boss.onGround()) { started[0] = true; boss.begin(SagekiEntity.LEAP, 200); } return; }
            if (boss.getY() > ground + 0.5) flown[0]++;
            else if (flown[0] > 0 && boss.cast() == SagekiEntity.LEAP) landed[0]++;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(flown[0] >= 8 && boss.cast() != SagekiEntity.LEAP, "He leapt and it is over, " + flown[0] + " ticks in the air");
            helper.assertTrue(landed[0] >= SagekiEntity.LEAP_RECOVERY - 2, "The landing plays out, lasted " + landed[0]);
        });
    }
}
