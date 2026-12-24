package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.MonochromaticEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Monochromatic at 3x, always in full light, with the animations of his own model (Recursos/monochromatic/exportar_modelo.py). The
 * model is straight; the animations bend it, and in flight every joint of the body also turns along the path he has flown.
 */
public class MonochromaticRenderer extends MobRenderer<MonochromaticEntity, BbEntityModel<MonochromaticEntity>> {
    private static final int BRIGHT = 15728880;
    /** The most a joint bends along the path: past it the body cuts the corner instead of folding. */
    private static final float SHARPEST = 26 * Mth.DEG_TO_RAD;
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/monochromatic.png");
    private static final RenderType GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/monochromatic_glow.png"));

    public MonochromaticRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/monochromatic.json"), MonochromaticRenderer::animate), 2F);
        addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
    }

    static void animate(MonochromaticEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - entity.tickCount;
        if (entity.crown() == MonochromaticEntity.CROWN_BROKEN) pose.scale(model.bone("coroa"), 0.001F, 0.001F, 0.001F);
        if (entity.isDeadOrDying()) { model.apply(pose, "morte", BossDeath.progress(entity, partial) * model.length("morte"), 1); return; }
        String act = entity.shownAnimation();
        float acting = act == null ? 0 : entity.acting(partial), flying = entity.pace(partial) * (1 - acting);
        if (acting > 0) model.apply(pose, act, Math.min(entity.shownSeconds(partial), model.length(act)), acting);
        model.apply(pose, "fly", entity.stride(partial) * model.length("fly"), flying);
        model.apply(pose, "idle", age / 20F, 1 - acting - flying);
        follow(entity, model, pose, partial);
        if (entity.hurtTime > 0) {   // he flinches
            float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.08F;
            pose.rotate(model.bone("pescoco3"), -flinch, 0, 0);
            pose.rotate(model.bone("cabeca"), -flinch, flinch, 0);
        }
        float look = Mth.clamp(headPitch, -35, 35) * Mth.DEG_TO_RAD * (1 - acting);
        pose.rotate(model.bone("pescoco1"), look * 0.3F, 0, 0);
        pose.rotate(model.bone("cabeca"), look * 0.5F, 0, 0);
    }

    /** Lays the body along the path: each joint turns by how much the path does between one piece and the next. */
    private static void follow(MonochromaticEntity entity, BbModel model, BbModel.Pose pose, float partial) {
        float weight = entity.trailing(partial);
        if (weight <= 0) return;
        Vec3[] joints = entity.joints(partial);
        float body = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot), yaw = 0, pitch = 0;
        for (int i = 0; i < MonochromaticEntity.BODY; i++) {
            Vec3 ahead = joints[i].subtract(joints[i + 1]);
            float toYaw = yaw, toPitch = (float) -Math.atan2(ahead.y, ahead.horizontalDistance());
            if (ahead.horizontalDistanceSqr() > 0.05) toYaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(ahead.z, ahead.x)) - 90 - body) * Mth.DEG_TO_RAD;
            float turn = Mth.clamp(wrap(toYaw - yaw), -SHARPEST, SHARPEST), tilt = Mth.clamp(toPitch - pitch, -SHARPEST, SHARPEST);
            yaw += turn; pitch += tilt;
            pose.rotate(model.bone("corpo" + (i + 1)), tilt * weight, turn * weight, 0);
        }
    }
    private static float wrap(float radians) { return (float) Math.atan2(Mth.sin(radians), Mth.cos(radians)); }

    @Override protected void scale(MonochromaticEntity entity, PoseStack pose, float partialTick) { pose.scale(MonochromaticEntity.SCALE, MonochromaticEntity.SCALE, MonochromaticEntity.SCALE); }
    @Override public void render(MonochromaticEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) { super.render(entity, yaw, partialTick, pose, buffers, BRIGHT); }
    /** Leaving the statue, his shadow grows with him. */
    @Override protected float getShadowRadius(MonochromaticEntity entity) { return super.getShadowRadius(entity) * (entity.isEmerging() ? Mth.clamp(entity.shownSeconds(0) / 2.8F - 0.25F, 0.12F, 1) : 1); }
    /** He dies with his own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(MonochromaticEntity entity) { return 0; }
    /** The body reaches far past the chest's hitbox. */
    @Override public boolean shouldRender(MonochromaticEntity entity, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(entity.getBoundingBox().inflate(52)) || super.shouldRender(entity, frustum, x, y, z);
    }
    @Override public ResourceLocation getTextureLocation(MonochromaticEntity entity) { return TEXTURE; }
}
