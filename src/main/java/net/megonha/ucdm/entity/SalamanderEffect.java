package net.megonha.ucdm.entity;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The salamander's gift, brewed with a Boongalong's pink scale: whoever has it swims in lava as others do in water, where they look, and
 * sees through it (see {@link net.megonha.ucdm.client.SalamanderSight}). It does not keep them from burning: that takes Fire Resistance.
 */
public class SalamanderEffect extends MobEffect {
    /** How hard it swims, and how fast it rises and dives. */
    private static final double STROKE = 0.085, RISE = 0.055;
    public SalamanderEffect() { super(MobEffectCategory.BENEFICIAL, 0xFF4A86); }

    /** On both sides, as players move on their own: its strokes, over the crawl that lava allows. */
    static void swim(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        if (!player.isInLava() || !player.hasEffect(MonsterUpdate7.SALAMANDER) || player.getAbilities().flying || player.isSpectator() || player.isPassenger()) return;
        Vec3 look = player.getLookAngle(), ahead = Vec3.directionFromRotation(0, player.getYRot()), left = ahead.yRot((float) Math.PI / 2);
        boolean dives = Math.abs(look.y) > 0.35;   // looking ahead, it keeps its depth
        Vec3 way = (dives ? look : ahead).scale(player.zza).add(left.scale(player.xxa));
        if (way.lengthSqr() > 1) way = way.normalize();
        double up = player.isShiftKeyDown() ? -RISE : 0;
        if (way.lengthSqr() < 1e-6 && up == 0) return;
        player.setDeltaMovement(player.getDeltaMovement().add(way.scale(player.isSprinting() ? STROKE * 1.35 : STROKE)).add(0, up, 0));
        player.fallDistance = 0;
    }
}
