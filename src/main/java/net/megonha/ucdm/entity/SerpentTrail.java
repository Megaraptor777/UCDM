package net.megonha.ucdm.entity;

import java.util.ArrayDeque;
import net.minecraft.world.phys.Vec3;

/**
 * The path a long creature has flown, newest point first, so its body can pass where its chest passed instead of swinging
 * round as one stiff piece. Kept on both sides: the client bends the model along it and the server puts the hitboxes on it.
 */
public final class SerpentTrail {
    private static final double SPACING = 0.25, JUMP = 24;
    private final ArrayDeque<Vec3> points = new ArrayDeque<>();
    private final double length;
    private Vec3 last;

    public SerpentTrail(double length) { this.length = length; }

    /** Once a tick, with where it stands; a jump farther than anything flies in a tick (a teleport) starts a new path. */
    public void record(Vec3 at) {
        if (last != null && last.distanceToSqr(at) > JUMP * JUMP) points.clear();
        else if (last != null && (points.isEmpty() || points.peekFirst().distanceToSqr(last) > SPACING * SPACING)) points.addFirst(last);
        last = at;
        while (points.size() > length / SPACING) points.removeLast();
    }
    /** The points {@code start}, {@code start + step}... blocks behind {@code from}; past the oldest one the path goes on straight along {@code back}. */
    public Vec3[] behind(Vec3 from, Vec3 back, double start, double step, int count) {
        Vec3[] out = new Vec3[count];
        double next = start, walked = 0;
        int found = 0;
        Vec3 at = from;
        for (Vec3 point : points) {
            double leg = at.distanceTo(point);
            while (found < count && next <= walked + leg) { out[found++] = leg < 1e-6 ? point : at.lerp(point, (next - walked) / leg); next += step; }
            if (found == count) return out;
            walked += leg; at = point;
        }
        for (; found < count; next += step) out[found++] = at.add(back.scale(next - walked));
        return out;
    }
}
