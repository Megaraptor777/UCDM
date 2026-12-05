package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.ritual.RustRitual;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;

public final class PrimordialOxidation {
    public static final TagKey<Item> METALS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "oxidizable_metals"));
    private PrimordialOxidation() { }

    public static boolean metallic(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getItem() instanceof net.megonha.ucdm.item.SauronArmorItem
                || stack.getItem() instanceof net.megonha.ucdm.item.ExtinctionBladeItem) return false;
        if (stack.is(METALS)) return true;
        if (stack.getItem() instanceof TieredItem item)
            return item.getTier() == Tiers.IRON || item.getTier() == Tiers.GOLD || item.getTier() == Tiers.NETHERITE
                    || item.getTier().getRepairIngredient().test(new ItemStack(Items.COPPER_INGOT));
        if (stack.getItem() instanceof ArmorItem item)
            return item.getMaterial().equals(ArmorMaterials.IRON) || item.getMaterial().equals(ArmorMaterials.GOLD) || item.getMaterial().equals(ArmorMaterials.NETHERITE)
                    || item.getMaterial().value().repairIngredient().get().test(new ItemStack(Items.COPPER_INGOT));
        return false;
    }

    public static ItemStack convert(ItemStack original) {
        if (!net.megonha.ucdm.Config.ZASWORDER.passive("oxidation")) return original;
        if (!metallic(original)) return original;
        return original.getItem() instanceof SwordItem ? RustRitual.rustedSword(original) : new ItemStack(UCDM.RUST.get(), original.getCount());
    }

    public static void weapon(LivingEntity attacker) {
        ItemStack original = attacker.getMainHandItem();
        ItemStack rusted = convert(original);
        if (rusted != original) attacker.setItemSlot(EquipmentSlot.MAINHAND, rusted);
    }

    public static void armor(LivingEntity victim) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack original = victim.getItemBySlot(slot);
            ItemStack rusted = convert(original);
            if (rusted != original) victim.setItemSlot(slot, rusted);
        }
    }

    public static void touchingItems(ZasworderEntity boss) {
        for (ItemEntity item : boss.level().getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(0.1))) {
            ItemStack original = item.getItem();
            ItemStack rusted = convert(original);
            if (rusted != original) item.setItem(rusted);
        }
    }
}
