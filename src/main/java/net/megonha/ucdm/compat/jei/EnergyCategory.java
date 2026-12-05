package net.megonha.ucdm.compat.jei;

import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.megonha.ucdm.tech.TechContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** "UCDM energy": one page per machine, with what it makes, stores or uses and a line on how it works. */
public class EnergyCategory implements IRecipeCategory<EnergyCategory.Entry> {
    public record Entry(ItemStack machine, List<Component> lines) { }
    private static final int WIDTH = 160, TEXT_X = 24, TEXT_W = WIDTH - TEXT_X;
    private final IDrawable icon;

    public EnergyCategory(IGuiHelper gui) { icon = gui.createDrawableItemStack(new ItemStack(TechContent.BATTERY_ITEM.get())); }

    @Override public RecipeType<Entry> getRecipeType() { return UcdmJeiPlugin.ENERGY; }
    @Override public Component getTitle() { return Component.translatable("jei.ucdm.energy"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return WIDTH; }
    @Override public int getHeight() { return 62; }

    @Override public void setRecipe(IRecipeLayoutBuilder builder, Entry entry, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.CATALYST, 2, 2).setStandardSlotBackground().addItemStack(entry.machine());
    }

    @Override public void draw(Entry entry, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        var font = Minecraft.getInstance().font;
        int y = 2;
        for (int i = 0; i < entry.lines().size(); i++) {
            boolean description = i == entry.lines().size() - 1;   // the numbers first, dark; the explanation last, grey and wrapped
            for (FormattedCharSequence line : font.split(entry.lines().get(i), TEXT_W)) {
                if (y > getHeight() - 9) return;
                g.drawString(font, line, TEXT_X, y, description ? 0xFF7F7F7F : 0xFF404040, false);
                y += 10;
            }
        }
    }
}
