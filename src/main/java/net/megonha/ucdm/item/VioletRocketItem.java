package net.megonha.ucdm.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A firework rocket with a Megahorn's gland in it: it drives whoever glides on an elytra for twice as long as the best of the others. */
public class VioletRocketItem extends FireworkRocketItem {
    /** The best ordinary rocket has a flight of 3 and burns for ten ticks times one more than that. */
    public static final byte FLIGHT = 7;
    public VioletRocketItem(Properties properties) { super(properties); }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) { tooltip.add(Component.translatable("item.ucdm.violet_rocket.desc").withStyle(ChatFormatting.LIGHT_PURPLE)); }
}
