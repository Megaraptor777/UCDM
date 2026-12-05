package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.PyrotitanEntity;
import net.megonha.ucdm.entity.PyrotitanProjectileEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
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
 * Pyrotitan (3.3 times the model's size) in the skin of the fire he burns, with his glowing eyes and nostrils, the
 * magma veins that spread over him as he weakens (tinted by his fire), the right arm glowing from red to white while he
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
    static int scaled(int rgb, float k) {
        int r = (int) ((rgb >> 16 & 255) * k), g = (int) ((rgb >> 8 & 255) * k), b = (int) ((rgb & 255) * k);
        return 0xFF000000 | Mth.clamp(r, 0, 255) << 16 | Mth.clamp(g, 0, 255) << 8 | Mth.clamp(b, 0, 255);
    }

    public static class Boss extends MobRenderer<PyrotitanEntity, PyrotitanModel> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new PyrotitanModel(context.bakeLayer(PyrotitanModel.LAYER_LOCATION)), 3.8F);
            addLayer(new RenderLayer<>(this) {   // eyes and nostrils, then the veins, pulsing in the colour of his fire
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, PyrotitanEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    int fire = entity.flame();
                    float pulse = 0.75F + 0.25F * Mth.sin(age * 0.15F);
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(EYES)), 0xF00000, OverlayTexture.NO_OVERLAY, scaled(GLOW[fire], 1));
                    int stage = entity.veins();
                    if (stage > 0) getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(VEINS[stage - 1])), 0xF00000, OverlayTexture.NO_OVERLAY,
                            scaled(GLOW[fire], (entity.exposed() ? 1 : 0.55F + 0.15F * stage) * pulse));
                }
            });
            addLayer(new RenderLayer<>(this) {   // the Piston Fist heating up: his right arm glows red, orange, then white
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, PyrotitanEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    if (entity.cast() != PyrotitanEntity.PISTON) return;
                    float heat = Mth.clamp((entity.castTicks() + partial) / PyrotitanEntity.PISTON_CHARGE, 0, 1);
                    if (entity.castTicks() > PyrotitanEntity.PISTON_CHARGE + 6) heat = Math.max(0, 1 - (entity.castTicks() - PyrotitanEntity.PISTON_CHARGE - 6) / 10F);
                    if (heat <= 0) return;
                    int color = heat < 0.5F ? lerp(0xFF2A00, 0xFF9A20, heat * 2) : lerp(0xFF9A20, 0xFFFFF0, heat * 2 - 1);
                    getParentModel().onlyArm(true, true);
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(SKINS[0])), 0xF00000, OverlayTexture.NO_OVERLAY, scaled(color, heat));
                    getParentModel().onlyArm(true, false);
                }
            });
            addLayer(new RenderLayer<>(this) {   // records where his fists are this frame, so the fire leaves exactly from them
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, PyrotitanEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    for (boolean right : new boolean[]{true, false}) {
                        pose.pushPose(); getParentModel().translateToHand(pose, right);
                        Vector3f point = new Vector3f(); pose.last().pose().transformPosition(point);
                        ElectroniteEffects.anchor(entity.getId(), right ? ElectroniteArcPayload.PYRO_RIGHT_HAND : ElectroniteArcPayload.PYRO_LEFT_HAND, new Vec3(point.x, point.y, point.z));
                        pose.popPose();
                    }
                }
            });
        }
        static int lerp(int a, int b, float t) {
            int r = (int) Mth.lerp(t, a >> 16 & 255, b >> 16 & 255), g = (int) Mth.lerp(t, a >> 8 & 255, b >> 8 & 255), bl = (int) Mth.lerp(t, a & 255, b & 255);
            return r << 16 | g << 8 | bl;
        }
        @Override protected void scale(PyrotitanEntity entity, PoseStack pose, float partial) { pose.scale(3.3F, 3.3F, 3.3F); }
        @Override public ResourceLocation getTextureLocation(PyrotitanEntity entity) { return SKINS[entity.flame()]; }
        @Override public void render(PyrotitanEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            super.render(entity, yaw, partial, pose, buffers, light);
            if (entity.cast() == PyrotitanEntity.SUPERNOVA || entity.exposed()) core(entity, partial, pose, buffers);
        }
        /** The Supernova swelling in his chest (white-hot, faster and brighter as it counts down), or his open core. */
        private static void core(PyrotitanEntity entity, float partial, PoseStack pose, MultiBufferSource buffers) {
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            Vec3 center = ElectroniteEffects.transform(matrix, new Vec3(0, 54 * 3.3 / 16, -1));
            float age = entity.tickCount + partial;
            int rgb = GLOW[entity.flame()], r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            if (entity.exposed()) {
                float beat = 0.8F + 0.2F * Mth.sin(age * 0.6F);
                ElectroniteEffects.sphere(vertices, center, matrix, 1.4 * beat, 255, 120, 40, 160);
                ElectroniteEffects.sphere(vertices, center, matrix, 0.8 * beat, 255, 230, 160, 220);
                return;
            }
            float build = Mth.clamp((entity.castTicks() + partial) / PyrotitanEntity.SUPERNOVA_BLAST, 0, 1), flicker = 1 + 0.08F * Mth.sin(age * (1 + 3 * build));
            ElectroniteEffects.sphere(vertices, center, matrix, (2 + 5 * build) * flicker, r, g, b, (int) (40 + 60 * build));
            ElectroniteEffects.sphere(vertices, center, matrix, (1 + 3 * build) * flicker, 255, 255, 230, (int) (90 + 120 * build));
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
                    ElectroniteEffects.sphere(glow, center, matrix, 3.0, r, g, b, 45);
                    pose.mulPose(Axis.XP.rotationDegrees(age * 6)); pose.mulPose(Axis.ZP.rotationDegrees(age * 4));
                    // A rough ball of blocks: every cell of a 5x5x5 grid within the sphere, the outer ones a little smaller.
                    for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++) for (int z = -2; z <= 2; z++) {
                        int d = x * x + y * y + z * z;
                        if (d > 6 || d == 0) continue;
                        pose.pushPose();
                        float size = d > 4 ? 0.7F : 0.85F;
                        pose.translate(x * 0.78F - size / 2, y * 0.78F - size / 2, z * 0.78F - size / 2); pose.scale(size, size, size);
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
