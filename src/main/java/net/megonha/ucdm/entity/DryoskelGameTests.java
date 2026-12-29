package net.megonha.ucdm.entity;

import java.util.HashSet;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
        helper.assertTrue(boss.doHurtTarget(pig) && pig.hasEffect(MobEffects.POISON) && pig.getEffect(MobEffects.POISON).getAmplifier() == 1 && pig.getEffect(MobEffects.POISON).getDuration() == 120, "Every blow poisons: Poison II for six seconds, not " + pig.getEffect(MobEffects.POISON));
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
        for (int i = 0; i < 12; i++) {
            var arrow = new Arrow(helper.getLevel(), skeleton, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
            helper.assertTrue(!boss.hurt(boss.damageSources().arrow(arrow, skeleton), 20) && boss.isDodging(), "Projectiles never land: it dodges");
        }
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(36, 2, 32));
        int landed = 0, swings = 400;
        for (int i = 0; i < swings; i++) { boss.invulnerableTime = 0; if (boss.hurt(boss.damageSources().mobAttack(zombie), 1)) landed++; }
        float dodged = 1 - landed / (float) swings;
        helper.assertTrue(dodged > 0.3F && dodged < 0.5F, "About 40% of blows are dodged, got " + dodged);
        boss.discard(); helper.succeed();
    }

    @GameTest(template = "large_aoe", timeoutTicks = 200, batch = "dryoskel_absorption")
    public static void massiveAbsorptionDrinksThePlantsAndOvercharges(GameTestHelper helper) {
        for (int x = 50; x < 95; x++) for (int z = 50; z < 95; z++) {
            helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
            if ((x + z) % 3 == 0) helper.setBlock(new BlockPos(x, 2, z), Blocks.POPPY);
        }
        var boss = dryoskel(helper, new BlockPos(72, 2, 72), false);
        boss.setHealth(500);
        boss.begin(DryoskelEntity.ABSORB, 600);
        helper.runAfterDelay(84, () -> {
            helper.assertTrue(boss.absorbedPlants() >= DryoskelEntity.OVERCHARGE_PLANTS && boss.isOvercharged(), "Enough plants overcharge it, absorbed " + boss.absorbedPlants());
            helper.assertTrue(boss.getHealth() > 700, "Drinking the plants heals it, health " + boss.getHealth());
            helper.assertTrue(helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(74, 1, 72))).is(Blocks.DIRT)
                    && helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(73, 2, 73))).isAir(), "Grass turns to dirt and flowers vanish");
            helper.assertTrue(Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.43 * 1.5) < 1e-4 && boss.skill("poison_jet") == 22, "Overcharged: 50% faster and double skill damage");
            helper.assertTrue(DryoskelRegrowth.waiting(helper.getLevel()) > 0, "What he drank is remembered");
            boss.discard(); DryoskelRegrowth.hurry(helper.getLevel());
            helper.runAfterDelay(80, () -> {
                helper.assertBlockPresent(Blocks.GRASS_BLOCK, new BlockPos(72, 1, 72)); helper.assertBlockPresent(Blocks.POPPY, new BlockPos(72, 2, 72));   // the jungle grows back, lowest first
                DryoskelRegrowth.forget(helper.getLevel()); helper.succeed();
            });
        });
    }

    private static List<DryoskelGrowthEntity> growths(GameTestHelper helper, DryoskelEntity boss, int kind) {
        return helper.getLevel().getEntitiesOfClass(DryoskelGrowthEntity.class, new AABB(boss.blockPosition()).inflate(40), g -> g.kind() == kind && g.serves(boss) && !g.withering());
    }
    /** That much, and what little the poison and his thirst for every animal around him add to it. */
    private static boolean took(Pig pig, float of, float damage) { float lost = of - pig.getHealth(); return lost >= damage && lost <= damage + 6; }
    private static void cut(Entity thing, LivingEntity striker, int blows) { for (int i = 0; i < blows; i++) { thing.tickCount += 5; thing.hurt(thing.damageSources().mobAttack(striker), 6); } }

    @GameTest(template = "leap_arena", timeoutTicks = 170, batch = "dryoskel_minions")
    public static void fightForMePlantsPodsThatOpenIntoLoyalStrongerMonsters(GameTestHelper helper) {
        floor(helper);
        var boss = dryoskel(helper, new BlockPos(32, 2, 32), false);
        var pig = pig(helper, new BlockPos(32, 2, 50), 1000);
        boss.setTarget(pig);   // minions only ever take their master's current prey
        int count = DryoskelRules.pods(boss, helper.getLevel());
        var pods = growths(helper, boss, DryoskelGrowthEntity.POD);
        helper.assertTrue(count >= 5 && count <= 8 && pods.size() == count, "Five to eight pods, got " + count + ", found " + pods.size());
        cut(pods.getFirst(), pig, 2);
        helper.assertTrue(pods.getFirst().isRemoved(), "Two blows break a pod");
        helper.runAfterDelay(DryoskelGrowthEntity.HATCH + 8 * 5 + 5, () -> {
            var minions = helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(boss.blockPosition()).inflate(20), m -> DryoskelRules.serves(m, boss));
            helper.assertTrue(minions.size() == count - 1 && growths(helper, boss, DryoskelGrowthEntity.POD).isEmpty(), "Every pod but the broken one opened, expected " + (count - 1) + ", found " + minions.size());
            for (Mob minion : minions) helper.assertTrue(DryoskelRules.JUNGLE.stream().anyMatch(type -> type.get() == minion.getType()) && minion.getMaxHealth() >= minion.getAttribute(Attributes.MAX_HEALTH).getBaseValue() * 1.99
                    && minion.getAttributeValue(Attributes.ATTACK_DAMAGE) >= minion.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * 1.99, "Only of the jungle, twice as tough and as strong: " + minion.getType() + " " + minion.getMaxHealth() + " " + minion.getAttributeValue(Attributes.ATTACK_DAMAGE));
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
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "dryoskel_jet")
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
            helper.assertTrue(!helper.getLevel().getEntitiesOfClass(DryoskelVineEntity.class, new AABB(boss.blockPosition()).inflate(16)).isEmpty(), "Vines burst out");
            helper.runAfterDelay(34, () -> {
                helper.assertTrue(pig.getHealth() < before, "The vines hurt their victim");
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "dryoskel_swing")
    public static void vineSwingClimbsToPreyAbove(GameTestHelper helper) {
        floor(helper);
        for (int x = 40; x < 52; x++) for (int z = 26; z < 38; z++) helper.setBlock(new BlockPos(x, 10, z), Blocks.STONE);
        var boss = dryoskel(helper, new BlockPos(28, 2, 32), false);
        var pig = pig(helper, new BlockPos(46, 11, 32), 100);
        double startY = boss.getY();
        helper.assertTrue(boss.startSwing(helper.getLevel(), pig), "A vine is thrown up to the ledge"); double[] landed = {99};
        helper.onEachTick(() -> { if (!boss.isRemoved() && boss.getY() >= startY + 8 && !boss.isSwinging()) landed[0] = Math.min(landed[0], boss.position().distanceTo(pig.position())); });   // after that he fights on, wherever he likes
        helper.runAfterDelay(62, () -> {
            helper.assertTrue(landed[0] < 6, "It swings up next to its prey, " + landed[0] + " from it, y " + boss.getY());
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

    /** A wall three blocks thick costs him swipes of one arm on the move, never a blow that roots him to the spot. */
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "dryoskel_wall")
    public static void opensHisWayWithoutStopping(GameTestHelper helper) {
        floor(helper);
        for (int x = 1; x < 63; x++) for (int y = 2; y < 14; y++) for (int z = 36; z <= 38; z++) helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        var boss = dryoskel(helper, new BlockPos(32, 2, 32), true);
        var pig = pig(helper, new BlockPos(32, 2, 56), 1000);
        boss.setTarget(pig); int[] through = {0};
        helper.onEachTick(() -> {
            double z = boss.getZ() - helper.absolutePos(BlockPos.ZERO).getZ();
            if (through[0] == 0 && z < 40) helper.assertTrue(boss.attack() == 0, "He never stops to strike at the wall, but did " + boss.attack() + " at " + z);
            if (through[0] == 0 && z > 40) through[0] = (int) helper.getTick();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(through[0] > 0, "Still behind the wall at " + (boss.getZ() - helper.absolutePos(BlockPos.ZERO).getZ()));
            helper.assertTrue(through[0] <= 60, "Through three blocks of stone in time, took " + through[0]);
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

    // --- 0.68.0 ---
    private static DryoskelEntity facing(GameTestHelper helper, BlockPos pos) {   // looking south (+z)
        var boss = dryoskel(helper, pos, false); boss.setYRot(0); boss.setYBodyRot(0); boss.setYHeadRot(0); return boss;
    }
    private static void tree(GameTestHelper helper, BlockPos base) {
        helper.setBlock(base.below(), Blocks.DIRT);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 4; dy <= 5; dy++) helper.setBlock(base.offset(dx, dy, dz), Blocks.JUNGLE_LEAVES);
        for (int dy = 0; dy <= 5; dy++) helper.setBlock(base.above(dy), Blocks.JUNGLE_LOG);
        helper.setBlock(base.above(6), Blocks.JUNGLE_LEAVES);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "dryoskel_blows")
    public static void blowsLandWithTheClawsAndThreeInARowPlantASeed(GameTestHelper helper) {
        floor(helper);
        var boss = facing(helper, new BlockPos(32, 2, 32));
        var pig = pig(helper, new BlockPos(32, 2, 35), 2000); pig.setNoGravity(true);
        var behind = pig(helper, new BlockPos(32, 2, 29), 2000);
        boss.setTarget(pig); boss.startAttack(DryoskelEntity.CLAW, pig);
        helper.runAfterDelay(DryoskelEntity.ATTACK_HIT[DryoskelEntity.CLAW] - 2, () -> helper.assertTrue(pig.getHealth() == 2000, "Nothing before the claws arrive"));
        helper.runAfterDelay(26, () -> {
            helper.assertTrue(took(pig, 2000, 90) && behind.getHealth() >= 1999, "One claw: 90, only ahead; lost " + (2000 - pig.getHealth()));
            pig.setPos(helper.absoluteVec(new Vec3(32.5, 2, 35.5))); pig.setHealth(2000); boss.startAttack(DryoskelEntity.SLAM, pig);
        });
        helper.runAfterDelay(62, () -> {
            helper.assertTrue(took(pig, 2000, 126), "Both hands together: 126; lost " + (2000 - pig.getHealth()));
            helper.assertTrue(!pig.hasEffect(UCDM.PLANTED_SEED), "Two blows plant nothing yet");
            pig.setPos(helper.absoluteVec(new Vec3(32.5, 2, 35.5))); boss.startAttack(DryoskelEntity.CLAW, pig);
        });
        helper.runAfterDelay(90, () -> {
            helper.assertTrue(pig.hasEffect(UCDM.PLANTED_SEED), "The third in a row leaves a seed under the skin");
            boss.setYRot(0); boss.setYBodyRot(0); boss.startAttack(DryoskelEntity.BACK, null);
        });
        helper.runAfterDelay(118, () -> {
            helper.assertTrue(2000 - behind.getHealth() >= 72 && 2000 - behind.getHealth() <= 82, "The sweep behind him reaches who is behind him");
            boss.discard(); pig.discard(); behind.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "dryoskel_eyes")
    public static void fourEyesStruckShutLetArrowsInButNeverStunHim(GameTestHelper helper) {
        floor(helper);
        var boss = facing(helper, new BlockPos(32, 2, 32));
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(32, 2, 35));
        zombie.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.onWorld(DryoskelEntity.KNOTS[0])); zombie.setYHeadRot(zombie.getYRot());
        for (int i = 0; i < 60 && boss.openEyes() == 4; i++) { boss.invulnerableTime = 0; boss.hurt(boss.damageSources().mobAttack(zombie), 1); }
        helper.assertTrue(boss.isShut(0) && boss.openEyes() == 3, "A blow right on an eye shuts it, open: " + boss.openEyes());
        for (int i = 1; i < 4; i++) boss.shut(i);
        helper.assertTrue(boss.openEyes() == 0 && boss.cast() == 0, "All four shut, and he is not stunned, doing " + boss.cast());
        var arrow = new Arrow(helper.getLevel(), zombie, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
        boss.invulnerableTime = 0;
        helper.assertTrue(!boss.sidesteps() && boss.hurt(boss.damageSources().arrow(arrow, zombie), 5), "Blind, arrows hit him too");
        for (int i = 0; i < 40; i++) { boss.invulnerableTime = 0; helper.assertTrue(boss.hurt(boss.damageSources().mobAttack(zombie), 1), "and he dodges no blow"); }
        helper.runAfterDelay(DryoskelEntity.EYE_SHUT + 4, () -> {
            helper.assertTrue(boss.openEyes() == 4 && boss.sidesteps(), "They open again after a few seconds");
            boss.discard(); zombie.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "dryoskel_scythe")
    public static void theHarvestCutsHighOrLow(GameTestHelper helper) {
        floor(helper);
        var boss = facing(helper, new BlockPos(32, 2, 32)); var standing = man(helper, new BlockPos(32, 2, 38)); var low = helper.spawnWithNoFreeWill(EntityType.CAVE_SPIDER, new BlockPos(29, 2, 37)); low.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000); low.setHealth(2000); low.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); var jumping = man(helper, new BlockPos(35, 3, 37)); jumping.setNoGravity(true); var far = man(helper, new BlockPos(32, 2, 44));
        boss.setTarget(standing); boss.begin(DryoskelEntity.SCYTHE, 0); int high = 0; for (int i = 0; i < 3; i++) if (boss.highSweep(i)) high++; int above = high; var stay = java.util.Map.of(standing, standing.position(), low, low.position(), jumping, jumping.position()); helper.onEachTick(() -> stay.forEach((who, at) -> { if (!who.isRemoved()) { who.setPos(at); who.setDeltaMovement(Vec3.ZERO); } }));
        helper.assertTrue(above == 1 || above == 2, "Never the same blade three times, high ones: " + above);
        helper.runAfterDelay(16, () -> helper.assertTrue(standing.getHealth() == 2000, "Nothing before the first sweep"));
        helper.runAfterDelay(110, () -> {
            helper.assertTrue(standing.getHealth() == 2000 - 360, "Three sweeps of 120 for whoever stands still, lost " + (2000 - standing.getHealth()));
            helper.assertTrue(low.getHealth() == 2000 - 120 * (3 - above), "Whoever is low is only cut by the lower blade, lost " + (2000 - low.getHealth()) + " of " + (3 - above));
            helper.assertTrue(jumping.getHealth() == 2000 - 120 * above, "Whoever is in the air, only by the upper one, lost " + (2000 - jumping.getHealth()) + " of " + above);
            helper.assertTrue(far.getHealth() == 2000 && boss.cast() == 0, "Out of reach, nothing"); boss.discard(); standing.discard(); low.discard(); jumping.discard(); far.discard(); helper.succeed();
        });
    }
    /** As tall as a player. */
    static net.minecraft.world.entity.monster.Zombie man(GameTestHelper helper, BlockPos pos) {
        var man = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, pos); man.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000); man.setHealth(2000); man.getAttribute(Attributes.ARMOR).setBaseValue(0); man.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        man.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE_BUTTON)); return man;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "dryoskel_spores")
    public static void sporesPoisonAndFireBlowsThemUpUnderHim(GameTestHelper helper) {
        floor(helper);
        var boss = facing(helper, new BlockPos(32, 2, 32)); var pig = pig(helper, new BlockPos(32, 2, 36), 2000);
        Vec3 at = pig.position().add(0, 1, 0); var spores = DryoskelSporesEntity.breathe(helper.getLevel(), boss, at, at);
        helper.runAfterDelay(34, () -> {
            helper.assertTrue(pig.getHealth() < 2000 && pig.hasEffect(MobEffects.POISON) && !spores.isRemoved(), "The cloud stays and hurts");
            helper.setBlock(new BlockPos(33, 1, 36), Blocks.NETHERRACK); helper.setBlock(new BlockPos(33, 2, 36), Blocks.FIRE);
            float pigBefore = pig.getHealth();
            helper.runAfterDelay(14, () -> {
                helper.assertTrue(spores.isRemoved() && pig.getHealth() <= pigBefore - 45, "Fire blows it up, lost " + (pigBefore - pig.getHealth()));
                helper.assertTrue(boss.getHealth() < 1250 - 60, "and he burns in it too, health " + boss.getHealth());
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "dryoskel_traps")
    public static void trapsSeizeWhoeverStepsOnThemAndCanBeCut(GameTestHelper helper) {
        floor(helper);
        var boss = facing(helper, new BlockPos(32, 2, 32)); var pig = pig(helper, new BlockPos(32, 2, 44), 2000);
        boss.setTarget(pig); boss.begin(DryoskelEntity.TRAPS, 0);
        helper.runAfterDelay(75, () -> {
            var traps = growths(helper, boss, DryoskelGrowthEntity.TRAP);
            helper.assertTrue(traps.size() >= 3 && traps.stream().allMatch(t -> Math.abs(t.getY() - helper.absolutePos(new BlockPos(32, 2, 32)).getY()) < 0.1 && t.distanceTo(pig) < 9), "The seeds land around the prey and take root: " + traps.size());
            var trap = traps.getFirst(); pig.setPos(trap.position());
            helper.runAfterDelay(14, () -> {
                helper.assertTrue(trap.prey() == pig && pig.getHealth() < 2000, "It closes on who steps there");
                pig.setPos(trap.position().add(2, 0, 0));
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(pig.position().distanceTo(trap.position()) < 0.5, "and holds them");
                    cut(trap, pig, 2); helper.assertTrue(trap.isRemoved(), "Two blows cut it");
                    boss.discard(); pig.discard(); helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "dryoskel_swarm")
    public static void theSwarmStingsUntilWaterOrFire(GameTestHelper helper) {
        floor(helper);
        var boss = facing(helper, new BlockPos(32, 2, 32)); var pig = pig(helper, new BlockPos(32, 2, 40), 2000);
        boss.setTarget(pig); boss.begin(DryoskelEntity.SWARM, 0);
        helper.runAfterDelay(85, () -> {
            helper.assertTrue(pig.getHealth() < 2000, "They follow and sting");
            helper.setBlock(new BlockPos(33, 1, 40), Blocks.NETHERRACK); helper.setBlock(new BlockPos(33, 2, 40), Blocks.FIRE);
            helper.runAfterDelay(6, () -> {
                var left = helper.getLevel().getEntitiesOfClass(DryoskelSwarmEntity.class, pig.getBoundingBox().inflate(3), s -> !s.scared());
                helper.assertTrue(left.isEmpty(), "Fire drives them away");
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "dryoskel_seed")
    public static void anUnwashedSeedSproutsAndFeedsHim(GameTestHelper helper) {
        floor(helper);
        var boss = facing(helper, new BlockPos(32, 2, 32)); boss.setHealth(600);
        var pig = pig(helper, new BlockPos(32, 2, 44), 2000); var washed = pig(helper, new BlockPos(44, 2, 32), 2000);
        helper.setBlock(new BlockPos(44, 2, 32), Blocks.WATER);
        for (Pig host : new Pig[]{pig, washed}) { host.addEffect(new MobEffectInstance(UCDM.PLANTED_SEED, 12)); host.getPersistentData().putUUID(PlantedSeedEffect.SOWER, boss.getUUID()); }
        helper.runAfterDelay(45, () -> {
            var sprouts = growths(helper, boss, DryoskelGrowthEntity.SPROUT);
            helper.assertTrue(sprouts.size() == 1 && sprouts.getFirst().prey() == pig, "Only the dry one sprouts, got " + sprouts.size());
            helper.assertTrue(pig.getHealth() < 2000 && washed.getHealth() == 2000 && boss.getHealth() > 603, "It feeds on its host for him, health " + boss.getHealth());
            boss.discard(); pig.discard(); washed.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 180, batch = "dryoskel_trunk")
    public static void hePullsUpARealTreeClubsWithItAndItGrowsBack(GameTestHelper helper) {
        floor(helper); DryoskelRegrowth.forget(helper.getLevel());
        var boss = facing(helper, new BlockPos(32, 2, 32)); var pig = pig(helper, new BlockPos(32, 2, 38), 5000);
        helper.setBlock(new BlockPos(29, 1, 32), Blocks.DIRT); for (int y = 2; y < 8; y++) helper.setBlock(new BlockPos(29, y, 32), Blocks.OAK_LOG);   // a pole of a house
        helper.assertTrue(boss.findTree(helper.getLevel()) == null, "A pole without leaves of its own is no tree");
        tree(helper, new BlockPos(35, 2, 32));
        helper.assertTrue(boss.findTree(helper.getLevel()) != null, "A tree within reach is found");
        boss.setTarget(pig); boss.begin(DryoskelEntity.TREE_PULL, 0);
        helper.runAfterDelay(29, () -> {
            helper.assertTrue(boss.heldLog() != null && boss.heldLog().is(Blocks.JUNGLE_LOG), "The tree is in his arms");
            helper.assertBlockPresent(Blocks.AIR, new BlockPos(35, 3, 32)); helper.assertBlockPresent(Blocks.AIR, new BlockPos(36, 6, 32)); helper.assertBlockPresent(Blocks.OAK_LOG, new BlockPos(29, 3, 32));
        });
        helper.runAfterDelay(52, () -> {
            helper.assertTrue(took(pig, 5000, 120), "The club lands: 120, lost " + (5000 - pig.getHealth()));
            pig.setPos(helper.absoluteVec(new Vec3(32.5, 2, 52.5)));
        });
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(boss.heldLog() == null && 5000 - pig.getHealth() >= 220 && 5000 - pig.getHealth() <= 240, "Out of reach, it is thrown; lost " + (5000 - pig.getHealth()));
            DryoskelRegrowth.hurry(helper.getLevel());
        });
        helper.runAfterDelay(150, () -> {
            helper.assertBlockPresent(Blocks.JUNGLE_LOG, new BlockPos(35, 3, 32)); helper.assertBlockPresent(Blocks.JUNGLE_LEAVES, new BlockPos(36, 6, 32));
            DryoskelRegrowth.forget(helper.getLevel()); boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "dryoskel_tree")
    public static void asATreeHeAmbushesWhoComesNear(GameTestHelper helper) {
        floor(helper);
        var boss = facing(helper, new BlockPos(32, 2, 32)); boss.begin(DryoskelEntity.TREE_IN, 0);
        helper.runAfterDelay(55, () -> {
            helper.assertTrue(boss.isDisguised() && boss.cast() == DryoskelEntity.TREE, "He stands as a tree");
            var pig = pig(helper, new BlockPos(32, 2, 35), 2000);
            helper.runAfterDelay(16, () -> {
                helper.assertTrue(!boss.isDisguised() && took(pig, 2000, 135), "Whoever comes near is struck, lost " + (2000 - pig.getHealth()));
                boss.discard(); pig.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "dryoskel_fire")
    public static void fireBurnsHimTwiceAndKeepsHimFromHealing(GameTestHelper helper) {
        floor(helper);
        var boss = facing(helper, new BlockPos(32, 2, 32)); boss.setHealth(800); boss.igniteForSeconds(5);
        helper.runAfterDelay(3, () -> {
            float before = boss.getHealth(); boss.heal(50); helper.assertTrue(boss.isBurning() && boss.getHealth() == before, "Burning, he does not heal");
            boss.invulnerableTime = 0; boss.hurt(boss.damageSources().inFire(), 20);
            float lost = before - boss.getHealth(); helper.assertTrue(lost > 25, "Fire hurts him twice as much, lost " + lost);
            boss.begin(DryoskelEntity.SHAKE, 0);
        });
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(!boss.isOnFire() && !boss.isBurning() && !boss.hurt(boss.damageSources().inFire(), 20), "He shakes it off and stays wet for a while");
            boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "dryoskel_spring")
    public static void cuttingTheFourRootsOfHisLastSpringEndsIt(GameTestHelper helper) {
        floor(helper);
        var boss = facing(helper, new BlockPos(32, 2, 32)); boss.setHealth(300); var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(32, 2, 60));
        boss.begin(DryoskelEntity.ROOT_IN, 0);
        helper.runAfterDelay(72, () -> {
            var roots = growths(helper, boss, DryoskelGrowthEntity.ROOT);
            helper.assertTrue(boss.isRooted() && roots.size() == 4 && boss.rootsLeft() == 4 && boss.getHealth() > 315, "Four roots feed him, health " + boss.getHealth());
            roots.forEach(root -> cut(root, zombie, 4));
            helper.assertTrue(boss.cast() == DryoskelEntity.ROOT_OUT && !boss.isRooted(), "Without them he comes out of the ground, doing " + boss.cast());
            boss.discard(); zombie.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "dryoskel_interrupt")
    public static void enoughDamageStopsTheAbsorption(GameTestHelper helper) {
        floor(helper);
        var boss = facing(helper, new BlockPos(32, 2, 32)); for (int i = 0; i < 4; i++) boss.shut(i);
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(32, 2, 35));
        boss.begin(DryoskelEntity.ABSORB, 0);
        helper.runAfterDelay(20, () -> {
            boss.invulnerableTime = 0; boss.hurt(boss.damageSources().mobAttack(zombie), 20); helper.assertTrue(boss.cast() == DryoskelEntity.ABSORB, "A few blows are not enough");
            for (int i = 0; i < 4 && boss.cast() == DryoskelEntity.ABSORB; i++) { boss.invulnerableTime = 0; boss.hurt(boss.damageSources().mobAttack(zombie), 40); }
            helper.assertTrue(boss.cast() == 0 && !boss.isOvercharged(), "Sixty of damage and he stops drinking, but nothing else, doing " + boss.cast());
            boss.discard(); zombie.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "dryoskel_cut")
    public static void aFriendCanCutTheVineThatHoldsYou(GameTestHelper helper) {
        floor(helper);
        var boss = facing(helper, new BlockPos(32, 2, 32)); var pig = pig(helper, new BlockPos(32, 2, 42), 2000); var friend = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(20, 2, 20));
        boss.wildVines(helper.getLevel(), pig);
        var vines = helper.getLevel().getEntitiesOfClass(DryoskelVineEntity.class, pig.getBoundingBox().inflate(5));
        helper.assertTrue(vines.size() >= 2, "They come up beside the prey, got " + vines.size());
        helper.runAfterDelay(32, () -> {
            float held = pig.getHealth(); helper.assertTrue(held < 2000, "It squeezes");
            vines.stream().filter(v -> !v.isRemoved()).forEach(v -> cut(v, friend, 3));
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(vines.stream().allMatch(Entity::isRemoved), "Three blows cut a vine");
                boss.discard(); pig.discard(); friend.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "dryoskel_pendulum")
    public static void underACeilingHeSwingsAcrossAndLandsWithBothFeet(GameTestHelper helper) {
        floor(helper);
        for (int x = 10; x < 54; x++) for (int z = 28; z < 37; z++) helper.setBlock(new BlockPos(x, 22, z), Blocks.STONE);
        var boss = facing(helper, new BlockPos(16, 2, 32)); var pig = pig(helper, new BlockPos(40, 2, 32), 2000);
        helper.assertTrue(boss.startSwing(helper.getLevel(), pig), "Something to hang from: he swings");
        double[] top = {0}; for (int t = 1; t < 70; t++) helper.runAfterDelay(t, () -> top[0] = Math.max(top[0], boss.getY()));
        helper.runAfterDelay(75, () -> {
            helper.assertTrue(!boss.isSwinging() && boss.distanceTo(pig) < 7 && took(pig, 2000, 110) && !boss.isNoGravity(), "He drops on his prey, distance " + boss.distanceTo(pig) + ", lost " + (2000 - pig.getHealth()));
            boss.setPos(helper.absoluteVec(new Vec3(16.5, 2, 32.5))); boss.endCast(); pig.setPos(helper.absoluteVec(new Vec3(40.5, 2, 32.5)));
            for (int y = 2; y < 22; y++) for (int z = 20; z < 45; z++) helper.setBlock(new BlockPos(28, y, z), Blocks.STONE);
            helper.assertTrue(!boss.startSwing(helper.getLevel(), pig), "but never through a wall");
            boss.discard(); pig.discard(); helper.succeed();
        });
    }
}
