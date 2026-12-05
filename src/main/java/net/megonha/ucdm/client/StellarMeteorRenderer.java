package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.StellarMeteorEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

public class StellarMeteorRenderer extends EntityRenderer<StellarMeteorEntity> {
    private final BlockRenderDispatcher blocks;
    public StellarMeteorRenderer(EntityRendererProvider.Context context) { super(context); blocks = context.getBlockRenderDispatcher(); }
    @Override public void render(StellarMeteorEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (entity.hasImpacted() || entity.isInvisible()) return;
        pose.pushPose(); pose.scale(12, 12, 12); pose.translate(-0.5, 0, -0.5);
        blocks.renderSingleBlock(Blocks.GLOWSTONE.defaultBlockState(), pose, buffers, 15728880, OverlayTexture.NO_OVERLAY);
        pose.popPose(); super.render(entity, yaw, partialTick, pose, buffers, light);
    }
    @Override public ResourceLocation getTextureLocation(StellarMeteorEntity entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
