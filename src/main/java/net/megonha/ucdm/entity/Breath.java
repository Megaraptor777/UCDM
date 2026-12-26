package net.megonha.ucdm.entity;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Monster Update VII: the breath attacks (a cone of fire or of freezing air, puffed every couple of ticks, that ignores
 * the victims' invulnerability frames) and swimming in lava faster than walking.
 */
public final class Breath {
    public enum Kind { FIRE, FROST }
    /** The cone's half-angle: 25 degrees. */
    public static final double CONE = Math.cos(Math.toRadians(25));
    private Breath() { }

    /**
     * One puff of breath from {@code mouth} along {@code direction}: every living thing within {@code range} blocks and
     * inside the cone, with no wall in between (but those {@code spared}), takes {@code damage}, whatever its invulnerability frames. Fire sets it
     * alight (and, if {@code igniteBlocks}, the ground where the breath lands); frost slows and freezes it.
     * Returns how many were hit.
     */
    public static int puff(LivingEntity source, Vec3 mouth, Vec3 direction, double range, float damage, Kind kind, Predicate<LivingEntity> spared, boolean igniteBlocks) {
        if (!(source.level() instanceof ServerLevel level)) return 0;
        Vec3 dir = direction.normalize();
        int hit = 0;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(mouth, mouth).inflate(range),
                e -> e != source && e.isAlive() && !spared.test(e) && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            Vec3 to = victim.position().add(0, victim.getBbHeight() * 0.5, 0).subtract(mouth);
            double distance = to.length();
            if (distance > range + victim.getBbWidth() * 0.5 || distance > 0.5 && to.scale(1 / distance).dot(dir) < CONE || walled(source, mouth, victim)) continue;
            victim.invulnerableTime = 0;
            boolean hurt = kind == Kind.FIRE ? victim.hurt(source.damageSources().mobAttack(source), damage) : victim.hurt(source.damageSources().freeze(), damage);
            if (kind == Kind.FIRE) victim.igniteForSeconds(5);
            else freeze(victim, 40);
            if (hurt) hit++;
        }
        // The breath itself: a stream of flames, or of snowflakes and cold mist, flowing out along the cone.
        ParticleOptions main = kind == Kind.FIRE ? ParticleTypes.FLAME : ParticleTypes.SNOWFLAKE;
        ParticleOptions extra = kind == Kind.FIRE ? ParticleTypes.SMOKE : ParticleTypes.CLOUD;
        for (int i = 0; i < 10; i++) {
            Vec3 v = dir.add((level.random.nextDouble() - 0.5) * 0.35, (level.random.nextDouble() - 0.5) * 0.35, (level.random.nextDouble() - 0.5) * 0.35);
            level.sendParticles(i % 4 == 0 ? extra : main, mouth.x, mouth.y, mouth.z, 0, v.x, v.y, v.z, range * 0.09);
        }
        if (kind == Kind.FIRE && igniteBlocks && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && level.random.nextInt(3) == 0) {
            Vec3 at = mouth.add(dir.scale(range * (0.5 + level.random.nextDouble() * 0.5)));
            for (int down = 0; down < 4; down++) {
                BlockPos pos = BlockPos.containing(at).below(down);
                if (level.getBlockState(pos).isAir() && BaseFireBlock.canBePlacedAt(level, pos, Direction.UP)) { level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos)); break; }
            }
        }
        return hit;
    }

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
