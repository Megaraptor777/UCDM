package net.megonha.ucdm.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where a boss's model has some points (an eye, the palms) and its hitboxes on each tick of each of its animations, measured
 * on the model itself by its Recursos/.../exportar_modelo.py: blocks to its right, up and ahead of its feet. Read from the jar,
 * so the server knows it too.
 */
final class ModelPaths {
    private record Path(boolean loop, float stride, Map<String, float[]> points) { }
    private final Map<String, Path> paths = new HashMap<>();

    ModelPaths(String model) {
        String file = "/assets/ucdm/bbmodel/" + model + "_paths.json";
        try (var in = Objects.requireNonNull(ModelPaths.class.getResourceAsStream(file), file); var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                JsonObject path = entry.getValue().getAsJsonObject();
                Map<String, float[]> points = new HashMap<>();
                for (var point : path.getAsJsonObject("pontos").entrySet()) points.put(point.getKey(), floats(point.getValue().getAsJsonArray()));
                paths.put(entry.getKey(), new Path(path.get("loop").getAsBoolean(), path.get("passada").getAsFloat(), points));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    Vec3 at(String animation, String point, float tick) {
        Path path = paths.get(animation);
        float[] p = path.points.get(point);
        int ticks = p.length / 3 - 1;
        float t = path.loop ? Mth.positiveModulo(tick, ticks) :   // a gait counts backwards when it backs away
                Mth.clamp(tick, 0, ticks);
        int i = Math.min((int) t, ticks - 1);
        float u = t - i;
        i *= 3;
        return new Vec3(Mth.lerp(u, p[i], p[i + 3]), Mth.lerp(u, p[i + 1], p[i + 4]), Mth.lerp(u, p[i + 2], p[i + 5]));
    }
    /** How many blocks one loop of a gait covers. */
    float stride(String gait) { return paths.get(gait).stride; }

    private static float[] floats(JsonArray array) {
        float[] out = new float[array.size()];
        for (int i = 0; i < out.length; i++) out[i] = array.get(i).getAsFloat();
        return out;
    }
}
