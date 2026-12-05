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
import net.megonha.ucdm.tech.EnergyBuffer;
import net.megonha.ucdm.tech.PressBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * A press's one recipe, drawn like its panel: the four ingredients in a row, the arrow and the ingot it makes, with the
 * energy and time it costs. One category per press (the tungsten compressor, the nuclear combiner).
 */
public class PressCategory implements IRecipeCategory<PressBlockEntity.Press> {
    private final RecipeType<PressBlockEntity.Press> type;
    private final String title;
    private final IDrawable icon;
    private final IDrawableAnimated arrow;

    public PressCategory(IGuiHelper gui, RecipeType<PressBlockEntity.Press> type, String title, ItemLike machine, PressBlockEntity.Press press) {
        this.type = type;
        this.title = title;
        icon = gui.createDrawableItemStack(new ItemStack(machine));
        arrow = gui.createAnimatedRecipeArrow(press.ticks);
    }

    @Override public RecipeType<PressBlockEntity.Press> getRecipeType() { return type; }
    @Override public Component getTitle() { return Component.translatable(title); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return 140; }
    @Override public int getHeight() { return 38; }

    @Override public void setRecipe(IRecipeLayoutBuilder builder, PressBlockEntity.Press press, IFocusGroup focuses) {
        for (int i = 0; i < PressBlockEntity.INPUTS; i++)
            builder.addSlot(RecipeIngredientRole.INPUT, 1 + i * 18, 6).setStandardSlotBackground().addItemStack(new ItemStack(press.inputs.get(i).get()));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 118, 6).setOutputSlotBackground().addItemStack(new ItemStack(press.output.get()));
    }

    @Override public void draw(PressBlockEntity.Press press, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        arrow.draw(g, 82, 5);
        var font = Minecraft.getInstance().font;
        Component cost = Component.translatable("jei.ucdm.crushing.cost", EnergyBuffer.format(press.usage * press.ticks), press.ticks / 20);
        g.drawString(font, cost, (getWidth() - font.width(cost)) / 2, 28, 0xFF7F7F7F, false);
    }
}
