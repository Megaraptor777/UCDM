package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.LightMirrorEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** A mirror of solid light: a pane of glass-like light in a golden frame with the seven gems (texture: Recursos/monochromatic/espelho.py). */
public class LightMirrorRenderer extends EntityRenderer<LightMirrorEntity> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/light_mirror.png");
    /** x0, y0, x1, y1, half depth in pixels from the middle of the mirror: the four bars, their corners and the crest. */
    private static final float[][] FRAME = {{-21, -28, -17, 28, 1.5F}, {17, -28, 21, 28, 1.5F}, {-17, 24, 17, 28, 1.5F}, {-17, -28, 17, -24, 1.5F},
            {-23, 22, -15, 30, 2.5F}, {15, 22, 23, 30, 2.5F}, {-23, -30, -15, -22, 2.5F}, {15, -30, 23, -22, 2.5F}, {-7, 28, 7, 32, 2}, {-7, -32, 7, -28, 2}};
    private static final float[][] GEMS = {{-21, 24}, {17, 24}, {-21, -2}, {17, -2}, {-21, -28}, {17, -28}, {-2, 27}};

    public LightMirrorRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public void render(LightMirrorEntity mirror, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = mirror.tickCount + partial, grown = Mth.clamp(age / 8, 0, 1), bob = Mth.sin(age * 0.12F + mirror.index() * 2) * 0.12F;
        pose.pushPose();
        pose.translate(0, mirror.getBbHeight() / 2 + bob, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-mirror.getViewYRot(partial))); pose.mulPose(Axis.XP.rotationDegrees(mirror.getViewXRot(partial)));
        pose.scale(grown / 16, (1 - (1 - grown) * (1 - grown)) / 16, grown / 16);
        VertexConsumer vertices = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
        for (float[] bar : FRAME) box(pose, vertices, bar[0], bar[1], bar[2], bar[3], bar[4], 32, 0, 48, 16, 255);
        for (int i = 0; i < GEMS.length; i++) box(pose, vertices, GEMS[i][0], GEMS[i][1], GEMS[i][0] + 4, GEMS[i][1] + 4, 3.2F, 32 + i % 4 * 8, 16 + i / 4 * 8, 40 + i % 4 * 8, 24 + i / 4 * 8, 255);
        box(pose, vertices, -17, -24, 17, 24, 0.5F, 0, 0, 32, 48, 200 + (int) (30 * Mth.sin(age * 0.3F)));
        pose.popPose();
        super.render(mirror, yaw, partial, pose, buffers, light);
    }
    private static void box(PoseStack pose, VertexConsumer out, float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1, int alpha) {
        var at = pose.last(); u0 /= 64; u1 /= 64; v0 /= 64; v1 /= 64;
        face(at, out, x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z, u0, v0, u1, v1, 0, 0, 1, alpha);
        face(at, out, x1, y0, -z, x0, y0, -z, x0, y1, -z, x1, y1, -z, u0, v0, u1, v1, 0, 0, -1, alpha);
        face(at, out, x1, y0, z, x1, y0, -z, x1, y1, -z, x1, y1, z, u0, v0, u1, v1, 1, 0, 0, alpha);
        face(at, out, x0, y0, -z, x0, y0, z, x0, y1, z, x0, y1, -z, u0, v0, u1, v1, -1, 0, 0, alpha);
        face(at, out, x0, y1, z, x1, y1, z, x1, y1, -z, x0, y1, -z, u0, v0, u1, v1, 0, 1, 0, alpha);
        face(at, out, x0, y0, -z, x1, y0, -z, x1, y0, z, x0, y0, z, u0, v0, u1, v1, 0, -1, 0, alpha);
    }
    private static void face(PoseStack.Pose at, VertexConsumer out, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
                             float u0, float v0, float u1, float v1, float nx, float ny, float nz, int alpha) {
        vertex(at, out, ax, ay, az, u0, v1, nx, ny, nz, alpha); vertex(at, out, bx, by, bz, u1, v1, nx, ny, nz, alpha);
        vertex(at, out, cx, cy, cz, u1, v0, nx, ny, nz, alpha); vertex(at, out, dx, dy, dz, u0, v0, nx, ny, nz, alpha);
    }
    private static void vertex(PoseStack.Pose at, VertexConsumer out, float x, float y, float z, float u, float v, float nx, float ny, float nz, int alpha) {
        out.addVertex(at, x, y, z).setColor(255, 255, 255, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(at, nx, ny, nz);
    }
    @Override public ResourceLocation getTextureLocation(LightMirrorEntity mirror) { return TEXTURE; }
}
