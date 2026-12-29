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
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 75 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == KakarekoEntity.SPEED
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
    public static void anyDeathFeedsIt(GameTestHelper helper) {
        var boss = kakareko(helper, new BlockPos(32, 2, 32)); var victim = pig(helper, new BlockPos(36, 2, 32)); var player = ElectroniteGameTests.player(helper, new BlockPos(28, 2, 32));
        boss.setHealth(100); victim.setHealth(1);
        victim.hurt(helper.getLevel().damageSources().mobAttack(boss), 10);
        helper.assertTrue(!victim.isAlive() && boss.getHealth() == 176, "Even the death of an animal gives it 8% of its health back, has " + boss.getHealth());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(player, helper.getLevel().damageSources().mobAttack(boss)));
        helper.assertTrue(boss.getHealth() == 252, "And that of a player, has " + boss.getHealth());
        player.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "kakareko_tornado")
    public static void tornadoHitsOnceAndThrowsUpward(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(16, 2, 32)); var victim = pig(helper, new BlockPos(30, 2, 32));
        var tornado = UCDM.TERROR_TORNADO.get().create(helper.getLevel());
        tornado.setup(boss, new Vec3(1, 0, 0), KakarekoEntity.skill("terror_storm")); tornado.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(24, 2, 32))));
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
        boss.setTarget(target); Vec3 start = boss.position(); boss.begin(KakarekoEntity.STEP);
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
        String[] animations = {"garra", "garra_m", "mordida", "esmagar"}; int[] blows = {KakarekoEntity.CLAW, -KakarekoEntity.CLAW, KakarekoEntity.BITE, KakarekoEntity.SLAM}; int[] hits = {7, 7, 7, 20}; float[] hurts = {75, 75, 75, 75}; float[] left = {1000};
        for (int i = 0; i < 4; i++) {
            int blow = i, start = 5 + i * 32;
            helper.runAtTickTime(start, () -> {
                victim.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 35)))); victim.invulnerableTime = 0;
                boss.attack(blows[blow]); helper.assertTrue(animations[blow].equals(boss.animation()), "Blow " + blow + " must be " + animations[blow] + ", is " + boss.animation());
                helper.assertTrue(!boss.doHurtTarget(victim), "One blow at a time");
            });
            helper.runAtTickTime(start + hits[blow] - 2, () -> helper.assertTrue(victim.getHealth() == left[0], animations[blow] + " must not hurt before it lands"));
            helper.runAtTickTime(start + hits[blow] + 2, () -> { left[0] -= hurts[blow]; helper.assertTrue(victim.getHealth() == left[0], animations[blow] + " must take " + hurts[blow] + ", health " + victim.getHealth()); });
        }
        helper.runAtTickTime(140, () -> { helper.assertTrue(boss.animation() == null, "The last blow must be over"); helper.succeed(); });
    }

    /** The beam leaves the eye the model shows, the head and the hindquarters can be hit, and the laser burns for its four seconds. */
    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "kakareko_laser")
    public static void laserLeavesTheEyeAndTheBodyFollowsTheModel(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 24)); var victim = pig(helper, new BlockPos(32, 2, 40)); boss.setTarget(victim);
        boss.begin(KakarekoEntity.LASER);
        helper.runAtTickTime(12, () -> helper.assertTrue(victim.getHealth() == 1000 && "olhar_laser".equals(boss.animation()), "It must charge for 0.7 s first"));
        helper.runAtTickTime(60, () -> {
            Vec3 eye = boss.eyeEmitter(1).subtract(boss.position()), ahead = Vec3.directionFromRotation(0, boss.yBodyRot);
            helper.assertTrue(victim.getHealth() < 5000 && boss.isFiringLaser(), "The beam must burn its target");
            helper.assertTrue(eye.y > 4.5 && eye.y < 6 && eye.dot(ahead) > 1 && eye.dot(ahead) < 2.6, "The eye must lean over the front legs, is " + eye);
            var parts = boss.getParts();
            Vec3 head = parts[0].position().subtract(boss.position()), rump = parts[1].position().subtract(boss.position());
            helper.assertTrue(head.dot(ahead) > 1.2 && head.y > 3.5 && rump.dot(ahead) < -1.4 && rump.y < 1, "The head must be ahead and the hindquarters behind, " + head + " / " + rump);
            float health = boss.getHealth();
            helper.assertTrue(parts[1].hurt(helper.getLevel().damageSources().generic(), 20) && boss.getHealth() < health, "Hitting the hindquarters must hurt it");
        });
        helper.runAtTickTime(20, () -> victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(5000)); helper.runAtTickTime(21, () -> victim.setHealth(5000));
        helper.runAtTickTime(105, () -> helper.assertTrue(5000 - victim.getHealth() >= 1050 && 5000 - victim.getHealth() <= 1215, "15 every tick from whoever stands still; took " + (5000 - victim.getHealth())));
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

    // --- 0.98.0: the planned fight ---
    /** One that moves and fights, but only does what the test tells it to: it never walks up to anyone. */
    private static KakarekoEntity live(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.KAKAREKO.get(), pos); boss.goalSelector.removeAllGoals(goal -> true); return boss;
    }
    private static double lost(Pig pig) { return 1000 - pig.getHealth(); }

    /** Left to itself, for half a minute: what it does next cannot be told, and it never stops doing something. */
    @GameTest(template = "leap_arena", timeoutTicks = 720, batch = "kakareko_draw")
    public static void itsFightIsDrawnByLotWithoutRest(GameTestHelper helper) {
        floor(helper); var boss = helper.spawn(UCDM.KAKAREKO.get(), new BlockPos(32, 2, 28)); var victim = pig(helper, new BlockPos(32, 2, 34)); victim.setInvulnerable(true); boss.setTarget(victim);
        var casts = new java.util.ArrayList<Integer>(); int[] idle = {0, 0}, blows = {0}, chasing = {0, 0};
        helper.onEachTick(() -> {
            if (boss.isRemoved()) return; int cast = boss.cast(); String doing = boss.animation(); boolean still = cast == 0 && doing == null && victim.onGround(), near = victim.hasLineOfSight(boss) && victim.distanceTo(boss) < 20;
            idle[0] = still && near ? idle[0] + 1 : 0; idle[1] = Math.max(idle[1], idle[0]);   // running after somebody hidden or far away is no rest
            chasing[0] = still && !near ? chasing[0] + 1 : 0; chasing[1] = Math.max(chasing[1], chasing[0]); if (cast == 0 && doing != null) blows[0]++;
            if (cast != 0 && (casts.isEmpty() || casts.get(casts.size() - 1) != cast)) casts.add(cast);
        });
        helper.runAfterDelay(PyrotitanGameTests.SPAWN_SHIELD + 600, () -> {
            com.mojang.logging.LogUtils.getLogger().info("[draw] kakareko {} idle {} chasing {}", casts, idle[1], chasing[1]);
            helper.assertTrue(blows[0] > 20 && new java.util.HashSet<>(casts).size() >= 3, "Blows and a good many skills, got " + casts); helper.assertTrue(idle[1] <= Whim.PATIENCE + 20, "It never rests: it stood idle for " + idle[1] + " ticks"); boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 130, batch = "kakareko_laser_dodge")
    public static void whoRunsAsideOrHidesEscapesTheLaser(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 18)); var runner = pig(helper, new BlockPos(18, 2, 34)); boss.setTarget(runner); boss.begin(KakarekoEntity.LASER);
        for (int x = 44; x <= 52; x++) for (int y = 2; y <= 9; y++) helper.setBlock(new BlockPos(x, y, 38), Blocks.DIRT);
        var hider = pig(helper, new BlockPos(48, 2, 40)); var other = kakareko(helper, new BlockPos(48, 2, 26)); other.setTarget(hider); other.begin(KakarekoEntity.LASER);
        helper.onEachTick(() -> { if (boss.isChanneling() && runner.getX() < helper.absolutePos(new BlockPos(42, 2, 34)).getX()) runner.setPos(runner.getX() + 0.28, runner.getY(), runner.getZ()); });
        helper.runAtTickTime(104, () -> {
            helper.assertTrue(lost(runner) <= 300, "Running aside, most of it misses; lost " + lost(runner));
            helper.assertTrue(lost(hider) == 0, "Even a wall of earth stops it; lost " + lost(hider));
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 190, batch = "kakareko_clone_blows")
    public static void strikingTheTrueOneEndsNothing(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 32)); var level = helper.getLevel(); boss.clone(level);
        helper.runAtTickTime(4, () -> {
            var clone = level.getEntitiesOfClass(KakarekoEntity.class, boss.getBoundingBox().inflate(20), KakarekoEntity::isClone).get(0); clone.setNoAi(true);
            var victim = pig(helper, new BlockPos(2, 2, 2)); victim.setPos(clone.getX(), clone.getY(), clone.getZ() + 3); clone.setYRot(0); clone.setYBodyRot(0); clone.setYHeadRot(0); clone.setTarget(victim); clone.tickCount = 40;   // facing it
            helper.assertTrue(clone.doHurtTarget(victim), "A clone does strike");
            helper.runAfterDelay(30, () -> {   // the slam, the slowest of them, hangs in the air before it comes down
                helper.assertTrue(lost(victim) >= 75 && lost(victim) % 75 == 0, "Its blows take 75 each; lost " + lost(victim));
                boss.invulnerableTime = 0; boss.hurt(level.damageSources().mobAttack(victim), 5);
                helper.assertTrue(level.getEntitiesOfClass(KakarekoEntity.class, boss.getBoundingBox().inflate(40), copy -> copy.isClone() && !copy.isRemoved()).size() >= 4, "The copies fight on, whoever is struck");
                helper.assertTrue(!boss.isChanneling() && boss.animation() == null, "And it is not stunned, " + boss.animation()); victim.discard(); helper.succeed();
            });
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "kakareko_charge")
    public static void chargeHurtsWhoStandsAndNoWallStunsIt(GameTestHelper helper) {
        floor(helper);
        var boss = live(helper, new BlockPos(14, 2, 24)); var victim = pig(helper, new BlockPos(26, 2, 24)); boss.setTarget(victim);
        double[] first = {0}; int[] ran = {0}; boolean[] over = {false};
        helper.runAfterDelay(PyrotitanGameTests.SPAWN_SHIELD, () -> boss.begin(KakarekoEntity.CHARGE));
        int began = PyrotitanGameTests.SPAWN_SHIELD;
        helper.onEachTick(() -> {
            if ("investida".equals(boss.animation())) ran[0]++; if (helper.getTick() > PyrotitanGameTests.SPAWN_SHIELD + 60 && "raspar".equals(boss.animation())) over[0] = true;
            if (boss.galloping()) boss.tickCount = WallBreaking.INTERVAL * 20 - boss.getId() % WallBreaking.INTERVAL - 1;   // always on the tick heavyweights break walls: not this one, not now
        });
        helper.runAfterDelay(began + 12, () -> helper.assertTrue(lost(victim) == 0 && "raspar".equals(boss.animation()), "It scrapes the ground for 0.7 s first"));
        helper.runAfterDelay(began + 42, () -> { first[0] = lost(victim); helper.assertTrue(first[0] == 100, "Whoever is still in its way is run over once, for 100; lost " + first[0]); });
        helper.runAfterDelay(began + 44, () -> {   // the next one straight into a wall
            for (int z = 16; z <= 48; z++) for (int y = 2; y <= 9; y++) helper.setBlock(new BlockPos(48, y, z), Blocks.STONE);
            boss.teleportTo(helper.absoluteVec(new Vec3(40, 2, 36)).x, boss.getY(), helper.absoluteVec(new Vec3(40, 2, 36)).z); victim.setPos(helper.absoluteVec(new Vec3(52, 2, 36))); boss.begin(KakarekoEntity.CHARGE);
        });
        helper.runAfterDelay(began + 90, () -> {
            helper.assertTrue(over[0], "Into a wall, it just stops and scrapes the ground for the next one: " + boss.animation() + " at " + helper.relativeVec(boss.position()));
            helper.assertTrue(ran[0] > 10, "It did run"); boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 90, batch = "kakareko_hypnosis")
    public static void hypnosisTakesOnlyWhoLooks(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 20)); var looks = pig(helper, new BlockPos(30, 2, 34)); var turned = pig(helper, new BlockPos(35, 2, 34)); boss.setTarget(looks); boss.begin(KakarekoEntity.HYPNOSIS);
        helper.onEachTick(() -> { looks.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.eyeEmitter(1)); turned.setYRot(0); turned.setYHeadRot(0); turned.setXRot(0); });
        helper.runAtTickTime(26, () -> helper.assertTrue(lost(looks) == 0, "There is a second and a half to look away"));
        helper.runAtTickTime(35, () -> {
            helper.assertTrue(lost(looks) == 40 && KakarekoEntity.holds(looks) && looks.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0, "Whoever looks takes 40 and cannot move; lost " + lost(looks));
            helper.assertTrue(lost(turned) == 0 && !KakarekoEntity.holds(turned), "Whoever looks away does not");
        });
        helper.runAtTickTime(68, () -> { helper.assertTrue(!KakarekoEntity.holds(looks), "And it wears off in a second and a half"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "kakareko_fall")
    public static void theHoleDropsThemFromTheSky(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 20)); var victim = pig(helper, new BlockPos(32, 2, 34)); var beside = pig(helper, new BlockPos(36, 2, 34)); boss.setTarget(victim); boss.begin(KakarekoEntity.FALL);
        double ground = victim.getY(); double[] top = {0};
        helper.onEachTick(() -> top[0] = Math.max(top[0], victim.getY() - ground));
        helper.runAtTickTime(17, () -> helper.assertTrue(top[0] < 1, "The hole takes a second to open"));
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(top[0] > 8 && victim.getY() < ground + 1, "They come out of the sky and back to the ground, highest " + top[0]);
            helper.assertTrue(lost(victim) == 50, "And it takes 50, the fall itself nothing; lost " + lost(victim));
            helper.assertTrue(lost(beside) == 0, "Outside the circle nothing happens"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 170, batch = "kakareko_tar")
    public static void tarHoldsTheFeetButNotTheJump(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 20)); var victim = pig(helper, new BlockPos(32, 2, 34)); boss.setTarget(victim); boss.begin(KakarekoEntity.TAR);
        helper.runAtTickTime(30, () -> { helper.assertTrue(TarPoolEntity.holds(victim), "On the tar, their feet are stuck"); victim.setPos(victim.getX(), victim.getY() + 2, victim.getZ()); victim.setOnGround(false); });
        helper.runAtTickTime(32, () -> helper.assertTrue(!TarPoolEntity.holds(victim), "In the air they are free"));
        helper.runAtTickTime(60, () -> helper.assertTrue(TarPoolEntity.holds(victim) && lost(victim) == 0, "Back on it they are stuck again, and it does not hurt"));
        helper.runAtTickTime(150, () -> { helper.assertTrue(!TarPoolEntity.holds(victim) && helper.getLevel().getEntitiesOfClass(TarPoolEntity.class, victim.getBoundingBox().inflate(10)).isEmpty(), "It dries up after five seconds"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 190, batch = "kakareko_eyes")
    public static void sixEyesFireInTurnAndBurstAtOneBlow(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 18)); var victim = pig(helper, new BlockPos(32, 2, 34)); boss.setTarget(victim); boss.begin(KakarekoEntity.EYES); var level = helper.getLevel();
        helper.runAtTickTime(20, () -> {
            var eyes = level.getEntitiesOfClass(NightmareEyeEntity.class, victim.getBoundingBox().inflate(12)); helper.assertTrue(eyes.size() == 6, "Six eyes open, not " + eyes.size());
            var last = eyes.stream().max(java.util.Comparator.comparingInt(NightmareEyeEntity::fires)).orElseThrow();
            helper.assertTrue(last.hurt(level.damageSources().mobAttack(victim), 1) && last.isRemoved(), "One blow bursts one");
        });
        helper.runAtTickTime(70, () -> helper.assertTrue(lost(victim) == 60, "One at a time, a second apart: two shots by now; lost " + lost(victim)));
        helper.runAtTickTime(160, () -> { helper.assertTrue(lost(victim) == 150, "The five that are left take 30 each from whoever stands still; lost " + lost(victim)); helper.assertTrue(!boss.isChanneling(), "And it is over with the last of them"); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 110, batch = "kakareko_dagger")
    public static void theDaggerCutsOnTheWayOutAndBack(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 20)); var victim = pig(helper, new BlockPos(32, 2, 30)); boss.setTarget(victim); boss.begin(KakarekoEntity.DAGGER);
        helper.runAtTickTime(12, () -> helper.assertTrue(helper.getLevel().getEntitiesOfClass(CurvedDaggerEntity.class, boss.getBoundingBox().inflate(4)).size() == 1 && lost(victim) == 0, "It is in its hand first"));
        helper.runAtTickTime(34, () -> helper.assertTrue(lost(victim) == 60, "60 on the way out; lost " + lost(victim)));
        helper.runAtTickTime(95, () -> {
            helper.assertTrue(lost(victim) == 120, "And 60 on the way back; lost " + lost(victim));
            helper.assertTrue(!boss.isChanneling() && helper.getLevel().getEntitiesOfClass(CurvedDaggerEntity.class, boss.getBoundingBox().inflate(40)).isEmpty(), "Caught and put away"); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "kakareko_dark")
    public static void threeLungesInTheDark(GameTestHelper helper) {
        floor(helper);
        var boss = live(helper, new BlockPos(32, 2, 22)); var victim = pig(helper, new BlockPos(32, 2, 32)); boss.setTarget(victim); int began = PyrotitanGameTests.SPAWN_SHIELD; var places = new java.util.HashSet<Integer>();
        helper.runAfterDelay(began, () -> boss.begin(KakarekoEntity.DARK));
        helper.onEachTick(() -> { if (boss.cast() == KakarekoEntity.DARK && boss.phase() > 0) { places.add(boss.phase()); if ("bote".equals(boss.animation())) helper.assertTrue(!boss.isInvisible(), "Its eye can always be seen"); } });
        helper.runAfterDelay(began + 30, () -> helper.assertTrue(lost(victim) == 0, "It crouches before it leaps"));
        helper.runAfterDelay(began + 126, () -> {
            helper.assertTrue(places.size() == 3 && lost(victim) == 225, "Three lunges of 75 for whoever stands still; lost " + lost(victim));
            helper.assertTrue(boss.cast() != KakarekoEntity.DARK, "And the light comes back"); boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 260, batch = "kakareko_feign")
    public static void itFeignsDeathOnce(GameTestHelper helper) {
        floor(helper);
        var boss = live(helper, new BlockPos(32, 2, 22)); var victim = pig(helper, new BlockPos(32, 2, 34)); boss.setTarget(victim); int began = PyrotitanGameTests.SPAWN_SHIELD; float[] was = {0};
        helper.runAfterDelay(began, () -> boss.setHealth(370));
        helper.runAfterDelay(began + 70, () -> {
            helper.assertTrue(boss.cast() == KakarekoEntity.FEIGN && boss.isAlive(), "Below 40% it drops as if dead: " + boss.animation());
            was[0] = boss.getHealth(); boss.invulnerableTime = 0; boss.hurt(helper.getLevel().damageSources().generic(), 20);
            helper.assertTrue(was[0] - boss.getHealth() > 25, "Caught playing dead it takes twice as much, took " + (was[0] - boss.getHealth()));
        });
        helper.runAfterDelay(began + 135, () -> {
            helper.assertTrue(lost(victim) == 110, "Then it rises behind them and strikes for 110; lost " + lost(victim));
            helper.assertTrue(boss.cast() != KakarekoEntity.FEIGN, "And never again"); boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "kakareko_unbroken_nightmare")
    public static void noBlowBreaksTheNightmare(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 22)); var victim = pig(helper, new BlockPos(32, 2, 34)); boss.setTarget(victim); boss.begin(KakarekoEntity.NIGHTMARE);
        for (int t = 10; t < 36; t += 8) helper.runAtTickTime(t, () -> {
            boss.invulnerableTime = 0; boss.hurt(helper.getLevel().damageSources().mobAttack(victim), 5);
            helper.assertTrue(boss.cast() == KakarekoEntity.NIGHTMARE && "pesadelo".equals(boss.animation()), "Struck, it goes on dragging them in: " + boss.animation());
        });
        helper.runAtTickTime(40, helper::succeed);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "kakareko_fragments")
    public static void threeLightsAreTheWayOut(GameTestHelper helper) {
        floor(helper);
        var boss = kakareko(helper, new BlockPos(32, 2, 32)); var player = ElectroniteGameTests.player(helper, new BlockPos(32, 2, 34)); var level = helper.getLevel();
        DreamFragmentEntity.scatter(boss, level, helper.absolutePos(new BlockPos(32, 2, 32)), player.getUUID());
        for (int i = 0; i < 3; i++) helper.runAtTickTime(5 + i * 5, () -> { var lights = level.getEntitiesOfClass(DreamFragmentEntity.class, boss.getBoundingBox().inflate(24)); if (!lights.isEmpty()) player.setPos(lights.get(0).position()); });
        helper.runAtTickTime(25, () -> { helper.assertTrue(boss.fragments() == 3 && level.getEntitiesOfClass(DreamFragmentEntity.class, boss.getBoundingBox().inflate(24)).isEmpty(), "Each light counts once, found " + boss.fragments()); player.discard(); helper.succeed(); });
    }

    /** Dying in the nightmare: nothing falls, and the one who wakes up has it all, in its place. */
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "kakareko_kept")
    public static void whoDiesDreamingLosesNothing(GameTestHelper helper) {
        var player = ElectroniteGameTests.player(helper, new BlockPos(30, 2, 30)); var awake = ElectroniteGameTests.player(helper, new BlockPos(34, 2, 34));
        player.getInventory().setItem(5, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 7)); player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET)); player.giveExperienceLevels(12);
        NightmareRealm.remember(player); player.getInventory().clearContent();
        var drops = new net.neoforged.neoforge.event.entity.living.LivingDropsEvent(player, helper.getLevel().damageSources().generic(), new java.util.ArrayList<>(), true); NightmareRealm.keepsDrops(drops);
        NightmareRealm.wakesWithEverything(new net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone(awake, player, true));
        helper.assertTrue(drops.isCanceled() && awake.getInventory().getItem(5).getCount() == 7 && awake.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(net.minecraft.world.item.Items.IRON_HELMET) && awake.experienceLevel == 12, "Everything must come back with them");
        awake.getInventory().clearContent(); NightmareRealm.wakesWithEverything(new net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone(awake, player, true));
        helper.assertTrue(awake.getInventory().isEmpty(), "But only once"); player.discard(); awake.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "kakareko_fear")
    public static void fearGrowsWithWoundsAndFallsWithBlows(GameTestHelper helper) {
        var player = ElectroniteGameTests.player(helper, new BlockPos(30, 2, 30));
        NightmareFear.add(player, 100); helper.assertTrue(NightmareFear.of(player) == 100, "It goes up to a hundred"); NightmareFear.add(player, NightmareFear.FRIGHT); helper.assertTrue(NightmareFear.of(player) == 100, "And no further");
        NightmareFear.add(player, -NightmareFear.CALM); helper.assertTrue(NightmareFear.of(player) == 92, "Striking him calms them"); NightmareFear.add(player, -500); helper.assertTrue(NightmareFear.of(player) == 0, "Down to nothing");
        player.discard(); helper.succeed();
    }
}
