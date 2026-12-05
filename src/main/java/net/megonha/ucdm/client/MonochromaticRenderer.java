package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.MonochromaticEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class MonochromaticRenderer extends MobRenderer<MonochromaticEntity, MonochromaticModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/monochromatic.png");
    public MonochromaticRenderer(EntityRendererProvider.Context context) {
        super(context, new MonochromaticModel(context.bakeLayer(MonochromaticModel.LAYER_LOCATION)), 2F);
        addLayer(new MonochromaticArmLayer(this));
    }
    @Override protected void scale(MonochromaticEntity entity, PoseStack pose, float partialTick) { pose.scale(3, 3, 3); }
    @Override public void render(MonochromaticEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(entity, yaw, partialTick, pose, buffers, 15728880);
    }
    @Override public ResourceLocation getTextureLocation(MonochromaticEntity entity) { return TEXTURE; }
}
