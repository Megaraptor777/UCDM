package net.megonha.ucdm.client;

import net.megonha.ucdm.UCDM;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/** What Xal'thurion does inside the player's own head: under Mind Control every step goes the other way, and with Terror something walks behind. */
public final class XalthurionMind {
    private XalthurionMind() { }
    private static int steps, next = 30;
    private static double behind = 9;

    public static void input(MovementInputUpdateEvent event) {
        if (!event.getEntity().hasEffect(UCDM.MIND_CONTROL)) return;
        Input input = event.getInput(); boolean up = input.up, left = input.left;
        input.forwardImpulse *= -1; input.leftImpulse *= -1; input.up = input.down; input.down = up; input.left = input.right; input.right = left;
    }
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance(); var player = minecraft.player;
        if (player == null || minecraft.isPaused()) return;
        if (!player.hasEffect(UCDM.TERROR)) { steps = 0; next = 30; behind = 9; return; }
        if (--next > 0) return;
        var random = player.getRandom(); Vec3 back = player.position().subtract(Vec3.directionFromRotation(0, player.getYRot() + random.nextInt(50) - 25).scale(behind));
        player.level().playLocalSound(back.x, back.y, back.z, SoundEvents.RAVAGER_STEP, SoundSource.HOSTILE, 1.1F, 0.5F + random.nextFloat() * 0.08F, false);
        if (++steps % 5 == 0) { behind = 9; next = 40 + random.nextInt(50); if (random.nextInt(3) == 0) player.level().playLocalSound(back.x, back.y + 6, back.z, UCDM.XALTHURION_LAUGH.get(), SoundSource.HOSTILE, 0.5F, 0.8F, false); }
        else { behind = Mth.clamp(behind - 1.6, 2, 9); next = 9; }   // closer and closer, and then nothing
    }
}
