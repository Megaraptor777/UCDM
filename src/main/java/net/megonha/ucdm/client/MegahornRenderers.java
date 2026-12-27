package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.MegahornEntity;
import net.megonha.ucdm.entity.MegahornMissileEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** The Megahorn, with the animations of its own model (Recursos/megahorn), and its fist in flight: the very one that is missing from its arm. */
public final class MegahornRenderers {
    /** Of a model unit, in sixteenths of a block: 3.5 blocks to the tip of the horn (see modelo.py). */
    private static final float SCALE = 3.5F * 16 / 139.2F;
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation MODEL = id("bbmodel/megahorn.json"), TEXTURE = id("textures/entity/megahorn.png");
    private static final RenderType EYES = RenderType.eyes(id("textures/entity/megahorn_glow.png"));
    private static final String[] HANDS = {"mao_d", "mao_e"}, WINGS = {"asa_d", "asa_e"}, ON_CHEST = {"pescoco", "braco_d", "braco_e", "elitro_d", "elitro_e"};
    private MegahornRenderers() { }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    public static class Body extends MobRenderer<MegahornEntity, BbEntityModel<MegahornEntity>> {
        public Body(EntityRendererProvider.Context context) {
            super(context, new BbEntityModel<>(MODEL, Body::animate), 0.8F);
            addLayer(new RenderLayer<>(this) {
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MegahornEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                    if (beast.isInvisible()) return;
                    float life = beast.isDeadOrDying() ? Mth.clamp(1 - (beast.deathTime + partial - 26) / 14, 0, 1) : 1; if (life <= 0.02F) return;
                    int v = (int) (255 * life); BbModel model = getParentModel().model();
                    model.renderOnly(pose, buffers.getBuffer(EYES), getParentModel().pose(), model.bone("cabeca"), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | v << 16 | v << 8 | v);
                }
            });
        }
        /** Weights for a whole animation: that much from the waist up, that much below. */
        private static float[] halves(BbModel model, float above, float below) { return model.limb("barriga", above, below); }

        static void animate(MegahornEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
            float partial = age - beast.tickCount, shell = smooth(beast.shell(partial)); boolean dead = beast.isDeadOrDying();
            for (int side = 0; side < 2; side++) {
                float grown = beast.fist(side, partial); int hand = model.bone(HANDS[side]);
                pose.hide(hand, grown < 0.05F); if (grown < 1) { float size = grown * (1.25F - 0.25F * grown); pose.scale(hand, size, size, size); }
                pose.hide(model.bone(WINGS[side]), shell < 0.08F);
            }
            model.apply(pose, "shell_shut", 0, 1 - shell); model.apply(pose, "shell_open", age / 20, shell); model.apply(pose, "wings", age / 20, dead ? 0 : shell);
            if (dead) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
            float air = smooth(beast.air(partial)), quick = smooth(beast.airPace(partial)), mix = smooth(beast.mix(partial));
            // what it does takes over from what it was doing; in the air the blows are only from the waist up
            float[] left = {1, 1};
            clip(model, pose, beast.shown(), beast.actionFor(partial), mix, air, left); clip(model, pose, beast.before(), beast.beforeFor(partial), 1 - mix, air, left);
            float dodge = beast.dodgeFor(partial), dodging = dodge < 0 || dodge >= MegahornEntity.DODGE_TICKS ? 0 : 1;
            if (dodging > 0) {
                String way = beast.dodgeShown() == MegahornEntity.DODGE_UP ? "dodge_up" : beast.dodgeShown() == MegahornEntity.DODGE_LEFT ? "dodge_l" : "dodge_r";
                dodging = Math.min(1, Math.min(dodge / 1.5F, (MegahornEntity.DODGE_TICKS - dodge) / 2)); model.apply(pose, way, dodge / 20, dodging); left[0] *= 1 - dodging; left[1] *= 1 - dodging;
            }
            float up = Math.max(0, left[0]), down = Math.max(0, left[1]), pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = beast.stride(partial), watch = smooth(beast.watch(partial)), alert = smooth(beast.alert(partial)) * (1 - watch);
            // opening its way, its arms leave the stride for a punch while the legs keep going
            float swipe = beast.clearFor(partial) / 20; String punch = beast.clearedLeft() ? "clear_l" : "clear_r"; float length = model.length(punch), out = swipe < 0 || swipe >= length ? 0 : smooth(Mth.clamp(Math.min(swipe / 0.08F, (length - swipe) / 0.16F), 0, 1)) * up;
            if (out > 0) { model.apply(pose, punch, swipe, out); up *= 1 - out; }
            float ground = 1 - air, still = ground * (1 - pace), going = ground * pace;
            base(model, pose, "idle", age / 20, still * (1 - watch - alert), up, down); base(model, pose, "ready", age / 20, still * alert, up, down); base(model, pose, "sentry", age / 20, still * watch, up, down);
            base(model, pose, "walk", stride * model.length("walk"), going * (1 - gait), up, down); base(model, pose, "run", stride * model.length("run"), going * gait, up, down);
            base(model, pose, "hover", age / 20, air * (1 - quick), up, down); base(model, pose, "fly", age / 20, air * quick, up, down);
            float hurt = beast.hurtFor(partial) / 20; if (hurt >= 0 && hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, 0.9F);
            if (beast.shown() == MegahornEntity.POISON) {   // its chest swells with the poison
                float t = beast.actionFor(partial), full = 1 + 0.11F * smooth(Mth.clamp(t / 9, 0, 1)) * (1 - smooth(Mth.clamp((t - 11) / 9, 0, 1)));
                pose.scale(model.bone("peito"), full, full, full); for (String bone : ON_CHEST) pose.scale(model.bone(bone), 1 / full, 1 / full, 1 / full);
            }
            float free = 0.25F + 0.75F * Math.max(0, left[0]), yaw = Mth.clamp(headYaw, -55, 55) * Mth.DEG_TO_RAD * free, pitch = Mth.clamp(headPitch, -30, 30) * Mth.DEG_TO_RAD * free * 0.8F;
            pose.rotate(model.bone("pescoco"), pitch * 0.4F, yaw * 0.4F, 0); pose.rotate(model.bone("cabeca"), pitch * 0.6F, yaw * 0.6F, 0);
        }
        private static void base(BbModel model, BbModel.Pose pose, String name, float seconds, float weight, float up, float down) { if (weight * (up + down) > 0.001F) model.apply(pose, name, seconds, halves(model, weight * up, weight * down)); }
        private static void clip(BbModel model, BbModel.Pose pose, int action, float ticks, float weight, float air, float[] left) {
            if (action == MegahornEntity.NONE || weight <= 0) return;
            String name = MegahornEntity.clip(action); float below = action <= MegahornEntity.SLASH ? weight * (1 - air) : weight;
            model.apply(pose, name, Math.min(ticks / 20, model.length(name)), halves(model, weight, below)); left[0] -= weight; left[1] -= below;
        }

        /** It falls with its own animation, not with the vanilla flip. */
        @Override protected float getFlipDegrees(MegahornEntity beast) { return 0; }
        @Override protected void scale(MegahornEntity beast, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
        /** Its arms, its horn and its open wings reach past the hitbox. */
        @Override public boolean shouldRender(MegahornEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBox().inflate(2, 1.5, 2)) || super.shouldRender(beast, frustum, x, y, z); }
        @Override public ResourceLocation getTextureLocation(MegahornEntity beast) { return TEXTURE; }
    }

    /** Knuckles first, spinning a little, on a jet of flame out of its wrist. */
    public static class Fist extends EntityRenderer<MegahornMissileEntity> {
        private BbModel model; private BbModel.Pose posed;
        public Fist(EntityRendererProvider.Context context) { super(context); shadowRadius = 0.2F; }
        @Override public void render(MegahornMissileEntity missile, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            if (model == null) { model = BbModel.get(MODEL); posed = model.newPose(); }
            Vec3 velocity = missile.getDeltaMovement(), way = velocity.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : velocity.normalize(); float age = missile.tickCount + partial, flicker = 0.8F + 0.2F * Mth.sin(age * 2.3F);
            pose.pushPose(); pose.translate(0, missile.getBbHeight() / 2, 0);
            Matrix4f matrix = pose.last().pose(); VertexConsumer flame = buffers.getBuffer(SlashRenderType.BLADE); Vec3 wrist = way.scale(-0.12);
            Vec3 across = Math.abs(way.y) > 0.9 ? new Vec3(1, 0, 0) : way.cross(new Vec3(0, 1, 0)).normalize(), up = way.cross(across).normalize();
            jet(flame, matrix, wrist, way, across, up, 0.95 + 0.4 * flicker, 0.17, 255, 92, 20, 120); jet(flame, matrix, wrist, way, across, up, 0.6 + 0.35 * flicker, 0.12, 255, 160, 40, 200); jet(flame, matrix, wrist, way, across, up, 0.3 + 0.2 * flicker, 0.07, 255, 244, 190, 240);
            pose.mulPose(Axis.YP.rotation((float) Mth.atan2(way.x, way.z))); pose.mulPose(Axis.XP.rotation((float) -Math.asin(Mth.clamp(way.y, -1, 1)) - Mth.HALF_PI));   // the model's down is ahead
            pose.mulPose(Axis.YP.rotationDegrees(age * 14)); pose.scale(-SCALE, -SCALE, SCALE);
            int hand = model.bone(HANDS[missile.isRight() ? 0 : 1]); float side = missile.isRight() ? 1 : -1;
            // its middle, not its wrist, on the line of flight
            Matrix4f there = new Matrix4f(); PoseStack at = new PoseStack(); model.transformTo(at, posed, hand, 28.3F * side, 42.7F, -6.1F); there.set(at.last().pose()); org.joml.Vector3f middle = there.transformPosition(new org.joml.Vector3f());
            pose.translate(-middle.x, -middle.y, -middle.z);
            model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), posed, hand, LightTexture.pack(Math.max(10, LightTexture.block(light)), LightTexture.sky(light)), OverlayTexture.NO_OVERLAY, -1);
            pose.popPose();
            super.render(missile, yaw, partial, pose, buffers, light);
        }
        /** A flame out of there against the way it flies: it swells a little, then narrows to a point as it fades. */
        private static void jet(VertexConsumer vertices, Matrix4f matrix, Vec3 from, Vec3 way, Vec3 across, Vec3 up, double length, double wide, int r, int g, int b, int alpha) {
            double[] along = {0, 0.25, 0.6, 1}, size = {0.75, 1, 0.55, 0}, shown = {1, 1, 0.7, 0};
            for (int k = 0; k < 3; k++) for (int i = 0; i < 8; i++) {
                double a0 = i * Math.PI / 4, a1 = (i + 1) * Math.PI / 4;
                corner(vertices, matrix, from, way, across, up, along[k] * length, size[k] * wide, a0, r, g, b, (int) (alpha * shown[k])); corner(vertices, matrix, from, way, across, up, along[k + 1] * length, size[k + 1] * wide, a0, r, g, b, (int) (alpha * shown[k + 1]));
                corner(vertices, matrix, from, way, across, up, along[k + 1] * length, size[k + 1] * wide, a1, r, g, b, (int) (alpha * shown[k + 1])); corner(vertices, matrix, from, way, across, up, along[k] * length, size[k] * wide, a1, r, g, b, (int) (alpha * shown[k]));
            }
        }
        private static void corner(VertexConsumer vertices, Matrix4f matrix, Vec3 from, Vec3 way, Vec3 across, Vec3 up, double back, double out, double a, int r, int g, int b, int alpha) {
            Vec3 p = from.subtract(way.scale(back)).add(across.scale(Math.cos(a) * out)).add(up.scale(Math.sin(a) * out)); vertices.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, alpha);
        }
        @Override public ResourceLocation getTextureLocation(MegahornMissileEntity missile) { return TEXTURE; }
    }
}
