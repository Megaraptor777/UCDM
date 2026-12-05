package net.megonha.ucdm.client;

import java.util.HashSet;
import java.util.Set;
import net.megonha.ucdm.network.FieldGuideDiscoveryPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * "New Field Guide entry" (or "photo filed", "specimen studied"), shown in the top corner with the creature's spawn
 * egg when the player meets, photographs or slays a species for the first time. Also keeps the client's copy of how
 * far the player has studied each species, for FieldGuideScreen.
 */
public class FieldGuideToast implements Toast {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("toast/advancement");
    private static final long DURATION = 5000;
    static final Set<String> KNOWN = new HashSet<>(), PHOTOGRAPHED = new HashSet<>(), KILLED = new HashSet<>();
    private final FieldGuideScreen.Entry entry;
    private final String title;

    private FieldGuideToast(FieldGuideScreen.Entry entry, String title) { this.entry = entry; this.title = title; }

    public static void receive(FieldGuideDiscoveryPayload payload) {
        KNOWN.clear();
        KNOWN.addAll(payload.known());
        PHOTOGRAPHED.clear(); PHOTOGRAPHED.addAll(payload.photographed());
        KILLED.clear(); KILLED.addAll(payload.killed());
        if (payload.discovered().isEmpty() || payload.stage() <= 0) return;
        String title = switch (payload.stage()) { case 2 -> "field_guide.ucdm.toast.photographed"; case 3 -> "field_guide.ucdm.toast.killed"; default -> "field_guide.ucdm.toast.title"; };
        for (FieldGuideScreen.Entry entry : FieldGuideScreen.ENTRIES) {
            if (!entry.id().equals(payload.discovered())) continue;
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.getToasts().addToast(new FieldGuideToast(entry, title));
            if (minecraft.player != null) minecraft.player.playSound(SoundEvents.BOOK_PAGE_TURN, 1, 1);
        }
    }

    @Override public Visibility render(GuiGraphics g, ToastComponent toasts, long time) {
        g.blitSprite(BACKGROUND, 0, 0, width(), height());
        var font = toasts.getMinecraft().font;
        g.drawString(font, Component.translatable(title), 30, 7, 0xFFFFE08A, false);
        g.drawString(font, Component.translatable("entity.ucdm." + entry.id()), 30, 18, 0xFFFFFFFF, false);
        g.renderFakeItem(new ItemStack(entry.egg().get()), 8, 8);
        return time >= DURATION * toasts.getNotificationDisplayTimeMultiplier() ? Visibility.HIDE : Visibility.SHOW;
    }
}
