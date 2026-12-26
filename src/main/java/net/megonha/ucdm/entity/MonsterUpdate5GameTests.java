package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Monster Update V (Vegetoscos): the three creatures' numbers and abilities, and the Bananosaurus grown by 40%. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MonsterUpdate5GameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        return pig;
    }
    private static boolean stats(LivingEntity mob, double health, double damage, double speed) {
        return mob.getMaxHealth() == health && mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage
                && Math.abs(mob.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1e-6 && mob.getAttributeValue(Attributes.STEP_HEIGHT) == 1;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster5_attributes")
    public static void attributesAndSizes(GameTestHelper helper) {
        floor(helper);
        var snake = helper.spawnWithNoFreeWill(MonsterUpdate5.SNAKARROT.get(), new BlockPos(8, 2, 8));
        var pepper = helper.spawnWithNoFreeWill(MonsterUpdate5.PIPIMENTOX.get(), new BlockPos(20, 2, 8));
        var morango = helper.spawnWithNoFreeWill(MonsterUpdate5.MORANGOCERATOPS.get(), new BlockPos(16, 2, 32));
        var banana = helper.spawnWithNoFreeWill(MonsterUpdate3.BANANOSAURUS.get(), new BlockPos(44, 2, 32));
        helper.assertTrue(stats(snake, 60, 11, 0.4), "Snakarrot: 60 health, 11 damage, 0.4 speed, steps of 1");
        helper.assertTrue(stats(pepper, 90, 16, 0.37), "Pipimentox: 90 health, 16 damage, 0.37 speed, steps of 1");
        helper.assertTrue(stats(morango, 120, 18, 0.3), "Morangoceratops: 120 health, 18 damage, 0.3 speed, steps of 1");
        helper.assertTrue(Math.abs(banana.getBbWidth() - 4.2F) < 1e-3 && Math.abs(banana.getBbHeight() - 7.56F) < 1e-3, "The Bananosaurus is 40% bigger: " + banana.getBbWidth() + " x " + banana.getBbHeight());
        helper.assertTrue(Math.abs(morango.getBbWidth() - banana.getBbWidth() * 0.64F) < 1e-3 && Math.abs(morango.getBbHeight() - banana.getBbHeight() * 0.64F) < 1e-2,
                "The Morangoceratops is 64% of the Bananosaurus (20% smaller, twice)");
        helper.assertTrue(Math.abs(snake.getBbHeight() - 4.9F) < 1e-3 && pepper.getBbHeight() > 6.5F, "The Snakarrot is as tall as its head; the Pipimentox is twice its model's size");
        helper.assertTrue(!snake.canBeAffected(new MobEffectInstance(MobEffects.POISON, 100)) && snake.canBeAffected(new MobEffectInstance(MobEffects.WEAKNESS, 100)), "Poison never touches the Snakarrot");
        helper.assertTrue(pepper.fireImmune() && !pepper.hurt(helper.getLevel().damageSources().lava(), 10), "Fire never harms the Pipimentox");
        helper.assertTrue(morango.isFood(new ItemStack(Items.HAY_BLOCK)) && !morango.isFood(new ItemStack(Items.WHEAT)), "Hay bales make Morangoceratops breed");
        helper.assertTrue(!MonsterUpdate.isPrey(morango) && MonsterUpdate.hunter(snake) && MonsterUpdate.hunter(pepper) && !MonsterUpdate.hunter(morango),
                "The Morangoceratops is never hunted; the Snakarrot and the Pipimentox hunt in packs");
        for (var mob : new Mob[]{snake, pepper, morango, banana}) mob.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster5_snakarrot")
    public static void snakarrotBitesWithPoison(GameTestHelper helper) {
        floor(helper);
        var snake = helper.spawnWithNoFreeWill(MonsterUpdate5.SNAKARROT.get(), new BlockPos(20, 2, 20));
        var pig = pig(helper, new BlockPos(22, 2, 20), 5000);
        boolean poisoned = false;
        snake.doHurtTarget(pig); helper.assertTrue(!pig.hasEffect(MobEffects.POISON), "Only a venomous strike poisons");
        snake.startStrike(pig, true); pig.invulnerableTime = 0; snake.doHurtTarget(pig); poisoned = pig.hasEffect(MobEffects.POISON);
        helper.assertTrue(pig.getHealth() < 5000 && poisoned && pig.getEffect(MobEffects.POISON).getAmplifier() == 1, "The bite of a venomous strike hurts and poisons (Poison II)");
        snake.discard(); pig.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "monster5_pipimentox")
    public static void pipimentoxBurnsGrabsAndHurls(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        var pepper = helper.spawnWithNoFreeWill(MonsterUpdate5.PIPIMENTOX.get(), new BlockPos(10, 2, 32));
        pepper.setYRot(-90); pepper.yBodyRot = -90;   // facing +x
        var burnt = pig(helper, new BlockPos(13, 2, 36), 5000);
        helper.assertTrue(pepper.doHurtTarget(burnt) && burnt.getRemainingFireTicks() > 100, "Its blow sets the victim on fire for 7 seconds");
        var near = pig(helper, new BlockPos(13, 2, 44), 5000);
        near.moveTo(pepper.getX() + 3.2, pepper.getY(), pepper.getZ());
        helper.assertTrue(pepper.isWithinMeleeAttackRange(near), "Its arms reach a block further: a pig 3.2 blocks away is within reach");
        near.discard();
        var pig = pig(helper, new BlockPos(13, 2, 32), 5000);
        helper.assertTrue(pepper.canGrab(pig) && !pepper.canGrab(helper.spawnWithNoFreeWill(MonsterUpdate3.BANANOSAURUS.get(), new BlockPos(40, 2, 10))), "It grabs only what is smaller than itself");
        pepper.grab(pig);
        helper.assertTrue(pig.getVehicle() == pepper && pepper.grip() == 1, "Lifted over its head");
        pig.stopRiding();
        helper.assertTrue(pig.getVehicle() == pepper, "The victim cannot climb down");
        // A wall of dirt in the way (as tall as the throw is high): thrown far, the pig smashes through it.
        for (int y = 2; y < 12; y++) for (int z = 30; z < 35; z++) helper.setBlock(new BlockPos(20, y, z), Blocks.DIRT);
        pepper.throwUp(false);
        pepper.hurl();
        helper.assertTrue(pig.getVehicle() == null && pig.getDeltaMovement().x > 1.5 && pepper.flying() == 1, "Hurled far ahead");
        helper.runAfterDelay(45, () -> {
            boolean broke = false;
            for (int y = 2; y < 12; y++) for (int z = 30; z < 35; z++) broke |= helper.getBlockState(new BlockPos(20, y, z)).isAir();
            helper.assertTrue(broke, "It smashed through the wall in its way");
            helper.assertTrue(pig.getHealth() <= 5000 - PipimentoxEntity.IMPACT_DAMAGE && pepper.flying() == 0, "And took a hard blow where it landed; lost " + (5000 - pig.getHealth()));
            // Thrown up instead: high into the air.
            var other = pig(helper, new BlockPos(13, 2, 50), 5000);
            pepper.grab(other); pepper.throwUp(true); pepper.hurl();
            helper.assertTrue(other.getDeltaMovement().y > 1.5 && pepper.flying() == 0, "Or straight up, for the fall to do the rest");
            for (var mob : new Mob[]{pepper, burnt, pig, other}) mob.discard();
            level.getEntitiesOfClass(BananosaurusEntity.class, new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(80)).forEach(Mob::discard);
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "monster5_morangoceratops")
    public static void morangoceratopsImpalesOnItsHorns(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        var morango = helper.spawnWithNoFreeWill(MonsterUpdate5.MORANGOCERATOPS.get(), new BlockPos(20, 2, 32));
        var pig = pig(helper, new BlockPos(26, 2, 32), 5000);
        morango.impale(level, pig);
        helper.assertTrue(pig.getHealth() <= 5000 - MorangoceratopsEntity.IMPALE_DAMAGE && pig.getVehicle() == morango && morango.state() == MorangoceratopsEntity.IMPALE,
                "25 damage, and the victim is left on its horns");
        pig.stopRiding();
        helper.assertTrue(pig.getVehicle() == morango, "The impaled cannot climb off");
        morango.positionRider(pig);
        var skewer = morango.skewer(MorangoceratopsEntity.impaleRaise(morango.tickCount));
        var ahead = net.minecraft.world.phys.Vec3.directionFromRotation(0, morango.yBodyRot).scale(skewer.z);
        helper.assertTrue(Math.abs(pig.getY(0.5) - (morango.getY() + skewer.y)) < 0.01 && Math.abs(pig.getX() - (morango.getX() + ahead.x)) < 0.01
                && Math.abs(pig.getZ() - (morango.getZ() + ahead.z)) < 0.01 && skewer.y > 3.5 && skewer.y < 5.5 && skewer.z > 2 && skewer.z < 4,
                "Run through the middle on the horns' line: " + skewer);
        float afterHit = pig.getHealth();
        helper.runAfterDelay(MorangoceratopsEntity.IMPALE_TICKS + 5, () -> {
            float lost = afterHit - pig.getHealth();
            helper.assertTrue(lost >= 3 * MorangoceratopsEntity.IMPALED_DAMAGE, "3 damage a second while it hangs there; lost " + lost);
            helper.assertTrue(pig.getVehicle() == null && morango.state() == MorangoceratopsEntity.CALM, "Then it is tossed away");
            morango.discard(); pig.discard(); helper.succeed();
        });
    }

    /** In the wild (its AI on, a survival player): whatever happens, nobody stays on its horns past the impale's 4 seconds. */
    @GameTest(template = "leap_arena", timeoutTicks = 700, batch = "monster5_morangoceratops_wild")
    public static void morangoceratopsAlwaysLetsGo(GameTestHelper helper) {
        floor(helper);
        var morango = helper.spawn(MonsterUpdate5.MORANGOCERATOPS.get(), new BlockPos(20, 2, 32));
        var player = ElectroniteGameTests.player(helper, new BlockPos(32, 2, 32));
        player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100000); player.setHealth(100000);
        int[] riding = {0, 0, 0};   // ticks on the horns in a row, the longest such run, impales seen
        for (int t = 1; t < 640; t++) {
            int tick = t;
            helper.runAfterDelay(t, () -> {
                if (tick > 65 && morango.getTarget() == null) morango.setTarget(player);
                if (player.getVehicle() == morango) { if (riding[0]++ == 0) riding[2]++; riding[1] = Math.max(riding[1], riding[0]); } else riding[0] = 0;
                if (tick == 600 && player.getVehicle() != morango) player.setPos(morango.position().add(0, 0, 12));   // keep it busy
            });
        }
        helper.runAfterDelay(650, () -> {
            helper.assertTrue(riding[2] >= 1, "It impaled the player at least once");
            helper.assertTrue(riding[1] <= MorangoceratopsEntity.IMPALE_TICKS + 5, "Nobody stays on its horns past 4 s: longest " + riding[1] + " ticks, " + riding[2] + " impales");
            morango.discard(); player.discard(); helper.succeed();
        });
    }

    /**
     * After a reload mid-impale the passenger comes back but the impale's state did not: it used to stay on the horns
     * for good. Now the count resumes (and ends) from the save, and a rider with no impale behind it is thrown off.
     */
    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "monster5_morangoceratops_reload")
    public static void morangoceratopsLetsGoAfterAReload(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        var resumed = helper.spawnWithNoFreeWill(MonsterUpdate5.MORANGOCERATOPS.get(), new BlockPos(16, 2, 32));
        var tag = new net.minecraft.nbt.CompoundTag(); resumed.addAdditionalSaveData(tag); tag.putInt("ImpaleTicks", 30); resumed.readAdditionalSaveData(tag);
        var first = pig(helper, new BlockPos(16, 2, 38), 5000); first.startRiding(resumed, true);
        var stray = helper.spawnWithNoFreeWill(MonsterUpdate5.MORANGOCERATOPS.get(), new BlockPos(40, 2, 32));
        var second = pig(helper, new BlockPos(40, 2, 38), 5000); second.startRiding(stray, true);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(first.getVehicle() == resumed && resumed.impaled() == first, "The impale picks up where the save left it");
            helper.assertTrue(second.getVehicle() == null, "A rider with no impale behind it is thrown off at once");
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(first.getVehicle() == null && resumed.state() == MorangoceratopsEntity.CALM, "And it ends when the count runs out");
                for (var mob : new Mob[]{resumed, stray, first, second}) mob.discard();
                helper.succeed();
            });
        });
    }
}
