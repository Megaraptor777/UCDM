package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * The path a long creature has moved along, newest point first, so its body can lie where its chest passed instead of swinging
 * round as one stiff piece. Kept on both sides: the client bends the model along it and the server puts the hitboxes on it.
 * It begins as a straight line behind the creature, fixed in the world, and its corners smooth out little by little.
 */
public final class SerpentTrail {
    private static final double SPACING = 0.25, JUMP = 24, EASE = 0.1;
    private final List<Vec3> points = new ArrayList<>();
    private final double length;
    private Vec3 last;

    public SerpentTrail(double length) { this.length = length; }

    /** Once a tick, with where it stands and what is behind it; a jump farther than anything moves in a tick (a teleport) lays a new path. */
    public void record(Vec3 at, Vec3 back) {
        if (last == null || last.distanceToSqr(at) > JUMP * JUMP) {
            points.clear();
            for (double along = 1; along <= length + 1; along++) points.add(at.add(back.scale(along)));
        } else if (points.getFirst().distanceToSqr(last) > SPACING * SPACING && last.distanceToSqr(at) > 1e-6) points.addFirst(last);
        last = at;
        double walked = 0; Vec3 before = at;
        for (int i = 0; i < points.size(); i++) {
            Vec3 point = points.get(i);
            if (i + 1 < points.size()) points.set(i, point = point.lerp(before.lerp(points.get(i + 1), 0.5), EASE));
            walked += before.distanceTo(point); before = point;
            if (walked > length) { points.subList(i + 1, points.size()).clear(); break; }
        }
    }

    /** Forgets the path: the next record lays a new one, straight. */
    public void clear() { last = null; }

    /** The path as it is now, from {@code from} back; with nothing recorded, and past its oldest point, it goes on straight. */
    public Path path(Vec3 from, Vec3 back) { return new Path(from, back); }
    public final class Path {
        private final Vec3[] at;
        private final double[] walked;
        private final Vec3 on;

        private Path(Vec3 from, Vec3 back) {
            at = new Vec3[points.size() + 1]; walked = new double[at.length]; at[0] = from;
            for (int i = 1; i < at.length; i++) { at[i] = points.get(i - 1); walked[i] = walked[i - 1] + at[i].distanceTo(at[i - 1]); }
            Vec3 leg = at.length < 2 ? back : at[at.length - 1].subtract(at[Math.max(0, at.length - 5)]);
            on = leg.lengthSqr() < 1e-4 ? back : leg.normalize();
        }
        /** The point that many blocks back along the path. */
        public Vec3 at(double distance) {
            int last = at.length - 1;
            if (distance <= 0) return at[0];
            if (distance >= walked[last]) return at[last].add(on.scale(distance - walked[last]));
            int i = Arrays.binarySearch(walked, distance);
            if (i >= 0) return at[i];
            i = -i - 1;
            double leg = walked[i] - walked[i - 1];
            return leg < 1e-6 ? at[i] : at[i - 1].lerp(at[i], (distance - walked[i - 1]) / leg);
        }
        /** Where the body points there: toward the head, taken over a couple of blocks. */
        public Vec3 heading(double distance) {
            Vec3 way = at(Math.max(0, distance - 1.25)).subtract(at(distance + 1.25));
            return way.lengthSqr() < 1e-4 ? on.scale(-1) : way.normalize();
        }
        /** How steeply it climbs there toward the head, in radians; by the way walked, so where the path doubles back on itself it stays level. */
        public double slope(double distance) {
            double near = Math.max(0, distance - 1.25);
            return Math.asin(Math.clamp((at(near).y - at(distance + 1.25).y) / (distance + 1.25 - near), -1, 1));
        }
    }
}
