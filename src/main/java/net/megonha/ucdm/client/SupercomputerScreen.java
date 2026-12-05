package net.megonha.ucdm.client;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.block.SupercomputerBlockEntity;
import net.megonha.ucdm.block.SupercomputerPuzzles;
import net.megonha.ucdm.network.SupercomputerAnswerPayload;
import net.megonha.ucdm.network.SupercomputerScreenPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The supercomputer terminal, dressed like Nexus Drake: a dark violet-grey panel with white armour edges and neon
 * violet seams. It shows the current lock, a four-segment progress bar and the stored energy, and takes the answer in
 * a text box (Enter sends it). After the last lock it stops asking and types out the machine's confession instead.
 */
public class SupercomputerScreen extends Screen {
    private static final int PANEL = 0xF0171517, EDGE = 0xFFF4F2F6, SEAM = 0xFFBC00FF, DIM = 0xFF6E1496, TEXT = 0xFFECAAFF;
    private static final int W = 300, H = 170;
    private SupercomputerScreenPayload state;
    private EditBox input;
    private int ticks, feedbackTicks;
    private boolean granted;

    private SupercomputerScreen(SupercomputerScreenPayload state) { super(Component.translatable("block.ucdm.supercomputer")); this.state = state; }

    public static void receive(SupercomputerScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof SupercomputerScreen screen && screen.state.pos().equals(payload.pos())) screen.update(payload);
        else minecraft.setScreen(new SupercomputerScreen(payload));
    }

    private void update(SupercomputerScreenPayload payload) {
        boolean startsReveal = payload.reveal() && !state.reveal();
        granted = payload.stage() > state.stage();
        state = payload;
        feedbackTicks = 0;
        if (input != null) input.setValue("");
        if (startsReveal) { ticks = 0; rebuildWidgets(); }
    }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }

    @Override protected void init() {
        if (state.reveal()) { input = null; return; }
        input = new EditBox(font, left() + 14, top() + H - 32, W - 90, 18, Component.translatable("supercomputer.ucdm.answer"));
        input.setMaxLength(32);
        input.setTextColor(TEXT);
        addRenderableWidget(input);
        setInitialFocus(input);
        addRenderableWidget(Button.builder(Component.translatable("supercomputer.ucdm.send"), button -> send())
                .bounds(left() + W - 70, top() + H - 33, 56, 20).build());
    }

    private void send() {
        if (input == null || input.getValue().isBlank()) return;
        PacketDistributor.sendToServer(new SupercomputerAnswerPayload(state.pos(), input.getValue()));
        input.setValue("");
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (input != null && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) { send(); return true; }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public void tick() {
        ticks++;
        feedbackTicks++;
        // The confession closes itself a few seconds after its last line, as the machine breaks loose.
        if (state.reveal() && ticks > revealLength() + 60) onClose();
    }

    private int revealLength() {
        int total = 0;
        for (int i = 0; i < SupercomputerBlockEntity.REVEAL_LINES; i++) total += Component.translatable("supercomputer.ucdm.reveal." + i).getString().length();
        return total / 2 + SupercomputerBlockEntity.REVEAL_LINES * 8;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x90000000);
        int x = left(), y = top();
        graphics.fill(x - 2, y - 2, x + W + 2, y + H + 2, EDGE);                 // white armour rim
        graphics.fill(x, y, x + W, y + H, PANEL);
        graphics.fill(x, y + 18, x + W, y + 19, SEAM);                           // violet seam under the header
        graphics.fill(x + 6, y + H - 6, x + W - 6, y + H - 5, DIM);
        for (int i = 0; i < 4; i++) graphics.fill(x + W / 2 - 3 + (i % 2) * 4, y + 4 + (i / 2) * 4, x + W / 2 - 1 + (i % 2) * 4, y + 6 + (i / 2) * 4, SEAM);   // the core
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        int x = left(), y = top();
        graphics.drawString(font, Component.translatable("supercomputer.ucdm.header"), x + 8, y + 5, TEXT, false);
        Component lock = Component.translatable("supercomputer.ucdm.stage", Math.min(state.stage() + 1, SupercomputerPuzzles.STAGES), SupercomputerPuzzles.STAGES);
        graphics.drawString(font, lock, x + W - 8 - font.width(lock), y + 5, TEXT, false);
        // progress: one segment per lock
        for (int i = 0; i < SupercomputerPuzzles.STAGES; i++) {
            int sx = x + 10 + i * ((W - 20) / 4);
            graphics.fill(sx, y + 24, sx + (W - 20) / 4 - 4, y + 28, i < state.stage() ? SEAM : 0xFF3A2A44);
        }
        if (state.reveal()) { renderReveal(graphics, x, y); return; }
        int ty = y + 36;
        for (FormattedCharSequence line : font.split(state.prompt(), W - 24)) { graphics.drawString(font, line, x + 12, ty, 0xFFFFFFFF, false); ty += font.lineHeight + 2; }
        if (!state.feedback().getString().isEmpty() && feedbackTicks < 80) {
            graphics.drawString(font, state.feedback(), x + 12, y + H - 48, granted ? 0xFF66FFAA : 0xFFFF5566, false);
        }
        // energy readout
        float fill = Math.min(1F, state.energy() / (float) SupercomputerBlockEntity.CAPACITY);
        int bx = x + 12, by = y + H - 12, bw = W - 24;
        graphics.fill(bx, by, bx + bw, by + 3, 0xFF2A1F30);
        graphics.fill(bx, by, bx + (int) (bw * fill), by + 3, SEAM);
        int boot = bx + (int) (bw * SupercomputerBlockEntity.BOOT_ENERGY / (float) SupercomputerBlockEntity.CAPACITY);
        graphics.fill(boot, by - 1, boot + 1, by + 4, EDGE);
    }

    /** The confession, typed two characters a tick, flickering as the machine loses its shell. */
    private void renderReveal(GuiGraphics graphics, int x, int y) {
        int budget = ticks * 2, ty = y + 36;
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (int i = 0; i < SupercomputerBlockEntity.REVEAL_LINES && budget > 0; i++) {
            String text = Component.translatable("supercomputer.ucdm.reveal." + i).getString();
            String shown = text.substring(0, Math.min(text.length(), budget));
            budget -= text.length() + 16;
            lines.addAll(font.split(Component.literal(shown), W - 24));
        }
        for (FormattedCharSequence line : lines) {
            int jitter = ticks % 7 == 0 ? 1 : 0;
            graphics.drawString(font, line, x + 12 + jitter, ty, ticks % 11 == 0 ? 0xFFFFFFFF : TEXT, false);
            ty += font.lineHeight + 2;
        }
        if (ticks / 6 % 2 == 0) graphics.fill(x + 12, ty, x + 18, ty + 1, SEAM);
    }
}
