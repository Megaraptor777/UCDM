package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.SandWaveEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

public class SandWaveRenderer extends EntityRenderer<SandWaveEntity> {
    private final BlockRenderDispatcher blocks;
    public SandWaveRenderer(EntityRendererProvider.Context context) { super(context); blocks = context.getBlockRenderDispatcher(); }
    @Override public void render(SandWaveEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose(); pose.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
        for (int x = -6; x <= 6; x++) for (int y = 0; y < 9; y++) {
            pose.pushPose(); pose.translate(x - 0.5, y, Math.sin((x + y) * 0.8) * 0.3 - 0.5);
            blocks.renderSingleBlock(Blocks.SAND.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY); pose.popPose();
        }
        pose.popPose(); super.render(entity, yaw, partial, pose, buffers, light);
    }
    @Override public ResourceLocation getTextureLocation(SandWaveEntity entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
