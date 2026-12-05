package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.LushHandEntity;
import net.megonha.ucdm.entity.LushRockEntity;
import net.megonha.ucdm.entity.LushVineEntity;
import net.megonha.ucdm.entity.LushfiendEntity;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Renderers and models for Lushfiend, its hands, vines and boulders. */
public final class LushfiendRenderers {
    private LushfiendRenderers() { }

    /** Lushfiend at twice the model's size. */
    public static class Boss extends MobRenderer<LushfiendEntity, LushfiendModel> {
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/lushfiend.png");
        public Boss(EntityRendererProvider.Context context) { super(context, new LushfiendModel(context.bakeLayer(LushfiendModel.LAYER_LOCATION)), 1.2F); }
        @Override protected void scale(LushfiendEntity entity, PoseStack pose, float partialTick) { pose.scale(2, 2, 2); }
        @Override public ResourceLocation getTextureLocation(LushfiendEntity entity) { return TEXTURE; }
    }

    // --- Hand ---
    /** An upright hand (+y up, palm facing +z): forearm out of the ground, palm, four fingers and a thumb. */
    public static class HandModel extends Model {
        public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "lush_hand"), "main");
        public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/lush_hand.png");
        private final ModelPart root, thumb;
        private final ModelPart[] fingers = new ModelPart[4];
        public HandModel(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            ModelPart palm = root.getChild("palm");
            for (int i = 0; i < 4; i++) fingers[i] = palm.getChild("finger" + i);
            thumb = palm.getChild("thumb");
        }
        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("forearm", CubeListBuilder.create().texOffs(0, 0).addBox(-4, 0, -4, 8, 20, 8), PartPose.ZERO);
            PartDefinition palm = root.addOrReplaceChild("palm", CubeListBuilder.create().texOffs(0, 28).addBox(-6, 20, -3, 12, 12, 6), PartPose.ZERO);
            for (int i = 0; i < 4; i++)
                palm.addOrReplaceChild("finger" + i, CubeListBuilder.create().texOffs(36, 28).addBox(-1, 0, -1.5F, 2, 10, 3), PartPose.offset(-4.5F + i * 3, 32, 0));
            palm.addOrReplaceChild("thumb", CubeListBuilder.create().texOffs(36, 44).addBox(0, 0, -1.5F, 3, 8, 3), PartPose.offsetAndRotation(6, 23, 0, 0, 0, -0.6F));
            return LayerDefinition.create(mesh, 64, 64);
        }
        /** curl 0 = open hand, 1 = tight fist (fingers fold toward the palm side, +z). */
        void pose(float curl) {
            for (ModelPart finger : fingers) finger.xRot = curl * 1.9F;
            thumb.xRot = curl * 1.2F; thumb.zRot = -0.6F + curl * 0.9F;
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    public static class Hand extends EntityRenderer<LushHandEntity> {
        private static final float SCALE = 2, HEIGHT = 42 / 16F * SCALE;
        private final HandModel model;
        public Hand(EntityRendererProvider.Context context) { super(context); model = new HandModel(context.bakeLayer(HandModel.LAYER_LOCATION)); }
        @Override public void render(LushHandEntity hand, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float t = hand.tickCount + partial, life = hand.lifetime();
            float rise = t < LushHandEntity.RISE ? t / LushHandEntity.RISE : t > life - LushHandEntity.SINK ? Math.max(0, (life - t) / LushHandEntity.SINK) : 1;
            float strike = LushHandEntity.STRIKE, pitch = 0, curl = 0;
            switch (hand.action()) {
                case LushHandEntity.PUNCH -> {   // fist cocked, then driven forward and pulled back
                    curl = 1;
                    pitch = t < strike ? -15 + 90 * ease((t - LushHandEntity.RISE) / (strike - LushHandEntity.RISE)) : 75 * Math.max(0, 1 - (t - strike) / 8);
                }
                case LushHandEntity.SMASH, LushHandEntity.BREAK -> {   // rears back, then falls flat, palm first
                    float slam = hand.action() == LushHandEntity.SMASH ? strike + 4 : strike;
                    pitch = t < slam - 4 ? -25 * Math.min(1, (t - LushHandEntity.RISE) / 4) : t < slam ? -25 + 120 * ease((t - (slam - 4)) / 4) : 95 * Math.max(0, 1 - (t - slam - 4) / 6);
                    curl = 0.15F;
                }
                default -> {   // grab: open wide while rising, snap shut on the victim, hold, let go
                    float release = strike + 60;
                    curl = t < strike ? -0.2F : t < strike + 3 ? -0.2F + 1.2F * (t - strike) / 3 : t < release ? 1 : Math.max(-0.2F, 1 - (t - release) / 4);
                    pitch = 15;
                }
            }
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-hand.getYRot()));
            pose.translate(0, (rise - 1) * HEIGHT, 0);
            pose.mulPose(Axis.XP.rotationDegrees(pitch));
            pose.scale(SCALE, SCALE, SCALE);
            model.pose(curl);
            model.renderToBuffer(pose, buffers.getBuffer(model.renderType(HandModel.TEXTURE)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            pose.popPose();
        }
        private static float ease(float x) { x = Mth.clamp(x, 0, 1); return x * x; }
        @Override public boolean shouldRender(LushHandEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) { return true; }
        @Override public ResourceLocation getTextureLocation(LushHandEntity entity) { return HandModel.TEXTURE; }
    }

    // --- Vine ---
    /** A thick vine drawn as a tapering tube along a curve from its root to whatever it is reaching for or holding. */
    public static class Vine extends EntityRenderer<LushVineEntity> {
        private static final int SEGMENTS = 16, SIDES = 6;
        public Vine(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(LushVineEntity vine, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float t = vine.tickCount + partial, life = vine.lifetime(), latch = vine.latchTick();
            Vec3 here = vine.getPosition(partial), base = new Vec3(0, 0.1, 0);
            Entity target = vine.tipTarget();
            Vec3 reach;
            float extension;
            if (vine.mode() == LushVineEntity.SWING) {
                // The vine ends in Lushfiend's raised right hand: above its head, slightly to its right (scale 2).
                reach = target == null ? base.add(0, 4, 0) : target.getPosition(partial).add(0, target.getBbHeight() + 0.1, 0)
                        .add(Vec3.directionFromRotation(0, target.getYRot() + 90).scale(0.8)).subtract(here);
                extension = Math.min(1, t / 4);
            } else {
                reach = target == null ? base.add(Mth.sin(t * 0.2F) * 1.5, 4.5, Mth.cos(t * 0.17F) * 1.5) : target.getPosition(partial).add(0, target.getBbHeight() / 2, 0).subtract(here);
                extension = Math.min(Math.min(1, t / latch), Math.max(0, (life - t) / 6));
            }
            Vec3 tip = base.lerp(reach, extension);
            Vec3 sway = new Vec3(Mth.sin(t * 0.3F), 0, Mth.cos(t * 0.25F)).scale(0.8);
            Vec3 control = base.lerp(tip, 0.5).add(0, 2.5, 0).add(sway);
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose();
            float brightness = 0.25F + 0.75F * Math.max(LightTexture.block(light), LightTexture.sky(light)) / 15F;
            Vec3 previous = base; Vec3[] previousRing = ring(base, control.subtract(base).normalize(), 0.32);
            for (int s = 1; s <= SEGMENTS; s++) {
                float u = s / (float) SEGMENTS;
                Vec3 point = base.scale((1 - u) * (1 - u)).add(control.scale(2 * u * (1 - u))).add(tip.scale(u * u));
                Vec3[] current = ring(point, point.subtract(previous).normalize(), 0.32 - 0.16 * u);
                int shade = s % 2 == 0 ? 0 : 1;
                int r = (int) ((shade == 0 ? 36 : 60) * brightness), g = (int) ((shade == 0 ? 96 : 130) * brightness), b = (int) ((shade == 0 ? 30 : 46) * brightness);
                for (int i = 0; i < SIDES; i++) {
                    int j = (i + 1) % SIDES;
                    vertex(vertices, matrix, previousRing[i], r, g, b); vertex(vertices, matrix, current[i], r, g, b);
                    vertex(vertices, matrix, current[j], r, g, b); vertex(vertices, matrix, previousRing[j], r, g, b);
                }
                previous = point; previousRing = current;
            }
        }
        private static Vec3[] ring(Vec3 center, Vec3 direction, double radius) {
            Vec3 side = Math.abs(direction.y) > 0.9 ? new Vec3(1, 0, 0) : direction.cross(new Vec3(0, 1, 0)).normalize();
            Vec3 up = direction.cross(side).normalize();
            Vec3[] points = new Vec3[SIDES];
            for (int i = 0; i < SIDES; i++) {
                double angle = i * Math.PI * 2 / SIDES;
                points[i] = center.add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
            }
            return points;
        }
        private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 p, int r, int g, int b) {
            vertices.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, 255);
        }
        @Override public boolean shouldRender(LushVineEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) { return true; }
        @Override public ResourceLocation getTextureLocation(LushVineEntity entity) { return HandModel.TEXTURE; }
    }

    // --- Rock ---
    /** A lumpy boulder (+y up): main block with knobs on the top and sides; 18 px tall before scaling. */
    public static class RockModel extends Model {
        public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "lush_rock"), "main");
        public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/lush_rock.png");
        private final ModelPart root;
        public RockModel(ModelPart root) { super(RenderType::entityCutoutNoCull); this.root = root; }
        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("rock", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-8, 0, -8, 16, 14, 16).texOffs(0, 30).addBox(-6, 14, -5, 11, 4, 10)
                    .texOffs(42, 30).addBox(-10, 3, -4, 2, 8, 8).texOffs(0, 46).addBox(8, 4, -5, 2, 7, 9), PartPose.ZERO);
            return LayerDefinition.create(mesh, 64, 64);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    public static class Rock extends EntityRenderer<LushRockEntity> {
        private static final float SCALE = 2;
        private final RockModel model;
        public Rock(EntityRendererProvider.Context context) { super(context); model = new RockModel(context.bakeLayer(RockModel.LAYER_LOCATION)); }
        @Override public void render(LushRockEntity rock, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float t = rock.tickCount + partial;
            pose.pushPose();
            pose.translate(0, 9 / 16F * SCALE, 0);
            if (rock.isHeld()) pose.mulPose(Axis.YP.rotationDegrees(Mth.sin(t * 0.2F) * 6));
            else { pose.mulPose(Axis.XP.rotationDegrees(t * 14)); pose.mulPose(Axis.ZP.rotationDegrees(t * 9)); }   // tumbling through the air
            pose.scale(SCALE, SCALE, SCALE);
            pose.translate(0, -9 / 16F, 0);
            model.renderToBuffer(pose, buffers.getBuffer(model.renderType(RockModel.TEXTURE)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            pose.popPose();
        }
        @Override public ResourceLocation getTextureLocation(LushRockEntity entity) { return RockModel.TEXTURE; }
    }
}
