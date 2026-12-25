package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.ApeEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The Killer Kazuo and the Berinkong, with the animations of their own models (Recursos/macacos). Only the Kazuo's red eyes glow. */
public class ApeRenderer<T extends ApeEntity> extends MobRenderer<T, BbEntityModel<T>> {
    private final ResourceLocation texture;
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }

    public ApeRenderer(EntityRendererProvider.Context context, String name, float shadow, boolean glows) {
        super(context, new BbEntityModel<>(id("bbmodel/" + name + ".json"), ApeRenderer::animate), shadow);
        texture = id("textures/entity/" + name + ".png");
        if (!glows) return;
        RenderType eyes = RenderType.eyes(id("textures/entity/" + name + "_glow.png"));
        addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return eyes; } });
    }

    static void animate(ApeEntity ape, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - ape.tickCount;
        if (ape.isDeadOrDying()) { model.apply(pose, "death", Math.min((ape.deathTime + partial) / 20, model.length("death")), 1); return; }
        // each thing it does takes over from what it did before and gives way as smoothly
        String now = ape.shown(), before = ape.faded(); float turned = ape.turned(partial), calm = now == null ? turned : before == null ? 1 - turned : 0;
        if (before != null && turned < 1) model.apply(pose, before, Math.min((ape.fadedTicks() + partial) / 20, model.length(before)), 1 - turned);
        if (now != null) model.apply(pose, now, Math.min((age - ape.actionStarted) / 20, model.length(now)), turned);
        float move = ape.pace(partial) * calm, gait = ape.gait(partial), stride = ape.stride(partial);   // the fists and feet are where the distance it has covered puts them
        model.apply(pose, "walk", stride * model.length("walk"), move * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), move * gait);
        model.apply(pose, "idle", age / 20, calm - move);
        if (ape.hurtTime > 0) model.apply(pose, "flinch", (10 - ape.hurtTime + partial) / 25, 0.35F + 0.65F * calm);
        float yaw = Mth.clamp(headYaw, -55, 55) * Mth.DEG_TO_RAD * calm, pitch = Mth.clamp(headPitch, -30, 30) * Mth.DEG_TO_RAD * calm;
        pose.rotate(model.bone("pescoco"), pitch * 0.4F, yaw * 0.4F, 0); pose.rotate(model.bone("cabeca"), pitch * 0.6F, yaw * 0.6F, 0);
    }
    /** It falls with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(T ape) { return 0; }
    @Override protected void scale(T ape, PoseStack pose, float partial) { float s = ape.drawnScale(); pose.scale(s, s, s); }
    /** The fists and the raised arms reach past the hitbox. */
    @Override public boolean shouldRender(T ape, Frustum frustum, double x, double y, double z) { return frustum.isVisible(ape.getBoundingBox().inflate(3, 3, 3)) || super.shouldRender(ape, frustum, x, y, z); }
    @Override public ResourceLocation getTextureLocation(T ape) { return texture; }
}
