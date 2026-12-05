package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.VankyuEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Vankyu at model scale, with its cyan veins glowing in the dark and the Cryogenic Blade in the right hand. */
public class VankyuRenderer extends MobRenderer<VankyuEntity, VankyuModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/vankyu.png");
    private static final RenderType GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/vankyu_glow.png"));
    public VankyuRenderer(EntityRendererProvider.Context context) {
        super(context, new VankyuModel(context.bakeLayer(VankyuModel.LAYER_LOCATION)), 1.8F);
        addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
        addLayer(new BladeLayer(this, new CryogenicBladeModel(context.bakeLayer(CryogenicBladeModel.LAYER_LOCATION))));
    }
    @Override public ResourceLocation getTextureLocation(VankyuEntity entity) { return TEXTURE; }

    /** Follows the animated right arm (also during the Glacial Slam); the blade points forward and slightly up from the palm, always fully lit. */
    private static class BladeLayer extends RenderLayer<VankyuEntity, VankyuModel> {
        private final CryogenicBladeModel blade;
        BladeLayer(RenderLayerParent<VankyuEntity, VankyuModel> parent, CryogenicBladeModel blade) { super(parent); this.blade = blade; }
        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, VankyuEntity entity, float swing, float amount,
                                     float partial, float age, float yaw, float pitch) {
            if (!entity.hasBlade() && !entity.isSlamming()) { renderPlanted(pose, buffers, light, entity, partial); return; }
            pose.pushPose();
            getParentModel().translateToSwordHand(pose);
            pose.mulPose(Axis.XP.rotationDegrees(70));
            blade.renderToBuffer(pose, buffers.getBuffer(blade.renderType(CryogenicBladeModel.TEXTURE)), 15728880, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            pose.popPose();
        }

        /**
         * The sentinel's blade, planted point-down at the grip its hands rest on. Fading in, it rises out of the ground
         * (and sinks back when Vankyu leaves the pose), lit by the world so it reads as part of the scene.
         */
        private void renderPlanted(PoseStack pose, MultiBufferSource buffers, int light, VankyuEntity entity, float partial) {
            float weight = VankyuModel.eased(partial, entity.sentinelBlendO, entity.sentinelBlend);
            if (weight <= 0) return;
            float[] grip = VankyuAnimation.PLANTED_GRIP;
            pose.pushPose();
            pose.translate(grip[0] / 16, (grip[1] + (1 - weight) * 46) / 16, grip[2] / 16);   // 46 px buries it entirely
            pose.mulPose(Axis.ZP.rotationDegrees(180));   // the blade model points up; plant it point-down
            blade.renderToBuffer(pose, buffers.getBuffer(blade.renderType(CryogenicBladeModel.TEXTURE)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            pose.popPose();
        }
    }
}
