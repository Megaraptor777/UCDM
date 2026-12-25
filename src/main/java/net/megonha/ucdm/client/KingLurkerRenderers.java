package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.KingBarrierEntity;
import net.megonha.ucdm.entity.KingLurkerEntity;
import net.megonha.ucdm.entity.KingWorkEntity;
import net.megonha.ucdm.entity.MegahornEntity;
import net.megonha.ucdm.entity.MegahornMissileEntity;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * King Lurker, with the animations of his own model (Recursos/king_lurker/exportar_modelo.py), his glowing eyes and rubies, the light
 * that climbs his sail before he bursts and the ray in his throat; what his skills leave (Recursos/king_lurker/gerar_obras.py); his
 * Megahorn soldiers (40%) and their fist missiles.
 */
public final class KingLurkerRenderers {
    private KingLurkerRenderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static ResourceLocation model(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/" + name + ".json"); }
    private static final ResourceLocation KING = texture("king_lurker"), WORKS = texture("king_works"), WALL = texture("king_wall"), ACID = texture("king_acid"),
            MEGAHORN = texture("megahorn"), MEGAHORN_GLOW = texture("megahorn_glow");
    private static final RenderType GLOW = RenderType.eyes(texture("king_lurker_glow")), SAIL = RenderType.eyes(texture("king_lurker_sail")), THROAT = RenderType.eyes(texture("king_lurker_throat"));
    /** In the head as Blockbench has it: deep in his mouth, and between his lips with the jaw as open as it is for the Gamma Ray. */
    private static final Vector3f THROAT_AT = new Vector3f(0, 46.8F, -48.9F), LIPS_AT = new Vector3f(0, 42.2F, -57.2F);
    private static final String[] NECK = {"pescoco_3", "pescoco_2", "pescoco_1", "cabeca"};
    private static int shade(float level) { int v = (int) (255 * Mth.clamp(level, 0, 1)); return 0xFF000000 | v << 16 | v << 8 | v; }

    public static class Boss extends MobRenderer<KingLurkerEntity, BbEntityModel<KingLurkerEntity>> {
        private Vector3f crown;
        public Boss(EntityRendererProvider.Context context) {
            super(context, new BbEntityModel<>(model("king_lurker"), Boss::animate), 2.6F);
            addLayer(new RenderLayer<>(this) {
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, KingLurkerEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                    BbModel model = getParentModel().model(); BbModel.Pose posed = getParentModel().pose();
                    if (entity.links().length > 0) {   // where his crown is on this frame, for the threads of the Astral Map
                        pose.pushPose(); model.transformTo(pose, posed, model.bone("coroa"), 0, 57, -42); crown = pose.last().pose().transformPosition(new Vector3f()); pose.popPose();
                    }
                    float t = entity.castTicks() + partial, life = entity.isDeadOrDying() ? 1 - BossDeath.progress(entity, partial) : entity.tired() ? 0.35F : 0.85F + 0.15F * Mth.sin(age * 0.2F);
                    model.render(pose, buffers.getBuffer(GLOW), posed, model.bone("cabeca"), 0xF00000, OverlayTexture.NO_OVERLAY, shade(life));
                    if (entity.cast() == KingLurkerEntity.BLAST) for (int i = 1; i <= 5; i++) {   // it fills from the foot to the tip: once it is full, he bursts
                        float full = t / KingLurkerEntity.BLAST_AT * 5 - (i - 1), glow = t < KingLurkerEntity.BLAST_AT ? Mth.clamp(full, 0, 1) * (0.85F + 0.15F * Mth.sin(age * (0.4F + t * 0.03F))) : 1 - (t - KingLurkerEntity.BLAST_AT) / 6;
                        if (glow > 0.02F) model.renderOnly(pose, buffers.getBuffer(SAIL), posed, model.bone("vela" + i), 0xF00000, OverlayTexture.NO_OVERLAY, shade(glow));
                    }
                    if (entity.cast() == KingLurkerEntity.GAMMA) {
                        float glow = Mth.clamp((t - 4) / 14, 0, 1) * Mth.clamp((KingLurkerEntity.GAMMA_END + 4 - t) / 5, 0, 1);
                        if (glow > 0.02F) model.render(pose, buffers.getBuffer(THROAT), posed, model.bone("cabeca"), 0xF00000, OverlayTexture.NO_OVERLAY, shade(glow * (0.85F + 0.15F * Mth.sin(age * 1.3F))));
                        for (int i = 0; i < KingLurkerEntity.GAMMA_TARGETS; i++) {   // the main beam comes up his throat; the others part from it behind the teeth
                            Vector3f from = i == 0 ? new Vector3f(THROAT_AT) : new Vector3f(THROAT_AT).lerp(LIPS_AT, 0.55F);
                            pose.pushPose(); model.transformTo(pose, posed, model.bone("cabeca"), from.x, from.y, from.z);
                            Vector3f mouth = pose.last().pose().transformPosition(new Vector3f()); pose.popPose();
                            ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.FOREHEAD + i, new Vec3(mouth.x, mouth.y, mouth.z));
                        }
                    }
                }
            });
        }
        static void animate(KingLurkerEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
            float partial = age - entity.tickCount;
            if (entity.isDeadOrDying()) { model.apply(pose, "death", BossDeath.progress(entity, partial) * model.length("death"), 1); return; }
            String acting = entity.acting();
            if (acting != null) model.apply(pose, acting, (entity.actingTicks() + partial) / 20F, 1);
            float calm = 1 - entity.acting(partial), climb = entity.climb(partial) * calm, air = entity.falling(partial) * calm * (1 - climb), move = entity.pace(partial);
            float landing = (age - entity.landStarted) / 20F + 0.1F, landed = landing < model.length("land") ? calm * (1 - air) * (1 - climb) * (1 - move * Mth.clamp((landing - 0.55F) / 0.35F, 0, 1)) : 0;
            if (climb > 0) model.apply(pose, "climb", entity.climbed(partial) * model.length("climb"), climb);
            if (air > 0) model.apply(pose, "fall", age / 20F, air);
            if (landed > 0) model.apply(pose, "land", landing, landed);
            float ground = calm * (1 - air) * (1 - climb) * (1 - landed);
            move *= ground;
            float gait = entity.gait(partial), stride = entity.stride(partial);   // the feet are where the distance he has covered puts them
            model.apply(pose, "walk", stride * model.length("walk"), move * (1 - gait));
            model.apply(pose, "run", stride * model.length("run"), move * gait);
            model.apply(pose, "idle", age / 20F, ground - move * 0.75F);
            if (entity.hurtTime > 0) {   // he flinches
                float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.09F;
                pose.rotate(model.bone("pescoco_2"), -flinch, 0, 0); pose.rotate(model.bone("cabeca"), -flinch, flinch * 0.7F, 0);
            }
            float aim = entity.aim(partial), look = Math.max(calm * (1 - climb), aim), yaw = Mth.clamp(headYaw, -70, 70) * Mth.DEG_TO_RAD * look / 4, pitch = Mth.clamp(headPitch, -50, 45) * Mth.DEG_TO_RAD * look / 4;
            for (String bone : NECK) pose.rotate(model.bone(bone), pitch, yaw, 0);
            float t = entity.castTicks() + partial, open = entity.cast() == KingLurkerEntity.GAMMA ? Mth.clamp((t - 17) / 3, 0, 1) * Mth.clamp((KingLurkerEntity.GAMMA_END + 4 - t) / 5, 0, 1) : 0;
            if (open > 0) aimMouth(entity, model, pose, partial, open);
        }
        /** Turns his head until the middle of his open mouth, from the throat out between the teeth, points right at what the ray strikes. */
        private static void aimMouth(KingLurkerEntity entity, BbModel model, BbModel.Pose pose, float partial, float weight) {
            Vec3 end = ElectroniteEffects.beamEnd(entity.getId(), ElectroniteArcPayload.FOREHEAD, partial);
            if (end == null) end = entity.getEyePosition(partial).add(entity.calculateViewVector(entity.getViewXRot(partial), Mth.rotLerp(partial, entity.yHeadRotO, entity.yHeadRot)).scale(24));
            Vec3 away = end.subtract(entity.getPosition(partial)); float size = KingLurkerEntity.SCALE * entity.getScale();
            Vector3f aim = new Vector3f((float) away.x, (float) away.y, (float) away.z).rotateY((Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot) - 180) * Mth.DEG_TO_RAD);
            aim.set(-aim.x / size, 1.501F - aim.y / size, aim.z / size);   // in the model's space
            int head = model.bone("cabeca"); int[] chain = {head};
            Quaternionf was = model.turned(pose, head), is = new Quaternionf(was);
            for (int i = 0; i < 3; i++) {   // his throat moves as he turns: two more looks settle it
                PoseStack stack = new PoseStack(); model.transformTo(stack, pose, head, THROAT_AT.x, THROAT_AT.y, THROAT_AT.z);
                Vector3f way = new Vector3f(aim).sub(stack.last().pose().transformPosition(new Vector3f())), middle = is.transform(new Vector3f(0, THROAT_AT.y - LIPS_AT.y, LIPS_AT.z - THROAT_AT.z).normalize());
                is.premul(new Quaternionf().rotationTo(middle, way.normalize()));
                model.orient(pose, chain, new Quaternionf[]{new Quaternionf(is)});
            }
            float turn = 2 * (float) Math.acos(Math.min(1, Math.abs(was.dot(is))));
            model.orient(pose, chain, new Quaternionf[]{was.slerp(is, weight * Math.min(1, 1.15F / Math.max(0.001F, turn)))});   // no neck turns further than this
        }
        @Override protected void scale(KingLurkerEntity entity, PoseStack pose, float partial) { pose.scale(KingLurkerEntity.SCALE, KingLurkerEntity.SCALE, KingLurkerEntity.SCALE); }
        @Override public ResourceLocation getTextureLocation(KingLurkerEntity entity) { return KING; }
        @Override protected float getFlipDegrees(KingLurkerEntity entity) { return 0; }
        @Override public void render(KingLurkerEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            crown = null; super.render(entity, yaw, partial, pose, buffers, light);
            int[] links = entity.links();
            if (links.length == 0 || entity.isDeadOrDying()) return;
            // the Astral Map: a thread of light from his crown to each child, with stars that run along it to them
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose();
            float age = entity.tickCount + partial; Vec3 here = entity.getPosition(partial), crown = this.crown == null ? entity.pointAt("coroa", partial).subtract(here) : new Vec3(new Matrix4f(matrix).invert().transformPosition(new Vector3f(this.crown)));
            for (int k = 0; k < links.length; k++) {
                Entity child = entity.level().getEntity(links[k]);
                if (child == null) continue;
                Vec3 end = child.getPosition(partial).add(0, child.getBbHeight() * 0.6, 0).subtract(here), middle = crown.lerp(end, 0.5).add(0, 1.6 + 0.3 * Mth.sin(age * 0.06F + k), 0), previous = crown;
                for (int i = 1; i <= 14; i++) {
                    double u = i / 14.0; Vec3 point = crown.scale((1 - u) * (1 - u)).add(middle.scale(2 * u * (1 - u))).add(end.scale(u * u));
                    Vec3 a = ElectroniteEffects.transform(matrix, previous), b = ElectroniteEffects.transform(matrix, point);
                    ElectroniteEffects.tube(vertices, a, b, 0.07, 255, 150, 40, 60); ElectroniteEffects.tube(vertices, a, b, 0.025, 255, 224, 130, 230);
                    previous = point;
                }
                for (int s = 0; s < 3; s++) {
                    double u = (age * 0.012 + s / 3.0 + k * 0.17) % 1; Vec3 star = crown.scale((1 - u) * (1 - u)).add(middle.scale(2 * u * (1 - u))).add(end.scale(u * u));
                    ElectroniteEffects.sphere(vertices, ElectroniteEffects.transform(matrix, star), matrix, 0.13, 255, 240, 190, 220);
                }
            }
        }
        @Override public boolean shouldRender(KingLurkerEntity entity, Frustum frustum, double x, double y, double z) {
            return entity.links().length > 0 || frustum.isVisible(entity.getBoundingBox().inflate(9, 4, 9)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }

    // --- What his skills leave: one model, drawn a root bone at a time ---
    private static void draw(BbModel model, String bone, PoseStack stack, MultiBufferSource buffers, int light, int overlay) {
        stack.pushPose(); stack.scale(-1, -1, 1); stack.translate(0, -1.5F, 0);   // from blocks, y up, to the model's own axes
        model.render(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(WORKS)), model.newPose(), model.bone(bone), light, overlay, 0xFFFFFFFF);
        stack.popPose();
    }
    private static void corner(VertexConsumer vertices, PoseStack.Pose pose, double x, double y, double z, double u, double v, int color, int light) {
        vertices.addVertex(pose, (float) x, (float) y, (float) z).setColor(color).setUv((float) u, (float) v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }
    public static class Work extends EntityRenderer<KingWorkEntity> {
        public Work(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(KingWorkEntity work, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            BbModel model = BbModel.get(model("king_works")); float t = work.tickCount + partial;
            stack.pushPose();
            switch (work.kind()) {
                case KingWorkEntity.EGG -> {   // it swells out of him, sits, and shakes harder and harder before it opens
                    float out = Mth.clamp(t / 6, 0, 1), late = Mth.clamp((t - KingWorkEntity.HATCH + 24) / 24, 0, 1), struck = work.tickCount - work.struckAt + partial, shake = Mth.sin(t * 1.7F) * late * 9 + (struck < 6 ? Mth.sin(struck * 3) * (1 - struck / 6) * 12 : 0);
                    stack.mulPose(Axis.YP.rotationDegrees(work.getYRot())); stack.mulPose(Axis.ZP.rotationDegrees(shake)); stack.scale(1.5F * out, 1.5F * out * (1 + 0.05F * late * Mth.sin(t * 0.9F)), 1.5F * out);
                    draw(model, "ovo", stack, buffers, light, OverlayTexture.NO_OVERLAY);
                    if (late > 0) draw(model, "rachada", stack, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                }
                case KingWorkEntity.BOLT -> {
                    Vec3 way = work.getDeltaMovement();
                    stack.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(Math.atan2(-way.x, -way.z)))); stack.mulPose(Axis.XP.rotationDegrees((float) Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()))));
                    stack.scale(2.2F, 2.2F, 2.2F + 0.3F * Mth.sin(t)); draw(model, "jato", stack, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                }
                case KingWorkEntity.POOL -> {
                    float out = Math.min(Mth.clamp(t / 5, 0, 1), Mth.clamp((KingWorkEntity.DRY - t) / 20, 0, 1)), r = 1.9F * (0.6F + 0.4F * out) * (1 + 0.02F * Mth.sin(t * 0.2F)); int color = (int) (235 * out) << 24 | 0xFFFFFF;
                    stack.translate(0, 0.03 + (work.getId() % 8) * 0.004, 0); stack.mulPose(Axis.YP.rotationDegrees(work.getYRot()));
                    VertexConsumer v = buffers.getBuffer(RenderType.entityTranslucentEmissive(ACID)); PoseStack.Pose p = stack.last();
                    corner(v, p, -r, 0, -r, 0, 0, color, LightTexture.FULL_BRIGHT); corner(v, p, -r, 0, r, 0, 1, color, LightTexture.FULL_BRIGHT); corner(v, p, r, 0, r, 1, 1, color, LightTexture.FULL_BRIGHT); corner(v, p, r, 0, -r, 1, 0, color, LightTexture.FULL_BRIGHT);
                }
                default -> {
                    var seat = work.seat();
                    if (seat != null && !seat.isInvisible()) {   // the crown rests on the highest thing under its ring
                        HeadSeat.Seat at = HeadSeat.of(seat, partial, 1.02, 0.3, 2.6);
                        work.worn = new Vec3(at.x(), at.clear(), at.z());
                        Vec3 to = seat.getPosition(partial).add(work.worn).subtract(work.getPosition(partial));
                        float size = (float) (at.size() / (7 * Math.sqrt(2) / 16)), out = Mth.clamp(t / 8, 0, 1);
                        stack.translate(to.x, to.y + 0.01 + (1 - out) * (1 - out) * 1.2, to.z); stack.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, seat.yHeadRotO, seat.yHeadRot))); stack.scale(size, size, size);
                        draw(model, "coroa", stack, buffers, Math.max(light, LightTexture.pack(9, 0)), OverlayTexture.NO_OVERLAY);
                    }
                }
            }
            stack.popPose();
        }
        @Override public boolean shouldRender(KingWorkEntity entity, Frustum frustum, double x, double y, double z) { return frustum.isVisible(entity.getBoundingBox().inflate(2.5)); }
        @Override public ResourceLocation getTextureLocation(KingWorkEntity entity) { return WORKS; }
    }

    /** The four walls of the Primordial Barrier: a lattice of energy, brighter at the foot, that flares where it is struck. */
    public static class Barrier extends EntityRenderer<KingBarrierEntity> {
        public Barrier(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(KingBarrierEntity barrier, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            float t = barrier.tickCount + partial, rise = 1 - (float) Math.pow(1 - Mth.clamp(t / KingBarrierEntity.RISE, 0, 1), 2), end = Mth.clamp((KingBarrierEntity.LIFE - t) / 10, 0, 1); double h = barrier.half(partial), top = -1 + (KingBarrierEntity.UP + 1) * rise, low = -KingBarrierEntity.DOWN;
            VertexConsumer v = buffers.getBuffer(RenderType.entityTranslucentEmissive(WALL)); PoseStack.Pose p = stack.last();
            for (int side = 0; side < 4; side++) {
                if (!barrier.stands(side)) continue;
                int[] n = KingBarrierEntity.SIDES[side]; float flare = Mth.clamp(1 - (barrier.tickCount - barrier.struckAt[side] + partial) / 8, 0, 1);
                int green = (int) (205 + 50 * flare), blue = (int) (150 + 105 * flare), below = ((int) (255 * end) << 24) | 0xFF0000 | green << 8 | blue, above = ((int) ((110 + 120 * flare) * end) << 24) | 0xFF0000 | green << 8 | blue;
                double drift = t * 0.004;
                for (int s = 0; s < 8; s++) {   // in strips, so the light of each vertex stays even along it
                    double a = -h + 2 * h * s / 8, b = -h + 2 * h * (s + 1) / 8, x0 = n[0] == 0 ? a : n[0] * h, x1 = n[0] == 0 ? b : n[0] * h, z0 = n[0] == 0 ? n[1] * h : a, z1 = n[0] == 0 ? n[1] * h : b;
                    corner(v, p, x0, low, z0, a / 3, -low / 3 + drift, below, LightTexture.FULL_BRIGHT); corner(v, p, x1, low, z1, b / 3, -low / 3 + drift, below, LightTexture.FULL_BRIGHT);
                    corner(v, p, x1, top, z1, b / 3, -top / 3 + drift, above, LightTexture.FULL_BRIGHT); corner(v, p, x0, top, z0, a / 3, -top / 3 + drift, above, LightTexture.FULL_BRIGHT);
                }
            }
        }
        @Override public boolean shouldRender(KingBarrierEntity entity, Frustum frustum, double x, double y, double z) { return true; }
        @Override public ResourceLocation getTextureLocation(KingBarrierEntity entity) { return WALL; }
    }

    public static class Megahorn extends MobRenderer<MegahornEntity, MegahornModel> {
        public Megahorn(EntityRendererProvider.Context context) {
            super(context, new MegahornModel(context.bakeLayer(MegahornModel.LAYER_LOCATION)), 0.8F);
            addLayer(new RenderLayer<>(this) {
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MegahornEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(MEGAHORN_GLOW)), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
                }
            });
        }
        @Override protected void scale(MegahornEntity entity, PoseStack pose, float partial) { pose.scale(0.4F, 0.4F, 0.4F); }
        @Override public ResourceLocation getTextureLocation(MegahornEntity entity) { return MEGAHORN; }
    }

    /** A clenched chitin fist trailing a jet of flame: a dark violet core with a bright orange exhaust behind it. */
    public static class Missile extends EntityRenderer<MegahornMissileEntity> {
        public Missile(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(MegahornMissileEntity missile, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            Vec3 velocity = missile.getDeltaMovement();
            Vec3 dir = velocity.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : velocity.normalize();
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            float age = missile.tickCount + partial, flicker = 0.8F + 0.2F * Mth.sin(age * 2.3F);
            Vec3 nose = dir.scale(0.25), tail = dir.scale(-0.2), flame = dir.scale(-0.2 - 0.5 * flicker);
            tube(vertices, matrix, tail, nose, 0.17, 70, 30, 110, 255);
            tube(vertices, matrix, tail, nose, 0.2, 160, 90, 230, 90);
            tube(vertices, matrix, flame, tail, 0.12, 255, 150, 40, 200);
            tube(vertices, matrix, flame, tail, 0.2, 255, 90, 20, 70);
            super.render(missile, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(MegahornMissileEntity entity) { return MEGAHORN; }
    }
    private static void tube(VertexConsumer vertices, Matrix4f matrix, Vec3 a, Vec3 b, double radius, int r, int g, int bl, int alpha) {
        Vec3 dir = b.subtract(a); if (dir.lengthSqr() < 1e-6) return; dir = dir.normalize();
        Vec3 x = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize(), y = dir.cross(x).normalize();
        for (int i = 0; i < 6; i++) {
            double a0 = i * Math.PI / 3, a1 = (i + 1) * Math.PI / 3;
            Vec3 o0 = x.scale(Math.cos(a0) * radius).add(y.scale(Math.sin(a0) * radius)), o1 = x.scale(Math.cos(a1) * radius).add(y.scale(Math.sin(a1) * radius));
            for (Vec3 p : new Vec3[]{a.add(o0), b.add(o0), b.add(o1), a.add(o1)})
                vertices.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, bl, alpha);
        }
    }
}
