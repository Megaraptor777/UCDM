package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.PenasydEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** Penasyd: a four-armed dragon skeleton at 1.1x, with the animations of its own model (Recursos/penasyd) and glowing eyes. */
public class PenasydRenderer extends MobRenderer<PenasydEntity, BbEntityModel<PenasydEntity>> {
    private static final ResourceLocation TEXTURE = texture("penasyd");
    private static final RenderType GLOW = RenderType.eyes(texture("penasyd_glow"));
    private static final ResourceLocation LANCE = texture("gold_spear");
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }

    private final GoldSpearModel lance;
    private final ItemRenderer items;

    public PenasydRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/penasyd.json"), PenasydRenderer::animate), 1.4F);
        lance = new GoldSpearModel(context.bakeLayer(GoldSpearModel.LAYER_LOCATION)); items = context.getItemRenderer();
        addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
    }

    static void animate(PenasydEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - entity.tickCount;
        if (entity.isDeadOrDying()) { model.apply(pose, "morte", BossDeath.progress(entity, partial) * model.length("morte"), 1); return; }
        // a skill fades in over whatever it was doing and, once over, back out; a blow takes the arms and is added to the gait of the rest
        float acting = entity.acting(partial), calm = 1 - acting, gait = calm, mix = entity.mix(partial);
        String act = entity.lastAnimation(), former = entity.formerAnimation();
        if (act != null) gait += act(model, pose, act, entity.lastAnimationTicks(partial), acting * mix);
        if (former != null && mix < 1) gait += act(model, pose, former, entity.formerAnimationTicks(partial), acting * (1 - mix));
        float moving = entity.moving(partial), running = entity.running(partial);
        gait(model, pose, "parada", age / 20F, 1 - moving, gait, calm);
        gait(model, pose, "andar", entity.stride(partial) % 1 * model.length("andar"), moving * (1 - running), gait, calm);
        gait(model, pose, "correr", entity.run(partial) % 1 * model.length("correr"), moving * running, gait, calm);

        if (entity.hurtTime > 0) {   // it flinches
            float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.1F;
            pose.rotate(model.bone("torax"), -flinch, flinch * 0.7F, 0);
            pose.rotate(model.bone("cabeca"), -flinch, 0, flinch * 1.4F);
            pose.rotate(model.bone("mandibula"), flinch * 2.5F, 0, 0);
        }
        float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * calm, pitch = Mth.clamp(headPitch, -30, 30) * Mth.DEG_TO_RAD * Mth.lerp(acting, 1, 0.4F);
        pose.rotate(model.bone("torax"), 0, yaw * 0.15F, 0);
        for (String neck : new String[]{"pescoco_1", "pescoco_2", "pescoco_3"}) pose.rotate(model.bone(neck), 0, yaw * 0.15F, 0);
        pose.rotate(model.bone("cabeca"), pitch, yaw * 0.4F, 0);
    }
    /** Answers how much of the gait goes on under it. */
    private static float act(BbModel model, BbModel.Pose pose, String name, float ticks, float weight) {
        model.apply(pose, name, Math.min(ticks / 20F, model.length(name)), weight); return PenasydEntity.overGait(name) ? weight : 0;
    }
    /** The arms' share of a gait is an animation of its own, so that a blow can take them over while the legs go on. */
    private static void gait(BbModel model, BbModel.Pose pose, String name, float seconds, float weight, float body, float arms) {
        model.apply(pose, name, seconds, weight * body);
        model.apply(pose, name + "_bracos", seconds, weight * arms);
    }

    @Override public void render(PenasydEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(entity, yaw, partial, pose, buffers, light);
        Vec3 here = entity.getPosition(partial); float age = entity.castAge(partial);
        if (entity.cast() == PenasydEntity.LANCE) {   // along the line between the two hands that hold it
            float size = 2.1F * PenasydSpellRenderers.ease((age - 4) / 8) * (1 - PenasydSpellRenderers.ease((age - 70) / 7)); if (size < 0.02F) return;
            Vec3 rear = entity.armEmitter(1, partial).subtract(here), way = entity.armEmitter(0, partial).subtract(here).subtract(rear).normalize();
            pose.pushPose(); pose.translate(rear.x, rear.y, rear.z); pose.mulPose(Axis.YP.rotation((float) Math.atan2(way.x, way.z))); pose.mulPose(Axis.XP.rotation((float) (Math.PI / 2 - Math.asin(Mth.clamp(way.y, -1, 1)))));
            pose.scale(-size, -size, size); pose.translate(0, -1.501 + 0.6, 0);   // the rear hand near its end, and the point far ahead
            lance.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(LANCE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF); pose.popPose();
        }
        if (!entity.loot().isEmpty() && !entity.isDeadOrDying()) {   // held up in the hand that took it, then kept in the one below
            float passed = PenasydSpellRenderers.ease(entity.lootPassed(partial)); Vec3 hand = entity.armEmitter(1, partial).lerp(entity.armEmitter(3, partial), passed).subtract(here);
            pose.pushPose(); pose.translate(hand.x, hand.y, hand.z); pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot))); pose.scale(1.5F, 1.5F, 1.5F); pose.translate(0, 0.12, 0);
            items.renderStatic(entity.loot(), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, entity.level(), entity.getId()); pose.popPose();
        }
    }
    @Override protected void scale(PenasydEntity entity, PoseStack pose, float partialTick) { pose.scale(PenasydEntity.SCALE, PenasydEntity.SCALE, PenasydEntity.SCALE); }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(PenasydEntity entity) { return 0; }
    /** The tail, the snout and the arms reach past the hitbox. */
    @Override public boolean shouldRender(PenasydEntity entity, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(entity.getBoundingBox().inflate(4, 2, 4)) || super.shouldRender(entity, frustum, x, y, z);
    }
    @Override public ResourceLocation getTextureLocation(PenasydEntity entity) { return TEXTURE; }
}
