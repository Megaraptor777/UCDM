package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.KakarekoEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Kakareko: a horned, rotting centaur at 1.6x, with the animations of its own model (Recursos/kakareko); its red eye and the
 * raw flesh between the ribs glow in the dark. Not those of its clones: that is how to tell them apart.
 */
public class KakarekoRenderer extends MobRenderer<KakarekoEntity, BbEntityModel<KakarekoEntity>> {
    private static final ResourceLocation TEXTURE = texture("kakareko"), CLONE = texture("kakareko_clone");
    private static final RenderType GLOW = RenderType.eyes(texture("kakareko_glow"));
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }

    public KakarekoRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/kakareko.json"), KakarekoRenderer::animate), 1.7F);
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return GLOW; }
            // Between one place and the other in its Nightmare Step the glow would give it away.
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, KakarekoEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (!entity.isInvisible() && !entity.isClone()) super.render(pose, buffers, light, entity, swing, amount, partial, age, yaw, pitch);
            }
        });
    }

    static void animate(KakarekoEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - entity.tickCount;
        if (entity.isDeadOrDying()) { model.apply(pose, "morte", BossDeath.progress(entity, partial) * model.length("morte"), 1); return; }
        // a skill fades in over whatever it was doing and, once over, back out of its last frame; a blow is added to the gait
        float acting = entity.acting(partial), calm = 1 - acting, gait = calm, mix = entity.mix(partial);
        String act = entity.lastAnimation(), former = entity.formerAnimation();
        if (act != null) gait += act(model, pose, act, entity.lastAnimationTicks(partial), acting * mix);
        if (former != null && mix < 1) gait += act(model, pose, former, entity.formerAnimationTicks(partial), acting * (1 - mix));
        float moving = entity.moving(partial), galloping = entity.galloping(partial);
        String walk = entity.isDream() ? "espreitar" : "andar";
        model.apply(pose, "parada", age / 20F, gait * (1 - moving));
        model.apply(pose, walk, entity.stride(partial) % 1 * model.length(walk), gait * moving * (1 - galloping));
        model.apply(pose, "galope", entity.gallop(partial) % 1 * model.length("galope"), gait * moving * galloping);
        float laugh = entity.laughTicks(partial) / 20F;
        if (laugh < model.length("riso")) model.apply(pose, "riso", laugh, calm);

        if (entity.hurtTime > 0) {   // it flinches
            float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.1F;
            pose.rotate(model.bone("torax"), -flinch, flinch * 0.7F, 0);
            pose.rotate(model.bone("cabeca"), -flinch, 0, flinch * 1.4F);
            pose.rotate(model.bone("mandibula"), flinch * 2.5F, 0, 0);
        }
        float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * calm, pitch = Mth.clamp(headPitch, -30, 30) * Mth.DEG_TO_RAD * entity.headAim(partial);
        pose.rotate(model.bone("torax"), 0, yaw * 0.2F, 0);
        pose.rotate(model.bone("pescoco_1"), 0, yaw * 0.2F, 0);
        pose.rotate(model.bone("pescoco_2"), 0, yaw * 0.2F, 0);
        pose.rotate(model.bone("cabeca"), pitch, yaw * 0.4F, 0);
    }

    /** Adds that much of an animation; answers how much of the gait goes on under it. */
    private static float act(BbModel model, BbModel.Pose pose, String animation, float ticks, float weight) {
        float at = ticks / 20F, length = model.length(animation);
        model.apply(pose, animation, "investida".equals(animation) ? at % length : Mth.clamp(at, 0, length), weight);
        return KakarekoEntity.overGait(animation) ? weight : 0;
    }

    @Override protected void scale(KakarekoEntity entity, PoseStack pose, float partialTick) { pose.scale(KakarekoEntity.SCALE, KakarekoEntity.SCALE, KakarekoEntity.SCALE); }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(KakarekoEntity entity) { return 0; }
    /** The hindquarters, the snout and the claws reach past the hitbox. */
    @Override public boolean shouldRender(KakarekoEntity entity, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(entity.getBoundingBox().inflate(4, 2, 4)) || super.shouldRender(entity, frustum, x, y, z);
    }
    @Override public ResourceLocation getTextureLocation(KakarekoEntity entity) { return entity.isClone() ? CLONE : TEXTURE; }
}
