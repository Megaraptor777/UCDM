package net.megonha.ucdm.tech;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A processor for the UCDM computer (one of the five {@link ProcessorTier}s). Clicking the computer with it installs
 * it. With Other Side installed, every processor also fits that mod's computer: {@link #create} then builds the
 * compatible subclass instead (the same item, also implementing Other Side's processor interface), so nothing here
 * depends on Other Side being present.
 */
public class ProcessorItem extends Item {
    private final ProcessorTier tier;
    private final ChatFormatting nameColor;

    public ProcessorItem(ProcessorTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        this.nameColor = switch (tier) {
            case BASIC -> ChatFormatting.WHITE; case ADVANCED -> ChatFormatting.AQUA; case ELITE -> ChatFormatting.GOLD;
            case NEXUS -> ChatFormatting.LIGHT_PURPLE; case ELECTRONITE -> ChatFormatting.RED;
        };
    }
    /** The processor item for this tier. */
    public static ProcessorItem create(ProcessorTier tier, Properties properties) { return new ProcessorItem(tier, properties); }
    public ProcessorTier tier() { return tier; }

    @Override public Component getName(ItemStack stack) {
        // The colour sits on the child, so the tooltip's rarity style cannot replace it.
        return Component.empty().append(super.getName(stack).copy().withStyle(nameColor));
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tech.ucdm.processor.tier", tier.level).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tech.ucdm.processor.apps." + tier.id).withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("tech.ucdm.processor.stats", String.format(java.util.Locale.ROOT, "%.1f", tier.bootTicks / 20F), tier.upkeep).withStyle(ChatFormatting.DARK_GRAY));
        if (tier.assistant()) tooltip.add(Component.translatable("tech.ucdm.processor.assistant").withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltip.add(Component.translatable("tech.ucdm.processor.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
