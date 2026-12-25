package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.PyrotitanEntity;
import net.megonha.ucdm.entity.PyrotitanProjectileEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.Minecraft;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Pyrotitan (3.5 times the model's size), with the animations of his own model (Recursos/pyrotitan/exportar_modelo.py), in
 * the skin of the fire he burns, with his glowing eyes, the magma veins that spread over him as he weakens (tinted by his fire), the right arm glowing from red to white while he
 * charges the Piston Fist, and the open core of an interrupted Supernova; and his fireballs, boulder and fragments.
 */
public final class PyrotitanRenderers {
    private PyrotitanRenderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    static final ResourceLocation[] SKINS = {texture("pyrotitan"), texture("pyrotitan_blue"), texture("pyrotitan_green"), texture("pyrotitan_black")};
    static final ResourceLocation EYES = texture("pyrotitan_eyes"), WHITE = texture("pyrotitan_veins3");
    static final ResourceLocation[] VEINS = {texture("pyrotitan_veins1"), texture("pyrotitan_veins2"), texture("pyrotitan_veins3")};
    /** The glow of each fire's eyes and veins. */
    static final int[] GLOW = {0xFFB040, 0x6CC4FF, 0x7CFF8A, 0xC060FF};
    private static final WingSheets WINGS = new WingSheets("pyrotitan");
    static int scaled(int rgb, float k) {
        int r = (int) ((rgb >> 16 & 255) * k), g = (int) ((rgb >> 8 & 255) * k), b = (int) ((rgb & 255) * k);
        return 0xFF000000 | Mth.clamp(r, 0, 255) << 16 | Mth.clamp(g, 0, 255) << 8 | Mth.clamp(b, 0, 255);
    }

    public static class Boss extends MobRenderer<PyrotitanEntity, BbEntityModel<PyrotitanEntity>> {
        /** Where his chest is this frame, for the Supernova swelling in it. */
        private Vec3 chest = Vec3.ZERO;

        public Boss(EntityRendererProvider.Context context) {
            super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/pyrotitan.json"), Boss::animate), 3.8F);
            addLayer(new RenderLayer<>(this) {   // the skin of his wings
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, PyrotitanEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    if (!entity.isInvisible()) WINGS.render(getParentModel().model(), getParentModel().pose(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SKINS[entity.flame()])),
                            light, LivingEntityRenderer.getOverlayCoords(entity, 0), 0xFFFFFFFF);
                }
            });
            addLayer(new RenderLayer<>(this) {   // the eyes, then the veins, pulsing in the colour of his fire
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, PyrotitanEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    if (entity.isInvisible()) return;
                    int fire = entity.flame();
                    float pulse = 0.75F + 0.25F * Mth.sin(age * 0.15F);
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(EYES)), 0xF00000, OverlayTexture.NO_OVERLAY, scaled(GLOW[fire], 1));
                    int stage = entity.exposed() || entity.cast() == PyrotitanEntity.SUPERNOVA ? 3 : entity.veins();
                    if (stage > 0) getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(VEINS[stage - 1])), 0xF00000, OverlayTexture.NO_OVERLAY,
                            scaled(GLOW[fire], (entity.exposed() ? 1 : 0.55F + 0.15F * stage) * pulse));
                }
            });
            addLayer(new RenderLayer<>(this) {   // the Piston Fist heating up: his right arm glows red, orange, then white
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, PyrotitanEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    if (entity.cast() != PyrotitanEntity.PISTON || entity.isInvisible()) return;
                    float heat = Mth.clamp((entity.castTicks() + partial) / PyrotitanEntity.PISTON_CHARGE, 0, 1);
                    if (entity.castTicks() > PyrotitanEntity.PISTON_CHARGE + 6) heat = Math.max(0, 1 - (entity.castTicks() - PyrotitanEntity.PISTON_CHARGE - 6) / 10F);
                    if (heat <= 0) return;
                    int color = heat < 0.5F ? lerp(0xFF2A00, 0xFF9A20, heat * 2) : lerp(0xFF9A20, 0xFFFFF0, heat * 2 - 1);
                    BbModel model = getParentModel().model();
                    model.render(pose, buffers.getBuffer(RenderType.eyes(SKINS[0])), getParentModel().pose(), model.bone("antebraco_d"), 0xF00000, OverlayTexture.NO_OVERLAY, scaled(color, heat));
                }
            });
            addLayer(new RenderLayer<>(this) {   // records where his palms and his chest are this frame, so the fire leaves exactly from them
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, PyrotitanEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.PYRO_RIGHT_HAND, point(pose, "mao_d", 20, 29.3F, -2));
                    ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.PYRO_LEFT_HAND, point(pose, "mao_e", -20, 29.3F, -2));
                    ElectroniteEffects.anchor(entity.getId(), PyrotitanEffects.RIGHT_EYE, point(pose, "cabeca", 3.18F, 64.76F, -16.6F));
                    ElectroniteEffects.anchor(entity.getId(), PyrotitanEffects.LEFT_EYE, point(pose, "cabeca", -3.18F, 64.76F, -16.6F));
                    chest = point(pose, "torax", 0, 53, -6);
                }
                private Vec3 point(PoseStack pose, String bone, float x, float y, float z) {
                    pose.pushPose();
                    BbModel model = getParentModel().model();
                    model.transformTo(pose, getParentModel().pose(), model.bone(bone), x, y, z);
                    Vector3f at = pose.last().pose().transformPosition(new Vector3f());
                    pose.popPose();
                    return new Vec3(at.x, at.y, at.z);
                }
            });
        }

        static void animate(PyrotitanEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
            float partial = age - entity.tickCount;
            if (entity.isDeadOrDying()) { model.apply(pose, "death", BossDeath.progress(entity, partial) * model.length("death"), 1); return; }
            // each blow or skill takes over from what he was doing within four ticks, and gives way as fast
            float turned = entity.turned(partial), calm = entity.shown == null ? turned : entity.faded == null ? 1 - turned : 0;
            if (entity.faded != null) play(model, pose, entity.faded, entity.fadedTicks + age - entity.turnedAt, 1 - turned);
            if (entity.shown != null) play(model, pose, entity.shown, entity.actingTicks(entity.shown) + partial, turned);
            float air = calm * entity.flightBlend(partial), ground = calm - air, soar = entity.soar(partial);
            // Opening his way, one arm leaves the stride for a swipe while the legs keep going.
            String clip = entity.clearsLeft ? "clear_m" : "clear", arm = entity.clearsLeft ? "braco_e" : "braco_d";
            float swipe = (age - entity.clearStarted) / 20F, length = model.length(clip), out = swipe < 0 || swipe >= length ? 0 : calm * Mth.clamp(Math.min(swipe / 0.08F, (length - swipe) / 0.16F), 0, 1);
            model.apply(pose, "fly_idle", age / 20F, model.limb(arm, air * (1 - soar) * (1 - out), air * (1 - soar))); model.apply(pose, "fly", age / 20F, model.limb(arm, air * soar * (1 - out), air * soar));
            // the hooves are where the distance he has covered puts them, walking or running
            float move = entity.pace(partial) * ground, gait = entity.gait(partial), stride = entity.stride(partial);
            model.apply(pose, "walk", stride * model.length("walk"), model.limb(arm, move * (1 - gait) * (1 - out), move * (1 - gait)));
            model.apply(pose, "run", stride * model.length("run"), model.limb(arm, move * gait * (1 - out), move * gait));
            model.apply(pose, "idle", age / 20F, model.limb(arm, (ground - move) * (1 - out), ground - move));
            if (out > 0) model.apply(pose, clip, swipe, model.limb("cintura", out, 0));
            if (entity.hurtTime > 0) {   // he flinches
                float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.08F;
                pose.rotate(model.bone("torax"), -flinch, 0, 0); pose.rotate(model.bone("cabeca"), -flinch, flinch * 0.8F, 0);
            }
            float yaw = Mth.clamp(headYaw, -50, 50) * Mth.DEG_TO_RAD * calm / 2, pitch = Mth.clamp(headPitch, -50, 50) * Mth.DEG_TO_RAD;
            boolean flame = entity.cast() == PyrotitanEntity.FLAMETHROWER;   // breathing fire from his palms, he leans to his prey
            if (flame) pose.rotate(model.bone("torax"), pitch * 0.4F, 0, 0);
            pose.rotate(model.bone("pescoco"), pitch * 0.25F * calm, yaw, 0); pose.rotate(model.bone("cabeca"), pitch * (flame ? 0.3F : 0.35F * calm), yaw, 0);
        }
        /** One animation {@code ticks} in; one that does not loop stays on its last pose while it fades. */
        private static void play(BbModel model, BbModel.Pose pose, String name, float ticks, float weight) {
            BbModel.Animation animation = model.animation(name);
            if (animation != null) model.apply(pose, name, animation.loop() == BbModel.LOOP ? ticks / 20F : Mth.clamp(ticks / 20F, 0, animation.length()), weight);
        }

        static int lerp(int a, int b, float t) {
            int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255), bl = (int) Mth.lerp(t, a & 255, b & 255);
            return r << 16 | g << 8 | bl;
        }
        @Override protected void scale(PyrotitanEntity entity, PoseStack pose, float partial) { pose.scale(PyrotitanEntity.SCALE, PyrotitanEntity.SCALE, PyrotitanEntity.SCALE); }
        /** He collapses with his own animation, not with the vanilla flip. */
        @Override protected float getFlipDegrees(PyrotitanEntity entity) { return 0; }
        /** The wings, the horns and a raised arm reach far past the hitbox. */
        @Override public boolean shouldRender(PyrotitanEntity entity, Frustum frustum, double x, double y, double z) {
            return frustum.isVisible(entity.getBoundingBox().inflate(9, 5, 9)) || super.shouldRender(entity, frustum, x, y, z);
        }
        @Override public ResourceLocation getTextureLocation(PyrotitanEntity entity) { return SKINS[entity.flame()]; }
        @Override public void render(PyrotitanEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            super.render(entity, yaw, partial, pose, buffers, light);
            if (entity.cast() == PyrotitanEntity.SUPERNOVA && entity.castTicks() < PyrotitanEntity.SUPERNOVA_BLAST || entity.exposed()) core(entity, partial, pose, buffers);
        }
        /** The Supernova swelling in his chest (white-hot, faster and brighter as it counts down), or his open core. */
        private void core(PyrotitanEntity entity, float partial, PoseStack pose, MultiBufferSource buffers) {
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            float age = entity.tickCount + partial;
            int rgb = GLOW[entity.flame()], r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            if (entity.exposed()) {
                float beat = 0.8F + 0.2F * Mth.sin(age * 0.6F);
                ElectroniteEffects.sphere(vertices, chest, matrix, 1.5 * beat, 255, 120, 40, 160);
                ElectroniteEffects.sphere(vertices, chest, matrix, 0.9 * beat, 255, 230, 160, 220);
                return;
            }
            float build = Mth.clamp((entity.castTicks() + partial) / PyrotitanEntity.SUPERNOVA_BLAST, 0, 1), flicker = 1 + 0.08F * Mth.sin(age * (1 + 3 * build));
            ElectroniteEffects.sphere(vertices, chest, matrix, (2 + 6 * build) * flicker, r, g, b, (int) (30 + 50 * build));
            ElectroniteEffects.sphere(vertices, chest, matrix, (1 + 2.5 * build) * flicker, 255, 255, 230, (int) (90 + 120 * build));
        }
    }

    /** A fireball (a glowing ball of its fire), the burning boulder (a lump of rock and magma) or one of its fragments. */
    public static class Projectile extends EntityRenderer<PyrotitanProjectileEntity> {
        private static final BlockState[] ROCK = {Blocks.BLACKSTONE.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.BASALT.defaultBlockState(),
                Blocks.NETHERRACK.defaultBlockState()};
        public Projectile(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(PyrotitanProjectileEntity ball, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = ball.tickCount + partial;
            int rgb = GLOW[ball.flame()], r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            pose.pushPose();
            pose.translate(0, ball.getBbHeight() / 2, 0);
            VertexConsumer glow = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            Vec3 center = ElectroniteEffects.transform(matrix, Vec3.ZERO);
            switch (ball.kind()) {
                case PyrotitanProjectileEntity.BOULDER -> {
                    ElectroniteEffects.sphere(glow, center, matrix, PyrotitanEntity.ROCK_RADIUS + 1, r, g, b, 45);
                    // it hangs still in his hands and tumbles, slowly, once thrown
                    pose.mulPose(Axis.XP.rotationDegrees(ball.isHeld() ? 12 : age * 5)); pose.mulPose(Axis.ZP.rotationDegrees(ball.isHeld() ? 7 : age * 3));
                    // A rough ball of whole blocks, some 400 of them (Lord Golem's boulder never has more than 90): only its shell is drawn.
                    for (int x = -4; x <= 4; x++) for (int y = -4; y <= 4; y++) for (int z = -4; z <= 4; z++) {
                        int d = x * x + y * y + z * z;
                        if (d > 20 || d < 9) continue;   // 20: the corners of the 9x9x9 grid come off; under 9 nothing shows
                        pose.pushPose();
                        pose.translate(x * 1.06F - 0.5F, y * 1.06F - 0.5F, z * 1.06F - 0.5F);
                        BlockState rock = ROCK[Math.floorMod(x * 7 + y * 3 + z * 5, ROCK.length)];
                        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(rock, pose, buffers, 0xF000F0, OverlayTexture.NO_OVERLAY);
                        pose.popPose();
                    }
                }
                case PyrotitanProjectileEntity.FRAGMENT -> {
                    ElectroniteEffects.sphere(glow, center, matrix, 0.7, r, g, b, 50);
                    pose.mulPose(Axis.XP.rotationDegrees(age * 17)); pose.mulPose(Axis.YP.rotationDegrees(age * 11));
                    pose.translate(-0.3F, -0.3F, -0.3F); pose.scale(0.6F, 0.6F, 0.6F);
                    Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.MAGMA_BLOCK.defaultBlockState(), pose, buffers, 0xF000F0, OverlayTexture.NO_OVERLAY);
                }
                default -> {   // layered shells of fire, the core almost white, flickering
                    float flicker = 0.9F + 0.1F * Mth.sin(age * 1.7F);
                    ElectroniteEffects.sphere(glow, center, matrix, 1.3 * flicker, r, g, b, 60);
                    ElectroniteEffects.sphere(glow, center, matrix, 0.95, Math.min(255, r + 40), Math.min(255, g + 40), Math.min(255, b + 40), 110);
                    ElectroniteEffects.sphere(glow, center, matrix, 0.6, 255, 250, 225, 200);
                }
            }
            pose.popPose();
            super.render(ball, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(PyrotitanProjectileEntity entity) { return WHITE; }
        @Override protected int getBlockLightLevel(PyrotitanProjectileEntity entity, net.minecraft.core.BlockPos pos) { return 15; }
    }
}
