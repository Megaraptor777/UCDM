package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.TurcrabEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** The Turcrab, with the animations of its own model (Recursos/turcrab), what it stole held in its right pincer, and the water it shoots. */
public class TurcrabRenderer extends MobRenderer<TurcrabEntity, BbEntityModel<TurcrabEntity>> {
    /** Of a model unit, in sixteenths of a block (ESCALA in modelo.py). */
    private static final float SCALE = 0.67752F;
    private static final String[] BLOWS = {null, "pinch_d", "pinch_e", "grab", "jet_d", "jet_e"};
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/turcrab.png"), WATER = ResourceLocation.withDefaultNamespace("block/water_flow");
    private static final RenderType STREAM = RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS);

    public TurcrabRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/turcrab.json"), TurcrabRenderer::animate), 0.75F);
        ItemInHandRenderer items = context.getItemInHandRenderer();
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, TurcrabEntity crab, float swing, float amount, float partial, float age, float yaw, float pitch) {
                ItemStack stack = crab.stolen(); if (stack.isEmpty()) return;
                BbModel model = getParentModel().model(); pose.pushPose(); model.transformTo(pose, getParentModel().pose(), model.bone("presa_d"));
                pose.scale(1 / SCALE, 1 / SCALE, 1 / SCALE); pose.mulPose(Axis.XP.rotationDegrees(45)); pose.mulPose(Axis.YP.rotationDegrees(180)); pose.mulPose(Axis.XP.rotationDegrees(180));
                pose.scale(0.8F, 0.8F, 0.8F); pose.translate(0, -0.12F, 0.02F);
                items.renderItem(crab, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light); pose.popPose();
            }
        });
    }

    static void animate(TurcrabEntity crab, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - crab.tickCount;
        if (crab.isBaby()) {   // a big head on a small body, with small claws and a short tail
            pose.scale(model.bone("cabeca"), 1.4F, 1.4F, 1.4F); pose.scale(model.bone("cauda1"), 0.75F, 0.75F, 0.75F);
            for (String side : new String[]{"_d", "_e"}) { pose.scale(model.bone("braco" + side), 0.85F, 0.85F, 0.85F); for (String leg : new String[]{"f", "t"}) pose.scale(model.bone("pe_" + leg + side), 1.15F, 1, 1.15F); }
        }
        if (crab.isDeadOrDying()) { model.apply(pose, "death", Math.min((crab.deathTime + partial) / 20, model.length("death")), 1); return; }
        float swim = smooth(crab.swim(partial)), pace = smooth(crab.pace(partial)) * (1 - swim), aside = crab.aside(partial), stride = Mth.positiveModulo(crab.stride(partial), 1), carry = smooth(crab.carry(partial));
        // the claw that carries something keeps shut around it, whatever the other animations do with it
        for (var part : new Object[][]{{"idle", age / 20, 1 - Math.max(pace, swim)}, {"walk", stride, pace * (1 - Math.abs(aside))}, {aside > 0 ? "side_d" : "side_e", stride, pace * Math.abs(aside)}, {"swim", crab.paddle(partial) % 1, swim}}) {
            float weight = (float) part[2]; if (weight > 0) model.apply(pose, (String) part[0], (float) part[1], model.limb("mao_d", weight * (1 - carry), weight));
        }
        model.apply(pose, "hold", age / 20 % 2, carry);
        int action = crab.action(); float t = crab.actionFor(partial) / 20;
        if (action != TurcrabEntity.NONE) model.apply(pose, BLOWS[action], t, 1);
        if (crab.hurtTime > 0) model.apply(pose, "flinch", (10 - crab.hurtTime + partial) / 20, 1);
        pose.rotate(model.bone("corpo"), -crab.climb(partial) * swim * Mth.DEG_TO_RAD, 0, 0);
        float pitch = headPitch * Mth.DEG_TO_RAD;
        if (crab.jets()) { pose.rotate(model.bone(action == TurcrabEntity.JET_LEFT ? "braco_e" : "braco_d"), pitch * smooth(Mth.clamp(Math.min(t * 4, (2 - t) * 3), 0, 1)), 0, 0); pitch *= 0.4F; }
        float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD; pitch = Mth.clamp(pitch, -0.5F, 0.5F);
        pose.rotate(model.bone("pescoco"), pitch * 0.4F, yaw * 0.4F, 0); pose.rotate(model.bone("cabeca"), pitch * 0.6F, yaw * 0.6F, 0);
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override public void render(TurcrabEntity crab, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(crab, yaw, partial, pose, buffers, light);
        if (!crab.spraying(partial) || crab.isDeadOrDying()) return;
        Vec3 from = crab.jetClaw(), end = crab.jetEnd(from).subtract(from), start = from.subtract(crab.position()); float far = (float) end.length() * Mth.clamp((crab.actionFor(partial) - TurcrabEntity.JET_WINDUP) / 4, 0.05F, 1); if (far < 0.2F) return;
        // a square beam of flowing water, widening a little as it goes
        TextureAtlasSprite water = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WATER); int tint = FastColor.ARGB32.lerp(0.55F, 0xE0000000 | BiomeColors.getAverageWaterColor(crab.level(), crab.blockPosition()) & 0xFFFFFF, 0xE0FFFFFF);   // foamier than still water
        pose.pushPose(); pose.translate(start.x, start.y, start.z); pose.mulPose(Axis.YP.rotationDegrees(-crab.getYRot())); pose.mulPose(Axis.XP.rotationDegrees(crab.getXRot())); pose.mulPose(Axis.ZP.rotationDegrees((crab.tickCount + partial) * 9));
        VertexConsumer out = buffers.getBuffer(STREAM); PoseStack.Pose at = pose.last(); float time = (crab.tickCount + partial) * 0.35F % 1;
        for (float a = time - 1; a < far; a += 1) {
            float z0 = Math.max(a, -0.35F), z1 = Math.min(a + 1, far); if (z1 <= z0) continue;
            float w0 = 0.075F + 0.008F * z0, w1 = 0.075F + 0.008F * z1, v0 = water.getV(1 - (z0 - a) * 0.5F), v1 = water.getV(1 - (z1 - a) * 0.5F), u0 = water.getU(0.05F), u1 = water.getU(0.2F);
            for (int i = 0; i < 4; i++) {   // its four sides, going round
                float x = i == 0 || i == 3 ? 1 : -1, y = i < 2 ? 1 : -1, nx = i == 0 || i == 1 ? -1 : 1, ny = i == 0 || i == 3 ? 1 : -1;
                vertex(out, at, x * w0, y * w0, z0, u0, v0, tint, light); vertex(out, at, nx * w0, ny * w0, z0, u1, v0, tint, light); vertex(out, at, nx * w1, ny * w1, z1, u1, v1, tint, light); vertex(out, at, x * w1, y * w1, z1, u0, v1, tint, light);
            }
        }
        pose.popPose();
    }
    private static void vertex(VertexConsumer out, PoseStack.Pose at, float x, float y, float z, float u, float v, int color, int light) { out.addVertex(at, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0); }

    /** It dies with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(TurcrabEntity crab) { return 0; }
    @Override protected void scale(TurcrabEntity crab, PoseStack pose, float partial) { float s = SCALE * crab.getAgeScale(); pose.scale(s, s, s); }
    /** Its claws, its tail and its jet reach past the hitbox. */
    @Override public boolean shouldRender(TurcrabEntity crab, Frustum frustum, double x, double y, double z) { return frustum.isVisible(crab.getBoundingBox().inflate(crab.jets() ? 14 : 2)) || super.shouldRender(crab, frustum, x, y, z); }
    @Override public ResourceLocation getTextureLocation(TurcrabEntity crab) { return TEXTURE; }
}
