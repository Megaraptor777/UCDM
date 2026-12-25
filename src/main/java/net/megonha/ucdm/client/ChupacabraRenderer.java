package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.ChupacabraEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The Chupacabra, with the animations of its own model (Recursos/chupacabra): 1.9 blocks to the top of its back. The white of its eyes glows. */
public class ChupacabraRenderer extends MobRenderer<ChupacabraEntity, BbEntityModel<ChupacabraEntity>> {
    /** Of a model unit, in sixteenths of a block (see modelo.py). */
    private static final float SCALE = 0.8799F;
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/chupacabra.png");
    private static final RenderType EYES = RenderType.eyes(id("textures/entity/chupacabra_glow.png"));

    public ChupacabraRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/chupacabra.json"), ChupacabraRenderer::animate), 0.8F);
        addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return EYES; } });
    }

    static void animate(ChupacabraEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        // each thing it does takes over from what it did before and gives way as smoothly
        String now = beast.shown(), before = beast.faded(); float turned = beast.turned(partial), calm = now == null ? turned : before == null ? 1 - turned : 0;
        if (before != null && turned < 1) model.apply(pose, before, Math.min((beast.fadedTicks() + partial) / 20, model.length(before)), 1 - turned);
        if (now != null) model.apply(pose, now, Math.min((age - beast.actionStarted) / 20, model.length(now)), turned);
        float low = beast.low(partial), move = beast.pace(partial) * calm, gait = beast.gait(partial) * (1 - low), stride = beast.stride(partial);   // the paws are where the distance it has covered puts them
        model.apply(pose, "stalk", stride * model.length("stalk"), calm * low);   // standing still it stays down
        model.apply(pose, "walk", stride * model.length("walk"), move * (1 - low) * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), move * (1 - low) * gait);
        model.apply(pose, "idle", age / 20, (calm - move) * (1 - low));
        if (beast.hurtTime > 0) model.apply(pose, "flinch", (10 - beast.hurtTime + partial) / 25, 0.35F + 0.65F * calm);
        float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * calm, pitch = Mth.clamp(headPitch, -35, 35) * Mth.DEG_TO_RAD * calm;
        pose.rotate(model.bone("pescoco"), pitch * 0.25F, yaw * 0.3F, 0); pose.rotate(model.bone("nuca"), pitch * 0.25F, yaw * 0.3F, 0); pose.rotate(model.bone("cabeca"), pitch * 0.5F, yaw * 0.4F, 0);
    }
    /** It falls on its side with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(ChupacabraEntity beast) { return 0; }
    @Override protected void scale(ChupacabraEntity beast, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    /** The head, the tail and the spines reach past the hitbox. */
    @Override public boolean shouldRender(ChupacabraEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBox().inflate(1.6, 1, 1.6)) || super.shouldRender(beast, frustum, x, y, z); }
    @Override public ResourceLocation getTextureLocation(ChupacabraEntity beast) { return TEXTURE; }
}
