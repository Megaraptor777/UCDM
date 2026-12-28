package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.MoggerEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

/** What is left of Monster Update VII's renderers, now that its creatures have each its own: the Mogger's block of ice, a real block of ice, tumbling. */
public final class Monster7Renderers {
    private Monster7Renderers() { }
    /** The Mogger's block of ice: a full block of ice, tumbling through the air. */
    public static class IceChunk extends EntityRenderer<MoggerEntity.IceChunk> {
        private final net.minecraft.client.renderer.block.BlockRenderDispatcher blocks;
        public IceChunk(EntityRendererProvider.Context context) { super(context); blocks = context.getBlockRenderDispatcher(); }
        @Override public void render(MoggerEntity.IceChunk chunk, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            float spin = (chunk.tickCount + partial) * 18;
            pose.translate(0, 0.45, 0);
            pose.mulPose(Axis.XP.rotationDegrees(spin)); pose.mulPose(Axis.YP.rotationDegrees(spin * 0.7F));
            pose.scale(0.9F, 0.9F, 0.9F);
            pose.translate(-0.5, -0.5, -0.5);
            blocks.renderSingleBlock(Blocks.ICE.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            super.render(chunk, yaw, partial, pose, buffers, light);
        }
        @SuppressWarnings("deprecation")
        @Override public ResourceLocation getTextureLocation(MoggerEntity.IceChunk chunk) { return TextureAtlas.LOCATION_BLOCKS; }
    }
}
