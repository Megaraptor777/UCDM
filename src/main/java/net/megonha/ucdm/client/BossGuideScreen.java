package net.megonha.ucdm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

/**
 * The Crooked Bestiary, laid out on the vanilla book page: a cover, then one page per boss from the weakest to the
 * strongest, each with a crude doodle (from an atlas of 96x64 cells), the boss's name and a vague, silly riddle about
 * how it is called. Arrows, page up/down and the page buttons turn the pages.
 */
public class BossGuideScreen extends Screen {
    private static final ResourceLocation DOODLES = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/gui/boss_guide.png");
    /** From the weakest to the strongest; CELLS gives each one's doodle in the atlas (4 per row). */
    private static final String[] BOSSES = {"rocket_tyrant", "kakareko", "penasyd", "scathrax", "dryoskel", "vankyu", "zasworder", "mothok", "lushfiend", "king_lurker",
            "xalthurion", "lord_golem", "nexus_drake", "saurophaganax", "made_in_sauron", "sageki_kyiozaki", "gaia", "electronite", "pyrotitan", "aerocolossus", "monochromatic"};
    private static final int[] CELLS = {18, 0, 1, 2, 12, 3, 4, 5, 6, 13, 14, 15, 7, 16, 8, 20, 9, 10, 17, 19, 11};
    private static final int CELL_W = 96, CELL_H = 64, ATLAS_W = 384, ATLAS_H = 384, TEXT_WIDTH = 114;
    private static final float SMALL = 0.8F;
    private int page;
    private PageButton forward, back;

    public BossGuideScreen() { super(Component.translatable("book.ucdm.guide.title")); }
    public static void open() { Minecraft.getInstance().setScreen(new BossGuideScreen()); }

    private int pages() { return BOSSES.length + 1; }
    private int left() { return (width - 192) / 2; }
    @Override protected void init() {
        forward = addRenderableWidget(new PageButton(left() + 116, 159, true, button -> turn(1), true));
        back = addRenderableWidget(new PageButton(left() + 43, 159, false, button -> turn(-1), true));
        updateButtons();
    }
    private void turn(int by) { page = Math.max(0, Math.min(pages() - 1, page + by)); updateButtons(); }
    private void updateButtons() { forward.visible = page < pages() - 1; back.visible = page > 0; }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_PAGE_DOWN || key == GLFW.GLFW_KEY_RIGHT) { turn(1); return true; }
        if (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_LEFT) { turn(-1); return true; }
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public boolean isPauseScreen() { return false; }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.renderBackground(graphics, mouseX, mouseY, partial);
        graphics.blit(BookViewScreen.BOOK_LOCATION, left(), 2, 0, 0, 192, 192);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        int x = left() + 36, y = 2;
        Component number = Component.translatable("book.pageIndicator", page + 1, pages());
        graphics.drawString(font, number, left() + 148 - font.width(number), y + 16, 0x000000, false);
        if (page == 0) {
            Component title = Component.translatable("book.ucdm.guide.title");
            graphics.drawString(font, title, x + TEXT_WIDTH / 2 - font.width(title) / 2, y + 34, 0x7A1010, false);
            paragraph(graphics, Component.translatable("book.ucdm.guide.intro"), x, y + 50, y + 154);
            return;
        }
        String boss = BOSSES[page - 1];
        int cell = CELLS[page - 1], w = (int) (CELL_W * 0.75F), h = (int) (CELL_H * 0.75F);
        graphics.blit(DOODLES, x + (TEXT_WIDTH - w) / 2, y + 26, w, h, (cell % 4) * CELL_W, (cell / 4) * CELL_H, CELL_W, CELL_H, ATLAS_W, ATLAS_H);
        Component name = Component.translatable("book.ucdm.guide." + boss + ".name");
        graphics.drawString(font, name, x + TEXT_WIDTH / 2 - font.width(name) / 2, y + 76, 0x7A1010, false);
        paragraph(graphics, Component.translatable("book.ucdm.guide." + boss), x, y + 88, y + 156);
    }
    /** Small handwriting (80%) wrapped to the page width, cut off before the page buttons. */
    private void paragraph(GuiGraphics graphics, Component text, int x, int top, int bottom) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, top, 0); graphics.pose().scale(SMALL, SMALL, 1);
        int line = 0;
        for (FormattedCharSequence row : font.split(text, (int) (TEXT_WIDTH / SMALL))) {
            if (top + (line + 1) * 9 * SMALL > bottom) break;
            graphics.drawString(font, row, 0, line++ * 9, 0x2A1E14, false);
        }
        graphics.pose().popPose();
    }
}
