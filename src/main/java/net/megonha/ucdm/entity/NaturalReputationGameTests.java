package net.megonha.ucdm.entity;

import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class NaturalReputationGameTests {
    static ServerPlayer player(GameTestHelper helper) {
        var level = helper.getLevel();
        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), "nature-test");
        var cookie = net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false);
        var player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        player.setGameMode(GameType.SURVIVAL); player.setNoGravity(true);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(2000); player.setHealth(2000);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(32, 2, 32))));
        return player;
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "nature_reputation_bounds")
    public static void reputationStartsAtOneHundredClampsAndPersists(GameTestHelper helper) {
        var player = player(helper);
        helper.assertTrue(NaturalReputation.get(player) == 100, "Natural reputation must start at 100");
        NaturalReputation.change(player, 200);
        helper.assertTrue(NaturalReputation.get(player) == 100, "Reputation must cap at 100");
        NaturalReputation.change(player, -200);
        helper.assertTrue(NaturalReputation.get(player) == 0, "Reputation cannot go negative");
        var restored = new net.minecraft.nbt.CompoundTag(); player.saveWithoutId(restored);
        player.load(restored);
        helper.assertTrue(NaturalReputation.get(player) == 0, "Reputation must survive entity save/load");
        NaturalReputation.change(player, 5); player.setGameMode(GameType.CREATIVE); NaturalReputation.change(player, -4);
        helper.assertTrue(NaturalReputation.get(player) == 5, "Creative actions must not change reputation");
        player.discard(); helper.succeed();
    }
    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "nature_reputation_actions")
    public static void harvestingCuttingBreedingAndAnimalKillsChangeReputation(GameTestHelper helper) {
        var player = player(helper); var level = helper.getLevel(); NaturalReputation.change(player, -60);
        helper.assertTrue(NaturalReputation.plantingPoints(Blocks.OAK_SAPLING.defaultBlockState()) == 5
                && NaturalReputation.plantingPoints(Blocks.POPPY.defaultBlockState()) == 2
                && NaturalReputation.plantingPoints(Blocks.WHEAT.defaultBlockState()) == 2, "Planting points are incorrect");
        var mature = Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, 7);
        helper.assertTrue(NaturalReputation.breakingPoints(Blocks.WHEAT.defaultBlockState()) == 0, "Immature crops must not reward harvesting");
        BlockPos crop = helper.absolutePos(new BlockPos(36, 2, 32)); level.setBlockAndUpdate(crop.below(), Blocks.FARMLAND.defaultBlockState());
        level.setBlockAndUpdate(crop, mature);
        NaturalReputation.broken(new BlockEvent.BreakEvent(level, crop, mature, player)); level.destroyBlock(crop, false);
        BlockPos log = helper.absolutePos(new BlockPos(38, 2, 32)); level.setBlockAndUpdate(log, Blocks.OAK_LOG.defaultBlockState());
        NaturalReputation.broken(new BlockEvent.BreakEvent(level, log, level.getBlockState(log), player)); level.destroyBlock(log, false);
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(40, 2, 32));
        cow.hurt(level.damageSources().playerAttack(player), 100);
        var a = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(42, 2, 32));
        var b = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(44, 2, 32));
        a.setInLove(player);
        NaturalReputation.bred(new net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent(a, b, EntityType.COW.create(level)));
        helper.runAtTickTime(3, () -> {
            helper.assertTrue(NaturalReputation.get(player) == 43, "Harvest +3, log -2, animal kill -4 and breeding +6 must total 43, got " + NaturalReputation.get(player));
            player.discard(); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 40, batch = "nature_reputation_fire")
    public static void playerStartedFirePenalizesConsumedVegetationOnce(GameTestHelper helper) {
        var player = player(helper); var level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(36, 1, 32)); level.setBlockAndUpdate(base, Blocks.NETHERRACK.defaultBlockState());
        BlockPos log = base.above().east(); level.setBlockAndUpdate(log, Blocks.OAK_LOG.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
        NaturalReputation.ignite(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, base,
                new BlockHitResult(Vec3.atCenterOf(base), Direction.UP, base, false)));
        level.setBlockAndUpdate(base.above(), Blocks.FIRE.defaultBlockState());
        helper.runAtTickTime(12, () -> level.setBlockAndUpdate(log, Blocks.AIR.defaultBlockState()));
        helper.runAtTickTime(32, () -> {
            helper.assertTrue(NaturalReputation.get(player) == 99, "Burning a vegetation block must subtract one point exactly once, got " + NaturalReputation.get(player));
            level.removeBlock(base.above(), false); player.discard(); helper.succeed();
        });
    }
    @GameTest(template = "leap_arena", timeoutTicks = 160, batch = "nature_reputation_judgment")
    public static void zeroSummonsGaiaAbovePlayerAndDescendsWithoutDuplicates(GameTestHelper helper) {
        var player = player(helper); NaturalReputation.change(player, -100);
        helper.assertTrue(NaturalReputation.summon(player), "Zero reputation must summon Gaia");
        var bosses = helper.getLevel().getEntitiesOfClass(MaterNaturaGaiaEntity.class, player.getBoundingBox().inflate(100));
        helper.assertTrue(bosses.size() == 1, "Judgment must spawn exactly one Gaia");
        var gaia = bosses.getFirst(); double initialY = gaia.getY();
        helper.assertTrue(initialY >= player.getY() + 40 && gaia.getTarget() == player && BossTargeting.isRevealed(gaia, player), "Gaia must appear in the sky and identify the guilty player");
        NaturalReputation.change(player, 5); NaturalReputation.change(player, -5);
        helper.assertTrue(!NaturalReputation.summon(player), "An active judgment must not duplicate Gaia");
        helper.runAtTickTime(80, () -> {
            helper.assertTrue(gaia.getY() < initialY - 20 && gaia.getTarget() == player, "Gaia must visibly descend toward the guilty player");
            gaia.discard(); player.discard(); helper.succeed();
        });
    }
    @GameTest(template = "empty", batch = "nature_spawn_eggs")
    public static void spawnEggsAndZasworderHeadHeight(GameTestHelper helper) {
        var boss = helper.spawn(UCDM.ZASWORDER.get(), new BlockPos(2, 2, 2)); boss.setNoAi(true);
        helper.assertTrue(Math.abs(boss.getBbHeight() - 5.375) < 0.001 && Math.abs(boss.getBbWidth() - 3.6) < 0.001,
                "Zasworder hitbox must reach the model head without changing width");
        helper.assertTrue(UCDM.ZASWORDER_EGG.get().getType(ItemStack.EMPTY) == UCDM.ZASWORDER.get()
                && UCDM.SAURON_SPAWN_EGG.get().getType(ItemStack.EMPTY) == UCDM.SAURON.get(), "New eggs must spawn their respective bosses");
        helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "nature_daily_reset")
    public static void midnightAndSleepTimeJumpRestoreOneHundred(GameTestHelper helper) {
        var level = helper.getLevel(); long previousTime = level.getDayTime();
        var rule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT);
        boolean previousRule = rule.get();
        level.setDayTime(23999); rule.set(true, level.getServer());
        var player = player(helper); NaturalReputation.change(player, -10);
        helper.assertTrue(NaturalReputation.get(player) == 90, "Reputation must not reset repeatedly within the same day");
        helper.runAtTickTime(3, () -> {
            try {
                helper.assertTrue(level.getDayTime() >= 24000 && NaturalReputation.get(player) == 100, "Natural midnight must restore 100");
                NaturalReputation.change(player, -100);
                helper.assertTrue(NaturalReputation.get(player) == 0, "Losses must still reach zero during a day");
                // Sleeping advances the same Overworld day clock directly to the next dawn.
                level.setDayTime(48000);
                helper.assertTrue(NaturalReputation.get(player) == 100 && !player.getPersistentData()
                        .getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG).getBoolean("UcdmNatureJudgmentPending"),
                        "Skipping the night must restore 100 and cancel pending judgment");
                helper.succeed();
            } finally { player.discard(); rule.set(previousRule, level.getServer()); level.setDayTime(previousTime); }
        });
    }
}
