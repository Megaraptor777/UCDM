package net.megonha.ucdm.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.megonha.ucdm.entity.DoppelgangerEntity;
import net.megonha.ucdm.entity.RocketTyrantEntity;
import net.megonha.ucdm.entity.ShadowPortalEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Rocket Tyrant (the player model, his own skin, red eyes glowing in the dark, and his poses: both arms raised to
 * raise the dead, the right one pointed for the Absorption Ray, sinking into and rising out of his portals), the
 * doppelgangers (the player model with the skin of the player each one copies, slim or wide) and the shadow portals.
 */
public final class RocketTyrantRenderers {
    private RocketTyrantRenderers() { }
    static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/rocket_tyrant.png"),
            EYES = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/rocket_tyrant_eyes.png");

    /** The player model, posed by hand on top of the usual walk for each of his spells. */
    public static class Model extends PlayerModel<RocketTyrantEntity> {
        public Model(ModelPart root) { super(root, false); }
        @Override public void setupAnim(RocketTyrantEntity entity, float swing, float amount, float age, float yaw, float pitch) {
            super.setupAnim(entity, swing, amount, age, yaw, pitch);
            float t = entity.castTicks() + (age - (int) age);
            switch (entity.cast()) {
                case RocketTyrantEntity.NECROMANCY -> {   // both arms raised to the ceiling, trembling, the head thrown back
                    float shake = Mth.sin(age * 2.3F) * 0.06F;
                    rightArm.xRot = leftArm.xRot = -2.75F; rightArm.zRot = 0.3F + shake; leftArm.zRot = -0.3F - shake;
                    rightArm.yRot = leftArm.yRot = 0; head.xRot = -0.35F;
                }
                case RocketTyrantEntity.RAY -> {   // the right arm pointed at his prey, the left one clenched at his chest
                    rightArm.xRot = -Mth.HALF_PI + head.xRot; rightArm.yRot = head.yRot; rightArm.zRot = 0;
                    leftArm.xRot = -0.9F; leftArm.yRot = 0.5F; leftArm.zRot = 0;
                }
                case RocketTyrantEntity.PORTAL -> {   // arms spread low, palms down over the dark pool
                    rightArm.xRot = leftArm.xRot = -0.3F; rightArm.zRot = 0.9F; leftArm.zRot = -0.9F; head.xRot = 0.3F;
                }
                default -> { }
            }
            float hit = HurtReaction.blow(entity, Mth.frac(age), 0), twist = HurtReaction.twist(entity);   // he barely gives way
            head.xRot -= 0.16F * hit; head.zRot += 0.12F * twist * hit; rightArm.zRot += 0.14F * hit; leftArm.zRot -= 0.14F * hit;
            leftSleeve.copyFrom(leftArm); rightSleeve.copyFrom(rightArm); hat.copyFrom(head);
        }
    }

    public static class Boss extends HumanoidMobRenderer<RocketTyrantEntity, Model> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new Model(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
            addLayer(new RenderLayer<>(this) {   // his red eyes, glowing in the dark
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, RocketTyrantEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(EYES)), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
                }
            });
            addLayer(new RenderLayer<>(this) {   // where his right hand is this frame, so the ray leaves exactly from it
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, RocketTyrantEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    pose.pushPose();
                    getParentModel().translateToHand(HumanoidArm.RIGHT, pose);
                    pose.translate(-1 / 16F, 10 / 16F, 0);
                    Vector3f point = new Vector3f(); pose.last().pose().transformPosition(point);
                    ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.ROCKET_HAND, new Vec3(point.x, point.y, point.z));
                    pose.popPose();
                }
            });
        }
        @Override public ResourceLocation getTextureLocation(RocketTyrantEntity entity) { return SKIN; }
        @Override public void render(RocketTyrantEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            if (entity.cast() == RocketTyrantEntity.PORTAL) {   // down into the pool, then up out of the other one
                float t = entity.castTicks() + partial, jump = RocketTyrantEntity.PORTAL_JUMP;
                float sunk = t < jump ? t / jump : 1 - Mth.clamp((t - jump) / (RocketTyrantEntity.PORTAL_CAST - jump), 0, 1);
                pose.translate(0, -sunk * entity.getBbHeight(), 0);
            }
            super.render(entity, yaw, partial, pose, buffers, light);
            pose.popPose();
        }
    }

    /** A doppelganger: the player model in the skin of the player it copies (slim or wide, as theirs). */
    public static class Doppelganger extends HumanoidMobRenderer<DoppelgangerEntity, PlayerModel<DoppelgangerEntity>> {
        private final PlayerModel<DoppelgangerEntity> wide, slim;
        public Doppelganger(EntityRendererProvider.Context context) {
            super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
            wide = getModel(); slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
            addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                    new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
        }
        static PlayerSkin skin(DoppelgangerEntity entity) {
            var id = entity.original();
            if (id == null) return DefaultPlayerSkin.get(java.util.UUID.nameUUIDFromBytes(new byte[0]));
            var connection = Minecraft.getInstance().getConnection();
            if (connection != null && connection.getPlayerInfo(id) != null) return connection.getPlayerInfo(id).getSkin();
            String name = entity.originalName().isEmpty() ? "doppelganger" : entity.originalName();
            return Minecraft.getInstance().getSkinManager().getInsecureSkin(new GameProfile(id, name));
        }
        @Override public void render(DoppelgangerEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            model = skin(entity).model() == PlayerSkin.Model.SLIM ? slim : wide;
            super.render(entity, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(DoppelgangerEntity entity) { return skin(entity).texture(); }
    }

    /** A shadow portal: a black pool on the ground with a turning rim of purple and white. */
    public static class Portal extends EntityRenderer<ShadowPortalEntity> {
        public Portal(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(ShadowPortalEntity portal, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float open = portal.openness(partial), age = portal.tickCount + partial;
            if (open <= 0) return;
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            double radius = 1.25 * open;
            for (double r = 0.12; r < radius * 0.9; r += 0.13) ring(vertices, matrix, r, 0.08, 12, 4, 20, 220, 0);   // the dark pool
            ring(vertices, matrix, radius, 0.07, 150, 60, 230, 200, 0);
            for (int i = 0; i < 6; i++) {   // white dashes wheeling round the rim
                double a = age * 0.12 + i * Math.PI / 3;
                Vec3 from = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(a) * radius * 1.08, 0.04, Math.sin(a) * radius * 1.08));
                Vec3 to = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(a + 0.35) * radius * 1.08, 0.04, Math.sin(a + 0.35) * radius * 1.08));
                ElectroniteEffects.tube(vertices, from, to, 0.045, 240, 230, 255, 220);
            }
            super.render(portal, yaw, partial, pose, buffers, light);
        }
        private static void ring(VertexConsumer vertices, Matrix4f matrix, double radius, double width, int r, int g, int b, int alpha, double y) {
            int segments = Math.max(10, (int) (radius * 24));
            Vec3 previous = null;
            for (int i = 0; i <= segments; i++) {
                double a = i * Math.PI * 2 / segments;
                Vec3 point = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(a) * radius, y + 0.03, Math.sin(a) * radius));
                if (previous != null) ElectroniteEffects.tube(vertices, previous, point, width, r, g, b, alpha);
                previous = point;
            }
        }
        @Override public ResourceLocation getTextureLocation(ShadowPortalEntity entity) { return SKIN; }
    }
}
