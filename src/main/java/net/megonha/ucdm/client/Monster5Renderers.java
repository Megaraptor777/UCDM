package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.MorangoceratopsEntity;
import net.megonha.ucdm.entity.PipimentoxEntity;
import net.megonha.ucdm.entity.SnakarrotEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renderers of the Monster Update V creatures (the Vegetoscos). The Snakarrot and the Pipimentox are drawn at twice
 * their models' size (the Snakarrot's yellow eyes and the Pipimentox's eyes and mouth glow in the dark, like embers);
 * the Morangoceratops at 2.992 times, 64% of the Bananosaurus's length (its young at half that).
 */
public final class Monster5Renderers {
    private Monster5Renderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    public static final float MORANGOCERATOPS_SCALE = MorangoceratopsEntity.MODEL_SCALE;

    public static class Snakarrot extends MobRenderer<SnakarrotEntity, SnakarrotModel> {
        private static final ResourceLocation TEXTURE = texture("snakarrot");
        private static final RenderType EYES = RenderType.eyes(texture("snakarrot_glow"));
        public Snakarrot(EntityRendererProvider.Context context) {
            super(context, new SnakarrotModel(context.bakeLayer(SnakarrotModel.LAYER_LOCATION)), 1.0F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return EYES; } });
        }
        @Override protected void scale(SnakarrotEntity entity, PoseStack pose, float partialTick) { pose.scale(2, 2, 2); }
        @Override public ResourceLocation getTextureLocation(SnakarrotEntity entity) { return TEXTURE; }
        /** The tail trails well behind the narrow hitbox. */
        @Override public boolean shouldRender(SnakarrotEntity entity, Frustum frustum, double x, double y, double z) {
            return frustum.isVisible(entity.getBoundingBox().inflate(4, 0, 4)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }

    public static class Pipimentox extends MobRenderer<PipimentoxEntity, PipimentoxModel> {
        private static final ResourceLocation TEXTURE = texture("pipimentox");
        private static final RenderType EYES = RenderType.eyes(texture("pipimentox_glow"));
        public Pipimentox(EntityRendererProvider.Context context) {
            super(context, new PipimentoxModel(context.bakeLayer(PipimentoxModel.LAYER_LOCATION)), 1.4F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return EYES; } });
        }
        @Override protected void scale(PipimentoxEntity entity, PoseStack pose, float partialTick) { pose.scale(2, 2, 2); }
        @Override public ResourceLocation getTextureLocation(PipimentoxEntity entity) { return TEXTURE; }
    }

    public static class Morangoceratops extends MobRenderer<MorangoceratopsEntity, MorangoceratopsModel> {
        private static final ResourceLocation TEXTURE = texture("morangoceratops");
        public Morangoceratops(EntityRendererProvider.Context context) { super(context, new MorangoceratopsModel(context.bakeLayer(MorangoceratopsModel.LAYER_LOCATION)), 2.4F); }
        @Override protected void scale(MorangoceratopsEntity entity, PoseStack pose, float partialTick) {
            float s = MORANGOCERATOPS_SCALE * (entity.isBaby() ? 0.5F : 1); pose.scale(s, s, s);
        }
        @Override public ResourceLocation getTextureLocation(MorangoceratopsEntity entity) { return TEXTURE; }
        /** The horns and the tail reach far past the hitbox: draw it whenever any of it could be on screen. */
        @Override public boolean shouldRender(MorangoceratopsEntity entity, Frustum frustum, double x, double y, double z) {
            return frustum.isVisible(entity.getBoundingBox().inflate(5, 0, 5)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }
}
