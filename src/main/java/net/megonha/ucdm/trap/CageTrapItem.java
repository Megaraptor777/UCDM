package net.megonha.ucdm.trap;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/** A cage in the hand: it says how big a creature it holds or, with one inside, which one and how well it is. */
public class CageTrapItem extends BlockItem {
    public CageTrapItem(Block block, Properties properties) { super(block, properties); }
    public CageTraps.Tier tier() { return ((CageTrapBlock) getBlock()).tier; }
    public static boolean occupied(ItemStack stack) { return stack.has(CageTraps.CAGED.get()); }

    @Override public Component getName(ItemStack stack) {
        var caged = stack.get(CageTraps.CAGED.get()); return caged == null ? super.getName(stack) : Component.translatable("item.ucdm.cage_trap.with", super.getName(stack), species(caged.copyTag()));
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var caged = stack.get(CageTraps.CAGED.get());
        if (caged == null) {
            lines.add(Component.translatable("item.ucdm.cage_trap.holds." + tier().id).withStyle(ChatFormatting.GRAY)); lines.add(Component.translatable("item.ucdm.cage_trap.hint").withStyle(ChatFormatting.DARK_GRAY)); return;
        }
        CompoundTag tag = caged.copyTag();
        if (tag.contains("CustomName", 8) && context.registries() != null) { try { var name = Component.Serializer.fromJson(tag.getString("CustomName"), context.registries()); if (name != null) lines.add(name.copy().withStyle(ChatFormatting.ITALIC)); } catch (RuntimeException ignored) { } }
        lines.add(Component.translatable("item.ucdm.cage_trap.health", String.format(java.util.Locale.ROOT, "%.0f", Math.ceil(tag.getFloat("Health")))).withStyle(ChatFormatting.RED));
        lines.add(Component.translatable("item.ucdm.cage_trap.release").withStyle(ChatFormatting.DARK_GRAY));
    }
    static Component species(CompoundTag tag) { return EntityType.by(tag).map(EntityType::getDescription).orElse(Component.literal(tag.getString("id"))); }
}
