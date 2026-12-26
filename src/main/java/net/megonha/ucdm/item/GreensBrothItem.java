package net.megonha.ucdm.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;

/** A bowl of broth made of a Snakarrot's greens: drunk even on a full stomach, it cures poison and wards it off for two minutes. */
public class GreensBrothItem extends Item {
    public static final int WARD_TICKS = 2400;
    public GreensBrothItem(Properties properties) { super(properties); }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) { tooltip.add(Component.translatable("item.ucdm.greens_broth.desc").withStyle(ChatFormatting.BLUE)); }
}
