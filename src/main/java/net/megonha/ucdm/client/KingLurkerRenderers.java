package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.megonha.ucdm.entity.KingLurkerEntity;
import net.megonha.ucdm.entity.MegahornEntity;
import net.megonha.ucdm.entity.MegahornMissileEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** King Lurker (twice the model's size) with his glowing eyes and forehead, his Megahorn soldiers (40%) and their fist missiles. */
public final class KingLurkerRenderers {
    private KingLurkerRenderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static final ResourceLocation KING = texture("king_lurker"), KING_GLOW = texture("king_lurker_glow"),
            MEGAHORN = texture("megahorn"), MEGAHORN_GLOW = texture("megahorn_glow");

    public static class Boss extends MobRenderer<KingLurkerEntity, KingLurkerModel> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new KingLurkerModel(context.bakeLayer(KingLurkerModel.LAYER_LOCATION)), 3.2F);
            addLayer(new RenderLayer<>(this) {
                /** Red eyes and the violet gem on the forehead, which blazes while the Gamma Ray charges and fires. */
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, KingLurkerEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    float gamma = entity.cast() == KingLurkerEntity.GAMMA ? 1 : 0;
                    int level = (int) (255 * Mth.clamp(0.7F + 0.15F * Mth.sin(age * 0.2F) + 0.3F * gamma, 0, 1));
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(KING_GLOW)), 0xF00000, OverlayTexture.NO_OVERLAY,
                            0xFF000000 | level << 16 | level << 8 | level);
                }
            });
            addLayer(new ForeheadLayer(this));
        }
        @Override protected void scale(KingLurkerEntity entity, PoseStack pose, float partial) { pose.scale(2, 2, 2); }
        @Override public ResourceLocation getTextureLocation(KingLurkerEntity entity) { return KING; }
        @Override protected float getFlipDegrees(KingLurkerEntity entity) { return 0; }
    }
    /** Records where the forehead is this frame, so the three Gamma Ray beams leave exactly from it. */
    static class ForeheadLayer extends RenderLayer<KingLurkerEntity, KingLurkerModel> {
        ForeheadLayer(RenderLayerParent<KingLurkerEntity, KingLurkerModel> parent) { super(parent); }
        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, KingLurkerEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
            pose.pushPose(); getParentModel().translateToForehead(pose);
            Vector3f point = new Vector3f(); pose.last().pose().transformPosition(point);
            for (int i = 0; i < KingLurkerEntity.GAMMA_TARGETS; i++)
                ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.FOREHEAD + i, new Vec3(point.x, point.y, point.z));
            pose.popPose();
        }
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
