package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.StegasEntity;
import net.megonha.ucdm.entity.StegasSpikeEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * The Stegas, with the animations of its own model (Recursos/stegas): what its legs do, and over it what its head does. Its plates and
 * its spikes grow vivid as it warns and fights; the spikes it threw grow back. Its young are half its size, big-headed, with small plates.
 */
public class StegasRenderer extends MobRenderer<StegasEntity, BbEntityModel<StegasEntity>> {
    /** A unit of its model is 0.15 of a block. */
    private static final float SCALE = 0.15F * 16;
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/stegas.png");
    private static final RenderType VIVID = RenderType.entityTranslucent(id("textures/entity/stegas_vivid.png"));
    private static final String[] NECK = {"pescoco1", "pescoco2", "cabeca"};
    /** How much of a glance each bone of the neck does. */
    private static final float[] SHARE = {0.25F, 0.3F, 0.45F};
    private static final String[] SPIKES = {"espeto1_d", "espeto1_e", "espeto2_d", "espeto2_e"};

    public StegasRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/stegas.json"), StegasRenderer::animate), 2);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, StegasEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                float red = beast.red(partial);
                if (beast.isInvisible() || red < 0.02F) return;
                float beat = red * (0.82F + 0.18F * Mth.sin(age * 0.5F));
                getParentModel().renderToBuffer(pose, buffers.getBuffer(VIVID), light, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color((int) (255 * beat), 255, 255, 255));
            }
        });
    }

    static void animate(StegasEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount, spikes = smooth(beast.spikes(partial));
        if (beast.isBaby()) {
            pose.scale(model.bone("cabeca"), 1.6F, 1.6F, 1.6F); pose.scale(model.bone("pescoco1"), 1.08F, 1.08F, 0.92F);
            for (int i = 1; i < 8; i++) for (String side : new String[]{"_d", "_e"}) pose.scale(model.bone("placa" + i + side), 0.52F, 0.52F, 0.52F);
            pose.scale(model.bone("placa8"), 0.52F, 0.52F, 0.52F);
            spikes *= 0.45F;
        }
        for (String spike : SPIKES) pose.scale(model.bone(spike), spikes, spikes, spikes);
        if (beast.blinks()) pose.scale(model.bone("palpebra"), 1.09F, 1, 1);
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        int doing = beast.shown(); float t = (age - beast.actionStarted) / 20, busy = 0;
        String blow = doing == StegasEntity.THROW ? "throw" : doing == StegasEntity.SWEEP ? "sweep_e" : doing == StegasEntity.SWEEP + 1 ? "sweep_d" : null;
        if (blow != null && t < model.length(blow)) {   // (it begins and ends as it stands: the rest gives way to it)
            busy = smooth(Mth.clamp(Math.min(t * 5, (model.length(blow) - t) * 4), 0, 1)); model.apply(pose, blow, t, 1);
        }
        float warn = smooth(beast.warn(partial)) * (1 - busy), rest = (1 - busy) * (1 - warn);
        model.apply(pose, "warn", age / 20 % model.length("warn"), warn);
        // what its legs do
        float swim = smooth(beast.swim(partial)), air = (1 - swim) * smooth(beast.air(partial)), ground = 1 - swim - air;
        float pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = Mth.positiveModulo(beast.stride(partial), 1);
        model.apply(pose, "idle", age / 20 % model.length("idle"), rest * ground * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), rest * ground * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), rest * ground * pace * gait);
        model.apply(pose, "swim", age / 20 % model.length("swim"), rest * swim);
        model.apply(pose, "fall", age / 20 % model.length("fall"), rest * air);
        // and, over it, its head
        float hurt = (age - beast.hurtStarted) / 20, call = (age - beast.callStarted) / 20, graze = (age - beast.grazeStarted) / 20, grazes = 0;
        if (call >= 0 && call < model.length("call")) model.apply(pose, "call", call, rest);
        if (graze >= 0 && graze < model.length("graze")) { grazes = Mth.clamp(Math.min(graze * 4, (model.length("graze") - graze) * 4), 0, 1); model.apply(pose, "graze", graze, rest * (1 - pace)); }
        if (hurt >= 0 && hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, 1);
        float free = (1 - busy) * (1 - grazes) * Mth.DEG_TO_RAD, yaw = Mth.clamp(headYaw, -75, 75) * free * 0.85F, pitch = Mth.clamp(headPitch, -45, 45) * free * 0.7F;
        for (int i = 0; i < NECK.length; i++) pose.rotate(model.bone(NECK[i]), pitch * SHARE[i], yaw * SHARE[i], 0);
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override protected void scale(StegasEntity beast, PoseStack pose, float partial) { float s = SCALE * beast.getAgeScale(); pose.scale(s, s, s); }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(StegasEntity beast) { return 0; }
    @Override protected float getShadowRadius(StegasEntity beast) { return 2 * beast.getAgeScale(); }
    @Override public ResourceLocation getTextureLocation(StegasEntity beast) { return TEXTURE; }
    @Override public boolean shouldRender(StegasEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBoxForCulling()) || super.shouldRender(beast, frustum, x, y, z); }

    /** One of its spikes in the air or stuck in the ground: as thick and as long as on its tail. */
    public static class Spike extends EntityRenderer<StegasSpikeEntity> {
        private static final ResourceLocation SKIN = id("textures/entity/stegas_spike.png");
        /** From the root to the tip: where each piece starts and ends, and half its thickness, in blocks. */
        private static final float[][] PIECES = {{-0.95F, 0.25F, 0.131F, 0, 8}, {0.1F, 0.95F, 0.075F, 8, 14}};
        public Spike(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(StegasSpikeEntity spike, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose(); pose.translate(0, spike.getBbHeight() / 2, 0);
            pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partial, spike.yRotO, spike.getYRot()) - 90)); pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partial, spike.xRotO, spike.getXRot())));
            VertexConsumer to = buffers.getBuffer(RenderType.entityCutoutNoCull(SKIN)); PoseStack.Pose at = pose.last();
            for (float[] p : PIECES) {
                float a = p[0], b = p[1], r = p[2], u0 = p[3] / 16, u1 = p[4] / 16;
                float[][] c = {{r, r}, {r, -r}, {-r, -r}, {-r, r}};
                for (int i = 0; i < 4; i++) {
                    float[] m = c[i], n = c[(i + 1) % 4]; float v = i / 8F, ny = (m[0] + n[0]) / (2 * r), nz = (m[1] + n[1]) / (2 * r);
                    vertex(to, at, a, m, u0, v, light, 0, ny, nz); vertex(to, at, b, m, u1, v, light, 0, ny, nz); vertex(to, at, b, n, u1, v + 0.125F, light, 0, ny, nz); vertex(to, at, a, n, u0, v + 0.125F, light, 0, ny, nz);
                }
                for (int end = 0; end < 2; end++) for (int i = 0; i < 4; i++) vertex(to, at, end == 0 ? a : b, c[i], end == 0 ? u0 : u1 - 0.0625F * (i % 3 == 0 ? 0 : 1), (i < 2 ? 0 : 1) / 8F, light, end == 0 ? -1 : 1, 0, 0);
            }
            pose.popPose();
            super.render(spike, yaw, partial, pose, buffers, light);
        }
        private static void vertex(VertexConsumer to, PoseStack.Pose at, float x, float[] yz, float u, float v, int light, float nx, float ny, float nz) {
            to.addVertex(at, x, yz[0], yz[1]).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, nx, ny, nz);
        }
        @Override public ResourceLocation getTextureLocation(StegasSpikeEntity spike) { return SKIN; }
    }
}
