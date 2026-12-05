package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.megonha.ucdm.entity.TerrorTornadoEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * A black funnel that widens upward. Each band is a ring of quads whose opacity follows spiral stripes
 * that turn over time, so the column appears to spin.
 */
public class TerrorTornadoRenderer extends EntityRenderer<TerrorTornadoEntity> {
    private static final int BANDS = 20, SEGMENTS = 18;
    private static final float HEIGHT = 10;
    public TerrorTornadoRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(TerrorTornadoEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose();
        float time = entity.tickCount + partial, fadeIn = Math.min(1, time / 8);
        for (int band = 0; band < BANDS; band++) {
            float y0 = band * HEIGHT / BANDS, y1 = (band + 1) * HEIGHT / BANDS;
            float r0 = radius(y0, time), r1 = radius(y1, time);
            float wobble0 = Mth.sin(time * 0.15F + y0 * 0.4F) * 0.4F, wobble1 = Mth.sin(time * 0.15F + y1 * 0.4F) * 0.4F;
            for (int segment = 0; segment < SEGMENTS; segment++) {
                float a = segment * Mth.TWO_PI / SEGMENTS, b = (segment + 1) * Mth.TWO_PI / SEGMENTS;
                float stripe = 0.5F + 0.5F * Mth.sin(a * 3 - time * 0.9F + y0 * 0.8F);
                int alpha = (int) ((110 + 120 * stripe) * fadeIn), shade = (int) (8 + 30 * stripe);
                vertex(vertices, matrix, wobble0 + Mth.cos(a) * r0, y0, Mth.sin(a) * r0, shade, alpha);
                vertex(vertices, matrix, wobble0 + Mth.cos(b) * r0, y0, Mth.sin(b) * r0, shade, alpha);
                vertex(vertices, matrix, wobble1 + Mth.cos(b) * r1, y1, Mth.sin(b) * r1, shade, alpha);
                vertex(vertices, matrix, wobble1 + Mth.cos(a) * r1, y1, Mth.sin(a) * r1, shade, alpha);
            }
        }
        super.render(entity, yaw, partial, pose, buffers, light);
    }
    private static float radius(float height, float time) { return 0.7F + height * 0.24F + Mth.sin(time * 0.3F + height) * 0.08F; }
    private static void vertex(VertexConsumer vertices, Matrix4f matrix, float x, float y, float z, int shade, int alpha) {
        vertices.addVertex(matrix, x, y, z).setColor(shade, shade, shade + 6, alpha);
    }
    @Override public ResourceLocation getTextureLocation(TerrorTornadoEntity entity) { return ResourceLocation.withDefaultNamespace("textures/block/black_concrete.png"); }
}
