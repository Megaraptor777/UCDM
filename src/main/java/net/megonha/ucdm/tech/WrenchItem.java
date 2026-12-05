package net.megonha.ucdm.tech;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The wrench: used on an arm of a cable that touches a machine or container, it switches that arm between delivering
 * into the block and pulling out of it. Arms joined to nothing, or to another cable, cannot be set.
 */
public class WrenchItem extends Item {
    public WrenchItem(Properties properties) { super(properties); }

    @Override public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CableBlock cable)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        Direction side = CableBlock.aimed(pos, context.getClickLocation(), context.getClickedFace());
        CableBlock.Side next = cable.toggle(level, pos, state, side);
        String what = cable.kind() == CableBlock.Kind.ENERGY ? "energy" : "items";
        if (context.getPlayer() != null) context.getPlayer().displayClientMessage(next == null
                ? Component.translatable("tech.ucdm.wrench.unconnected").withStyle(ChatFormatting.RED)
                : Component.translatable("tech.ucdm.wrench." + (next == CableBlock.Side.EXTRACT ? "extract." : "deliver.") + what), true);
        level.playSound(null, pos, next == null ? SoundEvents.DISPENSER_FAIL : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F,
                next == CableBlock.Side.EXTRACT ? 1.4F : 1.1F);
        return next == null ? InteractionResult.FAIL : InteractionResult.CONSUME;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ucdm.wrench.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
