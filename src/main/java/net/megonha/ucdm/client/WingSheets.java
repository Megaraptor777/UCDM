package net.megonha.ucdm.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.megonha.ucdm.client.bb.BbModel;
import org.joml.Vector3f;

/**
 * The skin of a pair of wings: sheets, each between two lines of points fixed to the bones of the fingers and arm
 * (bbmodel/..._wings.json, from Recursos/.../exportar_modelo.py). They are worked out again each frame from where the
 * bones are, so the skin stretches, folds and flaps with the wing and never comes away from it.
 */
final class WingSheets {
    /** One of a sheet's two edges: the bone each point follows and where Blockbench has the point at rest. */
    private record Edge(String[] bones, float[] at) {
        static Edge read(JsonArray points) {
            String[] bones = new String[points.size()];
            float[] at = new float[bones.length * 3];
            for (int i = 0; i < bones.length; i++) {
                JsonArray point = points.get(i).getAsJsonArray();
                bones[i] = point.get(0).getAsString();
                for (int c = 0; c < 3; c++) at[i * 3 + c] = point.get(c + 1).getAsFloat();
            }
            return new Edge(bones, at);
        }
        /** Where its points are now, as the vertices of this frame are. */
        Vector3f[] posed(BbModel model, BbModel.Pose pose, PoseStack stack) {
            Vector3f[] out = new Vector3f[bones.length];
            for (int i = 0; i < out.length; i++) {
                stack.pushPose();
                model.transformTo(stack, pose, model.bone(bones[i]), at[i * 3], at[i * 3 + 1], at[i * 3 + 2]);
                out[i] = stack.last().pose().transformPosition(new Vector3f());
                stack.popPose();
            }
            return out;
        }
    }
    private record Sheet(int columns, float[] uv, Edge a, Edge b) { }
    private final Sheet[] sheets;
    WingSheets(String model) { sheets = load("/assets/ucdm/bbmodel/" + model + "_wings.json"); }

    private static Sheet[] load(String file) {
        try (var in = Objects.requireNonNull(WingSheets.class.getResourceAsStream(file), file); var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray list = json.getAsJsonArray("membranes");
            Sheet[] out = new Sheet[list.size()];
            for (int i = 0; i < out.length; i++) {
                JsonObject sheet = list.get(i).getAsJsonObject();
                JsonArray where = (sheet.has("uv") ? sheet : json).getAsJsonArray("uv");   // its own piece of the texture, or the one they all share
                float[] uv = new float[4]; for (int k = 0; k < 4; k++) uv[k] = where.get(k).getAsFloat();
                out[i] = new Sheet(sheet.get("columns").getAsInt(), uv, Edge.read(sheet.getAsJsonArray("a")), Edge.read(sheet.getAsJsonArray("b")));
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void render(BbModel model, BbModel.Pose pose, PoseStack stack, VertexConsumer vertices, int light, int overlay, int color) {
        for (Sheet sheet : sheets) {
            Vector3f[] a = sheet.a.posed(model, pose, stack), b = sheet.b.posed(model, pose, stack);
            int rows = a.length - 1, columns = sheet.columns;
            for (int row = 0; row < rows; row++) for (int column = 0; column < columns; column++) {
                float u0 = column / (float) columns, u1 = (column + 1F) / columns, v0 = row / (float) rows, v1 = (row + 1F) / rows;
                Vector3f p = a[row].lerp(b[row], u0, new Vector3f()), q = a[row].lerp(b[row], u1, new Vector3f()),
                        r = a[row + 1].lerp(b[row + 1], u1, new Vector3f()), s = a[row + 1].lerp(b[row + 1], u0, new Vector3f());
                Vector3f normal = r.sub(p, new Vector3f()).cross(s.sub(q, new Vector3f()));
                if (normal.lengthSquared() < 1e-10F) continue;
                normal.normalize();
                if (normal.dot(p) > 0) normal.negate();   // seen from either side, it is lit from the side it is seen
                corner(vertices, sheet.uv, p, u0, v0, normal, light, overlay, color); corner(vertices, sheet.uv, q, u1, v0, normal, light, overlay, color);
                corner(vertices, sheet.uv, r, u1, v1, normal, light, overlay, color); corner(vertices, sheet.uv, s, u0, v1, normal, light, overlay, color);
            }
        }
    }
    /**
     * The edges of the wings turned to blades of light: along the leading finger and along the free ends of the first
     * {@code free} sheets (of both wings), {@code width} blocks wide in the middle and nothing at the ends.
     */
    void blades(BbModel model, BbModel.Pose pose, PoseStack stack, VertexConsumer vertices, int free, float width, float glow) {
        for (int i = 0; i < free; i++) {
            Vector3f[] a = sheets[i].a.posed(model, pose, stack), b = sheets[i].b.posed(model, pose, stack); int last = a.length - 1;
            if (i < 2) {   // the leading finger, out from its line and away from the skin
                for (int k = 0; k < last; k++) edge(vertices, a[k], a[k + 1], out(a[k], b[k + 1], a[k + 1], a[k]), width * swell(k, last), width * swell(k + 1, last), glow);
            }
            Vector3f along = a[last].sub(a[last - 1], new Vector3f()).add(b[last]).sub(b[last - 1]).normalize(); int parts = 6;
            for (int k = 0; k < parts; k++) edge(vertices, a[last].lerp(b[last], k / (float) parts, new Vector3f()), a[last].lerp(b[last], (k + 1F) / parts, new Vector3f()), along,
                    width * swell(k, parts), width * swell(k + 1, parts), glow);
        }
    }
    private static float swell(int k, int of) { return 0.25F + 0.75F * (float) Math.sin(Math.PI * k / of); }
    /** Across the line p-q, on the side away from {@code inside}. */
    private static Vector3f out(Vector3f from, Vector3f inside, Vector3f q, Vector3f p) {
        Vector3f line = q.sub(p, new Vector3f()).normalize(), in = inside.sub(from, new Vector3f());
        return in.sub(line.mul(in.dot(line), new Vector3f())).normalize().negate();
    }
    private static void edge(VertexConsumer vertices, Vector3f p, Vector3f q, Vector3f out, float wp, float wq, float glow) {
        for (int layer = 0; layer < 3; layer++) {
            float wide = layer == 0 ? 1.9F : layer == 1 ? 1 : 0.42F; int alpha = (int) ((layer == 0 ? 70 : layer == 1 ? 165 : 250) * glow), r = layer == 0 ? 168 : layer == 1 ? 214 : 255, g = layer == 0 ? 120 : layer == 1 ? 196 : 252, tip = layer == 2 ? alpha : 0;
            vertices.addVertex(p.x, p.y, p.z).setColor(r, g, 255, alpha); vertices.addVertex(q.x, q.y, q.z).setColor(r, g, 255, alpha);
            vertices.addVertex(q.x + out.x * wq * wide, q.y + out.y * wq * wide, q.z + out.z * wq * wide).setColor(r, g, 255, tip);
            vertices.addVertex(p.x + out.x * wp * wide, p.y + out.y * wp * wide, p.z + out.z * wp * wide).setColor(r, g, 255, tip);
        }
    }
    private static void corner(VertexConsumer vertices, float[] uv, Vector3f at, float u, float v, Vector3f normal, int light, int overlay, int color) {
        vertices.addVertex(at.x, at.y, at.z).setColor(color).setUv(uv[0] + (uv[2] - uv[0]) * u, uv[1] + (uv[3] - uv[1]) * v)
                .setOverlay(overlay).setLight(light).setNormal(normal.x, normal.y, normal.z);
    }
}
