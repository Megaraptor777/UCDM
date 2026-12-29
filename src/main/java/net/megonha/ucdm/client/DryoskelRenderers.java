package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.DryoskelEntity;
import net.megonha.ucdm.entity.DryoskelGrowthEntity;
import net.megonha.ucdm.entity.DryoskelSwarmEntity;
import net.megonha.ucdm.entity.DryoskelTrunkEntity;
import net.megonha.ucdm.entity.DryoskelVineEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Dryoskel, with the animations of his own model (Recursos/dryoskel/exportar_modelo.py): the eyes of his hood and of his four knots,
 * his heart, the scythe that is only there while it cuts, the leaves he bursts into, the roots he drinks through and the tree in his
 * arms. Then what he plants in the world (Recursos/dryoskel/gerar_obras.py), his thorny vines, and the sheen of controlled monsters:
 * green for his, golden for King Lurker's children.
 */
public final class DryoskelRenderers {
    private DryoskelRenderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    static ResourceLocation model(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/" + name + ".json"); }
    private static final ResourceLocation TEXTURE = texture("dryoskel"); static final ResourceLocation WORKS = texture("dryoskel_works");
    private static final RenderType GLOW = RenderType.eyes(texture("dryoskel_glow")), HEART = RenderType.eyes(texture("dryoskel_heart"));
    private static int shade(float level) { int v = (int) (255 * Mth.clamp(level, 0, 1)); return 0xFF000000 | v << 16 | v << 8 | v; }

    public static class Boss extends MobRenderer<DryoskelEntity, BbEntityModel<DryoskelEntity>> {
        /** Where Blockbench has the middle of his left palm, on the model at rest. */
        private static final float PALM_X = -22.96F, PALM_Y = 24.72F, PALM_Z = -6.33F;
        public Boss(EntityRendererProvider.Context context) {
            super(context, new BbEntityModel<>(model("dryoskel"), Boss::animate), 1.5F);
            addLayer(new RenderLayer<>(this) {
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, DryoskelEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                    BbModel model = getParentModel().model(); BbModel.Pose posed = getParentModel().pose();
                    float life = entity.isDeadOrDying() ? 1 - BossDeath.progress(entity, partial) : 0.88F + 0.12F * Mth.sin(age * 0.2F);
                    if (!entity.isDisguised() || entity.blinksOpen()) model.render(pose, buffers.getBuffer(GLOW), posed, 0xF00000, OverlayTexture.NO_OVERLAY, shade(life));
                    float beat = entity.isDisguised() ? 0.12F : 0.45F + 0.3F * Math.max(0, Mth.sin(age * 0.25F)) + 0.25F * entity.leafy(partial);
                    model.render(pose, buffers.getBuffer(HEART), posed, 0xF00000, OverlayTexture.NO_OVERLAY, shade("skill_scythe".equals(entity.acting()) ? life : beat * life));
                    Matrix4f layer = new Matrix4f(pose.last().pose()).invert(); Vector3f[] palms = new Vector3f[2];
                    for (boolean right : new boolean[]{true, false}) {   // where the palms are on this frame: the jets, the vine and the tree are held there
                        pose.pushPose(); model.transformTo(pose, posed, model.bone(right ? "mao_d" : "mao_e"), right ? -PALM_X : PALM_X, PALM_Y, PALM_Z);
                        Vector3f point = pose.last().pose().transformPosition(new Vector3f());
                        ElectroniteEffects.anchor(entity.getId(), right ? ElectroniteArcPayload.RIGHT_HAND : ElectroniteArcPayload.LEFT_HAND, new Vec3(point.x, point.y, point.z));
                        palms[right ? 1 : 0] = layer.transformPosition(point); pose.popPose();
                    }
                    BlockState log = entity.heldLog();
                    if (log != null) {   // along the line between both palms, the crown past the right one
                        Vector3f along = new Vector3f(palms[1]).sub(palms[0]).normalize(); float size = 1 / DryoskelEntity.SCALE;
                        pose.pushPose(); pose.translate(palms[0].x, palms[0].y, palms[0].z); pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), along)); pose.scale(size, size, size);
                        timber(pose, buffers, light, log, entity.heldLeaf()); pose.popPose();
                    }
                }
            });
        }
        /** The tick each sweep of the Harvest ends at. */
        private static int sweepOver(int sweep) { return 33 + 20 * sweep; }
        static void animate(DryoskelEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
            float partial = age - entity.tickCount; String acting = entity.isDeadOrDying() ? "death" : entity.acting();
            if (!"skill_scythe".equals(acting)) { pose.scale(model.bone("foice"), 0, 0, 0); pose.scale(model.bone("foice_raiz"), 0, 0, 0); }
            else {   // the blade that will cut stays whole and the other one draws in, from as soon as the last sweep is over
                float t = entity.actingAge(partial); int sweep = entity.sweepAt((int) t); float shift = Mth.clamp(sweep == 0 ? (t - 6) / 4 : (t - sweepOver(sweep - 1)) / 4, 0, 1); boolean high = entity.highSweep(sweep), before = sweep > 0 && entity.highSweep(sweep - 1);
                for (boolean upper : new boolean[]{true, false}) { float now = high == upper ? 1 : 0.04F, was = sweep == 0 ? 1 : before == upper ? 1 : 0.04F, size = Mth.lerp(shift, was, now); pose.scale(model.bone(upper ? "fio_a" : "fio_b"), size, size, size); }
            }
            for (int i = 0; i < 4; i++) { float lid = entity.isDeadOrDying() ? BossDeath.progress(entity, partial) : entity.lid(i, partial); if (lid > 0) pose.scale(model.bone(DryoskelEntity.KNOTS[i]), 1, 1 - 0.92F * Math.min(1, lid), 1); }
            float leafy = entity.leafy(partial);
            if (leafy > 0) for (String side : new String[]{"_e", "_d"}) { float grown = 1 + leafy * (0.3F + 0.03F * Mth.sin(age * 0.15F)); pose.scale(model.bone("copa" + side), grown, grown, grown); pose.scale(model.bone("capa" + side), grown, 1 + leafy * 0.15F, grown); }
            if (entity.isDeadOrDying()) { model.apply(pose, "death", BossDeath.progress(entity, partial) * model.length("death"), 1); return; }
            float steps = entity.attack() != 0 && entity.dodgeKind() == 0 ? entity.pace(partial) * (1 - entity.falling(partial)) : 0;   // he walks into his blows: his legs go on under them
            if (acting != null && steps <= 0) model.apply(pose, acting, entity.actingAge(partial) / 20F, 1);
            else if (acting != null) model.apply(pose, acting, entity.actingAge(partial) / 20F, legs(model, 1, 1 - steps));
            float calm = 1 - entity.acting(partial), air = entity.falling(partial) * calm, move = entity.pace(partial);
            float landing = (age - entity.landStarted) / 20F + 0.1F, landed = landing < model.length("land") ? calm * (1 - air) * (1 - move * Mth.clamp((landing - 0.55F) / 0.35F, 0, 1)) : 0;
            if (air > 0) model.apply(pose, "fall", age / 20F, air);
            if (landed > 0) model.apply(pose, "land", landing, landed);
            float ground = calm * (1 - air) * (1 - landed);
            move *= ground;
            float gait = entity.gait(partial), stride = entity.stride(partial);   // the feet are where the distance he has covered puts them
            // Opening his way, one arm leaves the stride for a swipe while the legs keep going.
            String clip = entity.clearsLeft ? "clear_m" : "clear", arm = entity.clearsLeft ? "braco_e" : "braco_d";
            float swipe = (age - entity.clearStarted) / 20F, length = model.length(clip), out = swipe < 0 || swipe >= length ? 0 : calm * Mth.clamp(Math.min(swipe / 0.08F, (length - swipe) / 0.16F), 0, 1);
            model.apply(pose, "walk", stride * model.length("walk"), model.limb(arm, move * (1 - gait) * (1 - out), move * (1 - gait)));
            model.apply(pose, "run", stride * model.length("run"), model.limb(arm, move * gait * (1 - out), move * gait));
            model.apply(pose, "idle", age / 20F, model.limb(arm, (ground - move * 0.75F) * (1 - out), ground - move * 0.75F));
            if (out > 0) model.apply(pose, clip, swipe, model.limb("abdome", out, 0));
            if (entity.hurtTime > 0 && !entity.isDisguised()) {   // he flinches
                float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.07F;
                pose.rotate(model.bone("peito"), -flinch, 0, 0); pose.rotate(model.bone("cabeca"), -flinch, flinch * 0.7F, 0);
            }
            if (steps > 0) for (String step : new String[]{"walk", "run"}) model.apply(pose, step, stride * model.length(step), legs(model, 0, steps * entity.acting(partial) * ("run".equals(step) ? gait : 1 - gait)));
            float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * calm, pitch = Mth.clamp(headPitch, -35, 35) * Mth.DEG_TO_RAD * calm;
            pose.rotate(model.bone("pescoco"), pitch * 0.4F, yaw * 0.4F, 0); pose.rotate(model.bone("cabeca"), pitch * 0.5F, yaw * 0.5F, 0);
        }
        private static float[] legs(BbModel model, float body, float legs) { float[] left = model.limb("coxa_e", legs, body), right = model.limb("coxa_d", legs, body); for (int i = 0; i < left.length; i++) if (right[i] == legs) left[i] = legs; return left; }
        @Override protected void scale(DryoskelEntity entity, PoseStack pose, float partial) { pose.scale(DryoskelEntity.SCALE, DryoskelEntity.SCALE, DryoskelEntity.SCALE); }
        @Override public ResourceLocation getTextureLocation(DryoskelEntity entity) { return TEXTURE; }
        @Override protected float getFlipDegrees(DryoskelEntity entity) { return 0; }
        @Override protected float getShadowRadius(DryoskelEntity entity) { return entity.isEmerging() && entity.castTicks() < 80 ? 0 : super.getShadowRadius(entity); }
        @Override public void render(DryoskelEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            super.render(entity, yaw, partial, pose, buffers, light);
            float t = entity.castTicks() + partial, out = switch (entity.cast()) {
                case DryoskelEntity.ABSORB -> Math.min(Mth.clamp((t - 11) / 22, 0, 1), Mth.clamp((97 - t) / 14, 0, 1)) * 7.5F;
                case DryoskelEntity.ROOT_IN -> Mth.clamp((t - 6) / 18, 0, 1) * 4.2F; case DryoskelEntity.ROOTED -> 4.2F; case DryoskelEntity.ROOT_OUT -> Mth.clamp(1 - t / 12, 0, 1) * 4.2F; default -> 0;
            };
            if (out > 0.1F) spread(entity, partial, out, pose, buffers, light);
            float crown = entity.crown(partial);
            if (crown > 0 && !entity.isInvisible()) crown(entity, partial, crown, pose, buffers, light);
        }
        /** The crown he hides in as a tree: jungle leaves all round his head and chest, with a dark gap where his eyes blink; his hands stick out like boughs. */
        private static void crown(DryoskelEntity entity, float partial, float grown, PoseStack pose, MultiBufferSource buffers, int light) {
            BlockState leaf = Blocks.JUNGLE_LEAVES.defaultBlockState();
            pose.pushPose(); pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot)));
            for (int x = -3; x <= 3; x++) for (int y = 0; y <= 4; y++) for (int z = -1; z <= 3; z++) {
                if (!leafy(x, y, z) || leafy(x - 1, y, z) && leafy(x + 1, y, z) && leafy(x, y + 1, z) && leafy(x, y - 1, z) && leafy(x, y, z - 1) && leafy(x, y, z + 1)) continue;
                float size = Mth.clamp(grown * 1.8F - Mth.sqrt(x * x + (y - 1.5F) * (y - 1.5F) + z * z) * 0.2F, 0, 1);
                if (size > 0.02F) block(pose, buffers, light, leaf, x, 5.2F + y + (1 - size) / 2, z - 0.35F, size);
            }
            pose.popPose();
        }
        private static boolean leafy(int x, int y, int z) {
            if (x == 0 && y == 1 && z <= 0) return false;   // the gap he watches through
            double a = x / 3.3, b = (y - 1.8) / 2.6, c = (z - 0.8) / 2.5; return a * a + b * b + c * c <= 1;
        }
        /** The roots that leave his feet and crawl over the ground all around, as long as told, swelling with what they drink. */
        private static void spread(DryoskelEntity entity, float partial, float length, PoseStack pose, MultiBufferSource buffers, int light) {
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose(); float lit = lit(light), age = entity.tickCount + partial;
            for (int k = 0; k < 9; k++) {
                double angle = Math.toRadians(k * 40 + 11 * (k % 3) - Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot)), far = length * (0.78 + 0.11 * (k * 2 % 3)); Vec3 way = new Vec3(Math.sin(angle), 0, Math.cos(angle)), side = new Vec3(way.z, 0, -way.x), previous = null;
                for (int s = 0; s <= 14; s++) {
                    double u = s / 14.0, bend = Math.sin(u * 7 + k * 2.1) * 0.42 * u; Vec3 at = way.scale(0.7 + far * u).add(side.scale(bend)).add(0, 0.05 + 0.13 * Math.max(0, Math.sin(u * 11 + k)) * (1 - u), 0);
                    double pulse = entity.cast() == DryoskelEntity.ABSORB ? 0.05 * Math.max(0, Math.sin(u * 9 + age * 0.55 + k)) : 0; boolean sap = pulse > 0.035;
                    if (previous != null) band(vertices, matrix, previous, at, Mth.lerp(u, 0.24, 0.05) + pulse, (int) ((sap ? 92 : 68) * lit), (int) ((sap ? 150 : 47) * lit), (int) ((sap ? 50 : 32) * lit));
                    previous = at;
                }
            }
        }
        @Override public boolean shouldRender(DryoskelEntity entity, Frustum frustum, double x, double y, double z) { return frustum.isVisible(entity.getBoundingBox().inflate(7, 4, 7)) || super.shouldRender(entity, frustum, x, y, z); }
    }
    static float lit(int light) { return 0.35F + 0.65F * Math.max(LightTexture.block(light), LightTexture.sky(light)) / 15F; }

    // --- Torn tree ---
    /** The tree upright from the origin: its roots just under it, five logs and the crown. */
    private static void timber(PoseStack stack, MultiBufferSource buffers, int light, BlockState log, BlockState leaf) {
        block(stack, buffers, light, Blocks.MANGROVE_ROOTS.defaultBlockState(), 0, -1.9F, 0, 0.98F);
        for (int i = 0; i < 6; i++) block(stack, buffers, light, log, 0, i - 0.95F, 0, 1);
        for (int y = 0; y < 3; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            int far = Math.abs(x) + Math.abs(z); if (far == 0 && y == 0 || far == 2 && y == 2 || y == 0 && far == 2 && x == z) continue;
            block(stack, buffers, light, leaf, x, 4.0F + y, z, 1.02F);
        }
    }
    static void block(PoseStack stack, MultiBufferSource buffers, int light, BlockState state, float x, float y, float z, float size) {
        stack.pushPose(); stack.translate(x, y, z); stack.scale(size, size, size); stack.translate(-0.5F, 0, -0.5F);
        Minecraft mc = Minecraft.getInstance(); int tint = mc.getBlockColors().getColor(state, mc.level, mc.gameRenderer.getMainCamera().getBlockPosition(), 0);   // as green as the woods around
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(ItemBlockRenderTypes.getRenderType(state, false)), state, mc.getBlockRenderer().getBlockModel(state),
                (tint >> 16 & 255) / 255F, (tint >> 8 & 255) / 255F, (tint & 255) / 255F, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }
    public static class Trunk extends EntityRenderer<DryoskelTrunkEntity> {
        public Trunk(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(DryoskelTrunkEntity trunk, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            Vec3 way = trunk.getDeltaMovement(); float rise = (float) Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));   // a spear, crown first
            stack.pushPose(); stack.translate(0, 0.6, 0); stack.mulPose(Axis.YP.rotationDegrees(-trunk.getYRot())); stack.mulPose(Axis.XP.rotationDegrees(90 - rise)); stack.mulPose(Axis.YP.rotationDegrees((trunk.tickCount + partial) * 14)); stack.translate(0, -2.6, 0);
            timber(stack, buffers, light, trunk.log(), trunk.leaf()); stack.popPose();
        }
        @Override public boolean shouldRender(DryoskelTrunkEntity entity, Frustum frustum, double x, double y, double z) { return frustum.isVisible(entity.getBoundingBox().inflate(5)); }
        @Override public ResourceLocation getTextureLocation(DryoskelTrunkEntity entity) { return TEXTURE; }
    }

    // --- What he plants ---
    static void draw(BbModel model, String bone, @Nullable BbModel.Pose posed, PoseStack stack, MultiBufferSource buffers, int light) {
        stack.pushPose(); stack.scale(-1, -1, 1); stack.translate(0, -1.5F, 0);   // from blocks, y up, to the model's own axes
        model.render(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(WORKS)), posed == null ? model.newPose() : posed, model.bone(bone), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        stack.popPose();
    }
    public static class Growth extends EntityRenderer<DryoskelGrowthEntity> {
        public Growth(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(DryoskelGrowthEntity growth, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            BbModel model = BbModel.get(model("dryoskel_works")); float t = growth.tickCount + partial, out = growth.grown(partial), struck = t - growth.struckAt, shake = struck < 7 ? Mth.sin(struck * 3) * (1 - struck / 7) * 10 : 0;
            if (out <= 0.01F) return;
            stack.pushPose(); stack.mulPose(Axis.YP.rotationDegrees(180 - growth.getYRot()));
            switch (growth.kind()) {
                case DryoskelGrowthEntity.POD -> {   // it swells, beats, and shakes harder and harder before it opens
                    float late = Mth.clamp((t - DryoskelGrowthEntity.HATCH + 24) / 24, 0, 1), beat = Math.max(0, Mth.sin(t * (0.3F + late * 0.5F)));
                    stack.mulPose(Axis.ZP.rotationDegrees(shake + Mth.sin(t * 1.7F) * late * 5)); stack.scale(1.6F * (1 + 0.04F * beat), 1.6F * out, 1.6F * (1 + 0.04F * beat));
                    draw(model, "casulo", null, stack, buffers, light); if (late > 0 || beat > 0.6F) draw(model, "casulo_luz", null, stack, buffers, LightTexture.FULL_BRIGHT);
                }
                case DryoskelGrowthEntity.TRAP -> {
                    BbModel.Pose posed = model.newPose(); float shut = growth.shutAt < 0 ? 0 : Mth.clamp((t - growth.shutAt) / 3, 0, 1), chew = shut >= 1 ? Mth.sin(t * 0.6F) * 4 : 0, angle = (74 * shut + chew + (1 - shut) * 6) * Mth.DEG_TO_RAD, size = 0.62F + 0.38F * shut;
                    posed.rotate(model.bone("mand_a"), angle, 0, 0); posed.rotate(model.bone("mand_b"), -angle, 0, 0);
                    for (String jaw : new String[]{"mand_a", "mand_b"}) posed.scale(model.bone(jaw), size, size, size);
                    float open = (t + growth.getId() * 7) % 60 < 4 ? 0.1F : 1; posed.scale(model.bone("olhinho"), 1 - shut, (1 - shut) * open, 1 - shut);
                    stack.mulPose(Axis.ZP.rotationDegrees(shake)); stack.translate(0, -0.24F * (1 - shut) - 0.6F * (1 - out), 0); stack.scale(1.35F, 1.35F, 1.35F); draw(model, "planta", posed, stack, buffers, light);
                }
                case DryoskelGrowthEntity.ROOT -> { float beat = Math.max(0, Mth.sin(t * 0.3F)) * 0.04F; stack.mulPose(Axis.ZP.rotationDegrees(shake)); stack.translate(0, -3.4F * (1 - out), 0); stack.scale(1.6F * (1 + beat), 1.6F, 1.6F * (1 + beat)); draw(model, "raiz", null, stack, buffers, Math.max(light, LightTexture.pack(8, 0))); }
                case DryoskelGrowthEntity.SPROUT -> { LivingEntity prey = growth.prey(); float size = prey == null ? 1.1F : Math.max(1.1F, Math.max(prey.getBbHeight() / 1.75F, prey.getBbWidth() / 0.75F)); stack.mulPose(Axis.ZP.rotationDegrees(shake)); stack.scale(size * (1 + 0.03F * Mth.sin(t * 0.7F)), size * out, size * (1 + 0.03F * Mth.sin(t * 0.7F))); draw(model, "broto", null, stack, buffers, light); }
                default -> { stack.translate(0, 0.2, 0); stack.mulPose(Axis.XP.rotationDegrees(t * 28)); stack.scale(1.7F, 1.7F, 1.7F); draw(model, "semente", null, stack, buffers, light); }
            }
            stack.popPose();
        }
        @Override public boolean shouldRender(DryoskelGrowthEntity entity, Frustum frustum, double x, double y, double z) { return frustum.isVisible(entity.getBoundingBox().inflate(2.5)); }
        @Override public ResourceLocation getTextureLocation(DryoskelGrowthEntity entity) { return WORKS; }
    }
    public static class Swarm extends EntityRenderer<DryoskelSwarmEntity> {
        private static final int INSECTS = 9;
        public Swarm(EntityRendererProvider.Context context) { super(context); }
        private static Vec3 place(int i, float t) { return new Vec3(Math.sin(t * 0.23 + i * 2.4) * 0.75 + Math.sin(t * 0.61 + i) * 0.18, 0.4 + Math.sin(t * 0.31 + i * 1.7) * 0.5, Math.cos(t * 0.27 + i * 1.9) * 0.75 + Math.cos(t * 0.53 + i * 3) * 0.18); }
        @Override public void render(DryoskelSwarmEntity swarm, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            BbModel model = BbModel.get(model("dryoskel_works")); float t = swarm.tickCount + partial + swarm.getId() * 31, out = Mth.clamp((swarm.tickCount + partial) / 10, 0.2F, 1) * (swarm.scared() ? 1.7F : 1);
            for (int i = 0; i < INSECTS; i++) {
                Vec3 at = place(i, t).scale(out), way = place(i, t + 0.5F).subtract(place(i, t)); BbModel.Pose posed = model.newPose(); float flap = Mth.sin(t * 2.6F + i) * 0.75F;
                posed.rotate(model.bone("asa_e"), 0, 0, flap); posed.rotate(model.bone("asa_d"), 0, 0, -flap);
                stack.pushPose(); stack.translate(at.x, at.y, at.z); stack.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(Math.atan2(-way.x, -way.z)))); stack.scale(0.8F, 0.8F, 0.8F); draw(model, "inseto", posed, stack, buffers, light); stack.popPose();
            }
        }
        @Override public boolean shouldRender(DryoskelSwarmEntity entity, Frustum frustum, double x, double y, double z) { return frustum.isVisible(entity.getBoundingBox().inflate(2)); }
        @Override public ResourceLocation getTextureLocation(DryoskelSwarmEntity entity) { return WORKS; }
    }

    // --- Vine ---
    public static class Vine extends EntityRenderer<DryoskelVineEntity> {
        private static final int SEGMENTS = 20;
        public Vine(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(DryoskelVineEntity vine, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float t = vine.tickCount + partial, life = vine.lifetime(), cut = vine.cutAt() < 0 ? 0 : Mth.clamp((t - vine.cutAt()) / DryoskelVineEntity.FALL_TICKS, 0, 1), struck = t - vine.struckAt, jolt = struck < 6 ? Mth.sin(struck * 3) * (1 - struck / 6) * 0.35F : 0;
            if (t < DryoskelVineEntity.CRACK_TICKS) return;
            Vec3 here = vine.getPosition(partial);
            Entity target = vine.tipTarget();
            Vec3 reach = target == null ? new Vec3(Mth.sin(t * 0.2F) * 1.2, 3.5 * (1 - cut) + 0.2, Mth.cos(t * 0.17F) * 1.2)
                    : target.getPosition(partial).add(0, target.getBbHeight() * 0.5, 0).subtract(here);
            float grow = Math.min(Math.min(1, (t - DryoskelVineEntity.CRACK_TICKS) / (DryoskelVineEntity.REACH_TICKS - DryoskelVineEntity.CRACK_TICKS)), Math.max(0, (life - t) / DryoskelVineEntity.FALL_TICKS));
            float snap = vine.lashPulse(t);
            Vec3 tip = reach.scale(grow);
            // Rises from the ground first, then arcs over to the victim; a lash whips the bend out further, and once cut it falls limp.
            Vec3 control = new Vec3(0, (Math.max(2.5, tip.length() * 0.7) + snap * 2) * (1 - cut * 0.8), 0).add(Mth.sin(t * 0.3F) * 0.5 + jolt, 0, Mth.cos(t * 0.27F) * 0.5 - jolt);
            Vec3[] path = new Vec3[SEGMENTS + 1];
            for (int s = 0; s <= SEGMENTS; s++) {
                float u = s / (float) SEGMENTS;
                Vec3 point = control.scale(2 * u * (1 - u)).add(tip.scale(u * u));
                double writhe = Math.sin(u * 9 - t * 0.45) * 0.18 * Math.sin(Math.PI * u);
                path[s] = point.add(writhe, Math.cos(u * 7 - t * 0.4) * 0.08 * Math.sin(Math.PI * u), -writhe * 0.6);
            }
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose();
            float lit = 0.35F + 0.65F * Math.max(LightTexture.block(light), LightTexture.sky(light)) / 15F;
            Vec3 previous = null;
            for (int s = 0; s < path.length; s++) {
                double r = Mth.lerp(s / (double) SEGMENTS, 0.38, 0.1);
                if (previous != null) {
                    boolean leaf = s % 4 == 0;
                    band(vertices, matrix, previous, path[s], r, leaf ? (int) (70 * lit) : (int) (66 * lit), leaf ? (int) (120 * lit) : (int) (46 * lit), leaf ? (int) (36 * lit) : (int) (26 * lit));
                    if (s % 3 == 0) {   // a thorn sticking out of the vine
                        Vec3 dir = path[s].subtract(previous).normalize(), out = dir.cross(new Vec3(0, 1, 0));
                        if (out.lengthSqr() < 0.01) out = new Vec3(1, 0, 0);
                        out = out.normalize().yRot(s * 1.7F);
                        band(vertices, matrix, path[s], path[s].add(out.scale(r + 0.25)).add(dir.scale(0.1)), 0.05, (int) (40 * lit), (int) (28 * lit), (int) (14 * lit));
                    }
                }
                previous = path[s];
            }
        }
        @Override public ResourceLocation getTextureLocation(DryoskelVineEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(DryoskelVineEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) { return true; }
    }
    /** A six-sided segment of tube between two points. */
    static void band(VertexConsumer vertices, Matrix4f matrix, Vec3 a, Vec3 b, double radius, int r, int g, int bl) {
        Vec3 dir = b.subtract(a); if (dir.lengthSqr() < 1e-6) return; dir = dir.normalize();
        Vec3 x = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize(), y = dir.cross(x).normalize();
        for (int i = 0; i < 6; i++) {
            double a0 = i * Math.PI / 3, a1 = (i + 1) * Math.PI / 3;
            Vec3 o0 = x.scale(Math.cos(a0) * radius).add(y.scale(Math.sin(a0) * radius)), o1 = x.scale(Math.cos(a1) * radius).add(y.scale(Math.sin(a1) * radius));
            int shade = i < 3 ? 255 : 200;
            vertex(vertices, matrix, a.add(o0), r * shade / 255, g * shade / 255, bl * shade / 255);
            vertex(vertices, matrix, b.add(o0), r * shade / 255, g * shade / 255, bl * shade / 255);
            vertex(vertices, matrix, b.add(o1), r * shade / 255, g * shade / 255, bl * shade / 255);
            vertex(vertices, matrix, a.add(o1), r * shade / 255, g * shade / 255, bl * shade / 255);
        }
    }
    private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 p, int r, int g, int b) {
        vertices.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, 255);
    }

    // --- Controlled monsters ---
    /**
     * Monsters fighting for Dryoskel get a translucent green coat, King Lurker's children a golden one: their own model,
     * already posed for this frame, drawn again over itself with their texture tinted (only the renderer's own extra
     * scale, e.g. slime size, is not reproduced).
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void tintMinions(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity entity = event.getEntity();
        boolean dryoskel = entity.hasEffect(UCDM.DRYOSKEL_CONTROL);
        if (!dryoskel && !entity.hasEffect(UCDM.KING_LURKER_CONTROL) || !(event.getRenderer() instanceof LivingEntityRenderer renderer)) return;
        EntityModel model = renderer.getModel();
        PoseStack pose = event.getPoseStack();
        float partial = event.getPartialTick();
        pose.pushPose();
        float scale = entity.getScale();
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot)));
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501, 0);
        int pulse = (int) (70 + 30 * Math.sin((entity.tickCount + partial) * 0.15));
        ResourceLocation texture = renderer.getTextureLocation(entity);
        model.renderToBuffer(pose, event.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(texture)), event.getPackedLight(),
                OverlayTexture.NO_OVERLAY, pulse << 24 | (dryoskel ? 0x45FF30 : 0xFFC21E));
        pose.popPose();
    }
}
