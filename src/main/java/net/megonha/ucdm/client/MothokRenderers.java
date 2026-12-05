package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.MothokEntity;
import net.megonha.ucdm.entity.MothokSpikeEntity;
import net.megonha.ucdm.entity.MothokThornEntity;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Renderers and small models for Mothok and its two kinds of spikes. */
public final class MothokRenderers {
    private MothokRenderers() { }

    /** Mothok at twice the model's size. */
    public static class Boss extends MobRenderer<MothokEntity, MothokModel> {
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/mothok.png");
        public Boss(EntityRendererProvider.Context context) { super(context, new MothokModel(context.bakeLayer(MothokModel.LAYER_LOCATION)), 2.5F); }
        @Override protected void scale(MothokEntity entity, PoseStack pose, float partialTick) { pose.scale(2, 2, 2); }
        /** During the leap the whole body pitches along its arc: nose up while rising, nose down while diving. */
        @Override protected void setupRotations(MothokEntity entity, PoseStack pose, float bob, float yaw, float partialTick, float scale) {
            super.setupRotations(entity, pose, bob, yaw, partialTick, scale);
            if (!entity.isAirborne()) return;
            double rise = entity.getY() - entity.yo, run = Math.sqrt(Math.pow(entity.getX() - entity.xo, 2) + Math.pow(entity.getZ() - entity.zo, 2));
            float pitch = Mth.clamp((float) Math.toDegrees(Math.atan2(rise, Math.max(0.05, run))), -35, 35);
            float pivot = entity.getBbHeight() / 2;
            pose.translate(0, pivot, 0); pose.mulPose(Axis.XP.rotationDegrees(pitch)); pose.translate(0, -pivot, 0);
        }
        @Override public ResourceLocation getTextureLocation(MothokEntity entity) { return TEXTURE; }
    }

    /** A four-tier stone spike (36 px tall), modelled with +y up because it is drawn without the mob flip. */
    public static class SpikeModel extends Model {
        public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "mothok_spike"), "main");
        public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/mothok_spike.png");
        private final ModelPart root;
        public SpikeModel(ModelPart root) { super(RenderType::entityCutoutNoCull); this.root = root; }
        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("spike", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-3, 0, -3, 6, 10, 6).texOffs(0, 16).addBox(-2, 10, -2, 4, 10, 4)
                    .texOffs(0, 32).addBox(-1, 20, -1, 2, 10, 2).texOffs(0, 46).addBox(-0.5F, 30, -0.5F, 1, 6, 1), PartPose.ZERO);
            return LayerDefinition.create(mesh, 32, 64);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    public static class Spike extends EntityRenderer<MothokSpikeEntity> {
        private static final float SCALE = 1.6F, HEIGHT = 36 / 16F * SCALE;
        private final SpikeModel model;
        public Spike(EntityRendererProvider.Context context) { super(context); model = new SpikeModel(context.bakeLayer(SpikeModel.LAYER_LOCATION)); }
        @Override public void render(MothokSpikeEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float extension = entity.extension(partial);
            if (extension <= 0) return;
            pose.pushPose();
            pose.translate(0, (extension - 1) * HEIGHT, 0);   // bursts up out of the ground and sinks back into it
            pose.mulPose(Axis.YP.rotationDegrees(entity.getYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(entity.getId()) * 10));   // each spike leans a little differently
            float size = SCALE * (0.85F + (entity.getId() % 5) * 0.08F);
            pose.scale(size, size, size);
            model.renderToBuffer(pose, buffers.getBuffer(model.renderType(SpikeModel.TEXTURE)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            pose.popPose();
        }
        @Override public ResourceLocation getTextureLocation(MothokSpikeEntity entity) { return SpikeModel.TEXTURE; }
    }

    /** A thin thorn pointing along +z: shaft, collar at the back and a pale tip. */
    public static class ThornModel extends Model {
        public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "mothok_thorn"), "main");
        public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/mothok_thorn.png");
        private final ModelPart root;
        public ThornModel(ModelPart root) { super(RenderType::entityCutoutNoCull); this.root = root; }
        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("thorn", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-1, -1, -6, 2, 2, 12).texOffs(0, 16).addBox(-1.5F, -1.5F, -7, 3, 3, 2)
                    .texOffs(12, 16).addBox(-0.5F, -0.5F, 6, 1, 1, 4), PartPose.ZERO);
            return LayerDefinition.create(mesh, 32, 32);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    public static class Thorn extends EntityRenderer<MothokThornEntity> {
        private final ThornModel model;
        public Thorn(EntityRendererProvider.Context context) { super(context); model = new ThornModel(context.bakeLayer(ThornModel.LAYER_LOCATION)); }
        @Override public void render(MothokThornEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            pose.translate(0, 0.25, 0);
            pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, entity.yRotO, entity.getYRot())));
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partial, entity.xRotO, entity.getXRot())));
            pose.scale(1.6F, 1.6F, 1.6F);
            model.renderToBuffer(pose, buffers.getBuffer(model.renderType(ThornModel.TEXTURE)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            pose.popPose();
        }
        @Override public ResourceLocation getTextureLocation(MothokThornEntity entity) { return ThornModel.TEXTURE; }
    }
}
