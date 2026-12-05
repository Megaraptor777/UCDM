package net.megonha.ucdm.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.megonha.ucdm.tech.Photo;
import net.megonha.ucdm.tech.Specimens;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * A field camera photograph, held up close: a white print with the catalogued mobs that were in the frame (up to
 * four drawn side by side) and, beside it, the photo's analysis listing every one of them.
 */
public class PhotoScreen extends Screen {
    private static final int PRINT_W = 168, PRINT_H = 150, NOTE_W = 132;
    private final Photo photo;

    private PhotoScreen(Photo photo) { super(Component.translatable("item.ucdm.photograph")); this.photo = photo; }
    public static void open(Photo photo) { Minecraft.getInstance().setScreen(new PhotoScreen(photo)); }
    @Override public boolean isPauseScreen() { return false; }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int total = PRINT_W + 8 + NOTE_W, x = (width - total) / 2, y = (height - PRINT_H) / 2;
        // The print: white border, wide bottom margin, the picture inside.
        g.fill(x + 3, y + 3, x + PRINT_W + 3, y + PRINT_H + 3, 0x60000000);
        g.fill(x, y, x + PRINT_W, y + PRINT_H, 0xFFF7F4EC);
        int px = x + 8, py = y + 8, pw = PRINT_W - 16, ph = PRINT_H - 34;
        g.fillGradient(px, py, px + pw, py + ph, 0xFF7FB2D9, 0xFFC9DDE9);
        g.fill(px, py + ph - 18, px + pw, py + ph, 0xFF6E8B4F);
        List<String> species = new ArrayList<>(photo.counts().keySet());
        int shown = Math.min(4, species.size());
        for (int i = 0; i < shown; i++) {
            int slot = pw / shown, sx = px + slot * i;
            Specimens.byId(species.get(i)).ifPresent(s -> SpecimenPortrait.draw(g, s.entityType(), sx, py + 2, slot, ph - 4, 150));
        }
        if (species.isEmpty()) g.drawCenteredString(font, Component.translatable("tech.ucdm.photo.nothing"), px + pw / 2, py + ph / 2 - 4, 0xFF40505C);
        // Sepia wash and the handwritten caption.
        g.fill(px, py, px + pw, py + ph, 0x18A0702A);
        g.drawCenteredString(font, Component.translatable("tech.ucdm.photo.day", photo.day()).withStyle(ChatFormatting.ITALIC), x + PRINT_W / 2, y + PRINT_H - 20, 0xFF4A3B2A);

        // The analysis note.
        int nx = x + PRINT_W + 8, ny = y;
        g.fill(nx, ny, nx + NOTE_W, ny + PRINT_H, 0xE0101820);
        g.fill(nx, ny, nx + 2, ny + PRINT_H, TerminalHud.CYAN);
        g.drawString(font, Component.translatable("tech.ucdm.photo.analysis").withStyle(ChatFormatting.BOLD), nx + 7, ny + 6, TerminalHud.CYAN, false);
        int row = ny + 20;
        if (species.isEmpty()) g.drawString(font, Component.translatable("tech.ucdm.photo.none_found"), nx + 7, row, TerminalHud.DIM, false);
        for (Map.Entry<String, Integer> entry : photo.counts().entrySet()) {
            if (row > ny + PRINT_H - 22) { g.drawString(font, "…", nx + 7, row, TerminalHud.DIM, false); break; }
            var specimen = Specimens.byId(entry.getKey());
            if (specimen.isEmpty()) continue;
            g.renderItem(new ItemStack(specimen.get().icon().get()), nx + 6, row);
            String full = specimen.get().entityType().getDescription().getString();
            int comma = full.indexOf(", ");
            String name = entry.getValue() + "× " + (comma > 0 ? full.substring(0, comma) : full);
            g.drawString(font, font.plainSubstrByWidth(name, NOTE_W - 30), nx + 25, row, 0xFFFFFFFF, false);
            g.pose().pushPose(); g.pose().translate(nx + 25, row + 10, 0); g.pose().scale(0.7F, 0.7F, 1);
            g.drawString(font, DatabaseScreen.classification(specimen.get()), 0, 0, TerminalHud.DIM, false);
            g.pose().popPose();
            row += 21;
        }
        g.pose().pushPose(); g.pose().translate(nx + 7, ny + PRINT_H - 12, 0); g.pose().scale(0.7F, 0.7F, 1);
        g.drawString(font, Component.translatable("tech.ucdm.photo.total", photo.subjects().size()), 0, 0, TerminalHud.DIM, false);
        g.pose().popPose();
    }
}
