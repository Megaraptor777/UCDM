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
    /** One that no blow moves from its place. */
    private static Pig rooted(GameTestHelper helper, BlockPos pos, float health) { Pig pig = pig(helper, pos, health); pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return pig; }
    private static void floor(GameTestHelper helper) {
        for (int x = 4; x <= 60; x++) for (int z = 12; z <= 52; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    /** A wall three blocks thick costs him swipes of one arm on the move, never a blow that roots him to the spot. */
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "scathrax_wall")
    public static void opensHisWayWithoutStopping(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        for (int x = 1; x < 63; x++) for (int y = 2; y < 14; y++) for (int z = 36; z <= 38; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        var boss = scathrax(helper, new BlockPos(32, 2, 32)); boss.setNoAi(false);
        var pig = pig(helper, new BlockPos(32, 2, 56), 60);   
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", pig.getUUID());   // it hurt him: he forgets whoever he has never seen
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

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "scathrax_attributes")
    public static void attributesImmunitiesAndFamily(GameTestHelper helper) {
        var boss = scathrax(helper, new BlockPos(32, 2, 32));
        var vankyu = helper.spawn(UCDM.VANKYU.get(), new BlockPos(44, 2, 32)); vankyu.setNoAi(true);
        helper.assertTrue(boss.getMaxHealth() == 1100 && boss.getHealth() == 1100 && boss.getArmorValue() == 10, "Scathrax requires 1100 health and 10 armor");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 22 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == ScathraxEntity.SPEED
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Scathrax attributes");
        helper.assertTrue(boss.getBbHeight() < vankyu.getBbHeight() && boss.getBbHeight() > vankyu.getBbHeight() * 0.85F, "Scathrax is just a little smaller than Vankyu");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.onFire(), 100)
                && !boss.hurt(sources.explosion(null, null), 100) && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)),
                "Scathrax must ignore fire, explosions, falls, cacti and potions");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.PENTAGON_DEMONS && !BossTargeting.validVictim(boss, vankyu), "Scathrax is a Pentagon Demon, like Vankyu");
        helper.assertTrue(net.megonha.ucdm.Config.SCATHRAX.regeneration() > net.megonha.ucdm.Config.VANKYU.regeneration()
                && net.megonha.ucdm.Config.SCATHRAX.regeneration() > net.megonha.ucdm.Config.PENASYD.regeneration()
                && net.megonha.ucdm.Config.SCATHRAX.regeneration() > net.megonha.ucdm.Config.KAKAREKO.regeneration(), "It regenerates faster than Vankyu, Penasyd and Kakareko");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "scathrax_bond")
    public static void contaminationStealsHalfTheVictimsRegeneration(GameTestHelper helper) {
        var boss = scathrax(helper, new BlockPos(32, 2, 32));
        var pig = pig(helper, new BlockPos(38, 2, 32), 200);
        boss.harm(pig, 20);
        helper.assertTrue(pig.hasEffect(UCDM.REGENERATIVE_BOND), "Every wound applies Regenerative Bond");
        boss.setHealth(500);
        float before = pig.getHealth();
        pig.heal(10);
        helper.assertTrue(Math.abs(pig.getHealth() - before - 5) < 0.01F, "A bonded victim only gets half of it");
        helper.assertTrue(Math.abs(boss.getHealth() - 505) < 0.01F && pig.getEffect(UCDM.REGENERATIVE_BOND).getDuration() <= 100, "The stolen half heals Scathrax (" + boss.getHealth() + ")");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 170, batch = "scathrax_pools")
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
            helper.assertTrue(boss.getHealth() >= 506, "Draining the pool heals Scathrax faster than its regeneration (" + boss.getHealth() + ")");
            helper.assertTrue(pools.get(0).isRemoved() || pools.get(0).radius() < radius, "The drained pool shrinks");
        });
        helper.runAtTickTime(150, () -> { helper.assertTrue(pools.get(0).isRemoved() && boss.getHealth() >= 538 && boss.getHealth() <= 545, "Twenty in all, and it is dry (" + boss.getHealth() + ")"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "scathrax_spikes")
    public static void sixSpikesImpaleOnceAfterTheirWarning(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32));
        var pig = pig(helper, new BlockPos(34, 2, 32), 2000);
        boss.spikes(helper.getLevel(), pig);
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(BloodSpikeEntity.class, pig.getBoundingBox().inflate(16)).size() == 6, "Always six");
        helper.runAtTickTime(ScathraxEntity.SPIKE_WARNING - 2, () -> helper.assertTrue(pig.getHealth() == 2000, "0.7 s to get away"));
        helper.runAtTickTime(ScathraxEntity.SPIKE_WARNING + 25, () -> {
            helper.assertTrue(Math.abs(pig.getHealth() - 1982) < 0.1F, "However many reach it, 18 once (pig at " + pig.getHealth() + ")");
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
        helper.assertTrue(Math.abs(first.getHealth() - 1992) < 0.1F && Math.abs(second.getHealth() - 1992) < 0.1F,
                "Each palm keeps hitting its own target for 4 per pulse, ignoring invulnerability (" + first.getHealth() + ", " + second.getHealth() + ")");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "scathrax_portal")
    public static void portalReappearsNextToTheTarget(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(10, 2, 32));
        var pig = pig(helper, new BlockPos(40, 2, 32), 2000);
        boss.setTarget(pig);
        boss.begin(ScathraxEntity.PORTAL, 240);
        // Underground, the real targeting loses sight of the prey; the portal must still lead to it.
        helper.runAtTickTime(ScathraxEntity.PORTAL_SINK + 1, () -> boss.setTarget(null));
        helper.runAtTickTime(ScathraxEntity.PORTAL_SINK + 4, () -> helper.assertTrue(boss.submerged() && !boss.hurt(helper.getLevel().damageSources().magic(), 50), "Nothing reaches him inside the pool"));
        helper.runAtTickTime(ScathraxEntity.PORTAL_SINK + 18, () -> helper.assertTrue(boss.submerged() && !helper.getLevel().getEntitiesOfClass(BloodPoolEntity.class, pig.getBoundingBox().inflate(8)).isEmpty(), "The way out bubbles for a second first"));
        helper.runAtTickTime(75, () -> {
            helper.assertTrue(boss.distanceTo(pig) < 9 && !boss.noPhysics && !boss.isNoGravity() && !boss.isCasting(),
                    "Scathrax must dive into a pool and climb out right next to its target (distance " + boss.distanceTo(pig) + ")");
            boss.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(10.5, 2, 32.5))); pig.setHealth(2000); boss.setTarget(pig); boss.begin(ScathraxEntity.PORTAL, 160);
        });
        helper.runAtTickTime(150, () -> { helper.assertTrue(pig.getHealth() <= 1974.1F && pig.getHealth() >= 1972, "The second time he dives from above, for 26, and it may hurt itself falling (" + pig.getHealth() + ")"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "scathrax_slash")
    public static void wallsStopTheBloodSlash(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32));
        var pig = pig(helper, new BlockPos(32, 2, 32), 2000);
        boss.slash(helper.getLevel(), pig, false, 0);
        helper.assertTrue(Math.abs(pig.getHealth() - (2000 - 16)) < 0.5F, "A blood slash deals 16 (pig at " + pig.getHealth() + ")");
        for (int y = 2; y <= 8; y++) for (int z = 26; z <= 38; z++) helper.setBlock(new BlockPos(29, y, z), Blocks.DIRT);
        boss.slash(helper.getLevel(), pig, false, 0); helper.assertTrue(Math.abs(pig.getHealth() - 1984) < 0.5F, "Not through a wall"); helper.assertBlockPresent(Blocks.DIRT, new BlockPos(29, 6, 32));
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
            helper.assertTrue(pig.getHealth() <= 2000 - 8 + 0.5F, "Tentacles grab for 8 (pig at " + pig.getHealth() + ")");
            helper.assertTrue(pig.getDeltaMovement().horizontalDistanceSqr() < 0.01, "A seized victim is held in place");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "scathrax_spears")
    public static void spearsAreThrownAtTheTarget(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(16, 2, 32));
        var pig = rooted(helper, new BlockPos(32, 2, 32), 2000);
        boss.setTarget(pig);
        boss.begin(ScathraxEntity.SPEARS, 240);
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(Math.abs(pig.getHealth() - 1950) < 0.1F, "The five spears must hit the target (pig at " + pig.getHealth() + ")");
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

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "scathrax_summon")
    public static void killingVillagersNoLongerCallsIt(GameTestHelper helper) {
        // 0.35.0: Scathrax only comes through the Blood Pentagram (ritual/BloodPentagram); the villager streak is gone.
        floor(helper);
        var level = helper.getLevel();
        var player = player(helper, new BlockPos(32, 2, 32));
        for (int i = 0; i < 8; i++) helper.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(28 + i, 2, 26)).hurt(level.damageSources().playerAttack(player), 1000);
        helper.assertTrue(level.getEntitiesOfClass(ScathraxEntity.class, helper.getBounds().inflate(20)).isEmpty(), "Villagers killed in a row must not summon Scathrax any more");
        player.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "scathrax_cautious")
    public static void fightsFromAfarAgainstStrongerOpponents(GameTestHelper helper) {
        var boss = scathrax(helper, new BlockPos(24, 2, 32));
        var strong = pig(helper, new BlockPos(30, 2, 36), 5000); var rival = rival(helper, new BlockPos(40, 2, 40));
        var player = player(helper, new BlockPos(30, 2, 28)); player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024); player.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(2000); player.setHealth(1024);
        helper.assertTrue(!boss.outmatched(strong) && !boss.outmatched(player), "He never runs from a player, however strong, nor from a beast");
        helper.assertTrue(boss.outmatched(rival), "From a stronger boss he keeps his distance"); player.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "scathrax_drop")
    public static void dropsAFlaskOfBlackBlood(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(32, 2, 32));
        boss.kill();
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(!helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, boss.getBoundingBox().inflate(6),
                    item -> item.getItem().is(UCDM.SCATHRAX_TOTEM.get())).isEmpty(), "Scathrax must drop its flask of black blood");
            helper.succeed();
        });
    }

    // --- 0.67.0: his new body and everything it does ---
    static net.minecraft.world.entity.monster.Zombie foe(GameTestHelper helper, BlockPos pos) {
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, pos); zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000); zombie.setHealth(5000);
        zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE_BUTTON)); return zombie;
    }
    /** A boss of another kind, stronger than him, that only does what the test tells it to. */
    private static RocketTyrantEntity rival(GameTestHelper helper, BlockPos pos) {
        var rival = helper.spawn(BossUpdate.ROCKET_TYRANT.get(), pos); rival.setNoAi(true); rival.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000); rival.setHealth(5000); rival.getAttribute(Attributes.ARMOR).setBaseValue(0); return rival;
    }
    private static void face(ScathraxEntity boss, net.minecraft.world.entity.LivingEntity target) { boss.turnTo(target, 360); boss.yBodyRotO = boss.yBodyRot; }
    private static void lookAt(net.minecraft.world.entity.LivingEntity who, net.minecraft.world.phys.Vec3 at) {
        var d = at.subtract(who.getEyePosition());
        who.setYRot((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90); who.setYHeadRot(who.getYRot()); who.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "scathrax_claw")
    public static void theClawLandsWhenItGoesThrough(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32)); var pig = pig(helper, new BlockPos(28, 2, 32), 2000);
        face(boss, pig); boss.startAttack(ScathraxEntity.CLAW, pig);
        helper.onEachTick(() -> { if (boss.actingTicks() < ScathraxEntity.ATTACK_HIT[ScathraxEntity.CLAW] && boss.attack() != 0) helper.assertTrue(pig.getHealth() == 2000, "Not before the claw gets there"); });
        helper.runAtTickTime(14, () -> { helper.assertTrue(Math.abs(pig.getHealth() - (2000 - 22)) < 0.5F, "One claw is his base damage, once (pig at " + pig.getHealth() + ")"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "scathrax_wings")
    public static void theWingsThrowWhoeverIsBehindHim(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(32, 2, 32)); var front = pig(helper, new BlockPos(36, 2, 32), 2000); var back = helper.spawn(EntityType.PIG, new BlockPos(29, 2, 32));
        back.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000); back.setHealth(2000); face(boss, front); double before = boss.distanceTo(back);
        boss.startAttack(ScathraxEntity.WINGS, back);
        helper.runAtTickTime(18, () -> {
            helper.assertTrue(front.getHealth() == 2000 && back.getHealth() < 2000 && boss.distanceTo(back) > before + 1.5, "The wings beat only what is behind him, and throw it (" + front.getHealth() + ", " + back.getHealth() + ", " + before + " -> " + boss.distanceTo(back) + ")");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "scathrax_jet_once")
    public static void bothJetsOnOneBodyDrenchItOnce(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32)); var pig = pig(helper, new BlockPos(34, 2, 32), 2000); face(boss, pig);
        boss.jets(helper.getLevel(), pig);
        helper.assertTrue(Math.abs(pig.getHealth() - 1996) < 0.1F, "Two jets, four a pulse between them (pig at " + pig.getHealth() + ")");
        pig.setPos(pig.getX(), pig.getY(), pig.getZ() + 6);   // it darts aside: the jets lag behind
        boss.jets(helper.getLevel(), pig);
        helper.assertTrue(Math.abs(pig.getHealth() - 1996) < 0.1F, "Whoever crosses them gets out (pig at " + pig.getHealth() + ")");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "scathrax_wash")
    public static void waterWashesTheBloodOff(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32)); var dry = pig(helper, new BlockPos(40, 2, 28), 2000); var washed = pig(helper, new BlockPos(40, 2, 36), 2000);
        for (int x = 39; x <= 41; x++) for (int z = 35; z <= 37; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        helper.setBlock(new BlockPos(40, 2, 36), Blocks.WATER); for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) helper.setBlock(new BlockPos(40, 2, 36).relative(d), Blocks.STONE);
        helper.runAtTickTime(3, () -> { boss.harm(dry, 5); boss.harm(washed, 5); helper.assertTrue(dry.hasEffect(UCDM.REGENERATIVE_BOND) && washed.hasEffect(UCDM.REGENERATIVE_BOND), "Both are defiled"); });
        helper.runAtTickTime(16, () -> { helper.assertTrue(dry.hasEffect(UCDM.REGENERATIVE_BOND) && !washed.hasEffect(UCDM.REGENERATIVE_BOND), "Only water washes the black blood off"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "scathrax_cut")
    public static void tentaclesCanBeCutByAnyone(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(20, 2, 32)); var pig = pig(helper, new BlockPos(36, 2, 32), 2000); var friend = foe(helper, new BlockPos(50, 2, 32));
        boss.tentacles(helper.getLevel(), pig);
        helper.runAtTickTime(BloodTentacleEntity.LATCH + 6, () -> {
            var mine = helper.getLevel().getEntitiesOfClass(BloodTentacleEntity.class, pig.getBoundingBox().inflate(14), t -> t.grips(pig));
            helper.assertTrue(!mine.isEmpty(), "It is held");
            for (var tentacle : mine) {
                var part = tentacle.getParts()[3];
                helper.assertTrue(!part.hurt(boss.damageSources().mobAttack(boss), 100) && !tentacle.isRemoved(), "Not by its own master");
                helper.assertTrue(part.isPickable() && part.hurt(friend.damageSources().mobAttack(friend), 12) && !tentacle.isRemoved(), "One blow of a good sword does not cut it");
                part.hurt(friend.damageSources().mobAttack(friend), 12); helper.assertTrue(tentacle.isRemoved(), "Two do");
            }
            helper.assertTrue(!boss.tactics.gripped(pig), "It is free"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "scathrax_heart")
    public static void theHeartHurtsTwiceAndBreaksHimOff(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32)); var far = pig(helper, new BlockPos(40, 2, 32), 5000); var foe = foe(helper, new BlockPos(28, 2, 32)); var source = foe.damageSources().mobAttack(foe);
        face(boss, far); boss.setTarget(far); boss.begin(ScathraxEntity.SPEARS, 240);
        helper.runAtTickTime(5, () -> { lookAt(foe, boss.chest()); float before = boss.getHealth(); boss.hurt(source, 5); helper.assertTrue(!boss.heartBare() && before - boss.getHealth() < 5, "The ribs are still shut"); });
        helper.runAtTickTime(17, () -> {
            helper.assertTrue(boss.heartBare(), "The ribs are open during the great skills");
            lookAt(foe, boss.position().add(0, 1, 0)); boss.invulnerableTime = 0; float before = boss.getHealth(); boss.hurt(source, 5); float body = before - boss.getHealth();
            lookAt(foe, boss.chest()); boss.invulnerableTime = 0; before = boss.getHealth(); boss.hurt(source, 5); float heart = before - boss.getHealth();
            helper.assertTrue(heart >= body * 1.95F && boss.cast() == ScathraxEntity.SPEARS, "Twice the damage, but a scratch does not break him off (" + body + ", " + heart + ")");
            boss.invulnerableTime = 0; boss.hurt(source, 60);
            helper.assertTrue(boss.cast() == ScathraxEntity.STAGGER, "A blow this hard to the heart breaks him off");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(BloodSpearEntity.class, boss.getBoundingBox().inflate(10), e -> e.isAlive()).isEmpty(), "and his spears with him"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "scathrax_cocoon")
    public static void theCocoonGivesBackOnlyToWhoeverWouldNotStop(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(32, 2, 32)); var stubborn = foe(helper, new BlockPos(28, 2, 20)); var wise = foe(helper, new BlockPos(28, 2, 44));
        boss.begin(ScathraxEntity.COCOON, 420);
        helper.runAtTickTime(20, () -> { float before = boss.getHealth(); boss.hurt(wise.damageSources().mobAttack(wise), 100); boss.hurt(stubborn.damageSources().mobAttack(stubborn), 100); helper.assertTrue(boss.getHealth() >= before, "Shut in his wings he takes nothing"); });
        helper.runAtTickTime(55, () -> boss.hurt(stubborn.damageSources().mobAttack(stubborn), 100));
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(stubborn.getHealth() <= 5000 - 14 && stubborn.getHealth() >= 5000 - 18.1F && wise.getHealth() == 5000, "Only the one who kept striking gets it back (" + stubborn.getHealth() + ", " + wise.getHealth() + ")");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "scathrax_husks")
    public static void victimsRiseForHimUpToThree(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(32, 2, 32)); var level = helper.getLevel(); var other = foe(helper, new BlockPos(32, 2, 40));
        for (int i = 0; i < 4; i++) boss.harm(pig(helper, new BlockPos(24 + i * 4, 2, 26), 5), 1000);
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(40, 2, 26)); boss.harm(cow, 1000);
        boss.raise(level);
        var husks = level.getEntitiesOfClass(BloodHuskEntity.class, boss.getBoundingBox().inflate(30));
        var pools = level.getEntitiesOfClass(BloodPoolEntity.class, boss.getBoundingBox().inflate(30), BloodPoolEntity::absorbable);
        helper.assertTrue(husks.size() == ScathraxEntity.MAX_HUSKS && pools.size() == 2, "Five died, three rise, two pools are left to drink (" + husks.size() + ", " + pools.size() + ")");
        for (var husk : husks) {
            var type = husk.victimType().orElseThrow(); helper.assertTrue(type == EntityType.PIG || type == EntityType.COW, "In the shape of whoever died");
            helper.assertTrue(Math.abs(husk.getBbHeight() - type.getHeight()) < 0.01 && husk.serves(boss), "and as big as it was");
            float before = boss.getHealth(); husk.doHurtTarget(boss); boss.hurt(husk.damageSources().mobAttack(husk), 10); helper.assertTrue(boss.getHealth() == before && !BossTargeting.validVictim(boss, husk), "They never hurt each other");
        }
        helper.assertTrue(husks.get(0).doHurtTarget(other) && other.getHealth() < 5000, "They hurt everyone else"); boss.raise(level);
        helper.assertTrue(boss.husks(level) == ScathraxEntity.MAX_HUSKS, "Never more than three"); boss.kill();
        helper.runAtTickTime(30, () -> { helper.assertTrue(level.getEntitiesOfClass(BloodHuskEntity.class, husks.get(0).getBoundingBox().inflate(40)).isEmpty(), "They melt with him"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "scathrax_drain")
    public static void heDrinksUntilItHurtsTooMuch(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32)); var pig = pig(helper, new BlockPos(28, 2, 32), 2000); var foe = foe(helper, new BlockPos(18, 2, 32));
        face(boss, pig); boss.setHealth(500); boss.setTarget(pig); boss.begin(ScathraxEntity.DRAIN, 320);
        helper.runAtTickTime(48, () -> {
            helper.assertTrue(boss.holds(pig) && pig.getY() > boss.getY() + 0.5, "Held up in his hands");
            helper.assertTrue(Math.abs(pig.getHealth() - 1988) < 0.1F && boss.getHealth() >= 500 + 12, "He drinks what it loses (" + pig.getHealth() + ", " + boss.getHealth() + ")");
            for (int i = 0; i < 3; i++) { helper.assertTrue(boss.holds(pig), "Not before the third blow"); boss.invulnerableTime = 0; boss.hurt(foe.damageSources().mobAttack(foe), 1); }
            helper.assertTrue(!boss.holds(pig) && boss.cast() == ScathraxEntity.STAGGER, "Three blows and he lets go"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "scathrax_rain")
    public static void aRoofKeepsTheBlackRainOff(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32)); var open = pig(helper, new BlockPos(36, 2, 26), 2000); var sheltered = pig(helper, new BlockPos(36, 2, 38), 2000);
        for (int x = 33; x <= 39; x++) for (int z = 35; z <= 41; z++) helper.setBlock(new BlockPos(x, 6, z), Blocks.STONE);
        for (int y = 5; helper.absolutePos(new BlockPos(0, y, 0)).getY() < helper.getLevel().getMaxBuildHeight() && y < 80; y++) helper.setBlock(new BlockPos(36, y, 26), Blocks.AIR);   // the arena has a lid
        helper.runAtTickTime(20, () -> boss.begin(ScathraxEntity.RAIN, 900));
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(boss.raining() && open.hasEffect(UCDM.REGENERATIVE_BOND) && !sheltered.hasEffect(UCDM.REGENERATIVE_BOND), "Only the one under the open sky is defiled (" + boss.raining() + ", " + open.hasEffect(UCDM.REGENERATIVE_BOND) + ", " + sheltered.hasEffect(UCDM.REGENERATIVE_BOND) + ")");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "scathrax_frenzy")
    public static void theFrenzyFeedsHimOrWithersHim(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32)); var pig = pig(helper, new BlockPos(38, 2, 32), 5000); boss.setHealth(250); boss.setTarget(pig); double speed = boss.getAttributeValue(Attributes.MOVEMENT_SPEED);
        boss.begin(ScathraxEntity.FRENZY, 1200); float[] at = new float[1];
        helper.runAtTickTime(45, () -> {
            helper.assertTrue(boss.frenzied() && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) > speed * 1.1, "Faster in his thirst");
            float before = boss.getHealth(); boss.harm(pig, 10); boss.harm(pig, 10); helper.assertTrue(Math.abs(boss.getHealth() - before - 5) < 0.1, "Each wound feeds him, twice a second at most (" + (boss.getHealth() - before) + ")");
        });
        helper.runAtTickTime(140, () -> at[0] = boss.getHealth());
        helper.runAtTickTime(240, () -> { helper.assertTrue(boss.getHealth() < at[0] - 20, "Without blood for five seconds he withers (" + at[0] + " -> " + boss.getHealth() + ")"); boss.setHealth(700); });
        helper.runAtTickTime(245, () -> { helper.assertTrue(!boss.frenzied() && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed, "Sated, he calms down"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "scathrax_scent")
    public static void heSmellsTheWoundedThroughWalls(GameTestHelper helper) {
        floor(helper);
        for (int z = 12; z <= 52; z++) for (int y = 2; y <= 16; y++) helper.setBlock(new BlockPos(32, y, z), Blocks.STONE);
        var boss = scathrax(helper, new BlockPos(22, 2, 32)); var pig = pig(helper, new BlockPos(42, 2, 32), 100);
        helper.assertTrue(!boss.hasLineOfSight(pig), "Healthy, it is hidden"); pig.setHealth(40);
        helper.assertTrue(boss.hasLineOfSight(pig) && BossTargeting.canTrack(boss, pig), "Under half its health it smells of blood"); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "scathrax_recall")
    public static void missedSpearsComeBackThroughTheirPrey(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = scathrax(helper, new BlockPos(16, 2, 32)); var pig = pig(helper, new BlockPos(38, 2, 32), 2000); face(boss, pig); boss.setTarget(pig);
        var spear = UCDM.BLOOD_SPEAR.get().create(level); spear.setup(boss, 50, false); var at = helper.absolutePos(new BlockPos(41, 6, 32)); spear.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5); level.addFreshEntity(spear);
        spear.launch(new net.minecraft.world.phys.Vec3(0, -1, 0), pig);
        helper.runAtTickTime(12, () -> { helper.assertTrue(spear.state() == BloodSpearEntity.STUCK && pig.getHealth() == 2000, "It stands in the ground (" + spear.state() + ")"); boss.begin(ScathraxEntity.RECALL, 60); });
        helper.runAtTickTime(26, () -> helper.assertTrue(spear.state() == BloodSpearEntity.CALLED && pig.getHealth() == 2000, "A thread shows its way for 0.7 s"));
        helper.runAtTickTime(65, () -> { helper.assertTrue(Math.abs(pig.getHealth() - 1950) < 0.5F && spear.isRemoved(), "Pulled back it goes through its prey once (" + pig.getHealth() + ")"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "scathrax_great")
    public static void aBlowShattersTheGreatSpear(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = scathrax(helper, new BlockPos(16, 2, 32)); var pig = pig(helper, new BlockPos(48, 2, 32), 2000); var foe = foe(helper, new BlockPos(20, 2, 36)); face(boss, pig); boss.setTarget(pig);
        boss.begin(ScathraxEntity.GREAT, 240); int thrown = Onslaught.soon(ScathraxEntity.GREAT_THROW, ScathraxEntity.MERGE_END);
        helper.runAtTickTime(thrown + 5, () -> {
            var great = level.getEntitiesOfClass(BloodSpearEntity.class, boss.getBoundingBox().inflate(30), BloodSpearEntity::isGreat);
            helper.assertTrue(great.size() == 1 && great.get(0).isPickable() && great.get(0).state() == BloodSpearEntity.FLYING, "One great spear flies");
            helper.assertTrue(great.get(0).hurt(foe.damageSources().mobAttack(foe), 1) && great.get(0).isRemoved() && boss.cast() == ScathraxEntity.STAGGER, "A well-timed blow breaks it, and him with it");
            var sageki = UCDM.SAGEKI.get().create(level); var his = UCDM.BLOOD_SPEAR.get().create(level); his.setup(sageki, 100, true); helper.assertTrue(!his.isPickable(), "Not Sageki's");
        });
        helper.runAtTickTime(thrown + 22, () -> { helper.assertTrue(pig.getHealth() == 2000, "It never arrives (" + pig.getHealth() + ")"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "scathrax_glide")
    public static void theGlideRipsThrough(GameTestHelper helper) {
        floor(helper);
        var boss = helper.spawn(UCDM.SCATHRAX.get(), new BlockPos(14, 2, 32)); var pig = pig(helper, new BlockPos(30, 2, 32), 2000); face(boss, pig); boss.setTarget(pig);
        helper.runAtTickTime(4, () -> { boss.setTarget(pig); boss.begin(ScathraxEntity.GLIDE, 200); });
        helper.runAtTickTime(4 + Onslaught.soon(ScathraxEntity.GLIDE_END, ScathraxEntity.GLIDE_START) + 4, () -> {
            helper.assertTrue(Math.abs(pig.getHealth() - 1972) < 0.1F, "The claws rip once on the way (" + pig.getHealth() + ")");
            helper.assertTrue(boss.getX() > helper.absolutePos(new BlockPos(30, 2, 32)).getX() + 2 && !boss.isNoGravity(), "and he goes on past it"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "scathrax_sidestep")
    public static void againstTheStrongerHeStepsAsideFromArrows(GameTestHelper helper) {
        floor(helper);
        var boss = helper.spawn(UCDM.SCATHRAX.get(), new BlockPos(20, 2, 32)); var foe = rival(helper, new BlockPos(42, 2, 32)); face(boss, foe); boss.setTarget(foe); boolean[] dodged = new boolean[1];
        helper.onEachTick(() -> { boss.setTarget(foe); dodged[0] |= boss.dodgeKind() != 0; });
        helper.runAtTickTime(12, () -> {
            var arrow = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), foe, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null); var way = boss.position().add(0, 3, 0).subtract(foe.getEyePosition());
            arrow.setPos(foe.getEyePosition()); arrow.setNoGravity(true); arrow.shoot(way.x, way.y, way.z, 1.6F, 0); helper.getLevel().addFreshEntity(arrow);
        });
        helper.runAtTickTime(32, () -> { helper.assertTrue(boss.isCautious() && dodged[0] && boss.getHealth() == boss.getMaxHealth(), "He sees the arrow coming (" + boss.isCautious() + ", " + dodged[0] + ", " + boss.getHealth() + ")"); helper.succeed(); });
    }

    /** A foe far stronger than him walks after him without rest and strikes whenever he is in reach: it should seldom get the chance. */
    @GameTest(template = "leap_arena", timeoutTicks = 420, batch = "scathrax_retreat")
    public static void againstTheStrongerHeKeepsOutOfReach(GameTestHelper helper) {
        for (int x = 1; x <= 62; x++) for (int z = 1; z <= 62; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        for (int i = 0; i <= 63; i++) for (int y = 1; y <= 9; y++) for (var wall : new BlockPos[]{new BlockPos(i, y, 0), new BlockPos(i, y, 63), new BlockPos(0, y, i), new BlockPos(63, y, i)}) helper.setBlock(wall, Blocks.STONE);   // a closed room, corners and all
        var boss = helper.spawn(UCDM.SCATHRAX.get(), new BlockPos(32, 2, 40)); var foe = rival(helper, new BlockPos(32, 2, 28)); boss.setTarget(foe);
        int[] near = new int[1], count = new int[1]; double[] sum = new double[1]; int[] hits = new int[1]; float[] dealt = new float[1];
        helper.onEachTick(() -> {
            if (count[0]++ < 10) return;
            boss.setTarget(foe); foe.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            var way = boss.position().subtract(foe.position()).multiply(1, 0, 1); double distance = way.horizontalDistance(); sum[0] += distance;
            if (distance > 2.5) foe.setPos(foe.position().add(way.normalize().scale(0.23)));   // a running player goes 0.28
            if (distance < 4.5 && boss.cast() != ScathraxEntity.PORTAL) { near[0]++; if (count[0] % 12 == 0 && boss.hurt(foe.damageSources().mobAttack(foe), 10)) hits[0]++; }
            dealt[0] = 5000 - foe.getHealth();
        });
        helper.runAtTickTime(400, () -> {
            double mean = sum[0] / (count[0] - 10); String all = String.format("mean %.1f, in reach %d ticks of %d, hits %d, dealt %.0f", mean, near[0], count[0] - 10, hits[0], dealt[0]); com.mojang.logging.LogUtils.getLogger().info("[scathrax retreat] {}", all);
            helper.assertTrue(mean > 8 && near[0] < 60, "He keeps away from it: " + all); helper.assertTrue(dealt[0] >= 25, "and still fights it: " + all); helper.succeed();
        });
    }

    // --- 0.100.0: the order of the fight and what he learnt ---
    /** Free to fight, already in the middle of it. */
    private static ScathraxEntity fighter(GameTestHelper helper, BlockPos pos, net.minecraft.world.entity.LivingEntity prey) {
        var boss = helper.spawn(UCDM.SCATHRAX.get(), pos); boss.getPersistentData().putUUID("UcdmRevealedAggressor", prey.getUUID()); boss.setTarget(prey); boss.globalCooldown = 0; face(boss, prey); return boss;
    }
    @GameTest(template = "leap_arena", timeoutTicks = 900, batch = "scathrax_order")
    public static void heFightsInAFixedOrder(GameTestHelper helper) {
        floor(helper);
        var pig = pig(helper, new BlockPos(36, 2, 32), 100000); var boss = fighter(helper, new BlockPos(28, 2, 32), pig); var seen = new java.util.ArrayList<Integer>(); int[] blows = new int[1], last = new int[3];
        helper.onEachTick(() -> {
            pig.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(36.5, 2, 32.5))); boss.setTarget(pig);
            if (boss.cast() != last[0]) { last[0] = boss.cast(); if (last[0] != 0) seen.add(last[0]); }
            if (boss.attack() != 0 && seen.isEmpty() && (boss.attack() != last[1] || boss.actingTicks() < last[2])) blows[0]++;   // one right after the other
            last[1] = boss.attack(); last[2] = boss.actingTicks();
        });
        helper.succeedWhen(() -> {
            var order = seen.stream().filter(skill -> skill != ScathraxEntity.RECALL).toList();   // only if some spear missed
            helper.assertTrue(order.size() >= 6, "Seen so far " + seen);
            helper.assertTrue(blows[0] == 5 && order.subList(0, 6).equals(java.util.List.of(ScathraxEntity.SPIKES, ScathraxEntity.SLASH, ScathraxEntity.REST, ScathraxEntity.SPEARS, ScathraxEntity.DUEL, ScathraxEntity.REST)), "Five blows, then in order: " + blows[0] + " " + seen);
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "scathrax_thresholds")
    public static void hisHealthCallsForMore(GameTestHelper helper) {
        floor(helper);
        var pig = pig(helper, new BlockPos(48, 2, 32), 100000); var boss = fighter(helper, new BlockPos(32, 2, 32), pig); boss.setHealth(760);
        helper.runAtTickTime(6, () -> { helper.assertTrue(boss.wounded(), "Under 70% he uses all he knows"); boss.setHealth(430); boss.globalCooldown = 0; });
        helper.runAtTickTime(40, () -> { helper.assertTrue(boss.cast() == ScathraxEntity.TIDE, "Under 40% the tide (" + boss.cast() + ")"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "scathrax_rest")
    public static void restingHisHeartIsBare(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(24, 2, 32)); var foe = foe(helper, new BlockPos(28, 2, 32)); face(boss, foe); boss.begin(ScathraxEntity.REST, 0);
        helper.runAtTickTime(20, () -> {
            lookAt(foe, boss.chest()); float before = boss.getHealth(); boss.hurt(foe.damageSources().mobAttack(foe), 100); float heart = before - boss.getHealth();
            lookAt(foe, boss.position()); boss.invulnerableTime = 0; before = boss.getHealth(); boss.hurt(foe.damageSources().mobAttack(foe), 100);
            helper.assertTrue(heart > (before - boss.getHealth()) * 1.9F && boss.cast() == ScathraxEntity.REST, "Twice, and he goes on resting (" + heart + ")");
        });
        helper.runAtTickTime(64, () -> { helper.assertTrue(!boss.isCasting(), "For three seconds"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 320, batch = "scathrax_duel")
    public static void theDuelCanBeParried(GameTestHelper helper) {
        floor(helper); boolean[] parries = {false}; int[] turned = {-1};
        var boss = scathrax(helper, new BlockPos(24, 2, 32)); var pig = rooted(helper, new BlockPos(29, 2, 32), 2000); face(boss, pig); boss.setNoAi(false); boss.setTarget(pig); boss.begin(ScathraxEntity.DUEL, 0);
        helper.onEachTick(() -> {
            boss.setTarget(pig); boss.globalCooldown = 1000; int lunge = boss.shining(); if (!parries[0] || lunge < 0 || lunge == turned[0]) return;
            turned[0] = lunge; boss.invulnerableTime = 0; boss.getParts()[1].hurt(pig.damageSources().mobAttack(pig), 1);
        });   // only the duel, and he steps in as he lunges
        helper.runAtTickTime(82, () -> {
            helper.assertTrue(Math.abs(pig.getHealth() - 1934) < 0.1F && !boss.isCasting(), "Three lunges of 22 (" + pig.getHealth() + ")");
            boss.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(24.5, 2, 32.5))); pig.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(29.5, 2, 32.5))); pig.setDeltaMovement(0, 0, 0); pig.setHealth(2000); boss.setTarget(pig); face(boss, pig); boss.begin(ScathraxEntity.DUEL, 0); parries[0] = true;
        });
        helper.runAtTickTime(82 + 78, () -> { helper.assertTrue(pig.getHealth() == 2000 && turned[0] == 2 && boss.cast() == ScathraxEntity.STAGGER, "Each one turned aside, and the last opens him (" + pig.getHealth() + ", " + boss.cast() + ")"); });
        helper.runAtTickTime(82 + 76 + 44, () -> { helper.assertTrue(!boss.isCasting(), "For two seconds"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "scathrax_map")
    public static void theMapBurstsOnlyAlongItsVeins(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(20, 2, 32)); var level = helper.getLevel(); var on = pig(helper, new BlockPos(36, 2, 32), 2000); var off = pig(helper, new BlockPos(38, 2, 34), 2000);
        var map = ScathraxSpellEntity.cast(level, UCDM.BLOOD_MAP.get(), boss, on.position(), 60); map.sky(1, 40);
        double[] gap = null; for (double x = -6; x <= 6 && gap == null; x += 0.5) for (double z = -6; z <= 6; z += 0.5) if (map.toVein(map.getX() + x, map.getZ() + z) > 1.6) { gap = new double[]{x, z}; break; }
        off.setPos(map.getX() + gap[0], map.getY(), map.getZ() + gap[1]);
        helper.assertTrue(map.toVein(on.getX(), on.getZ()) < 0.3, "It crosses where its prey stood");
        for (int sky = 0; sky < 3; sky++) { map.sky(sky, 77); helper.assertTrue(map.toVein(map.getX(), map.getZ()) < 0.3, "Every one of them does: " + sky); } map.sky(1, 40);
        helper.runAtTickTime(BloodMapEntity.BURST - 2, () -> helper.assertTrue(on.getHealth() == 2000, "A second first"));
        helper.runAtTickTime(BloodMapEntity.BURST + 8, () -> { helper.assertTrue(Math.abs(on.getHealth() - 1982) < 0.1F && off.getHealth() == 2000, "18 on a vein, nothing between them (" + on.getHealth() + ", " + off.getHealth() + ")"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 240, batch = "scathrax_panic")
    public static void panicPunishesWhoeverRuns(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(32, 2, 46)); var pig = pig(helper, new BlockPos(16, 2, 24), 2000); boss.setTarget(pig); int[] tick = new int[1]; double[] pace = {0.3}; float[] most = new float[1];
        helper.onEachTick(() -> { if (tick[0]++ < 5) return; pig.setPos(pig.getX() + pace[0], pig.getY(), pig.getZ()); most[0] = Math.max(most[0], boss.fear()); });
        helper.runAtTickTime(12, () -> { boss.frighten(pig); helper.assertTrue(boss.frightens(pig) && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) < ScathraxEntity.SPEED * 0.5, "He only walks after it"); });
        helper.runAtTickTime(50, () -> { helper.assertTrue(Math.abs(pig.getHealth() - 1984) < 0.1F, "Running, its heart gives out once: 16 (" + pig.getHealth() + ")"); boss.frighten(pig); pace[0] = 0.12; most[0] = 0; });
        helper.runAtTickTime(140, () -> helper.assertTrue(Math.abs(pig.getHealth() - 1984) < 0.1F && boss.fear() == 0 && most[0] < 0.6F, "Walking, it calms down (" + pig.getHealth() + ", " + most[0] + ")"));
        helper.runAtTickTime(160, () -> { helper.assertTrue(!boss.panicking() && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == ScathraxEntity.SPEED, "Five seconds"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "scathrax_wound")
    public static void everyDropTurnsIntoASpike(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(16, 2, 32)); var still = pig(helper, new BlockPos(24, 2, 32), 2000); face(boss, still); boss.openWound(helper.getLevel(), still); int[] tick = new int[1]; double[] pace = new double[1];
        helper.onEachTick(() -> { tick[0]++; if (pace[0] > 0) still.setPos(still.getX() + pace[0], still.getY(), still.getZ()); });
        helper.runAtTickTime(28, () -> helper.assertTrue(still.getHealth() == 2000, "A second and a half for each drop"));
        helper.runAtTickTime(75, () -> { helper.assertTrue(still.getHealth() < 2000 && still.getHealth() >= 1960, "Standing still, ten a second at most (" + still.getHealth() + ")"); });
        helper.runAtTickTime(150, () -> { still.setHealth(2000); boss.openWound(helper.getLevel(), still); pace[0] = 0.2; });
        helper.runAtTickTime(196, () -> { helper.assertTrue(still.getHealth() == 2000, "Walking on, none of them catches it (" + still.getHealth() + ")"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 340, batch = "scathrax_toast")
    public static void theCupIsDrunkOrBroken(GameTestHelper helper) {
        floor(helper);
        var boss = scathrax(helper, new BlockPos(32, 2, 32)); var foe = foe(helper, new BlockPos(38, 2, 32)); face(boss, foe); boss.setTarget(foe); boss.setHealth(600); boss.begin(ScathraxEntity.TOAST, 0); float[] before = new float[1]; var source = foe.damageSources().mobAttack(foe);
        helper.runAtTickTime(ScathraxEntity.TOAST_FULL + 6, () -> before[0] = boss.getHealth());
        helper.runAtTickTime(ScathraxEntity.TOAST_DRUNK + 3, () -> helper.assertTrue(boss.getHealth() - before[0] >= 80 && boss.getHealth() - before[0] < 90, "Full, it heals 80 (" + (boss.getHealth() - before[0]) + ")"));
        helper.runAtTickTime(170, () -> { boss.setTarget(foe); boss.begin(ScathraxEntity.TOAST, 0); });
        for (int i = 0; i < 3; i++) { int blow = i; helper.runAtTickTime(195 + i * 12, () -> { var cup = boss.getParts()[2]; helper.assertTrue(cup.getY() > boss.getY() + 2 && cup.getY() < boss.getY() + 3.9 && cup.isPickable() && boss.cast() == ScathraxEntity.TOAST, "It is there to be struck, within reach of a sword, blow " + blow + " (" + (cup.getY() - boss.getY()) + ")"); float health = boss.getHealth(); helper.assertTrue(cup.hurt(source, 1) && boss.getHealth() == health, "The cup takes it, not him"); before[0] = health; }); }
        helper.runAtTickTime(222, () -> { helper.assertTrue(boss.cast() == ScathraxEntity.STAGGER, "Three blows break it"); });
        helper.runAtTickTime(330, () -> { helper.assertTrue(boss.getHealth() < before[0] + 30, "and he drinks nothing"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 330, batch = "scathrax_swarm")
    public static void strikingTheBatWithHisHeartBringsHimBack(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = scathrax(helper, new BlockPos(24, 2, 32)); var foe = foe(helper, new BlockPos(34, 2, 32)); face(boss, foe); boss.setTarget(foe); boss.begin(ScathraxEntity.SWARM, 0);
        helper.runAtTickTime(50, () -> {
            var bats = level.getEntitiesOfClass(BloodBatEntity.class, foe.getBoundingBox().inflate(30)); helper.assertTrue(bats.size() == 8 && bats.stream().filter(BloodBatEntity::heart).count() == 1, "Eight, one with his heart (" + bats.size() + ")");
            helper.assertTrue(boss.scattered() && !boss.isPickable() && !boss.hurt(foe.damageSources().mobAttack(foe), 50), "There is nobody to strike");
        });
        helper.runAtTickTime(120, () -> {
            helper.assertTrue(foe.getHealth() < 5000 && foe.getHealth() > 5000 - 90, "They bite (" + foe.getHealth() + ")");
            var heart = level.getEntitiesOfClass(BloodBatEntity.class, foe.getBoundingBox().inflate(30), BloodBatEntity::heart).getFirst(); var at = heart.position(); helper.assertTrue(heart.distanceTo(foe) < 9 && heart.getY() < foe.getY() + 3.2, "Within reach of a sword");
            helper.assertTrue(heart.hurt(foe.damageSources().mobAttack(foe), 1) && boss.cast() == ScathraxEntity.STAGGER && !boss.isNoGravity() && boss.position().subtract(at).horizontalDistance() < 4, "It is him again, dazed");
            helper.assertTrue(level.getEntitiesOfClass(BloodBatEntity.class, foe.getBoundingBox().inflate(30), bat -> !bat.isRemoved()).isEmpty(), "and no bat is left");
        });
        helper.runAtTickTime(180, () -> { boss.setTarget(foe); boss.begin(ScathraxEntity.SWARM, 0); });
        helper.runAtTickTime(180 + 145, () -> { helper.assertTrue(!boss.scattered() && !boss.noPhysics && boss.cast() == ScathraxEntity.UNFOLD, "Left alone he comes together after six seconds (" + boss.cast() + ")"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 330, batch = "scathrax_transfusion")
    public static void theThreadSnapsOrIsCut(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = scathrax(helper, new BlockPos(24, 2, 32)); var pig = pig(helper, new BlockPos(29, 2, 32), 2000); face(boss, pig); boss.setTarget(pig); boss.setHealth(600); boss.begin(ScathraxEntity.TRANSFUSION, 0); float[] at = new float[1];
        helper.runAtTickTime(ScathraxEntity.THREAD_AT + 45, () -> {
            helper.assertTrue(Math.abs(pig.getHealth() - 1988) < 0.1F && boss.getHealth() >= 612, "Three every half second, from it to him (" + pig.getHealth() + ", " + boss.getHealth() + ")"); pig.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(37.5, 2, 32.5))); });
        helper.runAtTickTime(80, () -> { helper.assertTrue(!boss.isCasting() && pig.getHealth() >= 1984.9F, "Twelve blocks away it snaps (" + pig.getHealth() + ")"); pig.setPos(helper.absoluteVec(new net.minecraft.world.phys.Vec3(29.5, 2, 32.5))); boss.setTarget(pig); boss.begin(ScathraxEntity.TRANSFUSION, 0); });
        helper.runAtTickTime(105, () -> {
            var thread = level.getEntitiesOfClass(BloodThreadEntity.class, pig.getBoundingBox().inflate(6)).getFirst(); helper.assertTrue(thread.getParts()[1].isPickable() && thread.getParts()[1].distanceTo(pig) < 4.5, "Within reach");
            helper.assertTrue(!thread.getParts()[1].hurt(boss.damageSources().mobAttack(boss), 9) && thread.getParts()[1].hurt(pig.damageSources().mobAttack(pig), 1) && thread.isRemoved(), "One blow cuts it"); at[0] = pig.getHealth(); });
        helper.runAtTickTime(140, () -> { helper.assertTrue(!boss.isCasting() && pig.getHealth() == at[0], "and that is the end of it"); pig.setHealth(2000); boss.setTarget(pig); boss.begin(ScathraxEntity.TRANSFUSION, 0); });
        helper.runAtTickTime(140 + 142, () -> { helper.assertTrue(Math.abs(pig.getHealth() - 1964) < 0.1F, "Left alone it takes 36 (" + pig.getHealth() + ")"); helper.succeed(); });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 330, batch = "scathrax_tide")
    public static void theTideIsEscapedOnItsColumns(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = scathrax(helper, new BlockPos(32, 2, 32)); var low = pig(helper, new BlockPos(40, 2, 32), 2000); var high = pig(helper, new BlockPos(32, 2, 44), 2000); boss.setTarget(low); boss.begin(ScathraxEntity.TIDE, 0); var stood = new BloodColumnEntity[1]; int[] left = new int[1];
        helper.onEachTick(() -> {   // from one to the next, always the one that will last longest of those beside it
            if (stood[0] == null) return; var column = stood[0]; high.setPos(column.getX(), column.getBoundingBox().maxY, column.getZ()); high.setDeltaMovement(0, 0, 0);
        });
        helper.runAtTickTime(50, () -> {
            var columns = level.getEntitiesOfClass(BloodColumnEntity.class, boss.getBoundingBox().inflate(8)); columns.sort(java.util.Comparator.comparingInt(BloodColumnEntity::melts)); helper.assertTrue(columns.size() == BloodTideEntity.COLUMNS && low.getHealth() == 2000, "Six columns before it is up (" + columns.size() + ")");
            helper.assertTrue(columns.getFirst().canBeCollidedWith() && columns.getFirst().getBoundingBox().maxY - boss.getY() > 1 && columns.getFirst().getBoundingBox().maxY - boss.getY() < 1.25, "One jump high"); stood[0] = columns.getLast();
        });
        helper.runAtTickTime(20 + BloodTideEntity.GATHER + 105, () -> { left[0] = level.getEntitiesOfClass(BloodColumnEntity.class, boss.getBoundingBox().inflate(8), column -> column.tickCount < column.melts()).size(); helper.assertTrue(left[0] >= 2 && left[0] <= 5, "They melt one by one (" + left[0] + ")"); });
        helper.runAtTickTime(290, () -> {
            helper.assertTrue(low.getHealth() <= 2000 - 76 && low.getHealth() >= 2000 - 84, "Four every half second in it (" + low.getHealth() + ")"); helper.assertTrue(high.getHealth() == 2000, "Nothing above it (" + high.getHealth() + ")");
            helper.assertTrue(!boss.isCasting() && level.getEntitiesOfClass(BloodTideEntity.class, boss.getBoundingBox().inflate(8)).isEmpty() && level.getEntitiesOfClass(BloodColumnEntity.class, boss.getBoundingBox().inflate(8)).isEmpty(), "Nothing is left of it"); helper.succeed();
        });
    }
}
