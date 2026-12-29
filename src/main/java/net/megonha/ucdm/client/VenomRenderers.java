package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.VenomBallEntity;
import net.megonha.ucdm.entity.VenomPoolEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The ball of venom a Giga Lurker spits and the pool it leaves (Recursos/giga_lurker/gerar_veneno.py). They do not shine: they are lit like all the rest. */
public final class VenomRenderers {
    private VenomRenderers() { }
    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }

    /** A big wobbling lump, smaller ones turning round it, and a tail of them left behind. */
    public static class Ball extends EntityRenderer<VenomBallEntity> {
        private static final ResourceLocation TEXTURE = id("venom_ball");
        public Ball(EntityRendererProvider.Context context) { super(context); shadowRadius = 1.2F; }
        @Override public void render(VenomBallEntity ball, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)); float age = ball.tickCount + partial, grown = Math.min(1, 0.45F + age * 0.11F); var v = ball.getDeltaMovement();
            pose.pushPose();
            pose.translate(0, ball.getBbHeight() / 2, 0);
            pose.mulPose(Axis.YP.rotationDegrees((float) (Mth.atan2(v.x, v.z) * Mth.RAD_TO_DEG))); pose.mulPose(Axis.XP.rotationDegrees((float) (-Mth.atan2(v.y, v.horizontalDistance()) * Mth.RAD_TO_DEG)));
            pose.scale(1.6F * grown, 1.6F * grown, 1.6F * grown);
            float wobble = 0.07F * Mth.sin(age * 0.9F);
            for (int i = 0; i < 9; i++) {   // the heart of it, four lumps round it and the four of the tail
                pose.pushPose();
                float turn = age * (i < 5 ? 13 : 19) + i * 90, size = i == 0 ? 1.15F : i < 5 ? 0.68F : 0.56F - 0.09F * (i - 5);
                pose.mulPose(Axis.ZP.rotationDegrees(turn));
                if (i > 0) pose.translate(i < 5 ? 0.42F : 0.14F, 0, i < 5 ? 0.12F * Mth.sin(age * 0.5F + i * 2) : -0.62F - 0.42F * (i - 5));
                pose.mulPose(Axis.XP.rotationDegrees(i == 0 ? age * 7 : turn * 0.7F)); pose.mulPose(Axis.YP.rotationDegrees(i * 31));
                pose.scale(size * (1 + wobble), size * (1 - wobble), size * (1 + wobble));
                NeonRenderers.cube(out, pose.last(), light);
                pose.popPose();
            }
            pose.popPose();
            super.render(ball, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(VenomBallEntity ball) { return TEXTURE; }
    }

    /** Laid over the ground as the Sauronyx's neon is. */
    public static class Pool extends EntityRenderer<VenomPoolEntity> {
        private static final ResourceLocation TEXTURE = id("venom_pool");
        public Pool(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(VenomPoolEntity pool, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            NeonRenderers.lay(pool, (float) VenomPoolEntity.RADIUS * 1.11F * pool.spread(partial), partial, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light);
        }
        @Override public ResourceLocation getTextureLocation(VenomPoolEntity pool) { return TEXTURE; }
    }
}
