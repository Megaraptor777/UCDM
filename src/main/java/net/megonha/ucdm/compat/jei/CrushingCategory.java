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
import net.megonha.ucdm.material.Crushing;
import net.megonha.ucdm.tech.CrusherBlockEntity;
import net.megonha.ucdm.tech.EnergyBuffer;
import net.megonha.ucdm.tech.TechContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** An ore (or raw ore, or coal) going into the crusher and the dust coming out, with what it costs. */
public class CrushingCategory implements IRecipeCategory<Crushing.Recipe> {
    private final IDrawable icon;
    private final IDrawableAnimated arrow;

    public CrushingCategory(IGuiHelper gui) {
        icon = gui.createDrawableItemStack(new ItemStack(TechContent.CRUSHER_ITEM.get()));
        arrow = gui.createAnimatedRecipeArrow(CrusherBlockEntity.TICKS);
    }

    @Override public RecipeType<Crushing.Recipe> getRecipeType() { return UcdmJeiPlugin.CRUSHING; }
    @Override public Component getTitle() { return Component.translatable("jei.ucdm.crushing"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return 112; }
    @Override public int getHeight() { return 38; }

    @Override public void setRecipe(IRecipeLayoutBuilder builder, Crushing.Recipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 12, 6).setStandardSlotBackground().addItemStack(new ItemStack(recipe.input()));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 84, 6).setOutputSlotBackground().addItemStack(recipe.output());
    }

    @Override public void draw(Crushing.Recipe recipe, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        arrow.draw(g, 44, 5);
        var font = Minecraft.getInstance().font;
        Component cost = Component.translatable("jei.ucdm.crushing.cost", EnergyBuffer.format(CrusherBlockEntity.USAGE * CrusherBlockEntity.TICKS), CrusherBlockEntity.TICKS / 20);
        g.drawString(font, cost, (getWidth() - font.width(cost)) / 2, 28, 0xFF7F7F7F, false);
    }
}
