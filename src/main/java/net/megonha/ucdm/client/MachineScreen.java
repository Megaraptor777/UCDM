package net.megonha.ucdm.client;

import net.megonha.ucdm.tech.EnergyBuffer;
import net.megonha.ucdm.tech.GeneratorBlockEntity;
import net.megonha.ucdm.tech.MachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/**
 * The panel of a UCDM machine, drawn in code: a steel plate with an energy gauge on the left, what the machine is doing
 * on the right and its slots: fuel (combustion generator), charger (battery), ore in, dust out (crusher), or four
 * ingredients in and an ingot out (tungsten compressor, nuclear combiner), each empty input slot showing a faint
 * picture of what goes there; the nuclear generator's fuel burns down in green.
 */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final int PLATE = 0xFFC6CCD2, PLATE_DARK = 0xFF8A949E, PLATE_LIGHT = 0xFFEEF1F4, SLOT = 0xFF8B8B8B, INK = 0xFF2E3740;
    public static final int GAUGE_X = 12, GAUGE_Y = 17, GAUGE_W = 14, GAUGE_H = 48;   // ends above the "Inventory" label

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176; imageHeight = 166;
        inventoryLabelY = imageHeight - 94;
    }

    @Override protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, PLATE_DARK);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, PLATE);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + 2, PLATE_LIGHT);
        for (int[] rivet : new int[][]{{4, 4}, {imageWidth - 7, 4}}) g.fill(x + rivet[0], y + rivet[1], x + rivet[0] + 3, y + rivet[1] + 3, PLATE_DARK);
        // Energy gauge.
        int gx = x + GAUGE_X, gy = y + GAUGE_Y, capacity = Math.max(1, menu.capacity());
        g.fill(gx - 1, gy - 1, gx + GAUGE_W + 1, gy + GAUGE_H + 1, 0xFF373F47);
        g.fill(gx, gy, gx + GAUGE_W, gy + GAUGE_H, 0xFF1A1F24);
        int filled = Math.round(GAUGE_H * Mth.clamp((float) menu.energy() / capacity, 0, 1));
        g.fillGradient(gx, gy + GAUGE_H - filled, gx + GAUGE_W, gy + GAUGE_H, 0xFF6FF2FF, 0xFF1C8FB8);
        for (int i = 1; i < 8; i++) g.fill(gx, gy + i * GAUGE_H / 8, gx + GAUGE_W, gy + i * GAUGE_H / 8 + 1, 0x40000000);
        // Slots.
        if (menu.kind() == MachineMenu.Kind.CRUSHER) {
            slot(g, x + MachineMenu.CRUSHER_IN_X, y + MachineMenu.SLOT_Y);
            slot(g, x + MachineMenu.CRUSHER_OUT_X, y + MachineMenu.SLOT_Y);
            // Progress: an arrow-shaped bar between ore and dust.
            int ax = x + MachineMenu.ARROW_X, ay = y + MachineMenu.SLOT_Y + 4;
            g.fill(ax - 1, ay - 1, ax + MachineMenu.ARROW_W + 1, ay + 9, 0xFF373F47);
            g.fill(ax, ay, ax + MachineMenu.ARROW_W, ay + 8, 0xFF1A1F24);
            if (menu.second() > 0 && menu.first() > 0) {
                int done = Math.max(1, Math.round((float) MachineMenu.ARROW_W * menu.first() / menu.second()));
                g.fillGradient(ax, ay, ax + done, ay + 8, 0xFFB8F5C8, 0xFF3FAE5C);
            }
            for (int i = 0; i < 4; i++) g.fill(ax + MachineMenu.ARROW_W + 1, ay + i, ax + MachineMenu.ARROW_W + 2 + i, ay + 8 - i, 0xFF373F47);   // the tip
        } else if (menu.kind().press()) {
            var press = net.megonha.ucdm.tech.PressBlockEntity.Press.of(menu.kind());
            for (int i = 0; i < 4; i++) {
                int sx = x + MachineMenu.COMPRESSOR_IN_X + i * 18;
                slot(g, sx, y + MachineMenu.SLOT_Y);
                if (menu.getSlot(i).getItem().isEmpty()) {   // a ghost of the metal that goes there
                    g.renderFakeItem(new net.minecraft.world.item.ItemStack(press.inputs.get(i).get()), sx, y + MachineMenu.SLOT_Y);
                    g.pose().pushPose(); g.pose().translate(0, 0, 200);
                    g.fill(sx, y + MachineMenu.SLOT_Y, sx + 16, y + MachineMenu.SLOT_Y + 16, 0xA08B8B8B);
                    g.pose().popPose();
                }
            }
            slot(g, x + MachineMenu.COMPRESSOR_OUT_X, y + MachineMenu.SLOT_Y);
            int ax = x + MachineMenu.COMPRESSOR_ARROW_X, ay = y + MachineMenu.SLOT_Y + 4, aw = MachineMenu.COMPRESSOR_ARROW_W;
            g.fill(ax - 1, ay - 1, ax + aw + 1, ay + 9, 0xFF373F47);
            g.fill(ax, ay, ax + aw, ay + 8, 0xFF1A1F24);
            if (menu.second() > 0 && menu.first() > 0) {
                int done = Math.max(1, Math.round((float) aw * menu.first() / menu.second()));
                g.fillGradient(ax, ay, ax + done, ay + 8, 0xFFE8EEF4, 0xFF7C8894);
            }
            for (int i = 0; i < 4; i++) g.fill(ax + aw + 1, ay + i, ax + aw + 2 + i, ay + 8 - i, 0xFF373F47);
        } else if (menu.kind() == MachineMenu.Kind.REACTOR) {
            for (int i = 0; i < net.megonha.ucdm.tech.ReactorBlockEntity.INPUTS; i++) {
                int sx = x + MachineMenu.REACTOR_IN_X + i * 18;
                slot(g, sx, y + MachineMenu.SLOT_Y);
                if (menu.getSlot(i).getItem().isEmpty()) {
                    g.renderFakeItem(new net.minecraft.world.item.ItemStack(net.megonha.ucdm.tech.ReactorBlockEntity.INGREDIENTS.get(i).get()), sx, y + MachineMenu.SLOT_Y);
                    g.pose().pushPose(); g.pose().translate(0, 0, 200);
                    g.fill(sx, y + MachineMenu.SLOT_Y, sx + 16, y + MachineMenu.SLOT_Y + 16, 0xA08B8B8B);
                    g.pose().popPose();
                }
            }
            slot(g, x + MachineMenu.REACTOR_OUT_X, y + MachineMenu.SLOT_Y);
            int ax = x + MachineMenu.REACTOR_ARROW_X, ay = y + MachineMenu.SLOT_Y + 4, aw = MachineMenu.REACTOR_ARROW_W;
            g.fill(ax - 1, ay - 1, ax + aw + 1, ay + 9, 0xFF373F47);
            g.fill(ax, ay, ax + aw, ay + 8, 0xFF1A1F24);
            if (menu.second() > 0 && menu.first() > 0) {
                int done = Math.max(1, Math.round((float) aw * menu.first() / menu.second()));
                g.fillGradient(ax, ay, ax + done, ay + 8, 0xFFB8FF9A, 0xFF2E9A2C);
            }
            for (int i = 0; i < 4; i++) g.fill(ax + aw + 1, ay + i, ax + aw + 2 + i, ay + 8 - i, 0xFF373F47);
            // The waste container: its slot, framed in hazard yellow (red and blinking in a meltdown), and a fill bar.
            int wx = x + MachineMenu.REACTOR_WASTE_X, wy = y + MachineMenu.REACTOR_WASTE_Y;
            boolean alarm = menu.meltdown() > 0 && (System.currentTimeMillis() / 250) % 2 == 0;
            g.fill(wx - 3, wy - 3, wx + 19, wy + 19, alarm ? 0xFFE8301E : 0xFFE8C21E);
            g.fill(wx - 2, wy - 2, wx + 18, wy + 18, 0xFF2A2A2A);
            slot(g, wx, wy);
            int bar = 16, full = Math.round(bar * Mth.clamp(menu.waste() / (float) net.megonha.ucdm.tech.ReactorBlockEntity.WASTE_LIMIT, 0, 1));
            g.fill(wx - 7, wy - 1, wx - 3, wy + 17, 0xFF373F47);
            g.fill(wx - 6, wy, wx - 4, wy + 16, 0xFF1A1F24);
            if (full > 0) g.fillGradient(wx - 6, wy + 16 - full, wx - 4, wy + 16, 0xFFFFE07A, menu.waste() * 4 >= net.megonha.ucdm.tech.ReactorBlockEntity.WASTE_LIMIT * 3 ? 0xFFE8301E : 0xFF7FD21E);
        } else if (menu.kind().slot()) slot(g, x + MachineMenu.SLOT_X, y + MachineMenu.SLOT_Y);
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) slot(g, x + 8 + col * 18, y + 84 + row * 18);
        for (int col = 0; col < 9; col++) slot(g, x + 8 + col * 18, y + 142);
        // Fuel left, as a flame that burns down beside the fuel slot (clear of the text above and the labels below).
        if (menu.kind() == MachineMenu.Kind.COMBUSTION || menu.kind() == MachineMenu.Kind.NUCLEAR) {
            int fx = x + MachineMenu.SLOT_X - 14, fy = y + MachineMenu.SLOT_Y;
            g.fill(fx - 1, fy - 1, fx + 9, fy + 17, 0xFF373F47);
            g.fill(fx, fy, fx + 8, fy + 16, 0xFF1A1F24);
            if (menu.second() > 0) {
                int flame = Math.max(1, Math.round(16F * menu.first() / menu.second()));
                if (menu.kind() == MachineMenu.Kind.NUCLEAR) g.fillGradient(fx, fy + 16 - flame, fx + 8, fy + 16, 0xFFE8FF9A, 0xFF58D21E);   // fission glows green
                else g.fillGradient(fx, fy + 16 - flame, fx + 8, fy + 16, 0xFFFFE07A, 0xFFE8541E);
            }
        }
    }
    private static void slot(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
        g.fill(x, y, x + 17, y + 17, 0xFFFFFFFF);
        g.fill(x, y, x + 16, y + 16, SLOT);
    }

    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, INK, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, INK, false);
        int tx = 34, ty = 20;
        line(g, Component.translatable("tech.ucdm.energy", EnergyBuffer.format(menu.energy()), EnergyBuffer.format(menu.capacity())), tx, ty);
        switch (menu.kind()) {
            case BATTERY -> {
                line(g, Component.translatable("tech.ucdm.machine.in", menu.first()), tx, ty + 10);
                line(g, Component.translatable("tech.ucdm.machine.out", menu.second()), tx, ty + 18);
                small(g, Component.translatable("tech.ucdm.machine.charger"), MachineMenu.SLOT_X + 20, MachineMenu.SLOT_Y + 5);
            }
            case COMBUSTION -> {
                line(g, menu.rate() > 0 ? Component.translatable("tech.ucdm.machine.making", menu.rate()) : Component.translatable("tech.ucdm.machine.idle"), tx, ty + 10);
                small(g, Component.translatable("tech.ucdm.machine.fuel"), MachineMenu.SLOT_X + 20, MachineMenu.SLOT_Y + 5);
            }
            case GEOTHERMAL -> {
                line(g, menu.rate() > 0 ? Component.translatable("tech.ucdm.machine.making", menu.rate()) : Component.translatable("tech.ucdm.machine.idle"), tx, ty + 10);
                small(g, Component.translatable("tech.ucdm.machine.geothermal_hint", GeneratorBlockEntity.LAVA_RATE, GeneratorBlockEntity.HEAT_RATE), tx, ty + 22);
            }
            case FUSION -> {
                line(g, Component.translatable("tech.ucdm.machine.making", menu.rate()), tx, ty + 10);
                small(g, Component.translatable("tech.ucdm.machine.fusion_hint"), tx, ty + 22);
            }
            case CRUSHER -> line(g, menu.rate() > 0 ? Component.translatable("tech.ucdm.machine.crushing", menu.rate())
                    : Component.translatable(menu.energy() < net.megonha.ucdm.tech.CrusherBlockEntity.USAGE ? "tech.ucdm.machine.no_power" : "tech.ucdm.machine.idle"), tx, ty + 10);
            case COMPRESSOR, COMBINER, TRANSFORMER -> {
                var press = net.megonha.ucdm.tech.PressBlockEntity.Press.of(menu.kind());
                String doing = switch (menu.kind()) { case COMPRESSOR -> "compressing"; case TRANSFORMER -> "transforming"; default -> "combining"; };
                String hint = switch (menu.kind()) { case COMPRESSOR -> "compressor_hint"; case TRANSFORMER -> "transformer_hint"; default -> "combiner_hint"; };
                line(g, menu.rate() > 0 ? Component.translatable("tech.ucdm.machine." + doing, menu.rate())
                        : Component.translatable(menu.energy() < press.usage ? "tech.ucdm.machine.no_power" : "tech.ucdm.machine." + hint), tx, ty + 10);
            }
            case REACTOR -> {
                Component status;
                if (menu.meltdown() > 0) status = Component.translatable("tech.ucdm.reactor.meltdown", (menu.meltdown() + 19) / 20).withStyle(net.minecraft.ChatFormatting.DARK_RED);
                else if (menu.rate() > 0) status = Component.translatable("tech.ucdm.reactor.fusing", menu.rate());
                else status = Component.translatable(menu.energy() < net.megonha.ucdm.tech.ReactorBlockEntity.USAGE ? "tech.ucdm.machine.no_power" : "tech.ucdm.reactor.hint");
                line(g, status, tx, ty + 8);
                line(g, Component.translatable("tech.ucdm.reactor.waste", menu.waste(), net.megonha.ucdm.tech.ReactorBlockEntity.WASTE_LIMIT), tx, ty + 15);
            }
            case NUCLEAR -> {
                line(g, menu.rate() > 0 ? Component.translatable("tech.ucdm.machine.making", menu.rate()) : Component.translatable("tech.ucdm.machine.idle"), tx, ty + 10);
                small(g, Component.translatable("tech.ucdm.machine.nuclear_fuel"), MachineMenu.SLOT_X + 20, MachineMenu.SLOT_Y + 5);
            }
        }
    }
    /** A status line at 80% size, shrunk further if it would run past the panel's right edge (long ingredient lists). */
    private void line(GuiGraphics g, Component text, int x, int y) {
        int right = menu.kind() == MachineMenu.Kind.REACTOR ? MachineMenu.REACTOR_WASTE_X - 12 : imageWidth - 6;   // clear of the waste container
        float scale = Math.min(0.8F, (right - x) / (float) Math.max(1, font.width(text)));
        g.pose().pushPose(); g.pose().translate(x, y + (0.8F - scale) * 4, 0); g.pose().scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, INK, false);
        g.pose().popPose();
    }
    private void small(GuiGraphics g, Component text, int x, int y) {
        g.pose().pushPose(); g.pose().translate(x, y, 0); g.pose().scale(0.7F, 0.7F, 1);
        int row = 0;
        for (var part : font.split(text, 190)) g.drawString(font, part, 0, row++ * 10, 0xFF4E5964, false);
        g.pose().popPose();
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + GAUGE_X && mouseX < leftPos + GAUGE_X + GAUGE_W && mouseY >= topPos + GAUGE_Y && mouseY < topPos + GAUGE_Y + GAUGE_H)
            g.renderTooltip(font, Component.translatable("tech.ucdm.energy", EnergyBuffer.format(menu.energy()), EnergyBuffer.format(menu.capacity())), mouseX, mouseY);
    }
}
