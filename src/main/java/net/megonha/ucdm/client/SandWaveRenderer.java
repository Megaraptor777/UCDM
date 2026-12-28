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

/** Seven columns of sand with a crest that curls forward; the ones a wall has stopped are gone. */
public class SandWaveRenderer extends EntityRenderer<SandWaveEntity> {
    private final BlockRenderDispatcher blocks;
    public SandWaveRenderer(EntityRendererProvider.Context context) { super(context); blocks = context.getBlockRenderDispatcher(); }
    @Override public void render(SandWaveEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose(); pose.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));
        float age = entity.tickCount + partial; double rise = Math.min(1, age / 3), sink = 1 - entity.fading(partial, 5);
        for (int i = 0; i < SandWaveEntity.WIDE; i++) for (int y = 0; y < SandWaveEntity.HIGH; y++) {
            if (!entity.runs(i)) continue;
            double x = SandWaveEntity.WIDE / 2 - i, tall = (y + 0.35 * Math.sin(age * 0.6 + i * 1.3)) * rise * sink; if (Math.abs(x) == 3 && y == SandWaveEntity.HIGH - 1) continue;
            pose.pushPose(); pose.translate(x - 0.5, tall - (y == 0 ? 0.3 : 0), y * y * 0.075 + Math.sin(age * 0.5 + (x + y) * 0.8) * 0.18 - 0.5);
            blocks.renderSingleBlock(Blocks.SAND.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY); pose.popPose();
        }
        pose.popPose(); super.render(entity, yaw, partial, pose, buffers, light);
    }
    @Override public ResourceLocation getTextureLocation(SandWaveEntity entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
