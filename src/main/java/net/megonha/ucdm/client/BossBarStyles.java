package net.megonha.ucdm.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.BossBarStylePayload;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

/**
 * Themed boss bars. Each atlas (256x64) holds the decorated frame (210x30, bar slot at 14,13), a horizontally tileable
 * 256x8 fill at v=32 that scrolls slowly, and the 182x8 empty slot at v=42.
 */
public final class BossBarStyles {
    private static final int FRAME_W = 210, FRAME_H = 30, SLOT_X = 14, SLOT_Y = 13, BAR_W = 182, BAR_H = 8, TEX_W = 256, TEX_H = 64;
    private record Style(ResourceLocation atlas, int nameColor, float scrollSpeed) {}
    private static final Map<String, Style> STYLES = new HashMap<>();
    private static final Map<UUID, Style> BARS = new HashMap<>();

    static {
        style("sauron", 0xFFA040, 0.6F);       // churning lava
        style("zasworder", 0xC8703C, 0.15F);   // rust barely creeps
        style("gaia", 0x8CE66E, 0.3F);
        style("pyrotitan", 0xFF5A10, 0.75F);
        style("aerocolossus", 0xD8C4FF, 1.1F);   // winds racing across a pearl-and-gold frame
        style("rocket_tyrant", 0xB070FF, 0.35F);   // a black seal veined with purple and white runes   // a crack of magma glowing under black rock
        style("monochromatic", 0xFFF0B0, 0.8F); // rainbow sheen sweeps across the light
        style("penasyd", 0xFFD24A, 0.4F);
        style("kakareko", 0xD02030, 0.25F);
        style("vankyu", 0x64DCFF, 0.7F);       // cold flame flickers fast
        style("mothok", 0xC0484E, 0.2F);
        style("lushfiend", 0x6EC86E, 0.2F);
        style("electronite", 0xC08CFF, 1.0F);   // current racing along the circuit
        style("scathrax", 0xD01428, 0.35F);     // black blood oozing
        style("sageki_kyiozaki", 0x8A0012, 0.5F);   // black blood and bone
        style("nexus_drake", 0xB27CFF, 0.9F);   // pulses racing along the violet circuit
        style("dryoskel", 0x7BE04A, 0.25F);     // venom seeping along rotten bark
        style("king_lurker", 0xFFB43C, 0.5F);   // molten gold rippling under dark chitin
        style("xalthurion", 0xFFD21E, 0.3F);    // bands of gold and black crawling under a crown of horns
        style("lord_golem", 0x3CF0FF, 0.6F);    // cyan current running through black stone
        style("saurophaganax", 0xFF7A2C, 0.7F); // a river of fire under slate-grey scales
    }
    private static void style(String key, int color, float speed) {
        STYLES.put(key, new Style(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "textures/gui/bossbar/bossbar_" + key + ".png"), color, speed));
    }

    private BossBarStyles() {}

    public static void receive(BossBarStylePayload payload) {
        Style style = STYLES.get(payload.style());
        if (style != null) BARS.put(payload.id(), style);
    }

    public static void render(CustomizeGuiOverlayEvent.BossEventProgress event) {
        Style style = BARS.get(event.getBossEvent().getId());
        if (style == null) return;
        event.setCanceled(true);
        GuiGraphics graphics = event.getGuiGraphics();
        int x = event.getX() - SLOT_X, y = event.getY() - 2;   // vanilla y is the bar's top; the frame sits just under the name
        RenderSystem.enableBlend();
        graphics.blit(style.atlas(), x + SLOT_X, y + SLOT_Y, 0, 42, BAR_W, BAR_H, TEX_W, TEX_H);
        int filled = (int) (event.getBossEvent().getProgress() * BAR_W);
        if (filled > 0) {
            int u = (int) ((Util.getMillis() / 50.0 + event.getPartialTick().getGameTimeDeltaPartialTick(true)) * style.scrollSpeed()) % TEX_W;
            int first = Math.min(filled, TEX_W - u);
            graphics.blit(style.atlas(), x + SLOT_X, y + SLOT_Y, u, 32, first, BAR_H, TEX_W, TEX_H);
            if (first < filled) graphics.blit(style.atlas(), x + SLOT_X + first, y + SLOT_Y, 0, 32, filled - first, BAR_H, TEX_W, TEX_H);
        }
        graphics.blit(style.atlas(), x, y, 0, 0, FRAME_W, FRAME_H, TEX_W, TEX_H);
        RenderSystem.disableBlend();
        var font = Minecraft.getInstance().font;
        var name = event.getBossEvent().getName();
        graphics.drawString(font, name, event.getX() + BAR_W / 2 - font.width(name) / 2, y - 8, style.nameColor(), true);
        event.setIncrement(FRAME_H + 12);
    }

    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { BARS.clear(); }
}
