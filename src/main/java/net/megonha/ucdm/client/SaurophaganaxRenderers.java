package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.SaurophaganaxEntity;
import net.megonha.ucdm.entity.SaurophaganaxFireballEntity;
import net.megonha.ucdm.entity.ScorchingSunEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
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
import org.joml.Vector3f;

/**
 * Royal Saurophaganax (four times the model's size) with its smouldering crest and green eyes and the blue wind it gathers
 * for Mayfly, its fireballs and magma balls, and the colossal sun of Scorching Fire.
 */
public final class SaurophaganaxRenderers {
    private SaurophaganaxRenderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static final ResourceLocation SKIN = texture("saurophaganax"), GLOW = texture("saurophaganax_glow"), FIREBALL = texture("saurophaganax_fireball"),
            MAGMA = texture("saurophaganax_magma_ball"), MAGMA_GLOW = texture("saurophaganax_magma_ball_glow");

    public static class Boss extends MobRenderer<SaurophaganaxEntity, SaurophaganaxModel> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new SaurophaganaxModel(context.bakeLayer(SaurophaganaxModel.LAYER_LOCATION)), 3.6F);
            addLayer(new RenderLayer<>(this) {
                /** The crest smoulders and breathes; it flares while it breathes fire or swells the sun. */
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, SaurophaganaxEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    float flare = entity.cast() == SaurophaganaxEntity.FLAME || entity.cast() == SaurophaganaxEntity.SCORCHING ? 0.35F : 0;
                    int level = (int) (255 * Mth.clamp(0.6F + 0.2F * Mth.sin(age * 0.1F) + flare, 0, 1));
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(GLOW)), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | level << 16 | level << 8 | level);
                }
            });
            addLayer(new RenderLayer<>(this) {   // records where the jaws are this frame, so the fire leaves exactly from them
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, SaurophaganaxEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    pose.pushPose(); getParentModel().translateToMouth(pose);
                    Vector3f point = new Vector3f(); pose.last().pose().transformPosition(point);
                    ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.SAURO_MOUTH, new Vec3(point.x, point.y, point.z));
                    pose.popPose();
                }
            });
        }
        @Override protected void scale(SaurophaganaxEntity entity, PoseStack pose, float partial) { pose.scale(4, 4, 4); }
        @Override public ResourceLocation getTextureLocation(SaurophaganaxEntity entity) { return SKIN; }
        @Override public void render(SaurophaganaxEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            if (!entity.isVanished()) super.render(entity, yaw, partial, pose, buffers, light);
            if (entity.gatheringWind()) wind(entity, partial, pose, buffers);
        }
        /** Mayfly's run-up: rings of blue wind whirling around it, tighter, faster and brighter as it speeds up. */
        private static void wind(SaurophaganaxEntity entity, float partial, PoseStack pose, MultiBufferSource buffers) {
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            float t = Mth.clamp((entity.castTicks() + partial) / SaurophaganaxEntity.MAYFLY_VANISH, 0, 1), age = entity.tickCount + partial;
            double height = entity.getBbHeight();
            for (int ring = 0; ring < 4; ring++) {
                double radius = entity.getBbWidth() * (1.05 - 0.45 * t) * (0.8 + 0.12 * ring), y = height * (0.15 + 0.22 * ring), spin = age * (0.35 + 0.5 * t) + ring * 1.7;
                Vec3 previous = null;
                for (int i = 0; i <= 18; i++) {   // an open spiral arc, not a closed hoop, so it reads as a gust
                    double a = spin + i * 0.26, rise = Math.sin(a * 2 + ring) * 0.25;
                    Vec3 point = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(a) * radius, y + rise, Math.sin(a) * radius));
                    if (previous != null) ElectroniteEffects.tube(vertices, previous, point, 0.09 + 0.09 * t, 120, 205, 255, (int) ((70 + 150 * t) * Math.sin(Math.PI * i / 18)));
                    previous = point;
                }
            }
        }
        @Override public boolean shouldRender(SaurophaganaxEntity entity, Frustum frustum, double x, double y, double z) { return entity.gatheringWind() || super.shouldRender(entity, frustum, x, y, z); }
    }

    /** The fireball (8 px) and the magma ball (10 px), each one box centred on its pivot. */
    public static class BallModel extends Model {
        public static final ModelLayerLocation FIREBALL_LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "saurophaganax_fireball"), "main"),
                MAGMA_LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "saurophaganax_magma_ball"), "main");
        private final ModelPart root;
        public BallModel(ModelPart root) { super(RenderType::entityCutoutNoCull); this.root = root; }
        public static LayerDefinition fireball() { return ball(8, 32, 16); }
        public static LayerDefinition magma() { return ball(10, 64, 32); }
        private static LayerDefinition ball(int size, int width, int height) {
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("ball", CubeListBuilder.create().texOffs(0, 0).addBox(-size / 2F, -size / 2F, -size / 2F, size, size, size), PartPose.ZERO);
            return LayerDefinition.create(mesh, width, height);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    public static class Fireball extends EntityRenderer<SaurophaganaxFireballEntity> {
        private final BallModel fireball, magma;
        public Fireball(EntityRendererProvider.Context context) {
            super(context);
            fireball = new BallModel(context.bakeLayer(BallModel.FIREBALL_LAYER)); magma = new BallModel(context.bakeLayer(BallModel.MAGMA_LAYER));
        }
        @Override public void render(SaurophaganaxFireballEntity ball, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = ball.tickCount + partial;
            boolean lava = ball.isMagma();
            float scale = lava ? 2.2F : 1.5F;
            pose.pushPose();
            pose.translate(0, ball.getBbHeight() / 2, 0);
            // A halo of heat around the ball: soft orange shells, flickering.
            Matrix4f matrix = pose.last().pose();
            VertexConsumer glow = buffers.getBuffer(SlashRenderType.BLADE);
            Vec3 center = ElectroniteEffects.transform(matrix, Vec3.ZERO);
            float flicker = 0.9F + 0.1F * Mth.sin(age * 1.7F);
            double size = (lava ? 10 : 8) / 16.0 * scale;
            ElectroniteEffects.sphere(glow, center, matrix, size * 0.95 * flicker, 255, lava ? 90 : 150, 30, 70);
            ElectroniteEffects.sphere(glow, center, matrix, size * 0.7, 255, lava ? 140 : 220, 90, 60);
            pose.mulPose(Axis.XP.rotationDegrees(age * 13)); pose.mulPose(Axis.ZP.rotationDegrees(age * 7));
            pose.scale(scale, scale, scale);
            BallModel model = lava ? magma : fireball;
            model.renderToBuffer(pose, buffers.getBuffer(model.renderType(lava ? MAGMA : FIREBALL)), 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            if (lava) model.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(MAGMA_GLOW)), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            pose.popPose();
            super.render(ball, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(SaurophaganaxFireballEntity entity) { return entity.isMagma() ? MAGMA : FIREBALL; }
    }

    /**
     * The sun of Scorching Fire: a white-hot core inside layered yellow and orange shells that boil and pulse, a red
     * corona and flares wheeling around it. It dims and reddens as it burns out.
     */
    public static class Sun extends EntityRenderer<ScorchingSunEntity> {
        public Sun(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(ScorchingSunEntity sun, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = sun.tickCount + partial, spent = sun.spent();
            double radius = sun.radius();
            if (radius <= 0.05) return;
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            Vec3 center = ElectroniteEffects.transform(matrix, Vec3.ZERO);
            float boil = 1 + 0.03F * Mth.sin(age * 0.9F) + 0.02F * Mth.sin(age * 2.3F);
            int cool = (int) (120 * spent);   // it fades from white-gold toward a dull red
            if (sun.color() != -1) { tinted(sun, vertices, matrix, center, radius, age, spent, boil); super.render(sun, yaw, partial, pose, buffers, light); return; }
            ElectroniteEffects.sphere(vertices, center, matrix, radius * 1.35 * boil, 255, 60, 20, (int) (35 * (1 - spent * 0.5F)));
            ElectroniteEffects.sphere(vertices, center, matrix, radius * 1.12, 255, 110 - cool / 2, 30, 70);
            ElectroniteEffects.sphere(vertices, center, matrix, radius * boil, 255, 170 - cool, 50, 150);
            ElectroniteEffects.sphere(vertices, center, matrix, radius * 0.85, 255, 220 - cool, 110 - cool / 2, 190);
            ElectroniteEffects.sphere(vertices, center, matrix, radius * 0.6, 255, 250 - cool, 220 - cool, 230);
            // Flares: loops of fire arching off the surface and wheeling around it.
            for (int flare = 0; flare < 6; flare++) {
                double base = age * 0.05 * (flare % 2 == 0 ? 1 : -1) + flare * Math.PI / 3, tilt = flare * 0.9;
                Vec3 previous = null;
                for (int i = 0; i <= 10; i++) {
                    double a = base + i * 0.08, lift = 1 + 0.25 * Math.sin(Math.PI * i / 10) * (0.7 + 0.3 * Math.sin(age * 0.2 + flare));
                    Vec3 local = new Vec3(Math.cos(a) * Math.cos(tilt), Math.sin(tilt) * Math.cos(a * 1.3), Math.sin(a) * Math.cos(tilt)).normalize().scale(radius * lift);
                    Vec3 point = ElectroniteEffects.transform(matrix, local);
                    if (previous != null) ElectroniteEffects.tube(vertices, previous, point, radius * 0.06, 255, 140 - cool / 2, 40, 180);
                    previous = point;
                }
            }
            super.render(sun, yaw, partial, pose, buffers, light);
        }
        /** Pyrotitan's Pyrodama: the same sun in the colour of his fire, its core still white-hot, darkening as it burns out. */
        private static void tinted(ScorchingSunEntity sun, VertexConsumer vertices, Matrix4f matrix, Vec3 center, double radius, float age, float spent, float boil) {
            int rgb = sun.color(), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            float dim = 1 - 0.5F * spent;
            ElectroniteEffects.sphere(vertices, center, matrix, radius * 1.35 * boil, (int) (r * 0.7F), (int) (g * 0.5F), (int) (b * 0.6F), (int) (35 * dim));
            ElectroniteEffects.sphere(vertices, center, matrix, radius * 1.12, r, g, b, (int) (70 * dim));
            ElectroniteEffects.sphere(vertices, center, matrix, radius * boil, Math.min(255, r + 40), Math.min(255, g + 40), Math.min(255, b + 40), (int) (150 * dim));
            ElectroniteEffects.sphere(vertices, center, matrix, radius * 0.8, Math.min(255, r + 110), Math.min(255, g + 110), Math.min(255, b + 110), (int) (190 * dim));
            ElectroniteEffects.sphere(vertices, center, matrix, radius * 0.55, 255, 250, 235, (int) (230 * dim));
            for (int flare = 0; flare < 8; flare++) {   // loops of fire arching off the surface and wheeling around it
                double base = age * 0.04 * (flare % 2 == 0 ? 1 : -1) + flare * Math.PI / 4, tilt = flare * 0.8;
                Vec3 previous = null;
                for (int i = 0; i <= 10; i++) {
                    double a = base + i * 0.08, lift = 1 + 0.25 * Math.sin(Math.PI * i / 10) * (0.7 + 0.3 * Math.sin(age * 0.2 + flare));
                    Vec3 local = new Vec3(Math.cos(a) * Math.cos(tilt), Math.sin(tilt) * Math.cos(a * 1.3), Math.sin(a) * Math.cos(tilt)).normalize().scale(radius * lift);
                    Vec3 point = ElectroniteEffects.transform(matrix, local);
                    if (previous != null) ElectroniteEffects.tube(vertices, previous, point, radius * 0.06, Math.min(255, r + 60), Math.min(255, g + 60), Math.min(255, b + 60), 180);
                    previous = point;
                }
            }
        }
        @Override public ResourceLocation getTextureLocation(ScorchingSunEntity entity) { return FIREBALL; }
        @Override public boolean shouldRender(ScorchingSunEntity entity, Frustum frustum, double x, double y, double z) { return true; }
        @Override protected int getBlockLightLevel(ScorchingSunEntity entity, net.minecraft.core.BlockPos pos) { return 15; }
    }
}
