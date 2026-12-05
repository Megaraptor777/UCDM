package net.megonha.ucdm.item;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Unbreakable;

public class SauronArmorItem extends ArmorItem {
    public SauronArmorItem(Holder<ArmorMaterial> material, Type type) {
        super(material, type, new Properties().stacksTo(1).fireResistant()
                .component(DataComponents.UNBREAKABLE, new Unbreakable(true)));
    }
    @Override public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return !source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypeTags.IS_EXPLOSION);
    }
    /** The chestplate and boots explain their bonus in yellow under the name. */
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
        if (getType() == Type.CHESTPLATE || getType() == Type.BOOTS)
            tooltip.add(net.minecraft.network.chat.Component.translatable(getDescriptionId() + ".bonus").withStyle(net.minecraft.ChatFormatting.YELLOW));
    }
    @Override public net.minecraft.network.chat.Component getName(ItemStack stack) {
        return net.minecraft.network.chat.Component.empty().append(super.getName(stack).copy().withStyle(net.minecraft.ChatFormatting.RED));
    }
}
