package net.megonha.ucdm.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A banana shake with a spine of a Bananosaurus's sail in it: for a minute its drinker heals as that beast does, unless on fire. */
public class BananaShakeItem extends OrangeJuiceItem {
    public static final int VIGOR_TICKS = 1200;
    public BananaShakeItem(Properties properties) { super(properties); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) { tooltip.add(Component.translatable("item.ucdm.banana_shake.desc").withStyle(ChatFormatting.BLUE)); }
}
