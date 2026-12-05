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
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MonochromaticGameTests {
    private static MonochromaticEntity mono(GameTestHelper helper, BlockPos pos) {
        var entity = helper.spawn(UCDM.MONOCHROMATIC.get(), pos); entity.setNoAi(true); return entity;
    }
    private static ServerPlayer player(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "mono-test-player");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie); NetworkRegistry.configureMockConnection(connection);
        player.setGameMode(GameType.SURVIVAL); player.setNoGravity(true);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(6000); player.setHealth(6000);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(pos))); return player;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "monochromatic_attributes")
    public static void attributesImmunitiesBeamAbsorptionAndThermalShield(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(mono.getMaxHealth() == 13000 && mono.getHealth() == 13000 && mono.getArmorValue() == 80, "Monochromatic requires 13000 real health and 80 armor");
        helper.assertTrue(mono.getAttributeValue(Attributes.ATTACK_DAMAGE) == 1100 && mono.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.5
                && mono.getAttributeValue(Attributes.FOLLOW_RANGE) == 512 && mono.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Monochromatic attributes");
        helper.assertTrue(mono.isNoGravity() && mono.getBbWidth() == 4.5F && mono.getBbHeight() == 13.5F, "Monochromatic must fly with 3x collision dimensions");
        helper.assertTrue(!mono.hurt(mono.damageSources().lava(), 100) && !mono.hurt(mono.damageSources().fall(), 100)
                && !mono.hurt(mono.damageSources().cactus(), 100) && !mono.hurt(mono.damageSources().explosion(null, null), 100), "Elemental immunities failed");
        helper.assertTrue(!mono.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "Monochromatic must reject potion effects");
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(40, 2, 32)); zombie.setNoAi(true);
        helper.assertTrue(!mono.hurt(mono.damageSources().mobAttack(zombie), 1000), "Supremacy must prevent mob damage");
        mono.setHealth(10000);
        helper.assertTrue(!mono.hurt(EnergyBeams.source(zombie), 250) && mono.getHealth() == 10250, "Energy contact must heal instead of damage");
        var guardian = helper.spawnWithNoFreeWill(EntityType.GUARDIAN, new BlockPos(42, 2, 32)); guardian.setNoAi(true);
        helper.assertTrue(!mono.hurt(mono.damageSources().indirectMagic(guardian, guardian), 100) && mono.getHealth() == 10350, "Vanilla guardian energy beams must also heal");
        mono.activateShield(40);
        helper.assertTrue(mono.getTeamColor() == 0xFF3018 && !mono.hurt(mono.damageSources().magic(), 500), "Thermal shield must outline red and prevent all damage");
        helper.runAtTickTime(42, () -> {
            helper.assertTrue(!mono.isShielded() && mono.hurt(mono.damageSources().magic(), 10), "Thermal shield must expire normally"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "monochromatic_solar_regeneration")
    public static void sunlightRegenerationIsFiveTimesTheAdvancedRate(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); mono.setHealth(10000);
        BlockPos column = helper.absolutePos(new BlockPos(32, 16, 32));
        for (int y = column.getY(); y < helper.getLevel().getMaxBuildHeight(); y++) helper.getLevel().setBlockAndUpdate(new BlockPos(column.getX(), y, column.getZ()), Blocks.AIR.defaultBlockState());
        helper.getLevel().setWeatherParameters(0, 6000, false, false); helper.setDayTime(6000);
        helper.runAtTickTime(22, () -> {
            helper.assertTrue(mono.underSun() && mono.getHealth() == 10300, "Direct daylight must heal 300 per second"); helper.setDayTime(18000);
        });
        helper.runAtTickTime(42, () -> {
            helper.assertTrue(!mono.underSun() && mono.getHealth() == 10360, "Without sunlight the advanced regeneration must heal 60 per second"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 30, batch = "monochromatic_supremacy")
    public static void supremacyClearsMonsterAndBossAggressionAndMakesSurvivorsFlee(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32));
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(50, 2, 48)); cow.setNoAi(true);
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(44, 2, 36)); zombie.setNoAi(true); zombie.setInvulnerable(true);
        var warden = helper.spawnWithNoFreeWill(EntityType.WARDEN, new BlockPos(44, 2, 40)); warden.setNoAi(true);
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(44, 2, 32)); gaia.setNoAi(true);
        helper.assertTrue(!BossTargeting.validVictim(mono, cow) && BossTargeting.validVictim(mono, zombie), "Monochromatic must naturally select monsters but not animals");
        helper.assertTrue(!BossTargeting.validVictim(gaia, mono), "Other bosses must never consider Monochromatic an enemy");
        zombie.setTarget(mono); zombie.setLastHurtByMob(mono); gaia.setTarget(mono);
        helper.assertTrue(zombie.getTarget() == null && gaia.getTarget() == null,
                "Supremacy must reject the target assignment itself, before a mob can perform an attack tick");
        warden.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, mono);
        double start = gaia.getX(); mono.damageVictim(gaia, 100, 0);
        helper.runAtTickTime(6, () -> {
            helper.assertTrue(zombie.getTarget() == null && zombie.getLastHurtByMob() == null && !warden.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET), "Supremacy must clear both goals and brain attack memories");
            helper.assertTrue(gaia.getTarget() == null && gaia.getPersistentData().hasUUID("UcdmMonoFear") && gaia.getX() > start + 1,
                    "A boss hit by Monochromatic must flee rather than retaliate"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 50, batch = "monochromatic_mobility")
    public static void lightSpeedAndTemporalTeleportReachDistantTargets(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(12, 2, 32));
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(52, 2, 32)); zombie.setNoAi(true); zombie.setNoGravity(true); zombie.setInvulnerable(true);
        mono.setTarget(zombie); mono.begin(MonochromaticEntity.LIGHT_SPEED, 160);
        double start = mono.getX();
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(mono.getX() > start + 30 && mono.distanceTo(zombie) < 8, "Light-speed flight must rapidly reach the target");
            helper.assertTrue(mono.temporalTeleport(helper.getLevel(), zombie) && mono.distanceTo(zombie) < 12, "Temporal teleport must appear safely ahead of or behind the target"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "monochromatic_chromatic_ray")
    public static void chromaticRayDamagesOncePerTickFromBothArmsAndBreaksObsidian(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); var target = player(helper, new BlockPos(52, 2, 32));
        helper.runAtTickTime(65, () -> {
            mono.chromaticRay(helper.getLevel(), target);
            helper.assertTrue(target.getHealth() == 5900, "Two arm beams must deal a combined 100 per pulse, not double-hit the target");
            Vec3 left = mono.armEmitter(false, 1), right = mono.armEmitter(true, 1);
            helper.assertTrue(left.distanceTo(right) > 2, "Chromatic origins must be distinct arm positions");
            BlockPos wall = BlockPos.containing(left.lerp(target.getEyePosition(), 0.5)).subtract(helper.absolutePos(BlockPos.ZERO));
            helper.setBlock(wall, Blocks.OBSIDIAN); mono.chromaticRay(helper.getLevel(), target);
            helper.assertTrue(target.getHealth() == 5800, "Chromatic ray must ignore invulnerability frames"); helper.assertBlockNotPresent(Blocks.OBSIDIAN, wall);
            target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "monochromatic_gaia_absorption")
    public static void gaiaSolarBeamContactHealsMonochromatic(GameTestHelper helper) {
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32)); gaia.setNoAi(true);
        var target = player(helper, new BlockPos(52, 2, 32));
        var mono = mono(helper, new BlockPos(44, 2, 32));
        helper.runAtTickTime(65, () -> {
            mono.setHealth(11000); gaia.solarRay(helper.getLevel(), target);
            helper.assertTrue(mono.getHealth() == 11020, "Gaia's actual solar ray must heal Monochromatic on contact");
            helper.assertTrue(!mono.isOnFire() && mono.getTarget() == null, "Absorbed light must neither ignite Monochromatic nor provoke mob combat"); target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "large_aoe", timeoutTicks = 120, batch = "monochromatic_solar_explosion")
    public static void solarExplosionDealsFifteenHundredAndPreservesBedrock(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(72, 2, 72)); var target = player(helper, new BlockPos(82, 2, 72));
        helper.setBlock(new BlockPos(84, 8, 72), Blocks.OBSIDIAN); helper.setBlock(new BlockPos(85, 8, 72), Blocks.BEDROCK);
        helper.runAtTickTime(65, () -> {
            mono.solarExplosion(helper.getLevel()); helper.assertTrue(target.getHealth() == 4500 && target.isOnFire(), "Solar aura must deal 1500 and ignite its victims");
        });
        helper.runAtTickTime(105, () -> {
            helper.assertBlockNotPresent(Blocks.OBSIDIAN, new BlockPos(84, 8, 72)); helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(85, 8, 72));
            helper.assertTrue(mono.getHealth() == 13000, "Solar explosion must not damage its own source"); target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monochromatic_glare")
    public static void glareOnlyBlindsCreaturesLookingDirectlyAtMonochromatic(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); var target = player(helper, new BlockPos(52, 2, 32));
        DreadController.lookAt(target, mono); mono.blindLookingCreatures(helper.getLevel());
        helper.assertTrue(target.hasEffect(MobEffects.BLINDNESS), "Looking directly at the bright guardian must cause blindness"); target.removeEffect(MobEffects.BLINDNESS);
        target.setYRot(target.getYRot() + 180); target.setXRot(0); mono.blindLookingCreatures(helper.getLevel());
        helper.assertTrue(!target.hasEffect(MobEffects.BLINDNESS), "Looking away must avoid the glare");
        DreadController.lookAt(target, mono);
        BlockPos wall = BlockPos.containing(target.getEyePosition().lerp(mono.getEyePosition(), 0.5)).subtract(helper.absolutePos(BlockPos.ZERO));
        helper.setBlock(wall, Blocks.BEDROCK); mono.blindLookingCreatures(helper.getLevel());
        helper.assertTrue(!target.hasEffect(MobEffects.BLINDNESS), "An opaque obstruction must block the dazzling light"); target.discard(); helper.succeed();
    }

    @GameTest(template = "large_aoe", timeoutTicks = 260, batch = "monochromatic_star_meteor")
    public static void stellarMeteorDealsTwoThousandAndScattersFourLightMaterials(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(44, 2, 72)); var target = player(helper, new BlockPos(72, 2, 72));
        helper.setBlock(new BlockPos(80, 3, 72), Blocks.BEDROCK);
        StellarMeteorEntity[] meteor = new StellarMeteorEntity[1];
        helper.runAtTickTime(65, () -> {
            meteor[0] = helper.spawn(UCDM.STAR_METEOR.get(), new BlockPos(72, 3, 72)); meteor[0].setOwner(mono);
            meteor[0].impact(helper.getLevel()); meteor[0].impact(helper.getLevel());
            helper.assertTrue(target.getHealth() == 4000 && meteor[0].hasImpacted(), "Stellar impact must deal 2000 exactly once");
        });
        helper.runAtTickTime(225, () -> {
            helper.assertTrue(meteor[0].isRemoved(), "Meteor must finish its queued destruction and decoration"); helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(80, 3, 72));
            int glow = 0, sea = 0, torch = 0, lantern = 0;
            int bottom = helper.getLevel().getMinBuildHeight() - helper.absolutePos(BlockPos.ZERO).getY();
            for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(48, bottom, 48), new BlockPos(96, 16, 96))) {
                var state = helper.getBlockState(pos);
                if (state.is(Blocks.GLOWSTONE)) glow++; if (state.is(Blocks.SEA_LANTERN)) sea++;
                if (state.is(Blocks.TORCH)) torch++; if (state.is(Blocks.LANTERN)) lantern++;
            }
            helper.assertTrue(glow > 0 && sea > 0 && torch > 0 && lantern > 0,
                    "Stellar debris must include glowstone, sea lanterns, torches and lanterns: " + glow + ", " + sea + ", " + torch + ", " + lantern);
            helper.assertTrue(mono.getHealth() == 13000, "The giant meteor must not harm Monochromatic"); target.discard(); helper.succeed();
        });
    }
}
