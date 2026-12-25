package net.megonha.ucdm.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

/**
 * Where to stand something on a creature's head so that it never runs into the creature, whatever it is and however it moves: its own
 * renderer draws it, helmet, wool and all, into a tape measure instead of the screen, once whole and once without its head.
 */
final class HeadSeat {
    /** The middle of the head from the creature's feet, how wide the head is, where the stem comes out of it, and the lowest height nothing of the creature reaches over a disc of {@code size} blocks across. */
    record Seat(double x, double z, double width, double size, double base, double clear) { }
    private static final String[] NAMES = {"head", "cabeca", "Head", "cranio", "skull"};
    private static Method headParts;
    private HeadSeat() { }

    /** A disc a little wider than the head ({@code spread} times), narrower where antlers or ears would push it far too high. */
    static Seat of(LivingEntity creature, float partial, double spread, double least, double most) {
        List<double[]> whole = draw(creature, partial, false);
        if (whole.isEmpty()) return new Seat(0, 0, creature.getBbWidth(), Mth.clamp(creature.getBbWidth() * spread, least, most), creature.getBbHeight(), creature.getBbHeight());
        Set<String> rest = new HashSet<>();
        List<double[]> body = draw(creature, partial, true);
        for (double[] quad : body) rest.add(key(quad));
        List<double[]> head = new ArrayList<>();
        if (!body.isEmpty() && body.size() < whole.size()) for (double[] quad : whole) if (!rest.contains(key(quad))) head.add(quad);
        float yaw = Mth.rotLerp(partial, creature.yHeadRotO, creature.yHeadRot) * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw), sx = fz, sz = -fx;   // ahead, and to its left
        if (head.isEmpty()) head = foremost(whole, fx, fz, sx, sz);
        double top = -1e9, bottom = 1e9;
        for (double[] q : head) for (int i = 0; i < 12; i += 3) { top = Math.max(top, q[i + 1]); bottom = Math.min(bottom, q[i + 1]); }
        double a0 = 1e9, a1 = -1e9, s0 = 1e9, s1 = -1e9, cut = top - (top - bottom) * 0.55;   // the crown of the head: necks hang lower
        for (double[] q : head) for (int i = 0; i < 12; i += 3) if (q[i + 1] >= cut) {
            double a = q[i] * fx + q[i + 2] * fz, s = q[i] * sx + q[i + 2] * sz;
            a0 = Math.min(a0, a); a1 = Math.max(a1, a); s0 = Math.min(s0, s); s1 = Math.max(s1, s);
        }
        double width = Math.max(0.12, s1 - s0), depth = a1 - a0, a = depth > width * 1.4 ? a0 + width * 0.7 : (a0 + a1) / 2, s = (s0 + s1) / 2, x = a * fx + s * sx, z = a * fz + s * sz;   // a long muzzle: over the skull behind it
        Seat seat = null;
        for (double share : new double[]{1, 0.8, 0.62, 0.48}) {
            double size = Mth.clamp(width * spread, least, most) * share, clear = highest(whole, x, z, size / 2 + 0.03), base = under(whole, x, z, size * 0.036);
            if (base > 1e8) base = Math.min(top, clear);
            seat = new Seat(x, z, width, size, base, Math.max(clear, base));
            if (clear - base <= size * 0.55) break;
        }
        return seat;
    }
    private static String key(double[] q) { StringBuilder s = new StringBuilder(); for (double v : q) s.append(Math.round(v * 500)).append(','); return s.toString(); }
    /** Nothing says which part is the head: the highest of what it has in front. */
    private static List<double[]> foremost(List<double[]> whole, double fx, double fz, double sx, double sz) {
        double front = -1e9, back = 1e9, left = -1e9, right = 1e9;
        for (double[] q : whole) for (int i = 0; i < 12; i += 3) { double a = q[i] * fx + q[i + 2] * fz; front = Math.max(front, a); back = Math.min(back, a); double s = q[i] * sx + q[i + 2] * sz; left = Math.max(left, s); right = Math.min(right, s); }
        if (front - back < (left - right) * 1.25) return whole;   // as deep as it is wide: all of it is the head
        double line = front - (front - back) * 0.45;
        List<double[]> list = new ArrayList<>();
        for (double[] q : whole) if ((q[0] + q[3] + q[6] + q[9]) / 4 * fx + (q[2] + q[5] + q[8] + q[11]) / 4 * fz >= line) list.add(q);
        return list.isEmpty() ? whole : list;
    }
    /** The highest point of the creature over that disc, looking all over each face. */
    private static double highest(List<double[]> quads, double x, double z, double radius) {
        double top = -1e9, r2 = radius * radius;
        for (double[] q : quads) {
            double high = Math.max(Math.max(q[1], q[4]), Math.max(q[7], q[10]));
            if (high <= top || Math.min(Math.min(q[0], q[3]), Math.min(q[6], q[9])) > x + radius || Math.max(Math.max(q[0], q[3]), Math.max(q[6], q[9])) < x - radius
                    || Math.min(Math.min(q[2], q[5]), Math.min(q[8], q[11])) > z + radius || Math.max(Math.max(q[2], q[5]), Math.max(q[8], q[11])) < z - radius) continue;
            double u = Math.sqrt(sqr(q[3] - q[0]) + sqr(q[4] - q[1]) + sqr(q[5] - q[2])), v = Math.sqrt(sqr(q[9] - q[0]) + sqr(q[10] - q[1]) + sqr(q[11] - q[2]));
            int n = Mth.clamp((int) Math.ceil(u / 0.05), 1, 24), m = Mth.clamp((int) Math.ceil(v / 0.05), 1, 24);
            for (int i = 0; i <= n; i++) for (int j = 0; j <= m; j++) {
                double s = i / (double) n, t = j / (double) m, a = (1 - s) * (1 - t), b = s * (1 - t), c = s * t, d = (1 - s) * t;
                double y = a * q[1] + b * q[4] + c * q[7] + d * q[10];
                if (y > top && sqr(a * q[0] + b * q[3] + c * q[6] + d * q[9] - x) + sqr(a * q[2] + b * q[5] + c * q[8] + d * q[11] - z) <= r2) top = y;
            }
        }
        return top;
    }
    /** Where a stem that wide comes out of it: the middle height of what lies under its corners and its middle, so that it never stands on the tip of a tuft or a straw. */
    private static double under(List<double[]> quads, double x, double z, double half) {
        double[] found = new double[5]; int n = 0;
        for (int i = 0; i < 5; i++) { double h = above(quads, x + (i == 4 ? 0 : (i & 1) == 0 ? half : -half), z + (i == 4 ? 0 : (i & 2) == 0 ? half : -half)); if (h > -1e8) found[n++] = h; }
        java.util.Arrays.sort(found, 0, n);
        return n == 0 ? 1e9 : found[(n - 1) / 2];
    }
    /** The highest face over that very point. */
    private static double above(List<double[]> quads, double x, double z) {
        double top = -1e9;
        for (double[] q : quads) {
            double ux = q[3] - q[0], uz = q[5] - q[2], vx = q[9] - q[0], vz = q[11] - q[2], area = ux * vz - uz * vx;
            if (Math.abs(area) < 1e-5) continue;   // seen from above it is a line
            double s = ((x - q[0]) * vz - (z - q[2]) * vx) / area, t = (ux * (z - q[2]) - uz * (x - q[0])) / area;
            if (s >= 0 && s <= 1 && t >= 0 && t <= 1) top = Math.max(top, q[1] + s * (q[4] - q[1]) + t * (q[10] - q[1]));
        }
        return top;
    }
    private static double sqr(double v) { return v * v; }

    /** Every face its renderer draws, as four corners from the creature's feet. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<double[]> draw(LivingEntity creature, float partial, boolean headless) {
        EntityRenderer renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(creature);
        List<double[]> quads = new ArrayList<>();
        List<ModelPart> hidden = new ArrayList<>();
        BbEntityModel<?> boned = null;
        if (headless && renderer instanceof LivingEntityRenderer living) {
            EntityModel model = living.getModel();
            if (model instanceof BbEntityModel<?> bb) { boned = bb; for (String name : NAMES) if (bb.model().bone(name) >= 0) { bb.hide(name); break; } }
            else for (ModelPart part : heads(model)) if (part.visible) { part.visible = false; hidden.add(part); }
            if (hidden.isEmpty() && boned == null) return quads;
        }
        try {
            renderer.render(creature, Mth.rotLerp(partial, creature.yRotO, creature.getYRot()), partial, new PoseStack(), type -> new Tape(type.format() == DefaultVertexFormat.NEW_ENTITY ? quads : null, type), LightTexture.FULL_BRIGHT);
        } catch (RuntimeException e) {   // some other mod's renderer that cannot be drawn like this: the hitbox will have to do
            quads.clear();
        } finally {
            for (ModelPart part : hidden) part.visible = true;
            if (boned != null) boned.hide(null);
        }
        return quads;
    }
    private static List<ModelPart> heads(EntityModel<?> model) {
        List<ModelPart> list = new ArrayList<>();
        if (model instanceof HumanoidModel<?> humanoid) { list.add(humanoid.head); list.add(humanoid.hat); }
        else if (model instanceof HierarchicalModel<?> tree) { for (String name : NAMES) { var part = tree.getAnyDescendantWithName(name); if (part.isPresent()) { list.add(part.get()); break; } } }
        else if (model instanceof AgeableListModel<?>) {
            try {
                if (headParts == null) headParts = ObfuscationReflectionHelper.findMethod(AgeableListModel.class, "headParts");
                for (Object part : (Iterable<?>) headParts.invoke(model)) list.add((ModelPart) part);
            } catch (ReflectiveOperationException | RuntimeException ignored) { }   // then the front of its body will be measured
        }
        return list;
    }

    private static final Map<String, Skin> SKINS = new HashMap<>();
    private static final Pattern TEXTURE = Pattern.compile("Optional\\[([a-z0-9_.-]+:[a-z0-9_/.-]+)]");
    /** Which pixels of a texture can be seen: some models have whole faces nobody ever sees, like the brim under a witch's hat. */
    private record Skin(int width, int height, boolean[] seen) {
        private static final Skin SOLID = new Skin(0, 0, new boolean[0]);
        static Skin read(String type) {
            var found = TEXTURE.matcher(type);
            if (!found.find()) return SOLID;
            var file = Minecraft.getInstance().getResourceManager().getResource(ResourceLocation.parse(found.group(1)));
            if (file.isEmpty()) return SOLID;   // an atlas, or the skin of a player
            try (var stream = file.get().open(); NativeImage image = NativeImage.read(stream)) {
                boolean[] seen = new boolean[image.getWidth() * image.getHeight()];
                for (int i = 0; i < seen.length; i++) seen[i] = (image.getPixelRGBA(i % image.getWidth(), i / image.getWidth()) >>> 24) >= 26;
                return new Skin(image.getWidth(), image.getHeight(), seen);
            } catch (java.io.IOException | RuntimeException e) { return SOLID; }
        }
        boolean shows(float[] us, float[] vs) {
            float u0 = Math.min(Math.min(us[0], us[1]), Math.min(us[2], us[3])), u1 = Math.max(Math.max(us[0], us[1]), Math.max(us[2], us[3])), v0 = Math.min(Math.min(vs[0], vs[1]), Math.min(vs[2], vs[3])), v1 = Math.max(Math.max(vs[0], vs[1]), Math.max(vs[2], vs[3]));
            if (width == 0 || u0 < -0.001F || v0 < -0.001F || u1 > 1.001F || v1 > 1.001F) return true;
            int x0 = Mth.clamp((int) (u0 * width + 0.01F), 0, width - 1), x1 = Mth.clamp((int) Math.ceil(u1 * width - 0.01F), x0 + 1, width), y0 = Mth.clamp((int) (v0 * height + 0.01F), 0, height - 1), y1 = Mth.clamp((int) Math.ceil(v1 * height - 0.01F), y0 + 1, height);
            for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) if (seen[y * width + x]) return true;
            return false;
        }
    }

    /** Keeps the corners of the faces it is given, four by four. */
    private static final class Tape implements VertexConsumer {
        @Nullable private final List<double[]> quads;
        private double[] quad = new double[12];
        @Nullable private final Skin skin;
        private final float[] us = new float[4], vs = new float[4];
        private int corner;
        Tape(@Nullable List<double[]> quads, RenderType type) { this.quads = quads; skin = quads == null ? null : SKINS.computeIfAbsent(type.toString(), Skin::read); }
        @Override public VertexConsumer addVertex(float x, float y, float z) {
            if (quads == null) return this;
            quad[corner] = x; quad[corner + 1] = y; quad[corner + 2] = z;
            corner += 3;
            return this;
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) {
            if (quads == null || corner == 0) return this;
            us[corner / 3 - 1] = u; vs[corner / 3 - 1] = v;
            if (corner == 12) { if (skin == null || skin.shows(us, vs)) { quads.add(quad); quad = new double[12]; } corner = 0; }
            return this;
        }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
