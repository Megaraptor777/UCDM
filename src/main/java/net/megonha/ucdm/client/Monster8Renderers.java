package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.MonsterUpdate8;
import net.megonha.ucdm.entity.StegasEntity;
import net.megonha.ucdm.entity.StegasSpikeEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renderers of the Stegas of Monster Update VIII (young ones at half its size) and of its spikes, big red darts.
 */
public final class Monster8Renderers {
    private Monster8Renderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static void scale(net.minecraft.world.entity.LivingEntity entity, PoseStack pose, float scale) {
        float s = scale * (entity.isBaby() ? 0.5F : 1); pose.scale(s, s, s);
    }
    /** Big creatures overhang their hitboxes: they are drawn while any of the space around them is in view. */
    private static boolean visible(net.minecraft.world.entity.Entity entity, Frustum frustum, double grow) {
        return frustum.isVisible(entity.getBoundingBox().inflate(grow, 2, grow));
    }

    public static class Stegas extends MobRenderer<StegasEntity, StegasModel> {
        private static final ResourceLocation TEXTURE = texture("stegas");
        public Stegas(EntityRendererProvider.Context context) { super(context, new StegasModel(context.bakeLayer(StegasModel.LAYER_LOCATION)), 2F); }
        @Override protected void scale(StegasEntity entity, PoseStack pose, float partial) { Monster8Renderers.scale(entity, pose, MonsterUpdate8.STEGAS_SCALE); }
        @Override public ResourceLocation getTextureLocation(StegasEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(StegasEntity entity, Frustum frustum, double x, double y, double z) { return visible(entity, frustum, 6) || super.shouldRender(entity, frustum, x, y, z); }
    }

    /** The Stegas's spike: the arrow's shape in red, twice as big. */
    public static class Spike extends ArrowRenderer<StegasSpikeEntity> {
        private static final ResourceLocation TEXTURE = texture("stegas_spike");
        public Spike(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(StegasSpikeEntity spike, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose(); pose.scale(2, 2, 2); super.render(spike, yaw, partial, pose, buffers, light); pose.popPose();
        }
        @Override public ResourceLocation getTextureLocation(StegasSpikeEntity spike) { return TEXTURE; }
    }
}
