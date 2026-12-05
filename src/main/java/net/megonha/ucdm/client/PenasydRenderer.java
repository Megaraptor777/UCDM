package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.PenasydEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class PenasydRenderer extends MobRenderer<PenasydEntity, PenasydModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/penasyd.png");
    public PenasydRenderer(EntityRendererProvider.Context context) {
        super(context, new PenasydModel(context.bakeLayer(PenasydModel.LAYER_LOCATION)), 1F); addLayer(new PenasydArmLayer(this));
    }
    @Override public ResourceLocation getTextureLocation(PenasydEntity entity) { return TEXTURE; }
}
