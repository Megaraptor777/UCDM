package net.megonha.ucdm.entity;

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
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class NexusDrakeGameTests {
    /** A frozen drake facing +z (south), so its local offsets land on known blocks. */
    private static NexusDrakeEntity drake(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.NEXUS_DRAKE.get(), pos); boss.setNoAi(true);
        boss.setYRot(0); boss.setYBodyRot(0); boss.setYHeadRot(0); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 2; x <= 62; x++) for (int z = 2; z <= 62; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "nexus_attributes")
    public static void attributesImmunitiesAndFamily(GameTestHelper helper) {
        var boss = drake(helper, new BlockPos(32, 2, 32));
        var sauron = helper.spawn(UCDM.SAURON.get(), new BlockPos(50, 2, 50)); sauron.setNoAi(true);
        helper.assertTrue(boss.getMaxHealth() == 3600 && boss.getHealth() == 3600 && boss.getArmorValue() == 30, "Nexus Drake requires 3600 health and 30 armor");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 360 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.5
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 512 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Nexus Drake attributes");
        helper.assertTrue(boss.getBbHeight() > 9 && boss.getBbWidth() >= 3, "Nexus Drake is twice the model's size");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.onFire(), 100) && !boss.hurt(sources.lava(), 100)
                && !boss.hurt(sources.explosion(null, null), 100) && !boss.hurt(sources.magic(), 100)
                && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "Nexus Drake must ignore fire, explosions, falls, cacti and potions");
        helper.assertTrue(boss.getHealth() == 3600, "Immune damage must not hurt it");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ANOMALIES && !BossTargeting.validVictim(boss, sauron), "Nexus Drake is an Anomaly, like Made In Sauron");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "nexus_passives")
    public static void beamsHealAndRegenerationIsFast(GameTestHelper helper) {
        var boss = drake(helper, new BlockPos(32, 2, 32));
        var caster = pig(helper, new BlockPos(44, 2, 32), 20);
        boss.setHealth(1000);
        helper.assertTrue(!boss.hurt(EnergyBeams.source(caster), 300) && boss.getHealth() == 1300, "Energy beams must heal Nexus Drake instead of damaging it");
        helper.runAtTickTime(42, () -> {
            helper.assertTrue(boss.getHealth() >= 1300 + 45, "Advanced regeneration must heal about 25 per second (got " + (boss.getHealth() - 1300) + " in 2 s)");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "nexus_shield")
    public static void reflectorShieldTurnsBlowsBack(GameTestHelper helper) {
        var boss = drake(helper, new BlockPos(32, 2, 32));
        var attacker = pig(helper, new BlockPos(40, 2, 32), 1000);
        boss.raiseShield(helper.getLevel());
        helper.assertTrue(boss.isShielded(), "The shield must be raised");
        helper.assertTrue(!boss.hurt(helper.getLevel().damageSources().mobAttack(attacker), 100) && boss.getHealth() == 3600, "The shield must stop any blow");
        helper.assertTrue(attacker.getHealth() == 950, "Half of the blow must go back to the attacker (got " + (1000 - attacker.getHealth()) + ")");
        helper.assertTrue(!boss.hurt(helper.getLevel().damageSources().arrow(null, attacker), 40) && attacker.getHealth() == 930, "Ranged blows are reflected too");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "nexus_emp")
    public static void empParalysesEverythingButItsDrones(GameTestHelper helper) {
        floor(helper);
        var boss = drake(helper, new BlockPos(32, 2, 32));
        var near = pig(helper, new BlockPos(40, 2, 32), 20);
        var far = pig(helper, new BlockPos(32, 2, 52), 20);
        var drone = helper.spawn(UCDM.NEXUS_DRONE.get(), new BlockPos(28, 4, 32)); drone.setNoAi(true); drone.setOwner(boss);
        boss.pulse(helper.getLevel());
        helper.assertTrue(Paralysis.paralyzed(near) && near.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, "The pulse must paralyse everything within 12 blocks");
        helper.assertTrue(!Paralysis.paralyzed(far), "The pulse must not reach beyond 12 blocks");
        helper.assertTrue(!Paralysis.paralyzed(drone) && !Paralysis.paralyzed(boss), "Its own pulse spares the drake and its drones");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "nexus_arsenal")
    public static void arsenalDamageMatchesTheSpecification(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var boss = drake(helper, new BlockPos(32, 2, 20));
        // Tail hammer: the impact lands about five blocks in front.
        var slammed = pig(helper, new BlockPos(32, 2, 25), 1000);
        boss.tailSlam(level);
        helper.assertTrue(slammed.getHealth() == 700, "The tail hammer deals 300 (got " + (1000 - slammed.getHealth()) + ")");
        slammed.discard();
        // Saws: every pass hurts, ignoring invulnerability frames.
        var sawn = pig(helper, new BlockPos(32, 2, 23), 1000);
        boss.saws(level); boss.saws(level);
        helper.assertTrue(sawn.getHealth() == 970, "Two saw passes in a row deal 15 each (got " + (1000 - sawn.getHealth()) + ")");
        sawn.discard();
        // Hammers: both claws crash down in front of it.
        var hammered = pig(helper, new BlockPos(30, 2, 23), 1000);
        boss.hammers(level);
        helper.assertTrue(hammered.getHealth() == 760, "A claw hammer deals 240 (got " + (1000 - hammered.getHealth()) + ")");
        hammered.discard();
        // Scythes: a full circle that also carves the ring of blocks.
        helper.setBlock(new BlockPos(38, 2, 20), Blocks.STONE); helper.setBlock(new BlockPos(38, 3, 20), Blocks.STONE);
        helper.setBlock(new BlockPos(32, 2, 15), Blocks.BEDROCK);
        var reaped = pig(helper, new BlockPos(26, 2, 20), 1000);
        boss.scythes(level);
        helper.assertTrue(reaped.getHealth() == 920, "The scythe deals 80 (got " + (1000 - reaped.getHealth()) + ")");
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(38, 2, 20)); helper.assertBlockPresent(Blocks.AIR, new BlockPos(38, 3, 20));
        helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(32, 2, 15));
        helper.assertBlockPresent(Blocks.STONE, new BlockPos(32, 1, 20));   // the floor it stands on is spared
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "nexus_turret")
    public static void turretIgnoresInvulnerabilityFrames(GameTestHelper helper) {
        var boss = drake(helper, new BlockPos(32, 2, 20));
        var victim = pig(helper, new BlockPos(32, 2, 30), 1000);
        for (int i = 0; i < 4; i++) boss.turretShot(helper.getLevel(), victim);
        helper.assertTrue(victim.getHealth() <= 990 && (1000 - victim.getHealth()) % 5 == 0, "Turret bolts deal 5 each, back to back (got " + (1000 - victim.getHealth()) + ")");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "nexus_light_step")
    public static void lightStepCrossesTheArenaInAFlash(GameTestHelper helper) {
        floor(helper);
        var boss = drake(helper, new BlockPos(8, 2, 32));
        var victim = pig(helper, new BlockPos(40, 2, 32), 1000);
        boss.setTarget(victim);
        var spot = victim.position();
        boss.begin(NexusDrakeEntity.LIGHT_STEP, 120);
        helper.runAtTickTime(NexusDrakeEntity.STEP_WINDUP + 8, () -> {
            // The arrival's boom throws the target back, so the check is against where it stood.
            helper.assertTrue(boss.position().distanceTo(spot) < 6, "Passo da Luz must bring it next to the target (distance " + boss.position().distanceTo(spot) + ")");
            helper.assertTrue(!boss.isCasting() && !boss.noPhysics && !boss.isNoGravity(), "The dash must end cleanly");
            helper.assertTrue(victim.getHealth() < 1000, "The arrival's sonic boom hurts what is next to it");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "nexus_drones")
    public static void dronesAreLoyalAndProjectileProof(GameTestHelper helper) {
        var level = helper.getLevel();
        var boss = drake(helper, new BlockPos(32, 2, 32));
        boss.launchDrones(level, 3);
        helper.assertTrue(boss.droneCount(level) == 3, "Three drones must be launched (got " + boss.droneCount(level) + ")");
        var drone = level.getEntitiesOfClass(NexusDroneEntity.class, boss.getBoundingBox().inflate(16)).get(0);
        drone.setNoAi(true);
        var archer = pig(helper, new BlockPos(44, 2, 32), 20);
        helper.assertTrue(drone.getMaxHealth() == 50, "Drones have 50 health");
        helper.assertTrue(!drone.hurt(level.damageSources().arrow(null, archer), 10) && drone.getHealth() == 50, "Drones are immune to projectiles");
        helper.assertTrue(!drone.hurt(level.damageSources().mobAttack(boss), 10) && !boss.hurt(level.damageSources().mobAttack(drone), 10), "Drones and the drake never hurt each other");
        helper.assertTrue(!BossTargeting.validVictim(drone, boss) && !BossTargeting.validVictim(boss, drone), "Drones never target the drake, nor it them");
        helper.assertTrue(drone.hurt(level.damageSources().mobAttack(archer), 10) && drone.getHealth() < 41, "Melee still hurts a drone (through its light plating)");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "nexus_drone_recharge")
    public static void dronesRechargeNearTheDrakeAndSelfDestruct(GameTestHelper helper) {
        var level = helper.getLevel();
        var boss = drake(helper, new BlockPos(32, 2, 32));
        var drone = helper.spawn(UCDM.NEXUS_DRONE.get(), new BlockPos(34, 6, 32)); drone.setOwner(boss);
        drone.setHealth(30);
        var victim = pig(helper, new BlockPos(10, 2, 10), 1000);
        var bomber = helper.spawn(UCDM.NEXUS_DRONE.get(), new BlockPos(11, 3, 10)); bomber.setNoAi(true);
        bomber.selfDestruct(level);
        helper.assertTrue(bomber.isRemoved() && victim.getHealth() == 955, "Self-destruct blows up on the target for 45 (got " + (1000 - victim.getHealth()) + ")");
        victim.discard();   // nothing left to hunt: the other drone stays by the drake
        helper.runAtTickTime(70, () -> {
            helper.assertTrue(drone.nearCore(boss) && drone.getHealth() >= 35, "A drone near the drake recharges (health " + drone.getHealth() + ")");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "boss_death")
    public static void bossesCollapseAndBurstInsteadOfFlipping(GameTestHelper helper) {
        var boss = drake(helper, new BlockPos(32, 2, 32));
        var kakareko = helper.spawn(UCDM.KAKAREKO.get(), new BlockPos(16, 2, 16)); kakareko.setNoAi(true);
        boss.kill(); kakareko.kill();
        helper.runAtTickTime(30, () -> helper.assertTrue(!boss.isRemoved() && BossDeath.ticks(boss) > 20 && boss.deathTime == 0,
                "The death lasts three seconds, without the vanilla flip"));
        helper.runAtTickTime(BossDeath.TICKS + 10, () -> {
            helper.assertTrue(boss.isRemoved() && kakareko.isRemoved(), "Dying bosses burst and vanish after three seconds");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "nexus_drone_orphans")
    public static void dronesRunDownWhenTheDrakeDies(GameTestHelper helper) {
        var boss = drake(helper, new BlockPos(32, 2, 32));
        var weak = helper.spawn(UCDM.NEXUS_DRONE.get(), new BlockPos(26, 6, 32)); weak.setOwner(boss); weak.setHealth(4);
        var healthy = helper.spawn(UCDM.NEXUS_DRONE.get(), new BlockPos(38, 6, 32)); healthy.setOwner(boss);
        boss.kill();
        helper.assertTrue(weak.isPowerless() && healthy.isPowerless(), "The drake's death cuts its drones' power");
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(!weak.isAlive(), "A drone without power falls apart");
            helper.assertTrue(healthy.isAlive() && healthy.getHealth() < 45, "Drones run down gradually, not all at once (health " + healthy.getHealth() + ")");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "boss_guide")
    public static void newPlayersGetTheFieldGuideOnce(GameTestHelper helper) {
        var level = helper.getLevel(); var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "guide-test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new net.minecraft.server.level.ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND); new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie); net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        helper.assertTrue(player.getInventory().countItem(UCDM.FIELD_GUIDE.get()) == 1, "A new player receives the UCDM Field Guide");
        helper.assertTrue(player.getInventory().countItem(UCDM.BOSS_GUIDE.get()) == 0, "The Crooked Bestiary is crafted now, not handed out");
        net.megonha.ucdm.item.FieldGuideItem.playerJoined(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(player));
        helper.assertTrue(player.getInventory().countItem(UCDM.FIELD_GUIDE.get()) == 1, "It is given only once");
        player.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "boss_advancements")
    public static void everyBossHasAnAdvancement(GameTestHelper helper) {
        var advancements = helper.getLevel().getServer().getAdvancements();
        for (String id : new String[]{"root", "kakareko", "penasyd", "scathrax", "dryoskel", "vankyu", "zasworder", "mothok", "lushfiend", "king_lurker", "xalthurion", "lord_golem", "nexus_drake",
                "saurophaganax", "made_in_sauron", "gaia", "electronite", "pyrotitan", "aerocolossus", "monochromatic", "rocket_tyrant", "sageki_kyiozaki"})
            helper.assertTrue(advancements.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "bosses/" + id)) != null, "Missing advancement bosses/" + id);
        helper.succeed();
    }
}
