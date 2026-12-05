package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.ElectroniteEntity;
import net.megonha.ucdm.entity.ElectroniteOrdnanceEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.TntMinecartRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Electronite at four times the model's size, its glowing circuits, its Storm Arsenal, and the ordnance it throws. */
public final class ElectroniteRenderers {
    private ElectroniteRenderers() { }
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/electronite.png");
    private static final RenderType GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/electronite_glow.png"));

    public static class Boss extends MobRenderer<ElectroniteEntity, ElectroniteModel> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new ElectroniteModel(context.bakeLayer(ElectroniteModel.LAYER_LOCATION)), 4.8F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
            addLayer(new ArsenalLayer(this, context));
        }
        @Override protected void scale(ElectroniteEntity entity, PoseStack pose, float partialTick) { pose.scale(4, 4, 4); }
        @Override public ResourceLocation getTextureLocation(ElectroniteEntity entity) { return TEXTURE; }
    }

    private static float smooth(float t) { t = Mth.clamp(t, 0, 1); return t * t * (3 - 2 * t); }

    /**
     * Draws whatever the current skill manifests on the frame (shoulder turrets, the crown laser, mechanical arms, the
     * missile rack, a grenade in the hand) and records the anchors where the energy lines must start this frame.
     */
    static class ArsenalLayer extends RenderLayer<ElectroniteEntity, ElectroniteModel> {
        private final ElectroniteArsenalModels.Turret turret;
        private final ElectroniteArsenalModels.LaserTurret laser;
        private final ElectroniteArsenalModels.MechArm arm;
        private final ElectroniteArsenalModels.Hammer hammer;
        private final ElectroniteArsenalModels.Saw saw;
        private final ElectroniteArsenalModels.Scythe scythe;
        private final ElectroniteArsenalModels.HarpoonGun harpoonGun;
        private final ElectroniteArsenalModels.HarpoonHead harpoonHead;
        private final ElectroniteArsenalModels.Grenade grenade;
        private final ElectroniteArsenalModels.ShockGrenade shockGrenade;
        private final ElectroniteArsenalModels.Missile missile;
        /** Mechanical arm sockets on the body (model px) and the direction each one unfolds toward (outward / backward). */
        private static final float[][] SOCKETS = {{-12.5F, -2, 0, 1, 0}, {12.5F, -2, 0, -1, 0}, {-6, -5, 12.5F, 1, 1}, {6, -5, 12.5F, -1, 1}};

        ArsenalLayer(RenderLayerParent<ElectroniteEntity, ElectroniteModel> parent, EntityRendererProvider.Context context) {
            super(parent);
            turret = new ElectroniteArsenalModels.Turret(context.bakeLayer(ElectroniteArsenalModels.Turret.LAYER));
            laser = new ElectroniteArsenalModels.LaserTurret(context.bakeLayer(ElectroniteArsenalModels.LaserTurret.LAYER));
            arm = new ElectroniteArsenalModels.MechArm(context.bakeLayer(ElectroniteArsenalModels.MechArm.LAYER));
            hammer = new ElectroniteArsenalModels.Hammer(context.bakeLayer(ElectroniteArsenalModels.Hammer.LAYER));
            saw = new ElectroniteArsenalModels.Saw(context.bakeLayer(ElectroniteArsenalModels.Saw.LAYER));
            scythe = new ElectroniteArsenalModels.Scythe(context.bakeLayer(ElectroniteArsenalModels.Scythe.LAYER));
            harpoonGun = new ElectroniteArsenalModels.HarpoonGun(context.bakeLayer(ElectroniteArsenalModels.HarpoonGun.LAYER));
            harpoonHead = new ElectroniteArsenalModels.HarpoonHead(context.bakeLayer(ElectroniteArsenalModels.HarpoonHead.LAYER));
            grenade = new ElectroniteArsenalModels.Grenade(context.bakeLayer(ElectroniteArsenalModels.Grenade.LAYER));
            shockGrenade = new ElectroniteArsenalModels.ShockGrenade(context.bakeLayer(ElectroniteArsenalModels.ShockGrenade.LAYER));
            missile = new ElectroniteArsenalModels.Missile(context.bakeLayer(ElectroniteArsenalModels.Missile.LAYER));
        }

        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, ElectroniteEntity entity, float swing, float amount,
                                     float partial, float age, float yaw, float pitch) {
            ElectroniteModel model = getParentModel();
            int id = entity.getId(), cast = entity.cast();
            float t = entity.tickCount - entity.clientCastStart + partial;
            var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(ElectroniteArsenalModels.TEXTURE));
            int overlay = OverlayTexture.NO_OVERLAY;
            // Anchors on the real body.
            pose.pushPose(); model.translateToHand(pose, true); record(pose, id, ElectroniteArcPayload.RIGHT_HAND);
            if (cast == ElectroniteEntity.ORDNANCE || cast == ElectroniteEntity.SHOCK) {   // the charge in the hand until it is released
                float throwAge = entity.throwAnimation.isStarted() ? entity.throwAnimation.getAccumulatedTime() / 1000F : -1;
                if (throwAge >= 0.1F && throwAge < 0.42F) (cast == ElectroniteEntity.SHOCK ? shockGrenade : grenade).renderToBuffer(pose, vertices, light, overlay, 0xFFFFFFFF);
            }
            pose.popPose();
            pose.pushPose(); model.translateToHand(pose, false); record(pose, id, ElectroniteArcPayload.LEFT_HAND); pose.popPose();
            pose.pushPose(); model.translateToChest(pose); record(pose, id, ElectroniteArcPayload.CHEST); pose.popPose();

            if (cast == ElectroniteEntity.TURRETS) {
                float deploy = smooth(t / 8);
                float aimPitch = aimPitch(entity, partial, 12.9);
                for (int side = 0; side < 2; side++) {
                    pose.pushPose(); model.translateToBody(pose);
                    // On top of the ball shoulders, clear of the torso.
                    pose.translate((side == 0 ? -16F : 16F) / 16, (-10F + (1 - deploy) * 6) / 16, 0);
                    pose.scale(deploy, deploy, deploy);
                    turret.gun.xRot = -aimPitch; turret.gun.zRot = 0;
                    turret.renderToBuffer(pose, vertices, light, overlay, 0xFFFFFFFF);
                    turret.gun.translateAndRotate(pose); pose.translate(side == 0 ? -0.05F / 16 : 1.05F / 16, -0.25F / 16, -14F / 16);
                    record(pose, id, side == 0 ? ElectroniteArcPayload.RIGHT_TURRET : ElectroniteArcPayload.LEFT_TURRET);
                    pose.popPose();
                }
            }
            if (cast == ElectroniteEntity.LASER) {
                float deploy = smooth(t / 8);
                pose.pushPose(); model.translateToCrown(pose);
                pose.translate(0, (1 - deploy) * 4 / 16, 0); pose.scale(deploy, deploy, deploy);
                laser.head.xRot = 0;
                laser.renderToBuffer(pose, vertices, 0xF000F0, overlay, 0xFFFFFFFF);
                laser.head.translateAndRotate(pose); pose.translate(0, -0.5F / 16, -11F / 16);
                record(pose, id, ElectroniteArcPayload.CROWN);
                pose.popPose();
            }
            if (cast == ElectroniteEntity.MISSILES) {
                float rise = smooth(t / 6);
                for (int i = 0; i < 2; i++) {
                    pose.pushPose(); model.translateToBody(pose);
                    pose.translate((i == 0 ? -5F : 5F) / 16, (-12F - rise * 6) / 16, 13F / 16);
                    pose.mulPose(Axis.XP.rotationDegrees(90));   // nose up
                    missile.renderToBuffer(pose, vertices, light, overlay, 0xFFFFFFFF);
                    pose.popPose();
                }
            }
            if (cast == ElectroniteEntity.ARMS) renderArms(pose, vertices, light, entity, t);
        }

        /** Pitch (radians) from a muzzle height to the aimed target, so the guns tilt onto it. */
        private static float aimPitch(ElectroniteEntity entity, float partial, double muzzleHeight) {
            if (entity.aimTarget() < 0 || !(entity.level().getEntity(entity.aimTarget()) instanceof net.minecraft.world.entity.LivingEntity target)) return 0;
            Vec3 muzzle = entity.getPosition(partial).add(0, muzzleHeight, 0), aim = target.getPosition(partial).add(0, target.getBbHeight() * 0.6, 0);
            double horizontal = Math.max(0.5, aim.subtract(muzzle).horizontalDistance());
            return (float) Mth.clamp(Math.atan2(aim.y - muzzle.y, horizontal), -1.2, 1.2);
        }

        /**
         * One to four mechanical arms unfold out of the sides and back (0.5 s), act with their weapon and fold back in:
         * hammers rise and crash down at 0.9 s, saws spin and sweep, scythes reap all the way around, harpoon guns aim
         * and fire at 0.6 s.
         */
        private void renderArms(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer vertices, int light, ElectroniteEntity entity, float t) {
            int count = Math.max(1, entity.armCount()), weapon = entity.weapon(), overlay = OverlayTexture.NO_OVERLAY;
            float unfold = smooth(t / 10) * smooth((44 - t) / 8);
            for (int i = 0; i < count; i++) {
                float[] socket = SOCKETS[i];
                pose.pushPose(); getParentModel().translateToBody(pose);
                if (weapon == ElectroniteEntity.SCYTHE) {   // the arms whirl once around the body at 0.7-1.1 s
                    float spin = smooth((t - 14) / 8) * 360;
                    pose.mulPose(Axis.YP.rotationDegrees(spin));
                }
                pose.translate(socket[0] / 16, socket[1] / 16, socket[2] / 16);
                float outward = socket[3], back = socket[4];
                float upperX, upperZ = outward * 35, lowerX;
                switch (weapon) {
                    case ElectroniteEntity.HAMMER -> {
                        float raise = smooth((t - 8) / 8), smash = smooth((t - 16) / 2);
                        upperX = Mth.lerp(smash, Mth.lerp(raise, -95, -170), -45); lowerX = Mth.lerp(smash, Mth.lerp(raise, -30, -15), -25);
                    }
                    case ElectroniteEntity.SAW -> {
                        float sweep = Mth.sin(t * 0.55F + i);
                        upperX = -90 + sweep * 35; upperZ = outward * (35 + Mth.cos(t * 0.4F + i) * 25); lowerX = -20 + sweep * 15;
                    }
                    case ElectroniteEntity.SCYTHE -> { upperX = -80; upperZ = outward * 75; lowerX = -10; }
                    default -> { upperX = -95; lowerX = -5; }   // harpoon gun levelled at the target
                }
                arm.upper.xRot = Mth.lerp(unfold, back > 0 ? 25 : 0, upperX) * Mth.DEG_TO_RAD;
                arm.upper.yRot = 0;
                arm.upper.zRot = Mth.lerp(unfold, outward * 10, upperZ) * Mth.DEG_TO_RAD;
                arm.lower.xRot = Mth.lerp(unfold, 120, lowerX) * Mth.DEG_TO_RAD;   // folded flat against the frame when retracted
                float size = 0.35F + 0.65F * unfold;
                pose.scale(size, size, size);
                arm.renderToBuffer(pose, vertices, light, overlay, 0xFFFFFFFF);
                arm.upper.translateAndRotate(pose); arm.lower.translateAndRotate(pose); arm.wrist.translateAndRotate(pose);
                record(pose, entity.getId(), ElectroniteArcPayload.ARM_TIP + i);
                pose.translate(0, 1F / 16, 0);
                switch (weapon) {
                    case ElectroniteEntity.HAMMER -> hammer.renderToBuffer(pose, vertices, light, overlay, 0xFFFFFFFF);
                    case ElectroniteEntity.SAW -> { saw.disc.zRot = t * 1.4F; saw.renderToBuffer(pose, vertices, light, overlay, 0xFFFFFFFF); }
                    case ElectroniteEntity.SCYTHE -> scythe.renderToBuffer(pose, vertices, light, overlay, 0xFFFFFFFF);
                    default -> {
                        harpoonGun.renderToBuffer(pose, vertices, light, overlay, 0xFFFFFFFF);
                        if (t < 12) { pose.translate(0, 14F / 16, 0); pose.mulPose(Axis.XP.rotationDegrees(-90)); harpoonHead.renderToBuffer(pose, vertices, light, overlay, 0xFFFFFFFF); }
                    }
                }
                pose.popPose();
            }
        }

        private static void record(PoseStack pose, int entityId, int anchor) {
            Vector3f point = new Vector3f(); pose.last().pose().transformPosition(point);
            ElectroniteEffects.anchor(entityId, anchor, new Vec3(point.x, point.y, point.z));
        }
    }

    /** Grenades, TNT, bombs, the shockwave grenade, missiles and the refrigerator. */
    public static class Ordnance extends EntityRenderer<ElectroniteOrdnanceEntity> {
        private final Model grenade, shockGrenade, bomb, missile, fridge;
        private final BlockRenderDispatcher blocks;
        public Ordnance(EntityRendererProvider.Context context) {
            super(context);
            grenade = new ElectroniteArsenalModels.Grenade(context.bakeLayer(ElectroniteArsenalModels.Grenade.LAYER));
            shockGrenade = new ElectroniteArsenalModels.ShockGrenade(context.bakeLayer(ElectroniteArsenalModels.ShockGrenade.LAYER));
            bomb = new ElectroniteArsenalModels.Bomb(context.bakeLayer(ElectroniteArsenalModels.Bomb.LAYER));
            missile = new ElectroniteArsenalModels.Missile(context.bakeLayer(ElectroniteArsenalModels.Missile.LAYER));
            fridge = new ElectroniteArsenalModels.Fridge(context.bakeLayer(ElectroniteArsenalModels.Fridge.LAYER));
            blocks = context.getBlockRenderDispatcher();
        }
        @Override public void render(ElectroniteOrdnanceEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            int kind = entity.kind();
            float yRot = Mth.rotLerp(partial, entity.yRotO, entity.getYRot()), xRot = Mth.lerp(partial, entity.xRotO, entity.getXRot());
            if (kind == ElectroniteOrdnanceEntity.TNT) {
                pose.translate(0, 0.5, 0); pose.mulPose(Axis.YP.rotationDegrees(yRot)); pose.mulPose(Axis.XP.rotationDegrees(xRot)); pose.translate(-0.5, -0.5, -0.5);
                TntMinecartRenderer.renderWhiteSolidBlock(blocks, Blocks.TNT.defaultBlockState(), pose, buffers, light, entity.tickCount / 4 % 2 == 0);
                pose.popPose(); super.render(entity, yaw, partial, pose, buffers, light); return;
            }
            float scale = switch (kind) { case ElectroniteOrdnanceEntity.BOMB -> 1.6F; case ElectroniteOrdnanceEntity.FRIDGE -> 4F; default -> 2F; };
            float centre = kind == ElectroniteOrdnanceEntity.FRIDGE ? 4 : entity.getBbHeight() / 2;
            pose.translate(0, centre, 0);
            if (kind == ElectroniteOrdnanceEntity.MISSILE) {   // nose along the flight direction
                pose.mulPose(Axis.YP.rotationDegrees(yRot)); pose.mulPose(Axis.XP.rotationDegrees(-xRot));
                pose.scale(-scale, -scale, scale);
                pose.mulPose(Axis.YP.rotationDegrees(180));
            } else {
                pose.mulPose(Axis.YP.rotationDegrees(180 - yRot)); if (!entity.isHeld()) pose.mulPose(Axis.XP.rotationDegrees(xRot));
                pose.scale(-scale, -scale, scale);
            }
            if (kind == ElectroniteOrdnanceEntity.FRIDGE) pose.translate(0, 1, 0);   // its model stands on y = 0: bring its base down to the feet
            Model model = switch (kind) {
                case ElectroniteOrdnanceEntity.SHOCK -> shockGrenade; case ElectroniteOrdnanceEntity.BOMB -> bomb;
                case ElectroniteOrdnanceEntity.MISSILE -> missile; case ElectroniteOrdnanceEntity.FRIDGE -> fridge; default -> grenade;
            };
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(ElectroniteArsenalModels.TEXTURE)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            pose.popPose();
            super.render(entity, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(ElectroniteOrdnanceEntity entity) { return ElectroniteArsenalModels.TEXTURE; }
        @Override public boolean shouldRender(ElectroniteOrdnanceEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) { return true; }
    }
}
