package net.megonha.ucdm.item;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.neoforge.common.brewing.IBrewingRecipe;

/** Brewing stand: a (drinkable) Potion of Strength II with an Upscale on top turns into Chemical U. */
public class ChemicalUBrewing implements IBrewingRecipe {
    @Override public boolean isInput(ItemStack input) {
        return input.is(Items.POTION) && input.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.STRONG_STRENGTH);
    }
    @Override public boolean isIngredient(ItemStack ingredient) { return ingredient.is(UCDM.UPSCALE.get()); }
    @Override public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
        return isInput(input) && isIngredient(ingredient) ? new ItemStack(UCDM.CHEMICAL_U.get()) : ItemStack.EMPTY;
    }
}
