package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.Config;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class BossConfigGameTests {
    private static void loadConfig(GameTestHelper helper) {
        // Also support test launchers that do not load SERVER configs before executing the suite.
        if (!Config.SPEC.isLoaded()) net.neoforged.fml.config.ConfigTracker.INSTANCE.loadConfigs(
                net.neoforged.fml.config.ModConfig.Type.SERVER,
                helper.getLevel().getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("serverconfig"));
    }
    private static List<Config.BossSettings> profiles() { return List.of(Config.SAURON, Config.ZASWORDER, Config.GAIA, Config.MONOCHROMATIC, Config.PENASYD); }
    private static List<EntityType<? extends net.minecraft.world.entity.monster.Monster>> types() {
        return List.of(UCDM.SAURON.get(), UCDM.ZASWORDER.get(), UCDM.GAIA.get(), UCDM.MONOCHROMATIC.get(), UCDM.PENASYD.get());
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "boss_config_attributes")
    public static void configChangesEveryBossAndReloadPreservesHealthPercentage(GameTestHelper helper) {
        loadConfig(helper);
        helper.assertTrue(Config.SPEC.isLoaded(), "Server config must be generated and loaded");
        for (int i = 0; i < profiles().size(); i++) {
            var profile = profiles().get(i); double health = profile.health.get(), damage = profile.baseDamage.get(), armor = profile.armor.get();
            try {
                profile.health.set(15000.0 + i); profile.baseDamage.set(42.0 + i); profile.armor.set(90.0 + i);
                var boss = helper.spawn(types().get(i), new BlockPos(32, 2, 32)); boss.setNoAi(true);
                helper.assertTrue(boss.getMaxHealth() == 15000 + i && boss.getHealth() == boss.getMaxHealth()
                        && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 42 + i && boss.getArmorValue() == 90 + i,
                        "Configured attributes must be applied to every boss without vanilla clamping");
                boss.setHealth(boss.getMaxHealth() / 2); var tag = new net.minecraft.nbt.CompoundTag(); boss.saveWithoutId(tag); boss.discard();
                profile.health.set(30000.0 + i * 2);
                var loaded = types().get(i).create(helper.getLevel()); loaded.load(tag); loaded.setUUID(java.util.UUID.randomUUID());
                helper.assertTrue(helper.getLevel().addFreshEntity(loaded), "Saved boss must rejoin the level");
                helper.assertTrue(loaded.getMaxHealth() == 30000 + i * 2 && loaded.getHealth() == loaded.getMaxHealth() / 2,
                        "Saved bosses must receive the new max health while preserving their percentage"); loaded.discard();
            } finally { profile.health.set(health); profile.baseDamage.set(damage); profile.armor.set(armor); }
        }
        helper.succeed();
    }
    /** A file from before an update: the old defaults become the new ones, the numbers the user chose stay. */
    @GameTest(template = "empty", timeoutTicks = 20, batch = "boss_config_upgrade")
    public static void oldDefaultsInAnOldFileMoveToTheNewOnes(GameTestHelper helper) {
        loadConfig(helper);
        helper.assertTrue(Config.SAURON_REVISION.get() == 1, "The file read by this server has been brought up to date");
        var damage = Config.SAURON.baseDamage; double before = damage.get();
        try {
            damage.set(300.0); Config.raise(damage, 300);
            helper.assertTrue(damage.get() == 400, "The old default moves on");
            damage.set(250.0); Config.raise(damage, 300);
            helper.assertTrue(damage.get() == 250, "A number of the user's own stays");
        } finally { damage.set(before); }
        helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "boss_config_skill_damage")
    public static void configuredSkillDamageReachesActualVictimsForAllFiveBosses(GameTestHelper helper) {
        loadConfig(helper);
        var level = helper.getLevel();
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(44, 2, 32)); cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000); cow.setHealth(10000);
        var sauron = helper.spawn(UCDM.SAURON.get(), new BlockPos(32, 2, 32)); sauron.setNoAi(true);
        var zasworder = helper.spawn(UCDM.ZASWORDER.get(), new BlockPos(32, 2, 32)); zasworder.setNoAi(true);
        var gaia = helper.spawn(UCDM.GAIA.get(), new BlockPos(32, 2, 32)); gaia.setNoAi(true);
        var mono = helper.spawn(UCDM.MONOCHROMATIC.get(), new BlockPos(32, 2, 32)); mono.setNoAi(true);
        var penasyd = helper.spawn(UCDM.PENASYD.get(), new BlockPos(32, 2, 32)); penasyd.setNoAi(true);
        var values = List.of(Config.SAURON.skills.get("fireball_hit"), Config.ZASWORDER.skills.get("primordial_slash"),
                Config.GAIA.skills.get("floral_bomb"), Config.MONOCHROMATIC.skills.get("solar_explosion"), Config.PENASYD.skills.get("gold_beam"));
        var old = values.stream().map(value -> value.get()).toList(); boolean desert = Config.PENASYD.passives.get("desert_bonus").get();
        try {
            for (var value : values) value.set(17.0); Config.PENASYD.passives.get("desert_bonus").set(false);
            double power = Config.FIREBALL_POWER.get(); Config.FIREBALL_POWER.set(0.0);
            var fireball = UCDM.SAURON_FIREBALL.get().create(level); fireball.setup(sauron, new net.minecraft.world.phys.Vec3(1, 0, 0)); fireball.setPos(cow.position());
            fireball.impact(level, cow); Config.FIREBALL_POWER.set(power);
            helper.assertTrue(cow.getHealth() == 9983, "Fireball contact must use configured damage");
            cow.invulnerableTime = 0; zasworder.primordial(level); for (int i = 0; i < 10; i++) zasworder.tickRings(level);
            helper.assertTrue(cow.getHealth() == 9966, "Primordial Slash must use configured damage");
            BossTargeting.revealAggressor(gaia, gaia.damageSources().mobAttack(cow));
            var bomb = helper.spawn(UCDM.FLORAL_BOMB.get(), new BlockPos(44, 2, 32)); bomb.setOwner(gaia); bomb.impact(level);
            helper.assertTrue(cow.getHealth() == 9949, "Floral Bomb must use configured damage");
            // what the bomb made grow at random must not stand between the cow and the next light
            for (BlockPos pos : BlockPos.betweenClosed(cow.blockPosition().offset(-10, 0, -10), cow.blockPosition().offset(10, 12, 10))) level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            mono.setPos(cow.position().add(6, 0, 0)); mono.solarExplosion(level); helper.assertTrue(cow.getHealth() == 9932, "Solar Explosion must use configured damage");
            penasyd.goldenBeam(level, cow); helper.assertTrue(cow.getHealth() == 9915, "Four golden beams must apply the configured combined damage once");
            helper.succeed();
        } finally {
            for (int i = 0; i < values.size(); i++) values.get(i).set(old.get(i)); Config.PENASYD.passives.get("desert_bonus").set(desert);
            sauron.discard(); zasworder.discard(); gaia.discard(); mono.discard(); penasyd.discard();
        }
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "boss_config_passives")
    public static void disablingPassivesStopsOxidationMidasAbsorptionAndSupremacy(GameTestHelper helper) {
        loadConfig(helper);
        var profiles = profiles(); var saved = new ArrayList<java.util.Map<String, Boolean>>();
        for (var profile : profiles) {
            var values = new java.util.LinkedHashMap<String, Boolean>(); profile.passives.forEach((key, value) -> values.put(key, value.get())); saved.add(values);
        }
        try {
            for (var profile : profiles) profile.passives.values().forEach(value -> value.set(false));
            var bossTypes = types();
            for (var type : bossTypes) {
                var boss = helper.spawn(type, new BlockPos(32, 2, 32)); boss.setNoAi(true); float health = boss.getHealth();
                helper.assertTrue(boss.hurt(boss.damageSources().cactus(), 10) && boss.getHealth() < health
                        && boss.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 100)),
                        "Disabling immunities must restore cactus and potion susceptibility for each boss"); boss.discard();
            }
            var sword = new ItemStack(Items.NETHERITE_SWORD);
            helper.assertTrue(PrimordialOxidation.convert(sword) == sword, "Disabling oxidation must preserve metal equipment");
            var mono = helper.spawn(UCDM.MONOCHROMATIC.get(), new BlockPos(32, 2, 32)); mono.setNoAi(true); mono.setHealth(5000);
            var sauron = helper.spawn(UCDM.SAURON.get(), new BlockPos(36, 2, 32)); sauron.setNoAi(true);
            var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(40, 2, 32)); zombie.setNoAi(true);
            helper.assertTrue(BossTargeting.validVictim(zombie, mono), "Disabling Supremacy must allow mobs to target Monochromatic");
            mono.hurt(EnergyBeams.source(sauron), 100);
            helper.assertTrue(mono.getHealth() < 5000, "Disabling absorption and Supremacy must let beams hurt Monochromatic");
            var penasyd = helper.spawn(UCDM.PENASYD.get(), new BlockPos(44, 2, 32)); penasyd.setNoAi(true); penasyd.setHealth(500);
            var gold = helper.spawnItem(Items.GOLD_INGOT, new BlockPos(44, 2, 32));
            helper.assertTrue(!PenasydGold.consumeOne(penasyd) && !gold.isRemoved() && penasyd.getHealth() == 500, "Disabled greed must not consume gold");
            var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(48, 2, 32)); penasyd.strike(cow);
            var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, cow.getBoundingBox().inflate(2));
            helper.assertTrue(drops.stream().anyMatch(item -> item.getItem().is(Items.BEEF)), "Disabled Midas must preserve ordinary animal loot");
            mono.discard(); sauron.discard(); penasyd.discard(); helper.succeed();
        } finally {
            for (int i = 0; i < profiles.size(); i++) {
                var values = saved.get(i); profiles.get(i).passives.forEach((key, value) -> value.set(values.get(key)));
            }
        }
    }
    @GameTest(template = "leap_arena", timeoutTicks = 50, batch = "boss_config_regeneration")
    public static void disabledRegenerationDoesNotHealBosses(GameTestHelper helper) {
        loadConfig(helper);
        var profiles = profiles(); var old = profiles.stream().map(profile -> profile.passives.get("regeneration").get()).toList();
        boolean solar = Config.MONOCHROMATIC.passives.get("solar_regeneration").get();
        var bosses = new ArrayList<net.minecraft.world.entity.monster.Monster>();
        for (int i = 0; i < profiles.size(); i++) {
            profiles.get(i).passives.get("regeneration").set(false);
            var boss = helper.spawn(types().get(i), new BlockPos(8 + i * 10, 2, 32)); boss.setNoAi(true); boss.setHealth(500); bosses.add(boss);
        }
        Config.MONOCHROMATIC.passives.get("solar_regeneration").set(false);
        helper.runAtTickTime(42, () -> {
            try {
                for (var boss : bosses) helper.assertTrue(boss.getHealth() == 500, "Disabled regeneration must leave health unchanged"); helper.succeed();
            } finally {
                for (int i = 0; i < profiles.size(); i++) profiles.get(i).passives.get("regeneration").set(old.get(i));
                Config.MONOCHROMATIC.passives.get("solar_regeneration").set(solar); bosses.forEach(net.minecraft.world.entity.Entity::discard);
            }
        });
    }
}
