package net.megonha.ucdm.material;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What the crusher makes, worked out from the common {@code c:} tags so that any mod's ores work too:
 * <ul>
 * <li>a raw ore ({@code c:raw_materials/X}) gives <b>two</b> of its dust ({@code c:dusts/X});</li>
 * <li>an ore block ({@code c:ores/X}) gives <b>one</b>;</li>
 * <li>coal and charcoal (and coal ore) give carbon dust.</li>
 * </ul>
 * When several mods make the same dust, the UCDM one wins, then the vanilla one, then the first by name.
 */
public final class Crushing {
    /** A raw ore gives 2; an ore block 3 if its material is a metal (ingot-like), 2 if it is a gem, redstone, coal... */
    public static final int RAW_DUSTS = 2, METAL_ORE_DUSTS = 3, GEM_ORE_DUSTS = 2;
    public record Recipe(Item input, ItemStack output) { }

    private Crushing() { }

    /** The dust {@code stack} crushes into, or empty if the crusher cannot use it. */
    public static ItemStack result(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) return new ItemStack(Materials.CARBON_DUST.get());
        Holder<Item> holder = stack.getItemHolder();
        for (TagKey<Item> tag : holder.tags().toList()) {
            if (!tag.location().getNamespace().equals("c")) continue;
            String path = tag.location().getPath();
            boolean raw = path.startsWith("raw_materials/");
            if (!raw && !path.startsWith("ores/")) continue;
            String material = path.substring(path.indexOf('/') + 1);
            int count = raw ? RAW_DUSTS : metal(material) ? METAL_ORE_DUSTS : GEM_ORE_DUSTS;
            Optional<Item> dust = dust(material);
            if (dust.isPresent()) return new ItemStack(dust.get(), count);
        }
        return ItemStack.EMPTY;
    }
    public static boolean crushable(ItemStack stack) { return !result(stack).isEmpty(); }

    /** Ingot-like: the material has ingots or raw ore (from any mod), or is netherite scrap, the metal of ancient debris. */
    public static boolean metal(String material) {
        return material.equals("netherite_scrap") || filled("ingots/" + material) || filled("raw_materials/" + material);
    }
    private static boolean filled(String path) {
        return BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path)))
                .map(set -> set.size() > 0).orElse(false);
    }

    /** The preferred item of {@code c:dusts/<material>}; coal's dust is carbon dust. */
    public static Optional<Item> dust(String material) {
        if (material.equals("coal")) return Optional.of(Materials.CARBON_DUST.get());
        TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "dusts/" + material));
        return BuiltInRegistries.ITEM.getTag(tag).flatMap(set -> set.stream().map(Holder::value)
                .min(Comparator.comparingInt(Crushing::rank).thenComparing(item -> BuiltInRegistries.ITEM.getKey(item).toString())));
    }
    private static int rank(Item item) {
        String namespace = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        return namespace.equals(UCDM.MODID) ? 0 : namespace.equals("minecraft") ? 1 : 2;
    }

    /** Every recipe the crusher knows right now (for JEI): each raw material and ore with a dust, then coal. */
    public static List<Recipe> all() {
        Map<Item, ItemStack> recipes = new LinkedHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack result = result(new ItemStack(item));
            if (!result.isEmpty()) recipes.put(item, result);
        }
        List<Recipe> list = new ArrayList<>();
        recipes.forEach((item, output) -> list.add(new Recipe(item, output)));
        // Raw materials first (they pay double), then ores, then the rest; the same material together.
        list.sort(Comparator.comparingInt((Recipe recipe) -> -recipe.output().getCount())
                .thenComparing(recipe -> BuiltInRegistries.ITEM.getKey(recipe.output().getItem()).toString())
                .thenComparing(recipe -> BuiltInRegistries.ITEM.getKey(recipe.input()).toString()));
        return list;
    }
}
