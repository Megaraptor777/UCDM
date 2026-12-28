package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.ArkarnisEntity;
import net.megonha.ucdm.entity.Hatchling;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Arkarnis, with the animations of its own model (Recursos/arkarnis): what its legs do, or all of it as it roars, dashes or sweeps its
 * tail, and over it its bite, its claws and its flinch. As it stalks it fades until only its eyes are lit; the cracks of its neck and its
 * ribs only light up for its dash. As it dies the red goes out.
 */
public class ArkarnisRenderer extends MobRenderer<ArkarnisEntity, BbEntityModel<ArkarnisEntity>> {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static RenderType eyes(String name) { return RenderType.eyes(id("textures/entity/arkarnis_" + name + ".png")); }
    private static final ResourceLocation TEXTURE = id("textures/entity/arkarnis.png");
    private static final RenderType EYES = eyes("olhos"), MOUTH = eyes("boca"), CRACKS = eyes("racha");
    /** The model is drawn in units of 0.0757 blocks (ESCALA in modelo.py). */
    private static final float SCALE = 16 * 0.0757F;
    /** How much of it is left to see as it stalks. */
    private static final float SHADE = 0.32F;
    private static final String[] NECK = {"pescoco1", "pescoco2", "cabeca"};
    /** How much of a glance each bone of the neck does, from the chest to the head. */
    private static final float[] SHARE = {0.25F, 0.3F, 0.45F};

    /** Its body, and how much of it is left to see. */
    private static class Shadow extends BbEntityModel<ArkarnisEntity> {
        private float shown = 1;
        Shadow() { super(id("bbmodel/arkarnis.json"), ArkarnisRenderer::animate); }
    }

    /** Where its body is, and nothing else: drawn first, so that what shows through it is what is behind it, not its own teeth and throat. */
    private static final class Outside extends RenderType {
        private Outside() { super("", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 0, false, false, () -> { }, () -> { }); }
        static final RenderType TYPE = create("ucdm_arkarnis_outside", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false,
                CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER).setTextureState(new TextureStateShard(TEXTURE, false, false))
                        .setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).setWriteMaskState(DEPTH_WRITE).createCompositeState(false));
    }

    public ArkarnisRenderer(EntityRendererProvider.Context context) {
        super(context, new Shadow(), 1.1F);
        addLayer(new RenderLayer<>(this) {   // as it hides
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, ArkarnisEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                Shadow model = (Shadow) getParentModel(); if (beast.isInvisible() || model.shown >= 1) return;
                int overlay = getOverlayCoords(beast, 0), color = (int) (255 * model.shown) << 24 | 0xFFFFFF;
                model.renderToBuffer(pose, buffers.getBuffer(Outside.TYPE), light, overlay, -1);
                model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(TEXTURE)), light, overlay, color);
            }
        });
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, ArkarnisEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (beast.isInvisible()) return;
                float alive = beast.isDeadOrDying() ? dying(beast.deathTime + partial) : 1;
                shine(pose, buffers, EYES, alive);
                shine(pose, buffers, MOUTH, 0.5F * alive * (1 - beast.stealth(partial)));
                shine(pose, buffers, CRACKS, alive * beast.cracks(partial) * (0.88F + 0.12F * Mth.sin(age * 1.7F)));
            }
            private void shine(PoseStack pose, MultiBufferSource buffers, RenderType type, float level) {
                if (level <= 0.02F) return;
                int v = (int) (255 * Math.min(1, level));
                getParentModel().renderToBuffer(pose, buffers.getBuffer(type), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | v << 16 | v << 8 | v);
            }
        });
    }
    /** One last flicker, and the red goes out. */
    private static float dying(float t) { return t < 6 ? 1 : (1 - Mth.clamp((t - 10) / 36, 0, 1)) * (0.65F + 0.35F * Mth.sin(t * 1.4F)); }

    static void animate(ArkarnisEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        float young = Mth.clamp((1 - beast.getScale()) / (1 - (float) Hatchling.SIZE), 0, 1);
        if (young > 0) {   // big-headed, with small spines yet
            float head = 1 + 0.4F * young, spine = 1 - 0.45F * young;
            pose.scale(model.bone("cabeca"), head, head, head);
            for (int i = 1; i <= 7; i++) { pose.scale(model.bone("espinho_dorso" + i), 1, spine, 1); if (i <= 4) pose.scale(model.bone("espinho_nuca" + i), 1, spine, 1); }
        }
        if (beast.blinks()) pose.scale(model.bone("palpebra"), 1.09F, 1, 1);
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        // what its legs do, or all of it
        float all = smooth(beast.whole(partial)), air = (1 - all) * smooth(beast.air(partial)), low = smooth(beast.low(partial)), ground = 1 - all - air, tall = ground * (1 - low);
        float pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = Mth.positiveModulo(beast.stride(partial), 1);
        model.apply(pose, "idle", age / 20 % model.length("idle"), tall * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), tall * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), tall * pace * gait);
        model.apply(pose, "freeze", age / 20 % model.length("freeze"), ground * low * (1 - pace));
        model.apply(pose, "stalk", stride * model.length("stalk"), ground * low * pace);
        model.apply(pose, "fall", age / 20 % model.length("fall"), air);
        float landed = (age - beast.landed) / 20;
        if (landed >= 0 && landed < model.length("land")) model.apply(pose, "land", landed, ground * (1 - 0.6F * pace));
        if (all > 0) {
            String clip = ArkarnisEntity.clip(beast.body()); float t = (age - beast.bodyStarted()) / 20;
            if (clip != null) model.apply(pose, clip, beast.body() == ArkarnisEntity.DASH ? Math.max(t, 0) % model.length(clip) : Mth.clamp(t, 0, model.length(clip)), all);
        }
        // and, over it, its head and its arms
        int doing = beast.shown(); float t = (age - beast.actionStarted) / 20, busy = Math.max(all, 0.7F * low), length = ArkarnisEntity.length(doing) / 20F;
        if (!ArkarnisEntity.whole(doing) && doing != ArkarnisEntity.NONE && t < length) {
            busy = Mth.clamp(Math.min(t * 6, (length - t) * 5), busy, 1);
            if (doing == ArkarnisEntity.BITE) {
                float far = beast.far(partial), high = beast.high(partial);
                model.apply(pose, "bite_near", t, (1 - high) * (1 - far)); model.apply(pose, "bite_far", t, (1 - high) * far); model.apply(pose, "bite_up", t, high);
            } else model.apply(pose, "claws", t, 1);
        }
        float hurt = (age - beast.hurtStarted) / 20;
        if (hurt >= 0 && hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, 1);
        float free = (1 - busy) * Mth.DEG_TO_RAD, yaw = Mth.clamp(headYaw, -60, 60) * free * 0.8F, pitch = Mth.clamp(headPitch, -40, 40) * free * 0.6F;
        for (int i = 0; i < 3; i++) pose.rotate(model.bone(NECK[i]), pitch * SHARE[i], yaw * SHARE[i], 0);
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override public void render(ArkarnisEntity beast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        ((Shadow) model).shown = 1 - (1 - SHADE) * smooth(beast.stealth(partial));
        super.render(beast, yaw, partial, pose, buffers, light);
    }
    /** As it hides its first layer draws it instead. */
    @Override protected RenderType getRenderType(ArkarnisEntity beast, boolean visible, boolean translucent, boolean glowing) { return visible && ((Shadow) model).shown < 1 ? glowing ? RenderType.outline(TEXTURE) : null : super.getRenderType(beast, visible, translucent, glowing); }
    @Override protected void scale(ArkarnisEntity beast, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(ArkarnisEntity beast) { return 0; }
    @Override public ResourceLocation getTextureLocation(ArkarnisEntity beast) { return TEXTURE; }
    /** Its head and its tail reach far past its body. */
    @Override public boolean shouldRender(ArkarnisEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBoxForCulling()) || super.shouldRender(beast, frustum, x, y, z); }
}
