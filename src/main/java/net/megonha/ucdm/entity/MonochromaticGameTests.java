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
                && mono.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && mono.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Monochromatic attributes");
        helper.assertTrue(mono.isNoGravity() && mono.getBbWidth() == 4 && mono.getBbHeight() == 7, "Monochromatic must fly, with a hitbox around his chest");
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

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "monochromatic_body")
    public static void hitboxesRunFromHisCrownToHisTail(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32));
        helper.runAtTickTime(25, () -> {
            var parts = mono.getParts();
            helper.assertTrue(mono.isMultipartEntity() && parts.length == 12, "Head, two of the neck, eight of the body and the crown");
            helper.assertTrue(parts[0].getY() - mono.getY() > 8 && parts[0].distanceTo(mono) < 14, "At rest the head rears high over the chest");
            double reach = 0;
            for (int i = 3; i < 11; i++) { reach = Math.max(reach, parts[i].distanceTo(mono)); helper.assertTrue(i == 3 || parts[i].distanceTo(parts[i - 1]) < 6.5, "No gap wider than the pieces between two hitboxes of the body"); }
            helper.assertTrue(reach > 15, "The tail reaches far behind the chest: " + reach);
            helper.assertTrue(parts[11].getY() > parts[0].getY() && parts[11].distanceTo(parts[0]) < 3 && !parts[11].isPickable(), "The crown sits on the head, and is out of reach until it is lit");
            mono.setHealth(13000);
            helper.assertTrue(parts[10].hurt(mono.damageSources().magic(), 100) && mono.getHealth() < 13000, "A blow to the tail wounds him");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "monochromatic_blows")
    public static void blowsLandWhenTheAnimationReachesTheVictim(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); var target = player(helper, new BlockPos(32, 2, 37));
        int start = 65;   // a player who has just joined cannot be hurt for three seconds
        helper.runAtTickTime(start, () -> { mono.setNoAi(false); mono.setTarget(target); mono.blow(MonochromaticEntity.WHIP); });
        helper.runAtTickTime(start + MonochromaticEntity.WHIP_HIT - 3, () -> helper.assertTrue(target.getHealth() == 6000, "The whip must not wound before the tail comes round"));
        helper.runAtTickTime(start + MonochromaticEntity.WHIP_HIT + 3, () -> {
            helper.assertTrue(target.getHealth() < 6000, "The tail must wound as it passes"); target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "monochromatic_solar_regeneration")
    public static void sunlightRegenerationIsFiveTimesTheAdvancedRate(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); mono.setHealth(10000);
        BlockPos column = helper.absolutePos(new BlockPos(32, 16, 32));
        for (int y = column.getY(); y < helper.getLevel().getMaxBuildHeight(); y++) helper.getLevel().setBlockAndUpdate(new BlockPos(column.getX(), y, column.getZ()), Blocks.AIR.defaultBlockState());
        helper.getLevel().setWeatherParameters(0, 6000, false, false); helper.setDayTime(6000);
        helper.runAtTickTime(22, () -> {
            helper.assertTrue(mono.underSun() && mono.getHealth() == 10300, "Direct daylight must heal 300 per second"); helper.setDayTime(18000);
        });
        helper.runAtTickTime(42, () -> {
            helper.assertTrue(!mono.underSun() && mono.getHealth() == 10360, "Without sunlight the advanced regeneration must heal 60 per second");
            helper.setDayTime(6000); mono.hurt(mono.damageSources().magic(), 300);
            helper.assertTrue(mono.getHealth() < 10230, "The blow must be a strong one");
            float wounded = mono.getHealth();
            helper.runAfterDelay(20, () -> { helper.assertTrue(mono.getHealth() == wounded + 60, "A strong blow must stop the Solar Regeneration for three seconds"); helper.succeed(); });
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
        var elder = helper.spawn(UCDM.SAURON.get(), new BlockPos(20, 2, 20)); elder.setNoAi(true);
        helper.assertTrue(!BossTargeting.validVictim(warden, mono), "Common creatures must never consider Monochromatic an enemy");
        helper.assertTrue(MonochromaticSupremacy.exempt(gaia) && MonochromaticSupremacy.exempt(elder) && BossTargeting.validVictim(elder, mono), "Demons, Elders, Anomalies, Guardians and Sentinels do not bow to him");
        zombie.setTarget(mono); zombie.setLastHurtByMob(mono); elder.setTarget(mono); gaia.setTarget(mono);
        helper.assertTrue(elder.getTarget() == mono && gaia.getTarget() == mono, "A ranked boss may choose him as its target"); gaia.setTarget(null);
        helper.assertTrue(mono.hurt(mono.damageSources().mobAttack(elder), 200) && mono.getHealth() < 13000, "And its blows wound him");
        helper.assertTrue(!mono.canAffect(gaia) && mono.canAffect(elder), "His light spares his fellow Guardians");
        helper.assertTrue(zombie.getTarget() == null,
                "Supremacy must reject the target assignment itself, before a mob can perform an attack tick");
        warden.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, mono);
        mono.damageVictim(elder, 100, 0);
        helper.runAtTickTime(6, () -> {
            helper.assertTrue(zombie.getTarget() == null && zombie.getLastHurtByMob() == null && !warden.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET), "Supremacy must clear both goals and brain attack memories");
            helper.assertTrue(elder.getTarget() == mono && !elder.getPersistentData().hasUUID("UcdmMonoFear"), "A ranked boss hit by Monochromatic must not flee"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 50, batch = "monochromatic_mobility")
    public static void lightSpeedAndTemporalTeleportReachDistantTargets(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(12, 2, 32));
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(52, 2, 32)); zombie.setNoAi(true); zombie.setNoGravity(true); zombie.setInvulnerable(true);
        mono.setTarget(zombie); mono.begin(MonochromaticEntity.LIGHT_SPEED, 160);
        double start = mono.getX();
        helper.runAtTickTime(9, () -> helper.assertTrue(Math.abs(mono.getX() - start) < 1, "His path must be shown before he flies it"));
        helper.runAtTickTime(24, () -> {
            helper.assertTrue(mono.getX() > start + 30 && mono.distanceTo(zombie) < 14, "The charge must cross the target: " + mono.getX() + " from " + start);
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
        helper.setBlock(new BlockPos(80, 8, 72), Blocks.OBSIDIAN); helper.setBlock(new BlockPos(81, 8, 72), Blocks.BEDROCK);
        var sheltered = player(helper, new BlockPos(72, 2, 81)); var fellow = helper.spawn(UCDM.GAIA.get(), new BlockPos(62, 2, 72)); fellow.setNoAi(true); fellow.setHealth(fellow.getMaxHealth());
        for (int x = 69; x <= 75; x++) for (int y = 2; y <= 7; y++) helper.setBlock(new BlockPos(x, y, 78), Blocks.STONE);
        helper.runAtTickTime(65, () -> {
            mono.solarExplosion(helper.getLevel()); helper.assertTrue(target.getHealth() == 4500 && target.isOnFire(), "Solar aura must deal 1500 and ignite its victims");
            helper.assertTrue(sheltered.getHealth() == 6000, "Whoever is behind a wall must be safe"); helper.assertTrue(fellow.getHealth() == fellow.getMaxHealth(), "Fellow Guardians must be spared");
        });
        helper.runAtTickTime(105, () -> {
            helper.assertBlockNotPresent(Blocks.OBSIDIAN, new BlockPos(80, 8, 72)); helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(81, 8, 72));
            helper.assertTrue(mono.getHealth() == 13000, "Solar explosion must not damage its own source"); target.discard(); sheltered.discard(); fellow.discard(); helper.succeed();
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
        var rim = player(helper, new BlockPos(72, 2, 86));
        StellarMeteorEntity[] meteor = new StellarMeteorEntity[1];
        helper.runAtTickTime(65, () -> {
            meteor[0] = helper.spawn(UCDM.STAR_METEOR.get(), new BlockPos(72, 3, 72)); meteor[0].setOwner(mono);
            meteor[0].impact(helper.getLevel()); meteor[0].impact(helper.getLevel());
            helper.assertTrue(target.getHealth() == 4000 && meteor[0].hasImpacted(), "Stellar impact must deal 2000 exactly once");
            helper.assertTrue(rim.getHealth() < 5500 && rim.getHealth() > 4800, "At the rim it must hurt much less: " + rim.getHealth()); rim.discard();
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

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "monochromatic_late_ray")
    public static void chromaticRayTrailsBehindWhoeverKeepsMoving(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); var target = player(helper, new BlockPos(48, 2, 32));
        int start = 90, end = start + 104; Vec3 centre = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 32)));
        helper.runAtTickTime(65, () -> { mono.setNoAi(false); mono.setTarget(target); });
        helper.onEachTick(() -> {   // round and round him, at a run
            double angle = helper.getTick() * 0.045; if (helper.getTick() < end + 1) target.setPos(centre.add(Math.cos(angle) * 16, 0, Math.sin(angle) * 16));
        });
        helper.runAtTickTime(start, () -> { target.setHealth(6000); mono.begin(MonochromaticEntity.CHROMATIC, 0); });
        helper.runAtTickTime(end, () -> { helper.assertTrue(target.getHealth() == 6000, "The ray must stay behind a running player: " + target.getHealth()); target.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "monochromatic_prism")
    public static void theLivingPrismBurnsItsPreyAndCanBeTurnedOnHimOnce(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); var target = player(helper, new BlockPos(46, 2, 32)); var level = helper.getLevel();
        var area = mono.getBoundingBox().inflate(60);
        helper.runAtTickTime(65, () -> { mono.setNoAi(false); helper.setDayTime(18000); mono.setTarget(target); mono.begin(MonochromaticEntity.PRISM, 0); });
        helper.runAtTickTime(65 + 36, () -> {
            helper.assertTrue(level.getEntitiesOfClass(LightMirrorEntity.class, area).size() == 3, "Three mirrors of light must stand around the prey");
            helper.assertTrue(target.getHealth() == 6000, "Nothing burns until the ray is thrown");
        });
        float[] life = new float[1];
        helper.runAtTickTime(65 + 60, () -> {
            helper.assertTrue(target.getHealth() < 5900, "The ray must burn whoever stands still in it");
            var last = level.getEntitiesOfClass(LightMirrorEntity.class, area).stream().filter(mirror -> mirror.index() == 2).findFirst().orElseThrow();
            Vec3 middle = mono.getBoundingBox().getCenter(), way = middle.subtract(last.heart());   // behind him, seen from the last mirror
            target.setPos(middle.add(way.normalize().scale(8)).subtract(0, target.getEyeHeight(), 0)); mono.setHealth(9000); life[0] = 9000;
        });
        helper.runAtTickTime(65 + 90, () -> {
            helper.assertTrue(!mono.isConjuringPrism() && level.getEntitiesOfClass(LightMirrorEntity.class, area).isEmpty(), "Turned on him, the ray must end the prism and break the mirrors");
            helper.assertTrue(mono.getHealth() >= life[0] - 650 && mono.getHealth() <= life[0] - 650 + 180, "It must wound him a single time, by 650: " + mono.getHealth());
            target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "monochromatic_prism_mirrors")
    public static void breakingEveryMirrorEndsThePrism(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); var target = player(helper, new BlockPos(46, 2, 32)); var level = helper.getLevel(); var area = mono.getBoundingBox().inflate(60);
        helper.runAtTickTime(65, () -> { mono.setNoAi(false); mono.setTarget(target); mono.begin(MonochromaticEntity.PRISM, 0); });
        helper.runAtTickTime(65 + 50, () -> { for (var mirror : level.getEntitiesOfClass(LightMirrorEntity.class, area)) mirror.hurt(mirror.damageSources().playerAttack(target), 100); });
        helper.runAtTickTime(65 + 54, () -> { helper.assertTrue(!mono.isConjuringPrism(), "Without mirrors the light has nowhere to go"); target.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 280, batch = "monochromatic_grace")
    public static void theLeadersGraceBringsOneBlowOfEachGuardian(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); var target = player(helper, new BlockPos(32, 2, 38)); var kinds = new java.util.HashSet<Integer>(); var hurt = new java.util.HashSet<Integer>();
        helper.runAtTickTime(65, () -> { mono.setNoAi(false); mono.setTarget(target); mono.begin(MonochromaticEntity.GRACE, 0); });
        helper.onEachTick(() -> {
            if (helper.getTick() == 98) mono.setNoAi(true);   // only the echoes from here on
            for (var echo : helper.getLevel().getEntitiesOfClass(LightEchoEntity.class, mono.getBoundingBox().inflate(90))) kinds.add(echo.kind());
            if (target.getHealth() < target.getMaxHealth()) { hurt.add((int) (helper.getTick() / 25)); target.setHealth(target.getMaxHealth()); }
        });
        helper.runAtTickTime(110, () -> mono.setNoAi(false));
        helper.runAtTickTime(250, () -> {
            helper.assertTrue(kinds.size() == LightEchoEntity.KINDS && helper.getLevel().getEntitiesOfClass(LightEchoEntity.class, mono.getBoundingBox().inflate(90)).isEmpty(), "Each of the four Guardians must come and go: " + kinds);
            helper.assertTrue(hurt.size() >= 3, "Their blows must land on whoever stands on the mark: " + hurt); target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "monochromatic_world")
    public static void monochromeWorldReturnsAColourPerHitAndFlashesTheLate(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); var quick = player(helper, new BlockPos(32, 2, 50)); var late = player(helper, new BlockPos(50, 2, 32));
        helper.runAtTickTime(65, () -> { mono.setNoAi(false); mono.setTarget(quick); mono.begin(MonochromaticEntity.WORLD, 0); });
        helper.runAtTickTime(65 + 28, () -> { mono.setNoAi(true); helper.assertTrue(mono.restored(quick) == 0 && mono.restored(late) == 0, "Everyone near him loses the colours"); });
        for (int i = 0; i < 7; i++) {
            int hit = i;
            helper.runAtTickTime(65 + 30 + i * 12, () -> {
                mono.invulnerableTime = 0; mono.hurt(mono.damageSources().playerAttack(quick), 60); mono.invulnerableTime = 0; mono.hurt(mono.damageSources().playerAttack(quick), 60);
                helper.assertTrue(mono.restored(quick) == (hit == 6 ? -1 : hit + 1), "Each blow must give back a single colour, and the seventh the whole world: " + mono.restored(quick));
            });
        }
        helper.runAtTickTime(65 + 110, () -> { mono.setNoAi(false); quick.setHealth(6000); late.setHealth(6000); mono.setTarget(null); mono.worldTicks = 2; });
        helper.runAtTickTime(65 + 113, () -> {
            helper.assertTrue(late.getHealth() <= 5500 && late.hasEffect(MobEffects.BLINDNESS) && !quick.hasEffect(MobEffects.BLINDNESS), "Only who was late must take the flash: " + late.getHealth());
            helper.assertTrue(mono.restored(late) == -1, "And then the colours come back"); quick.discard(); late.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "monochromatic_noon", skyAccess = true)
    public static void theCrownOfNoonLightsRainsSpearsAndCanBeBroken(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); var target = player(helper, new BlockPos(32, 2, 52)); var level = helper.getLevel();
        helper.setBlock(new BlockPos(32, 1, 52), Blocks.STONE);
        helper.runAtTickTime(65, () -> { helper.setDayTime(18000); mono.setNoAi(false); mono.setTarget(target); mono.begin(MonochromaticEntity.NOON, 0); });
        helper.runAtTickTime(65 + 64, () -> {
            helper.assertTrue(mono.crown() == MonochromaticEntity.CROWN_LIT && mono.getParts()[11].isPickable(), "The crown must light up and be within reach");
            long hour = level.getDayTime() % 24000; helper.assertTrue(hour > 5900 && hour < 6200, "Night must have become noon: " + hour);
            mono.setNoAi(true); target.setHealth(6000); mono.rainSpear(level, target.position());
            helper.assertTrue(target.getHealth() == 6000, "The shadow must come before the spear");
        });
        helper.runAtTickTime(65 + 64 + 33, () -> {
            helper.assertTrue(target.getHealth() <= 5650, "The spear must wound whoever stays on its shadow: " + target.getHealth());
            mono.setNoAi(false); mono.setHealth(9000); mono.invulnerableTime = 0;
            helper.assertTrue(mono.getParts()[11].hurt(mono.damageSources().playerAttack(target), 900), "The crown can be hit");
            helper.assertTrue(mono.crown() == MonochromaticEntity.CROWN_BROKEN && mono.isDazed() && !mono.getParts()[11].isPickable(), "Broken, the crown is gone and he reels");
        });
        helper.runAtTickTime(65 + 64 + 33 + 36, () -> {
            long hour = level.getDayTime() % 24000; helper.assertTrue(hour > 17900 && hour < 18200, "And the sun goes out with it: " + hour);
            helper.assertTrue(mono.isDazed(), "He is still reeling"); target.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "monochromatic_shield", skyAccess = true)
    public static void theThermalShieldReflectsAndBreaksInTheShade(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); var target = player(helper, new BlockPos(32, 2, 44));
        helper.runAtTickTime(65, () -> {
            mono.activateShield(100); target.setHealth(6000);
            helper.assertTrue(!mono.hurt(mono.damageSources().playerAttack(target), 400) && target.getHealth() == 5900, "A quarter of the blow must come back: " + target.getHealth());
        });
        helper.runAtTickTime(85, () -> { helper.assertTrue(mono.isShielded(), "Under the sky it must last"); for (int x = 31; x <= 33; x++) for (int z = 31; z <= 33; z++) helper.setBlock(new BlockPos(x, 14, z), Blocks.STONE); });
        helper.runAtTickTime(100, () -> { helper.assertTrue(!mono.isShielded(), "In the shade it must break"); target.discard(); helper.succeed(); });
    }

    /** Someone he hunts that nothing hurts and that stays where it is put. */
    private static net.minecraft.world.entity.monster.Zombie bait(GameTestHelper helper, BlockPos pos) {
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, pos); zombie.setNoAi(true); zombie.setNoGravity(true); zombie.setInvulnerable(true); return zombie;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "monochromatic_dash_bores")
    public static void theLightSpeedChargeBoresThroughWallsButNotBedrock(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(10, 2, 32)); var zombie = bait(helper, new BlockPos(50, 2, 32));
        for (int x = 24; x <= 27; x++) for (int z = 26; z <= 38; z++) for (int y = 2; y <= 12; y++) helper.setBlock(new BlockPos(x, y, z), y == 4 ? Blocks.OBSIDIAN : Blocks.STONE);
        for (int z = 26; z <= 38; z++) for (int y = 2; y <= 10; y++) helper.setBlock(new BlockPos(44, y, z), Blocks.BEDROCK);
        var floor = helper.getBlockState(new BlockPos(20, 1, 32)); double start = mono.getX();
        mono.setTarget(zombie); mono.begin(MonochromaticEntity.LIGHT_SPEED, 160);
        helper.runAtTickTime(24, () -> {
            helper.assertTrue(mono.getX() > start + 26, "He must come out on the other side of the wall: " + (mono.getX() - start));
            helper.assertTrue(mono.getX() < start + 34, "Bedrock must stop him: " + (mono.getX() - start));
            for (int x = 24; x <= 27; x++) for (int z = 31; z <= 33; z++) for (int y = 3; y <= 8; y++) helper.assertBlockNotPresent(y == 4 ? Blocks.OBSIDIAN : Blocks.STONE, new BlockPos(x, y, z));
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(25, 11, 27)); helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(44, 4, 32));
            helper.assertTrue(helper.getBlockState(new BlockPos(20, 1, 32)) == floor, "The floor he skims must stay"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "monochromatic_slither")
    public static void heSlithersOverTheGroundAndItsStepsToPreyWithinReach(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(16, 2, 32)); var zombie = bait(helper, new BlockPos(42, 4, 32));
        for (int x = 26; x <= 48; x++) for (int z = 26; z <= 38; z++) for (int y = 0; y < (x < 32 ? 2 : 4); y++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        // a tree in his way, once he has seen his prey
        helper.runAtTickTime(4, () -> { for (int y = 2; y <= 9; y++) helper.setBlock(new BlockPos(29, y, 32), Blocks.OAK_LOG); });
        mono.setNoAi(false); mono.quiet(100000); mono.setTarget(zombie); double start = mono.getX(), ground = mono.getY(); double[] last = {mono.getX()};
        helper.onEachTick(() -> {
            if (helper.getTick() < 5 || mono.distanceTo(zombie) < 9) return;
            helper.assertTrue(mono.isGrounded(), "To prey this near he must go on his belly: at " + mono.position().subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)))); helper.assertTrue(mono.getY() < ground + 2.2, "He must not leave the ground: " + (mono.getY() - ground));
            helper.assertTrue(mono.getX() >= last[0] - 0.01, "He must never go back"); last[0] = mono.getX();
        });
        helper.runAtTickTime(100, () -> { helper.assertTrue(mono.distanceTo(zombie) < 9.5 && mono.getX() > start + 15, "He must get there: " + mono.distanceTo(zombie)); helper.assertTrue(mono.getY() > ground + 1.9, "He must climb the steps, not dig under them: " + (mono.getY() - ground)); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "monochromatic_flight")
    public static void heFliesOverWallsAndUpToHighPreyWithoutGettingStuck(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(14, 2, 32)); var zombie = bait(helper, new BlockPos(44, 2, 32));
        helper.runAtTickTime(4, () -> { for (int z = 20; z <= 44; z++) for (int y = 0; y <= 9; y++) helper.setBlock(new BlockPos(30, y, z), Blocks.BEDROCK); });   // once he has seen it
        mono.setNoAi(false); mono.quiet(100000); mono.setTarget(zombie); int[] still = {0}; Vec3[] last = {mono.position()};
        helper.onEachTick(() -> {
            if (mono.busy()) still[0] = 0;   // a blow already begun when his prey moved is seen through to its end
            else if (mono.distanceTo(zombie) > 9.5 && helper.getTick() > 5) still[0] = mono.position().distanceTo(last[0]) < 0.05 ? still[0] + 1 : 0;
            helper.assertTrue(still[0] < 20, "He must never hang still while his prey is out of reach: at " + mono.position().subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO))) + ", on the ground: " + mono.isGrounded()); last[0] = mono.position();
        });
        helper.runAtTickTime(130, () -> {
            helper.assertTrue(mono.distanceTo(zombie) < 9.5, "He must get over the wall: " + mono.distanceTo(zombie) + " at " + mono.position().subtract(Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO))));
            zombie.setPos(zombie.position().add(-8, 15, 0));
        });
        helper.runAtTickTime(190, () -> { helper.assertTrue(!mono.isGrounded() && mono.distanceTo(zombie) < 10, "He must fly up to it: " + mono.distanceTo(zombie)); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "monochromatic_tail")
    public static void hisTailStaysWhereItLayWhenHeTurnsAndStrikes(GameTestHelper helper) {
        var mono = mono(helper, new BlockPos(32, 2, 32)); mono.setYRot(0); mono.setYBodyRot(0);
        Vec3[] tail = new Vec3[1], last = new Vec3[1];
        helper.runAtTickTime(20, () -> { tail[0] = last[0] = mono.getParts()[9].position(); mono.blow(MonochromaticEntity.BITE); });
        helper.onEachTick(() -> {
            if (tail[0] == null) return;
            if (helper.getTick() <= 38) mono.setYRot((helper.getTick() - 20) * 10);   // half a turn in under a second
            Vec3 now = mono.getParts()[9].position(); helper.assertTrue(now.distanceTo(last[0]) < 1.5, "The tail must not jump: " + now.distanceTo(last[0])); last[0] = now;
        });
        helper.runAtTickTime(50, () -> { helper.assertTrue(last[0].distanceTo(tail[0]) < 8, "It must lie about where it lay: " + last[0].distanceTo(tail[0])); helper.succeed(); });
    }
}
