package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.ZasworderEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class ZasworderRenderer extends MobRenderer<ZasworderEntity, ZasworderModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/zasworder.png");
    public ZasworderRenderer(EntityRendererProvider.Context context) {
        super(context, new ZasworderModel(context.bakeLayer(ZasworderModel.LAYER_LOCATION)), 2F);
    }
    @Override protected void scale(ZasworderEntity entity, PoseStack pose, float partialTick) {
        pose.scale(2F, 2F, 2F);
    }
    @Override public ResourceLocation getTextureLocation(ZasworderEntity entity) { return TEXTURE; }
}
