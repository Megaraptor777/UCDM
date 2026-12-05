package net.megonha.ucdm.client;

import net.megonha.ucdm.network.NatureReputationPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Natural reputation, shown only while the player's inventory is open: a labelled vertical gauge standing along the
 * left side of the inventory panel (left of the recipe book when that is open), filled from the bottom, yellow
 * blending into green. It slides smoothly to the newest value the server sent and its frame pulses red when the
 * reputation is nearly exhausted.
 */
public final class NatureReputationHud {
    private static final int WIDTH = 6, HEIGHT = 110, GAP = 12;
    private static int value = 100;
    private static float displayed = 100;
    private static boolean received;
    private NatureReputationHud() { }

    public static void receive(NatureReputationPayload payload) {
        value = Mth.clamp(payload.value(), 0, 100);
        if (!received) displayed = value;
        received = true;
    }
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { received = false; value = 100; displayed = 100; }

    public static void render(ScreenEvent.Render.Post event) {
        boolean creative = event.getScreen() instanceof CreativeModeInventoryScreen;
        if (!(event.getScreen() instanceof InventoryScreen) && !creative) return;
        var screen = (AbstractContainerScreen<?>) event.getScreen();
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        GuiGraphics graphics = event.getGuiGraphics();
        displayed += (value - displayed) * 0.15F;
        int panelLeft = screen.getGuiLeft();
        if (screen instanceof InventoryScreen inventory && inventory.getRecipeBookComponent().isVisible()) panelLeft = Math.min(panelLeft, (screen.width - 147) / 2 - 86);
        int x = panelLeft - GAP - WIDTH, y = screen.getGuiTop() + (screen.getYSize() - HEIGHT) / 2 + (creative ? 6 : 0);
        var font = minecraft.font;
        graphics.pose().pushPose(); graphics.pose().translate(0, 0, 300);   // above the panel and its slots
        // Label written upward along the gauge, and the percentage on top of it.
        Component label = Component.translatable("hud.ucdm.natural_reputation");
        graphics.pose().pushPose();
        graphics.pose().translate(x - 3, y + HEIGHT / 2F + font.width(label) / 2F, 0);
        graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-90));
        graphics.drawString(font, label, 0, -8, 0xFFE8F5C8, true);
        graphics.pose().popPose();
        String percent = Math.round(displayed) + "%";
        graphics.drawString(font, percent, x + WIDTH / 2 - font.width(percent) / 2, y - 11, 0xFFE8F5C8, true);
        // Frame and empty track.
        graphics.fill(x - 1, y - 1, x + WIDTH + 1, y + HEIGHT + 1, 0xFF202A10);
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, 0xFF3A3A1E);
        // Fill from the bottom: yellow low down blending into green at the top, with a lighter left edge for depth.
        int filled = Math.round(HEIGHT * displayed / 100F);
        for (int i = 0; i < filled; i++) {
            float t = i / (float) (HEIGHT - 1);
            int r = (int) Mth.lerp(t, 250, 70), g = (int) Mth.lerp(t, 214, 200), b = (int) Mth.lerp(t, 50, 60);
            int row = y + HEIGHT - 1 - i;
            graphics.fill(x, row, x + WIDTH, row + 1, 0xFF000000 | r << 16 | g << 8 | b);
            graphics.fill(x, row, x + 1, row + 1, 0xFF000000 | Math.min(255, r + 40) << 16 | Math.min(255, g + 40) << 8 | Math.min(255, b + 40));
        }
        if (value <= 10 && (minecraft.level.getGameTime() / 5) % 2 == 0)   // nearly exhausted: the frame pulses as a warning
            graphics.renderOutline(x - 1, y - 1, WIDTH + 2, HEIGHT + 2, 0xFFC83C1E);
        graphics.pose().popPose();
    }
}
