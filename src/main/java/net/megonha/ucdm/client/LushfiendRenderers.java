package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.LushGrowthEntity;
import net.megonha.ucdm.entity.LushHandEntity;
import net.megonha.ucdm.entity.LushRockEntity;
import net.megonha.ucdm.entity.LushVineEntity;
import net.megonha.ucdm.entity.LushWaveEntity;
import net.megonha.ucdm.entity.LushfiendEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Lushfiend, with the animations of his own model (Recursos/lushfiend/exportar_modelo.py), the emerald in
 * his chest, the light that climbs his back plates and the ray it feeds; and all he brings out of the ground, cut from the
 * same stone, moss and petals (Recursos/lushfiend/gerar_brotos.py): hands, carnivorous flowers, plates, vines, roots.
 */
public final class LushfiendRenderers {
    private LushfiendRenderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static final ResourceLocation SKIN = texture("lushfiend"), BURNT = texture("lushfiend_burnt"), GROWTH = texture("lush_growth"), GROWTH_MODEL = ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/lush_growth.json");
    /** His mouth, and how far his neck and his head go to point it. */
    private static final MouthAim MOUTH = new MouthAim(new String[]{"pescoco_1", "pescoco_2", "cabeca"}, new float[]{32, 36, 68}, new Vector3f(0, 71.5F, -26), new Vector3f(0, 67.5F, -32.4F));
    private static final ElectroniteEffects.RayColors EMERALD = new ElectroniteEffects.RayColors(0x28D23C, 0x6EFF50, 0xF0FFE1, 0xFF96EB, 0x96FF6E);
    private static final RenderType THROAT = RenderType.eyes(texture("lushfiend_throat")), GEM = RenderType.eyes(texture("lushfiend_gem")), PLATES = RenderType.eyes(texture("lushfiend_plates"));
    /** The plates in the order the light climbs them, from the tail to the nape. */
    private static final String[][] CLIMB = {{"serra6"}, {"serra5"}, {"serra4"}, {"serra3"}, {"serra2"}, {"serra1"}, {"placa7", "lado3_e", "lado3_d"}, {"placa6"}, {"placa5", "lado2_e", "lado2_d"}, {"placa4"}, {"placa3", "lado1_e", "lado1_d"}, {"placa2"}, {"placa1"}};

    public static class Boss extends MobRenderer<LushfiendEntity, BbEntityModel<LushfiendEntity>> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/lushfiend.json"), Boss::animate), 1.8F);
            addLayer(new RenderLayer<>(this) {
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, LushfiendEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                    BbModel model = getParentModel().model();
                    int gem = shade(entity.isDeadOrDying() ? 1 - BossDeath.progress(entity, partial) : entity.cast() == LushfiendEntity.STUNNED ? 0.12F : Math.max(0.3F + 0.08F * Mth.sin(age * 0.09F), charge(entity, partial, 13) * (0.92F + 0.08F * Mth.sin(age * 0.9F))));
                    model.render(pose, buffers.getBuffer(GEM), getParentModel().pose(), model.bone("gema"), 0xF00000, OverlayTexture.NO_OVERLAY, gem);
                    float t = entity.castTicks() + partial, throat = entity.cast() == LushfiendEntity.EMERALD ? Mth.clamp((t - LushfiendEntity.RAY_START + 12) / 12, 0, 1) * Mth.clamp((LushfiendEntity.RAY_END_TICK + 6 - t) / 6, 0, 1) : 0;
                    if (throat > 0.02F) model.render(pose, buffers.getBuffer(THROAT), getParentModel().pose(), model.bone("cabeca"), 0xF00000, OverlayTexture.NO_OVERLAY, shade(throat * (0.85F + 0.15F * Mth.sin(age * 1.3F))));
                    float calm = entity.isDeadOrDying() ? 0 : entity.bloomed() ? 0.42F + 0.14F * Mth.sin(age * 0.12F) : 0;
                    for (int i = 0; i < CLIMB.length; i++) {
                        float glow = Math.max(calm * (0.8F + 0.2F * Mth.sin(age * 0.2F - i * 0.7F)), charge(entity, partial, i));
                        if (glow <= 0.02F) continue;
                        for (String bone : CLIMB[i]) model.render(pose, buffers.getBuffer(PLATES), getParentModel().pose(), model.bone(bone), 0xF00000, OverlayTexture.NO_OVERLAY, shade(glow));
                    }
                }
            });
        }
        private static int shade(float level) { int v = (int) (255 * Mth.clamp(level, 0, 1)); return 0xFF000000 | v << 16 | v << 8 | v; }
        /** How lit the {@code step}th plate is by the ray: each catches the light a moment after the one below it, the gem last. */
        private static float charge(LushfiendEntity entity, float partial, int step) {
            if (entity.cast() != LushfiendEntity.EMERALD) return entity.cast() == LushfiendEntity.BLOOM ? Mth.clamp((entity.castTicks() + partial - 26) / 6, 0, 1) * Mth.clamp((52 - entity.castTicks() - partial) / 20, 0, 1) : 0;
            float t = entity.castTicks() + partial;
            return Mth.clamp((t - 5 - step * 2) / 5, 0, 1) * Mth.clamp((LushfiendEntity.RAY_END_TICK + 14 - t) / 14, 0, 1);
        }

        static void animate(LushfiendEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
            float partial = age - entity.tickCount;
            if (entity.isDeadOrDying()) { model.apply(pose, "death", BossDeath.progress(entity, partial) * model.length("death"), 1); return; }
            String acting = entity.acting();
            if (acting != null) model.apply(pose, acting, (entity.actingTicks() + partial) / 20F, 1);
            float calm = acting != null ? 1 - entity.acting(partial) : 1 - entity.acting(partial), air = entity.falling(partial) * calm, move = entity.pace(partial);
            float landing = (age - entity.landStarted) / 20F + 0.1F, landed = landing < model.length("land") ? calm * (1 - air) * (1 - move * Mth.clamp((landing - 0.55F) / 0.35F, 0, 1)) : 0;
            if (air > 0) model.apply(pose, "fall", Math.min(model.length("fall"), age / 20F), air);
            if (landed > 0) model.apply(pose, "land", landing, landed);
            float ground = calm * (1 - air) * (1 - landed);
            move *= ground;
            float gait = entity.gait(partial), stride = entity.stride(partial);   // the feet are where the distance he has covered puts them
            model.apply(pose, "walk", stride * model.length("walk"), move * (1 - gait));
            model.apply(pose, "run", stride * model.length("run"), move * gait);
            model.apply(pose, "idle", age / 20F, ground - move * 0.75F);
            float petals = entity.petals(partial), free = entity.cast() == LushfiendEntity.SPORES || entity.cast() == LushfiendEntity.BLOOM ? calm : 1;
            if (petals < 1) model.apply(pose, "flower_closed", 0, (1 - petals) * free);
            if (petals > 1) model.apply(pose, "flower_open", 0, (petals - 1) * free);
            if (entity.isBurnt()) model.apply(pose, "scorched", 0, 0.8F);
            float growth = entity.growth(partial);
            if (growth < 1) for (int i = 1; i <= 7; i++) pose.scale(model.bone("placa" + i), growth, growth, growth);
            if (entity.hurtTime > 0) {   // he flinches
                float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.1F;
                pose.rotate(model.bone("pescoco_1"), -flinch, 0, 0); pose.rotate(model.bone("cabeca"), -flinch, flinch * 0.7F, 0);
            }
            if (entity.attack() == LushfiendEntity.BITE) {   // his whole neck bends down, or up, to whatever he is biting
                float reach = Mth.sin(Mth.clamp((entity.actingTicks() + partial - 3) / 15, 0, 1) * Mth.PI) * Mth.clamp(headPitch, -20, 40) * Mth.DEG_TO_RAD;
                pose.rotate(model.bone("tronco"), reach * 0.3F, 0, 0); pose.rotate(model.bone("pescoco_1"), reach * 0.4F, 0, 0);
            }
            float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * calm / 3, pitch = Mth.clamp(headPitch, -40, 40) * Mth.DEG_TO_RAD * calm / 3;
            for (String bone : new String[]{"pescoco_1", "pescoco_2", "cabeca"}) pose.rotate(model.bone(bone), pitch, yaw, 0);
            Vec3 aim = entity.ray.at(partial);
            if (aim != null) MOUTH.point(entity, LushfiendEntity.SCALE, model, pose, entity.ray, aim, partial);
        }
        @Override protected void scale(LushfiendEntity entity, PoseStack pose, float partial) { pose.scale(LushfiendEntity.SCALE, LushfiendEntity.SCALE, LushfiendEntity.SCALE); }
        @Override protected float getFlipDegrees(LushfiendEntity entity) { return 0; }
        @Override public ResourceLocation getTextureLocation(LushfiendEntity entity) { return entity.isBurnt() ? BURNT : SKIN; }
        @Override protected float getShadowRadius(LushfiendEntity entity) { return entity.swimming() ? 0 : super.getShadowRadius(entity); }
        @Override public void render(LushfiendEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            super.render(entity, yaw, partial, pose, buffers, light);
            if (entity.firingRay()) ray(entity, partial, pose, buffers);
        }
        /** The ray: a white-hot thread inside green light that comes up his throat, with two strands winding round it and a flare where it strikes. */
        private static void ray(LushfiendEntity entity, float partial, PoseStack pose, MultiBufferSource buffers) {
            Vec3 aim = entity.ray.at(partial), throat = entity.ray.throat == null ? entity.pointAt("boca", partial) : entity.ray.throat;
            if (aim == null) return;
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            float age = entity.tickCount + partial, t = entity.castTicks() + partial, open = Mth.clamp((t - LushfiendEntity.RAY_START) / 4, 0, 1) * Mth.clamp((LushfiendEntity.RAY_END_TICK - t) / 5, 0, 1), beat = open * (0.93F + 0.07F * Mth.sin(age * 1.9F));
            Vec3 here = entity.getPosition(partial), from = ElectroniteEffects.transform(matrix, throat.subtract(here)), to = ElectroniteEffects.transform(matrix, entity.rayEnd(throat, aim).subtract(here));
            ElectroniteEffects.mouthRay(vertices, from, to, age, open, 1.2, EMERALD);
            ElectroniteEffects.sphere(vertices, to, matrix, 0.85 * beat, 120, 255, 100, 110); ElectroniteEffects.sphere(vertices, to, matrix, 0.45 * beat, 240, 255, 230, 190);
        }
        @Override public boolean shouldRender(LushfiendEntity entity, Frustum frustum, double x, double y, double z) {
            return entity.firingRay() || frustum.isVisible(entity.getBoundingBox().inflate(6, 4, 6)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }

    // --- What he brings out of the ground: one model, drawn a root bone at a time ---
    private static BbModel growth() { return BbModel.get(GROWTH_MODEL); }
    /** Feet on the origin, front the way {@code yaw} faces, upright, {@code scale} times its size. */
    private static void stand(PoseStack pose, float yaw, float scale) { pose.mulPose(Axis.YP.rotationDegrees(180 - yaw)); pose.scale(scale, scale, scale); }
    /** From blocks, y up, to the model's own axes. */
    private static void model(PoseStack pose) { pose.scale(-1, -1, 1); pose.translate(0, -1.5F, 0); }
    private static void draw(BbModel model, BbModel.Pose pose, String bone, PoseStack stack, MultiBufferSource buffers, int light) {
        model.render(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(GROWTH)), pose, model.bone(bone), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
    }
    private static float ease(float x) { x = Mth.clamp(x, 0, 1); return x * x; }

    public static class Hand extends EntityRenderer<LushHandEntity> {
        private static final float SCALE = 2, HEIGHT = 46 / 16F * SCALE;
        public Hand(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(LushHandEntity hand, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            BbModel model = growth(); BbModel.Pose pose = model.newPose();
            float t = hand.tickCount + partial, life = hand.lifetime(), strike = LushHandEntity.STRIKE, pitch = 0, curl = 0, spread = 0, scale = SCALE, forward = 0, down = 0.35F;
            float quick = hand.action() == LushHandEntity.SPROUT ? LushHandEntity.SPROUT_HIT : LushHandEntity.RISE;
            float rise = t < quick ? hand.action() == LushHandEntity.SPROUT ? ease(t / quick) : 1 - ease(1 - t / quick) : t > life - LushHandEntity.SINK ? Math.max(0, (life - t) / LushHandEntity.SINK) : 1;
            switch (hand.action()) {
                case LushHandEntity.PUNCH -> { curl = 1; pitch = t < strike ? -18 + 95 * ease((t - LushHandEntity.RISE) / (strike - LushHandEntity.RISE)) : 77 * Math.max(0, 1 - (t - strike) / 8); }   // cocked, then driven forward and pulled back
                case LushHandEntity.SMASH, LushHandEntity.BREAK -> {   // rears back, then falls flat, palm first
                    float slam = hand.action() == LushHandEntity.SMASH ? strike + 4 : strike;
                    pitch = t < slam - 4 ? -25 * Mth.clamp((t - LushHandEntity.RISE) / 4, 0, 1) : t < slam ? -25 + 115 * ease((t - (slam - 4)) / 4) : 90 * Math.max(0, 1 - (t - slam - 4) / 6);
                    spread = 0.16F;
                }
                case LushHandEntity.CLAP -> {   // drawn back, thrown together, held a moment and let go
                    float hit = LushHandEntity.CLAP_HIT, far = (float) LushHandEntity.CLAP_APART - 0.5F;
                    scale = 2.6F; down = 2.4F; spread = 0.12F; curl = t < hit ? -0.08F : 0;
                    forward = t < hit - 5 ? -0.9F * Mth.clamp((t - LushHandEntity.RISE) / 4, 0, 1) : t < hit ? -0.9F + (far + 0.9F) * ease((t - hit + 5) / 5) : far - (t > hit + 6 ? 0.8F * ease((t - hit - 6) / 8) : 0);
                    pitch = t < hit - 5 ? -10 * Mth.clamp((t - LushHandEntity.RISE) / 4, 0, 1) : t < hit ? -10 + 10 * ease((t - hit + 5) / 5) : 0;
                }
                case LushHandEntity.SPROUT -> { curl = 1; scale = 1.7F; pitch = 0; }
                default -> {   // grab: open wide while rising, snap shut on the victim, hold, let go
                    float release = strike + LushHandEntity.GRAB_HOLD;
                    curl = t < strike ? -0.15F : t < strike + 3 ? -0.15F + 0.95F * (t - strike) / 3 : t < release ? 0.8F + 0.04F * Mth.sin(t * 0.63F) : Math.max(-0.15F, 0.8F - (t - release) / 4);
                    pitch = 12; spread = t < strike ? 0.2F : 0.05F;
                }
            }
            for (int k = 1; k <= 3; k++) { pose.rotate(model.bone("dedo" + k + "a"), curl * 1.45F, 0, (k - 2) * spread); pose.rotate(model.bone("dedo" + k + "b"), curl * 1.6F, 0, 0); }
            pose.rotate(model.bone("polegara"), curl * 0.9F, 0, -curl * 0.35F); pose.rotate(model.bone("polegarb"), curl * 1.1F, 0, -curl * 0.5F);
            stack.pushPose();
            stack.mulPose(Axis.YP.rotationDegrees(180 - hand.getYRot()));
            stack.translate(0, (rise - 1) * HEIGHT * scale / SCALE - down, -forward);
            stack.mulPose(Axis.XP.rotationDegrees(-pitch));
            stack.scale(scale, scale, scale); model(stack);
            draw(model, pose, "mao", stack, buffers, light);
            stack.popPose();
        }
        @Override public boolean shouldRender(LushHandEntity entity, Frustum frustum, double x, double y, double z) { return true; }
        @Override public ResourceLocation getTextureLocation(LushHandEntity entity) { return GROWTH; }
    }

    public static class Growth extends EntityRenderer<LushGrowthEntity> {
        public Growth(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(LushGrowthEntity growth, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            BbModel model = growth(); BbModel.Pose pose = model.newPose();
            float t = growth.tickCount + partial, risen = growth.risen(partial), out = 1 - ease(1 - risen), struck = growth.tickCount - growth.struckAt + partial, wobble = struck < 8 ? Mth.sin(struck * 2.4F) * (1 - struck / 8) * 0.22F : 0, turn = Mth.rotLerp(partial, growth.yRotO, growth.getYRot());
            stack.pushPose();
            switch (growth.kind()) {
                case LushGrowthEntity.PLANT -> {
                    float b = growth.tickCount - growth.biteStarted + partial, open = 0.22F + 0.06F * Mth.sin(t * 0.13F), lunge = 0;
                    if (b < LushGrowthEntity.BITE_TICKS) {   // draws back with its jaws wide, darts forward, snaps them shut
                        float at = LushGrowthEntity.BITE_AT;
                        open = b < at - 1 ? Mth.lerp(b / (at - 1), open, 0.95F) : b < at ? 0.95F * (at - b) : Math.min(open, (b - at - 3) * 0.05F);
                        lunge = b < at - 2 ? -0.35F * b / (at - 2) : b < at ? Mth.lerp((b - at + 2) / 2, -0.35F, 1) : 1 - ease((b - at) / (LushGrowthEntity.BITE_TICKS - at));
                    }
                    float sway = Mth.sin(t * 0.09F) * 0.05F;
                    pose.rotate(model.bone("caule1"), lunge * 0.55F + sway, 0, sway + wobble); pose.rotate(model.bone("caule2"), lunge * 0.4F - 0.12F, 0, sway + wobble); pose.rotate(model.bone("caule3"), lunge * 0.2F + 0.12F, 0, wobble); pose.rotate(model.bone("cabeca"), -lunge * 0.85F + 0.05F, Mth.sin(t * 0.07F) * 0.12F, 0);
                    pose.rotate(model.bone("queixo"), Math.max(0, open) * 0.75F, 0, 0); pose.rotate(model.bone("cima"), -Math.max(0, open) * 0.6F, 0, 0);
                    stand(stack, turn, 1.3F * out); model(stack); draw(model, pose, "planta", stack, buffers, light);
                }
                case LushGrowthEntity.PLATE -> {
                    float f = Math.min(1, t / LushGrowthEntity.FLIGHT);
                    if (f < 1) { Vec3 from = growth.origin().subtract(growth.getPosition(partial)); stack.translate(from.x * (1 - f), from.y * (1 - f) + Math.sin(Math.PI * f) * 3.5, from.z * (1 - f)); }
                    else stack.translate(0, (risen - 1) * 2.4, 0);
                    stand(stack, turn, LushfiendEntity.SCALE); if (f < 1) stack.mulPose(Axis.XP.rotationDegrees(360 * 2 * f)); stack.mulPose(Axis.ZP.rotation(wobble));
                    model(stack); draw(model, pose, "placa", stack, buffers, light);
                }
                case LushGrowthEntity.FENCE -> { stand(stack, turn, 1); stack.mulPose(Axis.XP.rotation(wobble + Mth.sin(t * 0.08F) * 0.03F)); stack.scale(growth.span() / 1.5F, 1.35F * out, 1); model(stack); draw(model, pose, "cerca", stack, buffers, light); }
                case LushGrowthEntity.SPIKE -> { stack.translate(0, (out - 1) * 2.8, 0); stand(stack, turn, 1.55F); model(stack); draw(model, pose, "espinho", stack, buffers, light); }
                case LushGrowthEntity.ROOT -> {
                    var seat = growth.seat(); float wide = seat == null ? 1 : Mth.clamp((seat.getBbWidth() + 0.35F) / 0.95F, 0.9F, 3), tall = seat == null ? 1 : Mth.clamp(seat.getBbHeight() / 1.8F, 0.6F, 3), beat = 0.05F * Mth.sin(t * 0.63F);
                    for (int k = 1; k <= 6; k++) { double a = Math.toRadians(60 * k + 12); pose.rotate(model.bone("raiz" + k), (float) (Math.cos(a) * ((1 - out) * -0.9F + beat)), 0, (float) (Math.sin(a) * ((1 - out) * 0.9F - beat)) + wobble * 0.5F); }
                    stand(stack, turn, 1); stack.scale(wide, 1.3F * tall * out, wide); model(stack); draw(model, pose, "raiz", stack, buffers, light);
                }
                default -> {
                    var seat = growth.seat();
                    if (seat != null && !seat.isInvisible()) {
                        // its petals open above everything the creature has under them, on a stem as long as that takes
                        HeadSeat.Seat at = HeadSeat.of(seat, partial, 1.25, 0.35, 2.2);
                        float size = (float) at.size() * out, foot = (float) at.base() - 0.03F * size, bloom = (float) at.clear() + (0.09F + 0.02F * Mth.sin(t * 0.11F)) * size - 0.19F * size;   // the petals droop to 3 of the model's pixels over its origin
                        growth.worn = new Vec3(at.x(), at.clear(), at.z());
                        Vec3 to = seat.getPosition(partial).add(at.x(), 0, at.z()).subtract(growth.getPosition(partial));
                        stack.translate(to.x, to.y, to.z);
                        stack.pushPose(); stack.translate(0, foot, 0); stand(stack, turn, 1); stack.scale(size, Math.max(0.01F, (bloom + 0.28F * size - foot) * 2), size); model(stack); draw(model, pose, "broto_caule", stack, buffers, light); stack.popPose();
                        pose.rotate(model.bone("broto"), Mth.sin(t * 0.15F) * 0.05F, 0, Mth.cos(t * 0.13F) * 0.05F + Mth.clamp(wobble, -0.05F, 0.05F));
                        stack.translate(0, bloom, 0); stand(stack, turn, size); model(stack); draw(model, pose, "broto", stack, buffers, light);
                    }
                }
            }
            stack.popPose();
        }
        @Override public boolean shouldRender(LushGrowthEntity entity, Frustum frustum, double x, double y, double z) { return entity.kind() == LushGrowthEntity.PLATE && entity.tickCount < LushGrowthEntity.FLIGHT || frustum.isVisible(entity.getBoundingBox().inflate(1.5)); }
        @Override public ResourceLocation getTextureLocation(LushGrowthEntity entity) { return GROWTH; }
    }

    // --- Vine ---
    /** A thick vine drawn as a tapering tube along a curve from its root to whatever it is reaching for or holding, with leaves on it. */
    public static class Vine extends EntityRenderer<LushVineEntity> {
        private static final int SEGMENTS = 18, SIDES = 6;
        public Vine(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(LushVineEntity vine, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float t = vine.tickCount + partial, life = vine.lifetime(), latch = vine.latchTick(), extension;
            Vec3 here = vine.getPosition(partial), base = new Vec3(0, 0.1, 0), reach;
            Entity target = vine.tipTarget();
            boolean swing = vine.mode() == LushVineEntity.SWING;
            if (swing) {   // the other end is in his right hand
                reach = target instanceof LushfiendEntity boss ? boss.pointAt("mao_d", partial).add(0, 0.4, 0).subtract(here) : base.add(0, -4, 0);
                extension = 1; base = reach.lerp(base, Math.min(1, t / 4));   // it flies out of his hand to where it holds
                if (target != null) light = Math.max(light, entityRenderDispatcher.getPackedLightCoords(target, partial));
            } else {
                reach = target == null ? base.add(Mth.sin(t * 0.2F) * 1.5, 4.5, Mth.cos(t * 0.17F) * 1.5) : target.getPosition(partial).add(0, target.getBbHeight() / 2, 0).subtract(here);
                extension = Math.min(Math.min(1, t / latch), Math.max(0, (life - t) / 6));
            }
            Vec3 tip = base.lerp(reach, extension), sway = new Vec3(Mth.sin(t * 0.3F), 0, Mth.cos(t * 0.25F)).scale(swing ? 0.15 : 0.8), control = base.lerp(tip, 0.5).add(0, swing ? 0 : 2.5, 0).add(sway);
            VertexConsumer vertices = buffers.getBuffer(RenderType.debugQuads()); Matrix4f matrix = pose.last().pose();
            float brightness = 0.25F + 0.75F * Math.max(LightTexture.block(light), LightTexture.sky(light)) / 15F;
            Vec3 previous = base; Vec3[] previousRing = ring(base, control.subtract(base).normalize(), 0.3);
            for (int s = 1; s <= SEGMENTS; s++) {
                float u = s / (float) SEGMENTS;
                Vec3 point = base.scale((1 - u) * (1 - u)).add(control.scale(2 * u * (1 - u))).add(tip.scale(u * u)), way = point.subtract(previous).normalize();
                Vec3[] current = ring(point, way, 0.3 - 0.15 * u);
                for (int i = 0; i < SIDES; i++) {   // two strands, a light one and a dark one, twisted round each other, lit from above
                    int j = (i + 1) % SIDES; float shade = brightness * (0.72F + 0.28F * (float) current[i].add(current[j]).scale(0.5).subtract(point).normalize().y);
                    boolean dark = (i + s) % 3 == 0; int r = (int) ((dark ? 38 : 60) * shade), g = (int) ((dark ? 58 : 88) * shade), b = (int) ((dark ? 24 : 36) * shade);
                    vertex(vertices, matrix, previousRing[i], r, g, b); vertex(vertices, matrix, current[i], r, g, b); vertex(vertices, matrix, current[j], r, g, b); vertex(vertices, matrix, previousRing[j], r, g, b);
                }
                if (s % 2 == 0 && s < SEGMENTS) {   // a leaf to one side and then to the other, now and then a petal
                    Vec3 out = current[s % 4 == 0 ? 0 : 3].subtract(point).normalize(), across = out.cross(way).scale(0.13), stem = point.add(out.scale(0.15)), end = stem.add(out.scale(0.42)).add(way.scale(0.2)), belly = stem.lerp(end, 0.5);
                    boolean petal = s % 6 == 0; int lr = (int) ((petal ? 212 : 96) * brightness), lg = (int) ((petal ? 88 : 142) * brightness), lb = (int) ((petal ? 196 : 46) * brightness);
                    vertex(vertices, matrix, stem, lr, lg, lb); vertex(vertices, matrix, belly.add(across), lr, lg, lb); vertex(vertices, matrix, end, lr, lg, lb); vertex(vertices, matrix, belly.subtract(across), lr, lg, lb);
                    vertex(vertices, matrix, belly.subtract(across), lr, lg, lb); vertex(vertices, matrix, end, lr, lg, lb); vertex(vertices, matrix, belly.add(across), lr, lg, lb); vertex(vertices, matrix, stem, lr, lg, lb);
                }
                previous = point; previousRing = current;
            }
        }
        private static Vec3[] ring(Vec3 center, Vec3 direction, double radius) {
            Vec3 side = Math.abs(direction.y) > 0.9 ? new Vec3(1, 0, 0) : direction.cross(new Vec3(0, 1, 0)).normalize(), up = direction.cross(side).normalize();
            Vec3[] points = new Vec3[SIDES];
            for (int i = 0; i < SIDES; i++) { double angle = i * Math.PI * 2 / SIDES; points[i] = center.add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius)); }
            return points;
        }
        private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 p, int r, int g, int b) { vertices.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, 255); }
        @Override public boolean shouldRender(LushVineEntity entity, Frustum frustum, double x, double y, double z) { return true; }
        @Override public ResourceLocation getTextureLocation(LushVineEntity entity) { return GROWTH; }
    }

    // --- Rock ---
    /** The torn-out terrain: a rough ball of the very blocks it was made of, or just a few of them for a splinter. */
    public static class Rock extends EntityRenderer<LushRockEntity> {
        private static final int[][] CHUNK = ball(3, 11.6), SHARD = {{0, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, 0, -1}};
        private static int[][] ball(int r, double most) {
            List<int[]> cells = new ArrayList<>();
            for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++) { int d = x * x + y * y + z * z; if (d <= most - Math.floorMod(x * 5 + y * 3 + z * 7, 4) && d > 3) cells.add(new int[]{x, y, z}); }
            return cells.toArray(new int[0][]);
        }
        public Rock(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(LushRockEntity rock, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            var blocks = Minecraft.getInstance().getBlockRenderer();
            float t = rock.tickCount + partial, scale = rock.isShard() ? 0.42F : rock.size() / 3.3F;
            LushfiendEntity holder = rock.isHeld() ? rock.holder() : null;
            stack.pushPose();
            if (holder != null) { Vec3 at = holder.rockHold(partial, rock.size()).subtract(rock.getPosition(partial)); stack.translate(at.x, at.y, at.z); stack.mulPose(Axis.YP.rotationDegrees(-holder.yBodyRot)); }
            else { stack.mulPose(Axis.YP.rotationDegrees(rock.getId() * 77)); stack.mulPose(Axis.XP.rotationDegrees(t * (rock.isShard() ? 31 : 11))); stack.mulPose(Axis.ZP.rotationDegrees(t * 7)); }
            stack.scale(scale, scale, scale);
            for (int[] c : rock.isShard() ? SHARD : CHUNK) {
                stack.pushPose(); stack.translate(c[0] - 0.5F, c[1] - 0.5F, c[2] - 0.5F);
                blocks.renderSingleBlock(rock.state(Math.floorMod(c[0] * 7 + c[1] * 13 + c[2] * 5, 3)), stack, buffers, light, OverlayTexture.NO_OVERLAY);
                stack.popPose();
            }
            stack.popPose();
        }
        @Override public ResourceLocation getTextureLocation(LushRockEntity entity) { return GROWTH; }
        @Override public boolean shouldRender(LushRockEntity entity, Frustum frustum, double x, double y, double z) { return true; }
    }

    // --- Living Carpet ---
    /** The wave: seven columns of moss over the ground's own stone, rolling one after another, with petals on the crest. */
    public static class Wave extends EntityRenderer<LushWaveEntity> {
        private static final float[] DEPTH = {-0.95F, 0, 0.9F}, CREST = {0.45F, 1.15F, 0.6F};
        public Wave(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(LushWaveEntity wave, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            var blocks = Minecraft.getInstance().getBlockRenderer();
            float t = wave.tickCount + partial, swell = wave.swell(partial);
            stack.pushPose(); stack.mulPose(Axis.YP.rotationDegrees(180 - wave.getYRot()));
            for (int i = -3; i <= 3; i++) for (int row = 0; row < 3; row++) {
                float edge = 1 - Math.abs(i) * 0.1F, high = swell * edge * (CREST[row] + 0.16F * Mth.sin(i * 1.7F + t * 0.9F + row)), late = Mth.sin(i * 2.3F) * 0.2F;
                BlockState look = row == 0 ? wave.stone() : Blocks.MOSS_BLOCK.defaultBlockState();   // the front breaks the stone, the moss rides behind
                stack.pushPose(); stack.translate(i, high - 0.5F, DEPTH[row] + late); stack.mulPose(Axis.XP.rotationDegrees((row - 1) * 24 + 8 * Mth.sin(t + i))); stack.mulPose(Axis.ZP.rotationDegrees(7 * Mth.sin(i * 3.1F + t * 0.5F)));
                stack.translate(-0.5F, -0.5F, -0.5F); blocks.renderSingleBlock(look, stack, buffers, light, OverlayTexture.NO_OVERLAY);
                if (row == 1 && Math.floorMod(i, 2) == 1) { stack.translate(0, 1, 0); blocks.renderSingleBlock(Blocks.PINK_TULIP.defaultBlockState(), stack, buffers, light, OverlayTexture.NO_OVERLAY); }
                stack.popPose();
            }
            stack.popPose();
        }
        @Override public ResourceLocation getTextureLocation(LushWaveEntity entity) { return GROWTH; }
        @Override public boolean shouldRender(LushWaveEntity entity, Frustum frustum, double x, double y, double z) { return frustum.isVisible(entity.getBoundingBox().inflate(4)); }
    }
}
