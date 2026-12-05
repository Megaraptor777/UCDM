package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Monster Update VII (Ice, Wind and Fire): the six creatures' numbers, breaths, bursts, throws and dens. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MonsterUpdate7GameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000); pig.setHealth(5000);
        return pig;
    }
    private static boolean stats(LivingEntity mob, double health, double damage, double speed) {
        return mob.getMaxHealth() == health && mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage
                && Math.abs(mob.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1e-6 && mob.getAttributeValue(Attributes.STEP_HEIGHT) == 1;
    }
    private static <T extends Mob> T facing(GameTestHelper helper, EntityType<T> type, BlockPos pos, float yaw) {
        T mob = helper.spawnWithNoFreeWill(type, pos);
        mob.setYRot(yaw); mob.yBodyRot = yaw; mob.yHeadRot = yaw;
        return mob;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster7_attributes")
    public static void attributesAndImmunities(GameTestHelper helper) {
        floor(helper);
        var ape = helper.spawnWithNoFreeWill(MonsterUpdate7.BERINKONG.get(), new BlockPos(8, 2, 8));
        var newt = helper.spawnWithNoFreeWill(MonsterUpdate7.BOONGALONG.get(), new BlockPos(20, 2, 8));
        var fire = helper.spawnWithNoFreeWill(MonsterUpdate7.FIRE_LURKER.get(), new BlockPos(32, 2, 8));
        var ice = helper.spawnWithNoFreeWill(MonsterUpdate7.ICE_LURKER.get(), new BlockPos(48, 2, 8));
        var raptor = helper.spawnWithNoFreeWill(MonsterUpdate7.MEGALORAPTOR.get(), new BlockPos(8, 2, 40));
        var mogger = helper.spawnWithNoFreeWill(MonsterUpdate7.MOGGER.get(), new BlockPos(20, 2, 40));
        helper.assertTrue(stats(ape, 130, 15, 0.33), "Berinkong: 130 health, 15 damage, 0.33 speed, steps of 1");
        helper.assertTrue(stats(newt, 60, 10, 0.27), "Boongalong: 60 health, 10 damage, 0.27 speed, steps of 1");
        helper.assertTrue(stats(fire, 120, 16, 0.42), "Fire Lurker: 120 health, 16 damage, 0.42 speed, steps of 1");
        helper.assertTrue(stats(ice, 110, 15, 0.43), "Ice Lurker: 110 health, 15 damage, 0.43 speed, steps of 1");
        helper.assertTrue(stats(raptor, 50, 9, 0.47), "Megaloraptor: 50 health, 9 damage, 0.47 speed, steps of 1");
        helper.assertTrue(stats(mogger, 8, 4, 0.3), "Mogger: 8 health, 4 damage, 0.3 speed, steps of 1");
        helper.assertTrue(newt.fireImmune() && fire.fireImmune() && !fire.canBeAffected(new MobEffectInstance(MobEffects.POISON, 100)), "Fire never harms the Boongalong nor the Fire Lurker; poison not the Fire Lurker");
        helper.assertTrue(!ice.canFreeze() && !ice.canBeAffected(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100)) && !ice.canBeAffected(new MobEffectInstance(MobEffects.POISON, 100))
                && !ice.hurt(helper.getLevel().damageSources().freeze(), 10), "The Ice Lurker ignores freezing, slowness and poison");
        helper.assertTrue(!mogger.canFreeze() && !mogger.canBeAffected(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100)) && mogger.isNoGravity(), "The Mogger flies, immune to freezing and slowness");
        helper.assertTrue(!raptor.hurt(helper.getLevel().damageSources().fall(), 20) && raptor.getHealth() == 50, "The Megaloraptor takes no fall damage");
        for (var mob : new Mob[]{ape, newt, fire, ice, raptor, mogger}) mob.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster7_breath")
    public static void breathsBurnAndFreezeButSpareKin(GameTestHelper helper) {
        floor(helper);
        // Facing +x (yaw -90): prey right ahead of the mouths.
        var fire = facing(helper, MonsterUpdate7.FIRE_LURKER.get(), new BlockPos(10, 2, 16), -90);
        var burnt = pig(helper, new BlockPos(15, 2, 16));
        var kin = facing(helper, MonsterUpdate7.FIRE_LURKER.get(), new BlockPos(15, 2, 20), 0);
        fire.breathe(3);
        fire.puff(burnt);
        helper.assertTrue(5000 - burnt.getHealth() >= 2 * FireLurkerEntity.BREATH_DAMAGE - 0.01 && burnt.isOnFire(), "Both heads breathe: 5 each, through invulnerability frames, setting it alight; lost " + (5000 - burnt.getHealth()));
        float after = burnt.getHealth();
        fire.puff(burnt);
        helper.assertTrue(burnt.getHealth() < after, "The very next puff hurts again (no invulnerability frames)");
        helper.assertTrue(kin.getHealth() == kin.getMaxHealth(), "Never another Fire Lurker");
        var ice = facing(helper, MonsterUpdate7.ICE_LURKER.get(), new BlockPos(10, 2, 40), -90);
        var frozen = pig(helper, new BlockPos(15, 2, 40));
        ice.breathe(1);
        ice.puff(frozen);
        helper.assertTrue(frozen.getHealth() < 5000 && frozen.getTicksFrozen() > 0 && frozen.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "The freezing breath hurts, slows and freezes");
        var newt = facing(helper, MonsterUpdate7.BOONGALONG.get(), new BlockPos(40, 2, 16), -90);
        var lit = pig(helper, new BlockPos(43, 2, 16));
        var other = facing(helper, MonsterUpdate7.BOONGALONG.get(), new BlockPos(43, 2, 18), 0);
        newt.spit(lit);
        helper.assertTrue(5000 - lit.getHealth() >= BoongalongEntity.FLAME_DAMAGE - 0.01 && lit.isOnFire() && other.getHealth() == other.getMaxHealth(), "The Boongalong's flame burns its prey, never another Boongalong");
        for (var mob : new Mob[]{fire, burnt, kin, ice, frozen, newt, lit, other}) mob.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster7_blows")
    public static void berinkongStunsAndMegaloraptorBursts(GameTestHelper helper) {
        floor(helper);
        var ape = helper.spawnWithNoFreeWill(MonsterUpdate7.BERINKONG.get(), new BlockPos(10, 2, 10));
        var stunned = pig(helper, new BlockPos(12, 2, 10));
        helper.assertTrue(ape.doHurtTarget(stunned) && Paralysis.paralyzed(stunned), "A Berinkong blow stuns");
        var raptor = helper.spawnWithNoFreeWill(MonsterUpdate7.MEGALORAPTOR.get(), new BlockPos(32, 2, 32));
        var near = pig(helper, new BlockPos(34, 2, 32));
        var far = pig(helper, new BlockPos(32, 2, 45));
        raptor.burst();
        helper.assertTrue(5000 - near.getHealth() >= MegaloraptorEntity.BURST_DAMAGE && far.getHealth() == 5000 && raptor.getHealth() == raptor.getMaxHealth(),
                "The green burst: 25 around it, nothing far away, nothing to itself");
        for (var mob : new Mob[]{ape, stunned, raptor, near, far}) mob.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "monster7_mogger")
    public static void moggerThrowsSnowAndIceAndLivesInDens(GameTestHelper helper) {
        floor(helper);
        var mogger = helper.spawnWithNoFreeWill(MonsterUpdate7.MOGGER.get(), new BlockPos(10, 3, 20));
        var a = pig(helper, new BlockPos(16, 2, 20));
        var b = pig(helper, new BlockPos(16, 2, 30));
        var snowball = mogger.throwAt(a, false);
        helper.assertTrue(snowball instanceof MoggerEntity.FrostSnowball, "A snowball");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(5000 - a.getHealth() >= MoggerEntity.SNOWBALL_DAMAGE && a.getTicksFrozen() > 0, "The snowball hurts and freezes; lost " + (5000 - a.getHealth()));
            mogger.setPos(mogger.getX(), mogger.getY(), helper.absolutePos(new BlockPos(10, 3, 30)).getZ() + 0.5);
            mogger.throwAt(b, true);
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(5000 - b.getHealth() >= MoggerEntity.ICE_DAMAGE && b.getTicksFrozen() > 0, "The block of ice hurts more and freezes; lost " + (5000 - b.getHealth()));
                // A den: a dome of snow on an ice floor, open on one side.
                BlockPos den = new BlockPos(40, 2, 40);
                MoggerDenFeature.build(helper.getLevel(), helper.absolutePos(den), Direction.NORTH);
                helper.assertBlockPresent(Blocks.PACKED_ICE, den.below());
                helper.assertBlockPresent(Blocks.SNOW_BLOCK, den.above(MoggerDenFeature.RADIUS));
                helper.assertBlockPresent(Blocks.AIR, den.above());
                helper.assertBlockPresent(Blocks.AIR, den.north(MoggerDenFeature.RADIUS).above());
                for (var mob : new Mob[]{mogger, a, b}) mob.discard();
                helper.succeed();
            });
        });
    }
}
