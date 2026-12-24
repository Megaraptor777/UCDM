package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.ZasworderEntity;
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
 * Zasworder at 1.65x, with the animations of his own model (Recursos/zasworder/exportar_modelo.py) and his eight eyes glowing in
 * the dark. From 40% of his life on, rust runs down his body as he loses it, until it covers him whole.
 */
public class ZasworderRenderer extends MobRenderer<ZasworderEntity, BbEntityModel<ZasworderEntity>> {
    /** How many skins the rust takes to go from his horns to his feet, and the life left when it has. */
    private static final int RUST = 16;
    private static final float COVERED = 0.08F;
    private static final ResourceLocation TEXTURE = texture("zasworder");
    private static final RenderType GLOW = RenderType.eyes(texture("zasworder_glow"));
    private static final RenderType[] RUSTED = new RenderType[RUST];
    static { for (int i = 0; i < RUST; i++) RUSTED[i] = RenderType.entityCutoutNoCull(texture(String.format("zasworder_rust_%02d", i + 1))); }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }

    public ZasworderRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/zasworder.json"), ZasworderRenderer::animate), 2F);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, ZasworderEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                int stage = rust(entity.getHealth() / entity.getMaxHealth());
                if (stage > 0) getParentModel().renderToBuffer(pose, buffers.getBuffer(RUSTED[stage - 1]), light, LivingEntityRenderer.getOverlayCoords(entity, 0), 0xFFFFFFFF);
            }
        });
        addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
    }
    /** How far down the rust has come (0: not yet) with that share of his life left. */
    static int rust(float health) {
        if (health > ZasworderEntity.FURY_HEALTH) return 0;
        return Mth.clamp(1 + (int) ((ZasworderEntity.FURY_HEALTH - health) / (ZasworderEntity.FURY_HEALTH - COVERED) * (RUST - 1) + 1e-3F), 1, RUST);
    }

    static void animate(ZasworderEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - entity.tickCount;
        if (entity.isDeadOrDying()) { model.apply(pose, "death", BossDeath.progress(entity, partial) * model.length("death"), 1); return; }
        String acting = entity.acting();
        if (acting != null) model.apply(pose, acting, (entity.actingTicks(acting) + partial) / 20F, 1);
        float calm = 1 - entity.acting(partial), air = entity.falling(partial) * calm, move = entity.pace(partial);
        // the landing plays whole when he stops there, and gives way to the gait after the impact when he moves on
        float landing = (age - entity.landStarted) / 20F + 0.1F, landed = landing < model.length("land") ? calm * (1 - air) * (1 - move * Mth.clamp((landing - 0.45F) / 0.3F, 0, 1)) : 0;
        if (air > 0) model.apply(pose, "jump", Math.min(model.length("jump"), 0.14F + (age - entity.jumpStarted) / 20F), air);
        if (landed > 0) model.apply(pose, "land", landing, landed);
        float ground = calm * (1 - air) * (1 - landed);
        move *= ground;
        // the feet are where the distance he has covered puts them, walking or running
        float gait = entity.gait(partial), stride = entity.stride(partial);
        model.apply(pose, "walk", stride * model.length("walk"), move * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), move * gait);
        model.apply(pose, "idle", age / 20F, ground - move);
        if (entity.hurtTime > 0) {   // he flinches
            float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.1F;
            pose.rotate(model.bone("pescoco_1"), -flinch, 0, 0);
            pose.rotate(model.bone("cabeca"), -flinch, flinch * 0.7F, 0);
        }
        float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * calm / 3, pitch = Mth.clamp(headPitch, -40, 40) * Mth.DEG_TO_RAD * calm;
        for (int i = 1; i <= 2; i++) pose.rotate(model.bone("pescoco_" + i), pitch * 0.25F, yaw, 0);
        pose.rotate(model.bone("cabeca"), pitch * 0.5F, yaw, 0);
    }

    @Override protected void scale(ZasworderEntity entity, PoseStack pose, float partialTick) {
        float size = ZasworderEntity.SCALE * entity.emerged(partialTick);   // small enough for the golem's body, then unfolding out of it
        pose.scale(size, size, size);
    }
    /** He collapses with his own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(ZasworderEntity entity) { return 0; }
    /** The blades, the neck and the tail reach far past the hitbox. */
    @Override public boolean shouldRender(ZasworderEntity entity, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(entity.getBoundingBox().inflate(6, 3, 6)) || super.shouldRender(entity, frustum, x, y, z);
    }
    @Override public ResourceLocation getTextureLocation(ZasworderEntity entity) { return TEXTURE; }
}
