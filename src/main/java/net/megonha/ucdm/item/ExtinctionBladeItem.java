package net.megonha.ucdm.item;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

public class ExtinctionBladeItem extends SwordItem {
    public ExtinctionBladeItem() {
        super(Tiers.NETHERITE, new Properties().fireResistant().setNoRepair()
                .component(DataComponents.UNBREAKABLE, new Unbreakable(true))
                .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 45, -2.6F).withModifierAdded(
                        Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(
                                ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "extinction_reach"), 5,
                                AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)));
    }
    @Override public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return !source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypeTags.IS_EXPLOSION);
    }
    @Override public net.minecraft.network.chat.Component getName(ItemStack stack) {
        return net.minecraft.network.chat.Component.empty().append(super.getName(stack).copy().withStyle(net.minecraft.ChatFormatting.RED));
    }
    /** Set once the blade has received its base enchantments; after that they are never handed out again. */
    static final String BLESSED = "UcdmExtinctionBlessed";
    public static boolean blessed(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(BLESSED);
    }
    /**
     * Grants Fire Aspect I and Knockback V the first time a blade exists (crafted, from the creative tab or given by a
     * command). Only once: a blade stripped at a grindstone keeps the mark and stays stripped, so it cannot be
     * disenchanted over and over for free experience.
     */
    public static void ensureEnchantments(ItemStack stack, HolderLookup.Provider registries) {
        if (blessed(stack)) return;
        net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(BLESSED, true));
        var enchantments = registries.lookupOrThrow(Registries.ENCHANTMENT);
        var fire = enchantments.getOrThrow(Enchantments.FIRE_ASPECT);
        var knockback = enchantments.getOrThrow(Enchantments.KNOCKBACK);
        if (stack.getEnchantments().getLevel(fire) >= 1 && stack.getEnchantments().getLevel(knockback) >= 5) return;
        EnchantmentHelper.updateEnchantments(stack, mutable -> {
            mutable.upgrade(fire, 1); mutable.upgrade(knockback, 5);
        });
    }
    public static ItemStack enchantedStack(HolderLookup.Provider registries) {
        ItemStack stack = new ItemStack(UCDM.EXTINCTION_BLADE.get()); ensureEnchantments(stack, registries); return stack;
    }
    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!level.isClientSide) ensureEnchantments(stack, level.registryAccess());
    }
    @Override public void onCraftedPostProcess(ItemStack stack, Level level) {
        ensureEnchantments(stack, level.registryAccess());
    }
}
