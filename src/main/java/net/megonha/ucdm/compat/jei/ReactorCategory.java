package net.megonha.ucdm.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.megonha.ucdm.material.Materials;
import net.megonha.ucdm.tech.EnergyBuffer;
import net.megonha.ucdm.tech.ReactorBlockEntity;
import net.megonha.ucdm.tech.TechContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The Megalomania Reactor's recipe, drawn like its panel: the five ingredients in a row, the arrow, the niobium ingot
 * and, beside it, the nuclear waste it leaves; underneath, the energy and time it costs.
 */
public class ReactorCategory implements IRecipeCategory<ReactorCategory.Fusion> {
    /** The reactor's one recipe (its ingredients and numbers live in {@link ReactorBlockEntity}). */
    public record Fusion() { }

    private final IDrawable icon;
    private final IDrawableAnimated arrow;

    public ReactorCategory(IGuiHelper gui) {
        icon = gui.createDrawableItemStack(new ItemStack(TechContent.REACTOR_ITEM.get()));
        arrow = gui.createAnimatedRecipeArrow(ReactorBlockEntity.TICKS);
    }

    @Override public RecipeType<Fusion> getRecipeType() { return UcdmJeiPlugin.REACTOR_FUSING; }
    @Override public Component getTitle() { return Component.translatable("jei.ucdm.reactor_fusing"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return 164; }
    @Override public int getHeight() { return 38; }

    @Override public void setRecipe(IRecipeLayoutBuilder builder, Fusion recipe, IFocusGroup focuses) {
        for (int i = 0; i < ReactorBlockEntity.INPUTS; i++)
            builder.addSlot(RecipeIngredientRole.INPUT, 1 + i * 18, 6).setStandardSlotBackground().addItemStack(new ItemStack(ReactorBlockEntity.INGREDIENTS.get(i).get()));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 124, 6).setOutputSlotBackground().addItemStack(new ItemStack(Materials.NIOBIUM_INGOT.get()));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 147, 6).setStandardSlotBackground().addItemStack(new ItemStack(TechContent.NUCLEAR_WASTE.get()))
                .addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable("jei.ucdm.reactor_fusing.waste", ReactorBlockEntity.WASTE_LIMIT)));
    }

    @Override public void draw(Fusion recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        arrow.draw(g, 94, 5);
        var font = Minecraft.getInstance().font;
        Component cost = Component.translatable("jei.ucdm.crushing.cost", EnergyBuffer.format(ReactorBlockEntity.USAGE * ReactorBlockEntity.TICKS), ReactorBlockEntity.TICKS / 20);
        g.drawString(font, cost, (getWidth() - font.width(cost)) / 2, 28, 0xFF7F7F7F, false);
    }
}
