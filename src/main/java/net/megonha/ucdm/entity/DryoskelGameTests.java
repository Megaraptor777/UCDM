package net.megonha.ucdm.entity;

import java.util.HashSet;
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
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Dryoskel, the Demon of the Deadly Jungle: numbers, passives and skills. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class DryoskelGameTests {
    private static DryoskelEntity dryoskel(GameTestHelper helper, BlockPos pos, boolean ai) {
        var boss = helper.spawn(UCDM.DRYOSKEL.get(), pos); boss.setNoAi(!ai); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "dryoskel_attributes")
    public static void attributesCategoryAndImmunities(GameTestHelper helper) {
        floor(helper);
        var boss = dryoskel(helper, new BlockPos(32, 2, 32), false);
        helper.assertTrue(boss.getMaxHealth() == 1250 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 90 && boss.getArmorValue() == 10
                && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.43) < 1e-6 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128, "Dryoskel: 1250 health, 90 damage, 10 armor, 0.43 speed, full knockback resistance, 128 tracking");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.PENTAGON_DEMONS, "Dryoskel is a Pentagon Demon");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.explosion(null, null), 100)
                && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)) && boss.getHealth() == 1250, "Immune to falls, cacti, explosions and potions");
        boss.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "dryoskel_touch")
    public static void poisonousTouchAndSupremacy(GameTestHelper helper) {
        floor(helper);
        var boss = dryoskel(helper, new BlockPos(32, 2, 32), false);
        var pig = pig(helper, new BlockPos(34, 2, 32), 500);
        helper.assertTrue(boss.doHurtTarget(pig) && pig.hasEffect(MobEffects.POISON), "Every blow poisons");
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(40, 2, 32));
        zombie.setTarget(boss);
        helper.assertTrue(zombie.getTarget() == null, "A monster with less than 100 health never targets Dryoskel");
        var ravager = helper.spawnWithNoFreeWill(EntityType.RAVAGER, new BlockPos(44, 2, 40));
        ravager.setTarget(boss);
        helper.assertTrue(ravager.getTarget() == boss, "A monster with 100 health or more is not afraid");
        boss.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "dryoskel_sense")
    public static void supernaturalSenseDodgesEveryProjectileAndSomeBlows(GameTestHelper helper) {
        floor(helper);
        var boss = dryoskel(helper, new BlockPos(32, 2, 32), false);
        var skeleton = helper.spawnWithNoFreeWill(EntityType.SKELETON, new BlockPos(20, 2, 20));
        var arrow = new Arrow(helper.getLevel(), skeleton, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
        helper.assertTrue(!boss.hurt(boss.damageSources().arrow(arrow, skeleton), 20) && boss.isDodging(), "Projectiles never land: it dodges");
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(36, 2, 32));
        int landed = 0, swings = 400;
        for (int i = 0; i < swings; i++) { boss.invulnerableTime = 0; if (boss.hurt(boss.damageSources().mobAttack(zombie), 1)) landed++; }
        float dodged = 1 - landed / (float) swings;
        helper.assertTrue(dodged > 0.3F && dodged < 0.5F, "About 40% of blows are dodged, got " + dodged);
        boss.discard(); helper.succeed();
    }

    @GameTest(template = "large_aoe", timeoutTicks = 90, batch = "dryoskel_absorption")
    public static void massiveAbsorptionDrinksThePlantsAndOvercharges(GameTestHelper helper) {
        for (int x = 50; x < 95; x++) for (int z = 50; z < 95; z++) {
            helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
            if ((x + z) % 3 == 0) helper.setBlock(new BlockPos(x, 2, z), Blocks.POPPY);
        }
        var boss = dryoskel(helper, new BlockPos(72, 2, 72), false);
        boss.setHealth(500);
        boss.begin(DryoskelEntity.ABSORB, 600);
        helper.runAfterDelay(65, () -> {
            helper.assertTrue(boss.absorbedPlants() >= DryoskelEntity.OVERCHARGE_PLANTS && boss.isOvercharged(), "Enough plants overcharge it, absorbed " + boss.absorbedPlants());
            helper.assertTrue(boss.getHealth() > 700, "Drinking the plants heals it, health " + boss.getHealth());
            helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(74, 1, 72))).is(Blocks.DIRT)
                    && helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(73, 2, 73))).isAir(), "Grass turns to dirt and flowers vanish");
            helper.assertTrue(Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.43 * 1.5) < 1e-4 && boss.skill("poison_jet") == 22, "Overcharged: 50% faster and double skill damage");
            boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 30, batch = "dryoskel_minions")
    public static void fightForMeCallsLoyalStrongerMonsters(GameTestHelper helper) {
        floor(helper);
        var boss = dryoskel(helper, new BlockPos(32, 2, 32), false);
        var pig = pig(helper, new BlockPos(32, 2, 50), 1000);
        boss.setTarget(pig);   // minions only ever take their master's current prey
        for (int round = 0; round < 60; round++) {   // however crowded it is, all of them rise beside it, none up on what covers the place
            int called = DryoskelRules.summon(boss, helper.getLevel(), pig);
            var risen = helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(boss.blockPosition()).inflate(100), m -> DryoskelRules.serves(m, boss));
            helper.assertTrue(risen.size() == called && risen.stream().allMatch(m -> m.distanceTo(boss) < 20), "Every one must rise near it: "
                    + risen.stream().filter(m -> m.distanceTo(boss) >= 20).map(m -> m.getType() + " " + m.distanceTo(boss)).toList());
            risen.forEach(net.minecraft.world.entity.Entity::discard);
        }
        int count = DryoskelRules.summon(boss, helper.getLevel(), pig);
        var minions = helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(boss.blockPosition()).inflate(20), m -> DryoskelRules.serves(m, boss));
        helper.assertTrue(count >= 7 && count <= 12 && minions.size() == count, "Seven to twelve monsters answer, got " + count + ", found " + minions.size());
        var kinds = new HashSet<EntityType<?>>(); minions.forEach(m -> kinds.add(m.getType()));
        helper.assertTrue(kinds.size() == minions.size(), "All of different kinds");
        Mob first = minions.get(0), second = minions.get(1);
        for (Mob minion : minions)   // every one of them: monsters with their own "brain" or immune to effects are never called
            helper.assertTrue(minion.hasEffect(UCDM.DRYOSKEL_CONTROL) && minion.getTarget() == pig, "Marked as controlled and hunting Dryoskel's prey: " + minion.getType());
        float before = second.getHealth();
        second.hurt(second.damageSources().mobAttack(first), 5);
        helper.assertTrue(second.getHealth() == before, "Minions never hurt one another");
        first.setTarget(second);
        helper.assertTrue(first.getTarget() == pig, "Minions never change prey on their own");
        helper.assertTrue(!BossTargeting.validVictim(boss, first), "Dryoskel's skills never hit its own minions");
        boss.discard();
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(first.getPersistentData().contains(DryoskelRules.DOOM), "Without their master they start to wither away");
            minions.forEach(Mob::discard); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "dryoskel_jet")
    public static void poisonJetHitsEveryTickAndVinesLash(GameTestHelper helper) {
        floor(helper);
        var boss = dryoskel(helper, new BlockPos(32, 2, 32), false);
        boss.setYRot(0); boss.setYBodyRot(0);
        var pig = pig(helper, new BlockPos(32, 2, 40), 2000); pig.setNoGravity(true);
        boss.setTarget(pig);
        boss.begin(DryoskelEntity.JET, 240);
        helper.runAfterDelay(75, () -> {
            float lost = 2000 - pig.getHealth();
            helper.assertTrue(lost >= 11 * 45 && pig.hasEffect(MobEffects.POISON), "11 damage every tick of the jet, ignoring invulnerability; lost " + lost);
            float before = pig.getHealth();
            boss.wildVines(helper.getLevel(), pig);
            helper.assertTrue(!helper.getLevel().getEntitiesOfClass(DryoskelVineEntity.class, new AABB(boss.blockPosition()).inflate(8)).isEmpty(), "Vines burst out");
            helper.runAfterDelay(12, () -> {
                helper.assertTrue(pig.getHealth() < before, "The vines hurt their victim");
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "dryoskel_swing")
    public static void vineSwingClimbsToPreyAbove(GameTestHelper helper) {
        floor(helper);
        for (int x = 40; x < 52; x++) for (int z = 26; z < 38; z++) helper.setBlock(new BlockPos(x, 10, z), Blocks.STONE);
        var boss = dryoskel(helper, new BlockPos(28, 2, 32), false);
        var pig = pig(helper, new BlockPos(46, 11, 32), 100);
        double startY = boss.getY();
        helper.assertTrue(boss.startSwing(helper.getLevel(), pig), "A vine is thrown up to the ledge");
        helper.runAfterDelay(DryoskelEntity.SWING_TICKS + 4, () -> {
            helper.assertTrue(boss.getY() >= startY + 8 && !boss.isSwinging() && boss.position().distanceTo(pig.position()) < 6, "It swings up next to its prey, y " + boss.getY());
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "dryoskel_hunt")
    public static void huntsThroughLeavesAndPrefersPreyThatDoesNotFlee(GameTestHelper helper) {
        floor(helper);
        for (int x = 20; x < 44; x++) for (int y = 2; y < 12; y++) helper.setBlock(new BlockPos(x, y, 38), Blocks.OAK_LEAVES);
        var boss = dryoskel(helper, new BlockPos(32, 2, 32), true);
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(26, 2, 30));
        var pig = pig(helper, new BlockPos(32, 2, 46), 500);   // further away, and behind a wall of leaves
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(boss.getTarget() == pig, "It senses prey behind the leaves and prefers it to a weak monster that would only flee, got " + boss.getTarget());
            boss.discard(); zombie.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "dryoskel_prowl")
    public static void roamsWhenThereIsNothingToHunt(GameTestHelper helper) {
        floor(helper);
        var boss = dryoskel(helper, new BlockPos(32, 2, 32), true);
        Vec3 start = boss.position();
        helper.succeedWhen(() -> {   // where to is drawn by lot, and some draws lead nowhere: it tries again every second
            helper.assertTrue(boss.getTarget() == null && boss.position().distanceTo(start) > 2, "With nothing to hunt it roams instead of standing still");
            boss.discard();
        });
    }
}
