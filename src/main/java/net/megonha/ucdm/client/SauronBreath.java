package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import net.megonha.ucdm.entity.MadeInSauronEntity;
import net.megonha.ucdm.entity.SolarBeamGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Made In Sauron's flamethrower. The fire is where it was sent when it left the jaws, so as the head sweeps the jet bends
 * behind it like a whip (the server burns along the same curve). It is a cone in four layers, from a white-hot core to a deep
 * red edge, with ribbons of molten gold winding round it, billows rolling outward and tongues of flame tearing off its rim,
 * and it blossoms against whatever stops it. When the breath ends, its tail leaves the jaws and flies on.
 * Pyrotitan's two jets are drawn the same way, longer, in the colours of his four fires.
 */
final class SauronBreath {
    private SauronBreath() { }
    private static final int SIDES = 10;
    /**
     * One kind of fire: how fast and how far it flies, how finely it is drawn, how wide it is, and its colours: {@code layers} from the
     * edge to the core (four), the {@code ribbon}s, the {@code billow}s (hot, then cooled) and the {@code tongue}s (root, then tip).
     * With {@code wash}, it runs out over the surface it hits in sheets of flame.
     */
    record Fire(double speed, double range, double step, DoubleUnaryOperator radius, int[] layers, int[] ribbon, int[] billow, int[] tongue, boolean wash) { }
    static final Fire SAURON = new Fire(MadeInSauronEntity.FLAME_SPEED, MadeInSauronEntity.FLAME_RANGE, 0.5, MadeInSauronEntity::flameRadius,
            new int[]{190, 28, 8, 255, 92, 14, 255, 172, 36, 255, 244, 196}, new int[]{255, 222, 120}, new int[]{255, 170, 50, 255, 60, 20}, new int[]{255, 176, 40, 255, 60, 10}, false);

    /** A slice of the jet: its middle, two axes across it and its radius. */
    record Slice(Vec3 at, Vec3 side, Vec3 up, double radius, double along) {
        Vec3 rim(double angle, double out) { return at.add(side.scale(Math.cos(angle) * radius * out)).add(up.scale(Math.sin(angle) * radius * out)); }
    }

    /** {@code sent}: where it was sent on each tick, newest first; {@code age}: ticks since the newest. */
    static void draw(VertexConsumer vertices, Matrix4f pose, Vec3 mouth, List<Vec3> sent, float age, float time, Fire fire) {
        final double SPEED = fire.speed, RANGE = fire.range, STEP = fire.step;
        int[] c = fire.layers, w = fire.ribbon, h = fire.billow;
        double near = age > 1.6F ? (age - 1.6) * SPEED : 0, far = Math.min(RANGE, (sent.size() + Math.min(age, 1)) * SPEED);
        boolean stopped = false;
        var slices = new java.util.ArrayList<Slice>();
        for (double along = near; along <= far; along += STEP) {
            double ago = Mth.clamp(along / SPEED - age, 0, sent.size() - 1);
            int i = (int) ago;
            Vec3 a = sent.get(i), b = sent.get(Math.min(i + 1, sent.size() - 1)), way = a.normalize().lerp(b.normalize(), ago - i).normalize();
            double reach = Mth.lerp(ago - i, a.length(), b.length());
            if (along > reach) { stopped = reach < RANGE - 0.5; break; }
            Vec3 at = mouth.add(ElectroniteEffects.transformDirection(pose, way).scale(along)), axis = ElectroniteEffects.transformDirection(pose, way);
            Vec3 side = axis.cross(ElectroniteEffects.transformDirection(pose, new Vec3(0, 1, 0)));
            side = side.lengthSqr() < 1e-4 ? SolarBeamGeometry.widthAxis(axis) : side.normalize();
            double radius = fire.radius.applyAsDouble(along) * (0.88 + 0.12 * Math.sin(along * 1.1 - time * 2.6));
            slices.add(new Slice(at, side, axis.cross(side).normalize(), radius, along));
        }
        if (slices.size() < 2) return;
        double end = slices.getLast().along;
        float whole = (float) Mth.clamp((RANGE / SPEED - age) / 4, 0, 1);
        for (int k = 1; k < slices.size(); k++) {
            Slice a = slices.get(k - 1), b = slices.get(k);
            float tip = (float) Mth.clamp((end - a.along) / 7 + (stopped ? 0.8 : 0.1), 0, 1) * whole, hot = (float) Mth.clamp(1 - a.along / (RANGE * 0.75), 0, 1);
            shell(vertices, a, b, 1, c[0], c[1], c[2], (int) (46 * tip), time);
            shell(vertices, a, b, 0.76, c[3], c[4], c[5], (int) (92 * tip), time);
            shell(vertices, a, b, 0.5, c[6], c[7], c[8], (int) (150 * tip), time);
            shell(vertices, a, b, 0.24, c[9], c[10], c[11], (int) (235 * tip * (0.25F + 0.75F * hot)), time);
            for (int ribbon = 0; ribbon < 3; ribbon++) {   // molten gold winding round it
                double turn = ribbon * Math.PI * 2 / 3 - time * 0.9;
                ElectroniteEffects.tube(vertices, a.rim(turn + a.along * 0.55, 0.8), b.rim(turn + b.along * 0.55, 0.8), 0.035 + a.radius * 0.018, w[0], w[1], w[2], (int) (150 * tip));
            }
        }
        for (double along = (time * SPEED) % 3.4; along < end; along += 3.4) if (along > near) {   // billows rolling outward, cooling as they go
            Slice at = slices.get(Mth.clamp((int) ((along - near) / STEP), 0, slices.size() - 1));
            double cool = along / RANGE, a = Math.floor(time * SPEED / 3.4 - along / 3.4 + 0.5) * 2.4;
            ElectroniteEffects.sphere(vertices, at.rim(a, 0.4), pose, at.radius * 0.62, (int) Mth.lerp(cool, h[0], h[3]), (int) Mth.lerp(cool, h[1], h[4]), (int) Mth.lerp(cool, h[2], h[5]), (int) (70 * whole));
        }
        for (int k = 2; k < slices.size() - 1; k += 3) {   // tongues of flame tearing off the rim
            Slice from = slices.get(k), to = slices.get(Math.min(slices.size() - 1, k + (int) Math.max(1, Math.round(2 / STEP))));
            for (int j = 0; j < 3; j++) {
                double life = (time * 0.33 + k * 0.37 + j * 0.31) % 1, angle = k * 2.1 + j * 2.09 + Math.floor(time * 0.33 + k * 0.37 + j * 0.31) * 1.7;
                tongue(vertices, from.rim(angle - 0.2, 0.86), from.rim(angle + 0.2, 0.86), to.rim(angle, 1.05 + 0.65 * life), fire.tongue, (int) (190 * (1 - life) * whole));
            }
        }
        Slice first = slices.getFirst(), last = slices.getLast();
        if (near == 0) {
            double mouthful = Math.min(1, Math.pow(fire.radius.applyAsDouble(0) / 0.45, 2));   // (no bigger than a small mouth)
            ElectroniteEffects.sphere(vertices, first.at, pose, (0.75 + 0.1 * Math.sin(time * 2.1)) * mouthful, c[6], c[7], c[8], 130);
            ElectroniteEffects.sphere(vertices, first.at, pose, 0.45 * mouthful, c[9], c[10], c[11], 190);
        }
        if (stopped && fire.wash) wash(vertices, pose, mouth, last, way(sent, end, SPEED, age), time, whole, fire);
        else if (stopped) {   // it blossoms against the wall
            ElectroniteEffects.sphere(vertices, last.at, pose, last.radius * 1.15, c[3], c[4], c[5], (int) (90 * whole));
            ElectroniteEffects.sphere(vertices, last.at, pose, last.radius * 0.6, w[0], w[1], w[2], (int) (130 * whole));
            for (int j = 0; j < 14; j++) {
                double angle = j * Math.PI / 7, life = (time * 0.2 + j * 0.37) % 1;
                tongue(vertices, last.rim(angle - 0.22, 0.7), last.rim(angle + 0.22, 0.7), last.rim(angle, 1.3 + 1.1 * life), fire.tongue, (int) (220 * (1 - life) * whole));
            }
        }
    }
    private static Vec3 way(List<Vec3> sent, double along, double speed, float age) { return sent.get((int) Mth.clamp(along / speed - age, 0, sent.size() - 1)).normalize(); }
    /** The fire running out over the surface it hits, in every direction, in ragged sheets that lift at the rim. */
    private static void wash(VertexConsumer vertices, Matrix4f pose, Vec3 mouth, Slice last, Vec3 way, float time, float whole, Fire fire) {
        var minecraft = Minecraft.getInstance(); if (minecraft.level == null || minecraft.cameraEntity == null) return;
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        Vector3f local = new Vector3f((float) last.at.x, (float) last.at.y, (float) last.at.z); new Matrix4f(pose).invert().transformPosition(local);
        Vec3 near = camera.add(local.x, local.y, local.z);
        BlockHitResult hit = minecraft.level.clip(new ClipContext(near.subtract(way.scale(2)), near.add(way.scale(4)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, minecraft.cameraEntity));
        Vec3 normal = hit.getType() == HitResult.Type.MISS ? way.scale(-1) : Vec3.atLowerCornerOf(hit.getDirection().getNormal());
        Vec3 spot = (hit.getType() == HitResult.Type.MISS ? near : hit.getLocation()).add(normal.scale(0.1)).subtract(camera);
        Vec3 u = SolarBeamGeometry.widthAxis(normal), v = normal.cross(u).normalize(), slide = way.subtract(normal.scale(way.dot(normal)));
        int[] c = fire.layers; int spokes = 28; double reach = last.radius * 1.9;
        for (int layer = 0; layer < 4; layer++) {
            double size = reach * (1 - layer * 0.21), lift = 0.12 + layer * 0.14;
            for (int i = 0; i < spokes; i++) for (int ring = 0; ring < 3; ring++) {
                Vec3[] at = new Vec3[4];
                for (int k = 0; k < 4; k++) {
                    int spoke = (k == 1 || k == 2 ? i + 1 : i) % spokes; double part = (ring + (k > 1 ? 1 : 0)) / 3.0, angle = spoke * Math.PI * 2 / spokes;
                    Vec3 out = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)));
                    double ragged = 1 + 0.2 * Math.sin(spoke * 3 * Math.PI * 2 / spokes * 2 + layer - time * 1.1) + 0.12 * Math.sin(spoke * 5 * Math.PI * 2 / spokes + time * 1.7), lean = 1 + 0.55 * out.dot(slide);
                    at[k] = ElectroniteEffects.transform(pose, spot.add(out.scale(size * part * ragged * lean)).add(normal.scale(lift + part * part * size * 0.16)));
                }
                ElectroniteEffects.quad(vertices, at[0], at[1], at[2], at[3], c[layer * 3], c[layer * 3 + 1], c[layer * 3 + 2], (int) (new int[]{125, 155, 175, 215}[layer] * (1 - ring * 0.2) * whole));
            }
        }
        for (int j = 0; j < 34; j++) {   // tongues licking outward along it and curling away
            double life = (time * 0.13 + j * 0.377) % 1, angle = j * 2.39996 + Math.floor(time * 0.13 + j * 0.377);
            Vec3 out = u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle))), across = normal.cross(out).scale(reach * 0.085), root = spot.add(out.scale(reach * (0.45 + 0.5 * life))).add(normal.scale(0.25));
            Vec3 tip = root.add(out.scale(reach * (0.45 + 0.35 * life))).add(normal.scale(reach * (0.12 + 0.45 * life)));
            tongue(vertices, ElectroniteEffects.transform(pose, root.add(across)), ElectroniteEffects.transform(pose, root.subtract(across)), ElectroniteEffects.transform(pose, tip), fire.tongue, (int) (180 * (1 - life) * whole));
        }
    }
    static void shell(VertexConsumer vertices, Slice a, Slice b, double out, int r, int g, int blue, int alpha, float time) {
        if (alpha <= 0) return;
        for (int i = 0; i < SIDES; i++) {
            double t = i * Math.PI * 2 / SIDES, u = (i + 1) * Math.PI * 2 / SIDES;
            ElectroniteEffects.quad(vertices, a.rim(t, out * lick(t, a, time)), b.rim(t, out * lick(t, b, time)), b.rim(u, out * lick(u, b, time)), a.rim(u, out * lick(u, a, time)), r, g, blue, alpha);
        }
    }
    /** Its rim is never round: it licks in and out as the fire runs along it. */
    private static double lick(double angle, Slice at, float time) { return 1 + 0.13 * Math.sin(angle * 3 + at.along * 0.8 - time * 1.9); }
    static void tongue(VertexConsumer vertices, Vec3 a, Vec3 b, Vec3 tip, int[] c, int alpha) {
        if (alpha <= 0) return;
        for (int i = 0; i < 4; i++) {
            Vec3 at = i == 0 ? a : i == 1 ? b : tip;
            vertices.addVertex((float) at.x, (float) at.y, (float) at.z).setColor(c[i < 2 ? 0 : 3], c[i < 2 ? 1 : 4], c[i < 2 ? 2 : 5], i < 2 ? alpha : 0);
        }
    }
}
