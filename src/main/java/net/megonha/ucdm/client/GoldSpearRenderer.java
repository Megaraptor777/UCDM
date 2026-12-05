package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.GoldSpearEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class GoldSpearRenderer extends EntityRenderer<GoldSpearEntity> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/gold_spear.png");
    private final GoldSpearModel model;
    public GoldSpearRenderer(EntityRendererProvider.Context context) { super(context); model = new GoldSpearModel(context.bakeLayer(GoldSpearModel.LAYER_LOCATION)); }
    @Override public void render(GoldSpearEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!entity.isStaged()) trail(entity, partial, pose, buffers);
        pose.pushPose(); pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, entity.yRotO, entity.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(90 + Mth.lerp(partial, entity.xRotO, entity.getXRot())));
        pose.scale(-1, -1, 1); pose.translate(0, -1.501, 0);
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), 15728880, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        pose.popPose(); super.render(entity, yaw, partial, pose, buffers, light);
    }

    /** Golden streak through the spear's recent positions: a soft amber glow under a bright, pale-gold core, both tapering away. */
    private void trail(GoldSpearEntity entity, float partial, PoseStack pose, MultiBufferSource buffers) {
        if (entity.trail.size() < 2) return;
        Vec3 here = entity.getPosition(partial);
        Vec3[] points = new Vec3[entity.trail.size() + 1];
        points[0] = Vec3.ZERO;
        int i = 1; for (Vec3 old : entity.trail) points[i++] = old.subtract(here);
        Vec3 camera = entityRenderDispatcher.camera.getPosition().subtract(here);
        VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose();
        strip(vertices, matrix, camera, points, 0.32, 255, 170, 20, 110);
        strip(vertices, matrix, camera, points, 0.11, 255, 240, 160, 235);
    }

    private static void strip(VertexConsumer vertices, Matrix4f matrix, Vec3 camera, Vec3[] points, double halfWidth, int r, int g, int b, int alpha) {
        Vec3[] widths = new Vec3[points.length];
        for (int i = 0; i < points.length; i++) {
            Vec3 tangent = points[Math.min(points.length - 1, i + 1)].subtract(points[Math.max(0, i - 1)]);
            double fade = 1 - (double) i / (points.length - 1);
            widths[i] = tangent.cross(camera.subtract(points[i])).normalize().scale(halfWidth * fade);
        }
        for (int i = 0; i < points.length - 1; i++) {
            int a0 = (int) (alpha * (1 - (double) i / (points.length - 1))), a1 = (int) (alpha * (1 - (double) (i + 1) / (points.length - 1)));
            vertex(vertices, matrix, points[i].add(widths[i]), r, g, b, a0);
            vertex(vertices, matrix, points[i + 1].add(widths[i + 1]), r, g, b, a1);
            vertex(vertices, matrix, points[i + 1].subtract(widths[i + 1]), r, g, b, a1);
            vertex(vertices, matrix, points[i].subtract(widths[i]), r, g, b, a0);
        }
    }

    private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 point, int r, int g, int b, int a) {
        vertices.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z).setColor(r, g, b, a);
    }

    @Override public ResourceLocation getTextureLocation(GoldSpearEntity entity) { return TEXTURE; }
}
