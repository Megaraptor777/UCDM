package net.megonha.ucdm.material;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.PrimordialOxidation;
import net.megonha.ucdm.tech.TechContent;
import net.minecraft.core.HolderLookup;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** A Rust Gem and any metal weapon, tool or piece of armour: the same piece, clean of rust and never to rust again. */
public class RustproofRecipe extends CustomRecipe {
    public RustproofRecipe(CraftingBookCategory category) { super(category); }

    private static ItemStack gear(CraftingInput input) {
        ItemStack gear = ItemStack.EMPTY; int gems = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.is(UCDM.RUST_GEM.get())) gems++;
            else if (gear.isEmpty() && stack.isDamageableItem() && PrimordialOxidation.metallic(stack)) gear = stack;
            else return ItemStack.EMPTY;
        }
        return gems == 1 ? gear : ItemStack.EMPTY;
    }
    @Override public boolean matches(CraftingInput input, Level level) { return !gear(input).isEmpty(); }
    @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = gear(input).copyWithCount(1);
        if (result.isEmpty()) return result;
        result.remove(TechContent.OXIDATION);
        result.set(TechContent.RUSTPROOF, Unit.INSTANCE);
        return result;
    }
    @Override public boolean canCraftInDimensions(int width, int height) { return width * height >= 2; }
    @Override public RecipeSerializer<?> getSerializer() { return Materials.RUSTPROOF.get(); }
}
