package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The part of a serpent that lies on the ground. Its creature leaves a trail as it goes, and every segment lies on it, so each one
 * passes just where the one before it did: around corners, up and down steps. The trail waves from side to side, narrower where there is
 * no room, and the wave stays in place on the ground while the body slides along it. Both sides work it out for themselves.
 */
public final class SerpentBody {
    /** Blocks between two points of the trail, along one wave of it, to each side, and between two samples of it. */
    private static final double STEP = 0.2, WAVE = 5.3, WIDE = 0.95, FINE = 0.1;
    /** How far the ground part may point away from straight behind, in degrees. */
    private static final float TWIST = 75;

    private static final class Point {
        double x, y, z, room; final double way; boolean loose;
        Point(double x, double y, double z, double way, double room, boolean loose) { this.x = x; this.y = y; this.z = z; this.way = way; this.room = room; this.loose = loose; }
    }
    private final double front;
    private final double[] lengths;
    /** The trail, from the newest point to the oldest. */
    private final List<Point> trail = new ArrayList<>();
    private Vec3[] joints, before;
    private double way, drift, reach;

    /** @param front how far behind the creature's middle the first joint is; @param lengths of the segments, in blocks. */
    public SerpentBody(double front, double... lengths) {
        this.front = front; this.lengths = lengths; reach = front + 1.5;
        for (double length : lengths) reach += length;
    }

    /** Where the joints are, on the ground (the front of each segment and the end of the tail), from the creature's feet; null before its first tick. */
    public Vec3[] joints(float partial) {
        if (joints == null) return null;
        Vec3[] out = new Vec3[joints.length];
        for (int i = 0; i < out.length; i++) out[i] = before[i].lerp(joints[i], partial);
        return out;
    }
    /** That joint now, in the world. */
    Vec3 joint(double at) {
        int i = Mth.clamp((int) at, 0, joints.length - 2);
        return joints[i].lerp(joints[i + 1], at - i);
    }
    boolean ready() { return joints != null; }
    /** How far along a wave it is, from 0 to 1, for what sways with it. */
    public float waves() { return (float) Mth.positiveModulo((way + drift) / WAVE, 1); }

    /** The same body, straight behind on level ground, as (right, up, ahead) of the creature: for pictures of one that is in no world. */
    public Vec3[] picture() {
        double[] x = new double[(int) (reach / FINE) + 1], z = new double[x.length];
        for (int i = 0; i < x.length; i++) { double s = i * FINE; x[i] = WIDE * ramp(s) * Math.sin(Mth.TWO_PI * (0.1 - s / WAVE)); z[i] = -s; }
        return march(x, new double[x.length], z);
    }
    private static double ramp(double s) { double t = Mth.clamp((s - 0.4) / 1.8, 0, 1); return t * t * (3 - 2 * t); }

    void tick(LivingEntity owner) {
        Level level = owner.level(); Vec3 at = owner.position(); boolean wet = owner.isInWater();
        Point last = trail.isEmpty() ? null : trail.getFirst();
        boolean slid = false; double moved = last == null ? 0 : Math.hypot(at.x - last.x, at.z - last.z);
        if (last == null || at.distanceToSqr(last.x, last.y, last.z) > 9) { straight(owner, level, at); last = trail.getFirst(); moved = 0; }
        // pushed back, or backing off: it slides back along its trail
        if (moved > 0.03 && trail.size() > 6) {
            double bx = trail.get(5).x - last.x, bz = trail.get(5).z - last.z, far = Math.hypot(bx, bz), yaw = owner.yBodyRot * Mth.DEG_TO_RAD, mx = at.x - last.x, mz = at.z - last.z;
            if (far > 0.1 && (mx * bx + mz * bz) / far > 0.5 * moved && mz * Math.cos(yaw) - mx * Math.sin(yaw) < 0) {
                while (trail.size() > 6 && (trail.getFirst().x - at.x) * bx + (trail.getFirst().z - at.z) * bz < 0.02 * far) trail.removeFirst();
                last = trail.getFirst(); moved = Math.hypot(at.x - last.x, at.z - last.z); way = last.way; slid = true;
            }
        }
        if (!slid && (moved >= STEP || Math.abs(at.y - last.y) >= STEP * 2)) {
            double nx = moved < 0.01 ? 0 : -(at.z - last.z) / moved, nz = moved < 0.01 ? 0 : (at.x - last.x) / moved;
            double room = wet ? 1 : room(level, at, nx, nz); way += moved;
            trail.addFirst(new Point(at.x, at.y, at.z, way, last.room + Mth.clamp(room - last.room, -0.3, 0.15), !wet && !owner.onGround()));
            pull();
            moved = 0;
        }
        if (wet) { drift += 0.05; for (Point point : trail) point.y += Mth.clamp(at.y - point.y, -0.05, 0.05); }   // it floats up behind it
        settle(level);
        twist(owner, level, at);
        Vec3[] now = lay(at, way + moved);
        before = joints == null || at.distanceToSqr(joints[0]) > 16 ? now : joints; joints = now;
    }
    /** A new trail, straight behind it. */
    private void straight(LivingEntity owner, Level level, Vec3 at) {
        trail.clear(); joints = null; Vec3 back = Vec3.directionFromRotation(0, owner.yBodyRot).scale(-1);
        double y = at.y;
        for (int i = 0; i * STEP <= reach; i++) {
            double x = at.x + back.x * i * STEP, z = at.z + back.z * i * STEP, ground = owner.isInWater() ? y : ground(level, x, y, z);
            if (!Double.isNaN(ground)) y = ground;
            trail.add(new Point(x, y, z, way - i * STEP, 1, false));
        }
    }
    /** How much of the wave fits there: all, half or none of it. */
    private static double room(Level level, Vec3 at, double nx, double nz) {
        for (double wide = 1; wide > 0.3; wide -= 0.5) {
            boolean fits = true;
            for (int side = -1; side <= 1 && fits; side += 2) {
                BlockPos pos = BlockPos.containing(at.x + nx * side * (WIDE * wide + 0.2), at.y + 0.5, at.z + nz * side * (WIDE * wide + 0.2));
                fits = level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
            }
            if (fits) return wide;
        }
        return 0;
    }
    /** The top of what there is to lie on near that height, or NaN. */
    private static double ground(Level level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int by = Mth.floor(y + 1.05); by >= Mth.floor(y - 1.3); by--) {
            VoxelShape shape = level.getBlockState(pos.set(x, by, z)).getCollisionShape(level, pos);
            if (!shape.isEmpty() && by + shape.max(net.minecraft.core.Direction.Axis.Y) <= y + 1.05) return by + shape.max(net.minecraft.core.Direction.Axis.Y);
        }
        return Double.NaN;
    }
    /** What it has gone past is pulled straight little by little, so that no sharp turn stays in the trail; and what is too far behind is dropped. */
    private void pull() {
        for (int i = 1; i < trail.size() - 1; i++) {
            Point a = trail.get(i - 1), b = trail.get(i), c = trail.get(i + 1);
            b.x += ((a.x + c.x) / 2 - b.x) * 0.25; b.z += ((a.z + c.z) / 2 - b.z) * 0.25;
        }
        double far = 0;
        for (int i = 1; i < trail.size(); i++) {
            Point a = trail.get(i - 1), b = trail.get(i); far += Math.hypot(a.x - b.x, a.z - b.z);
            if (far > reach + 1) { trail.subList(i, trail.size()).clear(); return; }
        }
    }
    /** What was left in the air comes down. */
    private void settle(Level level) {
        for (Point point : trail) {
            if (!point.loose) continue;
            double ground = ground(level, point.x, point.y, point.z);
            if (!Double.isNaN(ground) && ground >= point.y - 0.45) { point.y = ground; point.loose = false; }
            else if ((point.y -= 0.45) < level.getMinBuildHeight() - 16) point.loose = false;
        }
    }
    /** The creature turning on the spot drags the near part of its body around, most of all what is closest to it. */
    private void twist(LivingEntity owner, Level level, Vec3 at) {
        Point near = trail.get(Math.min(6, trail.size() - 1)); double dx = near.x - at.x, dz = near.z - at.z;
        if (dx * dx + dz * dz < 0.04) return;
        float off = Mth.wrapDegrees((float) (Mth.atan2(-dz, -dx) * Mth.RAD_TO_DEG) - 90 - owner.yBodyRot), excess = off - Mth.clamp(off, -TWIST, TWIST);
        if (Math.abs(excess) < 0.5F) return;
        for (Point point : trail) {
            double x = point.x - at.x, z = point.z - at.z, far = Math.hypot(x, z), turn = -excess * Mth.DEG_TO_RAD * Math.min(1, 1.6 / (0.4 + far)), cos = Math.cos(turn), sin = Math.sin(turn);
            point.x = at.x + x * cos - z * sin; point.z = at.z + x * sin + z * cos;
            if (owner.isInWater()) continue;
            double ground = ground(level, point.x, point.y, point.z);
            if (Double.isNaN(ground)) point.loose = true; else point.y = ground;
        }
    }

    /** The joints along the trail as it is now. */
    private Vec3[] lay(Vec3 at, double here) {
        int n = (int) (reach / FINE) + 1; double[] x = new double[n], y = new double[n], z = new double[n], ways = new double[n], room = new double[n];
        double ax = at.x, ay = at.y, az = at.z, aw = here, ar = trail.getFirst().room, gone = 0; int i = 0, next = 0;
        while (i < n) {
            if (next >= trail.size()) {   // past its end, straight on
                double bx = i > 1 ? x[i - 1] - x[i - 2] : 0, bz = i > 1 ? z[i - 1] - z[i - 2] : -FINE, length = Math.max(1e-6, Math.hypot(bx, bz)); if (i == 0) { x[0] = ax; y[0] = ay; z[0] = az; ways[0] = aw; room[0] = ar; i++; continue; }
                x[i] = x[i - 1] + bx / length * FINE; y[i] = y[i - 1]; z[i] = z[i - 1] + bz / length * FINE; ways[i] = ways[i - 1] - FINE; room[i] = room[i - 1]; i++; continue;
            }
            Point to = trail.get(next); double length = Math.hypot(to.x - ax, to.z - az);
            if (i * FINE > gone + length || length < 1e-6) { gone += length; ax = to.x; ay = to.y; az = to.z; aw = to.way; ar = to.room; next++; continue; }
            double u = (i * FINE - gone) / length;
            x[i] = Mth.lerp(u, ax, to.x); y[i] = Mth.lerp(u, ay, to.y); z[i] = Mth.lerp(u, az, to.z); ways[i] = Mth.lerp(u, aw, to.way); room[i] = Mth.lerp(u, ar, to.room); i++;
        }
        double[] wx = new double[n], wy = new double[n], wz = new double[n];
        for (int k = 0; k < n; k++) {
            int a = Math.max(0, k - 4), b = Math.min(n - 1, k + 4); double tx = x[a] - x[b], tz = z[a] - z[b], length = Math.max(1e-6, Math.hypot(tx, tz)), up = 0;
            for (int j = a; j <= b; j++) up += y[j];
            double off = WIDE * ramp(k * FINE) * room[k] * Math.sin(Mth.TWO_PI * (ways[k] + drift) / WAVE);
            wx[k] = x[k] - tz / length * off; wy[k] = k < 3 ? y[k] : up / (b - a + 1); wz[k] = z[k] + tx / length * off;
        }
        return march(wx, wy, wz);
    }
    /** Walks a line from its start, setting each joint one segment away from the one before. */
    private Vec3[] march(double[] x, double[] y, double[] z) {
        Vec3[] out = new Vec3[lengths.length + 1]; Vec3 from = new Vec3(x[0], y[0], z[0]); int i = 1;
        for (int k = 0; k < out.length; k++) {
            double length = k == 0 ? front : lengths[k - 1]; Vec3 to = from;
            for (; i < x.length; i++) {
                Vec3 there = new Vec3(x[i], y[i], z[i]);
                if (there.distanceTo(from) >= length) { double a = to.distanceTo(from), b = there.distanceTo(from); to = to.lerp(there, b - a < 1e-6 ? 1 : (length - a) / (b - a)); break; }
                to = there;
            }
            if (i >= x.length && k > 0) to = from.add(from.subtract(k > 1 ? out[k - 2] : new Vec3(x[0], y[0], z[0])).normalize().scale(length));
            out[k] = from = to;
        }
        return out;
    }
}
