package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.MadeInSauronEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;

/**
 * Made In Sauron at 2.5x, its lava cracks, burning eyes and flaming sail glowing in the dark. Frozen in the Laboratório
 * Maximus's chamber, the glow goes out and a layer of ice covers it.
 */
public class SauronRenderer extends MobRenderer<MadeInSauronEntity, MadeInSauronModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/made_in_sauron.png");
    private static final ResourceLocation FROST = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/made_in_sauron_frost.png");
    private static final RenderType GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/made_in_sauron_glow.png"));

    public SauronRenderer(EntityRendererProvider.Context context) {
        super(context, new MadeInSauronModel(context.bakeLayer(MadeInSauronModel.LAYER_LOCATION)), 1.4F);
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return GLOW; }
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MadeInSauronEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (!entity.isFrozen()) super.render(pose, buffers, light, entity, swing, amount, partial, age, yaw, pitch);
            }
        });
        // The ice: a pale blue, frosted, see-through skin over its own.
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MadeInSauronEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (!entity.isFrozen()) return;
                getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(FROST)), light,
                        LivingEntityRenderer.getOverlayCoords(entity, 0), 0xFFFFFFFF);
            }
        });
    }

    @Override protected void scale(MadeInSauronEntity entity, PoseStack pose, float partialTick) {
        pose.scale(2.5F, 2.5F, 2.5F);
    }

    @Override public ResourceLocation getTextureLocation(MadeInSauronEntity entity) { return TEXTURE; }
}
