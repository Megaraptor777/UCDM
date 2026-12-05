package net.megonha.ucdm.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * The Crooked Bestiary: a scruffy book crafted from a book, an ink sac and a bone. It hints, vaguely and
 * metaphorically, at how each boss is called, with a crude ink doodle of each one (BossGuideScreen).
 */
public class BossGuideItem extends Item {
    public BossGuideItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) net.megonha.ucdm.client.BossGuideScreen.open();
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ucdm.boss_guide.tooltip").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
