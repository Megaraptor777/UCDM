package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.MaterNaturaGaiaEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** Gaia as a wooden dragon at 3x: glowing green eyes and spores, and the solar emitter on its head. */
public class GaiaRenderer extends MobRenderer<MaterNaturaGaiaEntity, MaterNaturaGaiaModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/mater_natura_gaia.png");
    private static final RenderType GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/mater_natura_gaia_glow.png"));
    public GaiaRenderer(EntityRendererProvider.Context context) {
        super(context, new MaterNaturaGaiaModel(context.bakeLayer(MaterNaturaGaiaModel.LAYER_LOCATION)), 2F);
        addLayer(new GaiaSolarHeadLayer(this));
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return GLOW; }
            // Camouflaged, the glowing eyes and spores would give it away.
            @Override public void render(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light, MaterNaturaGaiaEntity entity,
                                         float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (!entity.isInvisible()) super.render(pose, buffers, light, entity, swing, amount, partial, age, yaw, pitch);
            }
        });
    }
    @Override protected void scale(MaterNaturaGaiaEntity entity, PoseStack pose, float partialTick) { pose.scale(3, 3, 3); }
    @Override public ResourceLocation getTextureLocation(MaterNaturaGaiaEntity entity) { return TEXTURE; }
}
