package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.BoneRibEntity;
import net.megonha.ucdm.entity.GraveHandsEntity;
import net.megonha.ucdm.entity.NegativeOrbEntity;
import net.megonha.ucdm.entity.NegativePulseEntity;
import net.megonha.ucdm.entity.RocketSpellEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** What Rocket Tyrant's skills look like: the hands of the grave, the wall of bones, the negative orb and the negative pulse. */
public final class RocketSpellRenderers {
    private RocketSpellRenderers() { }
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/rocket_tyrant_spells.png");
    private static float ease(float k) { k = Mth.clamp(k, 0, 1); return k * k * (3 - 2 * k); }

    private abstract static class Spell<T extends RocketSpellEntity> extends EntityRenderer<T> {
        Spell(EntityRendererProvider.Context context) { super(context); }
        @Override public ResourceLocation getTextureLocation(T entity) { return TEXTURE; }
    }
    /** A flat ring on the ground, following whatever height it is given. */
    private static void ring(VertexConsumer vertices, Matrix4f matrix, double radius, double width, int r, int g, int b, int alpha, double y) {
        int segments = Math.max(12, (int) (radius * 20)); Vec3 previous = null;
        for (int i = 0; i <= segments; i++) {
            double a = i * Math.PI * 2 / segments;
            Vec3 point = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(a) * radius, y, Math.sin(a) * radius));
            if (previous != null) ElectroniteEffects.tube(vertices, previous, point, width, r, g, b, alpha);
            previous = point;
        }
    }

    /** The dark circle, and the arms of the dead that burst out of it and close on whoever they caught. */
    public static class Hands extends Spell<GraveHandsEntity> {
        private static final int COUNT = 8;
        private final ModelPart arm, hand, thumb; private final ModelPart[] fingers = new ModelPart[4], tips = new ModelPart[4];
        public Hands(EntityRendererProvider.Context context) {
            super(context);
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition arm = mesh.getRoot().addOrReplaceChild("arm", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -9, -1.5F, 3, 12, 3), PartPose.ZERO);
            PartDefinition hand = arm.addOrReplaceChild("hand", CubeListBuilder.create().texOffs(12, 0).addBox(-2, -3, -1, 4, 4, 2), PartPose.offset(0, -9, 0));
            for (int i = 0; i < 4; i++) {
                PartDefinition finger = hand.addOrReplaceChild("finger" + i, CubeListBuilder.create().texOffs(0, 16).addBox(-0.5F, -3, -0.5F, 1, 4, 1, new CubeDeformation(-0.06F)), PartPose.offset(-1.5F + i, -3, 0));
                finger.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(4, 16).addBox(-0.5F, -2, -0.5F, 1, 3, 1, new CubeDeformation(-0.13F)), PartPose.offset(0, -2.8F, 0));
            }
            hand.addOrReplaceChild("thumb", CubeListBuilder.create().texOffs(8, 16).addBox(-0.5F, -3, -0.5F, 1, 4, 1, new CubeDeformation(-0.03F)), PartPose.offset(1.8F, -0.6F, 0));
            this.arm = LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("arm"); this.hand = this.arm.getChild("hand"); thumb = this.hand.getChild("thumb");
            for (int i = 0; i < 4; i++) { fingers[i] = this.hand.getChild("finger" + i); tips[i] = fingers[i].getChild("tip"); }
        }
        @Override public void render(GraveHandsEntity spell, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = spell.tickCount + partial, burst = age - GraveHandsEntity.WARNING, open = ease(age / 8) * (1 - ease(spell.fading(partial, 6)));
            Matrix4f matrix = pose.last().pose();
            VertexConsumer dark = buffers.getBuffer(SlashRenderType.BLADE);
            double radius = GraveHandsEntity.RADIUS * open;
            if (radius > 0.1) {
                for (double r = 0.1; r < radius * 0.94; r += 0.12) ring(dark, matrix, r, 0.075, 14, 6, 20, 215, 0.02);
                float beat = burst < 0 ? 0.5F + 0.5F * Mth.sin(age * age * 0.045F) : 1;   // beating faster and faster until they come
                ring(dark, matrix, radius, 0.05, (int) Mth.lerp(beat, 90, 190), (int) Mth.lerp(beat, 40, 110), (int) Mth.lerp(beat, 150, 255), 230, 0.04);
            }
            VertexConsumer flesh = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
            for (int i = 0; i < COUNT; i++) {
                float turn = i * 360F / COUNT + (i % 2) * 14, far = i % 2 == 0 ? 1.18F : 0.72F, late = (i * 5 % 8) * 0.35F;
                // fingertips first, scratching at the air; then the whole arm at once
                float out = 0.24F * ease((age - 11 - late) / 6) + 0.76F * ease((burst + 1.5F - late * 0.5F) / 3);
                out *= 1 - ease(spell.fading(partial, GraveHandsEntity.SINK) * 1.15F);
                if (out <= 0.01F) continue;
                float grip = ease((burst - 2) / 4), sway = Mth.sin(age * 0.55F + i * 2.1F);
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(turn)); pose.translate(0, -(1 - out) * 1.15F, far);
                pose.scale(-1.05F, -1.05F, 1.05F);
                arm.xRot = 0.5F * grip + sway * 0.05F; arm.zRot = sway * 0.12F * (1 - grip * 0.6F) + (i % 3 - 1) * 0.12F;   // leaning in over their prey
                hand.xRot = 0.35F * grip + 0.12F * Mth.sin(age * 0.8F + i);
                for (int f = 0; f < 4; f++) {
                    fingers[f].xRot = Mth.lerp(grip, -0.25F + 0.2F * Mth.sin(age * 0.9F + f + i), 0.75F); fingers[f].zRot = (f - 1.5F) * 0.14F * (1 - grip * 0.5F);
                    tips[f].xRot = Mth.lerp(grip, 0.15F, 0.85F);
                }
                thumb.zRot = Mth.lerp(grip, 0.95F, 0.6F); thumb.xRot = 0.5F * grip;
                arm.render(pose, flesh, light, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
    }

    /** Three ribs, bending over towards the one they guard. */
    public static class Rib extends Spell<BoneRibEntity> {
        private final ModelPart root; private final ModelPart[] pieces = new ModelPart[4];
        public Rib(EntityRendererProvider.Context context) {
            super(context);
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition at = mesh.getRoot().addOrReplaceChild("piece0", CubeListBuilder.create().texOffs(32, 0).addBox(-1.5F, -11, -2, 3, 15, 4), PartPose.ZERO);
            at = at.addOrReplaceChild("piece1", CubeListBuilder.create().texOffs(46, 0).addBox(-1.5F, -10, -2, 3, 12, 4, new CubeDeformation(-0.2F)), PartPose.offset(0, -10.5F, 0));
            at = at.addOrReplaceChild("piece2", CubeListBuilder.create().texOffs(32, 20).addBox(-1.5F, -9, -1.5F, 3, 11, 3, new CubeDeformation(-0.4F)), PartPose.offset(0, -9, 0));
            at.addOrReplaceChild("piece3", CubeListBuilder.create().texOffs(46, 20).addBox(-1, -8, -1, 2, 10, 2, new CubeDeformation(-0.2F)), PartPose.offset(0, -7.6F, 0));
            root = LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("piece0");
            pieces[0] = root; for (int i = 1; i < 4; i++) pieces[i] = pieces[i - 1].getChild("piece" + i);
        }
        @Override public void render(BoneRibEntity rib, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = rib.tickCount + partial, down = ease(rib.fading(partial, BoneRibEntity.SINK));
            float knock = rib.sinceKnock() + partial, shake = knock < 8 ? Mth.sin(knock * 2.6F) * 0.09F * (1 - knock / 8) : 0;
            VertexConsumer bone = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
            for (int i = 0; i < 3; i++) {
                float up = Mth.clamp((age - i * 0.8F) / BoneRibEntity.RISE, 0, 1); up = 1 - (1 - up) * (1 - up) * (1 - up);   // they shoot up and settle
                float size = i == 1 ? 1.08F : 0.96F, out = up * (1 - down);
                if (out <= 0.01F) continue;
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(-rib.getYRot())); pose.translate((i - 1) * 0.34F, -(1 - out) * 2.6F, i == 1 ? 0.06F : 0);
                pose.scale(-size, -size, size);
                root.xRot = -0.16F + shake; root.zRot = (i - 1) * -0.07F;   // out a little at the foot, then over
                pieces[1].xRot = 0.2F; pieces[2].xRot = 0.32F; pieces[3].xRot = 0.42F;
                root.render(pose, bone, light, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
    }

    /** A black heart in shells of purple, with white threads wheeling round it; sent back, it burns white. */
    public static class Orb extends Spell<NegativeOrbEntity> {
        public Orb(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(NegativeOrbEntity orb, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = orb.tickCount + partial, size = orb.state() == NegativeOrbEntity.HELD ? 0.25F + 0.75F * ease(age / 20) : 1, beat = 1 + 0.06F * Mth.sin(age * 0.7F);
            boolean back = orb.state() == NegativeOrbEntity.RETURNED;
            Matrix4f matrix = pose.last().pose(); VertexConsumer glow = buffers.getBuffer(SlashRenderType.BLADE);
            Vec3 middle = ElectroniteEffects.transform(matrix, new Vec3(0, orb.getBbHeight() / 2, 0));
            ElectroniteEffects.sphere(glow, middle, matrix, 0.52 * size * beat, back ? 225 : 120, back ? 200 : 40, 255, 45);
            ElectroniteEffects.sphere(glow, middle, matrix, 0.42 * size * beat, back ? 235 : 90, back ? 215 : 25, back ? 255 : 190, 90);
            ElectroniteEffects.sphere(glow, middle, matrix, 0.31 * size, back ? 250 : 10, back ? 245 : 4, back ? 255 : 18, 255);
            for (int i = 0; i < 3; i++) {   // threads
                double tilt = i * Math.PI / 3, spin = age * (0.22 + 0.05 * i) * (back ? 2 : 1); Vec3 previous = null;
                for (int k = 0; k <= 9; k++) {
                    double a = spin + k * 0.28, x = Math.cos(a) * 0.46 * size, y = Math.sin(a) * 0.46 * size;
                    Vec3 point = ElectroniteEffects.transform(matrix, new Vec3(x * Math.cos(tilt), orb.getBbHeight() / 2 + y, x * Math.sin(tilt)));
                    if (previous != null) ElectroniteEffects.tube(glow, previous, point, 0.022 * size, 240, 225, 255, 40 + k * 22);
                    previous = point;
                }
            }
        }
    }

    /** A low wall of dark running outwards over the ground, with a bright foot. */
    public static class Pulse extends Spell<NegativePulseEntity> {
        public Pulse(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(NegativePulseEntity pulse, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float age = pulse.tickCount + partial, show = 1 - pulse.fading(partial, NegativePulseEntity.FADE);
            double radius = Math.max(0.3, NegativePulseEntity.front(age));
            Matrix4f matrix = pose.last().pose(); VertexConsumer glow = buffers.getBuffer(SlashRenderType.BLADE);
            int segments = 24 + (int) (radius * 6);
            Vec3[] foot = new Vec3[segments + 1], crest = new Vec3[segments + 1], wake = new Vec3[segments + 1];
            for (int i = 0; i <= segments; i++) {
                double a = i % segments * Math.PI * 2 / segments, x = Math.cos(a), z = Math.sin(a);
                double y = pulse.ground(pulse.getX() + x * radius, pulse.getZ() + z * radius) + 0.05, tall = 0.42 + 0.12 * Math.sin(a * 9 + age * 1.3) + 0.06 * Math.sin(a * 17 - age * 2.1);
                foot[i] = ElectroniteEffects.transform(matrix, new Vec3(x * radius, y, z * radius));
                crest[i] = ElectroniteEffects.transform(matrix, new Vec3(x * (radius - 0.18), y + tall, z * (radius - 0.18)));
                double behind = Math.max(0.05, radius - 1.3);
                wake[i] = ElectroniteEffects.transform(matrix, new Vec3(x * behind, pulse.ground(pulse.getX() + x * behind, pulse.getZ() + z * behind) + 0.03, z * behind));
            }
            for (int i = 0; i < segments; i++) {
                fade(glow, foot[i], foot[i + 1], wake[i + 1], wake[i], 20, 6, 34, (int) (190 * show));
                fade(glow, foot[i], foot[i + 1], crest[i + 1], crest[i], 60, 14, 110, (int) (235 * show));
                ElectroniteEffects.tube(glow, foot[i], foot[i + 1], 0.05, 190, 110, 255, (int) (240 * show));
                if (i % 6 < 2) ElectroniteEffects.tube(glow, crest[i], crest[i + 1], 0.02, 240, 225, 255, (int) (170 * show));
            }
        }
        /** Full along the first edge, gone at the other. */
        private static void fade(VertexConsumer vertices, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int r, int g, int bl, int alpha) {
            vertices.addVertex((float) a.x, (float) a.y, (float) a.z).setColor(r, g, bl, alpha); vertices.addVertex((float) b.x, (float) b.y, (float) b.z).setColor(r, g, bl, alpha);
            vertices.addVertex((float) c.x, (float) c.y, (float) c.z).setColor(r, g, bl, 0); vertices.addVertex((float) d.x, (float) d.y, (float) d.z).setColor(r, g, bl, 0);
        }
    }
}
