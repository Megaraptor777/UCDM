package net.megonha.ucdm.tech;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Energy and item cables: they join up on their own, carry energy and items, batteries do not push into each other, and the wrench sets which arms pull. */
@GameTestHolder(UCDM.MODID)
@PrefixGameTestTemplate(false)
public class CableGameTests {
    /** Lays cables from {@code from} to {@code to} along x, then lets each one look at its neighbours, as placing by hand does. */
    private static void lay(GameTestHelper helper, CableBlock cable, int from, int to, int y, int z) {
        for (int x = from; x <= to; x++) helper.setBlock(new BlockPos(x, y, z), cable);
        for (int x = from; x <= to; x++) {
            BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
            helper.getLevel().setBlock(pos, cable.connect(helper.getLevel().getBlockState(pos), helper.getLevel(), pos), 3);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "cables_energy")
    public static void energyCableFeedsMachinesButNotOtherBatteries(GameTestHelper helper) {
        BlockPos battery = new BlockPos(1, 2, 2), crusher = new BlockPos(5, 2, 2), other = new BlockPos(1, 2, 6), spare = new BlockPos(5, 2, 6);
        helper.setBlock(battery, TechContent.BATTERY.get()); helper.setBlock(crusher, TechContent.CRUSHER.get());
        helper.setBlock(other, TechContent.BATTERY.get()); helper.setBlock(spare, TechContent.BATTERY.get());
        lay(helper, TechContent.ENERGY_CABLE.get(), 2, 4, 2, 2);
        lay(helper, TechContent.ENERGY_CABLE.get(), 2, 4, 2, 6);
        helper.assertBlockProperty(new BlockPos(2, 2, 2), CableBlock.SIDES.get(Direction.WEST), CableBlock.Side.CONNECTED);
        helper.assertBlockProperty(new BlockPos(4, 2, 2), CableBlock.SIDES.get(Direction.EAST), CableBlock.Side.CONNECTED);
        helper.assertBlockProperty(new BlockPos(3, 2, 2), CableBlock.SIDES.get(Direction.UP), CableBlock.Side.NONE);
        ((BatteryBlockEntity) helper.getBlockEntity(battery)).energy().set(BatteryBlockEntity.CAPACITY);
        ((BatteryBlockEntity) helper.getBlockEntity(other)).energy().set(BatteryBlockEntity.CAPACITY);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(((CrusherBlockEntity) helper.getBlockEntity(crusher)).energy().getEnergyStored() > 0, "The crusher got energy through the cable");
            helper.assertTrue(((BatteryBlockEntity) helper.getBlockEntity(spare)).energy().getEnergyStored() == 0, "A battery does not feed another one through a cable");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "cables_pull_energy")
    public static void energyCablePullsFromABatteryIntoAnother(GameTestHelper helper) {
        BlockPos full = new BlockPos(1, 2, 2), empty = new BlockPos(5, 2, 2);
        helper.setBlock(full, TechContent.BATTERY.get()); helper.setBlock(empty, TechContent.BATTERY.get());
        lay(helper, TechContent.ENERGY_CABLE.get(), 2, 4, 2, 2);
        ((BatteryBlockEntity) helper.getBlockEntity(full)).energy().set(BatteryBlockEntity.CAPACITY);
        BlockPos first = helper.absolutePos(new BlockPos(2, 2, 2));
        helper.getLevel().setBlock(first, helper.getLevel().getBlockState(first).setValue(CableBlock.SIDES.get(Direction.WEST), CableBlock.Side.EXTRACT), 3);
        helper.runAfterDelay(10, () -> {
            int moved = ((BatteryBlockEntity) helper.getBlockEntity(empty)).energy().getEnergyStored();
            helper.assertTrue(moved > 0, "The pulling arm carried the battery's charge to the other battery");
            helper.assertTrue(moved + ((BatteryBlockEntity) helper.getBlockEntity(full)).energy().getEnergyStored() == BatteryBlockEntity.CAPACITY, "No energy was lost or made");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "cables_wrench")
    public static void wrenchOnlySetsArmsJoinedToABlock(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 2, 2), Blocks.CHEST);
        lay(helper, TechContent.ITEM_CABLE.get(), 2, 3, 2, 2);
        BlockPos cable = helper.absolutePos(new BlockPos(2, 2, 2));
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(TechContent.WRENCH.get()));
        java.util.function.BiFunction<Direction, Double, net.minecraft.world.InteractionResult> use = (side, depth) -> {
            var hit = net.minecraft.world.phys.Vec3.atCenterOf(cable).relative(side, depth);
            return new ItemStack(TechContent.WRENCH.get()).useOn(new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(hit, Direction.UP, cable, false)));
        };
        var west = CableBlock.SIDES.get(Direction.WEST);
        use.apply(Direction.WEST, 0.4);
        helper.assertBlockProperty(new BlockPos(2, 2, 2), west, CableBlock.Side.EXTRACT);
        use.apply(Direction.WEST, 0.4);
        helper.assertBlockProperty(new BlockPos(2, 2, 2), west, CableBlock.Side.CONNECTED);
        helper.assertTrue(!use.apply(Direction.EAST, 0.4).consumesAction(), "The arm joined to another cable cannot be set");
        helper.assertTrue(!use.apply(Direction.NORTH, 0.4).consumesAction(), "A side joined to nothing cannot be set");
        helper.assertBlockProperty(new BlockPos(2, 2, 2), CableBlock.SIDES.get(Direction.EAST), CableBlock.Side.CONNECTED);
        helper.assertBlockProperty(new BlockPos(2, 2, 2), CableBlock.SIDES.get(Direction.NORTH), CableBlock.Side.NONE);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "cables_items")
    public static void itemCablePullsFromOneChestIntoAnother(GameTestHelper helper) {
        BlockPos from = new BlockPos(1, 2, 2), to = new BlockPos(5, 2, 2);
        helper.setBlock(from, Blocks.CHEST); helper.setBlock(to, Blocks.CHEST);
        ((ChestBlockEntity) helper.getBlockEntity(from)).setItem(0, new ItemStack(Items.RAW_IRON, 20));
        lay(helper, TechContent.ITEM_CABLE.get(), 2, 4, 2, 2);
        // Nothing moves until a face is set to pull.
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(((ChestBlockEntity) helper.getBlockEntity(to)).isEmpty(), "Cables only deliver until told to pull");
            BlockPos first = helper.absolutePos(new BlockPos(2, 2, 2));
            helper.getLevel().setBlock(first, helper.getLevel().getBlockState(first).setValue(CableBlock.SIDES.get(Direction.WEST), CableBlock.Side.EXTRACT), 3);
        });
        helper.runAfterDelay(21, () -> helper.succeedWhen(() -> {
            ChestBlockEntity target = (ChestBlockEntity) helper.getBlockEntity(to);
            helper.assertTrue(target.countItem(Items.RAW_IRON) == 20, "All the raw iron went through, got " + target.countItem(Items.RAW_IRON));
        }));
    }
}
