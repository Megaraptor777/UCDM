package net.megonha.ucdm.client;

import net.megonha.ucdm.network.PyrotitanShakePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Pyrotitan's tremors: the camera jolts, fading out over the tremor's length and with distance from where it struck. */
public final class CameraShake {
    private static float strength;
    private static long started, ends;
    private CameraShake() { }

    public static void receive(PyrotitanShakePayload payload) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;
        double distance = minecraft.player.position().distanceTo(payload.center());
        if (distance > payload.radius()) return;
        float felt = payload.strength() * (float) (1 - distance / payload.radius());
        long now = minecraft.level.getGameTime();
        if (now < ends && felt < strength) return;
        strength = felt; started = now; ends = now + payload.ticks();
    }
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        float time = level.getGameTime() + (float) event.getPartialTick();
        if (time >= ends) return;
        float fade = 1 - (time - started) / Math.max(1, ends - started), amount = strength * fade * fade * 2.5F;
        event.setPitch(event.getPitch() + Mth.sin(time * 2.9F) * amount);
        event.setYaw(event.getYaw() + Mth.sin(time * 2.3F + 1.3F) * amount * 0.7F);
        event.setRoll(event.getRoll() + Mth.sin(time * 3.7F + 0.4F) * amount * 0.6F);
    }
}
