package net.megonha.ucdm.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Koko Seko fertilizer: used on a crop (or on the farmland under it) it ripens every crop in the 3x3 area around it
 * at once; other plants that take bone meal get one dose each.
 */
public class FertilizerItem extends Item {
    public FertilizerItem(Properties properties) { super(properties); }

    @Override public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        if (!(level.getBlockState(clicked).getBlock() instanceof BonemealableBlock)) clicked = clicked.above();
        boolean grew = false;
        for (BlockPos pos : BlockPos.betweenClosed(clicked.offset(-1, 0, -1), clicked.offset(1, 0, 1))) grew |= fertilize(level, pos.immutable());
        if (!grew) return InteractionResult.PASS;
        if (!level.isClientSide && context.getPlayer() != null && !context.getPlayer().getAbilities().instabuild) context.getItemInHand().shrink(1);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Ripens a crop fully, or gives any other bone-mealable plant one dose. */
    public static boolean fertilize(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof CropBlock crop) {
            if (crop.isMaxAge(state)) return false;
            if (!level.isClientSide) { level.setBlock(pos, crop.getStateForAge(crop.getMaxAge()), 2); level.levelEvent(1505, pos, 15); }
            return true;
        }
        if (state.getBlock() instanceof BonemealableBlock plant && plant.isValidBonemealTarget(level, pos, state)) {
            if (level instanceof ServerLevel server) {
                if (plant.isBonemealSuccess(server, server.random, pos, state)) plant.performBonemeal(server, server.random, pos, state);
                level.levelEvent(1505, pos, 15);
            }
            return true;
        }
        return false;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ucdm.fertilizer.tooltip").withStyle(ChatFormatting.GREEN));
    }
}
