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
        helper.assertTrue(boss.getBbWidth() == 4.4F && boss.getBbHeight() == 6.6F && boss.getParts().length == 6, "His body and six parts: head, neck, chest, abdomen and sting");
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

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "king_lurker_breath")
    public static void fourDodgesInARowLeaveHimOutOfBreath(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var arrow = new Arrow(helper.getLevel(), player, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
        int[] refused = {0};
        helper.onEachTick(() -> { if (!boss.isRemoved() && !boss.isDodging() && boss.cast() == 0 && refused[0] < 4) { boss.dodgeFrom(null); if (boss.isDodging()) refused[0]++; } });
        helper.succeedWhen(() -> {
            helper.assertTrue(boss.cast() == KingLurkerEntity.BREATHLESS && refused[0] == 4, "After four dodges in a row he stops for breath, dodges " + refused[0]);
            boss.invulnerableTime = 0;
            helper.assertTrue(boss.hurt(boss.damageSources().arrow(arrow, player), 20) && !boss.isDodging(), "Out of breath, even arrows land");
            boss.discard();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "king_lurker_field")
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

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "king_lurker_shatter")
    public static void enoughBlowsShatterTheFieldAndStunHim(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        boss.begin(KingLurkerEntity.FIELD, 500);
        helper.runAfterDelay(KingLurkerEntity.FIELD_RAISE + 2, () -> {
            boss.hurt(boss.damageSources().playerAttack(player), 290);
            helper.assertTrue(KingLurkerRules.shielded(boss) && boss.getHealth() == 2400, "290 damage is not quite enough");
            boss.hurt(boss.damageSources().playerAttack(player), 20);
            helper.assertTrue(!KingLurkerRules.shielded(boss) && boss.cast() == KingLurkerEntity.STUNNED && boss.getHealth() == 2400, "300 shatters it and leaves him stunned");
            helper.assertTrue(boss.hurt(boss.damageSources().playerAttack(player), 50), "Stunned, he dodges nothing");
            boss.discard(); helper.succeed();
        });
    }

    private static java.util.List<KingWorkEntity> works(GameTestHelper helper, int kind) {
        return helper.getLevel().getEntitiesOfClass(KingWorkEntity.class, new AABB(helper.absolutePos(new BlockPos(32, 4, 32))).inflate(44), e -> e.kind() == kind);
    }
    private static java.util.List<Mob> brood(GameTestHelper helper, KingLurkerEntity boss) { return helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(boss.blockPosition()).inflate(48), m -> DryoskelRules.serves(m, boss)); }
    /** That many zombies of his. */
    private static java.util.List<Mob> sons(GameTestHelper helper, KingLurkerEntity boss, int count) {
        var list = new java.util.ArrayList<Mob>();
        for (int i = 0; i < count; i++) { var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(24 + 4 * i, 2, 44)); KingLurkerRules.adopt(zombie, boss, null); list.add(zombie); }
        return list;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "king_lurker_children")
    public static void myChildrenHatchGoldenLoyalAndThreeTimesStronger(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        var pig = pig(helper, new BlockPos(32, 2, 56), 1000);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        boss.setTarget(pig);
        boss.begin(KingLurkerEntity.CHILDREN, 1400);
        var struck = new KingWorkEntity[1];   // the same egg both times: the list changes order as they settle
        helper.runAfterDelay(50, () -> {
            var eggs = works(helper, KingWorkEntity.EGG);
            helper.assertTrue(eggs.size() == 7 && brood(helper, boss).isEmpty(), "Seven golden eggs behind him and no child yet, got " + eggs.size());
            struck[0] = eggs.get(6);
            helper.assertTrue(struck[0].hurt(boss.damageSources().playerAttack(player), 5) && !struck[0].isRemoved(), "One blow cracks an egg");
        });
        helper.runAfterDelay(55, () -> { struck[0].hurt(boss.damageSources().playerAttack(player), 5); helper.assertTrue(struck[0].isRemoved(), "Two break it, and nobody is born of it"); });
        helper.runAfterDelay(112, () -> {
            var children = brood(helper, boss);
            // Other mods' monsters may teleport off or vanish on their own right after hatching (with Other Side installed, some do).
            helper.assertTrue(works(helper, KingWorkEntity.EGG).isEmpty() && children.size() >= 6 && children.size() <= 17, "The other six hatch, got " + children.size());
            var kinds = new HashSet<EntityType<?>>(); children.forEach(m -> kinds.add(m.getType()));
            helper.assertTrue(kinds.size() == children.size(), "All of different kinds");
            helper.assertTrue(children.stream().noneMatch(KingLurkerRules::boss), "Never a boss among them");
            for (Mob child : children) {
                var health = child.getAttribute(Attributes.MAX_HEALTH).getModifier(KingLurkerRules.HEALTH);
                var speed = child.getAttribute(Attributes.MOVEMENT_SPEED);
                helper.assertTrue(child.hasEffect(UCDM.KING_LURKER_CONTROL) && child.getTarget() == pig && health != null && health.amount() == 2
                        && (speed == null || speed.getModifier(KingLurkerRules.SPEED).amount() == 0.6), "Golden, hunting his prey, triple health and 60% faster: " + child.getType() + " after " + child.getTarget());
            }
            Mob first = children.get(0), second = children.get(1);
            float before = second.getHealth();
            second.hurt(second.damageSources().mobAttack(first), 5);
            helper.assertTrue(second.getHealth() == before, "His children never hurt one another");
            first.setTarget(second);
            helper.assertTrue(first.getTarget() == pig, "They never change prey on their own");
            helper.assertTrue(!BossTargeting.validVictim(boss, first) && !boss.hurt(boss.damageSources().mobAttack(first), 10), "Neither he nor they can hurt the other");
            helper.assertTrue((KingLurkerRules.shielded(first) || KingLurkerRules.tryMinionField(first, helper.getLevel())) && KingLurkerRules.shielded(first), "His children raise force fields of their own");
            boss.discard();
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(second.getPersistentData().contains(DryoskelRules.DOOM), "Without their king they start to fade away");
                children.forEach(Mob::discard); pig.discard(); helper.succeed();
            });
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
        helper.runAfterDelay(KingLurkerEntity.GAMMA_END + 12, () -> {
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
        helper.assertTrue(boss.position().distanceTo(pig.position()) == start && helper.getLevel().getEntitiesOfClass(KingWorkEntity.class, new AABB(pig.blockPosition()).inflate(20)).isEmpty(), "He gathers himself before he moves, and leaves nothing standing where he will land");
        helper.runAfterDelay(26, () -> {
            double now = boss.position().distanceTo(pig.position());
            helper.assertTrue(now < 10 && now < start - 20 && !boss.isLeaping() && !boss.isNoGravity(), "Almost a teleport: he lands right beside it, distance " + now);
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "king_lurker_soldiers")
    public static void soldiersFlyInAndStandGuardAroundHim(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 34));
        var pig = pig(helper, new BlockPos(32, 2, 60), 100000);
        // Prey hidden behind a wall is what makes the mod's heavyweights charge: a soldier on guard must not.
        for (int x = 20; x <= 44; x++) for (int y = 2; y <= 9; y++) helper.setBlock(new BlockPos(x, y, 54), net.minecraft.world.level.block.Blocks.OBSIDIAN);
        boss.setTarget(pig);
        int count = KingLurkerRules.summonSoldiers(boss, helper.getLevel(), pig);
        var soldiers = helper.getLevel().getEntitiesOfClass(MegahornEntity.class, new AABB(boss.blockPosition()).inflate(48), m -> DryoskelRules.serves(m, boss));
        helper.assertTrue(count >= 2 && count <= 6 && soldiers.size() == count, "Two to six Megahorns, got " + count);
        helper.assertTrue(soldiers.stream().allMatch(m -> m.isFlying() && m.arriving() && m.getY() > boss.getY() + 10), "They come flying, high behind him");
        var soldier = soldiers.get(0);
        helper.assertTrue(soldier.getTarget() == pig && !soldier.foe(boss) && !boss.hurt(boss.damageSources().mobAttack(soldier), 10)
                && !BossTargeting.validVictim(boss, soldier), "His soldiers share his prey, and neither side can touch the other");
        helper.runAfterDelay(190, () -> {
            for (var m : soldiers) helper.assertTrue(!m.arriving() && !m.noPhysics && m.distanceTo(boss) < MegahornEntity.POST + 5, "Each at its post around him, one is " + m.distanceTo(boss) + " blocks away");
            boss.discard(); soldiers.forEach(MegahornEntity::discard); pig.discard(); helper.succeed();
        });
    }

    // --- Physical attacks ---
    private static void physical(GameTestHelper helper, int kind, double distance, float side, float damage) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        var target = pig(helper, new BlockPos(32, 2, 32), 5000);
        Vec3 at = boss.local(side, 0, distance), miss = boss.local(-side, 0, -distance); target.setPos(at); target.setNoGravity(true);
        var safe = pig(helper, new BlockPos(32, 2, 32), 5000); safe.setPos(kind == KingLurkerEntity.TRAMPLE ? boss.local(0, 0, 9) : miss); safe.setNoGravity(true);
        boss.startAttack(kind, target);
        helper.onEachTick(() -> { if (boss.attack() != 0) { target.setPos(at); target.setDeltaMovement(Vec3.ZERO); } });
        helper.runAfterDelay(36, () -> {
            helper.assertTrue(boss.attack() == 0 && Math.abs(5000 - target.getHealth() - damage) < 1, "It takes " + damage + ", took " + (5000 - target.getHealth()));
            helper.assertTrue(safe.getHealth() == 5000, "Nobody on the other side is touched, lost " + (5000 - safe.getHealth()));
            boss.discard(); target.discard(); safe.discard(); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "king_lurker_bite")
    public static void biteLandsWithTheJaws(GameTestHelper helper) { physical(helper, KingLurkerEntity.BITE, 9, 0, 260); }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "king_lurker_claw")
    public static void clawsRakeOneAfterTheOther(GameTestHelper helper) { physical(helper, KingLurkerEntity.CLAW, 5, 0.4F, 286); }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "king_lurker_antler")
    public static void antlersTossWhoeverIsAhead(GameTestHelper helper) { physical(helper, KingLurkerEntity.ANTLER, 8, 0, 286); }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "king_lurker_trample")
    public static void tramplingShakesTheGround(GameTestHelper helper) { physical(helper, KingLurkerEntity.TRAMPLE, 1.5, 3.7F, 325); }
    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "king_lurker_sweep")
    public static void abdomenSweepsBehindHim(GameTestHelper helper) { physical(helper, KingLurkerEntity.SWEEP, -6, 1, 234); }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "king_lurker_decree")
    public static void theDecreeIsObeyedOrPaidFor(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        Vec3 at = boss.local(0, 0, 16); player.moveTo(at.x, at.y, at.z, boss.yBodyRot + 180, 0);
        player.setYHeadRot(boss.yBodyRot + 180);
        helper.assertTrue(!boss.obeys(player, KingLurkerEntity.KNEEL) && !boss.obeys(player, KingLurkerEntity.AVERT), "Standing and staring at the king is defiance");
        player.setShiftKeyDown(true); player.setYRot(boss.yBodyRot);
        helper.assertTrue(boss.obeys(player, KingLurkerEntity.KNEEL) && boss.obeys(player, KingLurkerEntity.AVERT), "Kneeling and looking away is not");
        boss.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "king_lurker_sting")
    public static void theStingSpitsAcidThatLeavesPools(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 20));
        var pig = pig(helper, new BlockPos(32, 2, 40), 5000);
        boss.setTarget(pig); boss.begin(KingLurkerEntity.STING, 220);
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(works(helper, KingWorkEntity.POOL).size() == 3, "Three drops, three pools, got " + works(helper, KingWorkEntity.POOL).size());
            helper.assertTrue(5000 - pig.getHealth() >= 180 * 3 && pig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "Each drop burns and the pools go on burning, lost " + (5000 - pig.getHealth()));
            boss.discard(); pig.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "king_lurker_map")
    public static void theAstralMapSharesHisWounds(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 28));
        var sons = sons(helper, boss, 2);
        boss.drawMap(helper.getLevel());
        helper.assertTrue(boss.mapped() && boss.links().length == 2, "A thread to each child");
        float whole = boss.getHealth(); boss.hurt(boss.damageSources().magic(), 40);
        float lost = whole - boss.getHealth();
        helper.assertTrue(lost > 15 && lost <= 20.1F && sons.stream().allMatch(m -> m.getHealth() < m.getMaxHealth()), "Half the blow for him, the rest among them; he lost " + lost);
        sons.forEach(Mob::kill);
        helper.runAfterDelay(12, () -> { helper.assertTrue(!boss.mapped() && boss.links().length == 0, "With all of them dead the map is torn"); boss.discard(); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 420, batch = "king_lurker_barrier")
    public static void theBarrierHoldsClosesInAndBreaks(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 32));
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var pig = pig(helper, new BlockPos(32, 2, 46), 1000);
        boss.raiseBarrier(helper.getLevel());
        var barrier = helper.getLevel().getEntitiesOfClass(KingBarrierEntity.class, boss.getBoundingBox().inflate(8)).get(0);
        var south = barrier.getParts()[1];
        helper.runAfterDelay(5, () -> {
            double before = pig.getZ(); pig.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(0, 0, 12));
            helper.assertTrue(pig.getZ() - before < 4 && pig.getZ() < south.getBoundingBox().minZ, "Nobody walks through the walls");
            helper.assertTrue(!boss.canCollideWith(south), "But he does");
        });
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(pig.getZ() - boss.getZ() < KingBarrierEntity.NARROW, "They close in and push everyone along, pig at " + (pig.getZ() - boss.getZ()));
            south.hurt(boss.damageSources().playerAttack(player), 200);
            helper.assertTrue(barrier.stands(1), "250 damage it takes");
            south.hurt(boss.damageSources().playerAttack(player), 60);
            helper.assertTrue(!barrier.stands(1) && barrier.stands(0) && barrier.stands(2) && barrier.stands(3), "Broken, that wall is gone and the others stay");
            double before = pig.getZ(); pig.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(0, 0, 8));
            helper.assertTrue(pig.getZ() - before > 7, "And there is a way out");
            boss.discard(); pig.discard(); helper.runAfterDelay(3, () -> { helper.assertTrue(barrier.isRemoved(), "Without him it falls"); helper.succeed(); });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "king_lurker_heir")
    public static void theHeirGrowsAndHealsHisFather(GameTestHelper helper) {
        floor(helper);
        var boss = king(helper, new BlockPos(32, 2, 28));
        var son = sons(helper, boss, 1).get(0); float health = son.getMaxHealth(), height = son.getBbHeight();
        boss.crownHeir(helper.getLevel());
        helper.assertTrue(boss.heir(helper.getLevel()) == son && KingLurkerRules.crowned(son) && son.getMaxHealth() == health * 2 && works(helper, KingWorkEntity.CROWN).size() == 1, "Crowned, with twice the health");
        boss.setHealth(1000);
        helper.runAfterDelay(20, () -> {
            float healed = boss.getHealth() - 1000;
            helper.assertTrue(son.getBbHeight() > height * 1.5F && healed > 18 && healed < 23, "It grows, and while it lives he heals 20 a second, got " + healed);
            son.kill();
            helper.runAfterDelay(5, () -> { helper.assertTrue(boss.heir(helper.getLevel()) == null && works(helper, KingWorkEntity.CROWN).isEmpty(), "Dead, the crown falls"); boss.discard(); helper.succeed(); });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "king_lurker_usurper")
    public static void monstersBowToTheUsurperAndTheKingComes(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); level.setDayTime(18000);
        var player = helper.makeMockServerPlayerInLevel();
        player.moveTo(helper.absoluteVec(new Vec3(32, 2, 32))); player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(36, 2, 32));
        helper.runAfterDelay(3, () -> {
            zombie.setTarget(player);
            helper.assertTrue(level.isNight() && zombie.getTarget() == player, "Bareheaded, a monster takes them as prey");
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(UCDM.USURPER_CROWN.get()));
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(zombie.getTarget() == null, "With the crown on, at night, it bows");
                zombie.setTarget(player); helper.assertTrue(zombie.getTarget() == null, "And will not attack");
                var boss = KingLurkerRules.dethrone(player, level);
                helper.assertTrue(boss != null && boss.cast() == KingLurkerEntity.ARRIVE && player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty(), "The king comes and takes the crown");
                helper.assertTrue(KingLurkerRules.dethrone(player, level) == null, "Never two of them");
                zombie.setTarget(player); helper.assertTrue(zombie.getTarget() == player, "And its wearer is nobody again");
                level.setDayTime(6000); boss.discard(); zombie.discard(); player.discard(); helper.succeed();
            });
        });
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
        soldier.parryCooldown = 1000;   // (its guard has a test of its own)
        for (int i = 0; i < swings; i++) { soldier.invulnerableTime = 0; soldier.dodgeTicks = soldier.dodgeCooldown = 0; soldier.setHealth(240); if (soldier.hurt(soldier.damageSources().playerAttack(player), 1)) landed++; }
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
        helper.runAfterDelay(20, () -> helper.assertTrue(near.hasEffect(MobEffects.POISON) && !far.hasEffect(MobEffects.POISON) && soldier.cloudActive(), "Everyone within 4 blocks of it is poisoned, nobody beyond"));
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
