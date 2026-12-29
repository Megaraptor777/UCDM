package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BloodPoolEntity;
import net.megonha.ucdm.entity.BloodSpearEntity;
import net.megonha.ucdm.entity.BloodSpikeEntity;
import net.megonha.ucdm.entity.BloodTentacleEntity;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.ScathraxEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Scathrax, with the animations of his own model (Recursos/scathrax/exportar_modelo.py), his glowing eyes, the heart that burns
 * between his open ribs and the blood all over him that burns in his frenzy; and the black-blood shapes he conjures, all drawn
 * as translucent geometry: pools spreading over floors, walls and ceilings, spikes erupting from them, spears with a dripping
 * trail, and writhing tentacles.
 */
public final class ScathraxRenderers {
    private ScathraxRenderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static final ResourceLocation TEXTURE = texture("scathrax");
    private static final RenderType GLOW = RenderType.eyes(texture("scathrax_glow")), HEART = RenderType.eyes(texture("scathrax_heart")), FURY = RenderType.eyes(texture("scathrax_fury"));
    private static int shade(float level) { int v = (int) (255 * Mth.clamp(level, 0, 1)); return 0xFF000000 | v << 16 | v << 8 | v; }

    public static class Boss extends MobRenderer<ScathraxEntity, BbEntityModel<ScathraxEntity>> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/scathrax.json"), Boss::animate), 1.2F);
            addLayer(new RenderLayer<>(this) {
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, ScathraxEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                    BbModel model = getParentModel().model(); BbModel.Pose posed = getParentModel().pose();
                    float life = entity.isDeadOrDying() ? 1 - BossDeath.progress(entity, partial) : 0.85F + 0.15F * Mth.sin(age * 0.2F), fury = entity.fury(partial) * life;
                    model.render(pose, buffers.getBuffer(GLOW), posed, model.bone("cabeca"), 0xF00000, OverlayTexture.NO_OVERLAY, shade(life));
                    float bare = bare(entity, partial) * life;
                    if (bare > 0.02F) model.render(pose, buffers.getBuffer(HEART), posed, model.bone("coracao"), 0xF00000, OverlayTexture.NO_OVERLAY, shade(bare * (0.7F + 0.3F * Math.max(0, Mth.sin(age * 0.52F)))));
                    if (fury > 0.02F) model.render(pose, buffers.getBuffer(FURY), posed, 0xF00000, OverlayTexture.NO_OVERLAY, shade(fury * (0.55F + 0.3F * Math.max(0, Mth.sin(age * 0.5F)))));
                    for (boolean right : new boolean[]{true, false}) {   // where the palms are on this frame, so the jets leave exactly from them
                        pose.pushPose(); model.transformTo(pose, posed, model.bone(right ? "mao_d" : "mao_e"), right ? 21 : -21, 37.6F, -3.6F); record(pose, entity.getId(), right ? ElectroniteArcPayload.RIGHT_HAND : ElectroniteArcPayload.LEFT_HAND); pose.popPose();
                    }
                    pose.pushPose(); model.transformTo(pose, posed, model.bone("coracao")); record(pose, entity.getId(), ElectroniteArcPayload.CHEST); pose.popPose();
                    float t = entity.castAge(partial);
                    if (entity.cast() == ScathraxEntity.DUEL || entity.cast() == ScathraxEntity.TOAST) {
                        pose.pushPose(); model.transformTo(pose, posed, model.bone("mao_d"), 21, 37.6F, -3.6F);
                        if (entity.cast() == ScathraxEntity.DUEL) ScathraxSpellRenderers.rapier(buffers.getBuffer(SlashRenderType.BLADE), pose.last().pose(), entity, t);
                        else { Vector3f palm = pose.last().pose().transformPosition(new Vector3f()); ScathraxSpellRenderers.chalice(buffers.getBuffer(SlashRenderType.BLADE), new Vec3(palm.x, palm.y, palm.z), Vec3.directionFromRotation(0, Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot)).scale(-1), entity, t); }
                        pose.popPose();
                    }
                }
            });
        }
        /** How bright the heart is: as his ribs open and close over it. */
        private static float bare(ScathraxEntity entity, float partial) {
            if (!entity.heartBare()) return 0;
            return Mth.clamp((entity.castAge(partial) - 6) / 8, 0, 1);
        }
        private static void record(PoseStack pose, int id, int anchor) {
            Vector3f point = pose.last().pose().transformPosition(new Vector3f());
            ElectroniteEffects.anchor(id, anchor, new Vec3(point.x, point.y, point.z));
        }
        static void animate(ScathraxEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
            float partial = age - entity.tickCount;
            if (entity.isDeadOrDying()) { model.apply(pose, "death", BossDeath.progress(entity, partial) * model.length("death"), 1); return; }
            String acting = entity.acting();
            float[] legs = null;   // he walks into his blows: his legs keep their stride while the rest of him strikes
            if (acting != null && entity.attack() != 0 && entity.pace(partial) > 0) {
                float walking = entity.pace(partial), gait = entity.gait(partial); legs = model.limb("coxa_e", walking, 0); float[] right = model.limb("coxa_d", walking, 0), rest = new float[legs.length], walk = new float[legs.length], run = new float[legs.length];
                for (int i = 0; i < legs.length; i++) { legs[i] += right[i]; rest[i] = 1 - legs[i]; walk[i] = legs[i] * (1 - gait); run[i] = legs[i] * gait; }
                model.apply(pose, acting, entity.actingAge(partial) / 20F, rest);
                model.apply(pose, "walk", entity.stride(partial) * model.length("walk"), walk); model.apply(pose, "run", entity.stride(partial) * model.length("run"), run);
            }
            if (acting != null && legs == null) model.apply(pose, acting, entity.actingAge(partial) / 20F, 1);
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
            if (entity.hurtTime > 0) {   // he flinches
                float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.08F;
                pose.rotate(model.bone("peito"), -flinch, 0, 0); pose.rotate(model.bone("cabeca"), -flinch, flinch * 0.7F, 0);
            }
            float yaw = Mth.clamp(headYaw, -70, 70) * Mth.DEG_TO_RAD * calm, pitch = Mth.clamp(headPitch, -40, 40) * Mth.DEG_TO_RAD * calm;
            pose.rotate(model.bone("pescoco"), pitch * 0.4F, yaw * 0.45F, 0); pose.rotate(model.bone("cabeca"), pitch * 0.5F, yaw * 0.55F, 0);
        }
        @Override public ResourceLocation getTextureLocation(ScathraxEntity entity) { return TEXTURE; }
        @Override protected float getFlipDegrees(ScathraxEntity entity) { return 0; }
        @Override public void render(ScathraxEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            if (entity.submerged()) return;
            int cast = entity.cast(), t = entity.castTicks(); boolean dive = cast == ScathraxEntity.PORTAL_DIVE;
            if (cast == ScathraxEntity.PORTAL || cast == ScathraxEntity.PORTAL_OUT && t < 20 || cast == ScathraxEntity.ARRIVE && t < 66 || dive && t < 18) {   // nothing of him is seen past the pool he goes through
                float mouth = entity.mouth() - (float) entity.getPosition(partial).y + pose.last().pose().m31();
                buffers = dive ? new ScathraxBlood.Between(buffers, -10000, mouth + 0.04F) : new ScathraxBlood.Between(buffers, mouth - 0.12F, 10000);
            }
            super.render(entity, yaw, partial, pose, buffers, light);
        }
        @Override public boolean shouldRender(ScathraxEntity entity, Frustum frustum, double x, double y, double z) { return frustum.isVisible(entity.getBoundingBox().inflate(5, 3, 5)) || super.shouldRender(entity, frustum, x, y, z); }
    }

    // --- Shared geometry helpers ---
    static float brightness(int light) { return 0.35F + 0.65F * Math.max(LightTexture.block(light), LightTexture.sky(light)) / 15F; }
    /** Two axes perpendicular to {@code normal}. */
    static Vec3[] basis(Vec3 normal) {
        Vec3 a = Math.abs(normal.y) > 0.9 ? new Vec3(1, 0, 0) : normal.cross(new Vec3(0, 1, 0)).normalize();
        return new Vec3[]{a, normal.cross(a).normalize()};
    }
    static Vec3[] ring(Vec3 center, Vec3 direction, double radius, int sides, double twist) {
        Vec3[] axes = basis(direction.normalize());
        Vec3[] points = new Vec3[sides];
        for (int i = 0; i < sides; i++) {
            double angle = twist + i * Math.PI * 2 / sides;
            points[i] = center.add(axes[0].scale(Math.cos(angle) * radius)).add(axes[1].scale(Math.sin(angle) * radius));
        }
        return points;
    }
    static void band(VertexConsumer vertices, Matrix4f matrix, Vec3[] a, Vec3[] b, int r, int g, int bl, int alpha) {
        for (int i = 0; i < a.length; i++) {
            int j = (i + 1) % a.length;
            vertex(vertices, matrix, a[i], r, g, bl, alpha); vertex(vertices, matrix, b[i], r, g, bl, alpha);
            vertex(vertices, matrix, b[j], r, g, bl, alpha); vertex(vertices, matrix, a[j], r, g, bl, alpha);
        }
    }
    static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 p, int r, int g, int b, int alpha) {
        vertices.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, alpha);
    }
    /** A tapering tube along a polyline: radius from {@code r0} at the start to {@code r1} at the end. */
    static void tube(VertexConsumer vertices, Matrix4f matrix, Vec3[] path, double r0, double r1, float light, int glowEvery) {
        Vec3[] previous = null;
        for (int s = 0; s < path.length; s++) {
            Vec3 dir = path[Math.min(path.length - 1, s + 1)].subtract(path[Math.max(0, s - 1)]);
            double u = s / (double) (path.length - 1);
            Vec3[] current = ring(path[s], dir, Mth.lerp(u, r0, r1), 6, 0);
            if (previous != null) {
                boolean sheen = glowEvery > 0 && s % glowEvery == 0;
                int r = sheen ? 150 : (int) (40 * light), g = sheen ? 10 : (int) (3 * light), b = sheen ? 24 : (int) (10 * light);
                band(vertices, matrix, previous, current, r, g, b, 245);
            }
            previous = current;
        }
    }

    // --- Pool ---
    public static class Pool extends EntityRenderer<BloodPoolEntity> {
        public Pool(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(BloodPoolEntity pool, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = pool.tickCount + partial, life = pool.life();
            float open = Math.min(1, age / 8F) * Math.min(1, Math.max(0, (life - age) / 10F));
            if (open <= 0) return;
            drawPool(pose, buffers, Vec3.atLowerCornerOf(pool.normal().getNormal()), pool.radius() * open, age, pool.getId() * 31L);
        }
        @Override public ResourceLocation getTextureLocation(BloodPoolEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(BloodPoolEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) { return true; }
    }
    /** A pool of black blood with a crimson rim and a glossy ripple, lying on the surface whose outward normal is given. */
    static void drawPool(PoseStack pose, MultiBufferSource buffers, Vec3 normal, double radius, float age, long seed) {
        {
            Vec3[] axes = basis(normal);
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose();
            int sides = 24;
            Vec3 center = normal.scale(0.03);
            Vec3[] edge = new Vec3[sides], inner = new Vec3[sides];
            for (int i = 0; i < sides; i++) {
                double angle = i * Math.PI * 2 / sides;
                double wobble = 1 + 0.18 * Math.sin(angle * 3 + seed) + 0.08 * Math.sin(angle * 7 + seed * 0.3) + 0.04 * Math.sin(age * 0.2 + angle * 5);
                Vec3 offset = axes[0].scale(Math.cos(angle)).add(axes[1].scale(Math.sin(angle)));
                edge[i] = center.add(offset.scale(radius * wobble));
                inner[i] = center.add(normal.scale(0.01)).add(offset.scale(radius * wobble * 0.72));
            }
            for (int i = 0; i < sides; i++) {   // crimson rim, black heart
                int j = (i + 1) % sides;
                vertex(vertices, matrix, inner[i], 70, 4, 14, 230); vertex(vertices, matrix, edge[i], 110, 8, 22, 200);
                vertex(vertices, matrix, edge[j], 110, 8, 22, 200); vertex(vertices, matrix, inner[j], 70, 4, 14, 230);
                Vec3 core = center.add(normal.scale(0.015));
                vertex(vertices, matrix, core, 6, 0, 2, 250); vertex(vertices, matrix, inner[i], 18, 0, 5, 245);
                vertex(vertices, matrix, inner[j], 18, 0, 5, 245); vertex(vertices, matrix, core, 6, 0, 2, 250);
            }
            double ripple = (age * 0.05) % 1;   // a glossy ring rippling outward
            Vec3[] wave = new Vec3[sides], wave2 = new Vec3[sides];
            for (int i = 0; i < sides; i++) {
                double angle = i * Math.PI * 2 / sides;
                Vec3 offset = axes[0].scale(Math.cos(angle)).add(axes[1].scale(Math.sin(angle)));
                wave[i] = center.add(normal.scale(0.02)).add(offset.scale(radius * 0.7 * ripple));
                wave2[i] = center.add(normal.scale(0.02)).add(offset.scale(radius * 0.7 * ripple + 0.06));
            }
            int alpha = (int) (120 * (1 - ripple));
            for (int i = 0; i < sides; i++) {
                int j = (i + 1) % sides;
                vertex(vertices, matrix, wave[i], 190, 30, 45, alpha); vertex(vertices, matrix, wave2[i], 190, 30, 45, alpha);
                vertex(vertices, matrix, wave2[j], 190, 30, 45, alpha); vertex(vertices, matrix, wave[j], 190, 30, 45, alpha);
            }
        }
    }

    // --- Spike ---
    public static class Spike extends EntityRenderer<BloodSpikeEntity> {
        public Spike(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(BloodSpikeEntity spike, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float t = spike.tickCount + partial - spike.delay();
            if (t <= 0) return;
            float extension = t < BloodSpikeEntity.RISE ? t / BloodSpikeEntity.RISE
                    : t < BloodSpikeEntity.RISE + BloodSpikeEntity.STAND ? 1 : Math.max(0, 1 - (t - BloodSpikeEntity.RISE - BloodSpikeEntity.STAND) / BloodSpikeEntity.SINK);
            extension = 1 - (1 - extension) * (1 - extension);
            Vec3 axis = Vec3.atLowerCornerOf(spike.direction().getNormal()); pose.pushPose(); pose.scale(spike.size(), spike.size(), spike.size());
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose();
            float lit = brightness(light);
            double length = BloodSpikeEntity.LENGTH * extension;
            Vec3[] path = new Vec3[7];
            Vec3 bend = basis(axis)[0].scale(0.25 * Math.sin(spike.getId()));
            for (int i = 0; i < path.length; i++) { double u = i / 6.0; path[i] = axis.scale(length * u).add(bend.scale(u * u)); }
            tube(vertices, matrix, path, 0.55, 0.02, lit, 3);
            // Two thorny barbs and a glowing wet tip.
            for (int b = 0; b < 2; b++) {
                Vec3 root = axis.scale(length * (0.35 + 0.2 * b)), out = basis(axis)[b].scale(b == 0 ? 0.7 : -0.7).add(axis.scale(0.4));
                tube(vertices, matrix, new Vec3[]{root, root.add(out.scale(0.5)), root.add(out)}, 0.16, 0.01, lit, 0);
            }
            Vec3 tip = path[path.length - 1];
            tube(vertices, matrix, new Vec3[]{tip.subtract(axis.scale(0.5)), tip}, 0.09, 0.0, 1, 1); pose.popPose();
        }
        @Override public ResourceLocation getTextureLocation(BloodSpikeEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(BloodSpikeEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) { return true; }
    }

    // --- Spear ---
    public static class Spear extends EntityRenderer<BloodSpearEntity> {
        public Spear(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(BloodSpearEntity spear, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float scale = spear.isGreat() ? 2.4F : spear.state() == BloodSpearEntity.STAGED ? Mth.clamp((spear.tickCount + partial) / 9F, 0.05F, 1) : 1;
            Vec3 here = spear.getPosition(partial);
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            ScathraxEntity caller = spear.caller();
            if (caller != null) ScathraxSpellRenderers.thread(vertices, pose.last().pose(), Vec3.ZERO, caller.getPosition(partial).add(caller.heart()).subtract(here), spear.tickCount + partial, 0.03, 1, false);   // it is coming back that way
            if (!spear.trail.isEmpty()) {   // a dripping trail of black blood behind thrown spears
                Matrix4f world = pose.last().pose();
                Vec3[] trail = spear.trail.stream().map(p -> p.subtract(here)).toArray(Vec3[]::new);
                if (trail.length >= 2) tube(vertices, world, trail, 0.02 * scale, 0.14 * scale, 1, 2);
            }
            pose.pushPose();
            float yRot = Mth.rotLerp(partial, spear.yRotO, spear.getYRot()), xRot = Mth.lerp(partial, spear.xRotO, spear.getXRot());
            pose.mulPose(Axis.YP.rotationDegrees(-yRot)); pose.mulPose(Axis.XP.rotationDegrees(xRot));
            pose.scale(scale, scale, scale);
            Matrix4f matrix = pose.last().pose();
            float lit = brightness(light);
            // Model axis +z is the spear's flight direction: shaft behind, barbed head in front.
            tube(vertices, matrix, new Vec3[]{new Vec3(0, 0, -1.4), new Vec3(0, 0, -0.4), new Vec3(0, 0, 0.6)}, 0.05, 0.07, lit, 0);
            tube(vertices, matrix, new Vec3[]{new Vec3(0, 0, 0.5), new Vec3(0, 0, 0.9), new Vec3(0, 0, 1.4)}, 0.16, 0.0, lit, 1);
            for (int side = -1; side <= 1; side += 2)
                tube(vertices, matrix, new Vec3[]{new Vec3(0, 0, 0.7), new Vec3(0.18 * side, 0, 0.55), new Vec3(0.3 * side, 0, 0.35)}, 0.05, 0.0, lit, 1);
            pose.popPose();
        }
        @Override public ResourceLocation getTextureLocation(BloodSpearEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(BloodSpearEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) { return true; }
    }

    // --- Tentacle ---
    public static class Tentacle extends EntityRenderer<BloodTentacleEntity> {
        private static final int SEGMENTS = 18;
        public Tentacle(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(BloodTentacleEntity tentacle, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float t = tentacle.tickCount + partial;
            Entity target = tentacle.tipTarget(); float extension = tentacle.extension(t);
            Vec3[] path = tentacle.curve(SEGMENTS, t, partial);
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose();
            float lit = brightness(light);
            tube(vertices, matrix, path, 0.42, 0.08, lit, 4);
            if (target != null && extension >= 1) {   // three hooks wrapping the victim
                Vec3 end = path[SEGMENTS], dir = end.subtract(path[SEGMENTS - 2]).normalize();
                Vec3[] hookAxes = basis(dir);
                for (int h = 0; h < 3; h++) {
                    double angle = h * Math.PI * 2 / 3 + t * 0.05;
                    Vec3 out = hookAxes[0].scale(Math.cos(angle)).add(hookAxes[1].scale(Math.sin(angle)));
                    tube(vertices, matrix, new Vec3[]{end, end.add(out.scale(0.45)).add(dir.scale(0.2)), end.add(out.scale(0.5)).add(dir.scale(0.55))}, 0.09, 0.01, lit, 0);
                }
            }
        }
        @Override public ResourceLocation getTextureLocation(BloodTentacleEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(BloodTentacleEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) { return true; }
    }
}
