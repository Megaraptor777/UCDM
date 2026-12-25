package net.megonha.ucdm.item;

import java.util.EnumMap;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Bogaras Flippers: boots of Bogaras membrane, as tough as iron ones. They swim 60% faster and insulate their wearer from electric coils. */
public class FlippersItem extends ArmorItem {
    public static final double SWIM = 0.6;
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "bogaras_flippers");
    public static final DeferredItem<Item> MEMBRANE = UCDM.ITEMS.registerSimpleItem("bogaras_membrane");
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> MATERIAL = UCDM.ARMOR_MATERIALS.register("bogaras_flippers", () -> {
        var defense = new EnumMap<Type, Integer>(Type.class);
        for (Type type : Type.values()) defense.put(type, 2);
        return new ArmorMaterial(defense, 12, SoundEvents.ARMOR_EQUIP_TURTLE, () -> Ingredient.of(MEMBRANE.get()), List.of(new ArmorMaterial.Layer(ID)), 0, 0);
    });
    public static final DeferredItem<FlippersItem> FLIPPERS = UCDM.ITEMS.register("bogaras_flippers", () -> new FlippersItem(MATERIAL));
    /** Loads the class, so that its items are registered. */
    public static void init() { }

    private FlippersItem(Holder<ArmorMaterial> material) { super(material, Type.BOOTS, new Properties().durability(Type.BOOTS.getDurability(18))); }
    public static boolean worn(LivingEntity wearer) { return wearer.getItemBySlot(EquipmentSlot.FEET).is(FLIPPERS.get()); }
    @Override public ItemAttributeModifiers getDefaultAttributeModifiers() {
        return super.getDefaultAttributeModifiers().withModifierAdded(NeoForgeMod.SWIM_SPEED, new AttributeModifier(ID, SWIM, AttributeModifier.Operation.ADD_MULTIPLIED_BASE), EquipmentSlotGroup.FEET);
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".bonus").withStyle(ChatFormatting.AQUA));
    }
}
