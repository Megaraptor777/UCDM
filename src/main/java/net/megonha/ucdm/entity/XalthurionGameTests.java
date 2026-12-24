package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Xal'thurion, the Elder of Humanity: numbers, passives and skills. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class XalthurionGameTests {
    private static XalthurionEntity xal(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.XALTHURION.get(), pos); boss.setNoAi(true); boss.setYRot(0); boss.setYBodyRot(0); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "xalthurion_attributes")
    public static void attributesCategorySizeAndImmunities(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 2600 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 280 && boss.getArmorValue() == 20
                && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.45) < 1e-6 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 3,
                "Xal'thurion: 2600 health, 280 damage, 20 armor, 0.45 speed, full knockback resistance, 128 tracking, 3 reach");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ELDERS && boss.getBbHeight() > 12, "An Elder, twice the model's size");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.explosion(null, null), 100)
                && !boss.hurt(sources.inFire(), 100) && !boss.hurt(sources.lava(), 100) && boss.fireImmune()
                && !boss.addEffect(new MobEffectInstance(MobEffects.WITHER, 100)), "Immune to falls, cacti, explosions, fire and potions");
        boss.setHealth(1000);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(boss.getHealth() >= 1004, "Continuous regeneration, 10 health per second, got " + boss.getHealth());
            boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "xalthurion_supremacy")
    public static void noDemonEverTargetsOrHurtsHim(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 32));
        var scathrax = helper.spawn(UCDM.SCATHRAX.get(), new BlockPos(50, 2, 50)); scathrax.setNoAi(true);
        var zasworder = helper.spawn(UCDM.ZASWORDER.get(), new BlockPos(12, 2, 50)); zasworder.setNoAi(true);
        scathrax.setTarget(boss); zasworder.setTarget(boss);
        helper.assertTrue(scathrax.getTarget() == null && zasworder.getTarget() == null, "Neither a Pentagon nor a Primordial Demon takes him as a target");
        helper.assertTrue(!BossTargeting.validVictim(scathrax, boss) && !BossTargeting.validVictim(zasworder, boss), "Their skills never pick him");
        helper.assertTrue(!boss.hurt(boss.damageSources().mobAttack(scathrax), 50) && !boss.hurt(boss.damageSources().mobAttack(zasworder), 50)
                && boss.getHealth() == 2600, "No demon can hurt him");
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(40, 2, 32));
        helper.assertTrue(boss.hurt(boss.damageSources().mobAttack(zombie), 50), "Anything else still can");
        boss.discard(); scathrax.discard(); zasworder.discard(); zombie.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "xalthurion_death_ray")
    public static void deathRayBurnsSixFoesEveryTickWithWither(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 16));
        Pig[] pigs = new Pig[7];
        for (int i = 0; i < 6; i++) pigs[i] = pig(helper, new BlockPos(26 + i * 2, 2, 38), 20000);
        pigs[6] = pig(helper, new BlockPos(32, 2, 60), 20000);
        for (Pig pig : pigs) pig.setNoGravity(true);
        boss.setTarget(pigs[2]);
        boss.begin(XalthurionEntity.DEATH_RAY, 280);
        helper.runAfterDelay(XalthurionEntity.RAY_CAST + 4, () -> {
            for (int i = 0; i < 6; i++) {
                float lost = 20000 - pigs[i].getHealth();
                helper.assertTrue(lost >= 25 * 35 && pigs[i].hasEffect(MobEffects.WITHER), "Beam on foe " + i + ": 25 damage and wither every tick, ignoring invulnerability; lost " + lost);
            }
            helper.assertTrue(pigs[6].getHealth() == 20000, "No more than six foes at once");
            boss.discard(); for (Pig pig : pigs) pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "xalthurion_blast")
    public static void demonicExplosionDeals360AndWitherWithinEightBlocks(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 32));
        var near = pig(helper, new BlockPos(37, 2, 32), 5000);
        var far = pig(helper, new BlockPos(32, 2, 48), 5000);
        boss.explode(helper.getLevel());
        helper.assertTrue(5000 - near.getHealth() >= 360 && near.hasEffect(MobEffects.WITHER) && far.getHealth() == 5000,
                "360 damage and wither within 8 blocks, nothing beyond; lost " + (5000 - near.getHealth()));
        helper.assertTrue(boss.getHealth() == 2600, "His own explosion never hurts him");
        boss.discard(); near.discard(); far.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "xalthurion_telekinesis")
    public static void telekinesisLiftsHoldsAndHurls(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 16));
        var pig = pig(helper, new BlockPos(32, 2, 32), 500);
        double startY = pig.getY();
        boss.setTarget(pig);
        boss.begin(XalthurionEntity.TELEKINESIS, 300);
        helper.runAfterDelay(XalthurionEntity.TELE_GRAB + 18, () -> {
            helper.assertTrue(boss.heldVictims().contains(pig) && pig.getY() > startY + 1.5, "His mind lifts it into the air, y " + pig.getY());
            helper.runAfterDelay(XalthurionEntity.TELE_THROW - XalthurionEntity.TELE_GRAB - 18 + 2, () -> {
                helper.assertTrue(pig.getDeltaMovement().length() > 0.8 && pig.getHealth() == 500, "Then hurls it, without hurting it by itself; speed " + pig.getDeltaMovement().length());
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "xalthurion_pentagon")
    public static void pentagonCallsOneLoyalDemonThatLeavesNothingBehind(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 20));
        var pig = pig(helper, new BlockPos(32, 2, 56), 2000);
        boss.setTarget(pig);
        boss.begin(XalthurionEntity.PENTAGON, 1500);
        helper.runAfterDelay(XalthurionEntity.PENTAGON_RISE + 2, () -> {
            var servants = helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(boss.blockPosition()).inflate(40), m -> XalthurionRules.isServant(m) && DryoskelRules.serves(m, boss));
            helper.assertTrue(servants.size() == 1, "Exactly one demon answers, got " + servants.size());
            Mob demon = servants.get(0);
            helper.assertTrue(BossCategory.of(demon) == BossCategory.PENTAGON_DEMONS && demon.getTarget() == pig, "One of the five Pentagon Demons, hunting his prey: " + demon.getType());
            demon.setTarget(boss);
            helper.assertTrue(demon.getTarget() == pig && !boss.hurt(boss.damageSources().mobAttack(demon), 50) && !BossTargeting.validVictim(boss, demon),
                    "It never turns on him, and neither side can hurt the other");
            Vec3 at = demon.position();
            demon.kill();
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(demon.isRemoved() && helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(at)).inflate(12)).isEmpty(),
                        "Slain, it dissolves without loot");
                var second = XalthurionRules.summon(boss, helper.getLevel(), pig, boss.position().add(0, 0, 10));
                second.getPersistentData().putLong(XalthurionRules.SERVANT_UNTIL, helper.getLevel().getGameTime());
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(second.isRemoved(), "After its 45 s it dissolves");
                    boss.discard(); pig.discard(); helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "xalthurion_dissect")
    public static void dissectCutsFurtherThanScathrax(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(32, 2, 10));
        var pig = pig(helper, new BlockPos(32, 7, 30), 5000); pig.setNoGravity(true);   // 20 blocks away, past the reach of Scathrax's cuts
        Vec3 direction = pig.position().add(0, pig.getBbHeight() / 2, 0).subtract(boss.chest()).normalize();
        boss.slash(helper.getLevel(), direction, false, 1);
        helper.assertTrue(5000 - pig.getHealth() >= 180, "Each cut deals 180, up to 24 blocks away; lost " + (5000 - pig.getHealth()));
        boss.beginDissect();
        helper.assertTrue(boss.slashCount() >= 6 && boss.slashCount() <= 11, "Six to eleven cuts, got " + boss.slashCount());
        boss.discard(); pig.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "xalthurion_leap")
    public static void temporalLeapLandsBesideThePrey(GameTestHelper helper) {
        floor(helper);
        var boss = xal(helper, new BlockPos(10, 2, 32));
        var pig = pig(helper, new BlockPos(50, 2, 32), 100);
        double start = boss.position().distanceTo(pig.position());
        helper.assertTrue(boss.startLeap(helper.getLevel(), pig), "He finds a spot beside his prey");
        helper.runAfterDelay(XalthurionEntity.LEAP_CAST + 2, () -> {
            double now = boss.position().distanceTo(pig.position());
            helper.assertTrue(now < 10 && now < start - 20 && !boss.isLeaping() && !boss.isNoGravity(), "Almost a teleport: he lands right beside it, distance " + now);
            boss.discard(); pig.discard(); helper.succeed();
        });
    }
}
