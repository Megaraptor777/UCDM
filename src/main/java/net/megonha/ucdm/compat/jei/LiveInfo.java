package net.megonha.ucdm.compat.jei;

import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.vanilla.IJeiIngredientInfoRecipe;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.item.ItemStack;

/**
 * A JEI information page whose text is translated every time it is opened. JEI's own pages
 * ({@code addItemStackInfo}) turn the text into plain strings when JEI loads, so after the player changes the language
 * they would stay in the old one until the world is reopened.
 */
record LiveInfo(List<ITypedIngredient<?>> ingredients, Component text) implements IJeiIngredientInfoRecipe {
    static LiveInfo of(IIngredientManager manager, List<ItemStack> stacks, Component text) {
        List<ITypedIngredient<?>> ingredients = new ArrayList<>();
        for (ItemStack stack : stacks) manager.createTypedIngredient(VanillaTypes.ITEM_STACK, stack).ifPresent(ingredients::add);
        return new LiveInfo(List.copyOf(ingredients), text);
    }
    @Override public List<ITypedIngredient<?>> getIngredients() { return ingredients; }
    /** One entry per line of the current translation; JEI wraps them to the page. */
    @Override public List<FormattedText> getDescription() {
        List<FormattedText> lines = new ArrayList<>();
        for (String line : text.getString().split("\n", -1)) lines.add(FormattedText.of(line));
        return lines;
    }
}
