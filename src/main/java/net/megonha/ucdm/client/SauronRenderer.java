package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.MadeInSauronEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Made In Sauron at 1.3x, with the animations of its own model (Recursos/made_in_sauron/exportar_modelo.py), its eyes and the
 * hottest cracks of its magma glowing in the dark. Frozen in the Laboratório Maximus's chamber, it stands still, the glow
 * goes out and a layer of ice covers it.
 */
public class SauronRenderer extends MobRenderer<MadeInSauronEntity, BbEntityModel<MadeInSauronEntity>> {
    private static final ResourceLocation TEXTURE = texture("made_in_sauron"), FROST = texture("made_in_sauron_frost");
    private static final RenderType GLOW = RenderType.eyes(texture("made_in_sauron_glow"));
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }

    public SauronRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/made_in_sauron.json"), SauronRenderer::animate), 2.2F);
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return GLOW; }
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MadeInSauronEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (!entity.isFrozen()) super.render(pose, buffers, light, entity, swing, amount, partial, age, yaw, pitch);
            }
        });
        // The ice: a pale blue, frosted, see-through skin over its own.
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MadeInSauronEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (!entity.isFrozen()) return;
                getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(FROST)), light,
                        LivingEntityRenderer.getOverlayCoords(entity, 0), 0xFFFFFFFF);
            }
        });
    }

    /** The animation of whatever moves the whole body, and how far into it (seconds) it is. */
    private static void act(MadeInSauronEntity entity, BbModel model, BbModel.Pose pose, float age) {
        int attack = entity.attack(), cast = entity.cast();
        float since = (age - (attack != 0 ? entity.attackStarted : entity.castStarted)) / 20F;
        String name = switch (attack) {
            case MadeInSauronEntity.BITE -> "attack_bite";
            case MadeInSauronEntity.HORNS -> "attack_horns";
            case MadeInSauronEntity.CLAW -> entity.side() > 0 ? "attack_claw" : "attack_claw_m";
            case MadeInSauronEntity.TAIL -> entity.side() > 0 ? "attack_tail" : "attack_tail_m";
            case MadeInSauronEntity.STOMP -> "attack_stomp";
            default -> null;
        };
        if (name == null) name = switch (cast) {
            case 1 -> "skill_flame"; case 2 -> "skill_fireballs"; case 3 -> "skill_quake"; case 4 -> "skill_pull"; case 5 -> "skill_push";
            case 6 -> "skill_thunder"; case 7 -> "skill_meteors"; case 9 -> "dash";
            default -> null;
        };
        if (cast == 8) {   // the leap: crouch and take-off, stretched out for as long as it flies, and the landing as it comes down
            float crouch = model.length("skill_leap");
            if (entity.leapLanded != 0) { name = "skill_leap_land"; since = (age - entity.leapLanded) / 20F; }
            else if (since < crouch) name = "skill_leap";
            else { name = "skill_leap_air"; since -= crouch; }
        }
        if (name != null) model.apply(pose, name, since, 1);
    }
    static void animate(MadeInSauronEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        if (entity.isFrozen()) { model.apply(pose, "idle", 0, 1); return; }
        float partial = age - entity.tickCount;
        if (entity.isDeadOrDying()) { model.apply(pose, "death", BossDeath.progress(entity, partial) * model.length("death"), 1); return; }
        act(entity, model, pose, age);
        float calm = 1 - entity.acting(partial), air = entity.falling(partial) * calm, move = entity.pace(partial);
        // the landing plays whole when it stops there, and gives way to the gait after the impact when it moves on
        float landing = (age - entity.landStarted) / 20F + 0.1F, landed = landing < model.length("land") ? calm * (1 - air) * (1 - move * Mth.clamp((landing - 0.55F) / 0.35F, 0, 1)) : 0;
        if (air > 0) model.apply(pose, "jump", Math.min(model.length("jump"), 0.2F + (age - entity.jumpStarted) / 20F), air);
        if (landed > 0) model.apply(pose, "land", landing, landed);
        float ground = calm * (1 - air) * (1 - landed);
        move *= ground;
        // the paws are where the distance it has covered puts them, walking or running
        float gait = entity.gait(partial), stride = entity.stride(partial);
        model.apply(pose, "walk", stride * model.length("walk"), move * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), move * gait);
        model.apply(pose, "idle", age / 20F, ground - move * 0.75F);
        if (entity.hurtTime > 0) {   // it flinches
            float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.1F;
            pose.rotate(model.bone("neck_1"), -flinch, 0, 0);
            pose.rotate(model.bone("head"), -flinch, flinch * 0.7F, 0);
        }
        float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * calm / 3, pitch = Mth.clamp(headPitch, -40, 40) * Mth.DEG_TO_RAD;
        pose.rotate(model.bone("neck_1"), pitch * calm * 0.25F, yaw, 0);
        pose.rotate(model.bone("neck_2"), pitch * calm * 0.25F, yaw, 0);
        // breathing fire or spitting it, it raises or lowers the jaws to its prey
        pose.rotate(model.bone("head"), pitch * (entity.cast() == 1 || entity.cast() == 2 ? 1 : calm * 0.4F), yaw, 0);
    }

    @Override protected void scale(MadeInSauronEntity entity, PoseStack pose, float partialTick) {
        pose.scale(MadeInSauronEntity.SCALE, MadeInSauronEntity.SCALE, MadeInSauronEntity.SCALE);
    }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(MadeInSauronEntity entity) { return 0; }
    /** The neck and the tail reach far past the hitbox. */
    @Override public boolean shouldRender(MadeInSauronEntity entity, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(entity.getBoundingBox().inflate(8, 2, 8)) || super.shouldRender(entity, frustum, x, y, z);
    }
    @Override public ResourceLocation getTextureLocation(MadeInSauronEntity entity) { return TEXTURE; }
}
