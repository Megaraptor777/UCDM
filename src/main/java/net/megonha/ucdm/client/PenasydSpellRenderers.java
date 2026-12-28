package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.FoolsGoldEntity;
import net.megonha.ucdm.entity.GoldRainEntity;
import net.megonha.ucdm.entity.PenasydSpellEntity;
import net.megonha.ucdm.entity.SandFunnelEntity;
import net.megonha.ucdm.entity.SandMoundEntity;
import net.megonha.ucdm.entity.StormEyeEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** What Penasyd's skills look like: the swelling sand and the sinking one, false gold, the spears of the rain and the storm around its eye. */
public final class PenasydSpellRenderers {
    private PenasydSpellRenderers() { }
    /** Minecraft's own sand, so that it matches the ground it comes out of. */
    static final ResourceLocation SAND = ResourceLocation.withDefaultNamespace("textures/block/sand.png"), SPEAR = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/gold_spear.png");
    private static final ResourceLocation COINS = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/penasyd_spells.png");
    static float ease(float k) { k = Mth.clamp(k, 0, 1); return k * k * (3 - 2 * k); }
    private abstract static class Spell<T extends PenasydSpellEntity> extends EntityRenderer<T> {
        Spell(EntityRendererProvider.Context context) { super(context); }
        @Override public ResourceLocation getTextureLocation(T entity) { return SAND; }
    }
    /** A height, a shade and how much of it is seen, at each place of a round patch of sand. */
    private interface Relief { float[] at(double angle, double out); }
    /** A round patch of sand over the ground, its texture turned by `spin`. */
    private static void patch(PoseStack.Pose pose, VertexConsumer sand, PenasydSpellEntity spell, double radius, int rings, double spin, int light, Relief relief) {
        int segments = 28; double[][] before = null;
        for (int ring = 0; ring <= rings; ring++) {
            double out = ring / (double) rings; double[][] now = new double[segments + 1][];
            for (int i = 0; i <= segments; i++) {
                double a = i % segments * Math.PI * 2 / segments, x = Math.cos(a) * out * radius, z = Math.sin(a) * out * radius; float[] r = relief.at(a, out);
                double ca = Math.cos(a + spin) * out * radius, sa = Math.sin(a + spin) * out * radius;
                now[i] = new double[]{x, spell.ground(spell.getX() + x, spell.getZ() + z) + r[0], z, ca / 2, sa / 2, r[1], r[2]};
            }
            if (before != null) for (int i = 0; i < segments; i++) for (double[] v : new double[][]{before[i], before[i + 1], now[i + 1], now[i]}) {
                int shade = (int) (255 * Mth.clamp(v[5], 0, 1));
                sand.addVertex(pose, (float) v[0], (float) v[1], (float) v[2]).setColor(shade, shade, shade, (int) (255 * Mth.clamp(v[6], 0, 1))).setUv((float) v[3], (float) v[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            }
            before = now;
        }
    }

    /** The sand rising in a heap, shaking more and more, and falling back around the hole he left. */
    public static class Mound extends Spell<SandMoundEntity> {
        public Mound(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(SandMoundEntity mound, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = mound.tickCount + partial, up = ease(age / SandMoundEntity.SWELL), out = ease((age - SandMoundEntity.SWELL) / SandMoundEntity.FALL);
            double tall = 1.5 * up * (1 - out);
            patch(pose.last(), buffers.getBuffer(RenderType.entityTranslucent(SAND)), mound, SandMoundEntity.RADIUS * (0.55 + 0.45 * up), 7, 0, light, (a, r) -> {
                double shake = 0.07 * up * Math.sin(a * 5 + age * 1.9) * r * (1 - r) * 4, crack = Math.pow(Math.max(0, Math.sin(a * 4 + 0.8)), 6) * r;
                return new float[]{(float) (tall * Math.pow(Math.cos(r * Math.PI / 2), 1.3) + shake + 0.03), (float) (1 - 0.42 * crack * up - 0.1 * r), (float) ((r > 0.97 ? 0 : 1) * (1 - out) * Math.min(1, age / 4))};
            });
        }
    }

    /** Sand turning around a darker and darker middle, in arms that run down into it. */
    public static class Funnel extends Spell<SandFunnelEntity> {
        public Funnel(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(SandFunnelEntity funnel, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = funnel.tickCount + partial, open = ease(age / SandFunnelEntity.WARNING), shut = funnel.fading(partial, SandFunnelEntity.CLOSE), show = open * (1 - shut); if (show <= 0.02F) return;
            boolean pulls = funnel.pulling(); double spin = age * (pulls ? 0.13 : 0.05), deep = pulls ? 1 : 0.55;
            patch(pose.last(), buffers.getBuffer(RenderType.entityTranslucent(SAND)), funnel, SandFunnelEntity.RADIUS, 12, spin, light, (a, r) -> {
                double arm = 0.5 + 0.5 * Math.sin(a * 3 + spin * 3 + 7 * Math.sqrt(r)), dark = Math.pow(1 - r, 1.7) * deep;
                return new float[]{(float) (0.035 + 0.11 * arm * r * show), (float) ((0.98 - 0.34 * (1 - arm) * (0.35 + 0.65 * r)) * (1 - 0.93 * dark)), (float) (show * (r > 0.98 ? 0 : r > 0.88 ? 0.6 : 1))};
            });
        }
    }

    /** A heap of coins, some of them always catching the light. */
    public static class Fool extends Spell<FoolsGoldEntity> {
        private final ModelPart heap;
        public Fool(EntityRendererProvider.Context context) {
            super(context); MeshDefinition mesh = new MeshDefinition(); var root = mesh.getRoot().addOrReplaceChild("heap", CubeListBuilder.create(), PartPose.ZERO);
            float[][] coins = {{0, 0, 0}, {3.2F, 0.6F, 40}, {-3, 1, 75}, {0.8F, 3.2F, 20}, {-1.2F, -3.3F, 60}, {3.4F, -2.6F, 10}, {-4, -2.4F, 33}, {-3.4F, 4, 52}, {1.2F, 1, 25}, {-1.5F, -0.8F, 66}, {0.4F, -1.6F, 5}, {0, 0.3F, 48}};
            for (int i = 0; i < coins.length; i++) {
                float y = i < 8 ? -0.5F - i * 0.02F : i < 11 ? -1.5F - i * 0.02F : -2.5F;
                root.addOrReplaceChild("coin" + i, CubeListBuilder.create().texOffs(0, i % 3 * 6).addBox(-2, -0.5F, -2, 4, 1, 4).texOffs(16, i % 3 * 6).addBox(-1.5F, -0.7F, -1.5F, 3, 1, 3),
                        PartPose.offsetAndRotation(coins[i][0], y, coins[i][1], (i % 3 - 1) * 0.12F, coins[i][2] * Mth.DEG_TO_RAD, (i % 2 * 2 - 1) * 0.1F));
            }
            for (int i = 0; i < 3; i++) root.addOrReplaceChild("edge" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-2, -0.5F, -2, 4, 1, 4), PartPose.offsetAndRotation(new float[]{4.6F, -5, 1}[i], -1.4F, new float[]{1.5F, 1, 5.2F}[i], i == 2 ? 1.2F : 0, i * 0.7F, i == 0 ? -1.15F : i == 1 ? 1.1F : 0));
            heap = LayerDefinition.create(mesh, 32, 32).bakeRoot().getChild("heap");
        }
        @Override public void render(FoolsGoldEntity fool, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = fool.tickCount + partial, size = 1.5F * ease(age / 5) * (1 - fool.fading(partial, 10)), ready = ease((age - FoolsGoldEntity.FLIGHT) / (FoolsGoldEntity.ARMED - FoolsGoldEntity.FLIGHT));
            pose.pushPose(); pose.mulPose(Axis.YP.rotationDegrees(fool.spin() + (age < FoolsGoldEntity.FLIGHT ? age * 34 : FoolsGoldEntity.FLIGHT * 34))); pose.scale(size, -size, -size);
            heap.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(COINS)), light, OverlayTexture.NO_OVERLAY); pose.popPose();
            // its false gleam: a star that wanders over it, quicker than true gold's
            float turn = (age + fool.getId() * 7) % 22 / 22; if (ready <= 0 || turn > 0.5F) return;
            double shine = Math.sin(turn * 2 * Math.PI) * 0.26 * ready; Matrix4f matrix = pose.last().pose(); VertexConsumer pen = buffers.getBuffer(SlashRenderType.BLADE);
            int spot = (int) ((age + fool.getId() * 7) / 22); double a = spot * 2.4; Vec3 at = new Vec3(Math.cos(a) * 0.24, 0.3, Math.sin(a) * 0.24);
            for (Vec3 way : new Vec3[]{new Vec3(0, 1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1)}) ElectroniteEffects.tube(pen, ElectroniteEffects.transform(matrix, at.subtract(way.scale(shine))), ElectroniteEffects.transform(matrix, at.add(way.scale(shine))), 0.014, 255, 236, 150, 230);
        }
        @Override public ResourceLocation getTextureLocation(FoolsGoldEntity entity) { return COINS; }
    }

    /** One circle of the rain: it fills with light until its spear lands in it. */
    public static class Rain extends Spell<GoldRainEntity> {
        private final GoldSpearModel spear;
        public Rain(EntityRendererProvider.Context context) { super(context); spear = new GoldSpearModel(context.bakeLayer(GoldSpearModel.LAYER_LOCATION)); }
        @Override public void render(GoldRainEntity rain, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = rain.tickCount + partial, left = rain.falls() - age, gone = rain.fading(partial, 8), fill = Mth.clamp(age / rain.falls(), 0, 1), after = Mth.clamp(-left / 6, 0, 1);
            Matrix4f matrix = pose.last().pose(); VertexConsumer pen = buffers.getBuffer(SlashRenderType.BLADE); float show = Math.min(1, age / 4) * (1 - after);
            if (show > 0) {
                ring(pen, matrix, rain, GoldRainEntity.RADIUS - 0.09, GoldRainEntity.RADIUS, 255, 206, 70, (int) (220 * show)); ring(pen, matrix, rain, 0, GoldRainEntity.RADIUS * fill, 255, 190, 40, (int) (70 * show));
                for (int i = 0; i < 4; i++) {   // four marks closing in on the middle
                    double a = i * Math.PI / 2 + rain.getId(), r = GoldRainEntity.RADIUS * (1.15 - 0.75 * fill); Vec3 way = new Vec3(Math.cos(a), 0, Math.sin(a)); double y = rain.ground(rain.getX() + way.x * r, rain.getZ() + way.z * r) + 0.05;
                    ElectroniteEffects.tube(pen, ElectroniteEffects.transform(matrix, way.scale(r).add(0, y, 0)), ElectroniteEffects.transform(matrix, way.scale(r - 0.3).add(0, y, 0)), 0.03, 255, 236, 160, (int) (230 * show));
                }
            }
            if (left > GoldRainEntity.DROP + 2) return;
            double high = left <= 0 ? 0 : GoldRainEntity.HEIGHT * left / GoldRainEntity.DROP; float size = 1.7F * (1 - gone);
            if (left > 0) { ElectroniteEffects.tube(pen, ElectroniteEffects.transform(matrix, new Vec3(0, high + 3, 0)), ElectroniteEffects.transform(matrix, new Vec3(0, high + 8, 0)), 0.05, 255, 225, 120, 130); }
            pose.pushPose(); pose.translate(0, high + 2.7 * size + (left < 0 ? 0.05 * Math.sin(age * 2.6) * Math.exp(left * 0.4) : 0) - 0.55, 0); pose.mulPose(Axis.YP.rotationDegrees(rain.getId() * 53)); pose.mulPose(Axis.ZP.rotationDegrees(left < 0 ? 4 : 0));
            pose.scale(size, size, size); pose.translate(0, -1.501, 0);
            spear.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SPEAR)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF); pose.popPose();
        }
        private static void ring(VertexConsumer pen, Matrix4f matrix, GoldRainEntity rain, double in, double out, int r, int g, int b, int alpha) {
            Vec3[] before = null;
            for (int i = 0; i <= 28; i++) {
                double a = i % 28 * Math.PI / 14, cos = Math.cos(a), sin = Math.sin(a), y = rain.ground(rain.getX() + cos * out, rain.getZ() + sin * out) + 0.04;
                Vec3[] now = {ElectroniteEffects.transform(matrix, new Vec3(cos * in, y, sin * in)), ElectroniteEffects.transform(matrix, new Vec3(cos * out, y, sin * out))};
                if (before != null) for (Vec3 at : new Vec3[]{before[0], before[1], now[1], now[0]}) pen.addVertex((float) at.x, (float) at.y, (float) at.z).setColor(r, g, b, alpha);
                before = now;
            }
        }
    }

    /** The wall of the storm around its eye: three curtains of flying sand turning at different speeds, and streaks in them. */
    public static class Storm extends Spell<StormEyeEntity> {
        private static final double HIGH = 13;
        public Storm(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(StormEyeEntity storm, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = storm.tickCount + partial, show = ease(age / 14) * (1 - storm.fading(partial, StormEyeEntity.SETTLE)); if (show <= 0.01F) return;
            double wall = storm.wall(partial); Matrix4f matrix = pose.last().pose(); VertexConsumer pen = buffers.getBuffer(SlashRenderType.BLADE);
            for (int layer = 2; layer >= 0; layer--) curtain(pen, matrix, storm, wall + 0.12 + layer * 0.8, age * (0.11 - layer * 0.025) + layer * 2, layer, show);
            for (int i = 0; i < 46; i++) {
                double u = (i * 0.618) % 1, a = i * 2.4 - age * (0.13 + 0.05 * u), r = wall + 0.1 + 1.2 * ((i * 0.37) % 1), y = 0.3 + HIGH * 0.8 * u * u, x = Math.cos(a) * r, z = Math.sin(a) * r, floor = i % 4 == 0 ? storm.ground(storm.getX() + x, storm.getZ() + z) : 0; Vec3 previous = null;
                for (int k = 0; k <= 5; k++) {
                    double b = a + k * 0.075; Vec3 at = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(b) * r, floor + y + k * 0.03, Math.sin(b) * r));
                    if (previous != null) ElectroniteEffects.tube(pen, previous, at, 0.028, i % 5 == 0 ? 255 : 244, i % 5 == 0 ? 214 : 226, i % 5 == 0 ? 90 : 170, (int) (190 * show * (1 - k / 6.0)));
                    previous = at;
                }
            }
        }
        private static void curtain(VertexConsumer pen, Matrix4f matrix, StormEyeEntity storm, double radius, double spin, int layer, float show) {
            int segments = 48; double[] heights = {-1, 0.6, 3, 7, HIGH}; int[] alpha = {190, 165, 120, 70, 0}; Vec3[] before = null; int[] gust = null;
            for (int i = 0; i <= segments; i++) {
                double a = i % segments * Math.PI * 2 / segments, wave = 0.5 + 0.5 * Math.sin(a * 5 + spin * 6) * Math.cos(a * 3 - spin * 2); Vec3[] now = new Vec3[heights.length]; int[] blow = {(int) (28 * wave)};
                for (int k = 0; k < heights.length; k++) { double r = radius + heights[k] * 0.07 + 0.25 * Math.sin(a * 4 + spin * 5 + k); now[k] = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(a) * r, heights[k], Math.sin(a) * r)); }
                if (before != null) for (int k = 0; k + 1 < heights.length; k++) {
                    int[][] corner = {{gust[0], k}, {gust[0], k + 1}, {blow[0], k + 1}, {blow[0], k}}; Vec3[] at = {before[k], before[k + 1], now[k + 1], now[k]};
                    for (int c = 0; c < 4; c++) pen.addVertex((float) at[c].x, (float) at[c].y, (float) at[c].z).setColor(206 + corner[c][0] - layer * 10, 176 + corner[c][0] - layer * 10, 112 + corner[c][0] - layer * 8, (int) (alpha[corner[c][1]] * show * (0.45 + corner[c][0] / 50.0)));
                }
                before = now; gust = blow;
            }
        }
        @Override public boolean shouldRender(StormEyeEntity storm, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) { return true; }
    }
}
