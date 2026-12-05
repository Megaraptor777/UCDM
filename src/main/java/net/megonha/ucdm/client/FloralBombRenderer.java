package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.FloralBombEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Floral Bomb in flight: a flower bud tumbling slowly, its pod throbbing faster and faster while its petals peel
 * open, with the seeds and pistil glowing through.
 */
public class FloralBombRenderer extends EntityRenderer<FloralBombEntity> {
    private final FloralBombModel model;
    public FloralBombRenderer(EntityRendererProvider.Context context) {
        super(context); model = new FloralBombModel(context.bakeLayer(FloralBombModel.LAYER));
    }
    @Override public void render(FloralBombEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = entity.tickCount + partialTick, ripeness = Mth.clamp(age / 30F, 0, 1);
        float pulse = 1 + (0.05F + 0.08F * ripeness) * Mth.sin(age * (0.4F + ripeness * 0.8F));
        pose.pushPose();
        pose.translate(0, entity.getBbHeight() / 2, 0);
        pose.mulPose(Axis.YP.rotationDegrees(age * 6)); pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(age * 0.15F) * 20));
        pose.scale(-3.5F * pulse, -3.5F * pulse, 3.5F * pulse);
        model.open(ripeness);
        model.renderToBuffer(pose, buffers.getBuffer(model.renderType(FloralBombModel.TEXTURE)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(FloralBombModel.GLOW)), 15728880, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }
    @Override public ResourceLocation getTextureLocation(FloralBombEntity entity) { return FloralBombModel.TEXTURE; }
}
