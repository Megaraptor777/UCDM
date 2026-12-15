package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.MoltenGold;
import net.megonha.ucdm.ritual.GoldRitual;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Golden Forge (ritual/GoldRitual, 0.34.0), the only way to call Penasyd, and the boss trophies. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class GoldRitualGameTests {
    private static final String PENDING = "UcdmGoldChallengeUntil";

    /** Sand floor, the 3x3 gold altar on it (middle at 32,2,32) and, if asked, the whole arena turned into desert. */
    private static BlockPos forge(GameTestHelper helper, boolean desert) {
        for (int x = 20; x <= 44; x++) for (int z = 20; z <= 44; z++) { helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE); helper.setBlock(new BlockPos(x, 1, z), Blocks.SAND); }
        for (int x = 31; x <= 33; x++) for (int z = 31; z <= 33; z++) helper.setBlock(new BlockPos(x, 2, z), Blocks.GOLD_BLOCK);
        if (desert) {
            BlockPos a = helper.absolutePos(new BlockPos(20, 0, 20)), b = helper.absolutePos(new BlockPos(44, 12, 44));   // fillbiome takes at most 32768 blocks
            var server = helper.getLevel().getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput().withLevel(helper.getLevel()),
                    String.format("fillbiome %d %d %d %d %d %d minecraft:desert", Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                            Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ())));
        }
        return helper.absolutePos(new BlockPos(32, 2, 32));
    }
    private static ServerPlayer lighter(GameTestHelper helper, BlockPos center) {
        ServerPlayer player = GroveAltarGameTests.player(helper);
        player.setPos(center.getX() + 4.5, center.getY() + 1, center.getZ() + 0.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
        GoldRitual.ignite(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, center,
                new BlockHitResult(center.getCenter().add(0, 0.5, 0), Direction.UP, center, false)));
        return player;
    }

    @GameTest(template = "leap_arena", timeoutTicks = 200, batch = "gold_forge_ritual")
    public static void burningGoldAltarAsksThenMeltsIntoAPoolAndPenasydRises(GameTestHelper helper) {
        BlockPos center = forge(helper, true);
        ServerPlayer player = lighter(helper, center);
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(helper.getLevel().getBlockState(center.above()).is(Blocks.FIRE), "The middle gold block must keep burning");
            helper.assertFalse(player.getPersistentData().contains(PENDING), "The question must wait for 5 seconds of fire");
        });
        helper.runAtTickTime(110, () -> {
            helper.assertTrue(player.getPersistentData().contains(PENDING), "After 5 seconds the one who lit it must be asked");
            // No: the fire goes out and the gold stays.
            helper.assertFalse(GoldRitual.answer(player, false), "No must not summon");
            helper.assertTrue(GoldRitual.altar(helper.getLevel(), center) && !helper.getLevel().getBlockState(center.above()).is(Blocks.FIRE), "No must keep the gold and put the fire out");
            helper.assertFalse(GoldRitual.answer(player, true), "An answer with no question pending must fail");
            // Yes: the gold melts into a pool wider than the altar and Penasyd rises out of its middle.
            GoldRitual.openChallenge(player, center);
            helper.assertTrue(GoldRitual.answer(player, true), "Yes must summon Penasyd");
            var level = helper.getLevel();
            helper.assertTrue(level.getBlockState(center).is(MoltenGold.BLOCK.get()) && level.getBlockState(center).getValue(MoltenGold.LAYERS) == 8, "The gold must melt in place");
            helper.assertTrue(level.getBlockState(center.offset(4, 0, 0)).is(MoltenGold.BLOCK.get()), "The pool must reach well past the 3x3 altar");
            helper.assertFalse(level.getBlockState(center.offset(6, 0, 0)).is(MoltenGold.BLOCK.get()), "The pool must stay round and bounded");
            int gold = 0;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1))) if (level.getBlockState(pos).is(Blocks.GOLD_BLOCK)) gold++;
            helper.assertTrue(gold == 0, "All the gold must melt");
            var bosses = level.getEntitiesOfClass(PenasydEntity.class, player.getBoundingBox().inflate(64));
            helper.assertTrue(bosses.size() == 1 && Math.abs(bosses.getFirst().getX() - center.getX() - 0.5) < 0.01 && bosses.getFirst().getY() < center.getY(),
                    "Penasyd must rise from below the middle of the pool");
            GoldRitual.openChallenge(player, center);
            helper.assertFalse(GoldRitual.answer(player, true), "A melted altar cannot be used again");
        });
        helper.runAtTickTime(160, () -> {
            var boss = helper.getLevel().getEntitiesOfClass(PenasydEntity.class, player.getBoundingBox().inflate(64)).getFirst();
            helper.assertTrue(boss.getY() >= center.getY() - 0.01 && !boss.noPhysics, "Penasyd must finish emerging");
            helper.assertTrue(boss.fireImmune() && !boss.isOnFire() && boss.getHealth() >= boss.getMaxHealth(), "Penasyd must stand in the molten gold unharmed");
            boss.discard(); player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 150, batch = "gold_forge_not_desert")
    public static void outsideTheDesertTheFlameDoesNotCatch(GameTestHelper helper) {
        BlockPos center = forge(helper, false);
        ServerPlayer player = lighter(helper, center);
        helper.runAtTickTime(120, () -> {
            helper.assertFalse(player.getPersistentData().contains(PENDING), "Outside a desert the altar must not ask anything");
            player.discard(); helper.succeed();
        });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 400, batch = "gold_forge_cooling")
    public static void moltenGoldCoolsAwayLayerByLayer(GameTestHelper helper) {
        for (int x = 4; x <= 8; x++) helper.setBlock(new BlockPos(x, 1, 4), Blocks.SAND);
        helper.setBlock(new BlockPos(4, 2, 4), MoltenGold.layers(1));
        helper.setBlock(new BlockPos(8, 2, 4), MoltenGold.layers(3));
        helper.runAtTickTime(125, () -> helper.assertBlockNotPresent(MoltenGold.BLOCK.get(), new BlockPos(4, 2, 4)));
        helper.runAtTickTime(130, () -> helper.assertTrue(helper.getBlockState(new BlockPos(8, 2, 4)).is(MoltenGold.BLOCK.get())
                && helper.getBlockState(new BlockPos(8, 2, 4)).getValue(MoltenGold.LAYERS) < 3, "Deeper molten gold must cool a layer at a time"));
        helper.runAtTickTime(370, () -> { helper.assertBlockNotPresent(MoltenGold.BLOCK.get(), new BlockPos(8, 2, 4)); helper.succeed(); });
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "boss_trophy_drops")
    public static void eachBossDropsOneCorrespondingTrophy(GameTestHelper helper) {
        var bosses = java.util.List.of(UCDM.SAURON.get(), UCDM.GAIA.get(), UCDM.ZASWORDER.get(), UCDM.PENASYD.get(), UCDM.MONOCHROMATIC.get());
        var items = java.util.List.of(UCDM.SAURON_EYE.get(), UCDM.GAIA_GEM.get(), UCDM.RUST_GEM.get(), UCDM.PENASYD_TOTEM.get(), UCDM.CHROMATIC_SPIKE.get());
        for (int i = 0; i < bosses.size(); i++) {
            var boss = helper.spawn(bosses.get(i), new BlockPos(8 + i * 10, 2, 32)); boss.setNoAi(true);
            boss.hurt(helper.getLevel().damageSources().genericKill(), 1000000);
            var drops = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, boss.getBoundingBox().inflate(3));
            final var expected = items.get(i);
            int count = drops.stream().filter(drop -> drop.getItem().is(expected)).mapToInt(drop -> drop.getItem().getCount()).sum();
            helper.assertTrue(count == 1, "Each boss must drop exactly one matching trophy: " + expected);
        }
        helper.succeed();
    }
}
