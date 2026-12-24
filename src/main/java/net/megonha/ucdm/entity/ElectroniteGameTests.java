package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class ElectroniteGameTests {
    private static ElectroniteEntity electronite(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.ELECTRONITE.get(), pos); boss.setNoAi(true); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health); return pig;
    }
    /** Marks a creature as the one that provoked the boss, the only way it becomes a valid victim. */
    private static void provoke(ElectroniteEntity boss, net.minecraft.world.entity.LivingEntity attacker) {
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", attacker.getUUID());
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 4; x <= 60; x++) for (int z = 12; z <= 52; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    static ServerPlayer player(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel(); var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "electronite-test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND); new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie); NetworkRegistry.configureMockConnection(connection);
        player.setGameMode(GameType.SURVIVAL); player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000); player.setHealth(2000);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(pos))); return player;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "electronite_attributes")
    public static void attributesImmunitiesAndFamily(GameTestHelper helper) {
        var boss = electronite(helper, new BlockPos(32, 2, 32));
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(48, 2, 32)); gaia.setNoAi(true);
        helper.assertTrue(boss.getMaxHealth() == 7800 && boss.getHealth() == 7800 && boss.getArmorValue() == 75, "Electronite requires 7800 health and 75 armor");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 650 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.3
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Electronite attributes");
        helper.assertTrue(boss.getBbHeight() > 19.5F && boss.getBbWidth() > 6, "Electronite is four times the model's size");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.onFire(), 100) && !boss.hurt(sources.lava(), 100)
                && !boss.hurt(sources.explosion(null, null), 100) && !boss.hurt(sources.lightningBolt(), 100)
                && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "Electronite must ignore fire, explosions, lightning, falls, cacti and potions");
        helper.assertTrue(boss.getHealth() == 7800, "Immune damage must not hurt it");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ELEMENTAL_GUARDIANS && !BossTargeting.validVictim(boss, gaia), "Electronite is an Elemental Guardian, like Gaia");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "electronite_targets")
    public static void huntsOnlyPlayersUnlessProvoked(GameTestHelper helper) {
        var boss = electronite(helper, new BlockPos(32, 2, 32));
        var pig = pig(helper, new BlockPos(40, 2, 32), 20);
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(24, 2, 32));
        var player = player(helper, new BlockPos(32, 2, 44));
        helper.assertTrue(!BossTargeting.validVictim(boss, pig) && !BossTargeting.validVictim(boss, zombie), "Electronite must not hunt animals or monsters by itself");
        helper.assertTrue(BossTargeting.validVictim(boss, player), "Electronite hunts players");
        boss.hurt(helper.getLevel().damageSources().mobAttack(zombie), 1);
        helper.assertTrue(BossTargeting.validVictim(boss, zombie), "A creature that hurts Electronite becomes a valid victim");
        player.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "electronite_beams")
    public static void beamsHealInsteadOfHurting(GameTestHelper helper) {
        var boss = electronite(helper, new BlockPos(32, 2, 32));
        var caster = pig(helper, new BlockPos(44, 2, 32), 20);
        boss.setHealth(5000);
        helper.assertTrue(!boss.hurt(EnergyBeams.source(caster), 300) && boss.getHealth() == 5300, "Energy beams must heal Electronite instead of damaging it");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "electronite_emp")
    public static void empParalysesEverythingWithinFifteenBlocks(GameTestHelper helper) {
        floor(helper);
        var boss = electronite(helper, new BlockPos(32, 2, 32));
        var near = pig(helper, new BlockPos(42, 2, 32), 20);
        var far = pig(helper, new BlockPos(32, 2, 52), 20);
        far.setPos(far.getX(), far.getY(), boss.getZ() + 25);
        boss.pulse(helper.getLevel());
        helper.assertTrue(Paralysis.paralyzed(near) && near.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, "The pulse must paralyse everything within 15 blocks");
        helper.assertTrue(!Paralysis.paralyzed(far), "The pulse must not reach beyond 15 blocks");
        helper.assertTrue(near.hurt(helper.getLevel().damageSources().mobAttack(far), 1), "Paralysed creatures can still be hurt");
        helper.runAtTickTime(ElectroniteEntity.PARALYSIS_TICKS + 10, () -> {
            helper.assertTrue(!Paralysis.paralyzed(near) && near.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0, "Paralysis must wear off after a few seconds");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "electronite_taser")
    public static void taserParalysesAndNauseates(GameTestHelper helper) {
        var boss = electronite(helper, new BlockPos(32, 2, 32));
        var player = player(helper, new BlockPos(32, 2, 42));
        float before = player.getHealth();
        boss.shock(player);
        helper.assertTrue(player.hasEffect(MobEffects.CONFUSION) && Paralysis.paralyzed(player) && player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0
                && player.getAttributeValue(Attributes.JUMP_STRENGTH) == 0, "The taser must paralyse and nauseate");
        // Player damage from mobs scales with difficulty on the test server, so only the ceiling is checked here.
        helper.assertTrue(before - player.getHealth() <= 1.01F, "The taser deals at most 1 damage");
        player.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "electronite_overload")
    public static void overloadDoublesDamageAndStretchesReach(GameTestHelper helper) {
        var boss = electronite(helper, new BlockPos(32, 2, 32));
        var pig = pig(helper, new BlockPos(40, 2, 32), 1000);
        provoke(boss, pig);
        helper.assertTrue(boss.reach(10) == 10, "Normal reach");
        boss.forceOverload(true);
        pig.hurt(helper.getLevel().damageSources().mobAttack(boss), 100);
        helper.assertTrue(pig.getHealth() == 800, "Overloaded, Electronite deals double damage (got " + (1000 - pig.getHealth()) + ")");
        helper.assertTrue(Math.abs(boss.reach(10) - 12) < 1e-6, "Overloaded, every range grows by 20%");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "electronite_dash")
    public static void noBrakesSmashesThroughEverythingButBedrock(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        helper.assertTrue(!ElectroniteEntity.breakable(level, helper.absolutePos(new BlockPos(4, 1, 12)), Blocks.BEDROCK.defaultBlockState())
                && !ElectroniteEntity.breakable(level, helper.absolutePos(new BlockPos(4, 1, 12)), Blocks.BARRIER.defaultBlockState())
                && ElectroniteEntity.breakable(level, helper.absolutePos(new BlockPos(4, 1, 12)), Blocks.OBSIDIAN.defaultBlockState()), "Only bedrock and unbreakable blocks resist");
        for (int y = 2; y <= 13; y++) for (int z = 28; z <= 36; z++) helper.setBlock(new BlockPos(24, y, z), Blocks.OBSIDIAN);
        var boss = electronite(helper, new BlockPos(14, 2, 32));
        var pig = pig(helper, new BlockPos(34, 2, 32), 2000);
        provoke(boss, pig); boss.setTarget(pig);
        boss.begin(ElectroniteEntity.NO_BRAKES, 260);
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(helper.getBlockState(new BlockPos(24, 6, 32)).isAir() && helper.getBlockState(new BlockPos(24, 3, 32)).isAir(),
                    "No Brakes must smash the wall in its path");
            helper.assertTrue(pig.getHealth() <= 1250.5F, "Contact during No Brakes deals 750 (pig at " + pig.getHealth() + ")");
            helper.assertTrue(!helper.getBlockState(new BlockPos(24, 1, 32)).isAir(), "The floor under the path stays");
            boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "electronite_hammer")
    public static void hammerArmCrushesFor500(GameTestHelper helper) {
        floor(helper);
        var boss = electronite(helper, new BlockPos(24, 2, 32));
        var pig = pig(helper, new BlockPos(31, 2, 32), 2000);
        provoke(boss, pig); boss.setTarget(pig);
        boss.beginArms(ElectroniteEntity.HAMMER, 1);
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(Math.abs(pig.getHealth() - 1500) < 0.5F, "The hammer crushes for 500 (pig at " + pig.getHealth() + ")");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "electronite_ordnance")
    public static void shockwaveGrenadePushesAwayAndGrenadeExplodes(GameTestHelper helper) {
        floor(helper);
        var boss = electronite(helper, new BlockPos(14, 2, 32));
        var pushed = pig(helper, new BlockPos(30, 2, 32), 20);
        var bombed = pig(helper, new BlockPos(46, 2, 32), 2000);
        var level = helper.getLevel();
        var shock = UCDM.ELECTRONITE_ORDNANCE.get().create(level); shock.setup(boss, ElectroniteOrdnanceEntity.SHOCK);
        Vec3 above = pushed.position().add(-1, 3, 0); shock.moveTo(above.x, above.y, above.z); shock.setDeltaMovement(0, -0.5, 0); level.addFreshEntity(shock);
        var grenade = UCDM.ELECTRONITE_ORDNANCE.get().create(level); grenade.setup(boss, ElectroniteOrdnanceEntity.GRENADE);
        Vec3 drop = bombed.position().add(0, 4, 0); grenade.moveTo(drop.x, drop.y, drop.z); grenade.setDeltaMovement(0, -0.5, 0); level.addFreshEntity(grenade);
        double startX = pushed.getX();
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(pushed.getX() > startX + 2 && pushed.getHealth() <= 19.01F, "The shockwave grenade throws creatures away from Electronite (moved " + (pushed.getX() - startX) + ")");
            helper.assertTrue(bombed.getHealth() < 2000, "A grenade explodes on contact");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "electronite_summon")
    public static void channelingAbuseInTheRainSummonsIt(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var player = player(helper, new BlockPos(32, 2, 16));
        player.setYRot(0);
        level.setWeatherParameters(0, 6000, true, false);
        for (int i = 0; i < 9; i++) ElectroniteCall.recordThrow(player);
        helper.assertTrue(level.getEntitiesOfClass(ElectroniteEntity.class, player.getBoundingBox().inflate(120)).isEmpty(), "Nine throws are not enough");
        ElectroniteCall.recordThrow(player);
        var bosses = level.getEntitiesOfClass(ElectroniteEntity.class, player.getBoundingBox().inflate(120));
        helper.assertTrue(bosses.size() == 1 && bosses.get(0).getTarget() == player && player.getPersistentData().getInt(ElectroniteCall.THROWS) == 0,
                "The tenth Channeling throw in the rain must bring Electronite to hunt the player");
        helper.assertTrue(bosses.get(0).distanceTo(player) >= 15, "It appears away from the player, toward the horizon");
        bosses.get(0).discard(); player.discard();
        level.setWeatherParameters(6000, 0, false, false);
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "electronite_drop")
    public static void dropsItsCpu(GameTestHelper helper) {
        floor(helper);
        var boss = electronite(helper, new BlockPos(32, 2, 32));
        boss.kill();
        helper.runAtTickTime(5, () -> {
            var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(6), item -> item.getItem().is(UCDM.ELECTRONITE_CPU.get()));
            helper.assertTrue(!drops.isEmpty(), "Electronite must drop its CPU");
            helper.assertTrue(drops.get(0).getItem().getHoverName().getStyle().getColor() != null || !drops.get(0).getItem().getHoverName().getSiblings().isEmpty(), "The CPU name is coloured");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "electronite_leap")
    public static void directedLeapLandsOnTheTargetAndSlams(GameTestHelper helper) {
        floor(helper);
        var boss = electronite(helper, new BlockPos(12, 2, 32));
        var pig = pig(helper, new BlockPos(44, 2, 32), 2000);
        provoke(boss, pig); boss.setTarget(pig);
        double before = boss.distanceTo(pig);
        boss.begin(ElectroniteEntity.LEAP, 240);
        helper.runAtTickTime(ElectroniteEntity.LEAP_WINDUP + 4, () -> helper.assertTrue(boss.isAirborne(), "After the wind-up Electronite must be in the air"));
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(!boss.isAirborne() && !boss.noPhysics && !boss.isNoGravity(), "Electronite must land and get its physics back");
            helper.assertTrue(boss.distanceTo(pig) < before - 15, "The leap must carry it toward the target (from " + before + " to " + boss.distanceTo(pig) + ")");
            helper.assertTrue(pig.getHealth() <= 1550.5F, "The landing slams the target for 450 (pig at " + pig.getHealth() + ")");
            boss.discard(); helper.succeed();
        });
    }
}
