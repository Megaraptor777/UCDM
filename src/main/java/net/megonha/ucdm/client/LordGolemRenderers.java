package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.GolemBoulderEntity;
import net.megonha.ucdm.entity.IdealSpikeEntity;
import net.megonha.ucdm.entity.LordGolemEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.Minecraft;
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
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Lord Golem (three times the model's size) with its glowing cyan seams and red eye, its Ideal Spikes and its torn-out boulders. */
public final class LordGolemRenderers {
    private LordGolemRenderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static final ResourceLocation GOLEM = texture("lord_golem"), GOLEM_GLOW = texture("lord_golem_glow"), SPIKE = texture("ideal_spike"), SPIKE_GLOW = texture("ideal_spike_glow");

    public static class Boss extends MobRenderer<LordGolemEntity, LordGolemModel> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new LordGolemModel(context.bakeLayer(LordGolemModel.LAYER_LOCATION)), 3.6F);
            addLayer(new RenderLayer<>(this) {
                /** The cyan seams pulse slowly; they flare while it charges the Ideal Explosion or rolls. */
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, LordGolemEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    float flare = entity.cast() == LordGolemEntity.BLAST || entity.isRolling() ? 0.35F : 0;
                    int level = (int) (255 * Mth.clamp(0.6F + 0.15F * Mth.sin(age * 0.12F) + flare, 0, 1));
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(GOLEM_GLOW)), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | level << 16 | level << 8 | level);
                }
            });
            addLayer(new RenderLayer<>(this) {   // records where the eye is this frame, so the laser leaves exactly from it
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, LordGolemEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    pose.pushPose(); getParentModel().translateToEye(pose);
                    Vector3f point = new Vector3f(); pose.last().pose().transformPosition(point);
                    ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.GOLEM_EYE, new Vec3(point.x, point.y, point.z));
                    pose.popPose();
                }
            });
        }
        @Override protected void scale(LordGolemEntity entity, PoseStack pose, float partial) { pose.scale(3, 3, 3); }
        @Override public ResourceLocation getTextureLocation(LordGolemEntity entity) { return GOLEM; }
    }

    /** A four-tier spike, 52 px tall, modelled with +y up because it is drawn without the mob flip. */
    public static class SpikeModel extends Model {
        public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "ideal_spike"), "main");
        private final ModelPart root;
        public SpikeModel(ModelPart root) { super(RenderType::entityCutoutNoCull); this.root = root; }
        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("spike", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-6, 0, -6, 12, 16, 12).texOffs(0, 28).addBox(-4, 16, -4, 8, 14, 8)
                    .texOffs(0, 50).addBox(-2.5F, 30, -2.5F, 5, 12, 5).texOffs(0, 67).addBox(-1, 42, -1, 2, 10, 2), PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 128);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    public static class Spike extends EntityRenderer<IdealSpikeEntity> {
        private static final float SCALE = 1.8F, HEIGHT = 52 / 16F;
        private final SpikeModel model;
        public Spike(EntityRendererProvider.Context context) { super(context); model = new SpikeModel(context.bakeLayer(SpikeModel.LAYER_LOCATION)); }
        @Override public void render(IdealSpikeEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float extension = entity.extension(partial);
            if (extension <= 0) return;
            float size = SCALE * entity.size();
            pose.pushPose();
            pose.translate(0, (extension - 1) * HEIGHT * size, 0);   // bursts up out of the ground and sinks back into it
            pose.mulPose(Axis.YP.rotationDegrees(entity.getYRot()));
            pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(entity.getId()) * 8));
            pose.scale(size, size, size);
            model.renderToBuffer(pose, buffers.getBuffer(model.renderType(SPIKE)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(SPIKE_GLOW)), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            pose.popPose();
        }
        @Override public ResourceLocation getTextureLocation(IdealSpikeEntity entity) { return SPIKE; }
    }

    /** The boulder: a rough ball of the very blocks it was torn from, tumbling as it flies. */
    public static class Boulder extends EntityRenderer<GolemBoulderEntity> {
        /** A ball of blocks: every cell of a 7x7x7 grid within the sphere of radius 3.4. */
        private static final int[][] CELLS;
        static {
            java.util.List<int[]> cells = new java.util.ArrayList<>();
            for (int x = -3; x <= 3; x++) for (int y = -3; y <= 3; y++) for (int z = -3; z <= 3; z++) if (x * x + y * y + z * z <= 11.6) cells.add(new int[]{x, y, z});
            CELLS = cells.toArray(new int[0][]);
        }
        public Boulder(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(GolemBoulderEntity boulder, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            var dispatcher = Minecraft.getInstance().getBlockRenderer();
            float age = boulder.tickCount + partial, scale = boulder.size() / 3.4F;
            pose.pushPose();
            pose.translate(0, boulder.getBbHeight() / 2, 0);
            if (!boulder.isHeld()) { pose.mulPose(Axis.XP.rotationDegrees(age * 9)); pose.mulPose(Axis.ZP.rotationDegrees(age * 5)); }
            pose.scale(scale, scale, scale);
            for (int i = 0; i < CELLS.length; i++) {
                int[] c = CELLS[i];
                pose.pushPose();
                pose.translate(c[0] - 0.5F, c[1] - 0.5F, c[2] - 0.5F);
                dispatcher.renderSingleBlock(boulder.state(Math.floorMod(c[0] * 7 + c[1] * 13 + c[2] * 5, 3)), pose, buffers, light, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
            pose.popPose();
            super.render(boulder, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(GolemBoulderEntity entity) { return GOLEM; }
        @Override public boolean shouldRender(GolemBoulderEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) { return true; }
    }
}
