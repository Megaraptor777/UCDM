package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.ritual.DryoskelCall;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Dryoskel's Poisoned Sapling (ritual/DryoskelCall, 0.36.0). */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class DryoskelRitualGameTests {
    private static final String PENDING = "UcdmDryoskelChallengeUntil";
    private static final BlockPos SAPLING = new BlockPos(32, 3, 32);

    /** Stone floor, the 3x3 altar (moss with a ring of leaves on one side) with a sapling, some jungle around it and, if asked, jungle biome. */
    private static BlockPos altar(GameTestHelper helper, boolean jungle) {
        for (int x = 20; x <= 44; x++) for (int z = 20; z <= 44; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            helper.setBlock(SAPLING.offset(dx, -1, dz), dz == 1 && dx != 0 ? Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true)
                    : Blocks.MOSS_BLOCK.defaultBlockState());
        helper.setBlock(SAPLING, Blocks.OAK_SAPLING);
        // A little jungle within 6 blocks: grass with a flower, and a small tree; one more flower farther out.
        helper.setBlock(new BlockPos(28, 2, 32), Blocks.GRASS_BLOCK); helper.setBlock(new BlockPos(28, 3, 32), Blocks.POPPY);
        for (int y = 2; y <= 4; y++) helper.setBlock(new BlockPos(36, y, 32), Blocks.JUNGLE_LOG);
        helper.setBlock(new BlockPos(36, 5, 32), Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        helper.setBlock(new BlockPos(41, 2, 32), Blocks.GRASS_BLOCK); helper.setBlock(new BlockPos(41, 3, 32), Blocks.POPPY);
        if (jungle) {
            BlockPos a = helper.absolutePos(new BlockPos(20, 0, 20)), b = helper.absolutePos(new BlockPos(44, 12, 44));
            var server = helper.getLevel().getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput().withLevel(helper.getLevel()),
                    String.format("fillbiome %d %d %d %d %d %d minecraft:sparse_jungle", Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                            Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ())));
        }
        return helper.absolutePos(SAPLING);
    }
    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = GroveAltarGameTests.player(helper);
        BlockPos at = helper.absolutePos(SAPLING.offset(0, 0, -9));
        player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return player;
    }
    private static void throwPoison(GameTestHelper helper, ServerPlayer player, BlockPos sapling) {
        ThrownPotion potion = new ThrownPotion(helper.getLevel(), player);
        potion.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.POISON));
        potion.setPos(sapling.getX() + 0.5, sapling.getY() + 2.5, sapling.getZ() + 0.5);
        potion.setDeltaMovement(0, -0.6, 0);
        helper.getLevel().addFreshEntity(potion);
    }

    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "dryoskel_ritual")
    public static void poisonedSaplingAsksThenDrainsTheJungleAndDryoskelRises(GameTestHelper helper) {
        var level = helper.getLevel(); long time = level.getDayTime();
        level.setDayTime(18000);
        BlockPos sapling = altar(helper, true);
        ServerPlayer player = player(helper);
        throwPoison(helper, player, sapling);
        helper.runAtTickTime(30, () -> helper.assertFalse(player.getPersistentData().contains(PENDING), "The poison takes a few seconds to soak in"));
        helper.runAtTickTime(DryoskelCall.SOAK_TICKS + 20, () -> {
            helper.assertTrue(player.getPersistentData().contains(PENDING), "A poison potion thrown on the sapling at night in a jungle asks the thrower");
            helper.assertFalse(DryoskelCall.answer(player, false), "No must not call Dryoskel");
            helper.assertTrue(DryoskelCall.altar(level, sapling), "No leaves the sapling and its altar alone");
            DryoskelCall.openChallenge(player, sapling);
            helper.assertTrue(DryoskelCall.answer(player, true), "Yes must call Dryoskel");
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        });
        int drained = DryoskelCall.SOAK_TICKS + 20 + DryoskelCall.DRAIN_TICKS + 5;
        helper.runAtTickTime(drained, () -> {
            helper.assertBlockNotPresent(Blocks.POPPY, new BlockPos(28, 3, 32));
            helper.assertBlockPresent(Blocks.DIRT, new BlockPos(28, 2, 32));
            for (int y = 2; y <= 5; y++) helper.assertBlockPresent(Blocks.AIR, new BlockPos(36, y, 32));
            helper.assertBlockPresent(Blocks.DIRT, SAPLING.below());
            helper.assertBlockPresent(Blocks.AIR, SAPLING.offset(1, -1, 1));
            helper.assertBlockPresent(Blocks.AIR, SAPLING);
            helper.assertBlockPresent(Blocks.POPPY, new BlockPos(41, 3, 32));   // 9 blocks away: out of reach
            var bosses = level.getEntitiesOfClass(DryoskelEntity.class, player.getBoundingBox().inflate(64));
            helper.assertTrue(bosses.size() == 1 && bosses.getFirst().isEmerging() && !bosses.getFirst().isPickable() && Math.abs(bosses.getFirst().getY() - sapling.getY()) < 1.2
                    && Math.abs(bosses.getFirst().getX() - sapling.getX() - 0.5) < 0.01, "Dryoskel rises out of the soil where the sapling stood");
        });
        helper.runAtTickTime(drained + DryoskelEntity.EMERGE_TICKS + 5, () -> {
            var boss = level.getEntitiesOfClass(DryoskelEntity.class, player.getBoundingBox().inflate(64)).getFirst();
            helper.assertTrue(!boss.isEmerging() && boss.getY() >= sapling.getY() - 0.01 && !boss.noPhysics, "Dryoskel must finish climbing out");
            boss.discard(); player.discard(); level.setDayTime(time); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "dryoskel_ritual_wrong")
    public static void onlyAtNightAndOnlyInTheJungle(GameTestHelper helper) {
        var level = helper.getLevel(); long time = level.getDayTime();
        BlockPos sapling = altar(helper, true);
        ServerPlayer player = player(helper);
        level.setDayTime(6000);
        helper.assertFalse(DryoskelCall.soak(level, sapling, player), "By day the sapling does not drink");
        level.setDayTime(18000);
        helper.setBlock(SAPLING.offset(1, -1, 0), Blocks.STONE);
        helper.assertFalse(DryoskelCall.altar(level, sapling), "A broken 3x3 is no altar");
        helper.setBlock(SAPLING.offset(1, -1, 0), Blocks.MOSS_BLOCK);
        helper.assertTrue(DryoskelCall.altar(level, sapling), "Moss and leaves mixed make an altar");
        level.setDayTime(time);
        player.discard(); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "dryoskel_ritual_outside")
    public static void outsideTheJungleNothingDrinks(GameTestHelper helper) {
        var level = helper.getLevel(); long time = level.getDayTime();
        BlockPos sapling = altar(helper, false);
        ServerPlayer player = player(helper);
        level.setDayTime(18000);
        helper.assertFalse(DryoskelCall.soak(level, sapling, player), "Outside a jungle the sapling does not drink");
        level.setDayTime(time);
        player.discard(); helper.succeed();
    }
}
