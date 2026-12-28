package net.megonha.ucdm.entity;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What the creatures that breathe fire or ice share: what a wall shelters, what the cold does, and swimming in lava faster than walking. */
public final class Breath {
    private Breath() { }

    /** Whether blocks stand between that mouth and all of the victim: its feet, its middle and its head. */
    static boolean walled(LivingEntity source, Vec3 mouth, LivingEntity victim) {
        for (double part : new double[]{0.5, 0.9, 0.1}) {
            Vec3 at = victim.position().add(0, victim.getBbHeight() * part, 0);
            if (source.level().clip(new ClipContext(mouth, at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source)).getType() == HitResult.Type.MISS) return false;
        }
        return true;
    }

    /** Chilled to the bone: slowed, and frozen over for a while (the frost hurts on its own while it lasts). */
    public static void freeze(LivingEntity victim, int ticks) {
        if (!victim.canFreeze()) return;
        victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze() + 160, Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze()) + ticks));
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
    }

    /**
     * Swimming in lava faster than walking: the ground movement formula applied in lava, sped up by {@code boost}, with
     * the move control's vertical input to rise and dive (and a gentle float when idle).
     */
    public static void lavaSwim(LivingEntity mob, Vec3 input, float boost) {
        mob.moveRelative(mob.getSpeed() * 1.327F * boost, input);
        mob.move(MoverType.SELF, mob.getDeltaMovement());
        Vec3 v = mob.getDeltaMovement();
        double vy = input.y != 0 ? v.y : v.y + 0.01;
        mob.setDeltaMovement(v.x * 0.546, vy * 0.8, v.z * 0.546);
    }
}
