package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BananosaurusEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Bananosaurus, with the animations of its own model (Recursos/bananosaurus). The eight bananas of its sail spread for a fight and
 * fold for a rest; while it heals, a green glow runs up them one after another; burnt, brown spots come out on its skin and they wilt.
 */
public class BananosaurusRenderer extends MobRenderer<BananosaurusEntity, BbEntityModel<BananosaurusEntity>> {
    /** Of a model unit, in sixteenths of a block (see modelo.py). */
    private static final float SCALE = 1.744F;
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/bananosaurus.png");
    private static final RenderType RIPE = RenderType.entityTranslucent(id("textures/entity/bananosaurus_ripe.png")), GLOW = RenderType.entityTranslucentEmissive(id("textures/entity/bananosaurus_glow.png"));
    private static final String[] NECK = {"pescoco", "nuca", "cabeca"}, LIDS = {"palpebra_d", "palpebra_e"};

    public BananosaurusRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/bananosaurus.json"), BananosaurusRenderer::animate), 1.9F);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, BananosaurusEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (beast.isInvisible()) return;
                int ripe = (int) (255 * smooth(beast.ripe(partial)));
                if (ripe > 3) getParentModel().renderToBuffer(pose, buffers.getBuffer(RIPE), light, LivingEntityRenderer.getOverlayCoords(beast, 0), ripe << 24 | 0xFFFFFF);
                if (!beast.healing()) return;
                BbModel model = getParentModel().model(); VertexConsumer vertices = buffers.getBuffer(GLOW);
                for (int i = 0; i <= 8; i++) {   // from the first banana by the tail to the horn
                    float wave = Mth.sin(age * 0.16F - i * 0.7F), bright = 0.1F + 0.75F * Math.max(0, wave) * Math.max(0, wave); int color = (int) (255 * bright) << 24 | 0xFFFFFF;
                    int bone = model.bone(i == 8 ? "chifre" : "vela" + (i + 1)); model.render(pose, vertices, getParentModel().pose(), bone, 0xF00000, OverlayTexture.NO_OVERLAY, color);
                }
            }
        });
    }

    static void animate(BananosaurusEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount; boolean dead = beast.isDeadOrDying();
        boolean shut = dead ? beast.deathTime > 26 : beast.asleep() || beast.shown() == BananosaurusEntity.DOZE && beast.actionFor(partial) > 24 || beast.shown() == BananosaurusEntity.YAWN && Math.abs(beast.actionFor(partial) - 28) < 14
                || beast.hurtTime > 4 || (beast.tickCount + beast.getId() * 37) % 110 < 4;
        for (String lid : LIDS) pose.hide(model.bone(lid), !shut);
        if (dead) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        float swim = smooth(beast.swim(partial)), pace = smooth(beast.pace(partial)), gait = beast.gait(partial), stride = beast.stride(partial), mix = smooth(beast.mix(partial));
        // what it does takes over, in a quarter of a second, from what it was doing
        float whole = clip(model, pose, beast.shown(), beast.actionFor(partial), mix) + clip(model, pose, beast.before(), beast.beforeFor(partial), 1 - mix);
        float left = Math.max(0, 1 - whole), land = (1 - swim) * left, wet = swim * left;
        model.apply(pose, "idle", age / 20, land * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), land * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), land * pace * gait);
        model.apply(pose, "float", age / 20, wet * (1 - pace));
        model.apply(pose, "swim", stride * model.length("swim"), wet * pace);
        float ripe = smooth(beast.ripe(partial)), open = smooth(beast.open(partial)) * (1 - ripe), fold = smooth(beast.shut(partial)) * (1 - ripe);
        model.apply(pose, "sail_wilt", age / 20, ripe); model.apply(pose, "sail_open", age / 20, open); model.apply(pose, "sail_shut", age / 20, fold * (1 - open));
        if (beast.hurtTime > 0) model.apply(pose, "flinch", (10 - beast.hurtTime + partial) / 20, 1);
        pose.rotate(model.bone("corpo"), -beast.pitch(partial) * wet * Mth.DEG_TO_RAD, 0, 0);
        float free = beast.asleep() ? 0 : 0.35F + 0.65F * left, yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * free, pitch = Mth.clamp(headPitch, -30, 25) * Mth.DEG_TO_RAD * free * (1 - 0.8F * swim) * left;
        for (String bone : NECK) pose.rotate(model.bone(bone), pitch / NECK.length, yaw / NECK.length, 0);
    }
    /** Shows that much of what it does; how much of its whole body that takes (the high bite and the yawn go on top of the rest). */
    private static float clip(BbModel model, BbModel.Pose pose, int action, float ticks, float weight) {
        if (action == BananosaurusEntity.NONE || weight <= 0) return 0;
        String name = BananosaurusEntity.clip(action); float length = model.length(name), t = ticks / 20;
        boolean loops = action == BananosaurusEntity.REST || action == BananosaurusEntity.SLEEP;
        model.apply(pose, name, loops ? t : Math.min(t, length), weight);
        if (action == BananosaurusEntity.YAWN) model.apply(pose, "rest", t, weight);
        return action == BananosaurusEntity.SNAP ? 0 : weight;
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    /** It falls with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(BananosaurusEntity beast) { return 0; }
    @Override protected void scale(BananosaurusEntity beast, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    /** The head, the sail and the tail reach far past the hitbox. */
    @Override public boolean shouldRender(BananosaurusEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBox().inflate(5, 3, 5)) || super.shouldRender(beast, frustum, x, y, z); }
    @Override public ResourceLocation getTextureLocation(BananosaurusEntity beast) { return TEXTURE; }
}
