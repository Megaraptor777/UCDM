package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.megonha.ucdm.entity.MadeInSauronEntity;
import net.megonha.ucdm.entity.SolarBeamGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Made In Sauron's flamethrower. The fire is where it was sent when it left the jaws, so as the head sweeps the jet bends
 * behind it like a whip (the server burns along the same curve). It is a cone in four layers, from a white-hot core to a deep
 * red edge, with ribbons of molten gold winding round it, billows rolling outward and tongues of flame tearing off its rim,
 * and it blossoms against whatever stops it. When the breath ends, its tail leaves the jaws and flies on.
 */
final class SauronBreath {
    private SauronBreath() { }
    private static final double STEP = 0.5, SPEED = MadeInSauronEntity.FLAME_SPEED, RANGE = MadeInSauronEntity.FLAME_RANGE;
    private static final int SIDES = 10;

    /** A slice of the jet: its middle, two axes across it and its radius. */
    private record Slice(Vec3 at, Vec3 side, Vec3 up, double radius, double along) {
        Vec3 rim(double angle, double out) { return at.add(side.scale(Math.cos(angle) * radius * out)).add(up.scale(Math.sin(angle) * radius * out)); }
    }

    /** {@code sent}: where it was sent on each tick, newest first; {@code age}: ticks since the newest. */
    static void draw(VertexConsumer vertices, Matrix4f pose, Vec3 mouth, List<Vec3> sent, float age, float time) {
        double near = age > 1.6F ? (age - 1.6) * SPEED : 0, far = Math.min(RANGE, (sent.size() + Math.min(age, 1)) * SPEED);
        boolean stopped = false;
        var slices = new java.util.ArrayList<Slice>();
        for (double along = near; along <= far; along += STEP) {
            double ago = Mth.clamp(along / SPEED - Math.min(age, 1), 0, sent.size() - 1);
            int i = (int) ago;
            Vec3 a = sent.get(i), b = sent.get(Math.min(i + 1, sent.size() - 1)), way = a.normalize().lerp(b.normalize(), ago - i).normalize();
            double reach = Mth.lerp(ago - i, a.length(), b.length());
            if (along > reach) { stopped = reach < RANGE - 0.5; break; }
            Vec3 at = mouth.add(ElectroniteEffects.transformDirection(pose, way).scale(along)), axis = ElectroniteEffects.transformDirection(pose, way);
            Vec3 side = axis.cross(ElectroniteEffects.transformDirection(pose, new Vec3(0, 1, 0)));
            side = side.lengthSqr() < 1e-4 ? SolarBeamGeometry.widthAxis(axis) : side.normalize();
            double radius = MadeInSauronEntity.flameRadius(along) * (0.88 + 0.12 * Math.sin(along * 1.1 - time * 2.6));
            slices.add(new Slice(at, side, axis.cross(side).normalize(), radius, along));
        }
        if (slices.size() < 2) return;
        double end = slices.getLast().along;
        float whole = Mth.clamp((8 - age) / 4, 0, 1);
        for (int k = 1; k < slices.size(); k++) {
            Slice a = slices.get(k - 1), b = slices.get(k);
            float tip = (float) Mth.clamp((end - a.along) / 7 + (stopped ? 0.8 : 0.1), 0, 1) * whole, hot = (float) Mth.clamp(1 - a.along / (RANGE * 0.75), 0, 1);
            shell(vertices, a, b, 1, 190, 28, 8, (int) (46 * tip), time);
            shell(vertices, a, b, 0.76, 255, 92, 14, (int) (92 * tip), time);
            shell(vertices, a, b, 0.5, 255, 172, 36, (int) (150 * tip), time);
            shell(vertices, a, b, 0.24, 255, 244, 196, (int) (235 * tip * (0.25F + 0.75F * hot)), time);
            for (int ribbon = 0; ribbon < 3; ribbon++) {   // molten gold winding round it
                double turn = ribbon * Math.PI * 2 / 3 - time * 0.9;
                ElectroniteEffects.tube(vertices, a.rim(turn + a.along * 0.55, 0.8), b.rim(turn + b.along * 0.55, 0.8), 0.035 + a.radius * 0.018, 255, 222, 120, (int) (150 * tip));
            }
        }
        for (double along = (time * SPEED) % 3.4; along < end; along += 3.4) if (along > near) {   // billows rolling outward, cooling as they go
            Slice at = slices.get(Mth.clamp((int) ((along - near) / STEP), 0, slices.size() - 1));
            double cool = along / RANGE, a = Math.floor(time * SPEED / 3.4 - along / 3.4 + 0.5) * 2.4;
            ElectroniteEffects.sphere(vertices, at.rim(a, 0.4), pose, at.radius * 0.62, 255, (int) (170 - 110 * cool), (int) (50 - 30 * cool), (int) (70 * whole));
        }
        for (int k = 2; k < slices.size() - 1; k += 3) {   // tongues of flame tearing off the rim
            Slice from = slices.get(k), to = slices.get(Math.min(slices.size() - 1, k + 4));
            for (int j = 0; j < 3; j++) {
                double life = (time * 0.33 + k * 0.37 + j * 0.31) % 1, angle = k * 2.1 + j * 2.09 + Math.floor(time * 0.33 + k * 0.37 + j * 0.31) * 1.7;
                tongue(vertices, from.rim(angle - 0.2, 0.86), from.rim(angle + 0.2, 0.86), to.rim(angle, 1.05 + 0.65 * life), (int) (190 * (1 - life) * whole));
            }
        }
        Slice first = slices.getFirst(), last = slices.getLast();
        if (near == 0) {
            ElectroniteEffects.sphere(vertices, first.at, pose, 0.75 + 0.1 * Math.sin(time * 2.1), 255, 196, 70, 130);
            ElectroniteEffects.sphere(vertices, first.at, pose, 0.45, 255, 250, 220, 190);
        }
        if (stopped) {   // it blossoms against the wall
            ElectroniteEffects.sphere(vertices, last.at, pose, last.radius * 1.15, 255, 120, 24, (int) (90 * whole));
            ElectroniteEffects.sphere(vertices, last.at, pose, last.radius * 0.6, 255, 224, 130, (int) (130 * whole));
            for (int j = 0; j < 14; j++) {
                double angle = j * Math.PI / 7, life = (time * 0.2 + j * 0.37) % 1;
                tongue(vertices, last.rim(angle - 0.22, 0.7), last.rim(angle + 0.22, 0.7), last.rim(angle, 1.3 + 1.1 * life), (int) (220 * (1 - life) * whole));
            }
        }
    }
    private static void shell(VertexConsumer vertices, Slice a, Slice b, double out, int r, int g, int blue, int alpha, float time) {
        if (alpha <= 0) return;
        for (int i = 0; i < SIDES; i++) {
            double t = i * Math.PI * 2 / SIDES, u = (i + 1) * Math.PI * 2 / SIDES;
            ElectroniteEffects.quad(vertices, a.rim(t, out * lick(t, a, time)), b.rim(t, out * lick(t, b, time)), b.rim(u, out * lick(u, b, time)), a.rim(u, out * lick(u, a, time)), r, g, blue, alpha);
        }
    }
    /** Its rim is never round: it licks in and out as the fire runs along it. */
    private static double lick(double angle, Slice at, float time) { return 1 + 0.13 * Math.sin(angle * 3 + at.along * 0.8 - time * 1.9); }
    private static void tongue(VertexConsumer vertices, Vec3 a, Vec3 b, Vec3 tip, int alpha) {
        if (alpha <= 0) return;
        for (int i = 0; i < 4; i++) {
            Vec3 at = i == 0 ? a : i == 1 ? b : tip;
            vertices.addVertex((float) at.x, (float) at.y, (float) at.z).setColor(255, i < 2 ? 176 : 60, i < 2 ? 40 : 10, i < 2 ? alpha : 0);
        }
    }
}
