package net.megonha.ucdm.client;

import net.megonha.ucdm.network.ChallengeAnswerPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public class RustChallengeScreen extends Screen {
    private boolean answered;
    private final boolean gold;
    public RustChallengeScreen() { this(false); }
    public RustChallengeScreen(boolean gold) {
        super(Component.translatable(gold ? "screen.ucdm.gold_challenge" : "screen.ucdm.rust_challenge"));
        this.gold = gold;
    }

    @Override protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("gui.yes"), button -> answer(true))
                .bounds(width / 2 - 105, height / 2 + 20, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.no"), button -> answer(false))
                .bounds(width / 2 + 5, height / 2 + 20, 100, 20).build());
    }

    private void answer(boolean yes) {
        if (!answered) {
            if (gold) PacketDistributor.sendToServer(new net.megonha.ucdm.network.GoldChallengeAnswerPayload(yes));
            else PacketDistributor.sendToServer(new ChallengeAnswerPayload(yes));
        }
        answered = true;
        minecraft.setScreen(null);
    }

    @Override public void onClose() { answer(false); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Do not call Screen.renderBackground: the default blur can run after our labels.
        graphics.fill(0, 0, width, height, 0xA0000000);
        int left = Math.max(8, width / 2 - 180), right = Math.min(width - 8, width / 2 + 180);
        graphics.fill(left, height / 2 - 60, right, height / 2 + 60, 0xFF171310);
        int accent = gold ? 0xFFFFD56A : 0xFFD99B78;
        graphics.fill(left, height / 2 - 60, right, height / 2 - 58, accent);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        int textWidth = Math.min(320, width - 48);
        var lines = font.split(title, textWidth);
        int y = height / 2 - 35;
        for (var line : lines) {
            graphics.drawString(font, line, (width - font.width(line)) / 2, y, gold ? 0xFFFFE59A : 0xFFFFD9C2, true);
            y += font.lineHeight + 2;
        }
    }
}
