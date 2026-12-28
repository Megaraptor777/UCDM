package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.BloodBatEntity;
import net.megonha.ucdm.entity.BloodColumnEntity;
import net.megonha.ucdm.entity.BloodMapEntity;
import net.megonha.ucdm.entity.BloodThreadEntity;
import net.megonha.ucdm.entity.BloodTideEntity;
import net.megonha.ucdm.entity.ScathraxEntity;
import net.megonha.ucdm.entity.ScathraxSpellEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** What the skills Scathrax learnt in 0.100.0 look like: the map of veins, the tide and its columns, the bats, the thread, and the rapier and chalice in his hand. */
public final class ScathraxSpellRenderers {
    private ScathraxSpellRenderers() { }
    private static float ease(float k) { return PenasydSpellRenderers.ease(k); }
    private abstract static class Spell<T extends ScathraxSpellEntity> extends EntityRenderer<T> {
        Spell(EntityRendererProvider.Context context) { super(context); }
        @Override public ResourceLocation getTextureLocation(T entity) { return PenasydSpellRenderers.SAND; }
        @Override public boolean shouldRender(T entity, Frustum frustum, double x, double y, double z) { return entity.shouldRender(x, y, z) && frustum.isVisible(entity.getBoundingBoxForCulling()); }
    }
    /** A tube of one colour, from one point to the other, thinner or thicker as it goes. */
    private static void rod(VertexConsumer pen, Matrix4f matrix, Vec3 from, Vec3 to, double r0, double r1, int r, int g, int b, int alpha) {
        if (alpha <= 0 || from.distanceToSqr(to) < 1e-8) return;
        Vec3 way = to.subtract(from); ScathraxRenderers.band(pen, matrix, ScathraxRenderers.ring(from, way, r0, 6, 0), ScathraxRenderers.ring(to, way, r1, 6, 0), r, g, b, alpha);
    }
    private static void quad(VertexConsumer pen, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int r, int g, int bl, int alpha) {
        for (Vec3 p : new Vec3[]{a, b, c, d}) ScathraxRenderers.vertex(pen, matrix, p, r, g, bl, alpha);
    }

    // --- Astral Map ---
    public static class Map extends Spell<BloodMapEntity> {
        public Map(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(BloodMapEntity map, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            VertexConsumer pen = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose(); float age = map.tickCount + partial, burst = age - BloodMapEntity.BURST;
            double[][] veins = map.veins(); float swell = Mth.clamp(age / BloodMapEntity.BURST, 0, 1), beat = 0.7F + 0.3F * Mth.sin(age * age * 0.03F);
            float gone = ease((burst - BloodMapEntity.STAND) / BloodMapEntity.FADE); if (gone >= 1) return;
            for (int v = 0; v < veins.length; v++) {
                double[] vein = veins[v]; float run = ease((age - v * 0.8F) / 6); if (run <= 0) continue;
                double dx = vein[2] - vein[0], dz = vein[3] - vein[1], length = Math.hypot(dx, dz), nx = -dz / length, nz = dx / length; int steps = Math.max(3, (int) (length / 0.55));
                Vec3 before = null;
                for (int i = 0; i <= steps * run; i++) {
                    double u = i / (double) steps, sway = Math.sin(u * 9 + v * 2) * 0.07 * Math.sin(u * Math.PI), x = vein[0] + dx * u + nx * sway, z = vein[1] + dz * u + nz * sway;
                    Vec3 at = new Vec3(x, map.ground(map.getX() + x, map.getZ() + z) + 0.05, z);
                    if (before != null && Math.abs(before.y - at.y) < 1.2) {
                        ribbon(pen, matrix, before, at, nx, nz, BloodMapEntity.VEIN, 120, 6, 18, (int) ((40 + 70 * swell) * (1 - gone)));   // as wide as it will hurt
                        ribbon(pen, matrix, before.add(0, 0.015, 0), at.add(0, 0.015, 0), nx, nz, 0.1 + 0.1 * swell, 24, 0, 6, (int) (240 * (1 - gone)));
                        ribbon(pen, matrix, before.add(0, 0.03, 0), at.add(0, 0.03, 0), nx, nz, 0.03 + 0.04 * swell, 235, 24, 40, (int) (230 * beat * (1 - gone)));
                    }
                    before = at;
                    if (burst > 0) {   // thorns, leaning this way and that
                        float up = ease(burst / 3) * (1 - gone); long seed = (long) (i * 7 + v * 131);
                        for (int k = 0; k < 2; k++) {
                            double lean = Math.sin(seed + k * 2.1) * 0.35, side = Math.cos(seed * 1.7 + k * 3) * 0.32, tall = (1.1 + 0.7 * Math.abs(Math.sin(seed * 2.3 + k))) * up; Vec3 root = at.add(nx * side, -0.05, nz * side);
                            rod(pen, matrix, root, root.add(nx * lean, tall * 0.6, nz * lean), 0.13, 0.08, 34, 2, 9, 245); rod(pen, matrix, root.add(nx * lean, tall * 0.6, nz * lean), root.add(nx * lean * 1.5, tall, nz * lean * 1.5), 0.08, 0.005, 175, 14, 30, 245);
                        }
                    }
                }
                for (int end = 0; end < 2; end++) {   // a star at each end
                    float lit = ease((age - v * 0.8F - end * 5) / 4) * (1 - gone); if (lit <= 0) continue;
                    double x = vein[end * 2], z = vein[end * 2 + 1], y = map.ground(map.getX() + x, map.getZ() + z) + 0.1; double size = (0.42 + 0.14 * beat) * lit;
                    for (int ray = 0; ray < 4; ray++) {
                        double a = ray * Math.PI / 4 + age * 0.02, far = ray % 2 == 0 ? size : size * 0.55, cx = Math.cos(a), cz = Math.sin(a);
                        quad(pen, matrix, new Vec3(x + cx * far, y, z + cz * far), new Vec3(x - cz * 0.07, y, z + cx * 0.07), new Vec3(x - cx * far, y, z - cz * far), new Vec3(x + cz * 0.07, y, z - cx * 0.07), 255, 120, 110, (int) (235 * lit));
                    }
                }
            }
        }
        private static void ribbon(VertexConsumer pen, Matrix4f matrix, Vec3 a, Vec3 b, double nx, double nz, double half, int r, int g, int bl, int alpha) {
            quad(pen, matrix, a.add(nx * half, 0, nz * half), b.add(nx * half, 0, nz * half), b.add(-nx * half, 0, -nz * half), a.add(-nx * half, 0, -nz * half), r, g, bl, alpha);
        }
    }

    // --- Black Tide ---
    public static class Tide extends Spell<BloodTideEntity> {
        public Tide(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(BloodTideEntity tide, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float level = tide.level(partial), age = tide.tickCount + partial; if (level <= 0.01F) return;
            VertexConsumer pen = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose(); float lit = ScathraxRenderers.brightness(light);
            int rings = 20, around = 44; double radius = BloodTideEntity.RADIUS * Math.min(1, 0.25 + level * 0.8); Vec3[] before = null; float[] shine = null;
            for (int ring = 0; ring <= rings; ring++) {
                double out = ring / (double) rings * radius; Vec3[] now = new Vec3[around + 1]; float[] glow = new float[around + 1];
                for (int i = 0; i <= around; i++) {
                    double a = i % around * Math.PI * 2 / around, far = out * (ring == rings ? 1 + 0.03 * Math.sin(a * 5 + age * 0.05) : 1), x = Math.cos(a) * far, z = Math.sin(a) * far;
                    double wave = Math.sin(x * 0.9 + age * 0.09) * Math.cos(z * 0.8 - age * 0.07) + 0.5 * Math.sin((x + z) * 1.7 - age * 0.13);
                    now[i] = new Vec3(x, 0.03 + (BloodTideEntity.SURFACE + 0.05 * wave) * level * (1 - Math.pow(ring / (double) rings, 8)), z); glow[i] = (float) Math.pow(Mth.clamp(0.5 + wave * 0.36, 0, 1), 5);
                }
                if (before != null) for (int i = 0; i < around; i++) {
                    corner(pen, matrix, before[i], shine[i], lit); corner(pen, matrix, before[i + 1], shine[i + 1], lit); corner(pen, matrix, now[i + 1], glow[i + 1], lit); corner(pen, matrix, now[i], glow[i], lit);
                }
                before = now; shine = glow;
            }
        }
        private static void corner(VertexConsumer pen, Matrix4f matrix, Vec3 at, float shine, float lit) { ScathraxRenderers.vertex(pen, matrix, at, (int) ((34 + 170 * shine) * (0.45F + 0.55F * lit)), (int) (2 + 16 * shine), (int) (8 + 26 * shine), 238); }
    }
    public static class Column extends Spell<BloodColumnEntity> {
        private static final int SIDES = 12;
        public Column(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(BloodColumnEntity column, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = column.tickCount + partial, shaking = column.shaking(age); double tall = column.height(age); if (tall < 0.05) return;
            VertexConsumer pen = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose(); float lit = 0.4F + 0.6F * ScathraxRenderers.brightness(light);
            double jolt = shaking > 0 ? Math.sin(age * 2.6) * 0.04 * shaking : 0; Vec3[][] rings = new Vec3[6][];
            for (int k = 0; k < rings.length; k++) {
                double u = k / 5.0, wide = BloodColumnEntity.HALF * (k == 5 ? 1.12 : 1.02 + 0.28 * (1 - u) * (1 - u)); rings[k] = new Vec3[SIDES];
                for (int i = 0; i < SIDES; i++) { double a = i * Math.PI * 2 / SIDES + column.getId(), bump = 1 + 0.06 * Math.sin(i * 2.7 + k * 1.9 + column.getId()); rings[k][i] = new Vec3(Math.cos(a) * wide * bump + jolt, tall * u, Math.sin(a) * wide * bump - jolt); }
            }
            for (int k = 0; k < 5; k++) for (int i = 0; i < SIDES; i++) {
                int j = (i + 1) % SIDES; boolean vein = (i * 5 + k * 3 + column.getId()) % 7 == 0; float side = lit * (0.7F + 0.3F * Mth.sin(i * Mth.TWO_PI / SIDES)), soft = shaking * (0.6F + 0.4F * Mth.sin(age * 0.8F));
                quad(pen, matrix, rings[k][i], rings[k + 1][i], rings[k + 1][j], rings[k][j], (int) ((vein ? 150 : 46) * side + 90 * soft), (int) ((vein ? 12 : 5) * side), (int) ((vein ? 26 : 13) * side), 255);
            }
            Vec3 top = new Vec3(jolt, tall + 0.03, -jolt); float soft = shaking * (0.6F + 0.4F * Mth.sin(age * 0.8F));   // lighter on top: that is where to stand
            for (int i = 0; i < SIDES; i++) {
                Vec3 a = rings[5][i], b = rings[5][(i + 1) % SIDES], ia = top.lerp(a, 0.78), ib = top.lerp(b, 0.78);
                quad(pen, matrix, a, ia, ib, b, (int) (190 * lit), (int) (22 * lit), (int) (38 * lit), 255); quad(pen, matrix, ia, top, top, ib, (int) (84 * lit + 120 * soft), (int) (9 * lit), (int) (20 * lit), 255);
            }
        }
    }

    // --- The bats ---
    public static class Bat extends Spell<BloodBatEntity> {
        public Bat(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(BloodBatEntity bat, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = bat.tickCount + partial + bat.getId() * 3; boolean diving = bat.diving(), heart = bat.heart(); float lit = 0.5F + 0.5F * ScathraxRenderers.brightness(light);
            pose.pushPose(); pose.translate(0, bat.getBbHeight() / 2, 0); pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, bat.yRotO, bat.getYRot()))); if (diving) pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partial, bat.xRotO, bat.getXRot())));
            float born = ease((bat.tickCount + partial) / 6); pose.scale(born, born, born);
            VertexConsumer pen = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose(); int dark = (int) (40 * lit), red = (int) (150 * lit);
            rod(pen, matrix, new Vec3(0, 0, -0.32), new Vec3(0, 0.02, 0.05), 0.05, 0.17, dark, 3, 9, 255); rod(pen, matrix, new Vec3(0, 0.02, 0.05), new Vec3(0, 0.05, 0.3), 0.17, 0.12, dark, 3, 9, 255); rod(pen, matrix, new Vec3(0, 0.05, 0.3), new Vec3(0, 0.02, 0.5), 0.12, 0.02, dark + 14, 5, 12, 255);
            double flap = diving ? -0.35 + 0.08 * Math.sin(age * 2) : Math.sin(age * 1.15) * 0.75;
            for (int side = -1; side <= 1; side += 2) {
                rod(pen, matrix, new Vec3(0.07 * side, 0.12, 0.3), new Vec3(0.12 * side, 0.32, 0.26), 0.05, 0.005, red, 8, 20, 255);   // ear
                rod(pen, matrix, new Vec3(0.055 * side, 0.09, 0.4), new Vec3(0.06 * side, 0.095, 0.43), 0.025, 0.02, 255, 90, 50, 255);   // eye
                double fold = diving ? 0.62 : 1; Vec3 shoulder = new Vec3(0.12 * side, 0.08, 0.12), elbow = shoulder.add(side * 0.42 * fold, Math.sin(flap) * 0.42, 0.14), tip = elbow.add(side * 0.62 * fold, Math.sin(flap * 1.5 - 0.3) * 0.5, diving ? -0.5 : -0.12);
                Vec3 hip = new Vec3(0.06 * side, 0, -0.26), mid = elbow.lerp(tip, 0.35).add(0, -0.04, -0.52), inner = elbow.lerp(hip, 0.5).add(0, 0, -0.14);
                quad(pen, matrix, shoulder, elbow, inner, hip, red, 10, 24, 225); quad(pen, matrix, elbow, tip, mid, inner, (int) (red * 0.8), 8, 20, 225);
                rod(pen, matrix, shoulder, elbow, 0.045, 0.035, dark, 3, 9, 255); rod(pen, matrix, elbow, tip, 0.035, 0.008, dark, 3, 9, 255); rod(pen, matrix, elbow, mid, 0.022, 0.006, dark, 3, 9, 255);
            }
            if (heart) {   // his heart, held under it
                double beat = 0.17 + 0.05 * Math.max(0, Math.sin(age * 0.5)); Vec3 at = new Vec3(0, -0.26, 0.05);
                for (int i = 0; i < 2; i++) { double r = beat * (i == 0 ? 1 : 1.9); int alpha = i == 0 ? 255 : 80; rod(pen, matrix, at.add(0, -r, 0), at, 0.01, r, 255, 40, 52, alpha); rod(pen, matrix, at, at.add(0, r * 0.75, 0), r, r * 0.35, 255, i == 0 ? 120 : 40, i == 0 ? 110 : 52, alpha); }
            }
            pose.popPose();
        }
    }

    // --- Transfusion, and the threads that call his spears back ---
    public static class Thread extends Spell<BloodThreadEntity> {
        public Thread(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(BloodThreadEntity thread, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            Vec3[] ends = thread.ends(partial); if (ends == null) return;
            Vec3 here = thread.getPosition(partial); thread(buffers.getBuffer(SlashRenderType.BLADE), pose.last().pose(), ends[0].subtract(here), ends[1].subtract(here), thread.tickCount + partial, 0.06, ease((thread.tickCount + partial) / 5), true);
        }
    }
    /** A sagging thread of blood; with {@code flows}, what it carries runs along it in beads. */
    static void thread(VertexConsumer pen, Matrix4f matrix, Vec3 from, Vec3 to, float age, double thick, float reach, boolean flows) {
        double length = from.distanceTo(to); int steps = Math.max(6, (int) (length * 2.5)); Vec3 before = null; Vec3 side = ScathraxRenderers.basis(to.subtract(from).normalize())[0];
        for (int i = 0; i <= steps * reach; i++) {
            double u = i / (double) steps, arch = Math.sin(u * Math.PI); Vec3 at = from.lerp(to, u).add(side.scale(arch * 0.12 * Math.sin(age * 0.35 + u * 8))).add(0, -arch * Math.min(0.6, length * 0.05), 0);
            double bead = flows ? Math.pow(Math.max(0, Math.sin((u * length * 0.55 - age * 0.16) * Math.PI)), 6) : 0.5 + 0.5 * Math.sin(age * 0.6);
            if (before != null) { rod(pen, matrix, before, at, thick * (1 + bead), thick * (1 + bead), 60 + (int) (90 * bead), 4, 14, 245); rod(pen, matrix, before, at, thick * (1.7 + 1.4 * bead), thick * (1.7 + 1.4 * bead), 225, 22, 38, 60 + (int) (70 * bead)); }
            before = at;
        }
    }

    // --- What he holds in his right hand ---
    /** The rapier: along the fingers of the hand the matrix is in, drawn out of nothing and gone after the last lunge. */
    static void rapier(VertexConsumer pen, Matrix4f matrix, ScathraxEntity entity, float age) {
        float out = ease((age - 10) / 10) * (1 - ease((age - ScathraxEntity.LUNGES[2] - 7) / 7)); if (out <= 0) return;
        double length = 3.5 * out; Vec3 hilt = new Vec3(0, 0.15, 0), tip = new Vec3(0, 0.45 + length, 0);
        rod(pen, matrix, new Vec3(0, -0.42, 0), hilt, 0.05, 0.05, 30, 2, 8, 255); rod(pen, matrix, new Vec3(0, -0.54, 0), new Vec3(0, -0.42, 0), 0.03, 0.09, 150, 12, 26, 255);   // grip and pommel
        ScathraxRenderers.band(pen, matrix, ScathraxRenderers.ring(new Vec3(0, 0.34, 0), new Vec3(0, 1, 0), 0.06, 10, 0), ScathraxRenderers.ring(new Vec3(0, 0.16, 0), new Vec3(0, 1, 0), 0.3 * out, 10, 0), 120, 9, 22, 250);   // the cup of its guard
        for (int side = -1; side <= 1; side += 2) rod(pen, matrix, new Vec3(0, 0.18, 0), new Vec3(0, 0.1, 0.46 * side * out), 0.035, 0.012, 170, 14, 30, 255);
        rod(pen, matrix, new Vec3(0, 0.3, 0), tip.scale(0.55), 0.062, 0.045, 44, 3, 11, 255); rod(pen, matrix, tip.scale(0.55), tip, 0.045, 0.004, 160, 14, 30, 255);
        int lunge = entity.shining(); if (lunge < 0) return;
        float t = age - ScathraxEntity.LUNGES[lunge] + ScathraxEntity.LUNGE_AIM, glow = Mth.clamp(t / 2, 0, 1);   // now it can be turned aside
        rod(pen, matrix, new Vec3(0, 0.3, 0), tip, 0.075, 0.03, 255, 225, 215, (int) (235 * glow)); rod(pen, matrix, new Vec3(0, 0.3, 0), tip.add(0, 0.1, 0), 0.2, 0.07, 255, 70, 70, (int) (110 * glow));
        double run = 0.3 + (length + 0.1) * Mth.clamp(t / ScathraxEntity.LUNGE_AIM, 0, 1), flare = 0.42 * glow; Vec3 at = new Vec3(0, run, 0);
        for (Vec3 axis : new Vec3[]{new Vec3(1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0.8, 0)}) { rod(pen, matrix, at, at.add(axis.scale(flare)), 0.05, 0.002, 255, 245, 235, (int) (245 * glow)); rod(pen, matrix, at, at.add(axis.scale(-flare)), 0.05, 0.002, 255, 245, 235, (int) (245 * glow)); }
    }
    /** The chalice stands on his palm, at that point of the world; full, he tips it into his beak. */
    static void chalice(VertexConsumer pen, Vec3 palm, Vec3 back, ScathraxEntity entity, float age) {
        float made = ease((age - 6) / 9) * (1 - ease((age - ScathraxEntity.TOAST_DRUNK) / 7)); if (made <= 0) return;
        Matrix4f matrix = new Matrix4f(); double tilt = 1.25 * ease((age - ScathraxEntity.TOAST_FULL - 4) / 8), size = 1.15 * made, shake = entity.cracks() > 0 ? Math.sin(age * 2.2) * 0.02 * entity.cracks() : 0;
        Vec3 up = new Vec3(0, Math.cos(tilt), 0).add(back.scale(Math.sin(tilt))), base = palm.add(shake, 0.1, shake);
        double[][] profile = {{0, 0.34}, {0.06, 0.3}, {0.14, 0.09}, {0.42, 0.065}, {0.5, 0.13}, {0.6, 0.3}, {0.82, 0.42}, {1.1, 0.46}, {1.2, 0.44}};   // foot, stem, knop and bowl
        for (int i = 1; i < profile.length; i++) {
            Vec3 a = base.add(up.scale(profile[i - 1][0] * size)), b = base.add(up.scale(profile[i][0] * size)); boolean rim = i == profile.length - 1 || i == 1 || i == 4;
            ScathraxRenderers.band(pen, matrix, ScathraxRenderers.ring(a, up, profile[i - 1][1] * size, 12, 0), ScathraxRenderers.ring(b, up, profile[i][1] * size, 12, 0), rim ? 196 : 62, rim ? 20 : 4, rim ? 36 : 14, rim ? 255 : 215);
        }
        for (int crack = 0; crack < entity.cracks(); crack++) for (int k = 0; k < 4; k++) {   // each blow leaves its mark
            Vec3[] low = ScathraxRenderers.ring(base.add(up.scale((0.66 + k * 0.13) * size)), up, (0.36 + k * 0.035) * size, 12, 0), high = ScathraxRenderers.ring(base.add(up.scale((0.79 + k * 0.13) * size)), up, (0.4 + k * 0.03) * size, 12, 0); int at = crack * 5 + 1;
            rod(pen, matrix, low[(at + k % 2) % 12], high[(at + (k + 1) % 2) % 12], 0.022, 0.022, 255, 190, 170, 255);
        }
        float full = Mth.clamp((age - ScathraxEntity.TOAST_CUP) / (ScathraxEntity.TOAST_FULL - ScathraxEntity.TOAST_CUP), 0, 1) * (1 - ease((age - ScathraxEntity.TOAST_FULL - 6) / 8)); if (full <= 0.01F) return;
        double height = 0.58 + 0.56 * full; Vec3 middle = base.add(up.scale(height * size)); Vec3[] edge = ScathraxRenderers.ring(middle, up, (0.27 + 0.17 * Math.min(1, full * 1.6)) * size, 12, 0);
        ScathraxRenderers.band(pen, matrix, ScathraxRenderers.ring(base.add(up.scale(0.58 * size)), up, 0.27 * size, 12, 0), edge, 225, 18, 36, 235);   // how full it is, seen through it
        for (int i = 0; i < 12; i++) quad(pen, matrix, middle, edge[i], edge[(i + 1) % 12], middle, 255, 64, 72, 245);
    }
}
