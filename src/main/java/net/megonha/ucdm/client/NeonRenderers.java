package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.NeonPuddleEntity;
import net.megonha.ucdm.entity.NeonSpitEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** The neon a Sauronyx, or a Rusted, spits, and the puddle it leaves (Recursos/sauronyx/gerar_neon.py). Both shine in the dark. */
public final class NeonRenderers {
    private NeonRenderers() { }
    private static final int BRIGHT = 0xF000F0, FRAMES = 4;
    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float u, float v, int light, Direction face) {
        out.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, face.getStepX(), face.getStepY(), face.getStepZ());
    }

    /** A lump of it, a block wide. */
    static void cube(VertexConsumer out, PoseStack.Pose pose, int light) {
        for (Direction face : Direction.values()) {
            var n = face.step(); var a = (face.getAxis() == Direction.Axis.Y ? Direction.EAST : Direction.UP).step(); var b = new org.joml.Vector3f(n).cross(a);
            for (int i = 0; i < 4; i++) {
                float s = i == 1 || i == 2 ? 0.5F : -0.5F, t = i >= 2 ? 0.5F : -0.5F;
                vertex(out, pose, n.x * 0.5F + a.x * s + b.x * t, n.y * 0.5F + a.y * s + b.y * t, n.z * 0.5F + a.z * s + b.z * t, s + 0.5F, t + 0.5F, light, face);
            }
        }
    }
    /** A puddle laid over the tops of the blocks under it, as shadows are: a picture of {@link #FRAMES} frames, one under the other. */
    static void lay(Entity puddle, float r, float partial, PoseStack pose, VertexConsumer out, int light) {
        if (r <= 0.05F) return;
        int frame = (int) ((puddle.tickCount + partial) / 5) % FRAMES; double px = puddle.getX(), py = puddle.getY(), pz = puddle.getZ();
        float lift = 0.02F + (puddle.getId() & 3) * 0.004F; BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(px - r); x <= Mth.floor(px + r); x++) for (int z = Mth.floor(pz - r); z <= Mth.floor(pz + r); z++) {
            double top = top(puddle, at, x, z); if (Double.isNaN(top)) continue;
            float x0 = (float) Math.max(x - px, -r), x1 = (float) Math.min(x + 1 - px, r), z0 = (float) Math.max(z - pz, -r), z1 = (float) Math.min(z + 1 - pz, r), y = (float) (top - py) + lift;
            float u0 = x0 / r / 2 + 0.5F, u1 = x1 / r / 2 + 0.5F, v0 = (frame + z0 / r / 2 + 0.5F) / FRAMES, v1 = (frame + z1 / r / 2 + 0.5F) / FRAMES;
            PoseStack.Pose last = pose.last();
            vertex(out, last, x0, y, z0, u0, v0, light, Direction.UP); vertex(out, last, x0, y, z1, u0, v1, light, Direction.UP); vertex(out, last, x1, y, z1, u1, v1, light, Direction.UP); vertex(out, last, x1, y, z0, u1, v0, light, Direction.UP);
        }
    }
    /** The top of the highest block of that column no more than a block and a half from the puddle's own height; NaN if there is none. */
    private static double top(Entity puddle, BlockPos.MutableBlockPos at, int x, int z) {
        int from = Mth.floor(puddle.getY() + 0.6);
        for (int down = 0; down < 3; down++) {
            var shape = puddle.level().getBlockState(at.set(x, from - down, z)).getCollisionShape(puddle.level(), at);
            if (!shape.isEmpty()) { double top = at.getY() + shape.max(Direction.Axis.Y); return top > puddle.getY() + 1.1 ? Double.NaN : top; }
        }
        return Double.NaN;
    }

    /** Three lumps that turn round each other, stretched along the way they fly. */
    public static class Spit extends EntityRenderer<NeonSpitEntity> {
        private static final ResourceLocation GREEN = id("sauronyx_spit"), ORANGE = id("rusted_spit");
        public Spit(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(NeonSpitEntity spit, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(spit))); float age = spit.tickCount + partial;
            var v = spit.getDeltaMovement();
            pose.pushPose();
            pose.translate(0, spit.getBbHeight() / 2, 0);
            pose.mulPose(Axis.YP.rotationDegrees((float) (Mth.atan2(v.x, v.z) * Mth.RAD_TO_DEG))); pose.mulPose(Axis.XP.rotationDegrees((float) (-Mth.atan2(v.y, v.horizontalDistance()) * Mth.RAD_TO_DEG)));
            pose.scale(1, 1, 1.25F);
            for (int i = 0; i < 3; i++) {
                pose.pushPose();
                float turn = age * 21 + i * 120, size = 0.62F - 0.13F * i;
                pose.mulPose(Axis.ZP.rotationDegrees(turn)); pose.translate(i == 0 ? 0 : 0.24F, 0, -0.34F * i);
                pose.mulPose(Axis.XP.rotationDegrees(turn * 0.6F)); pose.scale(size, size, size);
                cube(out, pose.last(), BRIGHT);
                pose.popPose();
            }
            pose.popPose();
            super.render(spit, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(NeonSpitEntity spit) { return spit.rusted() ? ORANGE : GREEN; }
    }

    /** Laid over the tops of the blocks under it, as shadows are. */
    public static class Puddle extends EntityRenderer<NeonPuddleEntity> {
        private static final ResourceLocation GREEN = id("sauronyx_puddle"), ORANGE = id("rusted_puddle");
        public Puddle(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(NeonPuddleEntity puddle, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            lay(puddle, 2 * puddle.spread(partial), partial, pose, buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(puddle))), BRIGHT);
        }
        @Override public ResourceLocation getTextureLocation(NeonPuddleEntity puddle) { return puddle.rusted() ? ORANGE : GREEN; }
    }
}
