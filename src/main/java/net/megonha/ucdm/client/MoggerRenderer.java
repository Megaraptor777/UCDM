package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.MoggerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * The Mogger, with the animations of its own model (Recursos/mogger): it hovers, flies and glides, leaning into its turns with its
 * tail left behind, and its throws come on top of that. It holds the snowball in its hand and the ice it gathers above its
 * head; dead, a crust of ice covers it, cracks and comes apart.
 */
public class MoggerRenderer extends MobRenderer<MoggerEntity, BbEntityModel<MoggerEntity>> {
    /** Blocks for each pixel of its model, against the 1/16 of the game's: its head is half a block wide, and has 12. */
    public static final float SCALE = 16 * 0.5F / 12;
    private static final String[] TAIL = {"cauda1", "cauda2", "cauda3", "cauda4"};
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/mogger.png"), FROZEN = id("textures/entity/mogger_frozen.png");
    private static final ResourceLocation[] CRACKS = {id("textures/entity/mogger_crack_1.png"), id("textures/entity/mogger_crack_2.png")};
    /** Ticks after its death: frozen through, and when each of the cracks shows. */
    private static final float FROZEN_AT = 8, FIRST_CRACK = 12, SECOND_CRACK = 18;

    public MoggerRenderer(EntityRendererProvider.Context context) {
        super(context, new Body(), 0.4F);
        addLayer(new Held(this));
        addLayer(new Ice(this));
    }

    /** Freezing, it does not stay red. */
    private static class Body extends BbEntityModel<MoggerEntity> {
        private boolean dead;
        Body() { super(id("bbmodel/mogger.json"), MoggerRenderer::animate); }
        @Override public void setupAnim(MoggerEntity mogger, float swing, float amount, float age, float headYaw, float headPitch) { dead = mogger.isDeadOrDying(); super.setupAnim(mogger, swing, amount, age, headYaw, headPitch); }
        @Override public void renderToBuffer(PoseStack stack, VertexConsumer vertices, int light, int overlay, int color) { super.renderToBuffer(stack, vertices, light, dead ? OverlayTexture.NO_OVERLAY : overlay, color); }
    }

    static void animate(MoggerEntity mogger, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - mogger.tickCount;
        if (mogger.isDeadOrDying()) {
            if (mogger.isShattered() && mogger.shatteredAt >= 0) model.apply(pose, "shatter", (mogger.deathTime + partial - mogger.shatteredAt) / 20, 1);
            else model.apply(pose, "death", (mogger.deathTime + partial) / 20, 1);
            return;
        }
        float blow = 0, since = age - mogger.actionStarted;
        String clip = mogger.shown();
        if (clip != null) blow = smooth(Mth.clamp(Math.min(since / 3, (model.length(clip) * 20 - since) / 4), 0, 1));
        float sleep = smooth(mogger.sleeping(partial)), awake = 1 - sleep, fly = smooth(mogger.flying(partial)) * (1 - blow), glide = smooth(mogger.gliding(partial)) * (1 - blow);
        // throwing, the arms are only the throw's
        float[] weights = new float[model.size()];
        float[] right = model.limb("braco_d", 1, 0), left = model.limb("braco_e", 1, 0);
        base(pose, model, weights, right, left, "hover", age / 20, awake * (1 - fly) * (1 - glide), blow);
        base(pose, model, weights, right, left, "fly", age / 20, awake * fly * (1 - glide), blow);
        base(pose, model, weights, right, left, "glide", age / 20, awake * glide, blow);
        model.apply(pose, "sleep", age / 20, sleep);
        if (clip != null && blow > 0) model.apply(pose, clip, since / 20, blow);
        if (mogger.hurtTime > 0) model.apply(pose, "flinch", (10 - mogger.hurtTime + partial) / 20 * 0.9F, 1);
        float bank = mogger.bank(partial) * Mth.DEG_TO_RAD * awake, trail = mogger.swing(partial) * Mth.DEG_TO_RAD * awake;
        pose.rotate(model.bone("tronco"), 0, 0, bank);
        pose.rotate(model.bone("cabeca"), Mth.clamp(headPitch, -40, 40) * Mth.DEG_TO_RAD * awake * 0.8F, Mth.clamp(headYaw, -70, 70) * Mth.DEG_TO_RAD * awake * 0.9F, -bank * 0.7F);
        for (String bone : TAIL) pose.rotate(model.bone(bone), 0, 0, trail / TAIL.length);
    }
    private static void base(BbModel.Pose pose, BbModel model, float[] weights, float[] right, float[] left, String clip, float seconds, float weight, float blow) {
        if (weight <= 0) return;
        for (int i = 0; i < weights.length; i++) weights[i] = weight * (1 - blow * Math.max(right[i], left[i]));
        model.apply(pose, clip, seconds, weights);
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override protected float getFlipDegrees(MoggerEntity mogger) { return 0; }
    @Override protected void scale(MoggerEntity mogger, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    @Override public ResourceLocation getTextureLocation(MoggerEntity mogger) { return TEXTURE; }

    /** The snowball in its hand until it throws it, and the block of ice growing above its head. */
    private static class Held extends RenderLayer<MoggerEntity, BbEntityModel<MoggerEntity>> {
        Held(RenderLayerParent<MoggerEntity, BbEntityModel<MoggerEntity>> parent) { super(parent); }
        @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, MoggerEntity mogger, float swing, float amount, float partial, float age, float headYaw, float headPitch) {
            int action = mogger.action();
            if (action == MoggerEntity.NONE || mogger.thrown || mogger.isDeadOrDying()) return;
            BbModel model = getParentModel().model();
            BbModel.Pose pose = getParentModel().pose();
            float since = age - mogger.actionStarted;
            stack.pushPose();
            if (action == MoggerEntity.ICE) {
                float grown = smooth(Mth.clamp((since - 3) / (MoggerEntity.ICE_READY - 3), 0, 1));
                if (since < MoggerEntity.ICE_RELEASE && grown > 0) {
                    model.transformTo(stack, pose, model.bone("bloco"));
                    float size = 0.9F * grown / SCALE;
                    stack.scale(-size, -size, size);
                    stack.mulPose(Axis.YP.rotationDegrees((1 - grown) * 200));
                    stack.translate(-0.5, -0.5, -0.5);
                    Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.ICE.defaultBlockState(), stack, buffers, light, OverlayTexture.NO_OVERLAY);
                }
            } else if (since > 1 && since < MoggerEntity.SNOW_RELEASE) {
                model.transformTo(stack, pose, model.bone(action == MoggerEntity.SNOW_R ? "bola_d" : "bola_e"));
                float size = 0.6F * smooth(Mth.clamp((since - 1) / 3, 0, 1)) / SCALE;
                stack.scale(-size, -size, size);
                Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(Items.SNOWBALL), ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, stack, buffers, mogger.level(), mogger.getId());
            }
            stack.popPose();
        }
    }
    /** The ice that covers it when it dies, and its cracks. */
    private static class Ice extends RenderLayer<MoggerEntity, BbEntityModel<MoggerEntity>> {
        Ice(RenderLayerParent<MoggerEntity, BbEntityModel<MoggerEntity>> parent) { super(parent); }
        @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, MoggerEntity mogger, float swing, float amount, float partial, float age, float headYaw, float headPitch) {
            if (!mogger.isDeadOrDying() || mogger.isInvisible()) return;
            float t = mogger.deathTime + partial;
            int alpha = (int) (255 * Mth.clamp(t / FROZEN_AT, 0, 1));
            if (alpha < 8) return;
            getParentModel().renderToBuffer(stack, buffers.getBuffer(RenderType.entityTranslucent(FROZEN)), light, OverlayTexture.NO_OVERLAY, alpha << 24 | 0xFFFFFF);
            if (t >= FIRST_CRACK) getParentModel().renderToBuffer(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(CRACKS[t >= SECOND_CRACK || mogger.isShattered() ? 1 : 0])), light, OverlayTexture.NO_OVERLAY, -1);
        }
    }
}
