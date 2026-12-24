package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.MadeInSauronEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Made In Sauron at 1.65x, with the animations of its own model (Recursos/made_in_sauron/exportar_modelo.py) and its green eyes
 * glowing in the dark. Frozen in the Laboratório Maximus's chamber, it stands still, the glow
 * goes out and a layer of ice covers it. What it has adapted to shows on it: its scales are traced in the colour of each kind
 * of blow it has learnt to bear, brighter the better it bears it.
 */
public class SauronRenderer extends MobRenderer<MadeInSauronEntity, BbEntityModel<MadeInSauronEntity>> {
    private static final ResourceLocation TEXTURE = texture("made_in_sauron"), FROST = texture("made_in_sauron_frost"), SCALES = texture("made_in_sauron_scales");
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
        // What it has adapted to: its scales lit in that colour, taking turns when there is more than one.
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MadeInSauronEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                int[] color = adapted(entity, age);
                if (color != null && !entity.isFrozen() && !entity.isInvisible())
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(SCALES)), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | color[0] << 16 | color[1] << 8 | color[2]);
            }
        });
        // Where the jaws and the hands are this frame, so the fire and the lightning leave exactly from them.
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MadeInSauronEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (entity.cast() == 0) return;
                anchor(pose, entity, ElectroniteArcPayload.SAURON_MOUTH, "cabeca", 0, 45, -38);
                anchor(pose, entity, ElectroniteArcPayload.SAURON_RIGHT_HAND, "dedos_d", 7.4F, 6, -9.5F);
                anchor(pose, entity, ElectroniteArcPayload.SAURON_LEFT_HAND, "dedos_e", -7.4F, 6, -9.5F);
            }
            private void anchor(PoseStack pose, MadeInSauronEntity entity, int anchor, String bone, float x, float y, float z) {
                pose.pushPose();
                BbModel model = getParentModel().model();
                model.transformTo(pose, getParentModel().pose(), model.bone(bone), x, y, z);
                Vector3f point = pose.last().pose().transformPosition(new Vector3f());
                ElectroniteEffects.anchor(entity.getId(), anchor, new Vec3(point.x, point.y, point.z));
                pose.popPose();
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

    /** The colour its scales glow in now, or null when it has adapted to nothing. */
    private static int[] adapted(MadeInSauronEntity entity, float age) {
        int kinds = MadeInSauronEntity.ADAPTS.size(), known = 0;
        for (int i = 0; i < kinds; i++) if (entity.adaptation(i) > 0) known++;
        if (known == 0) return null;
        float turn = age / 24 % known, blend = Mth.clamp((turn % 1 - 0.75F) * 4, 0, 1);
        int[] now = shade(entity, (int) turn), next = shade(entity, ((int) turn + 1) % known), color = new int[3];
        float beat = 0.8F + 0.2F * Mth.sin(age * 0.22F);
        for (int i = 0; i < 3; i++) color[i] = Mth.clamp((int) (Mth.lerp(blend, now[i], next[i]) * beat), 0, 255);
        return color;
    }
    private static int[] shade(MadeInSauronEntity entity, int which) {
        for (int i = 0; i < MadeInSauronEntity.ADAPTS.size(); i++) {
            int level = entity.adaptation(i);
            if (level == 0 || which-- > 0) continue;
            int rgb = MadeInSauronEntity.ADAPT_COLORS[i];
            return new int[]{(rgb >> 16 & 255) * level / 3, (rgb >> 8 & 255) * level / 3, (rgb & 255) * level / 3};
        }
        return new int[3];
    }

    static void animate(MadeInSauronEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        if (entity.isFrozen()) { model.apply(pose, "idle", 0, 1); return; }
        float partial = age - entity.tickCount;
        if (entity.isDeadOrDying()) { model.apply(pose, "death", BossDeath.progress(entity, partial) * model.length("death"), 1); return; }
        String acting = entity.acting();
        if (acting != null) model.apply(pose, acting, (entity.actingTicks(acting) + partial) / 20F, 1);
        float calm = 1 - entity.acting(partial), air = entity.falling(partial) * calm, move = entity.pace(partial);
        // the landing plays whole when it stops there, and gives way to the gait after the impact when it moves on
        float landing = (age - entity.landStarted) / 20F + 0.1F, landed = landing < model.length("land") ? calm * (1 - air) * (1 - move * Mth.clamp((landing - 0.55F) / 0.35F, 0, 1)) : 0;
        if (air > 0) model.apply(pose, "jump", Math.min(model.length("jump"), 0.2F + (age - entity.jumpStarted) / 20F), air);
        if (landed > 0) model.apply(pose, "land", landing, landed);
        float ground = calm * (1 - air) * (1 - landed);
        move *= ground;
        // the feet and hands are where the distance it has covered puts them, walking or running
        float gait = entity.gait(partial), stride = entity.stride(partial);
        model.apply(pose, "walk", stride * model.length("walk"), move * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), move * gait);
        model.apply(pose, "idle", age / 20F, ground - move * 0.75F);
        if (entity.hurtTime > 0) {   // it flinches
            float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.1F;
            pose.rotate(model.bone("pescoco_1"), -flinch, 0, 0);
            pose.rotate(model.bone("cabeca"), -flinch, flinch * 0.7F, 0);
        }
        float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * calm / 4, pitch = Mth.clamp(headPitch, -40, 40) * Mth.DEG_TO_RAD;
        for (int i = 1; i <= 3; i++) pose.rotate(model.bone("pescoco_" + i), pitch * calm * 0.17F, yaw, 0);
        // breathing fire or spitting it, it raises or lowers the jaws to its prey
        pose.rotate(model.bone("cabeca"), pitch * (entity.cast() == 1 || entity.cast() == 2 ? 1 : calm * 0.4F), yaw, 0);
    }

    @Override protected void scale(MadeInSauronEntity entity, PoseStack pose, float partialTick) {
        pose.scale(MadeInSauronEntity.SCALE, MadeInSauronEntity.SCALE, MadeInSauronEntity.SCALE);
    }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(MadeInSauronEntity entity) { return 0; }
    /** The neck and the tail reach far past the hitbox. */
    @Override public boolean shouldRender(MadeInSauronEntity entity, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(entity.getBoundingBox().inflate(11, 3, 11)) || super.shouldRender(entity, frustum, x, y, z);
    }
    @Override public ResourceLocation getTextureLocation(MadeInSauronEntity entity) { return TEXTURE; }
}
