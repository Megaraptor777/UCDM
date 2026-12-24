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
 * Where Mater Natura Gaia's model is on each tick of each of its animations, measured on the model itself by
 * Recursos/gaia/exportar_modelo.py: blocks to its right, up and ahead of its feet. Read from the jar, so the server knows it too.
 */
public final class GaiaPaths {
    /** Hitbox by hitbox, in the order of {@link MaterNaturaGaiaEntity}'s parts. */
    static final String[] PARTS = {"cabeca", "pescoco_alto", "pescoco_baixo", "peito", "quadril", "patas_frente", "patas_tras", "cauda_1", "cauda_2", "cauda_3"};

    /** One animation: the jaws, the base of the head, the hitboxes, how many degrees downward the snout points in it, and the blocks a turn of it covers (0: none). */
    public record Path(float aim, float stride, boolean loop, int ticks, float[] mouth, float[] neck, float[][] parts) {
        Vec3 at(float[] points, float tick) {
            float t = loop ? tick % ticks : Mth.clamp(tick, 0, ticks);
            int i = Math.min((int) t, ticks - 1);
            float u = t - i;
            i *= 3;
            return new Vec3(Mth.lerp(u, points[i], points[i + 3]), Mth.lerp(u, points[i + 1], points[i + 4]), Mth.lerp(u, points[i + 2], points[i + 5]));
        }
    }
    private static final Map<String, Path> PATHS = load();
    private GaiaPaths() { }

    public static Path of(String animation) { return PATHS.get(animation); }

    private static Map<String, Path> load() {
        String file = "/assets/ucdm/bbmodel/mater_natura_gaia_paths.json";
        try (var in = Objects.requireNonNull(GaiaPaths.class.getResourceAsStream(file), file); var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            Map<String, Path> paths = new HashMap<>();
            for (var entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                JsonObject path = entry.getValue().getAsJsonObject(), boxes = path.getAsJsonObject("partes");
                float[] mouth = floats(path.getAsJsonArray("boca"));
                float[][] parts = new float[PARTS.length][];
                for (int i = 0; i < PARTS.length; i++) parts[i] = floats(boxes.getAsJsonArray(PARTS[i]));
                paths.put(entry.getKey(), new Path(path.get("mira").getAsFloat(), path.get("passada").getAsFloat(), path.get("loop").getAsBoolean(), mouth.length / 3 - 1, mouth, floats(path.getAsJsonArray("pescoco")), parts));
            }
            return Map.copyOf(paths);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
    private static float[] floats(JsonArray array) {
        float[] out = new float[array.size()];
        for (int i = 0; i < out.length; i++) out[i] = array.get(i).getAsFloat();
        return out;
    }
}
