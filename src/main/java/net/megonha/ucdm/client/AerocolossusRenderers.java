package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.AerocolossusEntity;
import net.megonha.ucdm.entity.AerocolossusTornadoEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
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
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Aerocolossus (2.22 times the model's size: a 21-block wingspan), pitched along its flight and spun about its long
 * axis while it drills, with its violet eye always glowing and its steel wings burning white during the Steel Wings;
 * and its tornadoes, funnels of whirling bands (grey-white cyclones, the blue-green Soul Tornado).
 */
public final class AerocolossusRenderers {
    private AerocolossusRenderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    static final ResourceLocation SKIN = texture("aerocolossus"), EYE = texture("aerocolossus_eye"), WINGS = texture("aerocolossus_wings");
    /** Height of the body's middle above its feet, in blocks: it pitches and spins about this point. */
    static final float CENTER = 24 * AerocolossusEntity.SCALE / 16;

    static int grey(float k) { int v = Mth.clamp((int) (255 * k), 0, 255); return 0xFF000000 | v << 16 | v << 8 | v; }

    public static class Boss extends MobRenderer<AerocolossusEntity, AerocolossusModel> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new AerocolossusModel(context.bakeLayer(AerocolossusModel.LAYER_LOCATION)), 4.5F);
            addLayer(new RenderLayer<>(this) {   // the eye, pulsing softly (brighter while the ray gathers and fires), and the burning wings
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, AerocolossusEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    float eye = entity.cast() == AerocolossusEntity.EYE_BEAM ? 1 : 0.75F + 0.25F * Mth.sin(age * 0.12F);
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(EYE)), 0xF00000, OverlayTexture.NO_OVERLAY, grey(eye));
                    float glow = entity.wingGlow(partial);
                    if (glow > 0) getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(WINGS)), 0xF00000, OverlayTexture.NO_OVERLAY,
                            grey(glow * (0.85F + 0.15F * Mth.sin(age * 0.9F))));
                }
            });
            addLayer(new RenderLayer<>(this) {   // records where the eye is this frame, so the ray leaves exactly from it
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, AerocolossusEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    pose.pushPose(); getParentModel().translateToEye(pose);
                    Vector3f point = new Vector3f(); pose.last().pose().transformPosition(point);
                    ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.AERO_EYE, new Vec3(point.x, point.y, point.z));
                    pose.popPose();
                }
            });
        }
        @Override protected void scale(AerocolossusEntity entity, PoseStack pose, float partial) { pose.scale(AerocolossusEntity.SCALE, AerocolossusEntity.SCALE, AerocolossusEntity.SCALE); }
        @Override public ResourceLocation getTextureLocation(AerocolossusEntity entity) { return SKIN; }
        /** Nose up or down along its flight, banking into its turns, and the drill's spin about its long axis, all about the middle of its body. */
        @Override protected void setupRotations(AerocolossusEntity entity, PoseStack pose, float bob, float yBodyRot, float partial, float scale) {
            super.setupRotations(entity, pose, bob, yBodyRot, partial, scale);
            float tilt = entity.tilt(partial), roll = entity.spin(partial) + entity.pose(AerocolossusEntity.BANK, partial);
            if (tilt == 0 && roll % 360 == 0) return;
            pose.translate(0, CENTER, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-tilt));
            pose.mulPose(Axis.ZP.rotationDegrees(roll));
            pose.translate(0, -CENTER, 0);
        }
        @Override protected float getFlipDegrees(AerocolossusEntity entity) { return 0; }
    }

    /** A funnel of whirling translucent bands, narrow at its foot and wide at its top, turning as it travels. */
    public static class Tornado extends EntityRenderer<AerocolossusTornadoEntity> {
        public Tornado(EntityRendererProvider.Context context) { super(context); shadowRadius = 0; }
        @Override public void render(AerocolossusTornadoEntity tornado, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            boolean soul = tornado.kind() == AerocolossusTornadoEntity.SOUL;
            float age = tornado.tickCount + partial, strength = tornado.strength(partial);
            double radius = tornado.radius(), height = tornado.height();
            int bands = soul ? 22 : 12, around = soul ? 24 : 14;
            for (int b = 0; b < bands; b++) {
                double h = (b + 0.5) / bands * height, r = radius * (0.35 + 0.65 * (b + 0.5) / bands);
                double sway = Math.sin(age * 0.07 + b * 0.4) * radius * 0.06;
                double turn = age * (soul ? 0.12 : 0.35) * (1 + b * 0.02) + b * 0.9;
                int r0, g0, b0;
                if (soul) { boolean green = b % 2 == 0; r0 = green ? 70 : 60; g0 = green ? 240 : 150; b0 = green ? 170 : 255; }
                else { int v = b % 2 == 0 ? 190 : 140; r0 = v; g0 = v + 4; b0 = Math.min(255, v + 22); }   // slate greys: they read against the sky
                int alpha = (int) ((soul ? 95 : 120) * strength * (0.6 + 0.4 * Math.sin(b * 1.3 + age * 0.1)));
                // each band is an open ring (a gap where the wind tears it), a little thicker at the top
                double thickness = Math.max(0.15, r * (soul ? 0.07 : 0.14));
                for (int i = 0; i < around - 3; i++) {
                    double a0 = turn + i * Math.PI * 2 / around, a1 = turn + (i + 1) * Math.PI * 2 / around;
                    Vec3 p0 = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(a0) * r + sway, h, Math.sin(a0) * r));
                    Vec3 p1 = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(a1) * r + sway, h + height / bands * 0.35, Math.sin(a1) * r));
                    ElectroniteEffects.tube(vertices, p0, p1, thickness, r0, g0, b0, alpha);
                }
            }
            if (soul) {   // its pale core
                Vec3 foot = ElectroniteEffects.transform(matrix, new Vec3(0, 0, 0)), top = ElectroniteEffects.transform(matrix, new Vec3(0, height, 0));
                ElectroniteEffects.tube(vertices, foot, top, radius * 0.18, 180, 255, 230, (int) (35 * strength));
            }
            super.render(tornado, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(AerocolossusTornadoEntity entity) { return SKIN; }
    }
}
