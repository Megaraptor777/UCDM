package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.ArkarnisEntity;
import net.megonha.ucdm.entity.ArvorisEntity;
import net.megonha.ucdm.entity.BananosaurusEntity;
import net.megonha.ucdm.entity.FlighterEntity;
import net.megonha.ucdm.entity.MmEntity;
import net.megonha.ucdm.entity.TerrasharkEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Renderers of the Monster Update III creatures. The Bananossauro is drawn at 2.8 times its model's size (+40% since
 * 0.18.0), the MM and the Terrashark at twice their models' size, the Arkarnis at 1.7 times, the Arvoris at 70% (its young at half that); the Arkarnis fades to translucent while it
 * stalks (its red eyes stay lit).
 */
public final class Monster3Renderers {
    private Monster3Renderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }

    public static class Arkarnis extends MobRenderer<ArkarnisEntity, ArkarnisModel> {
        private static final ResourceLocation TEXTURE = texture("arkarnis");
        private static final RenderType EYES = RenderType.eyes(texture("arkarnis_glow"));
        public Arkarnis(EntityRendererProvider.Context context) {
            super(context, new ArkarnisModel(context.bakeLayer(ArkarnisModel.LAYER_LOCATION)), 1.7F);
            addLayer(new RenderLayer<>(this) {
                @Override public void render(PoseStack pose, MultiBufferSource buffer, int light, ArkarnisEntity entity, float swing, float amount, float partialTick,
                                             float age, float yaw, float pitch) {
                    ArkarnisModel model = getParentModel();
                    model.solid = true;
                    model.renderToBuffer(pose, buffer.getBuffer(EYES), 0xF00000, OverlayTexture.NO_OVERLAY);
                    model.solid = false;
                }
            });
        }
        @Override protected void scale(ArkarnisEntity entity, PoseStack pose, float partialTick) { pose.scale(1.7F, 1.7F, 1.7F); }
        /** Always the translucent pass, so the stalking fade can draw (fully opaque when it is not stalking). */
        @Override protected RenderType getRenderType(ArkarnisEntity entity, boolean bodyVisible, boolean translucent, boolean glowing) {
            return bodyVisible ? RenderType.entityTranslucent(TEXTURE) : super.getRenderType(entity, bodyVisible, translucent, glowing);
        }
        @Override public ResourceLocation getTextureLocation(ArkarnisEntity entity) { return TEXTURE; }
    }

    public static class Arvoris extends MobRenderer<ArvorisEntity, ArvorisModel> {
        private static final ResourceLocation TEXTURE = texture("arvoris");
        private static final RenderType EYES = RenderType.eyes(texture("arvoris_glow"));
        public Arvoris(EntityRendererProvider.Context context) {
            super(context, new ArvorisModel(context.bakeLayer(ArvorisModel.LAYER_LOCATION)), 0.5F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return EYES; } });
        }
        @Override protected void scale(ArvorisEntity entity, PoseStack pose, float partialTick) {
            float scale = entity.isBaby() ? 0.35F : 0.7F;
            pose.scale(scale, scale, scale);
        }
        @Override public ResourceLocation getTextureLocation(ArvorisEntity entity) { return TEXTURE; }
    }

    public static class Mm extends MobRenderer<MmEntity, MmModel> {
        private static final ResourceLocation TEXTURE = texture("mm"), ASLEEP = texture("mm_asleep");
        public Mm(EntityRendererProvider.Context context) { super(context, new MmModel(context.bakeLayer(MmModel.LAYER_LOCATION)), 1.4F); }
        @Override protected void scale(MmEntity entity, PoseStack pose, float partialTick) { pose.scale(2, 2, 2); }
        @Override public ResourceLocation getTextureLocation(MmEntity entity) { return entity.sleepBlend > 0.4F ? ASLEEP : TEXTURE; }   // its eyes shut as it sits down
    }

    public static class Bananosaurus extends MobRenderer<BananosaurusEntity, BananosaurusModel> {
        private static final ResourceLocation TEXTURE = texture("bananosaurus");
        public Bananosaurus(EntityRendererProvider.Context context) { super(context, new BananosaurusModel(context.bakeLayer(BananosaurusModel.LAYER_LOCATION)), 3.4F); }
        @Override protected void scale(BananosaurusEntity entity, PoseStack pose, float partialTick) { pose.scale(2.8F, 2.8F, 2.8F); }
        @Override public ResourceLocation getTextureLocation(BananosaurusEntity entity) { return TEXTURE; }
    }

    public static class Terrashark extends MobRenderer<TerrasharkEntity, TerrasharkModel> {
        private static final ResourceLocation TEXTURE = texture("terrashark");
        public Terrashark(EntityRendererProvider.Context context) { super(context, new TerrasharkModel(context.bakeLayer(TerrasharkModel.LAYER_LOCATION)), 1.6F); }
        @Override protected void scale(TerrasharkEntity entity, PoseStack pose, float partialTick) { pose.scale(2, 2, 2); }
        @Override public ResourceLocation getTextureLocation(TerrasharkEntity entity) { return TEXTURE; }
    }

    /**
     * The model's body floats a block over its feet in Blockbench; it is lowered onto the hitbox (on foot, onto its legs). Asleep on a ceiling,
     * it rolls belly up, its belly against the rock at the top of the hitbox.
     */
    public static class Flighter extends MobRenderer<FlighterEntity, FlighterModel> {
        private static final ResourceLocation TEXTURE = texture("flighter");
        private static final RenderType EYES = RenderType.eyes(texture("flighter_glow"));
        public Flighter(EntityRendererProvider.Context context) {
            super(context, new FlighterModel(context.bakeLayer(FlighterModel.LAYER_LOCATION)), 0.8F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return EYES; } });
        }
        /** On foot it stands on its legs, whose feet reach a little under the belly's resting height (1.14 px). */
        @Override protected void scale(FlighterEntity entity, PoseStack pose, float partialTick) {
            float walk = net.minecraft.util.Mth.lerp(partialTick, entity.walkBlendO, entity.walkBlend);
            pose.translate(0, 1.0 - walk * 1.14 / 16, 0);
        }
        /** Pitched nose down into the dive. */
        @Override protected void setupRotations(FlighterEntity entity, PoseStack pose, float bob, float yBodyRot, float partialTick, float scale) {
            super.setupRotations(entity, pose, bob, yBodyRot, partialTick, scale);
            float dive = net.minecraft.util.Mth.lerp(partialTick, entity.diveBlendO, entity.diveBlend);
            if (dive > 0) pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(35 * dive));
            float roost = net.minecraft.util.Mth.lerp(partialTick, entity.roostBlendO, entity.roostBlend);
            if (roost > 0) {   // rolled over about its middle: the belly (0.3 up, before) ends at the top of the hitbox
                double axis = (entity.getBbHeight() + 0.3) / 2;
                pose.translate(0, axis, 0);
                pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(180 * roost));
                pose.translate(0, -axis, 0);
            }
        }
        @Override public ResourceLocation getTextureLocation(FlighterEntity entity) { return TEXTURE; }
    }
}
