package net.megonha.ucdm.client;

import com.mojang.blaze3d.shaders.FogShape;
import net.megonha.ucdm.entity.MonsterUpdate7;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** With the salamander's gift, lava is a glowing haze to look through, not a wall before one's eyes. */
public final class SalamanderSight {
    private SalamanderSight() { }
    /** How far it sees in it, in blocks. */
    private static final float FAR = 44;
    private static boolean sees(ViewportEvent event) { return event.getCamera().getFluidInCamera() == FogType.LAVA && event.getCamera().getEntity() instanceof LivingEntity eyes && eyes.hasEffect(MonsterUpdate7.SALAMANDER); }
    public static void fog(ViewportEvent.RenderFog event) {
        if (!sees(event)) return;
        event.setNearPlaneDistance(2); event.setFarPlaneDistance(FAR); event.setFogShape(FogShape.SPHERE); event.setCanceled(true);
    }
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (!sees(event)) return;
        event.setRed(0.55F); event.setGreen(0.16F); event.setBlue(0.05F);
    }
}
