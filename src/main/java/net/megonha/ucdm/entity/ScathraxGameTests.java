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
public class ScathraxGameTests {
    private static ScathraxEntity scathrax(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.SCATHRAX.get(), pos); boss.setNoAi(true); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 4; x <= 60; x++) for (int z = 12; z <= 52; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "scathrax_attributes")
    public static void attributesImmunitiesAndFamily(GameTestHelper helper) {
        var boss = scathrax(helper, new BlockPos(32, 2, 32));
        var vankyu = helper.spawn(UCDM.VANKYU.get(), new BlockPos(44, 2, 32)); vankyu.setNoAi(true);
        helper.assertTrue(boss.getMaxHealth() == 1100 && boss.getHealth() == 1100 && boss.getArmorValue() == 10, "Scathrax requires 1100 health and 10 armor");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 85 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.5
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 512 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Scathrax attributes");
        helper.assertTrue(boss.getBbHeight() < vankyu.getBbHeight() && boss.getBbHeight() > vankyu.getBbHeight() * 0.85F, "Scathrax is just a little smaller than Vankyu");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.onFire(), 100)
                && !boss.hurt(sources.explosion(null, null), 100) && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)),
                "Scathrax must ignore fire, explosions, falls, cacti and potions");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.PENTAGON_DEMONS && !BossTargeting.validVictim(boss, vankyu), "Scathrax is a Pentagon Demon, like Vankyu");
        helper.assertTrue(net.megonha.ucdm.Config.SCATHRAX.regeneration() > net.megonha.ucdm.Config.VANKYU.regeneration()
                && net.megonha.ucdm.Config.SCATHRAX.regeneration() > net.megonha.ucdm.Config.PENASYD.regeneration()
                && net.megonha.ucdm.Config.SCATHRAX.regeneration() > net.megonha.ucdm.Config.KAKAREKO.regeneration(), "It regenerates fastest of the Pentagon Demons");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "scathrax_bond")
    public static void contaminationStealsTheVictimsRegeneration(GameTestHelper helper) {
        var boss = scathrax(helper, new BlockPos(32, 2, 32));
        var pig = pig(helper, new BlockPos(38, 2, 32), 200);
        boss.harm(pig, 20);
        helper.assertTrue(pig.hasEffect(UCDM.REGENERATIVE_BOND), "Every wound applies Regenerative Bond");
        boss.setHealth(500);
        float before = pig.getHealth();
        pig.heal(10);
        helper.assertTrue(pig.getHealth() == before, "A bonded victim cannot regenerate");
        helper.assertTrue(boss.getHealth() >= 510, "The stolen regeneration heals Scathrax (" + boss.getHealth() + ")");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "scathrax_pools")
    public static void victimsBecomePoolsThatScathraxDrains(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(32, 2, 32));
        var pig = pig(helper, new BlockPos(38, 2, 32), 10);
        boss.harm(pig, 100);
        var pools = helper.getLevel().getEntitiesOfClass(BloodPoolEntity.class, pig.getBoundingBox().inflate(4), BloodPoolEntity::absorbable);
        helper.assertTrue(!pools.isEmpty(), "A victim killed by Scathrax leaves an absorbable pool of black blood");
        boss.setHealth(500);
        float radius = pools.get(0).radius();
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(boss.getHealth() >= 500 + 25, "Draining the pool heals Scathrax faster than its regeneration (" + boss.getHealth() + ")");
            helper.assertTrue(pools.get(0).isRemoved() || pools.get(0).radius() < radius, "The drained pool shrinks");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "scathrax_spikes")
    public static void spikesImpaleFor90(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32));
        var pig = pig(helper, new BlockPos(34, 2, 32), 2000);
        boss.spikes(helper.getLevel(), pig);
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(pig.getHealth() <= 2000 - 90 + 0.5F, "A blood spike impales for 90 (pig at " + pig.getHealth() + ")");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "scathrax_jets")
    public static void twinJetsHitTwoTargetsIgnoringInvulnerability(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32));
        var first = pig(helper, new BlockPos(32, 2, 31), 2000);
        var second = pig(helper, new BlockPos(32, 2, 34), 2000);
        boss.setYRot(-90); boss.setYBodyRot(-90);
        boss.jets(helper.getLevel(), first);
        boss.jets(helper.getLevel(), first);
        helper.assertTrue(first.getHealth() <= 2000 - 19.5F && second.getHealth() <= 2000 - 19.5F,
                "Each palm keeps hitting its own target for 10 per tick, ignoring invulnerability (" + first.getHealth() + ", " + second.getHealth() + ")");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "scathrax_portal")
    public static void portalReappearsNextToTheTarget(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(10, 2, 32));
        var pig = pig(helper, new BlockPos(40, 2, 32), 2000);
        boss.setTarget(pig);
        boss.begin(ScathraxEntity.PORTAL, 240);
        // Underground, the real targeting loses sight of the prey; the portal must still lead to it.
        helper.runAtTickTime(ScathraxEntity.PORTAL_SINK + 1, () -> boss.setTarget(null));
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(boss.distanceTo(pig) < 9 && !boss.noPhysics && !boss.isNoGravity() && !boss.isCasting(),
                    "Scathrax must dive into a pool and climb out right next to its target (distance " + boss.distanceTo(pig) + ")");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "scathrax_slash")
    public static void bloodSlashCutsFor75(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32));
        var pig = pig(helper, new BlockPos(32, 2, 32), 2000);
        boss.slash(helper.getLevel(), pig, false, 0);
        helper.assertTrue(Math.abs(pig.getHealth() - (2000 - 75)) < 0.5F, "A blood slash deals 75 (pig at " + pig.getHealth() + ")");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "scathrax_tentacles")
    public static void tentaclesSeizeAndHold(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32));
        var pig = pig(helper, new BlockPos(34, 2, 32), 2000);
        boss.tentacles(helper.getLevel(), pig);
        helper.runAtTickTime(BloodTentacleEntity.LATCH + 2, () -> pig.setDeltaMovement(1, 0, 0));
        helper.runAtTickTime(BloodTentacleEntity.LATCH + 20, () -> {
            helper.assertTrue(pig.getHealth() <= 2000 - 7 + 0.5F, "Tentacles grab for 7 (pig at " + pig.getHealth() + ")");
            helper.assertTrue(pig.getDeltaMovement().horizontalDistanceSqr() < 0.01, "A seized victim is held in place");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "scathrax_spears")
    public static void spearsAreThrownAtTheTarget(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(16, 2, 32));
        var pig = pig(helper, new BlockPos(32, 2, 32), 2000);
        boss.setTarget(pig);
        boss.begin(ScathraxEntity.SPEARS, 240);
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(pig.getHealth() <= 2000 - 50 + 0.5F, "The spears (or the great spear) must hit the target (pig at " + pig.getHealth() + ")");
            helper.succeed();
        });
    }

    private static net.minecraft.server.level.ServerPlayer player(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel(); var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "scathrax-test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new net.minecraft.server.level.ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND); new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie); net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(pos))); return player;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "scathrax_summon")
    public static void sevenVillagersKilledInARowSummonIt(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var player = player(helper, new BlockPos(32, 2, 32));
        for (int i = 0; i < 6; i++) helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(28 + i, 2, 26)).hurt(level.damageSources().playerAttack(player), 1000);
        helper.assertTrue(player.getPersistentData().getInt(ScathraxCall.KILLS) == 6
                && level.getEntitiesOfClass(ScathraxEntity.class, helper.getBounds().inflate(20)).isEmpty(), "Six villagers must not be enough");
        helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(34, 2, 26)).hurt(level.damageSources().playerAttack(player), 1000);
        var bosses = level.getEntitiesOfClass(ScathraxEntity.class, player.getBoundingBox().inflate(20));
        helper.assertTrue(bosses.size() == 1 && bosses.get(0).isEmerging() && bosses.get(0).getTarget() == player
                && player.getPersistentData().getInt(ScathraxCall.KILLS) == 0, "The seventh villager in a row must make Scathrax rise against the player");
        helper.assertTrue(!level.getEntitiesOfClass(BloodPoolEntity.class, bosses.get(0).getBoundingBox().inflate(4), pool -> pool.radius() > 4).isEmpty(), "A huge pool of black blood opens first");
        var boss = bosses.get(0);
        double buried = boss.getY();
        helper.runAtTickTime(ScathraxEntity.EMERGE_TICKS + 10, () -> {
            helper.assertTrue(!boss.isEmerging() && boss.getY() > buried + 2 && !boss.noPhysics && !boss.isCasting(), "Scathrax must finish climbing out of the pool");
            // A streak broken by time starts over.
            player.getPersistentData().putLong(ScathraxCall.LAST, level.getGameTime() - 20 * 600);
            player.getPersistentData().putInt(ScathraxCall.KILLS, 5);
            helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(30, 2, 20)).hurt(level.damageSources().playerAttack(player), 1000);
            helper.assertTrue(player.getPersistentData().getInt(ScathraxCall.KILLS) == 1, "Too long between kills breaks the sequence");
            player.discard(); boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "scathrax_cautious")
    public static void fightsFromAfarAgainstStrongerOpponents(GameTestHelper helper) {
        var boss = scathrax(helper, new BlockPos(24, 2, 32));
        var weak = pig(helper, new BlockPos(30, 2, 32), 20);
        var strong = pig(helper, new BlockPos(30, 2, 36), 5000);
        var hitter = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(30, 2, 28));
        hitter.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(200);
        helper.assertTrue(!boss.outmatched(weak), "A weaker creature is fought up close");
        helper.assertTrue(boss.outmatched(strong) && boss.outmatched(hitter), "More health or more base damage than Scathrax makes it fight from a distance");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "scathrax_drop")
    public static void dropsAFlaskOfBlackBlood(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(32, 2, 32));
        boss.kill();
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(!helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, boss.getBoundingBox().inflate(6),
                    item -> item.getItem().is(UCDM.BLACK_BLOOD_FLASK.get())).isEmpty(), "Scathrax must drop its flask of black blood");
            helper.succeed();
        });
    }
}
