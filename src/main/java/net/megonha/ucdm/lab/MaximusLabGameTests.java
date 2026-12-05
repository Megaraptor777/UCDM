package net.megonha.ucdm.lab;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.CaveLocator;
import net.megonha.ucdm.entity.MadeInSauronEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Sauron Update: the Laboratório Maximus, its frozen Made In Sauron, and the two ways to wake it; the egg is gone. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class MaximusLabGameTests {
    private static final BlockPos FLOOR = new BlockPos(32, 1, 32);
    private static List<MadeInSauronEntity> saurons(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(MadeInSauronEntity.class, new AABB(helper.absolutePos(FLOOR)).inflate(40));
    }
    private static void cleanUp(GameTestHelper helper) { saurons(helper).forEach(MadeInSauronEntity::discard); }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "maximus_lab_layout")
    public static void labHasFourRoomsAndTheFrozenSauron(GameTestHelper helper) {
        var lab = MaximusLabFeature.generate(helper.getLevel(), helper.absolutePos(FLOOR));
        helper.assertBlockPresent(Blocks.BRICKS, FLOOR.offset(MaximusLabFeature.WEST, 2, 4));                   // brick walls
        helper.assertBlockPresent(Blocks.STONE_BRICKS, FLOOR.offset(MaximusLabFeature.WEST, 1, 4));            // on a stone-brick base
        var bars = helper.getBlockState(FLOOR.offset(-15, 2, MaximusLabFeature.HALF_Z));                          // barred windows, joined to the wall
        helper.assertTrue(bars.is(Blocks.IRON_BARS) && bars.getValue(net.minecraft.world.level.block.IronBarsBlock.EAST) && bars.getValue(net.minecraft.world.level.block.IronBarsBlock.WEST),
                "The window bars connect to the wall on both sides");
        for (int[] corner : new int[][]{{MaximusLabFeature.WEST, MaximusLabFeature.HALF_Z}, {MaximusLabFeature.EAST, MaximusLabFeature.HALF_Z}, {MaximusLabFeature.CHAMBER, MaximusLabFeature.HALF_Z}})
            for (int dy = 1; dy <= MaximusLabFeature.CHAMBER_ROOF; dy++)
                helper.assertTrue(!helper.getBlockState(FLOOR.offset(corner[0], dy, corner[1])).is(Blocks.IRON_BARS), "No window in a corner");
        helper.assertBlockPresent(Blocks.AIR, FLOOR.offset(MaximusLabFeature.WEST, 1, 0));                     // the entrance
        var lamp = helper.getBlockState(FLOOR.offset(-14, MaximusLabFeature.ROOF, 0));
        helper.assertTrue(lamp.is(Blocks.REDSTONE_LAMP) && lamp.getValue(RedstoneLampBlock.LIT), "Lit redstone lamps in the ceiling");
        helper.assertBlockPresent(Blocks.REDSTONE_BLOCK, FLOOR.offset(-14, MaximusLabFeature.ROOF + 1, 0));    // which stay lit
        int chests = 0;
        for (int[] at : MaximusLabFeature.CHESTS)
            if (helper.getBlockEntity(FLOOR.offset(at[0], 1, at[1])) instanceof ChestBlockEntity box && MaximusLabFeature.LOOT.equals(box.getLootTable())) chests++;
        helper.assertTrue(chests == 4, "A loot chest in each of the four rooms, got " + chests);
        helper.assertBlockPresent(MaximusLab.COMPUTER.get(), FLOOR.offset(6, 1, 6));                           // the computer on the big table
        helper.assertBlockPresent(Blocks.SMOOTH_STONE_SLAB, FLOOR.offset(7, 1, 5));
        helper.assertBlockPresent(MaximusLab.CRYO_GLASS.get(), FLOOR.offset(MaximusLabFeature.CAGE_MIN_X, 5, 0));   // the frozen cage
        helper.assertBlockPresent(Blocks.PACKED_ICE, FLOOR.offset(12, 0, 0));
        helper.assertBlockPresent(Blocks.BARREL, FLOOR.offset(5, 1, -11));                                     // boxes lying around
        var sauron = saurons(helper);
        helper.assertTrue(sauron.size() == 1 && sauron.get(0).isFrozen(), "One Made In Sauron, frozen in the cage");
        helper.assertTrue(sauron.get(0).blockPosition().equals(lab.cage()), "Standing in the middle of the cage");
        helper.assertTrue(!sauron.get(0).hurt(helper.getLevel().damageSources().generic(), 500) && sauron.get(0).getHealth() == sauron.get(0).getMaxHealth(), "Nothing harms it while it sleeps");
        helper.assertTrue(!BuiltInRegistries.BLOCK.containsKey(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "made_in_sauron_egg")), "The old egg is gone");
        cleanUp(helper); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "maximus_lab_computer")
    public static void oneClickOnTheComputerWakesIt(GameTestHelper helper) {
        MaximusLabFeature.generate(helper.getLevel(), helper.absolutePos(FLOOR));
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("ucdm_maximus".getBytes()), "ucdm_maximus"));
        player.setGameMode(GameType.SURVIVAL);
        BlockPos computer = helper.absolutePos(FLOOR.offset(6, 1, 6));
        player.moveTo(computer.getX() - 1.5, computer.getY(), computer.getZ() + 0.5);
        helper.assertTrue(MaximusLab.release(helper.getLevel(), computer, player), "The computer opens the chamber");
        var sauron = saurons(helper).get(0);
        helper.assertTrue(!sauron.isFrozen() && sauron.getTarget() == player, "It wakes up, and turns on whoever woke it");
        helper.assertBlockNotPresent(MaximusLab.CRYO_GLASS.get(), FLOOR.offset(MaximusLabFeature.CAGE_MIN_X, 5, 0));
        helper.assertBlockNotPresent(MaximusLab.CRYO_GLASS.get(), FLOOR.offset(12, MaximusLabFeature.CAGE_ROOF, 0));
        helper.assertTrue(!MaximusLab.release(helper.getLevel(), computer, player), "Afterwards the chamber is empty");
        cleanUp(helper); helper.succeed();
    }

    @GameTest(template = "leap_arena", timeoutTicks = 20, batch = "maximus_lab_glass")
    public static void breakingTheCageWakesIt(GameTestHelper helper) {
        MaximusLabFeature.generate(helper.getLevel(), helper.absolutePos(FLOOR));
        helper.getLevel().destroyBlock(helper.absolutePos(FLOOR.offset(MaximusLabFeature.CAGE_MAX_X, 3, 1)), false);
        var sauron = saurons(helper).get(0);
        helper.assertTrue(!sauron.isFrozen(), "A broken pane sets it free");
        helper.assertBlockNotPresent(MaximusLab.CRYO_GLASS.get(), FLOOR.offset(MaximusLabFeature.CAGE_MIN_X, 5, 0));   // and the whole cage shatters
        cleanUp(helper); helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "maximus_locate")
    public static void labsAreFoundAndFarApart(GameTestHelper helper) {
        List<BlockPos> labs = CaveLocator.maximusLabs(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), 6);
        helper.assertTrue(!labs.isEmpty(), "The locate command must find Laboratórios Maximus on flat land");
        for (int i = 0; i < labs.size(); i++) for (int j = i + 1; j < labs.size(); j++) {
            double dx = labs.get(i).getX() - labs.get(j).getX(), dz = labs.get(i).getZ() - labs.get(j).getZ();
            helper.assertTrue(Math.max(Math.abs(dx), Math.abs(dz)) >= MaximusLabFeature.SEPARATION * 16, "Labs must be at least 480 blocks apart");
        }
        helper.succeed();
    }
}
