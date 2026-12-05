package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * An orb web laid on the ground: an irregular outer frame, radial threads from the hub to the frame,
 * a small meshed hub, an empty ring around it and one continuous capture spiral. Fixed seed, so every
 * client and the server agree on the shape.
 */
public final class GreedWebGeometry {
    public enum Kind { FRAME, RADIAL, HUB, SPIRAL }
    public record Strand(Vec3 start, Vec3 end, Kind kind) { }
    public static final double MAX_RADIUS = 15, BASE_Y = 0.5, HUB_LIFT = 0.8, HIT_TOP = 4.5;
    private static final int RADIALS = 18;
    private static final double SPIRAL_START = 2.6, SPIRAL_GAP = 0.7;
    public static final List<Strand> STRANDS = build();
    private GreedWebGeometry() { }

    private static List<Strand> build() {
        var random = new Random(0x9E3D_0B5EL);
        var strands = new ArrayList<Strand>();
        double[] angles = new double[RADIALS], lengths = new double[RADIALS];
        for (int i = 0; i < RADIALS; i++) {
            // Real radials are never evenly spaced; the first stays on +X so its position is predictable.
            angles[i] = i * Math.PI * 2 / RADIALS + (i == 0 ? 0 : (random.nextDouble() - 0.5) * 0.22);
            lengths[i] = MAX_RADIUS - random.nextDouble() * 1.6;
        }
        for (int i = 0; i < RADIALS; i++) {
            int next = (i + 1) % RADIALS;
            strands.add(new Strand(point(angles[i], 0, lengths[i]), point(angles[i], lengths[i], lengths[i]), Kind.RADIAL));
            strands.add(new Strand(point(angles[i], lengths[i], lengths[i]), point(angles[next], lengths[next], lengths[next]), Kind.FRAME));
            for (double radius : new double[]{0.45, 0.9, 1.4})
                strands.add(new Strand(point(angles[i], radius, lengths[i]), point(angles[next], radius, lengths[next]), Kind.HUB));
        }
        // The spiral advances one radial per segment, so each thread is a straight chord between neighbouring radials.
        int turns = (int) Math.ceil((MAX_RADIUS * 0.92 - SPIRAL_START) / SPIRAL_GAP), segments = turns * RADIALS;
        for (int k = 0; k < segments; k++) {
            int a = k % RADIALS, b = (k + 1) % RADIALS;
            double ra = spiralRadius(k, segments, lengths[a]), rb = spiralRadius(k + 1, segments, lengths[b]);
            strands.add(new Strand(point(angles[a], ra, lengths[a]), point(angles[b], rb, lengths[b]), Kind.SPIRAL));
        }
        return List.copyOf(strands);
    }

    private static double spiralRadius(int step, int segments, double radialLength) {
        double fraction = (double) step / segments;
        return Math.min(radialLength * 0.94, SPIRAL_START + fraction * (radialLength * 0.92 - SPIRAL_START));
    }

    /** Point at a given distance along a radial; the hub sits slightly raised, like silk pulled taut. */
    private static Vec3 point(double angle, double radius, double radialLength) {
        double sag = 1 - radius / radialLength;
        return new Vec3(Math.cos(angle) * radius, BASE_Y + HUB_LIFT * sag * sag, Math.sin(angle) * radius);
    }

    /** Hits anything standing over a thread, up to {@link #HIT_TOP} blocks high, as the old stacked layers did. */
    public static boolean touches(AABB worldBox, Vec3 origin) {
        AABB local = worldBox.move(origin.scale(-1)).inflate(0.15);
        if (local.maxY < 0 || local.minY > HIT_TOP + 0.15) return false;
        AABB column = new AABB(local.minX, -1, local.minZ, local.maxX, BASE_Y + HUB_LIFT + 1, local.maxZ);
        for (Strand strand : STRANDS) if (column.contains(strand.start) || column.clip(strand.start, strand.end).isPresent()) return true;
        return false;
    }
}
