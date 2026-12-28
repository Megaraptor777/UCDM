package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.Hatchling;
import net.megonha.ucdm.entity.SauronyxEntity;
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
 * The Sauronyx, green, and the Rusted, brown and orange, with the animations of their own model (Recursos/sauronyx): what its legs do, or
 * all of it as it roars, spits, rams or sweeps its tail, and over it its bite, its claws and its flinch. Its neon always glows a little;
 * as it roars its spines light up from its neck to its tail, and before it spits its throat swells and glows. As it dies it all goes out.
 */
public class SauronyxRenderer extends MobRenderer<SauronyxEntity, BbEntityModel<SauronyxEntity>> {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private record Skin(ResourceLocation texture, RenderType glow, RenderType throat, RenderType[] spines) {
        private static RenderType eyes(String name) { return RenderType.eyes(id("textures/entity/" + name + ".png")); }
        static Skin of(String name) {
            RenderType[] spines = new RenderType[5]; for (int i = 0; i < 5; i++) spines[i] = eyes(name + "_luz" + (i + 1));
            return new Skin(id("textures/entity/" + name + ".png"), eyes(name + "_glow"), eyes(name + "_papo"), spines);
        }
    }
    private static final Skin GREEN = Skin.of("sauronyx"), RUSTED = Skin.of("rusted");
    /** The model is drawn in units of 0.1495 blocks (ESCALA in modelo.py). */
    private static final float SCALE = 16 * 0.1495F;
    /** How much its neon always glows. */
    private static final float WEAK = 0.3F;
    private static final String[] NECK = {"pescoco1", "pescoco2", "cabeca"};
    /** How much of a glance each bone of the neck does, from the chest to the head. */
    private static final float[] SHARE = {0.25F, 0.3F, 0.45F};

    public SauronyxRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/sauronyx.json"), SauronyxRenderer::animate), 2.2F);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, SauronyxEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (beast.isInvisible()) return;
                Skin skin = skin(beast);
                float alive = beast.isDeadOrDying() ? dying(beast.deathTime + partial) : 1;
                shine(pose, buffers, skin.glow, alive * (WEAK + 0.04F * Mth.sin(age * 0.09F)));
                shine(pose, buffers, skin.throat, alive * throat(beast, age));
                for (int i = 0; i < 5; i++) shine(pose, buffers, skin.spines[i], alive * spines(beast, age, i));
            }
            private void shine(PoseStack pose, MultiBufferSource buffers, RenderType type, float level) {
                if (level <= 0.02F) return;
                int v = (int) (255 * Math.min(1, level));
                getParentModel().renderToBuffer(pose, buffers.getBuffer(type), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | v << 16 | v << 8 | v);
            }
        });
    }
    private static Skin skin(SauronyxEntity beast) { return beast.rusted() ? RUSTED : GREEN; }
    /** One last flicker, and its neon goes out. */
    private static float dying(float t) { return t < 6 ? 1 : (1 - Mth.clamp((t - 10) / 36, 0, 1)) * (0.65F + 0.35F * Mth.sin(t * 1.4F)); }
    private static float since(SauronyxEntity beast, float age) { return age - beast.bodyStarted(); }
    private static boolean doing(SauronyxEntity beast, int action) { return !beast.isDeadOrDying() && beast.body() == action; }
    /** How full its throat is: it swells as it gets ready to spit, and is empty at once. */
    private static float throatful(SauronyxEntity beast, float age) {
        if (!doing(beast, SauronyxEntity.SPIT)) return 0;
        float t = since(beast, age); return t < 0 ? 0 : smooth(Mth.clamp(t / 15, 0, 1)) * (1 - smooth(Mth.clamp((t - SauronyxEntity.SPIT_HIT) / 5, 0, 1)));
    }
    private static float throat(SauronyxEntity beast, float age) { return throatful(beast, age) * (0.9F + 0.1F * Mth.sin(age * 1.6F)) + 0.6F * spines(beast, age, 0); }
    /** How lit a stretch of its back is, from its neck (0) to the tip of its tail (4). */
    private static float spines(SauronyxEntity beast, float age, int stretch) {
        if (doing(beast, SauronyxEntity.SPIT)) return 0.55F * throatful(beast, age);
        if (!doing(beast, SauronyxEntity.ROAR)) return 0;
        float t = since(beast, age), end = SauronyxEntity.ROAR_TICKS - 12 + stretch * 1.5F;
        return Mth.clamp((t - 10 - stretch * 3.6F) / 4, 0, 1) * (1 - Mth.clamp((t - end) / 8, 0, 1)) * (0.88F + 0.12F * Mth.sin(age * 1.2F - stretch));
    }

    static void animate(SauronyxEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        float young = Mth.clamp((1 - beast.getScale()) / (1 - (float) Hatchling.SIZE), 0, 1);
        if (young > 0) {   // big-headed, with small spines yet
            float head = 1 + 0.4F * young, spine = 1 - 0.45F * young;
            pose.scale(model.bone("cabeca"), head, head, head);
            for (int i = 1; i <= 9; i++) { pose.scale(model.bone("espinho_dorso" + i), 1, spine, 1); if (i <= 5) pose.scale(model.bone("espinho_nuca" + i), 1, spine, 1); }
        }
        if (beast.blinks()) pose.scale(model.bone("palpebra"), 1.09F, 1, 1);
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        float full = throatful(beast, age);
        if (full > 0) pose.scale(model.bone("papo"), 1 + 0.35F * full, 1 + 0.55F * full, 1 + 0.25F * full);
        // what its legs do, or all of it
        float all = smooth(beast.whole(partial)), air = (1 - all) * smooth(beast.air(partial)), ground = 1 - all - air;
        float pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = Mth.positiveModulo(beast.stride(partial), 1);
        model.apply(pose, "idle", age / 20 % model.length("idle"), ground * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), ground * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), ground * pace * gait);
        model.apply(pose, "fall", age / 20 % model.length("fall"), air);
        float landed = (age - beast.landed) / 20;
        if (landed >= 0 && landed < model.length("land")) model.apply(pose, "land", landed, ground * (1 - 0.6F * pace));
        if (all > 0) {
            String clip = SauronyxEntity.clip(beast.body()); float t = since(beast, age) / 20;
            if (clip != null) model.apply(pose, clip, beast.body() == SauronyxEntity.RAM ? t % model.length(clip) : Mth.clamp(t, 0, model.length(clip)), all);
        }
        // and, over it, its head and its arms
        int doing = beast.shown(); float t = (age - beast.actionStarted) / 20, busy = all, length = SauronyxEntity.length(doing) / 20F;
        if (!SauronyxEntity.whole(doing) && doing != SauronyxEntity.NONE && t < length) {
            busy = Mth.clamp(Math.min(t * 6, (length - t) * 5), busy, 1);
            if (doing == SauronyxEntity.BITE) {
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

    @Override protected void scale(SauronyxEntity beast, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(SauronyxEntity beast) { return 0; }
    @Override public ResourceLocation getTextureLocation(SauronyxEntity beast) { return skin(beast).texture; }
    /** Its head, its tail and its spines reach far past its body. */
    @Override public boolean shouldRender(SauronyxEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBoxForCulling()) || super.shouldRender(beast, frustum, x, y, z); }
}
