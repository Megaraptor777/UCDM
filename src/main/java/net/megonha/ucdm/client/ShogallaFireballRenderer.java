package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.SaurophaganaxRenderers.BallModel;
import net.megonha.ucdm.entity.ShogallaFireballEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** What the Shogalla spits: a tumbling lump of scorched rock, cracked and burning inside, with a short tail of flames (Recursos/shogalla/gerar_itens.py). */
public class ShogallaFireballRenderer extends EntityRenderer<ShogallaFireballEntity> {
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static final ResourceLocation ROCK = texture("shogalla_fireball"), GLOW = texture("shogalla_fireball_glow");
    private final BallModel ball;

    public ShogallaFireballRenderer(EntityRendererProvider.Context context) { super(context); ball = new BallModel(context.bakeLayer(BallModel.MAGMA_LAYER)); }
    @Override public void render(ShogallaFireballEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = entity.tickCount + partial, grown = Math.min(1, 0.45F + age * 0.14F);   // it swells as it leaves the jaws
        pose.pushPose();
        pose.translate(0, entity.getBbHeight() / 2, 0);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer fire = buffers.getBuffer(SlashRenderType.BLADE);
        Vec3 center = ElectroniteEffects.transform(matrix, Vec3.ZERO), back = entity.getDeltaMovement().normalize().scale(-1);
        float flicker = 0.92F + 0.08F * Mth.sin(age * 1.9F), length = Math.min(1, age / 4);
        if (back.lengthSqr() > 0) for (int i = 0; i < 12; i++) {   // the tail: narrower, redder and fainter the further back
            double thin = (1 - i / 12.0) * grown, step = 0.24 * length;
            Vec3 a = ElectroniteEffects.transform(matrix, back.scale(i * step).add(0, wag(age, i), 0)), b = ElectroniteEffects.transform(matrix, back.scale((i + 1) * step).add(0, wag(age, i + 1), 0));
            ElectroniteEffects.tube(fire, a, b, 0.86 * thin * flicker, 236, (int) (40 + 60 * thin), 12, (int) (90 * thin));
            ElectroniteEffects.tube(fire, a, b, 0.46 * thin * flicker, 255, (int) (110 + 90 * thin), 40, (int) (150 * thin));
        }
        ElectroniteEffects.sphere(fire, center, matrix, 1.12 * grown * flicker, 240, 70, 14, 70);
        pose.mulPose(Axis.XP.rotationDegrees(age * 16)); pose.mulPose(Axis.ZP.rotationDegrees(age * 9));
        rock(pose, buffers, 1.75F * grown);
        pose.mulPose(Axis.YP.rotationDegrees(45)); pose.mulPose(Axis.XP.rotationDegrees(45));   // two cubes across each other: a rough ball
        rock(pose, buffers, 1.6F * grown);
        pose.popPose();
        super.render(entity, yaw, partial, pose, buffers, light);
    }
    private void rock(PoseStack pose, MultiBufferSource buffers, float scale) {
        pose.pushPose(); pose.scale(scale, scale, scale);
        ball.renderToBuffer(pose, buffers.getBuffer(ball.renderType(ROCK)), 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        ball.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(GLOW)), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        pose.popPose();
    }
    private static double wag(float age, int i) { return Math.sin(age * 1.3 - i * 0.45) * 0.025 * i; }
    @Override public ResourceLocation getTextureLocation(ShogallaFireballEntity entity) { return ROCK; }
}
