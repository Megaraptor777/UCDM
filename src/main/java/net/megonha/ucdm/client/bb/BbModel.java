package net.megonha.ucdm.client.bb;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A Blockbench model exported by Recursos/sageki/exportar.py and drawn directly, quad by quad: unlike ModelPart it keeps
 * per-face UVs, cubes rotated on several axes and inflated cubes exactly as they were modelled. Bones follow ModelPart's
 * conventions (pivot relative to the parent in pixels, rotation ZYX in radians), so it is drawn inside an ordinary
 * MobRenderer; its animations are sampled like vanilla keyframe animations (rotation and scale as authored, position
 * with y inverted) and added together on a {@link Pose}.
 */
public final class BbModel {
    public static final int ONCE = 0, LOOP = 1, HOLD = 2;
    private static final int ROTATION = 0, POSITION = 1, SCALE = 2;
    public static final int QUAD = 23;
    private static final Map<ResourceLocation, BbModel> CACHE = new HashMap<>();

    record Bone(String name, int parent, float px, float py, float pz, float rx, float ry, float rz, float[] quads, int[] children) { }
    /** Keyframes of one channel: times, xyz values and interpolation (0 linear, 1 catmull-rom, 2 step). */
    record Channel(float[] times, float[] values, int[] interpolation) { }
    public record Animation(String name, float length, int loop, Channel[][] bones) { }

    private final Bone[] bones;
    private final int[] roots;
    private final Map<String, Integer> index = new HashMap<>();
    private final Map<String, Animation> animations = new HashMap<>();

    private BbModel(Bone[] bones, Map<String, Animation> animations) {
        this.bones = bones;
        List<Integer> top = new ArrayList<>();
        for (int i = 0; i < bones.length; i++) { index.put(bones[i].name, i); if (bones[i].parent < 0) top.add(i); }
        roots = top.stream().mapToInt(Integer::intValue).toArray();
        this.animations.putAll(animations);
    }

    /** The model at assets/ucdm/bbmodel/{name}.json, loaded once. */
    public static BbModel get(ResourceLocation id) {
        return CACHE.computeIfAbsent(id, BbModel::load);
    }
    private static BbModel load(ResourceLocation id) {
        var resource = Minecraft.getInstance().getResourceManager().getResource(id);
        if (resource.isEmpty()) throw new IllegalStateException("Missing Blockbench model " + id);
        try (Reader reader = resource.get().openAsReader()) {
            return parse(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Could not read Blockbench model " + id, e);
        }
    }
    static BbModel parse(JsonObject json) {
        JsonArray list = json.getAsJsonArray("bones");
        Bone[] bones = new Bone[list.size()];
        List<List<Integer>> children = new ArrayList<>();
        for (int i = 0; i < bones.length; i++) children.add(new ArrayList<>());
        for (int i = 0; i < bones.length; i++) {
            JsonObject bone = list.get(i).getAsJsonObject();
            int parent = bone.get("parent").getAsInt();
            if (parent >= 0) children.get(parent).add(i);
        }
        for (int i = 0; i < bones.length; i++) {
            JsonObject bone = list.get(i).getAsJsonObject();
            float[] pivot = floats(bone.getAsJsonArray("pivot")), rot = floats(bone.getAsJsonArray("rot"));
            bones[i] = new Bone(bone.get("name").getAsString(), bone.get("parent").getAsInt(), pivot[0], pivot[1], pivot[2], rot[0], rot[1], rot[2],
                    floats(bone.getAsJsonArray("quads")), children.get(i).stream().mapToInt(Integer::intValue).toArray());
        }
        Map<String, Integer> names = new HashMap<>();
        for (int i = 0; i < bones.length; i++) names.put(bones[i].name, i);
        Map<String, Animation> animations = new HashMap<>();
        for (var entry : json.getAsJsonObject("animations").entrySet()) {
            JsonObject animation = entry.getValue().getAsJsonObject();
            Channel[][] channels = new Channel[bones.length][];
            for (var bone : animation.getAsJsonObject("bones").entrySet()) {
                Integer at = names.get(bone.getKey());
                if (at == null) continue;
                Channel[] three = new Channel[3];
                String[] kinds = {"rotation", "position", "scale"};
                for (int c = 0; c < 3; c++) {
                    JsonArray frames = bone.getValue().getAsJsonObject().getAsJsonArray(kinds[c]);
                    if (frames == null || frames.isEmpty()) continue;
                    float[] times = new float[frames.size()], values = new float[frames.size() * 3];
                    int[] interpolation = new int[frames.size()];
                    for (int k = 0; k < frames.size(); k++) {
                        float[] frame = floats(frames.get(k).getAsJsonArray());
                        times[k] = frame[0]; values[k * 3] = frame[1]; values[k * 3 + 1] = frame[2]; values[k * 3 + 2] = frame[3];
                        interpolation[k] = (int) frame[4];
                    }
                    three[c] = new Channel(times, values, interpolation);
                }
                channels[at] = three;
            }
            String loop = animation.get("loop").getAsString();
            animations.put(entry.getKey(), new Animation(entry.getKey(), animation.get("length").getAsFloat(),
                    loop.equals("loop") ? LOOP : loop.equals("hold") ? HOLD : ONCE, channels));
        }
        return new BbModel(bones, animations);
    }
    private static float[] floats(JsonArray array) {
        float[] out = new float[array.size()];
        for (int i = 0; i < out.length; i++) out[i] = array.get(i).getAsFloat();
        return out;
    }

    public int bone(String name) { return index.getOrDefault(name, -1); }
    public Animation animation(String name) { return animations.get(name); }
    public float length(String name) { Animation a = animations.get(name); return a == null ? 0 : a.length; }
    public int size() { return bones.length; }
    /** Weights for {@link #apply(Pose, String, float, float[])}: {@code on} for that bone and all that hangs from it, {@code off} for the rest. */
    public float[] limb(String name, float on, float off) {
        int limb = bone(name); float[] out = new float[bones.length];
        for (int i = 0; i < out.length; i++) { int b = i; while (b >= 0 && b != limb) b = bones[b].parent; out[i] = b == limb && limb >= 0 ? on : off; }
        return out;
    }
    /** The faces of that bone: {@link #QUAD} numbers each, four corners (x, y, z against its pivot in pixels, y down; u, v) and the normal. */
    public float[] quads(int bone) { return bones[bone].quads; }
    public Pose newPose() { return new Pose(bones.length); }

    /** Animated offsets of every bone, summed from any number of animations; rotations in radians, positions in pixels. */
    public static final class Pose {
        final float[] rot, pos, scale;
        final boolean[] hidden;
        Pose(int size) { rot = new float[size * 3]; pos = new float[size * 3]; scale = new float[size * 3]; hidden = new boolean[size]; reset(); }
        public void reset() { java.util.Arrays.fill(rot, 0); java.util.Arrays.fill(pos, 0); java.util.Arrays.fill(scale, 1); }
        /** Leaves out a bone and what hangs from it until told otherwise, whatever its pose. */
        public void hide(int bone, boolean hide) { if (bone >= 0) hidden[bone] = hide; }
        public void rotate(int bone, float x, float y, float z) { if (bone < 0) return; rot[bone * 3] += x; rot[bone * 3 + 1] += y; rot[bone * 3 + 2] += z; }
        /** Turns a bone that much and no more, whatever the animations so far have done to it. */
        public void turn(int bone, float x, float y, float z) { if (bone < 0) return; rot[bone * 3] = x; rot[bone * 3 + 1] = y; rot[bone * 3 + 2] = z; }
        public void move(int bone, float x, float y, float z) { if (bone < 0) return; pos[bone * 3] += x; pos[bone * 3 + 1] += y; pos[bone * 3 + 2] += z; }
        /** Multiplies how far the animations so far have moved a bone. */
        public void stretch(int bone, float by) { if (bone < 0) return; pos[bone * 3] *= by; pos[bone * 3 + 1] *= by; pos[bone * 3 + 2] *= by; }
        public void scale(int bone, float x, float y, float z) { if (bone < 0) return; scale[bone * 3] *= x; scale[bone * 3 + 1] *= y; scale[bone * 3 + 2] *= z; }
    }

    /**
     * Adds {@code animation} at {@code seconds} (looped, held or, past its end, dropped, by its loop mode) with
     * {@code weight}. Returns false when there was nothing to apply (unknown, or a once-only animation already over).
     */
    public boolean apply(Pose pose, String name, float seconds, float weight) { return weight > 0 && apply(pose, name, seconds, weight, null); }
    /** The same with a weight of its own for each bone. */
    public boolean apply(Pose pose, String name, float seconds, float[] weights) { return apply(pose, name, seconds, 0, weights); }
    private boolean apply(Pose pose, String name, float seconds, float weight, float[] weights) {
        Animation animation = animations.get(name);
        if (animation == null) return false;
        float t = seconds;
        if (animation.loop == LOOP) t = animation.length > 0 ? net.minecraft.util.Mth.positiveModulo(t, animation.length) : 0;
        else if (animation.loop == HOLD) t = Math.min(t, animation.length);
        else if (t > animation.length) return false;
        Vector3f value = new Vector3f();
        for (int b = 0; b < animation.bones.length; b++) {
            Channel[] channels = animation.bones[b];
            if (channels == null) continue;
            if (weights != null) { weight = weights[b]; if (weight <= 0) continue; }
            if (channels[ROTATION] != null) {
                sample(channels[ROTATION], t, value);
                pose.rotate(b, value.x * Mth.DEG_TO_RAD * weight, value.y * Mth.DEG_TO_RAD * weight, value.z * Mth.DEG_TO_RAD * weight);
            }
            if (channels[POSITION] != null) { sample(channels[POSITION], t, value); pose.move(b, value.x * weight, value.y * weight, value.z * weight); }
            if (channels[SCALE] != null) {
                sample(channels[SCALE], t, value);
                pose.scale(b, 1 + (value.x - 1) * weight, 1 + (value.y - 1) * weight, 1 + (value.z - 1) * weight);
            }
        }
        return true;
    }
    /** How that bone is turned as posed, in the model's space: through all its parents. */
    public Quaternionf turned(Pose pose, int bone) {
        Quaternionf out = new Quaternionf();
        for (int b = bone; b >= 0; b = bones[b].parent) out.premul(own(pose, b));
        return out;
    }
    /** The same against its parent. */
    public Quaternionf own(Pose pose, int b) {
        Bone bone = bones[b];
        return new Quaternionf().rotationZYX(bone.rz + pose.rot[b * 3 + 2], bone.ry + pose.rot[b * 3 + 1], bone.rx + pose.rot[b * 3]);
    }
    /**
     * Turns each bone of a chain (from the first to the last, each the parent of the next) by its own turn of the model's space, on
     * top of how the animations left it. Each one ends exactly where it is told, whatever the ones before it did: nothing adds up along
     * the chain, so it never twists.
     */
    public void bend(Pose pose, int[] chain, Quaternionf[] turns) {
        Quaternionf was = turned(pose, bones[chain[0]].parent);
        Quaternionf[] ends = new Quaternionf[chain.length];
        for (int k = 0; k < chain.length; k++) { was.mul(own(pose, chain[k])); ends[k] = new Quaternionf(turns[k]).mul(was); }
        orient(pose, chain, ends);
    }
    /** The same, told how each bone ends up turned in the model's space instead of how much it turns. */
    public void orient(Pose pose, int[] chain, Quaternionf[] ends) {
        Quaternionf is = turned(pose, bones[chain[0]].parent);
        Vector3f angles = new Vector3f();
        for (int k = 0; k < chain.length; k++) {
            int b = chain[k];
            angles(is.conjugate().mul(ends[k]).normalize(), angles);
            pose.rot[b * 3] = angles.x - bones[b].rx; pose.rot[b * 3 + 1] = angles.y - bones[b].ry; pose.rot[b * 3 + 2] = angles.z - bones[b].rz;
            is.set(ends[k]);
        }
    }
    /** The angles that rotationZYX takes to give that turn. JOML's own getEulerAnglesZYX is wrong (a flipped sign) once it turns aside. */
    private static void angles(Quaternionf q, Vector3f out) {
        float sin = Math.clamp(2 * (q.w * q.y - q.x * q.z), -1, 1);
        if (Math.abs(sin) > 0.9999F) { out.set(2 * (float) Math.atan2(q.x, q.w), (float) Math.asin(sin), 0); return; }   // a quarter turn aside: one of the other two does for both
        out.set((float) Math.atan2(q.y * q.z + q.w * q.x, 0.5F - q.x * q.x - q.y * q.y), (float) Math.asin(sin), (float) Math.atan2(q.x * q.y + q.w * q.z, 0.5F - q.y * q.y - q.z * q.z));
    }
    /** Where the pivot of that bone is as posed, in the model's space (pixels, y down). */
    public Vector3f place(Pose pose, int bone) {
        Vector3f out = new Vector3f();
        for (int b = bone; b >= 0; b = bones[b].parent) { if (b != bone) own(pose, b).transform(out); out.add(offset(pose, b, new Vector3f())); }
        return out;
    }
    /** Where the pivot of that bone is against its parent's. */
    public Vector3f offset(Pose pose, int b, Vector3f out) {
        return out.set(bones[b].px + pose.pos[b * 3], bones[b].py + pose.pos[b * 3 + 1], bones[b].pz + pose.pos[b * 3 + 2]);
    }
    private static void sample(Channel channel, float t, Vector3f out) {
        float[] times = channel.times, v = channel.values;
        int last = times.length - 1;
        if (t <= times[0] || last == 0) { out.set(v[0], v[1], v[2]); return; }
        if (t >= times[last]) { out.set(v[last * 3], v[last * 3 + 1], v[last * 3 + 2]); return; }
        int i = 0;
        while (i < last - 1 && times[i + 1] < t) i++;
        int j = i + 1;
        float span = times[j] - times[i], u = span > 0 ? (t - times[i]) / span : 0;
        if (channel.interpolation[i] == 2) { out.set(v[i * 3], v[i * 3 + 1], v[i * 3 + 2]); return; }
        boolean smooth = channel.interpolation[i] == 1 || channel.interpolation[j] == 1;
        int before = Math.max(0, i - 1), after = Math.min(last, j + 1);
        for (int c = 0; c < 3; c++) {
            float a = v[i * 3 + c], b = v[j * 3 + c];
            float value = smooth ? Mth.catmullrom(u, v[before * 3 + c], a, b, v[after * 3 + c]) : Mth.lerp(u, a, b);
            if (c == 0) out.x = value; else if (c == 1) out.y = value; else out.z = value;
        }
    }

    /** Draws only that bone and what hangs from it, where the pose puts them. */
    public void render(PoseStack stack, VertexConsumer vertices, Pose pose, int bone, int light, int overlay, int color) {
        stack.pushPose();
        transformTo(stack, pose, bones[bone].parent);
        renderBone(bone, stack, vertices, pose, light, overlay, color);
        stack.popPose();
    }
    /** Draws only that bone, without what hangs from it. */
    public void renderOnly(PoseStack stack, VertexConsumer vertices, Pose pose, int bone, int light, int overlay, int color) {
        stack.pushPose();
        transformTo(stack, pose, bones[bone].parent);
        renderBone(bone, stack, vertices, pose, light, overlay, color, false);
        stack.popPose();
    }
    /** Draws the whole model in the current (ModelPart-style) model space. */
    public void render(PoseStack stack, VertexConsumer vertices, Pose pose, int light, int overlay, int color) {
        for (int root : roots) renderBone(root, stack, vertices, pose, light, overlay, color);
    }
    private void renderBone(int i, PoseStack stack, VertexConsumer vertices, Pose pose, int light, int overlay, int color) { renderBone(i, stack, vertices, pose, light, overlay, color, true); }
    private void renderBone(int i, PoseStack stack, VertexConsumer vertices, Pose pose, int light, int overlay, int color, boolean deep) {
        if (pose.hidden[i]) return;
        Bone bone = bones[i];
        stack.pushPose();
        transform(i, stack, pose);
        if (pose.scale[i * 3] != 0 || pose.scale[i * 3 + 1] != 0 || pose.scale[i * 3 + 2] != 0) {
            PoseStack.Pose last = stack.last();
            float[] q = bone.quads;
            for (int k = 0; k < q.length; k += QUAD) {
                // from the last corner to the first: seen from outside they must run counterclockwise, or the render types that
                // cull back faces (the glowing eyes) drop them
                for (int corner = 3; corner >= 0; corner--) {
                    int at = k + corner * 5;
                    vertices.addVertex(last, q[at] / 16F, q[at + 1] / 16F, q[at + 2] / 16F).setColor(color).setUv(q[at + 3], q[at + 4])
                            .setOverlay(overlay).setLight(light).setNormal(last, q[k + 20], q[k + 21], q[k + 22]);
                }
            }
            if (deep) for (int child : bone.children) renderBone(child, stack, vertices, pose, light, overlay, color);
        }
        stack.popPose();
    }
    private void transform(int i, PoseStack stack, Pose pose) {
        Bone bone = bones[i];
        stack.translate((bone.px + pose.pos[i * 3]) / 16F, (bone.py + pose.pos[i * 3 + 1]) / 16F, (bone.pz + pose.pos[i * 3 + 2]) / 16F);
        float rx = bone.rx + pose.rot[i * 3], ry = bone.ry + pose.rot[i * 3 + 1], rz = bone.rz + pose.rot[i * 3 + 2];
        if (rx != 0 || ry != 0 || rz != 0) stack.mulPose(new Quaternionf().rotationZYX(rz, ry, rx));
        float sx = pose.scale[i * 3], sy = pose.scale[i * 3 + 1], sz = pose.scale[i * 3 + 2];
        if (sx != 1 || sy != 1 || sz != 1) stack.scale(sx, sy, sz);
    }
    /** Moves {@code stack} to a point of {@code bone}, given where Blockbench has it on the model at rest (its bones unturned). */
    public void transformTo(PoseStack stack, Pose pose, int bone, float x, float y, float z) {
        transformTo(stack, pose, bone);
        float px = 0, py = 0, pz = 0;
        for (int b = bone; b >= 0; b = bones[b].parent) { px += bones[b].px; py += bones[b].py; pz += bones[b].pz; }
        stack.translate((-x - px) / 16F, (24 - y - py) / 16F, (z - pz) / 16F);
    }
    /** Moves {@code stack} to the pivot of {@code bone} (through all its parents), as posed. */
    public void transformTo(PoseStack stack, Pose pose, int bone) {
        if (bone < 0) return;
        int[] chain = new int[bones.length];
        int n = 0;
        for (int b = bone; b >= 0; b = bones[b].parent) chain[n++] = b;
        for (int k = n - 1; k >= 0; k--) transform(chain[k], stack, pose);
    }
}
