package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.MonsterUpdate8;
import net.megonha.ucdm.entity.SauronyxEntity;
import net.megonha.ucdm.entity.ShogallaEntity;
import net.megonha.ucdm.entity.StegasEntity;
import net.megonha.ucdm.entity.StegasSpikeEntity;
import net.megonha.ucdm.entity.UlliemurusEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renderers of Monster Update VIII, each drawn at its scale (young ones at half of it). The Sauronyx comes green or
 * rusty brown, with its sail and eyes glowing; the Shogalla's eyes glow. The Stegas's spikes are big red darts.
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

    public static class Sauronyx extends MobRenderer<SauronyxEntity, SauronyxModel> {
        private static final ResourceLocation[] TEXTURES = {texture("sauronyx"), texture("sauronyx_rusted")};
        private static final RenderType[] GLOW = {RenderType.eyes(texture("sauronyx_glow")), RenderType.eyes(texture("sauronyx_rusted_glow"))};
        public Sauronyx(EntityRendererProvider.Context context) {
            super(context, new SauronyxModel(context.bakeLayer(SauronyxModel.LAYER_LOCATION)), 2.2F);
            addLayer(new EyesLayer<>(this) {
                private SauronyxEntity current;
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, SauronyxEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                    current = entity; super.render(pose, buffers, light, entity, swing, amount, partial, age, yaw, pitch);
                }
                @Override public RenderType renderType() { return GLOW[current == null ? 0 : current.variant()]; }
            });
        }
        @Override protected void scale(SauronyxEntity entity, PoseStack pose, float partial) { Monster8Renderers.scale(entity, pose, MonsterUpdate8.SAURONYX_SCALE); }
        @Override public ResourceLocation getTextureLocation(SauronyxEntity entity) { return TEXTURES[entity.variant()]; }
        @Override public boolean shouldRender(SauronyxEntity entity, Frustum frustum, double x, double y, double z) { return visible(entity, frustum, 8) || super.shouldRender(entity, frustum, x, y, z); }
    }
    public static class Shogalla extends MobRenderer<ShogallaEntity, ShogallaModel> {
        private static final ResourceLocation TEXTURE = texture("shogalla");
        private static final RenderType GLOW = RenderType.eyes(texture("shogalla_glow"));
        public Shogalla(EntityRendererProvider.Context context) {
            super(context, new ShogallaModel(context.bakeLayer(ShogallaModel.LAYER_LOCATION)), 4F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
        }
        @Override protected void scale(ShogallaEntity entity, PoseStack pose, float partial) { Monster8Renderers.scale(entity, pose, MonsterUpdate8.SHOGALLA_SCALE); }
        @Override public ResourceLocation getTextureLocation(ShogallaEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(ShogallaEntity entity, Frustum frustum, double x, double y, double z) { return visible(entity, frustum, 8) || super.shouldRender(entity, frustum, x, y, z); }
    }
    public static class Stegas extends MobRenderer<StegasEntity, StegasModel> {
        private static final ResourceLocation TEXTURE = texture("stegas");
        public Stegas(EntityRendererProvider.Context context) { super(context, new StegasModel(context.bakeLayer(StegasModel.LAYER_LOCATION)), 2F); }
        @Override protected void scale(StegasEntity entity, PoseStack pose, float partial) { Monster8Renderers.scale(entity, pose, MonsterUpdate8.STEGAS_SCALE); }
        @Override public ResourceLocation getTextureLocation(StegasEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(StegasEntity entity, Frustum frustum, double x, double y, double z) { return visible(entity, frustum, 6) || super.shouldRender(entity, frustum, x, y, z); }
    }
    public static class Ulliemurus extends MobRenderer<UlliemurusEntity, UlliemurusModel> {
        private static final ResourceLocation TEXTURE = texture("ulliemurus");
        public Ulliemurus(EntityRendererProvider.Context context) { super(context, new UlliemurusModel(context.bakeLayer(UlliemurusModel.LAYER_LOCATION)), 3.5F); }
        @Override protected void scale(UlliemurusEntity entity, PoseStack pose, float partial) { Monster8Renderers.scale(entity, pose, MonsterUpdate8.ULLIEMURUS_SCALE); }
        @Override public ResourceLocation getTextureLocation(UlliemurusEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(UlliemurusEntity entity, Frustum frustum, double x, double y, double z) { return visible(entity, frustum, 9) || super.shouldRender(entity, frustum, x, y, z); }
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
