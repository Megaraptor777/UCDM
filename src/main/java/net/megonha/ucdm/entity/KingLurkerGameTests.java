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
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** King Lurker, the Elder of the lurkers, and his Megahorn soldiers: numbers, passives and skills. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class KingLurkerGameTests {
    private static KingLurkerEntity king(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.KING_LURKER.get(), pos); boss.setNoAi(true); boss.setYRot(0); boss.setYBodyRot(0); return boss;
    }
    private static MegahornEntity megahorn(GameTestHelper helper, BlockPos pos) {
        var soldier = helper.spawn(UCDM.MEGAHORN.get(), pos); soldier.setNoAi(true); soldier.setYRot(0); soldier.setYBodyRot(0); return soldier;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "king_lurker_attributes")
    public static void attributesCategorySizeAndImmunities(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 2400 && boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 260 && boss.getArmorValue() == 16
                && Math.abs(boss.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.5) < 1e-6 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 3,
                "King Lurker: 2400 health, 260 damage, 16 armor, 0.5 speed, full knockback resistance, 128 tracking, 3 reach");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ELDERS, "King Lurker is an Elder");
        helper.assertTrue(boss.getBbWidth() > 6 && boss.getBbHeight() > 7, "Twice the size of the model");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.hurt(sources.explosion(null, null), 100)
                && !boss.hurt(sources.inFire(), 100) && !boss.hurt(sources.lava(), 100) && boss.fireImmune()
                && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "Immune to falls, cacti, explosions, fire and potions");
        boss.setHealth(1000);
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(boss.getHealth() >= 1004, "Continuous regeneration, 10 health per second, got " + boss.getHealth());
            boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "king_lurker_supremacy")
    public static void noMonsterEverTargetsOrHurtsHim(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(44, 2, 32));
        var ravager = helper.spawnWithNoFreeWill(EntityType.RAVAGER, new BlockPos(44, 2, 44));
        zombie.setTarget(boss); ravager.setTarget(boss);
        helper.assertTrue(zombie.getTarget() == null && ravager.getTarget() == null, "Not even a strong monster takes him as a target");
        helper.assertTrue(!boss.hurt(boss.damageSources().mobAttack(ravager), 50) && boss.getHealth() == boss.getMaxHealth(), "No monster can hurt him");
        helper.assertTrue(!boss.canHunt(zombie), "The monsters that bow to him are never his prey");
        boss.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "king_lurker_sense")
    public static void supernaturalSenseDodgesEveryProjectileAndMostBlows(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var arrow = new Arrow(helper.getLevel(), player, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
        helper.assertTrue(!boss.hurt(boss.damageSources().arrow(arrow, player), 20) && boss.isDodging(), "Projectiles never land: he dodges");
        int landed = 0, swings = 500;
        for (int i = 0; i < swings; i++) { boss.invulnerableTime = 0; if (boss.hurt(boss.damageSources().playerAttack(player), 1)) landed++; }
        float dodged = 1 - landed / (float) swings;
        helper.assertTrue(dodged > 0.5F && dodged < 0.7F, "About 60% of blows are dodged, got " + dodged);
        boss.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "king_lurker_field")
    public static void forceFieldMakesHimInvulnerable(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        boss.begin(KingLurkerEntity.FIELD, 500);
        helper.runAfterDelay(KingLurkerEntity.FIELD_RAISE + 2, () -> {
            helper.assertTrue(KingLurkerRules.shielded(boss) && !boss.hurt(boss.damageSources().magic(), 100) && boss.getHealth() == 2400, "The orange sphere turns every hit aside");
            helper.runAfterDelay(KingLurkerEntity.FIELD_TICKS, () -> {
                helper.assertTrue(!KingLurkerRules.shielded(boss) && boss.hurt(boss.damageSources().magic(), 100), "After a few seconds the field fails");
                boss.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "king_lurker_children")
    public static void myChildrenCallsGoldenLoyalMonstersThreeTimesStronger(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        var pig = pig(helper, new BlockPos(32, 2, 56), 1000);
        boss.setTarget(pig);
        int count = KingLurkerRules.summonChildren(boss, helper.getLevel(), pig);
        var children = helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(boss.blockPosition()).inflate(48), m -> DryoskelRules.serves(m, boss));
        // Other mods' monsters may teleport off or vanish on their own right after rising (with Other Side installed, some do).
        helper.assertTrue(count >= 10 && count <= 18 && children.size() >= 8 && children.size() <= count, "Ten to eighteen monsters answer, got " + count + " (" + children.size() + " here)");
        var kinds = new HashSet<EntityType<?>>(); children.forEach(m -> kinds.add(m.getType()));
        helper.assertTrue(kinds.size() == children.size(), "All of different kinds");
        helper.assertTrue(children.stream().noneMatch(KingLurkerRules::boss), "Never a boss among them");
        for (Mob child : children) {
            var health = child.getAttribute(Attributes.MAX_HEALTH).getModifier(KingLurkerRules.HEALTH);
            var speed = child.getAttribute(Attributes.MOVEMENT_SPEED);
            helper.assertTrue(child.hasEffect(UCDM.KING_LURKER_CONTROL) && child.getTarget() == pig && health != null && health.amount() == 2
                    && (speed == null || speed.getModifier(KingLurkerRules.SPEED).amount() == 0.6), "Golden, hunting his prey, triple health and 60% faster: " + child.getType());
        }
        Mob first = children.get(0), second = children.get(1);
        float before = second.getHealth();
        second.hurt(second.damageSources().mobAttack(first), 5);
        helper.assertTrue(second.getHealth() == before, "His children never hurt one another");
        first.setTarget(second);
        helper.assertTrue(first.getTarget() == pig, "They never change prey on their own");
        helper.assertTrue(!BossTargeting.validVictim(boss, first) && !boss.hurt(boss.damageSources().mobAttack(first), 10), "Neither he nor they can hurt the other");
        helper.assertTrue(KingLurkerRules.tryMinionField(first, helper.getLevel()) && KingLurkerRules.shielded(first), "His children raise force fields of their own");
        boss.discard();
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(second.getPersistentData().contains(DryoskelRules.DOOM), "Without their king they start to fade away");
            children.forEach(Mob::discard); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "king_lurker_no_bosses")
    public static void bossesOfAnyModAreNeverCalledNorBowToHim(GameTestHelper helper) {
        for (EntityType<?> type : KingLurkerRules.candidates())
            helper.assertTrue(!type.is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES) && type != EntityType.WITHER && type != EntityType.ENDER_DRAGON
                    && type != UCDM.DRYOSKEL.get() && type != UCDM.MOTHOK.get(), "A boss may answer the call: " + type);
        helper.assertTrue(KingLurkerRules.bossClass(net.minecraft.world.entity.boss.wither.WitherBoss.class) && KingLurkerRules.bossClass(DryoskelEntity.class)
                && !KingLurkerRules.bossClass(net.minecraft.world.entity.monster.Zombie.class), "Bosses are recognised by their boss bar");
        var wither = helper.spawnWithNoFreeWill(EntityType.WITHER, new BlockPos(10, 2, 10));
        var dryoskel = helper.spawnWithNoFreeWill(UCDM.DRYOSKEL.get(), new BlockPos(50, 2, 50));
        var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(30, 2, 10));
        helper.assertTrue(!KingLurkerRules.subject(wither) && !KingLurkerRules.subject(dryoskel) && KingLurkerRules.subject(zombie), "Bosses do not bow to him; monsters do");
        wither.discard(); dryoskel.discard(); zombie.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "king_lurker_gamma")
    public static void gammaRayBurnsThreeFoesEveryTick(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 26));
        Pig[] pigs = {pig(helper, new BlockPos(32, 2, 44), 5000), pig(helper, new BlockPos(36, 2, 44), 5000), pig(helper, new BlockPos(28, 2, 44), 5000),
                pig(helper, new BlockPos(32, 2, 60), 5000)};
        for (Pig pig : pigs) pig.setNoGravity(true);
        boss.setTarget(pigs[0]);
        boss.begin(KingLurkerEntity.GAMMA, 260);
        helper.runAfterDelay(KingLurkerEntity.GAMMA_CAST + 4, () -> {
            for (int i = 0; i < 3; i++) {
                float lost = 5000 - pigs[i].getHealth();
                helper.assertTrue(lost >= 22 * 28, "Beam " + i + ": 22 damage every tick, ignoring invulnerability; lost " + lost);
            }
            helper.assertTrue(pigs[3].getHealth() == 5000, "No more than three beams at once");
            boss.discard(); for (Pig pig : pigs) pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "king_lurker_blast")
    public static void monstrousExplosionDeals300WithinEightBlocks(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        var near = pig(helper, new BlockPos(37, 2, 32), 5000);
        var far = pig(helper, new BlockPos(32, 2, 46), 5000);
        boss.explode(helper.getLevel());
        helper.assertTrue(5000 - near.getHealth() >= 300 && far.getHealth() == 5000, "300 damage to everything within 8 blocks, nothing beyond; lost " + (5000 - near.getHealth()));
        helper.assertTrue(boss.getHealth() == 2400, "His own explosion never hurts him");
        boss.discard(); near.discard(); far.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "king_lurker_leap")
    public static void temporalLeapLandsBesideThePrey(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(12, 2, 32));
        var pig = pig(helper, new BlockPos(50, 2, 32), 100);
        double start = boss.position().distanceTo(pig.position());
        helper.assertTrue(boss.startLeap(helper.getLevel(), pig), "He finds a spot beside his prey");
        helper.runAfterDelay(KingLurkerEntity.LEAP_CAST + 2, () -> {
            double now = boss.position().distanceTo(pig.position());
            helper.assertTrue(now < 10 && now < start - 20 && !boss.isLeaping() && !boss.isNoGravity(), "Almost a teleport: he lands right beside it, distance " + now);
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "king_lurker_soldiers")
    public static void soldiersCallsTwoToSixMegahorns(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        var pig = pig(helper, new BlockPos(32, 2, 56), 1000);
        boss.setTarget(pig);
        int count = KingLurkerRules.summonSoldiers(boss, helper.getLevel(), pig);
        var soldiers = helper.getLevel().getEntitiesOfClass(MegahornEntity.class, new AABB(boss.blockPosition()).inflate(24), m -> DryoskelRules.serves(m, boss));
        helper.assertTrue(count >= 2 && count <= 6 && soldiers.size() == count, "Two to six Megahorns, got " + count);
        var soldier = soldiers.get(0);
        helper.assertTrue(soldier.getTarget() == pig && !soldier.foe(boss) && !boss.hurt(boss.damageSources().mobAttack(soldier), 10)
                && !BossTargeting.validVictim(boss, soldier), "His soldiers share his prey, and neither side can touch the other");
        boss.discard(); soldiers.forEach(MegahornEntity::discard); pig.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "megahorn_attributes")
    public static void megahornAttributesAndImmunities(GameTestHelper helper) {
        floor(helper);
        var soldier = megahorn(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(soldier.getMaxHealth() == 240 && soldier.getAttributeValue(Attributes.ATTACK_DAMAGE) == 50 && soldier.getArmorValue() == 10
                && Math.abs(soldier.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.4) < 1e-6 && soldier.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1
                && soldier.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && soldier.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 2,
                "Megahorn: 240 health, 50 damage, 10 armor, 0.4 speed, full knockback resistance, 128 tracking, 2 reach");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!soldier.hurt(sources.fall(), 100) && !soldier.hurt(sources.cactus(), 100) && !soldier.addEffect(new MobEffectInstance(MobEffects.POISON, 100))
                && soldier.getHealth() == 240, "Immune to falls, cacti and potions");
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        int landed = 0, swings = 500;
        for (int i = 0; i < swings; i++) { soldier.invulnerableTime = 0; soldier.setHealth(240); if (soldier.hurt(soldier.damageSources().playerAttack(player), 1)) landed++; }
        float dodged = 1 - landed / (float) swings;
        helper.assertTrue(dodged > 0.12F && dodged < 0.28F, "About 20% of attacks are dodged, got " + dodged);
        soldier.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "megahorn_missile")
    public static void fistMissilesBurstOnContact(GameTestHelper helper) {
        floor(helper);
        var soldier = megahorn(helper, new BlockPos(32, 2, 18));
        var pig = pig(helper, new BlockPos(32, 2, 34), 500); pig.setNoGravity(true);
        var missile = soldier.fire(helper.getLevel(), true, pig);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(missile.isRemoved() && pig.getHealth() < 500 - MegahornMissileEntity.HIT_DAMAGE + 1, "The fist flies to its prey and bursts, health " + pig.getHealth());
            helper.assertTrue(soldier.getHealth() == 240, "Its own blast never hurts it");
            soldier.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "megahorn_poison")
    public static void poisonCloudPoisonsEveryFoeWithinFourBlocks(GameTestHelper helper) {
        floor(helper);
        var soldier = megahorn(helper, new BlockPos(32, 2, 32));
        var near = pig(helper, new BlockPos(34, 2, 33), 100);
        var far = pig(helper, new BlockPos(32, 2, 42), 100);
        soldier.poisonCloud(helper.getLevel());
        helper.assertTrue(near.hasEffect(MobEffects.POISON) && !far.hasEffect(MobEffects.POISON) && soldier.cloudActive(), "Everyone within 4 blocks is poisoned, nobody beyond");
        helper.runAfterDelay(MegahornEntity.CLOUD_TICKS + 2, () -> {
            helper.assertTrue(!soldier.cloudActive(), "The cloud lingers for 3 s");
            soldier.discard(); near.discard(); far.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "megahorn_flight")
    public static void megahornTakesToTheAirForPreyOutOfReach(GameTestHelper helper) {
        floor(helper);
        for (int x = 28; x < 37; x++) for (int z = 40; z < 49; z++) helper.setBlock(new BlockPos(x, 12, z), Blocks.STONE);
        var soldier = helper.spawn(UCDM.MEGAHORN.get(), new BlockPos(32, 2, 30));
        var pig = pig(helper, new BlockPos(32, 13, 44), 2000);
        soldier.setTarget(pig);
        helper.runAfterDelay(20, () -> helper.assertTrue(soldier.isFlying(), "Prey high above: it flies"));
        helper.runAfterDelay(160, () -> {
            helper.assertTrue(pig.getHealth() < 2000, "It reaches the ledge in flight and attacks, pig health " + pig.getHealth());
            soldier.discard(); pig.discard(); helper.succeed();
        });
    }
}
