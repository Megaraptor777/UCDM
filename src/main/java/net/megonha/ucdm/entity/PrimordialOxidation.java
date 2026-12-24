package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.ritual.RustRitual;
import net.megonha.ucdm.tech.TechContent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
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
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Zasworder's Primordial Oxidation. What he hits, and what hits him, rusts one piece and one stage at a time: only at the third
 * is it lost. Titanium and platinum do not rust, nor does anything treated with a Rust Gem ({@link net.megonha.ucdm.material.RustproofRecipe}).
 */
public final class PrimordialOxidation {
    public static final TagKey<Item> METALS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "oxidizable_metals"));
    /** Hits a piece takes until it is nothing but rust. */
    public static final int STAGES = 3;
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private PrimordialOxidation() { }

    public static boolean metallic(ItemStack stack) {
        if (stack.isEmpty() || stack.has(TechContent.RUSTPROOF)) return false;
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

    /** What is left of a metal once it has rusted through. */
    public static ItemStack convert(ItemStack original) {
        if (!net.megonha.ucdm.Config.ZASWORDER.passive("oxidation")) return original;
        if (!metallic(original)) return original;
        return original.getItem() instanceof SwordItem ? RustRitual.rustedSword(original) : new ItemStack(UCDM.RUST.get(), original.getCount());
    }
    public static int stage(ItemStack stack) { return stack.getOrDefault(TechContent.OXIDATION, 0); }

    /** One stage of rust on the piece {@code victim} has in {@code slot}. */
    private static void corrode(LivingEntity victim, EquipmentSlot slot) {
        ItemStack stack = victim.getItemBySlot(slot);
        if (!net.megonha.ucdm.Config.ZASWORDER.passive("oxidation") || !metallic(stack)) return;
        int stage = stage(stack) + 1;
        Component name = stack.getHoverName();
        if (stage >= STAGES) victim.setItemSlot(slot, convert(stack)); else stack.set(TechContent.OXIDATION, stage);
        victim.level().playSound(null, victim.blockPosition(), stage >= STAGES ? SoundEvents.ITEM_BREAK : SoundEvents.COPPER_HIT, victim.getSoundSource(), 1, stage >= STAGES ? 0.6F : 0.5F + stage * 0.15F);
        if (victim instanceof ServerPlayer player && player.connection != null)
            player.displayClientMessage((stage >= STAGES ? Component.translatable("message.ucdm.rusted_away", name) : Component.translatable("message.ucdm.rusting", name, stage, STAGES)).withStyle(ChatFormatting.GOLD), true);
    }

    /** The weapon that hit him rusts one stage. */
    public static void weapon(LivingEntity attacker) { corrode(attacker, EquipmentSlot.MAINHAND); }
    /** One of the victim's metal pieces, whichever it is, rusts one stage. */
    public static void armor(LivingEntity victim) {
        List<EquipmentSlot> worn = new ArrayList<>();
        for (EquipmentSlot slot : ARMOR) if (metallic(victim.getItemBySlot(slot))) worn.add(slot);
        if (!worn.isEmpty()) corrode(victim, worn.get(victim.getRandom().nextInt(worn.size())));
    }
    /** How many pieces of metal it wears or holds: what Corrosive Magnetism pulls by. */
    public static int pieces(LivingEntity victim) {
        int pieces = 0;
        for (EquipmentSlot slot : ARMOR) if (metallic(victim.getItemBySlot(slot))) pieces++;
        if (metallic(victim.getMainHandItem())) pieces++;
        if (metallic(victim.getOffhandItem())) pieces++;
        return pieces;
    }

    public static void touchingItems(ZasworderEntity boss) {
        for (ItemEntity item : boss.level().getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(0.1))) {
            ItemStack original = item.getItem();
            ItemStack rusted = convert(original);
            if (rusted != original) item.setItem(rusted);
        }
    }

    public static void tooltip(ItemTooltipEvent event) {
        int stage = stage(event.getItemStack());
        if (event.getItemStack().is(UCDM.RUST_GEM.get())) event.getToolTip().add(Component.translatable("tooltip.ucdm.rust_gem").withStyle(ChatFormatting.GRAY));
        if (event.getItemStack().has(TechContent.RUSTPROOF)) event.getToolTip().add(Component.translatable("tooltip.ucdm.rustproof").withStyle(ChatFormatting.AQUA));
        else if (stage > 0) event.getToolTip().add(Component.translatable("tooltip.ucdm.rusting", stage, STAGES).withStyle(ChatFormatting.GOLD));
    }
}
