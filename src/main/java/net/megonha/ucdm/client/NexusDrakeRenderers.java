package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.NexusDrakeEntity;
import net.megonha.ucdm.entity.NexusDroneEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Nexus Drake at twice the model's size with its glowing violet cores, its arsenal and Reflector Shield, and its drones. */
public final class NexusDrakeRenderers {
    private NexusDrakeRenderers() { }
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/nexus_drake.png");
    private static final RenderType GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/nexus_drake_glow.png"));
    private static final ResourceLocation DRONE_TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/nexus_drone.png");
    private static final RenderType DRONE_GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/nexus_drone_glow.png"));
    /** The arsenal pieces are Electronite's, re-tinted pale violet for the drake. */
    private static final int TINT = 0xFFE6D8FF;

    private static float smooth(float t) { t = Mth.clamp(t, 0, 1); return t * t * (3 - 2 * t); }
    private static void record(PoseStack pose, int entityId, int anchor) {
        Vector3f point = new Vector3f(); pose.last().pose().transformPosition(point);
        ElectroniteEffects.anchor(entityId, anchor, new Vec3(point.x, point.y, point.z));
    }

    public static class Boss extends MobRenderer<NexusDrakeEntity, NexusDrakeModel> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new NexusDrakeModel(context.bakeLayer(NexusDrakeModel.LAYER_LOCATION)), 2.4F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
            addLayer(new ArsenalLayer(this, context));
        }
        @Override protected void scale(NexusDrakeEntity entity, PoseStack pose, float partialTick) { pose.scale(2, 2, 2); }
        @Override public ResourceLocation getTextureLocation(NexusDrakeEntity entity) { return TEXTURE; }
        @Override public void render(NexusDrakeEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            super.render(entity, yaw, partial, pose, buffers, light);
            if (entity.isShielded() && entity.isAlive()) shield(entity, partial, pose, buffers);
        }

        /**
         * The Reflector Shield: a cyan ellipsoid enclosing the whole frame, made of a faint shell, a hexagonal lattice of
         * brighter bands and a rim that pulses; ripples run down it constantly.
         */
        private static void shield(NexusDrakeEntity entity, float partial, PoseStack pose, MultiBufferSource buffers) {
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            float age = entity.tickCount + partial;
            double rx = entity.getBbWidth() * 1.15 + 0.6, ry = entity.getBbHeight() * 0.6, rz = entity.getBbWidth() * 1.4 + 1.2, cy = entity.getBbHeight() * 0.5;
            float yawRad = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot) * Mth.DEG_TO_RAD;
            int stacks = 16, slices = 28;
            for (int i = 0; i < stacks; i++) {
                double a0 = Math.PI * i / stacks - Math.PI / 2, a1 = Math.PI * (i + 1) / stacks - Math.PI / 2;
                for (int j = 0; j < slices; j++) {
                    double b0 = 2 * Math.PI * j / slices, b1 = 2 * Math.PI * (j + 1) / slices;
                    float ripple = 0.5F + 0.5F * Mth.sin((float) (a0 * 6 - age * 0.25F));
                    boolean lattice = (i + j) % 4 == 0;
                    int alpha = (int) ((lattice ? 70 : 28) + ripple * 30);
                    Vec3 p0 = point(rx, ry, rz, cy, a0, b0, yawRad), p1 = point(rx, ry, rz, cy, a1, b0, yawRad), p2 = point(rx, ry, rz, cy, a1, b1, yawRad), p3 = point(rx, ry, rz, cy, a0, b1, yawRad);
                    quad(vertices, matrix, p0, p1, p2, p3, lattice ? 150 : 60, 240, 255, alpha);
                }
            }
        }
        /** A point of the ellipsoid in the drake's frame (forward = its facing), shifted back a little to enclose the tail. */
        private static Vec3 point(double rx, double ry, double rz, double cy, double latitude, double longitude, float yaw) {
            double side = Math.cos(latitude) * Math.cos(longitude) * rx, ahead = Math.cos(latitude) * Math.sin(longitude) * rz - rz * 0.25;
            return new Vec3(side * Math.cos(yaw) - ahead * Math.sin(yaw), cy + Math.sin(latitude) * ry, side * Math.sin(yaw) + ahead * Math.cos(yaw));
        }
        private static void quad(VertexConsumer vertices, Matrix4f matrix, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int r, int g, int bl, int alpha) {
            for (Vec3 p : new Vec3[]{a, b, c, d}) vertices.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, bl, alpha);
        }
    }

    /**
     * Draws what the current skill forms on the frame (the shoulder cannon, weapons on both claws) and records where the
     * laser and tracers must start this frame.
     */
    static class ArsenalLayer extends RenderLayer<NexusDrakeEntity, NexusDrakeModel> {
        private final ElectroniteArsenalModels.Turret turret;
        private final ElectroniteArsenalModels.Hammer hammer;
        private final ElectroniteArsenalModels.Saw saw;
        private final ElectroniteArsenalModels.Scythe scythe;
        ArsenalLayer(RenderLayerParent<NexusDrakeEntity, NexusDrakeModel> parent, EntityRendererProvider.Context context) {
            super(parent);
            turret = new ElectroniteArsenalModels.Turret(context.bakeLayer(ElectroniteArsenalModels.Turret.LAYER));
            hammer = new ElectroniteArsenalModels.Hammer(context.bakeLayer(ElectroniteArsenalModels.Hammer.LAYER));
            saw = new ElectroniteArsenalModels.Saw(context.bakeLayer(ElectroniteArsenalModels.Saw.LAYER));
            scythe = new ElectroniteArsenalModels.Scythe(context.bakeLayer(ElectroniteArsenalModels.Scythe.LAYER));
        }
        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, NexusDrakeEntity entity, float swing, float amount,
                                     float partial, float age, float yaw, float pitch) {
            NexusDrakeModel model = getParentModel();
            int id = entity.getId(), cast = entity.cast(), overlay = OverlayTexture.NO_OVERLAY;
            float t = entity.tickCount - entity.clientCastStart + partial;
            var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(ElectroniteArsenalModels.TEXTURE));
            pose.pushPose(); model.translateToChest(pose); record(pose, id, ElectroniteArcPayload.CHEST); pose.popPose();
            if (cast == NexusDrakeEntity.TURRET) {   // the cannon rises out of the right shoulder and tilts onto the target
                float deploy = smooth(t / 8) * smooth((80 - t) / 6);
                pose.pushPose(); model.translateToShoulder(pose);
                pose.translate(0, (1 - deploy) * 3F / 16, 0);
                float size = 0.75F * Math.max(0.05F, deploy); pose.scale(size, size, size);
                turret.gun.xRot = -aimPitch(entity, partial); turret.gun.zRot = 0;
                turret.renderToBuffer(pose, vertices, light, overlay, TINT);
                turret.gun.translateAndRotate(pose); pose.translate(0, -0.25F / 16, -14F / 16);
                record(pose, id, ElectroniteArcPayload.RIGHT_TURRET);
                pose.popPose();
            }
            if (cast == NexusDrakeEntity.ARMS) {     // weapons form on both claws, grow in, act and dissolve
                float form = smooth(t / 8) * smooth((44 - t) / 6);
                for (boolean right : new boolean[]{true, false}) {
                    pose.pushPose(); model.translateToHand(pose, right);
                    float size = 0.85F * Math.max(0.05F, form); pose.scale(size, size, size);
                    switch (entity.weapon()) {
                        case NexusDrakeEntity.HAMMER -> hammer.renderToBuffer(pose, vertices, light, overlay, TINT);
                        case NexusDrakeEntity.SAW -> { saw.disc.zRot = t * 1.5F * (right ? 1 : -1); saw.renderToBuffer(pose, vertices, light, overlay, TINT); }
                        default -> { if (!right) pose.mulPose(Axis.YP.rotationDegrees(180)); scythe.renderToBuffer(pose, vertices, light, overlay, TINT); }
                    }
                    pose.popPose();
                }
            }
        }
        /** Pitch (radians) from the shoulder to the aimed target, so the cannon tilts onto it. */
        private static float aimPitch(NexusDrakeEntity entity, float partial) {
            if (entity.aimTarget() < 0 || !(entity.level().getEntity(entity.aimTarget()) instanceof net.minecraft.world.entity.LivingEntity target)) return 0;
            Vec3 muzzle = entity.getPosition(partial).add(0, 8, 0), aim = target.getPosition(partial).add(0, target.getBbHeight() * 0.6, 0);
            double horizontal = Math.max(0.5, aim.subtract(muzzle).horizontalDistance());
            return (float) Mth.clamp(Math.atan2(aim.y - muzzle.y, horizontal), -1.2, 1.2);
        }
    }

    public static class Drone extends MobRenderer<NexusDroneEntity, NexusDroneModel> {
        public Drone(EntityRendererProvider.Context context) {
            super(context, new NexusDroneModel(context.bakeLayer(NexusDroneModel.LAYER_LOCATION)), 0.35F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return DRONE_GLOW; } });
        }
        @Override public ResourceLocation getTextureLocation(NexusDroneEntity entity) { return DRONE_TEXTURE; }
        @Override protected float getFlipDegrees(NexusDroneEntity entity) { return 0; }
    }
}
