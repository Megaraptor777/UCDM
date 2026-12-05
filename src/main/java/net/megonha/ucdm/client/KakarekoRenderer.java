package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.KakarekoEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** Rendered at twice the model's size; the red eye glows in the dark through an emissive layer. */
public class KakarekoRenderer extends MobRenderer<KakarekoEntity, KakarekoModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/kakareko.png");
    private static final RenderType EYE = RenderType.eyes(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/kakareko_eye.png"));
    public KakarekoRenderer(EntityRendererProvider.Context context) {
        super(context, new KakarekoModel(context.bakeLayer(KakarekoModel.LAYER_LOCATION)), 1.6F);
        addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return EYE; } });
    }
    @Override protected void scale(KakarekoEntity entity, PoseStack pose, float partialTick) { pose.scale(2, 2, 2); }
    @Override public ResourceLocation getTextureLocation(KakarekoEntity entity) { return TEXTURE; }
}
