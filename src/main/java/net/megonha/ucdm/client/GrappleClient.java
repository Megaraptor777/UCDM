package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.GrappleHookEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The grappling hook's rope, in the game of the player who threw it (where that player's movement is decided): the rope
 * never lets the player get further from the hook than its length, so falling turns into swinging; holding jump reels
 * the rope in. Fall damage is reset while hanging.
 */
public final class GrappleClient {
    public static final double REEL = 0.35, REINFORCED_REEL = 0.5, MIN_ROPE = 1.5, PULL = 0.4;
    private GrappleClient() { }

    public static void hang(GrappleHookEntity hook) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || hook.getOwner() != player) return;
        Vec3 anchor = hook.position(), body = player.position().add(0, player.getBbHeight() * 0.6, 0);
        if (hook.ropeLength <= 0) hook.ropeLength = body.distanceTo(anchor);
        if (player.input.jumping) hook.ropeLength = Math.max(MIN_ROPE, hook.ropeLength - (hook.isReinforced() ? REINFORCED_REEL : REEL));
        player.resetFallDistance();
        Vec3 offset = body.subtract(anchor);
        double distance = offset.length();
        if (distance <= hook.ropeLength || distance < 1e-3) return;
        // Taut: nothing moving away from the hook survives, and the stretch is pulled back in (that is the swing).
        Vec3 out = offset.scale(1 / distance), velocity = player.getDeltaMovement();
        double away = velocity.dot(out);
        if (away > 0) velocity = velocity.subtract(out.scale(away));
        velocity = velocity.subtract(out.scale(Math.min(distance - hook.ropeLength, 1.0) * PULL));
        player.setDeltaMovement(velocity);
    }
}
