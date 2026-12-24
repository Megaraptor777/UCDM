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
 * The skin of Pyrotitan's wings: four sheets, each between two lines of points fixed to the bones of its fingers and arm
 * (pyrotitan_wings.json, from Recursos/pyrotitan/exportar_modelo.py). They are worked out again each frame from where the
 * bones are, so the skin stretches, folds and flaps with the wing and never comes away from it.
 */
final class PyrotitanWings {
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
    private record Sheet(int columns, Edge a, Edge b) { }
    private static final float[] UV = new float[4];
    private static final Sheet[] SHEETS = load();
    private PyrotitanWings() { }

    private static Sheet[] load() {
        String file = "/assets/ucdm/bbmodel/pyrotitan_wings.json";
        try (var in = Objects.requireNonNull(PyrotitanWings.class.getResourceAsStream(file), file); var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            for (int i = 0; i < 4; i++) UV[i] = json.getAsJsonArray("uv").get(i).getAsFloat();
            JsonArray list = json.getAsJsonArray("membranes");
            Sheet[] out = new Sheet[list.size()];
            for (int i = 0; i < out.length; i++) {
                JsonObject sheet = list.get(i).getAsJsonObject();
                out[i] = new Sheet(sheet.get("columns").getAsInt(), Edge.read(sheet.getAsJsonArray("a")), Edge.read(sheet.getAsJsonArray("b")));
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void render(BbModel model, BbModel.Pose pose, PoseStack stack, VertexConsumer vertices, int light, int overlay, int color) {
        for (Sheet sheet : SHEETS) {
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
                corner(vertices, p, u0, v0, normal, light, overlay, color); corner(vertices, q, u1, v0, normal, light, overlay, color);
                corner(vertices, r, u1, v1, normal, light, overlay, color); corner(vertices, s, u0, v1, normal, light, overlay, color);
            }
        }
    }
    private static void corner(VertexConsumer vertices, Vector3f at, float u, float v, Vector3f normal, int light, int overlay, int color) {
        vertices.addVertex(at.x, at.y, at.z).setColor(color).setUv(UV[0] + (UV[2] - UV[0]) * u, UV[1] + (UV[3] - UV[1]) * v)
                .setOverlay(overlay).setLight(light).setNormal(normal.x, normal.y, normal.z);
    }
}
