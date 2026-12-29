package net.megonha.ucdm.client;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.network.PyrotitanShakePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The tremors of the big ones, their steps, their roars and their blows: the camera jolts, fading out over the tremor's length and
 * with distance from where it struck. Those that come together add up. The game's own "Distortion Effects" option turns them down.
 */
public final class CameraShake {
    /** No tremor turns the camera further than this, in degrees. */
    private static final float MOST = 14;
    private record Jolt(float degrees, long started, int ticks) { }
    private static final List<Jolt> JOLTS = new ArrayList<>();
    private static ClientLevel where;
    private CameraShake() { }

    public static void receive(PyrotitanShakePayload payload) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;
        float degrees = payload.degrees(minecraft.player.position().distanceTo(payload.center()));
        if (degrees <= 0) return;
        if (where != minecraft.level) { JOLTS.clear(); where = minecraft.level; }   // another world, another clock
        JOLTS.add(new Jolt(degrees, where.getGameTime(), Math.max(12, payload.ticks())));
        if (JOLTS.size() > 16) JOLTS.remove(0);
    }
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (JOLTS.isEmpty()) return;
        var minecraft = Minecraft.getInstance(); var level = minecraft.level;
        if (level == null || level != where) { JOLTS.clear(); return; }
        long now = level.getGameTime(); float partial = (float) event.getPartialTick(), sum = 0;
        JOLTS.removeIf(jolt -> now - jolt.started >= jolt.ticks || now < jolt.started - 40);
        for (Jolt jolt : JOLTS) {
            float left = Mth.clamp(1 - (now - jolt.started + partial) / jolt.ticks, 0, 1), degrees = jolt.degrees * left * Mth.sqrt(left);
            sum += degrees * degrees;
        }
        float amount = Math.min(MOST, Mth.sqrt(sum)) * minecraft.options.screenEffectScale().get().floatValue();
        if (amount < 0.01F) return;
        float time = now % 24000 + partial;   // (a float cannot tell the frames of an old world apart)
        event.setPitch(event.getPitch() + (0.75F * Mth.sin(time * 2.1F) + 0.25F * Mth.sin(time * 3.7F + 1)) * amount);
        event.setYaw(event.getYaw() + Mth.sin(time * 1.7F + 1.3F) * amount * 0.6F);
        event.setRoll(event.getRoll() + Mth.sin(time * 2.6F + 0.4F) * amount * 0.6F);
    }
}
