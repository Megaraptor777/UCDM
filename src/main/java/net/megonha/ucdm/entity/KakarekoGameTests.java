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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class KakarekoGameTests {
    private static KakarekoEntity kakareko(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.KAKAREKO.get(), pos); boss.setNoAi(true); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000); pig.setHealth(1000); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 4; x <= 60; x++) for (int z = 16; z <= 48; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "kakareko_attributes")
    public static void attributesAndImmunities(GameTestHelper helper) {
        var boss = kakareko(helper, new BlockPos(32, 2, 32));
        helper.assertTrue(boss.getMaxHealth() == 950 && boss.getHealth() == 950 && boss.getArmorValue() == 6, "Kakareko requires 950 health and 6 armor");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 75 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.47
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 128 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Kakareko attributes");
        helper.assertTrue(Math.abs(boss.getBbWidth() - 2.4F) < 0.01 && Math.abs(boss.getBbHeight() - 6F) < 0.01, "The box must fit its upright half");
        helper.assertTrue(!boss.hurt(boss.damageSources().fall(), 100) && !boss.hurt(boss.damageSources().cactus(), 100)
                && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)), "Kakareko must ignore falls, cacti and potions");
        helper.assertTrue(boss.eyeEmitter(1).y - boss.getY() > 5.6 && boss.eyeEmitter(1).y - boss.getY() < 6.2, "The eye must sit on top of the head");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "kakareko_clones")
    public static void clonesSplitAroundAndBreakAtTheFirstHit(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 32));
        boss.clone(helper.getLevel());
        helper.runAtTickTime(3, () -> {
            var all = helper.getLevel().getEntitiesOfClass(KakarekoEntity.class, boss.getBoundingBox().inflate(20));
            long clones = all.stream().filter(KakarekoEntity::isClone).count();
            helper.assertTrue(clones >= 4 && clones <= 7, "Kakareko must split into four to seven clones, got " + clones);
            var clone = all.stream().filter(KakarekoEntity::isClone).findFirst().orElseThrow();
            clone.hurt(helper.getLevel().damageSources().generic(), 1);
            helper.assertTrue(clone.isRemoved(), "A clone must vanish when it takes any damage");
            helper.assertTrue(!boss.hurt(helper.getLevel().damageSources().mobAttack(clone), 50), "Clones must not damage Kakareko");
        });
        helper.runAtTickTime(6, () -> {
            boss.discard();
        });
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(KakarekoEntity.class, helper.getBounds().inflate(20)).isEmpty(), "Clones must vanish with their owner");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "kakareko_fuel")
    public static void nightmareFuelRestoresEightPercentOnKill(GameTestHelper helper) {
        var boss = kakareko(helper, new BlockPos(32, 2, 32)); var victim = pig(helper, new BlockPos(36, 2, 32));
        boss.setHealth(100); victim.setHealth(1);
        victim.hurt(helper.getLevel().damageSources().mobAttack(boss), 10);
        helper.runAtTickTime(2, () -> {
            helper.assertTrue(!victim.isAlive() && boss.getHealth() >= 100 + 76 && boss.getHealth() < 100 + 76 + 5, "Kakareko must heal 8% of max health after a kill, has " + boss.getHealth());
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "kakareko_tornado")
    public static void tornadoHitsOnceAndThrowsUpward(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(16, 2, 32)); var victim = pig(helper, new BlockPos(30, 2, 32));
        var tornado = UCDM.TERROR_TORNADO.get().create(helper.getLevel());
        tornado.setup(boss, new Vec3(1, 0, 0), 100); tornado.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(24, 2, 32))));
        helper.getLevel().addFreshEntity(tornado);
        double ground = helper.absolutePos(new BlockPos(30, 2, 32)).getY();
        helper.succeedWhen(() -> helper.assertTrue(victim.getHealth() == 900 && victim.getY() > ground + 1,
                "Tornado must deal exactly 100 damage once and fling the victim upward"));
    }

    /** One moment it is over there; the next, beside its prey, and not a block of the world has changed. */
    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "kakareko_step")
    public static void nightmareStepAppearsBesideThePrey(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(8, 2, 32)); var target = pig(helper, new BlockPos(52, 2, 32));
        boss.setTarget(target); Vec3 start = boss.position(); boss.begin(KakarekoEntity.STEP, 160);
        int began = 0; boolean[] hidden = {false};
        helper.onEachTick(() -> hidden[0] |= boss.isInvisible());
        helper.runAtTickTime(began + KakarekoEntity.STEP_GO - 3, () -> helper.assertTrue(boss.position().distanceTo(start) < 0.5 && "sumir".equals(boss.animation()), "It shudders where it stands first: " + boss.animation()));
        helper.runAtTickTime(began + KakarekoEntity.STEP_BACK + 3, () -> {
            helper.assertTrue(hidden[0] && !boss.isInvisible() && "surgir".equals(boss.animation()), "It is gone for a moment and seen again: " + hidden[0] + ", " + boss.animation());
            helper.assertTrue(boss.distanceTo(target) < 8 && boss.distanceTo(target) > 2, "Beside its prey, not on top of it: " + boss.distanceTo(target));
            helper.assertTrue(!boss.noPhysics && !boss.isNoGravity(), "With its weight and its body");
            for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(4, 2, 16)), helper.absolutePos(new BlockPos(60, 12, 48)))) {
                var state = helper.getLevel().getBlockState(pos);
                helper.assertTrue(!state.is(Blocks.COAL_BLOCK) && !state.is(Blocks.REDSTONE_BLOCK), "No portal is built any more");
            }
        });
        helper.runAtTickTime(began + KakarekoEntity.STEP_END + 4, () -> { helper.assertTrue(boss.animation() == null && !boss.isChanneling(), "And it is over"); helper.succeed(); });
    }

    /** Portals of the old False Wall saved in a world from before 0.61.0 give their blocks back. */
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "kakareko_old_portals")
    public static void oldPortalsAreUndone(GameTestHelper helper) {
        floor(helper);
        BlockPos at = new BlockPos(20, 4, 20); helper.setBlock(at, Blocks.REDSTONE_BLOCK);
        var boss = kakareko(helper, new BlockPos(32, 2, 32)); boss.setNoAi(true);
        var tag = new net.minecraft.nbt.CompoundTag(); boss.addAdditionalSaveData(tag);
        var portal = new net.minecraft.nbt.CompoundTag(); portal.putLong("Pos", helper.absolutePos(at).asLong()); portal.put("State", net.minecraft.nbt.NbtUtils.writeBlockState(Blocks.GLASS.defaultBlockState()));
        var portals = new net.minecraft.nbt.ListTag(); portals.add(portal); tag.put("PortalBlocks", portals);
        boss.readAdditionalSaveData(tag);
        helper.runAtTickTime(4, () -> { helper.assertBlockPresent(Blocks.GLASS, at); helper.succeed(); });
    }

    /** Each blow lands on its own tick, not when it starts, and only on whoever is still there. */
    @GameTest(template = "leap_arena", timeoutTicks = 140, batch = "kakareko_blows")
    public static void blowsLandWithTheirAnimation(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 32)); var victim = pig(helper, new BlockPos(32, 2, 35)); boss.setTarget(victim);
        String[] animations = {"garra", "garra_m", "mordida", "esmagar"}; int[] hits = {7, 7, 7, 16};
        for (int i = 0; i < 4; i++) {
            int blow = i, start = 5 + i * 32;
            float before = 1000 - 75 * i;
            helper.runAtTickTime(start, () -> {
                victim.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 35)))); victim.invulnerableTime = 0;
                helper.assertTrue(boss.doHurtTarget(victim) && animations[blow].equals(boss.animation()), "Blow " + blow + " must be " + animations[blow] + ", is " + boss.animation());
                helper.assertTrue(!boss.doHurtTarget(victim), "One blow at a time");
            });
            helper.runAtTickTime(start + hits[blow] - 2, () -> helper.assertTrue(victim.getHealth() == before, animations[blow] + " must not hurt before it lands"));
            helper.runAtTickTime(start + hits[blow] + 2, () -> helper.assertTrue(victim.getHealth() == before - 75, animations[blow] + " must have landed, health " + victim.getHealth()));
        }
        helper.runAtTickTime(135, () -> { helper.assertTrue(boss.animation() == null, "The last blow must be over"); helper.succeed(); });
    }

    /** The beam leaves the eye the model shows, the head and the hindquarters can be hit, and the laser burns for its four seconds. */
    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "kakareko_laser")
    public static void laserLeavesTheEyeAndTheBodyFollowsTheModel(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 24)); var victim = pig(helper, new BlockPos(32, 2, 40)); boss.setTarget(victim);
        boss.begin(KakarekoEntity.LASER, 180);
        helper.runAtTickTime(17, () -> helper.assertTrue(victim.getHealth() == 1000 && "olhar_laser".equals(boss.animation()), "It must charge for a second first"));
        helper.runAtTickTime(60, () -> {
            Vec3 eye = boss.eyeEmitter(1).subtract(boss.position()), ahead = Vec3.directionFromRotation(0, boss.yBodyRot);
            helper.assertTrue(victim.getHealth() < 1000 && boss.isFiringLaser(), "The beam must burn its target");
            helper.assertTrue(eye.y > 4.5 && eye.y < 6 && eye.dot(ahead) > 1 && eye.dot(ahead) < 2.6, "The eye must lean over the front legs, is " + eye);
            var parts = boss.getParts();
            Vec3 head = parts[0].position().subtract(boss.position()), rump = parts[1].position().subtract(boss.position());
            helper.assertTrue(head.dot(ahead) > 1.2 && head.y > 3.5 && rump.dot(ahead) < -1.4 && rump.y < 1, "The head must be ahead and the hindquarters behind, " + head + " / " + rump);
            float health = boss.getHealth();
            helper.assertTrue(parts[1].hurt(helper.getLevel().damageSources().generic(), 20) && boss.getHealth() < health, "Hitting the hindquarters must hurt it");
        });
        helper.runAtTickTime(118, () -> { helper.assertTrue(!boss.isChanneling() && boss.animation() == null, "The laser must be over"); helper.succeed(); });
    }

    /**
     * The GameTest server only loads its own test level, not datapack dimensions, so the trip into ucdm:nightmare
     * itself cannot run here. This covers the arena it builds and the saved-position return used by every exit path.
     */
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "kakareko_nightmare")
    public static void nightmareArenaAndReturnTrip(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel(); var boss = kakareko(helper, new BlockPos(32, 2, 32)); var target = pig(helper, new BlockPos(40, 2, 32));
        Vec3 home = target.position();
        BlockPos center = NightmareRealm.buildArena(level, boss.getUUID());
        var floorBlock = level.getBlockState(center.below());
        helper.assertTrue(floorBlock.is(Blocks.COAL_BLOCK) || floorBlock.is(Blocks.BASALT) || floorBlock.is(Blocks.OBSIDIAN), "Arena floor must be coal, basalt or obsidian");
        helper.assertTrue(level.getBlockState(center.above(5)).isAir() && !level.getBlockState(center.above(NightmareRealm.HEIGHT)).isAir()
                && !level.getBlockState(center.offset(NightmareRealm.RADIUS, 3, 0)).isAir(), "Arena must be a closed cave with open interior");
        NightmareRealm.rememberReturn(target, boss.getUUID());
        NightmareRealm.send(target, level, Vec3.atBottomCenterOf(center.offset(0, 0, -9)), 0);
        helper.runAtTickTime(3, () -> {
            helper.assertTrue(target.position().distanceTo(home) > 100, "Target must have been moved into the arena");
            NightmareRealm.returnFromNightmare(target);
        });
        helper.runAtTickTime(6, () -> {
            helper.assertTrue(target.position().distanceTo(home) < 0.5 && !target.getPersistentData().contains("UcdmNightmareReturn"), "Target must return to its saved position");
            helper.succeed();
        });
    }
}
