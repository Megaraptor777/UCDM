package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.AerocolossusEntity;
import net.megonha.ucdm.entity.AerocolossusTornadoEntity;
import net.megonha.ucdm.entity.BodyPart;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.GoldenFeatherEntity;
import net.megonha.ucdm.entity.KiteEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Aerocolossus (1.9 times the model's size: a 21-block wingspan), with the animations of its own model
 * (Recursos/aerocolossus/exportar_modelo.py), pitched along its flight, banking into its turns and spinning about its long axis
 * while it drills. Its violet eye always glows; its gold burns once the storm closes in; and the edges of its wings turn to
 * blades of light only while the Steel Wings cut. Then its tornadoes, its golden feathers and the kite that calls it.
 */
public final class AerocolossusRenderers {
    private AerocolossusRenderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    static final ResourceLocation SKIN = texture("aerocolossus"), EYE = texture("aerocolossus_eye"), GOLD = texture("aerocolossus_gold"), FEATHER = texture("golden_feather"), KITE = texture("storm_kite");
    private static final WingSheets WINGS = new WingSheets("aerocolossus");
    /** The sheets that end in a free edge: the three between the fingers and the one to the body, of both wings. */
    private static final int FREE = 8;

    public static class Boss extends MobRenderer<AerocolossusEntity, BbEntityModel<AerocolossusEntity>> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/aerocolossus.json"), Boss::animate), 4.2F);
            addLayer(new RenderLayer<>(this) {   // the skin of its wings, and their edges while they cut
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, AerocolossusEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    if (entity.isInvisible()) return;
                    BbModel model = getParentModel().model();
                    WINGS.render(model, getParentModel().pose(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN)), light, LivingEntityRenderer.getOverlayCoords(entity, 0), 0xFFFFFFFF);
                    float glow = entity.wingGlow(partial);
                    if (glow > 0) WINGS.blades(model, getParentModel().pose(), pose, buffers.getBuffer(SlashRenderType.BLADE), FREE, 1.0F + 0.15F * Mth.sin(age * 1.9F), glow);
                }
            });
            addLayer(new RenderLayer<>(this) {   // the eye, pulsing softly (brighter while the ray gathers and fires, out while it is stunned), and its gold in the storm
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, AerocolossusEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    if (entity.isInvisible()) return;
                    float blaze = entity.blaze(partial), eye = entity.cast() == AerocolossusEntity.STUNNED ? 0.15F + 0.15F * Mth.sin(age * 2.6F) : entity.cast() == AerocolossusEntity.EYE_BEAM ? 1 : Math.max(blaze, 0.75F + 0.25F * Mth.sin(age * 0.12F));
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(EYE)), 0xF00000, OverlayTexture.NO_OVERLAY, PyrotitanRenderers.scaled(0xFFFFFF, eye));
                    if (blaze > 0) getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(GOLD)), 0xF00000, OverlayTexture.NO_OVERLAY,
                            PyrotitanRenderers.scaled(0xFFC24A, blaze * (0.55F + 0.2F * Mth.sin(age * 0.2F))));
                }
            });
            addLayer(new RenderLayer<>(this) {   // records where the eye is this frame, so the ray leaves exactly from it
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, AerocolossusEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    pose.pushPose();
                    BbModel model = getParentModel().model(); model.transformTo(pose, getParentModel().pose(), model.bone("cabeca"), 0, 52.5F, -56.5F);
                    Vector3f at = pose.last().pose().transformPosition(new Vector3f()); pose.popPose();
                    ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.AERO_EYE, new Vec3(at.x, at.y, at.z));
                    if (entity.storming() && !entity.isInvisible()) {   // the violet fire round it
                        VertexConsumer glow = buffers.getBuffer(SlashRenderType.BLADE); Vec3 eye = new Vec3(at.x, at.y, at.z); double beat = 1 + 0.12 * Mth.sin(age * 0.5F);
                        ElectroniteEffects.sphere(glow, eye, pose.last().pose(), 0.34 * beat, 150, 70, 255, 45); ElectroniteEffects.sphere(glow, eye, pose.last().pose(), 0.2 * beat, 205, 140, 255, 90);
                    }
                }
            });
        }

        private static final String[] NECK = {"pescoco_1", "pescoco_2", "pescoco_3", "cabeca"};
        static void animate(AerocolossusEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
            float partial = age - entity.tickCount;
            if (entity.isDeadOrDying()) { model.apply(pose, "death", BossDeath.progress(entity, partial) * model.length("death"), 1); return; }
            // each blow or skill takes over from what it was doing within four ticks, and gives way as fast
            float turned = entity.turned(partial), calm = entity.shown == null ? turned : entity.faded == null ? 1 - turned : 0;
            if (entity.faded != null) play(model, pose, entity.faded, entity.fadedTicks + age - entity.turnedAt, 1 - turned);
            if (entity.shown != null) play(model, pose, entity.shown, entity.actingTicks(entity.shown) + partial, turned);
            float air = calm * entity.air(partial), ground = calm - air, fast = entity.fast(partial), soar = entity.soar(partial) * (1 - fast), dive = entity.dive(partial), beat = entity.beat(partial);
            model.apply(pose, "fast", age / 20F, air * fast);
            model.apply(pose, "fly", beat, air * soar * (1 - dive)); model.apply(pose, "glide", age / 20F, air * soar * dive);
            model.apply(pose, "fly_idle", beat, air * (1 - soar - fast));
            // its feet are where the distance it has covered puts them, walking or running
            float move = entity.pace(partial) * ground, gait = entity.gait(partial), stride = entity.stride(partial);
            model.apply(pose, "walk", stride * model.length("walk"), move * (1 - gait));
            model.apply(pose, "run", stride * model.length("run"), move * gait);
            model.apply(pose, "idle", age / 20F, ground - move);
            if (entity.hurtTime > 0) {   // it flinches
                float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.07F;
                pose.rotate(model.bone("pescoco_1"), -flinch, flinch * 0.6F, 0); pose.rotate(model.bone("cabeca"), -flinch, -flinch * 0.8F, 0);
            }
            float yaw = Mth.clamp(headYaw, -65, 65) * Mth.DEG_TO_RAD * calm * (1 - 0.7F * fast) / 4, pitch = Mth.clamp(headPitch, -50, 50) * Mth.DEG_TO_RAD * calm * 0.6F * (1 - fast) / 4;
            for (String bone : NECK) pose.rotate(model.bone(bone), pitch, yaw, 0);
        }
        /** One animation {@code ticks} in; one that does not loop stays on its last pose while it fades. */
        private static void play(BbModel model, BbModel.Pose pose, String name, float ticks, float weight) {
            BbModel.Animation animation = model.animation(name);
            if (animation != null) model.apply(pose, name, animation.loop() == BbModel.LOOP ? ticks / 20F : Mth.clamp(ticks / 20F, 0, animation.length()), weight);
        }
        @Override protected void scale(AerocolossusEntity entity, PoseStack pose, float partial) { pose.scale(AerocolossusEntity.SCALE, AerocolossusEntity.SCALE, AerocolossusEntity.SCALE); }
        @Override public ResourceLocation getTextureLocation(AerocolossusEntity entity) { return SKIN; }
        /** Nose up or down along its flight, banking into its turns, and the drill's spin about its long axis, all about the middle of its body. */
        @Override protected void setupRotations(AerocolossusEntity entity, PoseStack pose, float bob, float yBodyRot, float partial, float scale) {
            super.setupRotations(entity, pose, bob, yBodyRot, partial, scale);
            float tilt = entity.tilt(partial), roll = entity.spin(partial) + entity.bank(partial);
            if (tilt == 0 && roll % 360 == 0) return;
            pose.translate(0, AerocolossusEntity.CENTER, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-tilt));
            pose.mulPose(Axis.ZP.rotationDegrees(roll));
            pose.translate(0, -AerocolossusEntity.CENTER, 0);
        }
        @Override protected float getFlipDegrees(AerocolossusEntity entity) { return 0; }
        /** Nothing of it shows while it is under the ground. */
        @Override public boolean shouldRender(AerocolossusEntity entity, Frustum frustum, double x, double y, double z) {
            return !entity.buried() && (frustum.isVisible(entity.getBoundingBox().inflate(9, 5, 9)) || super.shouldRender(entity, frustum, x, y, z));
        }
    }

    /** A funnel of whirling translucent bands, narrow at its foot and wide at its top, turning as it travels; or the hurricane, a wall of them round a calm eye. */
    public static class Tornado extends EntityRenderer<AerocolossusTornadoEntity> {
        public Tornado(EntityRendererProvider.Context context) { super(context); shadowRadius = 0; }
        @Override public void render(AerocolossusTornadoEntity tornado, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            float age = tornado.tickCount + partial, strength = tornado.strength(partial);
            if (tornado.kind() == AerocolossusTornadoEntity.HURRICANE) { hurricane(vertices, matrix, tornado, age, strength); return; }
            boolean soul = tornado.kind() == AerocolossusTornadoEntity.SOUL, fire = tornado.burning();
            double radius = tornado.radius(), height = tornado.height();
            int bands = soul ? 22 : 12, around = soul ? 24 : 14;
            for (int b = 0; b < bands; b++) {
                double h = (b + 0.5) / bands * height, r = radius * (0.35 + 0.65 * (b + 0.5) / bands);
                double sway = Math.sin(age * 0.07 + b * 0.4) * radius * 0.06;
                double turn = age * (soul ? 0.12 : 0.35) * (1 + b * 0.02) + b * 0.9;
                int r0, g0, b0;
                if (soul) { boolean green = b % 2 == 0; r0 = green ? 70 : 60; g0 = green ? 240 : 150; b0 = green ? 170 : 255; }
                else if (fire) { r0 = 255; g0 = b % 3 == 0 ? 210 : b % 3 == 1 ? 130 : 70; b0 = b % 3 == 0 ? 90 : 24; }
                else { int v = b % 2 == 0 ? 190 : 140; r0 = v; g0 = v + 4; b0 = Math.min(255, v + 22); }   // slate greys: they read against the sky
                int alpha = (int) ((soul ? 95 : 120) * strength * (0.6 + 0.4 * Math.sin(b * 1.3 + age * 0.1)));
                // each band is an open ring (a gap where the wind tears it), a little thicker at the top
                double thickness = Math.max(0.15, r * (soul ? 0.07 : 0.14));
                for (int i = 0; i < around - 3; i++) {
                    double a0 = turn + i * Math.PI * 2 / around, a1 = turn + (i + 1) * Math.PI * 2 / around;
                    ElectroniteEffects.tube(vertices, at(matrix, Math.cos(a0) * r + sway, h, Math.sin(a0) * r), at(matrix, Math.cos(a1) * r + sway, h + height / bands * 0.35, Math.sin(a1) * r), thickness, r0, g0, b0, alpha);
                }
            }
            if (soul) {   // its pale core, and the souls of those it killed going round in it
                ElectroniteEffects.tube(vertices, at(matrix, 0, 0, 0), at(matrix, 0, height, 0), radius * 0.18, 180, 255, 230, (int) (35 * strength));
                for (int i = 0; i < Math.min(24, tornado.kills()); i++) {
                    double lift = (age * 0.0035 * (1 + i % 3 * 0.25) + i * 0.618) % 1, a = age * 0.09 + i * 2.39996; int alpha = (int) (255 * strength * Math.sin(Math.PI * Mth.clamp(lift * 1.05, 0, 1)));
                    Vec3 last = null;
                    for (int k = 0; k < 7; k++) {   // a pale head and the tail it drags
                        double back = a - k * 0.1, y = height * (0.06 + 0.86 * lift) - k * 0.12 + 0.3 * Math.sin(age * 0.2 + i), r = radius * (0.35 + 0.65 * lift) * 0.8; Vec3 p = at(matrix, Math.cos(back) * r, y, Math.sin(back) * r);
                        if (k == 0) { ElectroniteEffects.sphere(vertices, p, matrix, 0.75, 120, 255, 230, alpha / 4); ElectroniteEffects.sphere(vertices, p, matrix, 0.42, 230, 255, 250, alpha); }
                        else ElectroniteEffects.tube(vertices, last, p, 0.36 * (1 - k / 7.0), 130, 245, 235, alpha * (7 - k) / 9);
                        last = p;
                    }
                }
            }
            super.render(tornado, yaw, partial, pose, buffers, light);
        }
        private static void hurricane(VertexConsumer vertices, Matrix4f matrix, AerocolossusTornadoEntity tornado, float age, float strength) {
            float up = Mth.clamp(age / AerocolossusTornadoEntity.HURRICANE_RISE, 0, 1); double eye = AerocolossusTornadoEntity.HURRICANE_EYE, wide = AerocolossusTornadoEntity.HURRICANE_RADIUS, height = tornado.height() * up;
            int sides = 40;
            for (int i = 0; i < sides; i++) {   // the edge of the calm: a pale line on the ground, and a veil of wind over it
                double a = i * Math.PI * 2 / sides, b = (i + 1) * Math.PI * 2 / sides, r = eye + 0.25; Vec3 p = at(matrix, Math.cos(a) * r, 0.1, Math.sin(a) * r), q = at(matrix, Math.cos(b) * r, 0.1, Math.sin(b) * r);
                ElectroniteEffects.tube(vertices, p, q, 0.13, 255, 224, 150, (int) (230 * strength * up));
                double lean = 1.25; Vec3 s = at(matrix, Math.cos(b) * r * lean, height * 0.4, Math.sin(b) * r * lean), t = at(matrix, Math.cos(a) * r * lean, height * 0.4, Math.sin(a) * r * lean); int alpha = (int) (54 * strength * up);
                corner(vertices, p, alpha); corner(vertices, q, alpha); corner(vertices, s, 0); corner(vertices, t, 0);
            }
            for (int ring = 0; ring < 5; ring++) for (int level = 0; level < 6; level++) {   // the winds: long torn bands, faster near the eye
                double r = eye + 1.6 + (wide - eye - 2) * ring / 4, h = height * (level + 0.3 + 0.12 * Math.sin(ring * 2 + age * 0.05)) / 6, turn = age * (0.2 - ring * 0.022) + ring * 1.3 + level * 0.8; int v = 150 + (ring * 37 + level * 23) % 90;
                for (int i = 0; i < 26; i++) {
                    if ((i + ring + level) % 13 > 8) continue;
                    double a = turn + i * Math.PI / 13, b = a + Math.PI / 13; float edge = Mth.sin((i + ring + level) % 13 / 8F * Mth.PI);
                    ElectroniteEffects.tube(vertices, at(matrix, Math.cos(a) * r, h, Math.sin(a) * r), at(matrix, Math.cos(b) * r, h + 0.25, Math.sin(b) * r), 0.2 + 0.4 * edge * (0.6 + ring * 0.16), v, v + 4, Math.min(255, v + 24), (int) ((34 + 52 * edge) * strength * up));
                }
            }
        }
        private static void corner(VertexConsumer vertices, Vec3 p, int alpha) { vertices.addVertex((float) p.x, (float) p.y, (float) p.z).setColor(226, 226, 255, alpha); }
        private static Vec3 at(Matrix4f matrix, double x, double y, double z) { return ElectroniteEffects.transform(matrix, new Vec3(x, y, z)); }
        @Override public ResourceLocation getTextureLocation(AerocolossusTornadoEntity entity) { return SKIN; }
    }

    /** A textured corner, lit from above on both faces. */
    private static void corner(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float z, float u, float v, int light) {
        vertices.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }

    /** A golden feather, vane and quill, point first; it trembles before it is called back. */
    public static class Feather extends EntityRenderer<GoldenFeatherEntity> {
        public Feather(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(GoldenFeatherEntity feather, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = feather.tickCount + partial;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-feather.getViewYRot(partial))); pose.mulPose(Axis.XP.rotationDegrees(feather.getViewXRot(partial)));
            if (feather.state() == GoldenFeatherEntity.STIRRING) { pose.mulPose(Axis.YP.rotationDegrees(Mth.sin(age * 3.1F) * 7)); pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(age * 2.3F) * 7)); }
            else if (feather.state() != GoldenFeatherEntity.STUCK) pose.mulPose(Axis.ZP.rotationDegrees(age * 24));
            VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(FEATHER));
            for (int i = 0; i < 2; i++) {   // two vanes, crossed
                pose.mulPose(Axis.ZP.rotationDegrees(90)); PoseStack.Pose at = pose.last();
                corner(vertices, at, -0.36F, 0, 0.35F, 0, 0, LightTexture.FULL_BRIGHT); corner(vertices, at, 0.36F, 0, 0.35F, 1, 0, LightTexture.FULL_BRIGHT);
                corner(vertices, at, 0.36F, 0, -1.81F, 1, 1, LightTexture.FULL_BRIGHT); corner(vertices, at, -0.36F, 0, -1.81F, 0, 1, LightTexture.FULL_BRIGHT);
            }
            pose.popPose();
            super.render(feather, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(GoldenFeatherEntity entity) { return FEATHER; }
    }

    /** The Storm Kite: its skin folded along the spine, leaning on the wind, with a tail of bows behind and its string down to the hand that flies it. */
    public static class Kite extends EntityRenderer<KiteEntity> {
        private static final float SKIN_END = 32 / 48F;
        public Kite(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(KiteEntity kite, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = kite.tickCount + partial; if (kite.struck()) light = LightTexture.FULL_BRIGHT;
            VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(KITE));
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-kite.getViewYRot(partial))); pose.mulPose(Axis.XP.rotationDegrees(38 + Mth.sin(age * 0.11F) * 6)); pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 0.07F) * 12));
            PoseStack.Pose at = pose.last(); float half = 1.3F, fold = -0.32F;
            for (int s = -1; s <= 1; s += 2) {   // the face with the eye looks down at whoever holds it
                float u = s < 0 ? 0 : 1;
                corner(vertices, at, 0, half, 0, 0.5F, 0, light); corner(vertices, at, s * half, half, fold, u, 0, light); corner(vertices, at, s * half, -half, fold, u, SKIN_END, light); corner(vertices, at, 0, -half, 0, 0.5F, SKIN_END, light);
            }
            Vec3 last = new Vec3(0, -half, 0); int bows = 9;   // the tail, waving more the further it is
            for (int i = 1; i <= bows; i++) {
                Vec3 next = new Vec3(Math.sin(age * 0.22 - i * 0.7) * 0.07 * i, -half - i * 0.42, -0.05 * i + Math.cos(age * 0.17 - i * 0.5) * 0.05 * i); float u0 = (i - 1) % 4 / 4F, u1 = u0 + 0.25F;
                corner(vertices, at, (float) last.x - 0.21F, (float) last.y, (float) last.z, u0, SKIN_END, light); corner(vertices, at, (float) last.x + 0.21F, (float) last.y, (float) last.z, u1, SKIN_END, light);
                corner(vertices, at, (float) next.x + 0.21F, (float) next.y, (float) next.z, u1, 40 / 48F, light); corner(vertices, at, (float) next.x - 0.21F, (float) next.y, (float) next.z, u0, 40 / 48F, light);
                last = next;
            }
            pose.popPose();
            Player player = kite.holder();
            if (player != null) string(kite, player, partial, pose.last(), vertices, light);
            if (kite.struck()) {   // the ender eye in it, awake
                VertexConsumer glow = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose(); Vec3 middle = ElectroniteEffects.transform(matrix, Vec3.ZERO); double beat = 1 + 0.15 * Mth.sin(age * 0.5F);
                ElectroniteEffects.sphere(glow, middle, matrix, 1.5 * beat, 150, 80, 255, 40); ElectroniteEffects.sphere(glow, middle, matrix, 0.85 * beat, 190, 130, 255, 70);
            }
            super.render(kite, yaw, partial, pose, buffers, light);
        }
        /** Slack in the middle, from the kite's spine to the player's hand. */
        private static void string(KiteEntity kite, Player player, float partial, PoseStack.Pose pose, VertexConsumer vertices, int light) {
            boolean left = !player.getMainHandItem().is(net.megonha.ucdm.UCDM.STORM_KITE.get()) ^ player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT;
            Vec3 hand = player.getPosition(partial).add(BodyPart.offset(Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot), left ? -0.4 : 0.4, 1.0, 0.45)), end = hand.subtract(kite.getPosition(partial)), last = Vec3.ZERO;
            Vec3 side = new Vec3(-end.z, 0, end.x); side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize(); Vec3 over = side.cross(end).normalize();
            for (int i = 1; i <= 20; i++) {
                double t = i / 20.0; Vec3 next = end.scale(t).add(0, -Math.sin(Math.PI * t) * 1.3, 0);
                for (Vec3 w : new Vec3[]{side.scale(0.022 - 0.016 * t), over.scale(0.022 - 0.016 * t)}) {
                    corner(vertices, pose, (float) (last.x - w.x), (float) (last.y - w.y), (float) (last.z - w.z), 0.02F, 42 / 48F, light); corner(vertices, pose, (float) (last.x + w.x), (float) (last.y + w.y), (float) (last.z + w.z), 0.1F, 42 / 48F, light);
                    corner(vertices, pose, (float) (next.x + w.x), (float) (next.y + w.y), (float) (next.z + w.z), 0.1F, 46 / 48F, light); corner(vertices, pose, (float) (next.x - w.x), (float) (next.y - w.y), (float) (next.z - w.z), 0.02F, 46 / 48F, light);
                }
                last = next;
            }
        }
        @Override public ResourceLocation getTextureLocation(KiteEntity entity) { return KITE; }
    }
}
