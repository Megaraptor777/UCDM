package net.megonha.ucdm.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class BossTrophyItem extends Item {
    private final ChatFormatting nameColor;
    public BossTrophyItem(Properties properties) { this(properties, ChatFormatting.RED); }
    public BossTrophyItem(Properties properties, ChatFormatting nameColor) { super(properties); this.nameColor = nameColor; }

    @Override public Component getName(ItemStack stack) {
        // Keep the explicit red on the child so the tooltip's outer rarity style cannot replace it.
        return Component.empty().append(super.getName(stack).copy().withStyle(nameColor));
    }
}
