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
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Lord Golem, the Ideal Elder: numbers, passives and skills. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class LordGolemGameTests {
    private static LordGolemEntity golem(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.LORD_GOLEM.get(), pos); boss.setNoAi(true); boss.setYRot(0); boss.setYBodyRot(0); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static boolean air(GameTestHelper helper, int x, int y, int z) { return helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(x, y, z))).isAir(); }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "lord_golem_attributes")
    public static void attributesCategorySizeAndImmunities(GameTestHelper helper) {
        floor(helper);
        var boss = golem(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 3000 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 300 && boss.getArmorValue() == 32
                && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.4) < 1e-6 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 3,
                "Lord Golem: 3000 health, 300 damage, 32 armor, 0.4 speed, full knockback resistance, 128 tracking, 3 reach");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ELDERS && boss.getBbHeight() > 12 && boss.getBbWidth() > 6.5, "An Elder, three times the model's size");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.explosion(null, null), 100)
                && !boss.hurt(sources.inFire(), 100) && !boss.hurt(sources.lava(), 100) && boss.fireImmune()
                && !boss.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100)), "Immune to falls, cacti, explosions, fire and potions");
        helper.assertTrue(net.megonha.ucdm.Config.LORD_GOLEM.regeneration() > net.megonha.ucdm.Config.KING_LURKER.regeneration()
                && net.megonha.ucdm.Config.LORD_GOLEM.regeneration() > net.megonha.ucdm.Config.XALTHURION.regeneration()
                && net.megonha.ucdm.Config.LORD_GOLEM.regeneration() > net.megonha.ucdm.Config.LUSHFIEND.regeneration()
                && net.megonha.ucdm.Config.LORD_GOLEM.regeneration() > net.megonha.ucdm.Config.MOTHOK.regeneration(), "It heals faster than every other Elder");
        boss.setHealth(1000);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(boss.getHealth() >= 1006, "Continuous regeneration, 14 health per second, got " + boss.getHealth());
            boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "lord_golem_laser")
    public static void eyeRayBurnsEverythingInTheBeamEveryTick(GameTestHelper helper) {
        floor(helper);
        var boss = golem(helper, new BlockPos(32, 2, 10));
        Pig first = pig(helper, new BlockPos(32, 6, 34), 5000), second = pig(helper, new BlockPos(32, 6, 38), 5000);   // one behind the other, in the air
        first.setNoGravity(true); second.setNoGravity(true);
        boss.setTarget(first);
        boss.beginLaser(false);
        helper.runAfterDelay(LordGolemEntity.LASER_START + 10, () -> {
            for (Pig pig : new Pig[]{first, second}) {
                float lost = 5000 - pig.getHealth();
                helper.assertTrue(lost >= 32 * 9 && pig.isOnFire(), "32 damage per tick, ignoring invulnerability, and set alight, through the whole beam; lost " + lost);
            }
            boss.discard(); first.discard(); second.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "lord_golem_melt")
    public static void eyeRayMeltsObsidianButNotBedrock(GameTestHelper helper) {
        floor(helper);
        for (int x = 29; x <= 35; x++) for (int y = 2; y <= 12; y++) { helper.setBlock(new BlockPos(x, y, 26), Blocks.OBSIDIAN); helper.setBlock(new BlockPos(x, y, 46), Blocks.BEDROCK); }
        var boss = golem(helper, new BlockPos(32, 2, 10));
        var pig = pig(helper, new BlockPos(32, 2, 40), 100);
        boss.setTarget(pig);
        boss.beginLaser(false);
        helper.runAfterDelay(LordGolemEntity.LASER_CAST + 2, () -> {
            int melted = 0;
            for (int x = 29; x <= 35; x++) for (int y = 2; y <= 12; y++)   // melted blocks are left as air, or as the fire the laser lit there
                if (!helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(x, y, 26))).is(Blocks.OBSIDIAN)) melted++;
            helper.assertTrue(melted >= 1, "Held on it long enough, the laser melts obsidian");
            boss.discard(); pig.discard();
            helper.runAfterDelay(1, () -> {
                for (int x = 29; x <= 35; x++) for (int y = 2; y <= 12; y++) helper.assertBlockPresent(Blocks.BEDROCK, new BlockPos(x, y, 46));
                helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "lord_golem_concentrated")
    public static void concentratedRayDisintegratesTheGround(GameTestHelper helper) {
        floor(helper);
        var boss = golem(helper, new BlockPos(32, 2, 8));
        var pig = pig(helper, new BlockPos(32, 2, 30), 20000);
        boss.setTarget(pig);
        boss.beginLaser(true);
        helper.runAfterDelay(LordGolemEntity.LASER_START + 12, () -> {
            int gone = 0;
            for (int x = 20; x < 45; x++) for (int z = 14; z < 62; z++) if (air(helper, x, 1, z)) gone++;
            helper.assertTrue(boss.concentrated() && gone >= 10, "The huge ray vaporises the ground it touches, " + gone + " blocks");
            helper.assertTrue(20000 - pig.getHealth() >= 64 * 10, "Twice the damage per tick; lost " + (20000 - pig.getHealth()));
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "lord_golem_roll")
    public static void scaledArmadilloRollsThroughWallsAndFoes(GameTestHelper helper) {
        floor(helper);
        for (int y = 2; y <= 5; y++) for (int z = 27; z <= 37; z++) helper.setBlock(new BlockPos(24, y, z), Blocks.DIRT);   // low enough to see the prey over it
        var boss = golem(helper, new BlockPos(10, 2, 32)); boss.setNoAi(false);   // a mob without AI does not move at all
        var pig = pig(helper, new BlockPos(44, 2, 32), 5000);
        double startX = boss.getX();
        boss.setTarget(pig);
        boss.begin(LordGolemEntity.ROLL, 360);
        helper.runAfterDelay(LordGolemEntity.ROLL_END + 2, () -> {
            helper.assertTrue(boss.getX() > startX + 20, "It rolled across the arena, x " + boss.getX());
            helper.assertTrue(air(helper, 24, 3, 32) && air(helper, 24, 5, 32), "Ploughing straight through the wall");
            helper.assertTrue(5000 - pig.getHealth() >= 500, "500 damage to what it rolls over; lost " + (5000 - pig.getHealth()));
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "lord_golem_blast")
    public static void idealExplosionDeals600AndParalysesWithinNineBlocks(GameTestHelper helper) {
        floor(helper);
        var boss = golem(helper, new BlockPos(32, 2, 32));
        var near = pig(helper, new BlockPos(38, 2, 32), 5000);
        var far = pig(helper, new BlockPos(32, 2, 50), 5000);
        boss.explode(helper.getLevel());
        helper.assertTrue(5000 - near.getHealth() >= 600 && Paralysis.paralyzed(near) && far.getHealth() == 5000 && !Paralysis.paralyzed(far),
                "600 damage and paralysis within 9 blocks, nothing beyond; lost " + (5000 - near.getHealth()));
        helper.assertTrue(boss.getHealth() == 3000, "Its own explosion never hurts it");
        boss.discard(); near.discard(); far.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "lord_golem_spikes")
    public static void idealSpikesImpaleUpToTenFoes(GameTestHelper helper) {
        floor(helper);
        var boss = golem(helper, new BlockPos(32, 2, 32));
        Pig[] pigs = new Pig[12];
        for (int i = 0; i < 12; i++) pigs[i] = pig(helper, new BlockPos(20 + (i % 6) * 5, 2, i < 6 ? 20 : 44), 5000);
        int hit = boss.impale(helper.getLevel(), pigs[0]);
        int hurt = 0;
        for (Pig pig : pigs) if (pig.getHealth() < 5000) {
            hurt++;
            helper.assertTrue(5000 - pig.getHealth() >= 300 && Paralysis.paralyzed(pig), "300 damage and paralysis for each impaled foe");
        }
        helper.assertTrue(hit == 10 && hurt == 10, "No more than ten foes at once, got " + hurt);
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(IdealSpikeEntity.class, new AABB(boss.blockPosition()).inflate(30)).size() >= 10, "A giant spike under each of them");
        boss.discard(); for (Pig pig : pigs) pig.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "lord_golem_boulder")
    public static void municipalBoulderTearsUpTheGroundAndCrushes(GameTestHelper helper) {
        floor(helper);
        for (int x = 26; x < 39; x++) for (int z = 16; z < 30; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.DIRT);
        var boss = golem(helper, new BlockPos(32, 2, 12));
        var pig = pig(helper, new BlockPos(32, 2, 44), 5000);
        boss.setTarget(pig);
        boss.begin(LordGolemEntity.BOULDER, 320);
        helper.runAfterDelay(LordGolemEntity.BOULDER_RIP + 2, () -> {
            var rocks = helper.getLevel().getEntitiesOfClass(GolemBoulderEntity.class, new AABB(boss.blockPosition()).inflate(20));
            helper.assertTrue(rocks.size() == 1 && rocks.get(0).isHeld(), "It tears a chunk out of the ground and lifts it");
            helper.runAfterDelay(LordGolemEntity.BOULDER_THROW - LordGolemEntity.BOULDER_RIP + 40, () -> {
                helper.assertTrue(rocks.get(0).isRemoved() && 5000 - pig.getHealth() >= 800, "Hurled, it crushes its target: 800 damage; lost " + (5000 - pig.getHealth()));
                int crater = 0;
                for (int x = 20; x <= 44; x++) for (int z = 32; z <= 56; z++) if (air(helper, x, 1, z)) crater++;
                helper.assertTrue(crater >= 100, "It blasts a huge crater where it lands, " + crater + " floor blocks broken");
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }
}
