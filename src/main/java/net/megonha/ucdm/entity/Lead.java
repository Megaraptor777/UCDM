package net.megonha.ucdm.entity;

import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** How the prey of a boss is moving, measured from where it was (what a player tells the server about its own speed is no use), and where that takes it. */
final class Lead {
    /** Nobody is taken to run faster than this (blocks per tick), nor to go further than this before a skill gets there. */
    private static final double FASTEST = 0.6, FURTHEST = 8;
    private UUID whom;
    private Vec3 last, velocity = Vec3.ZERO;
    private int seen;
    void watch(LivingEntity target, int tick) {
        if (target == null) { whom = null; return; }
        Vec3 at = target.position();
        if (!target.getUUID().equals(whom) || seen != tick - 1) { whom = target.getUUID(); velocity = Vec3.ZERO; }
        else { Vec3 moved = at.subtract(last); velocity = moved.lengthSqr() > 9 ? Vec3.ZERO : velocity.lerp(moved, 0.4); }
        last = at; seen = tick;
    }
    /** Where the feet of that one will be in so many ticks, if it does not change its mind. */
    Vec3 in(LivingEntity target, double ticks) { return ahead(target, target.getUUID().equals(whom) ? velocity : Vec3.ZERO, ticks); }
    static Vec3 ahead(LivingEntity target, Vec3 velocity, double ticks) {
        Vec3 way = velocity.multiply(1, 0, 1); double speed = way.length();
        if (speed < 0.03) return target.position();
        way = way.scale(Math.min(Math.min(speed, FASTEST) * ticks, FURTHEST) / speed);
        Vec3 from = target.position().add(0, Math.min(1, target.getBbHeight() / 2), 0);
        var wall = target.level().clip(new ClipContext(from, from.add(way), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target));
        return wall.getType() == HitResult.Type.MISS ? target.position().add(way) : new Vec3(wall.getLocation().x, target.getY(), wall.getLocation().z);
    }
}
