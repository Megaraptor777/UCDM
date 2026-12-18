package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.AmalgamEntity;
import net.megonha.ucdm.entity.BoneSpikeEntity;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.RottenTentacleEntity;
import net.megonha.ucdm.entity.SagekiEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Sageki Kyiozaki and his Bizarre Amalgam, both Blockbench models drawn by {@link BbModel} with their own animations
 * picked from the entity's state; and the shapes he conjures: rotten black tentacles and spikes of bone.
 */
public final class SagekiRenderers {
    private SagekiRenderers() { }
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation SAGEKI_TEXTURE = id("textures/entity/sageki_kyiozaki.png"), AMALGAM_TEXTURE = id("textures/entity/amalgam.png");

    // --- Sageki Kyiozaki ---
    public static class Boss extends MobRenderer<SagekiEntity, BbEntityModel<SagekiEntity>> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new BbEntityModel<>(id("bbmodel/sageki_kyiozaki.json"), Boss::animate), 2.4F);
        }
        private static String castAnimation(int cast, float elapsed) {
            return switch (cast) {
                case SagekiEntity.PORTAL -> elapsed < 14 ? "portal_sink" : "portal_emerge";
                case SagekiEntity.TENTACLES -> "attack_tentacles";
                case SagekiEntity.SPEARS -> "spears";
                case SagekiEntity.SLASH -> "invisible_slash";
                case SagekiEntity.BONES -> "telekinesis";
                case SagekiEntity.SPIKES -> "bone_spikes";
                case SagekiEntity.SUMMON -> "summon";
                case SagekiEntity.TRANSFIGURE -> "transfigure";
                case SagekiEntity.AMALGAM -> "amalgam";
                case SagekiEntity.DOMAIN -> "domain_seal";
                case SagekiEntity.RUSH -> "rush";
                case SagekiEntity.LEAP -> "leap";
                case SagekiEntity.BREATH -> "breath";
                default -> null;
            };
        }
        static void animate(SagekiEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
            float partial = age - entity.tickCount, seconds = age / 20F;
            if (entity.deathTime > 0) {   // he slumps and dissolves
                model.apply(pose, "death", BossDeath.progress(entity, partial) * model.length("death"), 1);
                return;
            }
            if (entity.flag(SagekiEntity.PUDDLE)) { model.apply(pose, "puddle", (age - entity.flagsChanged) / 20F, 1); return; }
            int cast = entity.cast();
            float sinceCast = age - entity.castStarted;
            String casting = castAnimation(cast, sinceCast);
            float move = Mth.clamp(amount * 1.6F, 0, 1);
            boolean flying = entity.flag(SagekiEntity.FLYING);
            if (casting != null) {
                String name = casting;
                float t = cast == SagekiEntity.PORTAL && sinceCast >= 14 ? (sinceCast - 14) / 20F : sinceCast / 20F;
                if (flying) model.apply(pose, "fly", seconds * 1.2F, 0.6F);
                else model.apply(pose, "idle", seconds, 0.3F);
                model.apply(pose, name, t, 1);
            } else if (flying) {
                model.apply(pose, "fly", seconds * (entity.flag(SagekiEntity.SUPERSONIC) ? 2.2F : 1.2F), 1);
            } else {
                model.apply(pose, "idle", seconds, 1 - move * 0.7F);
                boolean running = amount > 0.55F;
                model.apply(pose, running ? "run" : "walk", swing * (running ? 0.07F : 0.1F), move);
                float sinceReform = (age - entity.flagsChanged) / 20F;
                if (sinceReform < model.length("reform")) model.apply(pose, "reform", sinceReform, 1);
            }
            float sinceMelee = (age - entity.meleeStarted) / 20F;
            if (entity.meleeKind != 0) model.apply(pose, entity.meleeKind == 5 ? "attack_bite" : "attack_claw", sinceMelee * 1.6F, 1);
            if (entity.hurtTime > 0) model.apply(pose, "hurt", (10 - entity.hurtTime + partial) / 20F, 0.5F);
            if (casting == null || cast == SagekiEntity.TENTACLES || cast == SagekiEntity.SPIKES) {   // the long neck follows his prey
                float yaw = headYaw * Mth.DEG_TO_RAD / 3, pitch = headPitch * Mth.DEG_TO_RAD / 2;
                pose.rotate(model.bone("neck_1"), pitch * 0.3F, yaw, 0);
                pose.rotate(model.bone("neck_2"), pitch * 0.3F, yaw, 0);
                pose.rotate(model.bone("head"), pitch * 0.4F, yaw, 0);
            }
        }
        @Override protected void scale(SagekiEntity entity, PoseStack pose, float partial) { pose.scale(SagekiEntity.SCALE, SagekiEntity.SCALE, SagekiEntity.SCALE); }
        @Override protected float getFlipDegrees(SagekiEntity entity) { return 0; }
        @Override public void render(SagekiEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            shadowRadius = entity.flag(SagekiEntity.PUDDLE) ? 0 : 2.4F;
            if (entity.flag(SagekiEntity.PUDDLE)) {   // Perfect Defense: a pool of black blood gliding over the ground
                float age = entity.tickCount + partial, melting = age - entity.flagsChanged, open = Math.min(1, melting / 8F);
                ScathraxRenderers.drawPool(pose, buffers, new Vec3(0, 1, 0), 3.6 * open, age, entity.getId() * 31L);
                if (melting > 12) return;   // once melted, he is nothing but the pool
            }
            super.render(entity, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(SagekiEntity entity) { return SAGEKI_TEXTURE; }
    }

    // --- The Bizarre Amalgam ---
    public static class Amalgam extends MobRenderer<AmalgamEntity, BbEntityModel<AmalgamEntity>> {
        public Amalgam(EntityRendererProvider.Context context) {
            super(context, new BbEntityModel<>(id("bbmodel/amalgam.json"), Amalgam::animate), 1.8F);
        }
        static void animate(AmalgamEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
            float partial = age - entity.tickCount, seconds = age / 20F, since = (age - entity.stateStarted) / 20F;
            if (entity.deathTime > 0) { model.apply(pose, "death", (entity.deathTime + partial) / 20F, 1); return; }
            model.apply(pose, "idle", seconds, 1);
            float move = Mth.clamp(amount * 3, 0, 1);
            model.apply(pose, "walk", seconds, move);
            switch (entity.state()) {
                case AmalgamEntity.FORMING -> model.apply(pose, "form", since, 1);
                case AmalgamEntity.LAUNCH -> model.apply(pose, "launch", since, 1);
                case AmalgamEntity.PULL -> model.apply(pose, "pull", since, 1);
                default -> { }
            }
            if (entity.hurtTime > 0) model.apply(pose, "hurt", (10 - entity.hurtTime + partial) / 20F, 0.6F);
        }
        @Override protected void scale(AmalgamEntity entity, PoseStack pose, float partial) { pose.scale(AmalgamEntity.SCALE, AmalgamEntity.SCALE, AmalgamEntity.SCALE); }
        @Override protected float getFlipDegrees(AmalgamEntity entity) { return 0; }
        @Override public ResourceLocation getTextureLocation(AmalgamEntity entity) { return AMALGAM_TEXTURE; }
    }

    // --- Rotten Tentacles: black, glossy and sore, with a crimson rot in the grooves ---
    public static class Tentacle extends EntityRenderer<RottenTentacleEntity> {
        private static final int SEGMENTS = 22;
        public Tentacle(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(RottenTentacleEntity tentacle, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            Entity owner = tentacle.owner();
            if (owner == null) return;
            float t = tentacle.tickCount + partial;
            Vec3 here = tentacle.getPosition(partial), root = RottenTentacleEntity.root(owner, tentacle.slot(), partial).subtract(here);
            Entity target = tentacle.tipTarget();
            Vec3 up = new Vec3(0, 1, 0), back = owner instanceof net.minecraft.world.entity.LivingEntity living
                    ? Vec3.directionFromRotation(0, Mth.rotLerp(partial, living.yBodyRotO, living.yBodyRot)).scale(-1) : new Vec3(0, 0, 1);
            Vec3 reach = target == null ? root.add(up.scale(3)).add(back.scale(2)).add(Mth.sin(t * 0.2F) * 1.2, 0, Mth.cos(t * 0.17F) * 1.2)
                    : target.getPosition(partial).add(0, target.getBbHeight() * 0.55, 0).subtract(here);
            float extension = tentacle.extension(partial);
            Vec3 tip = root.add(reach.subtract(root).scale(extension));
            // it rises from his back first, then arcs down onto the victim
            Vec3 control = root.add(up.scale(Math.max(2.5, tip.subtract(root).length() * 0.45))).add(back.scale(1.5));
            Vec3[] path = new Vec3[SEGMENTS + 1];
            Vec3[] axes = basis(tip.subtract(root).lengthSqr() < 1.0E-4 ? up : tip.subtract(root).normalize());
            boolean whip = tentacle.mode() == RottenTentacleEntity.WHIP;
            for (int s = 0; s <= SEGMENTS; s++) {
                float u = s / (float) SEGMENTS;
                Vec3 point = root.scale((1 - u) * (1 - u)).add(control.scale(2 * u * (1 - u))).add(tip.scale(u * u));
                double amplitude = (whip ? 0.45 : 0.2) * Math.sin(Math.PI * u);
                path[s] = point.add(axes[0].scale(Math.sin(u * 9 - t * 0.6) * amplitude)).add(axes[1].scale(Math.cos(u * 7 - t * 0.45) * amplitude * 0.6));
            }
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose();
            float lit = brightness(light);
            rottenTube(vertices, matrix, path, 0.5, 0.1, lit);
            if (target != null && extension >= 1 && tentacle.mode() != RottenTentacleEntity.WHIP) {   // four hooked fingers closing on the prey
                Vec3 end = path[SEGMENTS], dir = end.subtract(path[SEGMENTS - 2]).normalize();
                Vec3[] hook = basis(dir);
                for (int h = 0; h < 4; h++) {
                    double angle = h * Math.PI / 2 + t * 0.04;
                    Vec3 out = hook[0].scale(Math.cos(angle)).add(hook[1].scale(Math.sin(angle)));
                    rottenTube(vertices, matrix, new Vec3[]{end, end.add(out.scale(0.55)).add(dir.scale(0.2)), end.add(out.scale(0.6)).add(dir.scale(0.7))}, 0.1, 0.015, lit);
                }
            }
        }
        @Override public ResourceLocation getTextureLocation(RottenTentacleEntity entity) { return SAGEKI_TEXTURE; }
        @Override public boolean shouldRender(RottenTentacleEntity entity, Frustum frustum, double x, double y, double z) { return true; }
    }
    private static float brightness(int light) { return ScathraxRenderers.brightness(light); }
    private static Vec3[] basis(Vec3 normal) { return ScathraxRenderers.basis(normal); }
    /** A tapering tube: near-black flesh with regular crimson rings of rot. */
    static void rottenTube(VertexConsumer vertices, Matrix4f matrix, Vec3[] path, double r0, double r1, float light) {
        Vec3[] previous = null;
        for (int s = 0; s < path.length; s++) {
            Vec3 dir = path[Math.min(path.length - 1, s + 1)].subtract(path[Math.max(0, s - 1)]);
            double u = s / (double) (path.length - 1);
            Vec3[] current = ScathraxRenderers.ring(path[s], dir, Mth.lerp(u, r0, r1), 7, 0);
            if (previous != null) {
                boolean rot = s % 4 == 0;
                int r = rot ? (int) (120 * light) : (int) (22 * light), g = rot ? (int) (8 * light) : (int) (16 * light), b = rot ? (int) (18 * light) : (int) (20 * light);
                ScathraxRenderers.band(vertices, matrix, previous, current, r, g, b, 250);
            }
            previous = current;
        }
    }

    // --- Bone Spikes: an ivory cone with ridged rings, rising out of a crack ---
    public static class Spike extends EntityRenderer<BoneSpikeEntity> {
        public Spike(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(BoneSpikeEntity spike, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float growth = spike.growth(partial);
            if (growth <= 0) return;
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose();
            float lit = brightness(light);
            double height = spike.height() * growth, radius = spike.radius();
            int levels = 10, sides = 8;
            Vec3 up = new Vec3(0, 1, 0);
            double lean = Math.toRadians(spike.getYRot());
            Vec3 tilt = new Vec3(Math.cos(lean), 0, Math.sin(lean)).scale(0.12);   // a slight lean, each spike its own way
            Vec3[] previous = null;
            for (int l = 0; l <= levels; l++) {
                double u = l / (double) levels;
                double r = radius * (1 - u) * (1 - u * 0.15) * (l % 3 == 1 ? 1.12 : 1);   // a ridge every few rings, like a vertebra
                Vec3 center = up.scale(height * u - 0.4).add(tilt.scale(height * u));
                Vec3[] current = ScathraxRenderers.ring(center, up, Math.max(0.01, r), sides, lean);
                if (previous != null) {
                    int shade = l % 3 == 1 ? 200 : 236;
                    ScathraxRenderers.band(vertices, matrix, previous, current, (int) (shade * lit), (int) (shade * 0.93 * lit), (int) (shade * 0.8 * lit), 255);
                }
                previous = current;
            }
            // a red stain at the base, where it tore through
            Vec3[] stain = ScathraxRenderers.ring(new Vec3(0, 0.03, 0), up, radius * 1.7, 12, 0), core = ScathraxRenderers.ring(new Vec3(0, 0.035, 0), up, 0.01, 12, 0);
            ScathraxRenderers.band(vertices, matrix, core, stain, (int) (110 * lit), (int) (6 * lit), (int) (14 * lit), 220);
        }
        @Override public ResourceLocation getTextureLocation(BoneSpikeEntity entity) { return SAGEKI_TEXTURE; }
        @Override public boolean shouldRender(BoneSpikeEntity entity, Frustum frustum, double x, double y, double z) { return true; }
    }
}
