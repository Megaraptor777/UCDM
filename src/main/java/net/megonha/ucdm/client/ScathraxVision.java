package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.ScathraxEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Scathrax's Panic, as whoever suffers it feels it: their own heart, faster and closer to the edges of their sight the more they run. */
public final class ScathraxVision {
    private static float fear, fearO, felt, feltO, beat, beatO;
    private ScathraxVision() { }

    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance(); var player = minecraft.player; fearO = fear; feltO = felt; beatO = beat;
        if (minecraft.level == null || player == null) { fear = fearO = felt = feltO = beat = beatO = 0; return; }
        if (minecraft.isPaused()) return;
        float now = -1; if (player.isAlive() && !player.isSpectator()) for (ScathraxEntity scathrax : minecraft.level.getEntitiesOfClass(ScathraxEntity.class, player.getBoundingBox().inflate(64), scathrax -> scathrax.isAlive() && scathrax.frightens(player))) now = Math.max(now, scathrax.fear());
        felt = Mth.approach(felt, now >= 0 ? 1 : 0, 0.15F); fear = Mth.lerp(0.4F, fear, Math.max(0, now)); if (now < 0) { beat = beatO = 0; return; }
        beat += 0.045F + 0.11F * fear;   // from under one beat a second to three
        if (beat >= 1) { beat -= 1; beatO -= 1; player.playSound(SoundEvents.WARDEN_HEARTBEAT, 0.7F + 0.8F * fear, 0.85F + 0.6F * fear); }
    }
    public static void overlay(GuiGraphics graphics, DeltaTracker delta) {
        float partial = delta.getGameTimeDeltaPartialTick(false), on = Mth.lerp(partial, feltO, felt); if (on <= 0) return;
        float much = Mth.lerp(partial, fearO, fear), pulse = (float) Math.exp(-5 * Mth.positiveModulo(Mth.lerp(partial, beatO, beat), 1)), k = on * (0.18F + 0.5F * much) * (0.65F + 0.35F * pulse);
        int w = graphics.guiWidth(), h = graphics.guiHeight(), edge = Math.round(h * (0.16F + 0.14F * much)), full = (int) (225 * k) << 24 | 0x7A0010, none = 0x7A0010;
        graphics.fillGradient(0, 0, w, edge, full, none); graphics.fillGradient(0, h - edge, w, h, none, full);
        for (int i = 0; i < 20; i++) { int x = i * edge / 20, next = (i + 1) * edge / 20, colour = (int) (225 * k * (1 - i / 20F)) << 24 | 0x7A0010; graphics.fill(x, 0, next, h, colour); graphics.fill(w - next, 0, w - x, h, colour); }
        // how near it is to giving out: a line under the crosshair, with a heart that beats at its end
        int half = 30, y = h / 2 + 22, x = w / 2 - half, shown = Math.round(half * 2 * much), alpha = (int) (220 * on) << 24;
        graphics.fill(x - 1, y - 1, x + half * 2 + 1, y + 3, (int) (130 * on) << 24 | 0x100004); graphics.fill(x, y, x + shown, y + 2, alpha | (much > 0.7F ? 0xFF4038 : 0xC01426));
        int size = pulse > 0.45F ? 2 : 1, hx = w / 2 - half - 9, hy = y + 1;   // two lobes and a point
        for (int row = -2 - size; row <= 3 + size; row++) { float v = row / (3F + size); int wide = row < 0 ? 2 + size : Math.round((1 - v) * (3 + size)); graphics.fill(hx - wide, hy + row, hx + wide, hy + row + 1, alpha | 0xE0202E); if (row == -2 - size) graphics.fill(hx - 1, hy + row, hx + 1, hy + row + 1, (int) (220 * on) << 24 | 0x500008); }
    }
}
