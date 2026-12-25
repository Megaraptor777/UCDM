package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class GaiaGameTests {
    private static MaterNaturaGaiaEntity gaia(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.GAIA.get(), pos); boss.setNoAi(true); return boss;
    }
    private static ServerPlayer player(GameTestHelper helper, BlockPos pos) {
        // Vanilla's mock server player always reports isCreative() == true; use a real survival player on an embedded connection.
        var level = helper.getLevel();
        var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "gaia-test-player");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        NetworkRegistry.configureMockConnection(player.connection.getConnection());
        player.setGameMode(GameType.SURVIVAL); player.setNoGravity(true);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000); player.setHealth(2000);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(pos))); return player;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos) {
        Pig animal = helper.spawnWithNoFreeWill(EntityType.PIG, pos); animal.setNoGravity(true); return animal;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "gaia_attributes")
    public static void gaiaAttributesFireWeaknessAndShield(GameTestHelper helper) {
        var boss = gaia(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 6000 && boss.getHealth() == 6000 && boss.getArmorValue() == 50, "Gaia requires 6000 health and 50 armor");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 500 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.4
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Gaia attributes");
        helper.assertTrue(boss.isNoGravity() && Math.abs(boss.getBbWidth() - 3.6) < 0.001 && Math.abs(boss.getBbHeight() - 12.6) < 0.001, "Gaia must fly and have scaled collision");
        helper.assertTrue(!boss.hurt(boss.damageSources().fall(), 100) && !boss.hurt(boss.damageSources().cactus(), 100)
                && !boss.hurt(boss.damageSources().mobAttack(boss), 100), "Gaia immunities failed");
        helper.assertTrue(!boss.addEffect(new MobEffectInstance(MobEffects.POISON, 200)), "Gaia must reject potion effects");
        var animal = pig(helper, new BlockPos(35, 2, 32));
        helper.assertTrue(!BossTargeting.validVictim(boss, animal) && !boss.doHurtTarget(animal), "Gaia must not attack animals");
        boss.hurt(boss.damageSources().magic(), 100);
        helper.assertTrue(boss.getHealth() == 5900, "Unburned Gaia must take normal magic damage");
        boss.setHealth(6000); boss.invulnerableTime = 0; boss.igniteForSeconds(5);
        boss.hurt(boss.damageSources().magic(), 100);
        helper.assertTrue(boss.getHealth() == 5800, "Burning Gaia must take double damage");
        boss.clearFire(); boss.activateShield(40);
        helper.assertTrue(boss.getTeamColor() == 0xFFE05C && !boss.hurt(boss.damageSources().magic(), 1000), "Shield must glow yellow and prevent damage");
        helper.runAtTickTime(42, () -> {
            helper.assertTrue(!boss.isShielded() && boss.hurt(boss.damageSources().magic(), 10), "Natural shield must expire");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "gaia_ultra")
    public static void ultraRegenerationHealsSixTimesFasterWhileStationary(GameTestHelper helper) {
        var boss = gaia(helper, new BlockPos(32, 2, 32));
        var target = player(helper, new BlockPos(48, 2, 32));
        boss.setHealth(3000); boss.setTarget(target);
        Vec3 start = boss.position(); boss.begin(MaterNaturaGaiaEntity.ULTRA, 500);
        helper.runAtTickTime(22, () -> helper.assertTrue(boss.getHealth() == 3020, "Advanced regeneration must heal 20 per second before ultra activates"));
        helper.runAtTickTime(62, () -> {
            helper.assertTrue(boss.getHealth() == 3260 && boss.position().distanceToSqr(start) < 0.001, "Ultra must heal 120 per second while Gaia remains stationary");
            target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "gaia_visibility")
    public static void gaiaRevealsOnlyAnAttackerBehindWallsAndSavesIt(GameTestHelper helper) {
        var boss = gaia(helper, new BlockPos(20, 2, 32));
        var target = player(helper, new BlockPos(36, 2, 32));
        for (int y = 1; y <= 20; y++) for (int z = 26; z <= 38; z++) helper.setBlock(new BlockPos(28, y, z), Blocks.OBSIDIAN);
        helper.assertTrue(!boss.hasLineOfSight(target) && !BossTargeting.canTrack(boss, target), "Gaia must not naturally see through walls");
        helper.assertTrue(boss.hurt(boss.damageSources().mobAttack(target), 100), "Player attack must damage Gaia");
        helper.assertTrue(boss.getTarget() == target && boss.hasLineOfSight(target), "Being hit must reveal the player through walls");
        boss.setNoAi(false); BossTargeting.validateCurrent(boss); boss.setNoAi(true);
        helper.assertTrue(boss.getTarget() == target, "Gaia must keep tracking her aggressor");
        CompoundTag save = boss.saveWithoutId(new CompoundTag());
        var loaded = UCDM.GAIA.get().create(helper.getLevel()); loaded.load(save);
        helper.assertTrue(loaded.hasLineOfSight(target), "Aggressor revelation must survive entity save/load");
        target.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "gaia_solar")
    public static void solarRayContinuouslyDamagesPlayersAndStopsAtBedrock(GameTestHelper helper) {
        var boss = gaia(helper, new BlockPos(32, 2, 32));
        var target = player(helper, new BlockPos(52, 2, 32));
        var animal = pig(helper, new BlockPos(52, 2, 35));
        helper.runAtTickTime(65, () -> {
            boss.faceTarget(target);
            Vec3 origin = boss.getHeadEmitterPosition(1);
            BlockPos testOrigin = helper.absolutePos(BlockPos.ZERO);
            BlockPos weakBlock = BlockPos.containing(origin.lerp(target.getEyePosition(), 0.45)).subtract(testOrigin);
            BlockPos obstruction = BlockPos.containing(origin.lerp(target.getEyePosition(), 0.75)).subtract(testOrigin);
            helper.setBlock(weakBlock, Blocks.STONE);
            boss.solarRay(helper.getLevel(), target); boss.solarRay(helper.getLevel(), target);
            helper.assertTrue(target.getHealth() == 1960 && target.isOnFire(), "Two solar pulses must deal 40 damage ignoring invulnerability and ignite the player: health=" + target.getHealth());
            helper.assertBlockNotPresent(Blocks.STONE, weakBlock);
            helper.assertTrue(animal.getHealth() == animal.getMaxHealth(), "Solar ray must not damage animals");
            helper.setBlock(obstruction, Blocks.BEDROCK);
            boss.solarRay(helper.getLevel(), target);
            helper.assertTrue(target.getHealth() == 1960, "An indestructible obstruction must stop solar damage");
            helper.assertBlockPresent(Blocks.BEDROCK, obstruction);
            target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "gaia_solar_near")
    public static void solarRayReachesWhoeverStandsUnderHer(GameTestHelper helper) {
        var boss = gaia(helper, new BlockPos(32, 2, 32));
        var target = player(helper, new BlockPos(33, 2, 32));
        helper.runAtTickTime(65, () -> {
            boss.solarRay(helper.getLevel(), target); boss.solarRay(helper.getLevel(), target);
            helper.assertTrue(target.getHealth() == 1960, "Two solar pulses must deal 40 damage to someone between her paws: health=" + target.getHealth());
            target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "gaia_floral")
    public static void floralBombPoisonsPlayerAndCreatesVegetationWithoutHarmingAnimals(GameTestHelper helper) {
        for (int x = 24; x <= 48; x++) for (int z = 24; z <= 48; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OBSIDIAN);
        var boss = gaia(helper, new BlockPos(20, 2, 32));
        var target = player(helper, new BlockPos(36, 2, 32));
        var animal = pig(helper, new BlockPos(37, 2, 32));
        helper.runAtTickTime(65, () -> {
            var bomb = helper.spawn(UCDM.FLORAL_BOMB.get(), new BlockPos(36, 3, 32)); bomb.setOwner(boss);
            bomb.impact(helper.getLevel());
            helper.assertTrue(target.getHealth() == 1600 && target.hasEffect(MobEffects.POISON), "Floral explosion must deal 400 and poison the player");
            helper.assertTrue(animal.getHealth() == animal.getMaxHealth() && boss.getHealth() == 6000, "Floral explosion must not harm animals or Gaia");
            int moss = 0, flowers = 0;
            for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(28, 1, 24), new BlockPos(44, 3, 40))) {
                var state = helper.getBlockState(pos);
                if (state.is(Blocks.MOSS_BLOCK)) moss++;
                if (state.is(Blocks.DANDELION) || state.is(Blocks.POPPY) || state.is(Blocks.ALLIUM) || state.is(Blocks.SHORT_GRASS)) flowers++;
            }
            helper.assertTrue(moss > 0 && flowers > 0, "Floral impact must leave moss and vegetation");
            target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "gaia_flight")
    public static void supersonicFlightAvoidsObstaclesAndPreservesGround(GameTestHelper helper) {
        var boss = gaia(helper, new BlockPos(12, 2, 32));
        var target = player(helper, new BlockPos(52, 2, 32)); boss.setTarget(target);
        for (int y = 2; y <= 18; y++) for (int z = 29; z <= 35; z++) helper.setBlock(new BlockPos(24, y, z), Blocks.OBSIDIAN);
        helper.setBlock(new BlockPos(24, 1, 32), Blocks.BEDROCK);
        double start = boss.getX(); boss.begin(MaterNaturaGaiaEntity.SUPERSONIC, 180);
        helper.runAtTickTime(75, () -> {
            helper.assertTrue(boss.getX() > start + 30 && boss.distanceTo(target) < 8, "Supersonic flight must catch the player by flying around obstacles");
            helper.assertBlockPresent(Blocks.OBSIDIAN, new BlockPos(24, 6, 32));
            helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(24, 1, 32));
            target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 150, batch = "gaia_camouflage")
    public static void adaptiveCamouflageTurnsGaiaInvisibleTemporarily(GameTestHelper helper) {
        var boss = gaia(helper, new BlockPos(32, 2, 32));
        var target = player(helper, new BlockPos(48, 2, 32)); boss.setTarget(target);
        boss.begin(MaterNaturaGaiaEntity.CAMOUFLAGE, 300);
        helper.runAtTickTime(22, () -> helper.assertTrue(boss.isInvisible(), "Camouflage must hide Gaia"));
        helper.runAtTickTime(125, () -> { helper.assertTrue(!boss.isInvisible(), "Camouflage must expire after five seconds"); target.discard(); helper.succeed(); });
    }

    @GameTest(template = "large_aoe", timeoutTicks = 20, batch = "gaia_aura")
    public static void conceptualNatureBreedsAnimalsAndSpreadsGrassAndFlowers(GameTestHelper helper) {
        for (int x = 32; x <= 56; x++) for (int z = 28; z <= 52; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.DIRT);
        var first = pig(helper, new BlockPos(43, 2, 40)); var second = pig(helper, new BlockPos(44, 2, 40));
        NatureGrowth.aura(helper.getLevel(), helper.absolutePos(new BlockPos(40, 2, 40)));
        helper.assertTrue(first.getAge() > 0 && second.getAge() > 0, "Nature aura must breed nearby adult animals and apply their normal breeding cooldown");
        boolean baby = helper.getLevel().getEntitiesOfClass(Pig.class, helper.getBounds()).stream().anyMatch(Pig::isBaby);
        helper.assertTrue(baby, "Conceptual nature must create a baby animal");
        NatureGrowth.grow(helper.getLevel(), helper.absolutePos(new BlockPos(44, 2, 40)), 4, 64, false);
        int grass = 0, vegetation = 0;
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(40, 1, 36), new BlockPos(48, 2, 44))) {
            var state = helper.getBlockState(pos);
            if (state.is(Blocks.GRASS_BLOCK)) grass++;
            if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.DANDELION) || state.is(Blocks.POPPY) || state.is(Blocks.ALLIUM)) vegetation++;
        }
        helper.assertTrue(grass > 0 && vegetation > 0, "Conceptual nature must spread grass and flowers"); helper.succeed();
    }

    @GameTest(template = "large_aoe", timeoutTicks = 240, batch = "gaia_song")
    public static void songCommandsAnimalsMonstersAndBossesThenExpires(GameTestHelper helper) {
        var singer = gaia(helper, new BlockPos(44, 2, 44));
        var target = player(helper, new BlockPos(72, 2, 44));
        var animal = pig(helper, new BlockPos(48, 2, 44));
        var monster = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(48, 2, 46)); monster.setNoAi(true); monster.setNoGravity(true); monster.setInvulnerable(true);
        var sauron = helper.spawn(UCDM.SAURON.get(), new BlockPos(50, 2, 44)); sauron.setNoAi(true); sauron.setNoGravity(true);
        var zasworder = helper.spawn(UCDM.ZASWORDER.get(), new BlockPos(50, 2, 48)); zasworder.setNoAi(true); zasworder.setNoGravity(true);
        var otherGaia = gaia(helper, new BlockPos(54, 2, 44));
        singer.song(helper.getLevel(), target);
        for (Mob mob : new Mob[]{animal, monster, sauron, zasworder, otherGaia}) helper.assertTrue(mob.getTarget() == target, "Song must command every mob category to target the player");
        helper.runAtTickTime(205, () -> {
            for (Mob mob : new Mob[]{animal, monster, sauron, zasworder, otherGaia})
                helper.assertTrue(mob.getTarget() == null && !mob.getPersistentData().contains("UcdmGaiaSongTarget"), "Song control must expire after ten seconds: type="
                        + mob.getType() + ", target=" + mob.getTarget() + ", active=" + mob.getPersistentData().contains("UcdmGaiaSongTarget")
                        + ", alive=" + mob.isAlive() + ", until=" + mob.getPersistentData().getLong("UcdmGaiaSongUntil") + ", time=" + helper.getLevel().getGameTime());
            target.discard(); helper.succeed();
        });
    }
}
