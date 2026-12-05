package net.megonha.ucdm.client;

import java.util.Optional;
import net.megonha.ucdm.tech.EnergyBuffer;
import net.megonha.ucdm.tech.Specimens;
import net.megonha.ucdm.tech.TerminalItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * What the terminal's analysis camera shows: brackets around the crosshair while the terminal is held, and a readout
 * beside it for the catalogued mob being looked at (up to 64 blocks): name, class, health, armour, damage, distance,
 * threat and whether it is already in the database. Also the white flash of the field camera.
 */
public final class TerminalHud {
    public static final int CYAN = 0xFF4FE0FF, PANEL = 0xC0101820, EDGE = 0xFF2A8FB0, DIM = 0xFF8FB3C2;
    private static LivingEntity target;
    private static int flash, lostFor;
    private TerminalHud() { }

    public static void flash() { flash = 6; }

    public static void tick(ClientTickEvent.Post event) {
        if (flash > 0) flash--;
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) { target = null; return; }
        ItemStack terminal = TerminalItem.held(minecraft.player);
        LivingEntity seen = !terminal.isEmpty() && TerminalItem.active(terminal) ? TerminalItem.lookTarget(minecraft.player, TerminalItem.RANGE) : null;
        // Keep the last readout for a moment so it does not flicker when the crosshair slips off a moving mob.
        if (seen != null) { target = seen; lostFor = 0; }
        else if (target != null && (++lostFor > 10 || !target.isAlive() || terminal.isEmpty())) target = null;
    }

    public static void renderFlash(GuiGraphics g, DeltaTracker delta) {
        if (flash <= 0) return;
        int alpha = (int) (Mth.clamp((flash - delta.getGameTimeDeltaPartialTick(false)) / 6F, 0, 1) * 220);
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), alpha << 24 | 0xFFFFFF);
    }

    public static void render(GuiGraphics g, DeltaTracker delta) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) return;
        ItemStack terminal = TerminalItem.held(minecraft.player);
        if (terminal.isEmpty()) return;
        Font font = minecraft.font;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        if (TerminalItem.link(terminal) == null) { warning(g, font, cx, cy, Component.translatable("tech.ucdm.hud.unlinked")); return; }
        if (TerminalItem.energy(terminal) <= 0) { warning(g, font, cx, cy, Component.translatable("tech.ucdm.hud.no_energy")); return; }

        // Scanner brackets; they close in on a target.
        int r = target != null ? 9 : 13, color = target != null ? CYAN : 0x904FE0FF;
        for (int sx : new int[]{-1, 1}) for (int sy : new int[]{-1, 1}) {
            int x = cx + sx * r, y = cy + sy * r;
            g.fill(Math.min(x, x - sx * 4), y, Math.max(x, x - sx * 4) + 1, y + 1, color);
            g.fill(x, Math.min(y, y - sy * 4), x + 1, Math.max(y, y - sy * 4) + 1, color);
        }
        String charge = Math.round(100F * TerminalItem.energy(terminal) / TerminalItem.CAPACITY) + "%";
        g.drawString(font, Component.literal("⚡ " + charge), cx + 16, cy + 8, DIM, true);
        if (target == null) return;
        Optional<Specimens.Specimen> specimen = Specimens.of(target.getType());
        if (specimen.isEmpty()) return;
        readout(g, font, specimen.get(), terminal, cx + 24, cy - 46);
    }

    private static void warning(GuiGraphics g, Font font, int cx, int cy, Component text) {
        int w = font.width(text) + 8;
        g.fill(cx - w / 2, cy + 14, cx + w / 2, cy + 26, PANEL);
        g.drawCenteredString(font, text, cx, cy + 16, 0xFFFF7A6A);
    }

    private static void readout(GuiGraphics g, Font font, Specimens.Specimen specimen, ItemStack terminal, int x, int y) {
        int w = 156, h = 92;
        if (x + w > g.guiWidth() - 4) x = g.guiWidth() - 4 - w;
        g.fill(x, y, x + w, y + h, PANEL);
        g.fill(x, y, x + w, y + 1, EDGE); g.fill(x, y + h - 1, x + w, y + h, EDGE);
        g.fill(x, y, x + 2, y + h, CYAN);
        small(g, font, Component.translatable("tech.ucdm.hud.title"), x + 6, y + 4, CYAN);
        Component number = Component.literal("#" + String.format("%02d", specimen.number()));
        small(g, font, number, x + w - 6 - (int) (font.width(number) * 0.75F), y + 4, DIM);

        // Bosses are registered as "Name, the Epithet": the name on top, the epithet underneath.
        String full = target.getType().getDescription().getString();
        int comma = full.indexOf(", ");
        String name = comma > 0 ? full.substring(0, comma) : full;
        g.drawString(font, font.plainSubstrByWidth(name, w - 12), x + 6, y + 12, 0xFFFFFFFF, true);
        Component kind = DatabaseScreen.classification(specimen);
        small(g, font, comma > 0 ? Component.literal(full.substring(comma + 2)).withStyle(ChatFormatting.ITALIC) : kind, x + 6, y + 22, DIM);
        if (comma > 0) small(g, font, kind, x + 6, y + 29, DIM);

        // Health bar.
        int by = y + 38;
        float health = target.getHealth(), max = Math.max(1, target.getMaxHealth());
        g.fill(x + 6, by, x + w - 6, by + 7, 0xFF2A1416);
        g.fill(x + 6, by, x + 6 + Math.round((w - 12) * Mth.clamp(health / max, 0, 1)), by + 7, 0xFFD03A3A);
        Component hp = Component.literal(EnergyBuffer.format(Math.round(health)) + " / " + EnergyBuffer.format(Math.round(max)) + " ❤");
        small(g, font, hp, x + w / 2 - (int) (font.width(hp) * 0.75F / 2), by + 1, 0xFFFFFFFF);

        var attributes = DefaultAttributes.getSupplier(specimen.type().get());
        double damage = attributes.hasAttribute(Attributes.ATTACK_DAMAGE) ? attributes.getBaseValue(Attributes.ATTACK_DAMAGE) : 0;
        int distance = (int) Math.round(Math.sqrt(Minecraft.getInstance().player.distanceToSqr(target)));
        small(g, font, Component.translatable("tech.ucdm.hud.stats", target.getArmorValue(), DatabaseScreen.number(damage), distance), x + 6, by + 11, DIM);

        // Threat, 0–10.
        small(g, font, Component.translatable("tech.ucdm.hud.threat"), x + 6, by + 21, DIM);
        for (int i = 0; i < 10; i++) {
            int px = x + 50 + i * 9;
            g.fill(px, by + 21, px + 7, by + 26, i < specimen.danger() ? DatabaseScreen.threatColor(i) : 0xFF26323A);
        }
        boolean filed = TerminalItem.analysed(terminal).contains(specimen.id());
        small(g, font, Component.translatable(filed ? "tech.ucdm.hud.filed" : "tech.ucdm.hud.analysing"), x + 6, by + 32, filed ? 0xFF6BE07A : 0xFFFFD25A);
        if (filed) small(g, font, Component.translatable("tech.ucdm.hud.open"), x + 6, by + 40, 0xFF5E7C89);
    }

    private static void small(GuiGraphics g, Font font, Component text, int x, int y, int color) {
        g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(0.75F, 0.75F, 1);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }
}
