package net.megonha.ucdm.tech;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/** The battery as an item: it keeps the charge it had when it was broken, shown as a bar and in the tooltip. */
public class BatteryItem extends BlockItem {
    public BatteryItem(Block block, Properties properties) { super(block, properties); }

    static int energy(ItemStack stack) { return stack.getOrDefault(TechContent.ENERGY.get(), 0); }

    @Override public boolean isBarVisible(ItemStack stack) { return energy(stack) > 0; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13F * energy(stack) / BatteryBlockEntity.CAPACITY); }
    @Override public int getBarColor(ItemStack stack) { return Mth.hsvToRgb(0.47F, 0.8F, 1); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tech.ucdm.energy", EnergyBuffer.format(energy(stack)), EnergyBuffer.format(BatteryBlockEntity.CAPACITY))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("block.ucdm.battery.tooltip").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
