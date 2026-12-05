package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class LushfiendGameTests {
    private static LushfiendEntity lushfiend(GameTestHelper helper, BlockPos pos) {
        var boss = helper.spawn(UCDM.LUSHFIEND.get(), pos); boss.setNoAi(true); return boss;
    }
    private static Pig pig(GameTestHelper helper, BlockPos pos, float health) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health); pig.setHealth(health);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1); return pig;
    }
    private static void floor(GameTestHelper helper) {
        for (int x = 4; x <= 60; x++) for (int z = 12; z <= 52; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
    }
    private static ServerPlayer player(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel(); var profile = new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "lushfiend-test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND); new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie); NetworkRegistry.configureMockConnection(connection);
        player.setGameMode(GameType.SURVIVAL); player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000); player.setHealth(2000);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(pos))); return player;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "lushfiend_attributes")
    public static void attributesImmunitiesAndFamily(GameTestHelper helper) {
        var boss = lushfiend(helper, new BlockPos(32, 2, 32));
        var mothok = helper.spawn(UCDM.MOTHOK.get(), new BlockPos(44, 2, 32)); mothok.setNoAi(true);
        helper.assertTrue(boss.getMaxHealth() == 2200 && boss.getHealth() == 2200 && boss.getArmorValue() == 24, "Lushfiend requires 2200 health and 24 armor");
        helper.assertTrue(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) == 240 && boss.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.3
                && boss.getAttributeValue(Attributes.FOLLOW_RANGE) == 512 && boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "Incorrect Lushfiend attributes");
        var sources = helper.getLevel().damageSources();
        helper.assertTrue(!boss.hurt(sources.fall(), 100) && !boss.hurt(sources.cactus(), 100) && !boss.addEffect(new MobEffectInstance(MobEffects.POISON, 100)),
                "Lushfiend must ignore falls, cacti and potions");
        helper.assertTrue(BossCategory.of(boss) == BossCategory.ELDERS && !BossTargeting.validVictim(boss, mothok), "Lushfiend is an Elder, like Mothok");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "lushfiend_summon")
    public static void tenAxolotlsInALushCaveSummonLushfiend(GameTestHelper helper) {
        floor(helper);
        var level = helper.getLevel();
        var holder = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(Biomes.LUSH_CAVES);
        net.minecraft.server.commands.FillBiomeCommand.fill(level, helper.absolutePos(new BlockPos(4, 0, 12)), helper.absolutePos(new BlockPos(60, 10, 52)), holder);
        var player = player(helper, new BlockPos(32, 2, 32));
        for (int i = 0; i < 9; i++) {
            var axolotl = helper.spawnWithNoFreeWill(EntityType.AXOLOTL, new BlockPos(30 + i % 3, 2, 24));
            axolotl.hurt(level.damageSources().playerAttack(player), 1000);
        }
        helper.assertTrue(player.getPersistentData().getInt(LushfiendCall.KILLS) == 9
                && level.getEntitiesOfClass(LushfiendEntity.class, helper.getBounds().inflate(20)).isEmpty(), "Nine kills must not be enough");
        helper.spawnWithNoFreeWill(EntityType.AXOLOTL, new BlockPos(34, 2, 24)).hurt(level.damageSources().playerAttack(player), 1000);
        var bosses = level.getEntitiesOfClass(LushfiendEntity.class, player.getBoundingBox().inflate(20));
        helper.assertTrue(bosses.size() == 1 && bosses.get(0).isChanneling() && bosses.get(0).getTarget() == player
                && player.getPersistentData().getInt(LushfiendCall.KILLS) == 0, "The tenth kill in a lush cave must make Lushfiend rise against the player");
        var boss = bosses.get(0);
        double buried = boss.getY();
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(!boss.isChanneling() && boss.getY() > buried + 2, "Lushfiend must finish emerging from the ground");
            player.discard(); boss.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "lushfiend_moss")
    public static void mossProliferatesAround(GameTestHelper helper) {
        floor(helper);
        for (int x = 22; x <= 42; x++) for (int z = 22; z <= 42; z++) helper.setBlock(new BlockPos(x, 2, z), (x + z) % 2 == 0 ? Blocks.STONE : Blocks.COBBLESTONE);
        var boss = lushfiend(helper, new BlockPos(32, 3, 32));
        // Fixed seed: the spread is random (plants only grow on moss that has already formed), so an unseeded run could
        // fall short of the thresholds by chance. Enough passes for the floor to be well covered either way.
        boss.getRandom().setSeed(0x1A5F1E4DL);
        for (int i = 0; i < 400; i++) boss.proliferateMoss(helper.getLevel());
        int moss = 0, mossy = 0, plants = 0;
        for (int x = 22; x <= 42; x++) for (int z = 22; z <= 42; z++) {
            var state = helper.getBlockState(new BlockPos(x, 2, z));
            if (state.is(Blocks.MOSS_BLOCK)) moss++; else if (state.is(Blocks.MOSSY_COBBLESTONE)) mossy++;
            if (!helper.getBlockState(new BlockPos(x, 3, z)).isAir()) plants++;
        }
        helper.assertTrue(moss > 20 && mossy > 20 && plants > 5, "Moss and plants must spread around Lushfiend: " + moss + "/" + mossy + "/" + plants);
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "lushfiend_hands")
    public static void handsGrabAndCrush(GameTestHelper helper) {
        floor(helper);
        var boss = lushfiend(helper, new BlockPos(16, 2, 32)); var victim = pig(helper, new BlockPos(30, 2, 32), 2000);
        boss.setTarget(victim); boss.begin(LushfiendEntity.HANDS, 220);
        helper.runAtTickTime(20, () -> helper.assertTrue(!helper.getLevel().getEntitiesOfClass(LushHandEntity.class, helper.getBounds().inflate(10)).isEmpty(), "Hands must burst out of the ground"));
        helper.runAtTickTime(85, () -> {
            float lost = 2000 - victim.getHealth();
            helper.assertTrue(lost >= 250 + 20 * 5, "The fist must hit for 250 and crush for 20 while holding, lost " + lost);
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "lushfiend_break")
    public static void handsSmashWallsOutOfTheWay(GameTestHelper helper) {
        floor(helper);
        var boss = lushfiend(helper, new BlockPos(16, 2, 32)); var victim = pig(helper, new BlockPos(30, 2, 32), 100);
        for (int z = 29; z <= 35; z++) for (int y = 2; y <= 5; y++) helper.setBlock(new BlockPos(20, y, z), Blocks.STONE_BRICKS);
        boss.spawnHand(helper.getLevel(), Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(18, 2, 32))), victim, LushHandEntity.BREAK, new Vec3(1, 0, 0));
        helper.runAtTickTime(25, () -> {
            for (int y = 2; y <= 5; y++) helper.assertBlockNotPresent(Blocks.STONE_BRICKS, new BlockPos(20, y, 32));
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 100, batch = "lushfiend_vines")
    public static void vinesWhipSqueezeAndPoison(GameTestHelper helper) {
        floor(helper);
        var boss = lushfiend(helper, new BlockPos(24, 2, 32)); var victim = pig(helper, new BlockPos(32, 2, 32), 2000);
        boss.setTarget(victim); boss.begin(LushfiendEntity.VINES, 180);
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(2000 - victim.getHealth() >= 240 && victim.hasEffect(MobEffects.POISON), "Vines must hit for 120 each and poison, lost " + (2000 - victim.getHealth()));
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 120, batch = "lushfiend_rocks")
    public static void rocksAreLiftedThrownAndShatter(GameTestHelper helper) {
        floor(helper);
        var boss = lushfiend(helper, new BlockPos(12, 2, 32)); var victim = pig(helper, new BlockPos(32, 2, 32), 2000);
        boss.setTarget(victim); boss.begin(LushfiendEntity.ROCKS, 240);
        helper.runAtTickTime(20, () -> {
            var held = helper.getLevel().getEntitiesOfClass(LushRockEntity.class, helper.getBounds().inflate(10));
            helper.assertTrue(!held.isEmpty() && held.size() <= 3 && held.stream().allMatch(rock -> rock.isHeld() && rock.getY() > boss.getY() + 3), "One to three boulders must be held overhead");
        });
        helper.runAtTickTime(110, () -> {
            helper.assertTrue(2000 - victim.getHealth() >= 300, "A boulder must deal 300 on impact, lost " + (2000 - victim.getHealth()));
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(LushRockEntity.class, helper.getBounds().inflate(10)).isEmpty(), "Every boulder must shatter");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "lushfiend_burrow")
    public static void burrowsAndEmergesNextToTheTarget(GameTestHelper helper) {
        floor(helper);
        var boss = lushfiend(helper, new BlockPos(8, 2, 32)); var victim = pig(helper, new BlockPos(48, 2, 32), 100);
        boss.setTarget(victim); boss.begin(LushfiendEntity.BURROW, 200);
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(boss.distanceTo(victim) < 9 && !boss.noPhysics && !boss.isChanneling(), "Lushfiend must come out of the ground beside the target");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 80, batch = "lushfiend_swing")
    public static void vineSwingReachesHighGround(GameTestHelper helper) {
        floor(helper);
        for (int x = 36; x <= 46; x++) for (int z = 27; z <= 37; z++) helper.setBlock(new BlockPos(x, 10, z), Blocks.STONE);
        var boss = lushfiend(helper, new BlockPos(20, 2, 32)); var victim = pig(helper, new BlockPos(41, 11, 32), 100);
        boss.setTarget(victim); boss.begin(LushfiendEntity.SWING, 100);
        helper.runAtTickTime(50, () -> {
            helper.assertTrue(boss.getY() >= helper.absolutePos(new BlockPos(0, 11, 0)).getY() - 0.1 && boss.distanceTo(victim) < 8, "The vine swing must land Lushfiend on the high ground");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "lushfiend_call")
    public static void callOfNatureTurnsWeakerCreaturesOnTheTarget(GameTestHelper helper) {
        floor(helper);
        var boss = lushfiend(helper, new BlockPos(16, 2, 32)); var victim = pig(helper, new BlockPos(40, 2, 32), 1000);
        var wolf = helper.spawn(EntityType.WOLF, new BlockPos(24, 2, 40));
        boss.setTarget(victim); boss.begin(LushfiendEntity.CALL, 900);
        helper.runAtTickTime(30, () -> {
            helper.assertTrue(LushfiendCall.controlled(wolf) && wolf.getTarget() == victim, "Weaker creatures must be turned against Lushfiend's target");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "lushfiend_drop")
    public static void lushfiendDropsItsFlower(GameTestHelper helper) {
        var boss = lushfiend(helper, new BlockPos(32, 2, 32));
        boss.kill();
        helper.runAtTickTime(3, () -> {
            int flowers = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(8), drop -> drop.getItem().is(UCDM.LUSHFIEND_FLOWER.get()))
                    .stream().mapToInt(drop -> drop.getItem().getCount()).sum();
            helper.assertTrue(flowers == 1 && !(UCDM.LUSHFIEND_FLOWER.get() instanceof net.minecraft.world.item.BlockItem), "Lushfiend must drop its flower, which cannot be placed");
            helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "lushfiend_plants")
    public static void solidPlantsNeverGrowInsideLushfiend(GameTestHelper helper) {
        floor(helper);
        for (int x = 22; x <= 42; x++) for (int z = 22; z <= 42; z++) helper.setBlock(new BlockPos(x, 2, z), Blocks.MOSS_BLOCK);
        var boss = lushfiend(helper, new BlockPos(32, 3, 32));
        boss.getRandom().setSeed(0x5EEDL);
        for (int i = 0; i < 600; i++) boss.proliferateMoss(helper.getLevel());
        var level = helper.getLevel(); var box = boss.getBoundingBox().inflate(1);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ)))
            if (pos.getY() >= boss.getBlockY()) helper.assertTrue(level.getBlockState(pos).getCollisionShape(level, pos).isEmpty(),
                    "No solid plant may sprout inside or next to Lushfiend (" + level.getBlockState(pos) + ")");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 60, batch = "lushfiend_burrow_save")
    public static void savedMidBurrowItReloadsOnSafeGround(GameTestHelper helper) {
        floor(helper);
        for (int x = 4; x <= 60; x++) for (int z = 12; z <= 52; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        var boss = lushfiend(helper, new BlockPos(16, 2, 32));
        var pig = pig(helper, new BlockPos(44, 2, 32), 20);
        boss.getPersistentData().putUUID("UcdmRevealedAggressor", pig.getUUID()); boss.setTarget(pig);
        boss.begin(LushfiendEntity.BURROW, 200);
        helper.runAtTickTime(20, () -> {
            var tag = new net.minecraft.nbt.CompoundTag(); boss.saveWithoutId(tag);
            var copy = UCDM.LUSHFIEND.get().create(helper.getLevel()); copy.load(tag);
            helper.assertTrue(!copy.isNoGravity() && BossMovement.safe(helper.getLevel(), copy, copy.position()),
                    "Saved in the middle of a burrow, Lushfiend must reload standing on safe ground (at " + copy.position() + ")");
            boss.discard(); helper.succeed();
        });
    }
}
