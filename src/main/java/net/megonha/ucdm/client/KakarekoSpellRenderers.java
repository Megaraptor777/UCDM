package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.CurvedDaggerEntity;
import net.megonha.ucdm.entity.DreamFragmentEntity;
import net.megonha.ucdm.entity.KakarekoSpellEntity;
import net.megonha.ucdm.entity.NightmareEyeEntity;
import net.megonha.ucdm.entity.NightmareHoleEntity;
import net.megonha.ucdm.entity.TarPoolEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** What Kakareko's skills look like: the endless hole, the tar, the eyes in the dark, its curved dagger and the lights of the nightmare. */
public final class KakarekoSpellRenderers {
    private KakarekoSpellRenderers() { }
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/kakareko_spells.png"),
            GLOW = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/kakareko_spells_glow.png");
    private static float ease(float k) { k = Mth.clamp(k, 0, 1); return k * k * (3 - 2 * k); }

    private abstract static class Spell<T extends KakarekoSpellEntity> extends EntityRenderer<T> {
        Spell(EntityRendererProvider.Context context) { super(context); }
        @Override public ResourceLocation getTextureLocation(T entity) { return TEXTURE; }
    }
    private static int[] rgba(int r, int g, int b, int a) { return new int[]{r, g, b, a}; }
    private static void vertex(VertexConsumer vertices, Vec3 at, int[] c) { vertices.addVertex((float) at.x, (float) at.y, (float) at.z).setColor(c[0], c[1], c[2], c[3]); }
    /**
     * A blot lying on whatever ground there is, from the centre out: at each fraction of its radius, that colour. Its edge wobbles
     * by `wobble` blocks.
     */
    private static void blot(VertexConsumer vertices, Matrix4f matrix, KakarekoSpellEntity spell, double radius, double wobble, float time, double lift, float[] at, int[][] colours) {
        int segments = 40; Vec3[] before = null;
        for (int ring = 0; ring < at.length; ring++) {
            Vec3[] now = new Vec3[segments + 1];
            for (int i = 0; i <= segments; i++) {
                double a = i % segments * Math.PI * 2 / segments, r = at[ring] * (radius + wobble * at[ring] * (Math.sin(a * 3 + time * 0.05) * 0.6 + Math.sin(a * 7 - time * 0.09) * 0.4)), x = Math.cos(a) * r, z = Math.sin(a) * r;
                now[i] = ElectroniteEffects.transform(matrix, new Vec3(x, spell.ground(spell.getX() + x, spell.getZ() + z) + lift, z));
            }
            if (before != null) for (int i = 0; i < segments; i++) {
                vertex(vertices, before[i], colours[ring - 1]); vertex(vertices, before[i + 1], colours[ring - 1]); vertex(vertices, now[i + 1], colours[ring]); vertex(vertices, now[i], colours[ring]);
            }
            before = now;
        }
    }

    /** A black well with a slow whirl of red threads sinking into it. */
    public static class Hole extends Spell<NightmareHoleEntity> {
        public Hole(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(NightmareHoleEntity hole, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = hole.tickCount + partial, shut = ease((age - NightmareHoleEntity.WARNING - NightmareHoleEntity.OPEN) / 8), open = ease(age / NightmareHoleEntity.WARNING) * (1 - shut);
            double radius = NightmareHoleEntity.RADIUS * open; if (radius < 0.06) return;
            Matrix4f matrix = pose.last().pose(); VertexConsumer dark = buffers.getBuffer(SlashRenderType.BLADE);
            blot(dark, matrix, hole, radius, 0.12, age, 0.025, new float[]{0, 0.86F, 1, 1.12F}, new int[][]{rgba(0, 0, 0, 255), rgba(2, 0, 2, 255), rgba(40, 2, 8, 235), rgba(60, 4, 12, 0)});
            float spin = age * 0.16F; boolean ready = age >= NightmareHoleEntity.WARNING - 3;
            for (int arm = 0; arm < 4; arm++) {
                Vec3 previous = null;
                for (int k = 0; k <= 12; k++) {
                    double u = k / 12.0, r = radius * (1 - u * 0.86), a = arm * Math.PI / 2 + spin + u * 3.1, x = Math.cos(a) * r, z = Math.sin(a) * r;
                    Vec3 at = ElectroniteEffects.transform(matrix, new Vec3(x, hole.ground(hole.getX() + x, hole.getZ() + z) + 0.045, z));
                    if (previous != null) ElectroniteEffects.tube(dark, previous, at, 0.035 * (1 - u * 0.7), ready ? 235 : 140, ready ? 40 : 10, ready ? 40 : 18, (int) (225 * (1 - u) * open));
                    previous = at;
                }
            }
        }
    }

    /** Tar: a black, glossy pool that breathes, with bubbles swelling and bursting in it. */
    public static class Tar extends Spell<TarPoolEntity> {
        public Tar(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(TarPoolEntity tar, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = tar.tickCount + partial; double radius = tar.radius(partial); if (radius < 0.1) return;
            Matrix4f matrix = pose.last().pose(); VertexConsumer pen = buffers.getBuffer(SlashRenderType.BLADE);
            blot(pen, matrix, tar, radius, 0.35, age, 0.03, new float[]{0, 0.55F, 0.92F, 1}, new int[][]{rgba(16, 11, 18, 250), rgba(12, 8, 13, 250), rgba(24, 16, 27, 245), rgba(46, 32, 52, 120)});
            for (int i = 0; i < 4; i++) {   // slow gleams crossing it
                double a = i * 1.7 + age * 0.012, r = radius * (0.35 + 0.13 * i); Vec3 previous = null;
                for (int k = 0; k <= 6; k++) {
                    double b = a + k * 0.09, x = Math.cos(b) * r, z = Math.sin(b) * r; Vec3 at = ElectroniteEffects.transform(matrix, new Vec3(x, tar.ground(tar.getX() + x, tar.getZ() + z) + 0.04, z));
                    if (previous != null) ElectroniteEffects.tube(pen, previous, at, 0.022, 118, 98, 132, (int) (150 * Math.sin(k * Math.PI / 6)));
                    previous = at;
                }
            }
            for (int i = 0; i < 9; i++) {
                float cycle = (age + i * 13) / 26, u = cycle % 1; int turn = (int) cycle; double a = (i * 2.4 + turn * 1.9) % (Math.PI * 2), r = radius * (0.2 + 0.68 * ((i * 37 + turn * 53) % 10) / 10.0);
                double x = Math.cos(a) * r, z = Math.sin(a) * r, size = 0.2 * Math.sin(Math.min(1, u * 1.15) * Math.PI * 0.55) * (u > 0.87 ? (1 - u) / 0.13 : 1);
                if (size > 0.02) ElectroniteEffects.sphere(pen, ElectroniteEffects.transform(matrix, new Vec3(x, tar.ground(tar.getX() + x, tar.getZ() + z) + 0.03, z)), matrix, size, 34, 24, 38, 250);
            }
        }
    }

    /** An eyeball between two lids: half shut while it waits, wide open when its turn comes, shut again once it has fired. */
    public static class Eye extends Spell<NightmareEyeEntity> {
        private final ModelPart ball, upper, lower;
        public Eye(EntityRendererProvider.Context context) {
            super(context);
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("ball", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -3, -3, 6, 6, 6), PartPose.ZERO);
            mesh.getRoot().addOrReplaceChild("upper", CubeListBuilder.create().texOffs(0, 12).addBox(-3.5F, -3.6F, -3.5F, 7, 4, 7), PartPose.ZERO);
            mesh.getRoot().addOrReplaceChild("lower", CubeListBuilder.create().texOffs(28, 12).addBox(-3.55F, -0.3F, -3.55F, 7, 4, 7), PartPose.ZERO);
            ModelPart root = LayerDefinition.create(mesh, 64, 64).bakeRoot(); ball = root.getChild("ball"); upper = root.getChild("upper"); lower = root.getChild("lower");
        }
        @Override public void render(NightmareEyeEntity eye, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = eye.tickCount + partial, left = eye.fires() - age, half = eye.getBbHeight() / 2;
            float stare = ease((NightmareEyeEntity.STARE - left) / 6), shut = ease((-left - 2) / 6), open = Mth.clamp(ease((age - 2) / 9) * (0.42F + 0.58F * stare) * (1 - shut), 0, 1);
            float size = (0.85F + 0.35F * stare) * ease(age / 6) * (1 - ease((-left - 6) / 4)) * 1.25F, blink = Mth.sin(age * 0.21F + eye.getId()) > 0.985F ? 0.2F : 1;
            Vec3 look = eye.aim().subtract(eye.getPosition(partial).add(0, half, 0));
            float turn = (float) Math.toDegrees(Math.atan2(-look.x, look.z)), tilt = (float) -Math.atan2(look.y, look.horizontalDistance());
            Matrix4f matrix = new Matrix4f(pose.last().pose());
            if (size > 0.02F) {
                pose.pushPose();
                pose.translate(0, half + 0.04F * Mth.sin(age * 0.12F + eye.getId()), 0); pose.mulPose(Axis.YP.rotationDegrees(180 - turn)); pose.scale(-size, -size, size);
                ball.xRot = tilt; float lid = 0.95F * open * blink; upper.xRot = tilt * 0.6F - lid; lower.xRot = tilt * 0.6F + lid;
                VertexConsumer flesh = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
                ball.render(pose, flesh, light, OverlayTexture.NO_OVERLAY); upper.render(pose, flesh, light, OverlayTexture.NO_OVERLAY); lower.render(pose, flesh, light, OverlayTexture.NO_OVERLAY);
                ball.render(pose, buffers.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
            if (left > NightmareEyeEntity.STARE || left < -5) return;
            // a hair-thin thread while it takes aim, brighter once it holds still, and then the shot
            VertexConsumer pen = buffers.getBuffer(SlashRenderType.BLADE); Vec3 middle = new Vec3(0, half, 0), from = ElectroniteEffects.transform(matrix, middle.add(look.normalize().scale(0.35))), to = ElectroniteEffects.transform(matrix, middle.add(look));
            if (left > 0) ElectroniteEffects.tube(pen, from, to, left <= NightmareEyeEntity.LOCK ? 0.018 : 0.009, 220, 20, 24, (int) (left <= NightmareEyeEntity.LOCK ? 210 : 110 * stare));
            else { float fade = 1 + left / 5; ElectroniteEffects.tube(pen, from, to, 0.13 * fade, 150, 0, 8, (int) (110 * fade)); ElectroniteEffects.tube(pen, from, to, 0.05 * fade, 255, 70, 60, (int) (255 * fade)); }
        }
    }

    /** A blade of five pieces, each bent a little further than the last, on a wrapped handle. */
    public static class Dagger extends Spell<CurvedDaggerEntity> {
        private final ModelPart root;
        public Dagger(EntityRendererProvider.Context context) {
            super(context);
            MeshDefinition mesh = new MeshDefinition();
            var handle = mesh.getRoot().addOrReplaceChild("handle", CubeListBuilder.create().texOffs(24, 0).addBox(-1, -3, -1, 2, 6, 2).texOffs(32, 0).addBox(-2.5F, -4, -1, 5, 1, 2), PartPose.ZERO);
            int[][] pieces = {{0, 3, 4}, {8, 3, 4}, {16, 2, 4}, {22, 2, 3}, {28, 1, 3}}; var at = handle; float up = -4;
            for (int i = 0; i < pieces.length; i++) {
                int w = pieces[i][1], h = pieces[i][2];
                at = at.addOrReplaceChild("blade" + i, CubeListBuilder.create().texOffs(pieces[i][0], 24).addBox(-w + 1.5F, -h, -0.5F + i * 0.01F, w, h + (i == 0 ? 0 : 0.35F), 1 - i * 0.02F), PartPose.offsetAndRotation(0, up, 0, 0, 0, i == 0 ? 0.08F : 0.27F));
                up = -h + 0.1F;
            }
            root = LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("handle");
        }
        @Override public void render(CurvedDaggerEntity dagger, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            var holder = dagger.holder(); boolean flying = dagger.state() == CurvedDaggerEntity.OUT || dagger.state() == CurvedDaggerEntity.RETURNING; float age = dagger.tickCount + partial;
            pose.pushPose();
            if (flying) { pose.translate(0, dagger.getBbHeight() / 2, 0); pose.mulPose(Axis.YP.rotationDegrees(age * 47)); pose.mulPose(Axis.XP.rotationDegrees(82)); pose.translate(0, -0.45, 0); }
            else if (holder != null) {   // in the hand itself, wherever the arm has it in this very frame
                Vec3 hand = holder.palm(partial).subtract(dagger.getPosition(partial)); pose.translate(hand.x, hand.y, hand.z);
                pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, holder.yBodyRotO, holder.yBodyRot))); pose.mulPose(Axis.XP.rotationDegrees(-35));
            }
            pose.scale(-1.7F, -1.7F, 1.7F);
            root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            if (!flying) return;
            Matrix4f matrix = pose.last().pose(); VertexConsumer pen = buffers.getBuffer(SlashRenderType.BLADE); Vec3 previous = null;   // the arc its point leaves behind
            for (int k = 0; k <= 12; k++) {
                double a = Math.toRadians(-(age * 47) + k * 13 - 95); Vec3 at = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(a) * 1.25, dagger.getBbHeight() / 2, Math.sin(a) * 1.25));
                if (previous != null) ElectroniteEffects.tube(pen, previous, at, 0.045 * (1 - k / 13.0), 190, 24, 30, 170 - k * 13);
                previous = at;
            }
        }
    }

    /** Three shards of white light turning around each other. */
    public static class Fragment extends Spell<DreamFragmentEntity> {
        private final ModelPart big, small;
        public Fragment(EntityRendererProvider.Context context) {
            super(context);
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("big", CubeListBuilder.create().texOffs(0, 32).addBox(-1.5F, -3.5F, -1.5F, 3, 7, 3), PartPose.ZERO);
            mesh.getRoot().addOrReplaceChild("small", CubeListBuilder.create().texOffs(12, 32).addBox(-1, -2.5F, -1, 2, 5, 2), PartPose.ZERO);
            ModelPart root = LayerDefinition.create(mesh, 64, 64).bakeRoot(); big = root.getChild("big"); small = root.getChild("small");
        }
        @Override public void render(DreamFragmentEntity light, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int packed) {
            float age = light.tickCount + partial, show = ease(age / 12) * (1 - light.fading(partial, 8));
            pose.pushPose(); pose.translate(0, 0.45 + 0.09 * Mth.sin(age * 0.09F), 0);
            Matrix4f halo = new Matrix4f(pose.last().pose()); pose.scale(show * 1.15F, show * 1.15F, show * 1.15F); pose.mulPose(Axis.YP.rotationDegrees(age * 3)); pose.mulPose(Axis.ZP.rotationDegrees(18));
            VertexConsumer body = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
            shards(pose, body, age);
            shards(pose, buffers.getBuffer(RenderType.eyes(GLOW)), age);   // white light, not a lit stone
            pose.popPose();
            VertexConsumer glow = buffers.getBuffer(SlashRenderType.BLADE); double beat = 1 + 0.08 * Math.sin(age * 0.2);
            for (int i = 0; i < 9; i++) ElectroniteEffects.sphere(glow, ElectroniteEffects.transform(halo, Vec3.ZERO), halo, (0.92 - i * 0.075) * beat * show, 225, 235, 255, 9);
        }
        private void shards(PoseStack pose, VertexConsumer body, float age) {
            big.render(pose, body, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            for (int i = 0; i < 2; i++) { pose.pushPose(); pose.mulPose(Axis.YP.rotationDegrees(i * 180 + age * 2)); pose.translate(0.24, i * 0.12 - 0.06, 0); pose.mulPose(Axis.ZP.rotationDegrees(-28)); small.render(pose, body, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY); pose.popPose(); }
        }
    }
}
