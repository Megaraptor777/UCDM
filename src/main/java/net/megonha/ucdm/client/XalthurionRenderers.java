package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.XalAvatarEntity;
import net.megonha.ucdm.entity.XalWorkEntity;
import net.megonha.ucdm.entity.XalthurionEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Xal'thurion, with the animations of his own model (Recursos/xalthurion/construir_modelo.py), his six eyes and their lids, the tattoos
 * that light up from his paws to his horns before he bursts, the rays of his palms, the thread to a mind he has taken and the chains of
 * the elders; what his skills leave in the world, and his human faces (Recursos/xalthurion/gerar_obras.py).
 */
public final class XalthurionRenderers {
    private XalthurionRenderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/xalthurion.json"), XAL = texture("xalthurion"), METAL = texture("xal_metal"), STAR = texture("xal_star"),
            SIGIL = texture("xal_sigil"), WEIGHT = texture("xal_weight"), PIT = texture("xal_pit"), ICE = texture("xal_ice"), SHADOW = texture("xal_shadow"), MAN = texture("xal_man");
    private static final RenderType EYES = RenderType.eyes(texture("xalthurion_eyes")), TATTOOS = RenderType.eyes(texture("xalthurion_tattoos")), ECHO = RenderType.entityTranslucentEmissive(texture("xal_echo")), CRACKS = RenderType.eyes(texture("xal_man_cracks"));
    /** On the model as Blockbench has it, on his right side: each pair of eyes, the horn that holds a mind, and the palms. */
    private static final float[] EYE_UP = {106.79F, 102.77F, 98.74F};
    private static final String[] HANDS = {"mao_d", "mao_e", "maob_d", "maob_e"}, LIDS = {"palpebra1_d", "palpebra1_e", "palpebra2_d", "palpebra2_e", "palpebra3_d", "palpebra3_e"}, NECK = {"pescoco", "cabeca"};
    private static final Vector3f[] PALMS = {new Vector3f(34.56F, 60.1F, -15.48F), new Vector3f(-34.56F, 60.1F, -15.48F), new Vector3f(23.06F, 56.24F, -12.64F), new Vector3f(-23.06F, 56.24F, -12.64F)};
    private static int shade(float level) { int v = (int) (255 * Mth.clamp(level, 0, 1)); return 0xFF000000 | v << 16 | v << 8 | v; }
    private static int alpha(float level) { return (int) (255 * Mth.clamp(level, 0, 1)) << 24 | 0xFFFFFF; }
    private static float smooth(float u) { u = Mth.clamp(u, 0, 1); return u * u * (3 - 2 * u); }

    public static class Boss extends MobRenderer<XalthurionEntity, BbEntityModel<XalthurionEntity>> {
        /** Where his right horn and his palms are on this frame, for the thread and the rays. */
        private Vector3f horn;
        private final Vector3f[] palms = new Vector3f[4];
        /** How high each bone is, from 0 at the paws to 1 at the horns: the order in which the tattoos light up. */
        private float[] heights;
        public Boss(EntityRendererProvider.Context context) {
            super(context, new BbEntityModel<>(MODEL, Boss::animate), 2.6F);
            addLayer(new RenderLayer<>(this) {
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, XalthurionEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                    glow(pose, buffers, getParentModel().model(), getParentModel().pose(), entity, partial, age);
                }
            });
        }
        private static Vector3f spot(PoseStack stack, BbModel model, BbModel.Pose posed, String bone, float x, float y, float z) {
            stack.pushPose(); model.transformTo(stack, posed, model.bone(bone), x, y, z); Vector3f at = stack.last().pose().transformPosition(new Vector3f()); stack.popPose(); return at;
        }
        private void glow(PoseStack pose, MultiBufferSource buffers, BbModel model, BbModel.Pose posed, XalthurionEntity entity, float partial, float age) {
            float t = entity.castTicks() + partial, life = entity.isDeadOrDying() ? 1 - BossDeath.progress(entity, partial, XalthurionEntity.DEATH_TICKS) * 1.2F : 1; int cast = entity.cast();
            float eyes = life * (cast == XalthurionEntity.DEATH_RAY ? 1 : cast == XalthurionEntity.STUNNED ? 0.3F + 0.25F * Mth.sin(age * 0.9F) : 0.75F + 0.15F * Mth.sin(age * 0.15F));
            if (eyes > 0.02F) model.renderOnly(pose, buffers.getBuffer(EYES), posed, model.bone("cabeca"), 0xF00000, OverlayTexture.NO_OVERLAY, shade(eyes));
            if (heights == null) {
                heights = new float[model.size()]; BbModel.Pose rest = model.newPose(); float top = 0;
                for (int i = 0; i < heights.length; i++) { heights[i] = 24 - model.place(rest, i).y; top = Math.max(top, heights[i]); }
                for (int i = 0; i < heights.length; i++) heights[i] /= top;
            }
            boolean blast = cast == XalthurionEntity.BLAST; float idle = entity.isUnbound() ? life * (0.22F + 0.14F * Mth.sin(age * 0.18F)) : 0;
            if (blast || idle > 0.02F) {
                VertexConsumer vertices = buffers.getBuffer(TATTOOS);
                for (int i = 0; i < heights.length; i++) {   // they fill from the paws up: once the horns are reached, he bursts
                    float level = idle;
                    if (blast) level = Math.max(level, t < XalthurionEntity.BLAST_AT ? Mth.clamp((t / XalthurionEntity.BLAST_AT * 1.12F - heights[i]) / 0.12F, 0, 1) * (0.85F + 0.15F * Mth.sin(age * (0.5F + t * 0.03F))) : 1 - (t - XalthurionEntity.BLAST_AT) / 7);
                    if (level > 0.02F) model.renderOnly(pose, vertices, posed, i, 0xF00000, OverlayTexture.NO_OVERLAY, shade(level));
                }
            }
            for (int i = 0; i < 6; i++) { Vector3f at = spot(pose, model, posed, "cabeca", i % 2 == 0 ? 4.17F : -4.17F, EYE_UP[i / 2], -20.95F); ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.EYE + i, new Vec3(at)); }
            Vector3f[] horns = {spot(pose, model, posed, "chifre_d", 23.4F, 117.1F, -15), spot(pose, model, posed, "chifre_e", -23.4F, 117.1F, -15)}; horn = horns[0];
            for (int i = 0; i < XalthurionEntity.TELE_TARGETS; i++) ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.TELEKINESIS_ANCHOR + i, new Vec3(horns[i % 2]));
            for (int i = 0; i < 4; i++) { palms[i] = spot(pose, model, posed, HANDS[i], PALMS[i].x, PALMS[i].y, PALMS[i].z); ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.PALM + i, new Vec3(palms[i])); }
        }
        private static final String[] ARMS = {"braco_d", "bracob_e", "braco_e", "bracob_d"};
        /** That weight for every bone, less what the arms at work take away from it. */
        private static float[] share(float[] arms, float weight, BbModel model) {
            float[] all = new float[model.size()]; for (int i = 0; i < all.length; i++) all[i] = arms == null ? weight : weight * arms[i]; return all;
        }
        static void animate(XalthurionEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
            float partial = age - entity.tickCount;
            for (int i = 0; i < 6; i++) lid(model, pose, i, entity.isDeadOrDying() ? smooth(BossDeath.progress(entity, partial, XalthurionEntity.DEATH_TICKS) * 3 - 0.3F * i) : entity.lid(i, partial));
            if (entity.isDeadOrDying()) { model.apply(pose, "death", BossDeath.progress(entity, partial, XalthurionEntity.DEATH_TICKS) * model.length("death"), 1); return; }
            String acting = entity.acting(); float busy = acting == null ? 0 : 1, calm = 1 - Math.max(busy, entity.acting(partial));
            if (acting != null) model.apply(pose, acting, (entity.actingTicks() + partial) / 20F, 1);
            float air = entity.falling(partial) * calm, ground = calm * (1 - air), move = entity.pace(partial) * ground, turn = entity.turning(partial) * ground * (1 - entity.pace(partial));
            float gait = entity.gait(partial), stride = entity.stride(partial); stride -= Mth.floor(stride);   // the paws are where the distance he has covered puts them
            // Opening his way, one arm after another leaves the stride for a swipe while the legs keep going.
            float[] out = new float[4], arms = null;
            for (int i = 0; i < 4; i++) {
                float swipe = (age - entity.clearStarted[i]) / 20F, length = model.length(XalthurionEntity.CLEAR_CLIPS[i]);
                if (swipe < 0 || swipe >= length) continue;
                out[i] = calm * Mth.clamp(Math.min(swipe / 0.08F, (length - swipe) / 0.16F), 0, 1);
                float[] arm = model.limb(ARMS[i], 1 - out[i], 1); if (arms == null) arms = arm; else for (int b = 0; b < arm.length; b++) arms[b] *= arm[b];
                model.apply(pose, XalthurionEntity.CLEAR_CLIPS[i], swipe, model.limb("bacia", out[i], 0));
            }
            if (air > 0) model.apply(pose, "fall", age / 20F, air);
            model.apply(pose, "walk", stride * model.length("walk"), share(arms, move * Math.max(0, 1 - gait), model));
            model.apply(pose, "trot", stride * model.length("trot"), share(arms, move * (1 - Math.abs(gait - 1)), model));
            model.apply(pose, "run", stride * model.length("run"), share(arms, move * Math.max(0, gait - 1), model));
            float turned = entity.turned(partial); turned -= Mth.floor(turned);
            model.apply(pose, "turn", turned * model.length("turn"), share(arms, turn, model));
            model.apply(pose, "idle", age / 20F, share(arms, ground - Math.max(move, turn) * 0.8F, model));
            if (entity.hurtTime > 0) model.apply(pose, "flinch", (10 - entity.hurtTime + partial) / 20F, 1);
            float look = Math.max(calm, entity.cast() == XalthurionEntity.DEATH_RAY || entity.cast() == XalthurionEntity.CONTROL ? 0.8F : 0), yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * look / 2, pitch = Mth.clamp(headPitch, -35, 40) * Mth.DEG_TO_RAD * look / 2;
            for (String bone : NECK) pose.rotate(model.bone(bone), pitch, yaw, 0);
        }
        @Override protected void scale(XalthurionEntity entity, PoseStack pose, float partial) {
            pose.translate(0, sink(entity, partial), 0);
            pose.scale(XalthurionEntity.SCALE, XalthurionEntity.SCALE, XalthurionEntity.SCALE);
        }
        /** How far the chains have dragged him under, once he is dead. */
        private static float sink(XalthurionEntity entity, float partial) {
            if (!entity.isDeadOrDying()) return 0;
            float u = Mth.clamp((BossDeath.ticks(entity) + partial - XalthurionEntity.DEATH_SINKS) / (XalthurionEntity.DEATH_TICKS - 4F - XalthurionEntity.DEATH_SINKS), 0, 1); return 9.5F * u * u;
        }
        @Override public ResourceLocation getTextureLocation(XalthurionEntity entity) { return XAL; }
        @Override protected float getFlipDegrees(XalthurionEntity entity) { return 0; }
        @Override protected float getShadowRadius(XalthurionEntity entity) { return entity.vanished() || entity.isDeadOrDying() ? 0 : super.getShadowRadius(entity); }
        @Override public void render(XalthurionEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            horn = null; if (entity.vanished()) return;
            super.render(entity, yaw, partial, pose, buffers, light);
            if (entity.isDeadOrDying()) { grave(entity, partial, pose, buffers, light); return; }
            float t = entity.castTicks() + partial;
            if (entity.cast() == XalthurionEntity.CHAINED && t < XalthurionEntity.CHAINS_BREAK) chains(entity, partial, pose, buffers, light, smooth(t / XalthurionEntity.CHAINS_PULL), 0);
            if (horn == null) return;
            Matrix4f matrix = pose.last().pose(); float age = entity.tickCount + partial; Vec3 here = entity.getPosition(partial);
            if (entity.cast() == XalthurionEntity.PALMS && t >= XalthurionEntity.PALMS_START && t <= XalthurionEntity.PALMS_END) {
                VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
                for (int i = 0; i < 4; i++) {
                    Vec3[] ray = entity.palmRay(i, partial); Vec3 palm = new Vec3(palms[i]), bend = ElectroniteEffects.transform(matrix, ray[1].subtract(here)), end = ElectroniteEffects.transform(matrix, ray[2].subtract(here));
                    ElectroniteEffects.deathRay(vertices, palm, bend, age); if (bend.distanceToSqr(end) > 0.01) ElectroniteEffects.deathRay(vertices, bend, end, age);
                    ElectroniteEffects.sphere(vertices, palm, matrix, 0.5 + 0.06 * Mth.sin(age * 1.7F), 255, 205, 40, 110); ElectroniteEffects.sphere(vertices, bend, matrix, 0.42, 255, 205, 40, 120);
                }
            } else if (entity.cast() == XalthurionEntity.PALMS && t > 8 && t < XalthurionEntity.PALMS_START) {   // the light gathers in his palms
                VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); float full = smooth((t - 8) / (XalthurionEntity.PALMS_START - 8F));
                for (Vector3f palm : palms) { ElectroniteEffects.sphere(vertices, new Vec3(palm), matrix, 0.5 * full, 255, 205, 40, 120); ElectroniteEffects.sphere(vertices, new Vec3(palm), matrix, 0.3 * full, 20, 14, 6, 230); }
            }
            Entity puppet = entity.puppet();
            if (puppet != null) {   // the thread: from his horn to the head he pulls by it
                VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Vec3 from = new Vec3(horn), to = ElectroniteEffects.transform(matrix, puppet.getPosition(partial).subtract(here).add(0, puppet.getBbHeight() * 0.95, 0)), last = from;
                Vec3 down = ElectroniteEffects.transformDirection(matrix, new Vec3(0, -1, 0));
                for (int i = 1; i <= 18; i++) {
                    double u = i / 18.0; Vec3 at = from.lerp(to, u).add(down.scale(Math.sin(u * Math.PI) * (0.8 + 0.25 * Mth.sin(age * 0.35F)) + 0.12 * Math.sin(u * 14 - age * 0.9)));
                    ElectroniteEffects.tube(vertices, last, at, 0.1, 255, 190, 30, 70); ElectroniteEffects.tube(vertices, last, at, 0.035, 255, 232, 130, 240); last = at;
                }
                for (int k = 0; k < 4; k++) { double u = (age * 0.03 + k / 4.0) % 1; ElectroniteEffects.sphere(vertices, from.lerp(to, u).add(down.scale(Math.sin(u * Math.PI) * 0.8)), matrix, 0.13, 255, 235, 150, 230); }
            }
        }
        /** The pit to the Sixth Dimension opens under him, and the chains pull him down into it. */
        private static void grave(XalthurionEntity entity, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float t = BossDeath.ticks(entity) + partial, open = smooth((t - 30) / 30) * (1 - smooth((t - 110) / 10));
            if (open > 0.02F) decal(entity, PIT, 7.8 * open, entity.yBodyRot, pose, buffers, 0xFFFFFFFF, partial, 0.035);
            chains(entity, partial, pose, buffers, light, smooth((t - 4) / 14), sink(entity, partial));
        }
        private static final String[] HELD = {"palma_d", "palma_e", "palmab_d", "palmab_e", "peito", "peito", "garupa", "garupa"};
        private static final double[][] ROOTS = {{5.4, 3}, {-5.4, 3}, {4.4, -1.4}, {-4.4, -1.4}, {2.4, 6}, {-2.4, 6}, {3.6, -4.4}, {-3.6, -4.4}};
        private static void chains(XalthurionEntity entity, float partial, PoseStack pose, MultiBufferSource buffers, int light, float grown, float sunk) {
            VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(METAL)); Vec3 here = entity.getPosition(partial); float yaw = -Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot) * Mth.DEG_TO_RAD;
            for (int i = 0; i < HELD.length; i++) {
                Vec3 root = new Vec3(-ROOTS[i][0], -0.4, ROOTS[i][1]).scale(1).yRot(yaw), to = entity.pointAt(HELD[i], partial).subtract(here).subtract(0, sunk, 0);
                if (sunk > 0) root = root.lerp(new Vec3(0, -9, 0), Math.min(1, sunk / 6));   // it is from down there that they pull
                chain(pose, vertices, root, root.lerp(to, grown), light);
            }
        }
        @Override public boolean shouldRender(XalthurionEntity entity, Frustum frustum, double x, double y, double z) {
            return entity.puppet() != null || entity.cast() == XalthurionEntity.PALMS || frustum.isVisible(entity.getBoundingBox().inflate(9, 4, 9)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }
    /** That eyelid, closed that much. */
    private static void lid(BbModel model, BbModel.Pose pose, int eye, float closed) { int bone = model.bone(LIDS[eye]); if (closed < 0.02F) pose.hide(bone, true); else { pose.hide(bone, false); pose.scale(bone, 1, closed, 1); } }

    // --- Geometry ---
    private static void corner(VertexConsumer vertices, PoseStack.Pose pose, double x, double y, double z, double u, double v, int color, int light, float nx, float ny, float nz) {
        vertices.addVertex(pose, (float) x, (float) y, (float) z).setColor(color).setUv((float) u, (float) v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
    /** A box of that tile (0 iron, 1 gold, 2 black wax, 3 page) of the metal texture. */
    private static void box(VertexConsumer v, PoseStack.Pose p, double x0, double y0, double z0, double x1, double y1, double z1, int tile, int light) {
        double a = tile / 4.0 + 0.002, b = (tile + 1) / 4.0 - 0.002; int c = 0xFFFFFFFF;
        corner(v, p, x0, y0, z0, a, 1, c, light, 0, 0, -1); corner(v, p, x0, y1, z0, a, 0, c, light, 0, 0, -1); corner(v, p, x1, y1, z0, b, 0, c, light, 0, 0, -1); corner(v, p, x1, y0, z0, b, 1, c, light, 0, 0, -1);
        corner(v, p, x1, y0, z1, a, 1, c, light, 0, 0, 1); corner(v, p, x1, y1, z1, a, 0, c, light, 0, 0, 1); corner(v, p, x0, y1, z1, b, 0, c, light, 0, 0, 1); corner(v, p, x0, y0, z1, b, 1, c, light, 0, 0, 1);
        corner(v, p, x0, y0, z1, a, 1, c, light, -1, 0, 0); corner(v, p, x0, y1, z1, a, 0, c, light, -1, 0, 0); corner(v, p, x0, y1, z0, b, 0, c, light, -1, 0, 0); corner(v, p, x0, y0, z0, b, 1, c, light, -1, 0, 0);
        corner(v, p, x1, y0, z0, a, 1, c, light, 1, 0, 0); corner(v, p, x1, y1, z0, a, 0, c, light, 1, 0, 0); corner(v, p, x1, y1, z1, b, 0, c, light, 1, 0, 0); corner(v, p, x1, y0, z1, b, 1, c, light, 1, 0, 0);
        corner(v, p, x0, y1, z0, a, 1, c, light, 0, 1, 0); corner(v, p, x0, y1, z1, a, 0, c, light, 0, 1, 0); corner(v, p, x1, y1, z1, b, 0, c, light, 0, 1, 0); corner(v, p, x1, y1, z0, b, 1, c, light, 0, 1, 0);
        corner(v, p, x0, y0, z1, a, 1, c, light, 0, -1, 0); corner(v, p, x0, y0, z0, a, 0, c, light, 0, -1, 0); corner(v, p, x1, y0, z0, b, 0, c, light, 0, -1, 0); corner(v, p, x1, y0, z1, b, 1, c, light, 0, -1, 0);
    }
    /** A chain of iron links, every other one turned a quarter and every fourth of gold. */
    private static void chain(PoseStack stack, VertexConsumer vertices, Vec3 from, Vec3 to, int light) {
        Vec3 way = to.subtract(from); double length = way.length(); if (length < 0.3) return;
        stack.pushPose(); stack.translate(from.x, from.y, from.z);
        stack.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f((float) (way.x / length), (float) (way.y / length), (float) (way.z / length))));
        double w = 0.26, h = 0.42, b = 0.12;
        for (int i = 0; i * 0.6 < length; i++) {
            stack.pushPose(); stack.translate(0, i * 0.6, 0); if (i % 2 == 1) stack.mulPose(Axis.YP.rotationDegrees(90));
            PoseStack.Pose p = stack.last(); int tile = i % 4 == 0 ? 1 : 0;
            box(vertices, p, -w, -h, -b / 2, -w + b, h, b / 2, tile, light); box(vertices, p, w - b, -h, -b / 2, w, h, b / 2, tile, light);
            box(vertices, p, -w + b, h - b, -b / 2, w - b, h, b / 2, tile, light); box(vertices, p, -w + b, -h, -b / 2, w - b, -h + b, b / 2, tile, light);
            stack.popPose();
        }
        stack.popPose();
    }
    /** The height of the ground round something, column by column, looked at again every half a second. */
    private static final class Ground { int at = -100, r = -1; BlockPos middle; float[] top; }
    private static final Map<Entity, Ground> GROUNDS = new WeakHashMap<>();
    private static Ground ground(Entity entity, int r) {
        Ground ground = GROUNDS.computeIfAbsent(entity, e -> new Ground());
        if (ground.r == r && entity.tickCount - ground.at < 10 && entity.blockPosition().equals(ground.middle)) return ground;
        ground.r = r; ground.at = entity.tickCount; ground.middle = entity.blockPosition(); ground.top = new float[(2 * r + 1) * (2 * r + 1)];
        var level = entity.level(); BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            float top = Float.NaN;
            for (int y = 3; y >= -7; y--) {
                pos.set(ground.middle.getX() + x, ground.middle.getY() + y, ground.middle.getZ() + z); BlockState state = level.getBlockState(pos); var shape = state.getCollisionShape(level, pos);
                if (!shape.isEmpty()) { if (y < 3) top = (float) (pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y)); break; }
            }
            ground.top[(x + r) * (2 * r + 1) + z + r] = top;
        }
        return ground;
    }
    /** A drawing laid over the ground, following it block by block: its top points where {@code yaw} looks. */
    private static void decal(Entity entity, ResourceLocation texture, double radius, float yaw, PoseStack stack, MultiBufferSource buffers, int color, float partial, double above) {
        int r = Mth.ceil(radius) + 1; Ground ground = ground(entity, r); Vec3 here = entity.getPosition(partial); double sin = Math.sin(yaw * Mth.DEG_TO_RAD), cos = Math.cos(yaw * Mth.DEG_TO_RAD);
        VertexConsumer v = buffers.getBuffer(RenderType.entityTranslucentEmissive(texture)); PoseStack.Pose p = stack.last();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            float top = ground.top[(x + r) * (2 * r + 1) + z + r]; if (Float.isNaN(top)) continue;
            double x0 = ground.middle.getX() + x - here.x, z0 = ground.middle.getZ() + z - here.z, y = top - here.y + above;
            if (Math.hypot(x0 + 0.5, z0 + 0.5) > radius + 0.72) continue;
            double a0 = x0, a1 = x0 + 1, b0 = z0, b1 = z0 + 1;
            double[][] c = {{a0, b0}, {a0, b1}, {a1, b1}, {a1, b0}}, uv = new double[4][2];
            for (int i = 0; i < 4; i++) { double right = -c[i][0] * cos - c[i][1] * sin, ahead = -c[i][0] * sin + c[i][1] * cos; uv[i][0] = Mth.clamp(0.5 + right / radius / 2, 0.002, 0.998); uv[i][1] = Mth.clamp(0.5 - ahead / radius / 2, 0.002, 0.998); }
            for (int i = 0; i < 4; i++) corner(v, p, c[i][0], y, c[i][1], uv[i][0], uv[i][1], color, LightTexture.FULL_BRIGHT, 0, 1, 0);
        }
    }

    // --- What his skills leave ---
    public static class Work extends EntityRenderer<XalWorkEntity> {
        private static final int[] SIGNS = {0xC9C2D8, 0xFFD668, 0xD01428, 0x9BE04A, 0x8FE6FF};
        public Work(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(XalWorkEntity work, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            float t = work.tickCount + partial, last = XalWorkEntity.LIFE[work.kind()] - t;
            stack.pushPose();
            switch (work.kind()) {
                case XalWorkEntity.ECHO -> {   // his golden silhouette, as he stood
                    BbModel model = BbModel.get(MODEL); BbModel.Pose pose = model.newPose(); model.apply(pose, "leap", 0, 1); for (int i = 0; i < 6; i++) lid(model, pose, i, 0);
                    float glow = Mth.clamp(t / 5, 0, 1) * Mth.clamp(last / 20, 0, 1) * (0.62F + 0.12F * Mth.sin(t * 0.3F));
                    stack.mulPose(Axis.YP.rotationDegrees(180 - work.getYRot())); stack.scale(-XalthurionEntity.SCALE, -XalthurionEntity.SCALE, XalthurionEntity.SCALE); stack.translate(0, -1.501F, 0);
                    model.render(stack, buffers.getBuffer(ECHO), pose, 0xF00000, OverlayTexture.NO_OVERLAY, (int) (255 * glow) << 24 | 0xFFFFFF);
                }
                case XalWorkEntity.STAR -> decal(work, STAR, work.size() * 1.2, work.getYRot(), stack, buffers, alpha(Math.min(t / 10, last / 10)), partial, 0.03);
                case XalWorkEntity.POINT -> {   // a black candle with a golden flame: put them all out
                    VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(METAL)); PoseStack.Pose p = stack.last(); float up = smooth(t / 8) * smooth(last / 8);
                    stack.scale(1, up, 1); box(v, stack.last(), -0.34, 0, -0.34, 0.34, 0.12, 0.34, 1, light); box(v, stack.last(), -0.2, 0.12, -0.2, 0.2, 0.72, 0.2, 2, light); box(v, stack.last(), -0.03, 0.72, -0.03, 0.03, 0.84, 0.03, 2, light);
                    VertexConsumer b = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f m = stack.last().pose(); double sway = 0.03 * Mth.sin(t * 0.8F);
                    for (int i = 0; i < 3; i++) { Vec3 at = ElectroniteEffects.transform(m, new Vec3(sway * i, 0.92 + i * 0.13, 0)); ElectroniteEffects.sphere(b, at, m, (0.17 - i * 0.05) * (1 + 0.1 * Mth.sin(t * 1.3F + i)), 255, 190 + i * 25, 40 + i * 60, 235); }
                    ElectroniteEffects.sphere(b, ElectroniteEffects.transform(m, new Vec3(0, 1, 0)), m, 0.5, 255, 190, 40, 40);
                }
                case XalWorkEntity.ROCK, XalWorkEntity.TREE -> {
                    var blocks = Minecraft.getInstance().getBlockRenderer(); BlockState made = work.made(), leaves = null; boolean tree = work.kind() == XalWorkEntity.TREE;
                    stack.translate(0, 1.2, 0); stack.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partial, work.yRotO, work.getYRot()))); if (tree) stack.mulPose(Axis.ZP.rotationDegrees(14 + 6 * Mth.sin(t * 0.1F))); else stack.mulPose(Axis.XP.rotationDegrees(t * 3));
                    stack.scale(0.8F, 0.8F, 0.8F);
                    if (tree) { ResourceLocation id = BuiltInRegistries.BLOCK.getKey(made.getBlock()); Block other = BuiltInRegistries.BLOCK.get(id.withPath(id.getPath().replace("stripped_", "").replace("_log", "_leaves").replace("_wood", "_leaves"))); leaves = (other == Blocks.AIR || other == made.getBlock() ? Blocks.OAK_LEAVES : other).defaultBlockState(); }
                    for (int x = -1; x <= 1; x++) for (int y = -1; y <= (tree ? 5 : 1); y++) for (int z = -1; z <= 1; z++) {
                        BlockState state = made;
                        if (tree) { boolean trunk = x == 0 && z == 0; if (!trunk && (y < 2 || y == 5 && x != 0 && z != 0)) continue; if (!trunk || y == 5) state = leaves; } else if (Math.abs(x) + Math.abs(y) + Math.abs(z) == 3) continue;
                        stack.pushPose(); stack.translate(x - 0.5F, y - 0.5F, z - 0.5F); blocks.renderSingleBlock(state, stack, buffers, light, OverlayTexture.NO_OVERLAY); stack.popPose();
                    }
                }
                case XalWorkEntity.WEIGHT -> {
                    decal(work, WEIGHT, work.size(), work.getYRot(), stack, buffers, alpha(Math.min(t / 6, last / 8) * (0.85F + 0.15F * Mth.sin(t * 0.8F))), partial, 0.03);
                    VertexConsumer v = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f m = stack.last().pose(); float level = Math.min(Mth.clamp(t / 8, 0, 1), Mth.clamp(last / 8, 0, 1)); double r = work.size();
                    for (int k = 0; k < 4; k++) {   // rings that come down one after another
                        double u = (t * 0.045 + k / 4.0) % 1, y = 6.5 * (1 - u * u); int a = (int) (150 * level * Math.sin(Math.PI * Math.min(1, u * 1.15 + 0.05)));
                        if (a > 4) for (int i = 0; i < 40; i++) { double a0 = i * Math.PI / 20, a1 = a0 + Math.PI / 20; Vec3 p = new Vec3(Math.cos(a0) * r, y, Math.sin(a0) * r), q = new Vec3(Math.cos(a1) * r, y, Math.sin(a1) * r), h = new Vec3(0, 0.3, 0);
                            ElectroniteEffects.quad(v, ElectroniteEffects.transform(m, p), ElectroniteEffects.transform(m, q), ElectroniteEffects.transform(m, q.add(h)), ElectroniteEffects.transform(m, p.add(h)), k % 2 == 0 ? 255 : 30, k % 2 == 0 ? 205 : 22, k % 2 == 0 ? 60 : 8, a); }
                    }
                }
                case XalWorkEntity.ICE -> {
                    if (t < XalWorkEntity.ICE_RISES + 3) { decal(work, ICE, work.size(), 0, stack, buffers, alpha(t / 5), partial, 0.03); }
                    if (t >= XalWorkEntity.ICE_RISES) {
                        var blocks = Minecraft.getInstance().getBlockRenderer(); float up = Math.min(Mth.clamp((t - XalWorkEntity.ICE_RISES) / 3, 0, 1), Mth.clamp(last / 10, 0, 1));
                        for (int i = 0; i < 9; i++) {
                            double a = i * 2.4 + work.getId(), r = i == 0 ? 0 : work.size() * (0.35 + 0.5 * (i % 3) / 2.0), tall = (i == 0 ? 1.45 : 1.05 - 0.08 * (i % 3)) * up; float lean = i == 0 ? 0 : 16;
                            stack.pushPose(); stack.translate(Math.cos(a) * r, -0.1, Math.sin(a) * r); stack.mulPose(Axis.of(new Vector3f((float) Math.sin(a), 0, (float) -Math.cos(a))).rotationDegrees(lean)); stack.mulPose(Axis.YP.rotationDegrees(i * 37));
                            float y = 0; for (int k = 0; k < 4; k++) { float w = 1.0F - k * 0.26F, h = (float) (1.15 * tall); stack.pushPose(); stack.translate(-w / 2, y, -w / 2); stack.scale(w, h, w); blocks.renderSingleBlock((k < 2 ? Blocks.PACKED_ICE : Blocks.BLUE_ICE).defaultBlockState(), stack, buffers, LightTexture.pack(Math.max(10, LightTexture.block(light)), LightTexture.sky(light)), OverlayTexture.NO_OVERLAY); stack.popPose(); y += h; }
                            stack.popPose();
                        }
                    }
                }
                case XalWorkEntity.SIGIL -> {
                    decal(work, SIGIL, work.size() * 1.2, work.getYRot(), stack, buffers, alpha(Math.min(t / 16, last / 14) * (0.9F + 0.1F * Mth.sin(t * 0.3F))), partial, 0.03);
                    VertexConsumer v = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f m = stack.last().pose(); Vec3 here = work.getPosition(partial);
                    for (int i = 0; i < 5; i++) {   // the point whose turn it is lights a pillar in its demon's colour
                        float into = t + 10 - (XalthurionEntity.SIGNS_FIRST + i * XalthurionEntity.SIGNS_EVERY) + 12, level = into < 12 ? into / 12 : 1 - (into - 12) / (i == 1 ? 38 : 16); if (level <= 0 || into < 0) continue;
                        Vec3 at = work.tip(i).subtract(here), foot = ElectroniteEffects.transform(m, at.add(0, -1, 0)), head = ElectroniteEffects.transform(m, at.add(0, 3 + 9 * level, 0)); int c = SIGNS[i], r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
                        ElectroniteEffects.tube(v, foot, head, 1.1 * level, r, g, b, (int) (80 * level)); ElectroniteEffects.tube(v, foot, head, 0.5 * level, r, g, b, (int) (150 * level)); if (i == 1) ElectroniteEffects.sphere(v, ElectroniteEffects.transform(m, at.add(0, 3, 0)), m, 0.7 * level, 255, 226, 120, 230);
                    }
                }
                case XalWorkEntity.PAGES -> {
                    VertexConsumer v = buffers.getBuffer(RenderType.entityCutoutNoCull(METAL));
                    for (int i = 0; i < 26; i++) {   // out of the book one by one, round and up, until they are gone
                        float own = t - i * 1.5F, u = own / 62; if (own < 0 || u > 1) continue;
                        double a = i * 2.4 + own * 0.16, r = 0.3 + 2.2 * Math.sin(Math.min(1, u * 1.4) * Math.PI / 2), y = 0.2 + u * u * 5 + 0.25 * Math.sin(own * 0.3 + i); float size = 0.24F * Math.min(1, own / 5) * Mth.clamp((1 - u) * 5, 0, 1);
                        stack.pushPose(); stack.translate(Math.cos(a) * r, y, Math.sin(a) * r); stack.mulPose(Axis.YP.rotation((float) -a)); stack.mulPose(Axis.XP.rotationDegrees(own * 11 + i * 40)); stack.mulPose(Axis.ZP.rotationDegrees(25 * Mth.sin(own * 0.4F)));
                        PoseStack.Pose p = stack.last(); double h = size * 1.35; corner(v, p, -size, -h, 0, 0.752, 1, -1, light, 0, 1, 0); corner(v, p, -size, h, 0, 0.752, 0, -1, light, 0, 1, 0); corner(v, p, size, h, 0, 0.998, 0, -1, light, 0, 1, 0); corner(v, p, size, -h, 0, 0.998, 1, -1, light, 0, 1, 0);
                        stack.popPose();
                    }
                }
                default -> { }
            }
            stack.popPose();
        }
        @Override public boolean shouldRender(XalWorkEntity entity, Frustum frustum, double x, double y, double z) { return frustum.isVisible(entity.getBoundingBox().inflate(Math.max(5, entity.size() * 1.3))); }
        @Override public ResourceLocation getTextureLocation(XalWorkEntity entity) { return METAL; }
    }

    // --- His human faces ---
    public static class Avatar extends MobRenderer<XalAvatarEntity, EntityModel<XalAvatarEntity>> {
        private static final ResourceLocation VILLAGER = ResourceLocation.withDefaultNamespace("textures/entity/villager/villager.png"), PLAINS = ResourceLocation.withDefaultNamespace("textures/entity/villager/type/plains.png");
        private static final ResourceLocation[] TRADES = {trade("farmer"), trade("librarian"), trade("mason"), trade("shepherd"), trade("fletcher"), trade("toolsmith")};
        private static ResourceLocation trade(String name) { return ResourceLocation.withDefaultNamespace("textures/entity/villager/profession/" + name + ".png"); }
        private final EntityModel<XalAvatarEntity> villager; private final PlayerModel<XalAvatarEntity> man;
        public Avatar(EntityRendererProvider.Context context) {
            super(context, new VillagerModel<>(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F); villager = model; man = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false);
            addLayer(new RenderLayer<>(this) {
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, XalAvatarEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                    if (entity.isMan()) {   // he comes apart, and what shines through is not blood
                        float strain = entity.strain(partial); if (strain > 0.02F) man.renderToBuffer(pose, buffers.getBuffer(CRACKS), 0xF00000, OverlayTexture.NO_OVERLAY, shade(strain * (0.8F + 0.2F * Mth.sin(age * 1.5F)))); return;
                    }
                    villager.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PLAINS)), light, OverlayTexture.NO_OVERLAY, -1);
                    villager.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TRADES[Math.floorMod(entity.getId(), TRADES.length)])), light, OverlayTexture.NO_OVERLAY, -1);
                }
            });
        }
        @Override public ResourceLocation getTextureLocation(XalAvatarEntity entity) { return entity.isMan() ? MAN : VILLAGER; }
        @Override protected void scale(XalAvatarEntity entity, PoseStack pose, float partial) { pose.scale(0.9375F, 0.9375F, 0.9375F); }
        @Override protected float getShadowRadius(XalAvatarEntity entity) { return entity.isTrue() || entity.isMan() ? 0 : super.getShadowRadius(entity); }
        @Override public void render(XalAvatarEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            model = entity.isMan() ? man : villager;
            float strain = entity.isMan() ? entity.strain(partial) : 0;
            pose.pushPose(); if (strain > 0) { double shake = strain * 0.05; pose.translate(shake * Mth.sin((entity.tickCount + partial) * 2.9F), 0, shake * Mth.cos((entity.tickCount + partial) * 3.7F)); pose.scale(1 + strain * 0.12F, 1 + strain * 0.05F, 1 + strain * 0.12F); }
            super.render(entity, yaw, partial, pose, buffers, light); pose.popPose();
            if (!entity.isTrue() && !entity.isMan()) return;
            // the shadow he casts is his own: horns and all
            float length = entity.isMan() ? 2.2F + 2.2F * strain : 2.2F, half = length * 0.32F; VertexConsumer v = buffers.getBuffer(RenderType.entityTranslucent(SHADOW));
            pose.pushPose(); pose.mulPose(Axis.YP.rotationDegrees(-35)); PoseStack.Pose p = pose.last(); double y = 0.02; int c = 0xFFFFFFFF;
            corner(v, p, -half, y, 0.1, 0, 1, c, light, 0, 1, 0); corner(v, p, half, y, 0.1, 1, 1, c, light, 0, 1, 0); corner(v, p, half, y, 0.1 - length, 1, 0, c, light, 0, 1, 0); corner(v, p, -half, y, 0.1 - length, 0, 0, c, light, 0, 1, 0);
            pose.popPose();
        }
    }
}
