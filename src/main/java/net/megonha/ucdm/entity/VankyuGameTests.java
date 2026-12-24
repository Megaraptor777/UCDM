package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class VankyuGameTests {
    private static VankyuEntity vankyu(GameTestHelper helper, BlockPos pos, boolean ai) {
        var boss = helper.spawn(UCDM.VANKYU.get(), pos); boss.setNoAi(!ai); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 8; x <= 56; x++) for (int z = 16; z <= 48; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static void biome(GameTestHelper helper, ResourceKey<Biome> biome) {
        var level = helper.getLevel();
        var holder = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(biome);
        var result = net.minecraft.server.commands.FillBiomeCommand.fill(level, helper.absolutePos(new BlockPos(8, 0, 16)), helper.absolutePos(new BlockPos(56, 10, 48)), holder);
        helper.assertTrue(result.left().isPresent(), "Failed to set biome in the combat area");
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "vankyu_attributes")
    public static void attributesImmunitiesAndTemperatureAbsorption(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS);
        var boss = vankyu(helper, new BlockPos(32, 2, 32), false);
        helper.assertTrue(boss.getMaxHealth() == 1350 && boss.getHealth() == 1350 && boss.getArmorValue() == 12, "Vankyu requires 1350 health and 12 armor");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 95 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.4
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Vankyu attributes");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.explosion(null, null), 100)
                && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)) && !boss.canFreeze() && boss.fireImmune(),
                "Vankyu must ignore falls, cacti, explosions, potions, freezing and fire");
        boss.setHealth(1000);
        helper.assertTrue(!boss.hurt(sources.lava(), 50) && boss.getHealth() == 1100, "Lava must heal Vankyu instead of hurting, has " + boss.getHealth());
        helper.assertTrue(!boss.hurt(sources.freeze(), 20) && boss.getHealth() == 1140, "Freezing must heal Vankyu");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "vankyu_sentinel")
    public static void sentinelIgnoresEveryoneUntilProvoked(GameTestHelper helper) {
        floor(helper);
        var boss = vankyu(helper, new BlockPos(32, 2, 32), true);
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(38, 2, 32)); var animal = pig(helper, new BlockPos(26, 2, 32), 10);
        Vec3 post = boss.position();
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(boss.getTarget() == null && boss.position().distanceTo(post) < 1, "A sentinel must not pick targets nor leave its post");
            boss.hurt(helper.getLevel().damageSources().mobAttack(zombie), 5);
            helper.assertTrue(boss.getTarget() == zombie && animal.isAlive(), "Vankyu must retaliate against whoever provoked it");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "boss_families")
    public static void bossesOfTheSameFamilyIgnoreEachOtherUntilProvoked(GameTestHelper helper) {
        var penasyd = helper.spawn(UCDM.PENASYD.get(), new BlockPos(20, 2, 32)); penasyd.setNoAi(true);
        var kakareko = helper.spawn(UCDM.KAKAREKO.get(), new BlockPos(32, 2, 32)); kakareko.setNoAi(true);
        var zasworder = helper.spawn(UCDM.ZASWORDER.get(), new BlockPos(44, 2, 32)); zasworder.setNoAi(true);
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(20, 2, 44)); gaia.setNoAi(true);
        var mono = helper.spawn(UCDM.MONOCHROMATIC.get(), new BlockPos(44, 2, 44)); mono.setNoAi(true);
        helper.assertTrue(BossCategory.of(kakareko) == BossCategory.PENTAGON_DEMONS && BossCategory.of(zasworder) == BossCategory.PRIMORDIAL_DEMONS
                && BossCategory.of(gaia) == BossCategory.ELEMENTAL_GUARDIANS, "Incorrect boss families");
        helper.assertTrue(!BossTargeting.validVictim(penasyd, kakareko) && !BossTargeting.validVictim(kakareko, penasyd)
                && !BossTargeting.validVictim(mono, gaia), "Bosses of the same family must not target each other naturally");
        helper.assertTrue(BossTargeting.validVictim(kakareko, zasworder), "Bosses of different families may still fight");
        penasyd.hurt(helper.getLevel().damageSources().mobAttack(kakareko), 1);
        helper.assertTrue(BossTargeting.validVictim(penasyd, kakareko) && penasyd.getTarget() == kakareko, "A provoked boss must retaliate against its own family");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "vankyu_blizzard")
    public static void blizzardBurnsAndFreezesEverySecond(GameTestHelper helper) {
        floor(helper); biome(helper, Biomes.PLAINS);
        var boss = vankyu(helper, new BlockPos(32, 2, 32), false); var near = pig(helper, new BlockPos(37, 2, 32), 1000); var far = pig(helper, new BlockPos(32, 2, 46), 1000);
        boss.startBlizzard();
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(near.getHealth() == 915 && near.getRemainingFireTicks() > 0 && near.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "Blizzard must deal 85 per second, burn and freeze: health " + near.getHealth() + " fire " + near.getRemainingFireTicks() + " frozen " + near.getTicksFrozen());
            helper.assertTrue(far.getHealth() == 1000, "Blizzard must stay within 8 blocks");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "vankyu_blessing")
    public static void extremeColdDoublesSkillDamage(GameTestHelper helper) {
        floor(helper); biome(helper, Biomes.SNOWY_PLAINS);
        var boss = vankyu(helper, new BlockPos(32, 2, 32), false); var near = pig(helper, new BlockPos(37, 2, 32), 1000);
        helper.assertTrue(boss.blessed(), "Snowy plains must count as extreme cold");
        boss.startBlizzard();
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(near.getHealth() == 830, "Temperature Blessing must double skill damage, has " + near.getHealth());
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "vankyu_aura")
    public static void antiWillAuraFrightensOnlyWeakerMobs(GameTestHelper helper) {
        var boss = vankyu(helper, new BlockPos(32, 2, 32), false);
        var weak = pig(helper, new BlockPos(40, 2, 32), 10); var strong = pig(helper, new BlockPos(24, 2, 32), 5000);
        weak.setTarget(boss);
        boss.antiWillAura(helper.getLevel());
        helper.assertTrue(VankyuAura.afraid(weak) && weak.getTarget() == null, "Mobs weaker than Vankyu must flee and stop attacking");
        helper.assertTrue(!VankyuAura.afraid(strong), "Mobs with more health than Vankyu must not be frightened");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "vankyu_rink")
    public static void skatingRinkFreezesGroundAndRestoresIt(GameTestHelper helper) {
        floor(helper);
        var boss = vankyu(helper, new BlockPos(32, 2, 32), false);
        boss.skatingRink(helper.getLevel());
        int ice = 0;
        for (int x = 22; x <= 42; x++) for (int z = 22; z <= 42; z++) {
            var state = helper.getBlockState(new BlockPos(x, 1, z));
            if (state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE)) ice++;
        }
        helper.assertTrue(ice > 250, "The ground within 10 blocks must turn into packed and blue ice, got " + ice);
        helper.assertTrue(boss.onRink(), "Vankyu must be standing on its rink");
        boss.discard();
        for (int x = 22; x <= 42; x++) for (int z = 22; z <= 42; z++) helper.assertBlockPresent(Blocks.STONE, new BlockPos(x, 1, z));
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "vankyu_grab")
    public static void weaknessRecognitionGrabsCrushesAndDrops(GameTestHelper helper) {
        floor(helper); biome(helper, Biomes.PLAINS);
        var boss = vankyu(helper, new BlockPos(32, 2, 32), false); var victim = pig(helper, new BlockPos(32, 2, 36), 1000);
        victim.setInvulnerable(false);
        double ground = victim.getY();
        boss.setTarget(victim); boss.begin(VankyuEntity.GRAB, 160);
        float[] yaw = new float[1];
        helper.runAtTickTime(20, () -> yaw[0] = boss.getYRot());
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(Math.abs(Mth.wrapDegrees(boss.getYRot() - yaw[0])) < 0.01, "Vankyu must not spin while holding its victim");
            Vec3 palm = boss.grabHand(1.25F), centre = victim.position().add(0, victim.getBbHeight() / 2, 0);
            helper.assertTrue(victim.getY() > ground + 2 && centre.distanceTo(palm) < 0.75, "The victim must be held in the left palm, off by " + centre.distanceTo(palm));
        });
        helper.runAtTickTime(60, () -> {
            // 60 from the crush, plus a few points of the fire it was set on while held.
            helper.assertTrue(victim.getHealth() <= 940 && victim.getHealth() >= 930 && !boss.isChanneling(), "The crush must deal 60 damage, has " + victim.getHealth());
            helper.assertTrue(victim.getY() < ground + 1, "A surviving victim must be dropped back on the ground");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "vankyu_blade")
    public static void cryogenicBladeAmplifiesAndIgnites(GameTestHelper helper) {
        biome(helper, Biomes.PLAINS);
        var boss = vankyu(helper, new BlockPos(32, 2, 32), false); var victim = pig(helper, new BlockPos(32, 2, 35), 1000);
        boss.summonBlade(helper.getLevel());
        helper.assertTrue(boss.hasBlade(), "Vankyu must hold the Cryogenic Blade");
        boss.doHurtTarget(victim);
        helper.assertTrue(victim.getHealth() == 750 && victim.isOnFire(), "A blade slash must deal 100 x 2.5 and ignite, has " + victim.getHealth());
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "vankyu_frozen_ninja")
    public static void frozenNinjaStarsCircleThenHitOneByOne(GameTestHelper helper) {
        floor(helper); biome(helper, Biomes.PLAINS);
        var boss = vankyu(helper, new BlockPos(16, 2, 32), false); var victim = pig(helper, new BlockPos(44, 2, 32), 1000);
        victim.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);   // keeps the aim deterministic between throws
        boss.setTarget(victim); boss.begin(VankyuEntity.FROZEN_NINJA, 200);
        int[] count = {0};
        helper.runAtTickTime(18, () -> {
            var stars = helper.getLevel().getEntitiesOfClass(FrozenShurikenEntity.class, boss.getBoundingBox().inflate(10));
            count[0] = stars.size();
            helper.assertTrue(count[0] >= 3 && count[0] <= 5 && stars.stream().allMatch(FrozenShurikenEntity::isStaged), "Three to five stars must circle Vankyu before the throw, got " + count[0]);
            helper.assertTrue(stars.stream().allMatch(star -> Math.abs(star.position().subtract(boss.position()).horizontalDistance() - FrozenShurikenEntity.ORBIT_RADIUS) < 0.1), "Stars must orbit at a fixed radius");
        });
        helper.runAtTickTime(27, () -> helper.assertTrue(helper.getLevel().getEntitiesOfClass(FrozenShurikenEntity.class, helper.getBounds().inflate(10)).stream()
                .filter(FrozenShurikenEntity::isStaged).count() == count[0] - 1, "Only the first star must be thrown at the first release"));
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(FrozenShurikenEntity.class, helper.getBounds().inflate(10)).isEmpty(), "Every star must be thrown and break on impact");
            // 75 per star; burning adds a little on top.
            helper.assertTrue(victim.getHealth() <= 1000 - 75 * count[0] && victim.getHealth() >= 1000 - 75 * count[0] - 10,
                    "Each star must deal 75 damage, health " + victim.getHealth() + " for " + count[0] + " stars");
            helper.assertTrue(victim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && victim.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getAmplifier() == 2 && victim.isOnFire(),
                    "Stars must apply Slowness III and set the victim on fire");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "vankyu_frost_walk")
    public static void walkingOverWaterFreezesIt(GameTestHelper helper) {
        floor(helper);
        for (int x = 34; x <= 48; x++) for (int z = 26; z <= 38; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.WATER);
        var shore = vankyu(helper, new BlockPos(32, 2, 32), false);
        var wading = vankyu(helper, new BlockPos(44, 1, 32), false);
        helper.runAtTickTime(5, () -> {
            helper.assertBlockPresent(Blocks.FROSTED_ICE, new BlockPos(34, 1, 32));
            helper.assertBlockPresent(Blocks.FROSTED_ICE, new BlockPos(35, 1, 32));
            helper.assertBlockPresent(Blocks.WATER, new BlockPos(40, 1, 37));
            helper.assertTrue(wading.getY() >= helper.absolutePos(new BlockPos(44, 2, 32)).getY() - 0.01, "A wading Vankyu must step up onto the frozen surface");
            helper.assertBlockPresent(Blocks.FROSTED_ICE, new BlockPos(44, 1, 32));
            helper.succeed();
        });
    }
}
