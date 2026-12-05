package net.megonha.ucdm.material;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * Gear crafted on top of other gear: tungsten on titanium, californium on tungsten. A shapeless recipe (written like any
 * other, type {@code ucdm:gear_upgrade}) whose result is not a fresh item but the old piece itself turned into the new
 * one, keeping everything it carried: enchantments, name, armour trims, repair cost and wear.
 */
public class GearUpgradeRecipe extends ShapelessRecipe {
    public GearUpgradeRecipe(String group, CraftingBookCategory category, ItemStack result, NonNullList<Ingredient> ingredients) {
        super(group, category, result, ingredients);
    }

    /** The piece of gear in the grid (the one ingredient that can wear out), turned into the result. */
    @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = getResultItem(registries);
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isDamageableItem()) return stack.transmuteCopy(result.getItem(), 1);
        }
        return result.copy();
    }
    @Override public RecipeSerializer<?> getSerializer() { return Materials.GEAR_UPGRADE.get(); }

    /** Read and written exactly like a shapeless recipe. */
    public static class Serializer implements RecipeSerializer<GearUpgradeRecipe> {
        private static GearUpgradeRecipe of(ShapelessRecipe recipe) {
            return new GearUpgradeRecipe(recipe.getGroup(), recipe.category(), recipe.getResultItem(null), recipe.getIngredients());
        }
        private static final MapCodec<GearUpgradeRecipe> CODEC = RecipeSerializer.SHAPELESS_RECIPE.codec().xmap(Serializer::of, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, GearUpgradeRecipe> STREAM_CODEC =
                RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(Serializer::of, recipe -> recipe);
        @Override public MapCodec<GearUpgradeRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, GearUpgradeRecipe> streamCodec() { return STREAM_CODEC; }
    }
}
