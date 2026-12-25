package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Monster Update IV: the five creatures' numbers and abilities, and the Flighter no longer crashing when its prey dies mid-dive. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MonsterUpdate4GameTests {
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return pig;
    }
    private static boolean stats(LivingEntity mob, double health, double damage, double speed) {
        return mob.getMaxHealth() == health && (damage < 0 || mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == damage)
                && Math.abs(mob.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1e-6;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster4_attributes")
    public static void attributesAndSizes(GameTestHelper helper) {
        floor(helper);
        var apple = helper.spawnWithNoFreeWill(MonsterUpdate4.APPLENITE.get(), new BlockPos(5, 2, 5));
        var beet = helper.spawnWithNoFreeWill(MonsterUpdate4.BETERABIX.get(), new BlockPos(8, 2, 5));
        var kazuo = helper.spawnWithNoFreeWill(MonsterUpdate4.KILLER_KAZUO.get(), new BlockPos(14, 2, 10));
        var giga = helper.spawnWithNoFreeWill(MonsterUpdate4.GIGA_LURKER.get(), new BlockPos(32, 2, 32));
        var speedon = helper.spawnWithNoFreeWill(MonsterUpdate4.SPEEDON.get(), new BlockPos(52, 2, 10));
        helper.assertTrue(stats(apple, 4, -1, 0.35), "Applenite: 4 health, 0.35 speed");
        helper.assertTrue(stats(beet, 8, 5, 0.35), "Beterabix: 8 health, 5 damage, 0.35 speed");
        helper.assertTrue(stats(kazuo, 120, 16, 0.35) && kazuo.getAttributeValue(Attributes.STEP_HEIGHT) == 1, "Killer Kazuo: 120 health, 16 damage, 0.35 speed, steps of 1");
        helper.assertTrue(stats(giga, 300, 28, 0.33) && giga.getAttributeValue(Attributes.STEP_HEIGHT) == 1, "Giga Lurker: 300 health, 28 damage, 0.33 speed, steps of 1");
        helper.assertTrue(stats(speedon, 40, 6, 0.57) && speedon.getAttributeValue(Attributes.STEP_HEIGHT) == 1, "Speedon: 40 health, 6 damage, 0.57 speed, steps of 1");
        helper.assertTrue(kazuo.getBbHeight() == 4.5F && kazuo.getBbWidth() == 3.6F && giga.getBbHeight() > 8 && giga.getBbWidth() > 7, "The Killer Kazuo is four and a half blocks tall, the Giga Lurker over eight");
        for (var item : new net.minecraft.world.item.Item[]{Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS, Items.TORCHFLOWER_SEEDS})
            helper.assertTrue(apple.isFood(new ItemStack(item)) && beet.isFood(new ItemStack(item)), "Both breed with any seed: " + item);
        helper.assertTrue(!MonsterUpdate.isPrey(apple) && !MonsterUpdate.isPrey(beet), "The vegetable folk are not hunted");
        for (var mob : new Mob[]{apple, beet, kazuo, giga, speedon}) mob.discard();
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "monster4_breeding")
    public static void appleniteBreedsWithSeedsIntoASmallerYoungOne(GameTestHelper helper) {
        floor(helper);
        var first = helper.spawn(MonsterUpdate4.APPLENITE.get(), new BlockPos(30, 2, 30));
        var second = helper.spawn(MonsterUpdate4.APPLENITE.get(), new BlockPos(31, 2, 30));
        first.setInLove(null); second.setInLove(null);
        helper.succeedWhen(() -> {
            var all = helper.getLevel().getEntitiesOfClass(AppleniteEntity.class, new AABB(first.blockPosition()).inflate(10));
            helper.assertTrue(all.stream().anyMatch(AppleniteEntity::isBaby), "Two Applenites in love have a young one");
            all.forEach(AppleniteEntity::discard);
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "monster4_beterabix")
    public static void beterabixAttackInAGroupWhenProvoked(GameTestHelper helper) {
        floor(helper);
        var group = new BeterabixEntity[3];
        for (int i = 0; i < 3; i++) group[i] = helper.spawn(MonsterUpdate4.BETERABIX.get(), new BlockPos(28 + i * 2, 2, 30));
        var attacker = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(30, 2, 36));
        group[0].hurt(helper.getLevel().damageSources().mobAttack(attacker), 1);
        helper.succeedWhen(() -> {
            for (var beet : group) helper.assertTrue(beet.getTarget() == attacker, "Every Beterabix nearby turns on the attacker");
            for (var beet : group) beet.discard();
            attacker.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "monster4_kazuo")
    public static void killerKazuoSlamStuns(GameTestHelper helper) {
        floor(helper);
        var kazuo = helper.spawnWithNoFreeWill(MonsterUpdate4.KILLER_KAZUO.get(), new BlockPos(30, 2, 30));
        var pig = pig(helper, new BlockPos(32, 2, 30), 500);
        helper.assertTrue(kazuo.doHurtTarget(pig), "The slam lands");
        helper.assertTrue(500 - pig.getHealth() >= 16 && Paralysis.paralyzed(pig) && pig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                "16 damage and the victim is stunned; lost " + (500 - pig.getHealth()));
        kazuo.discard(); pig.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "monster4_giga")
    public static void gigaLurkerPoisonsSpitsAndIsFeared(GameTestHelper helper) {
        floor(helper);
        var giga = helper.spawnWithNoFreeWill(MonsterUpdate4.GIGA_LURKER.get(), new BlockPos(20, 2, 32));
        var pig = pig(helper, new BlockPos(26, 2, 32), 500);
        helper.assertTrue(giga.doHurtTarget(pig) && 500 - pig.getHealth() >= 28 && pig.hasEffect(MobEffects.POISON), "28 damage and poison with every bite");
        helper.assertTrue(!giga.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "Immune to poison");
        var spit = giga.spit(pig);
        helper.assertTrue(spit != null && spit.isAlive(), "It spits venom");
        var zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(44, 2, 32));
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(zombie.goalSelector.getAvailableGoals().stream().anyMatch(goal -> goal.getGoal() instanceof GigaLurkerEntity.FleeGoal)
                    && GigaLurkerEntity.fears(zombie, giga), "A smaller, weaker monster is afraid of it");
            helper.assertTrue(pig.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof GigaLurkerEntity.FleeGoal), "Animals are not given the monsters' fear");
            giga.discard(); pig.discard(); zombie.discard(); spit.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "monster4_speedon")
    public static void speedonStrikesWithLightningAndRunsOnWater(GameTestHelper helper) {
        floor(helper);
        for (int x = 40; x < 56; x++) for (int z = 40; z < 56; z++) { helper.setBlock(new BlockPos(x, 1, z), Blocks.WATER); helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE); }
        var speedon = helper.spawnWithNoFreeWill(MonsterUpdate4.SPEEDON.get(), new BlockPos(20, 2, 20));
        var pig = pig(helper, new BlockPos(22, 2, 20), 500);
        helper.assertTrue(speedon.doHurtTarget(pig), "The blow lands");
        helper.assertTrue(500 - pig.getHealth() >= 6 + SpeedonEntity.BOLT_DAMAGE && pig.isOnFire(), "The blow and its bolt of lightning, which sets it alight; lost " + (500 - pig.getHealth()));
        helper.assertTrue(!helper.getLevel().getEntitiesOfClass(LightningBolt.class, new AABB(pig.blockPosition()).inflate(4)).isEmpty(), "A bolt falls on the victim");
        helper.assertTrue(!speedon.hurt(helper.getLevel().damageSources().lightningBolt(), 50) && speedon.getHealth() == 40, "Lightning never hurts it");
        var runner = helper.spawnWithNoFreeWill(MonsterUpdate4.SPEEDON.get(), new BlockPos(48, 3, 48));
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(!runner.isUnderWater() && runner.getY() > helper.absolutePos(new BlockPos(48, 1, 48)).getY() + 0.7, "It stands on the water, y " + runner.getY());
            speedon.discard(); pig.discard(); runner.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "monster4_flighter")
    public static void flighterSwoopSurvivesItsPreyDying(GameTestHelper helper) {
        floor(helper);
        var pig = pig(helper, new BlockPos(32, 2, 32), 1000);
        FlighterEntity flighter = helper.spawn(MonsterUpdate3.FLIGHTER.get(), new BlockPos(32, 12, 26));
        flighter.setStamina(FlighterEntity.STAMINA);   // one born tired would land instead of diving
        int[] after = {-1};
        helper.onEachTick(() -> {
            if (after[0] < 0) {
                if (!flighter.swooping()) { flighter.setTarget(pig); flighter.swoopNow = true; return; }
                pig.kill(); after[0] = 0;              // the prey dies mid-dive...
            } else if (++after[0] == 1) flighter.setTarget(null);   // ...and is dropped as a target while the dive still runs
            else if (after[0] == 20) {
                helper.assertTrue(flighter.isAlive() && !flighter.swooping(), "The dive simply ends and it pulls up");
                flighter.discard(); helper.succeed();
            }
        });
    }
}
