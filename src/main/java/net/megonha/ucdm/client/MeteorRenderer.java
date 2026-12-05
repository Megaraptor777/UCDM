package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.MeteorEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

public class MeteorRenderer extends EntityRenderer<MeteorEntity> {
    private final net.minecraft.client.renderer.block.BlockRenderDispatcher blocks;
    public MeteorRenderer(EntityRendererProvider.Context context) { super(context); blocks = context.getBlockRenderDispatcher(); }
    @Override public void render(MeteorEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.scale(2.5F, 2.5F, 2.5F);
        pose.translate(-0.5, 0, -0.5);
        blocks.renderSingleBlock(Blocks.MAGMA_BLOCK.defaultBlockState(), pose, buffers, 15728880, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }
    @Override public ResourceLocation getTextureLocation(MeteorEntity entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
