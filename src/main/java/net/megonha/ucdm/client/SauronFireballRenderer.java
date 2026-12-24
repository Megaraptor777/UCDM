package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.SaurophaganaxRenderers.BallModel;
import net.megonha.ucdm.entity.SauronFireballEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Made In Sauron's fireball: cracked black rock, molten inside, tumbling at the head of a comet's tail; the tail burns gold once it is struck back at him. */
public class SauronFireballRenderer extends EntityRenderer<SauronFireballEntity> {
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static final ResourceLocation ROCK = texture("made_in_sauron_fireball"), GLOW = texture("made_in_sauron_fireball_glow");
    private static final float SCALE = 2;
    private final BallModel ball;

    public SauronFireballRenderer(EntityRendererProvider.Context context) { super(context); ball = new BallModel(context.bakeLayer(BallModel.MAGMA_LAYER)); }
    @Override public void render(SauronFireballEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = entity.tickCount + partial;
        pose.pushPose();
        pose.translate(0, entity.getBbHeight() / 2, 0);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer glow = buffers.getBuffer(SlashRenderType.BLADE);
        Vec3 center = ElectroniteEffects.transform(matrix, Vec3.ZERO), back = entity.getDeltaMovement().normalize().scale(-1);
        int green = entity.isReturned() ? 214 : 96, blue = entity.isReturned() ? 90 : 16;
        float flicker = 0.92F + 0.08F * Mth.sin(age * 1.9F);
        if (back.lengthSqr() > 0) for (int i = 0; i < 18; i++) {   // the tail: narrower, redder and fainter the further back
            double from = i * 0.25, wag = wag(age, i), next = wag(age, i + 1), thin = 1 - i / 18.0;
            Vec3 a = ElectroniteEffects.transform(matrix, back.scale(from).add(0, wag, 0)), b = ElectroniteEffects.transform(matrix, back.scale(from + 0.25).add(0, next, 0));
            ElectroniteEffects.tube(glow, a, b, 0.78 * thin * flicker, 255, (int) (green * thin), blue, (int) (90 * thin));
            ElectroniteEffects.tube(glow, a, b, 0.42 * thin * flicker, 255, Math.min(255, green + 90), blue + 50, (int) (150 * thin));
        }
        ElectroniteEffects.sphere(glow, center, matrix, 1.12 * flicker, 255, green, blue, 70);
        ElectroniteEffects.sphere(glow, center, matrix, 0.92, 255, Math.min(255, green + 70), blue + 30, 60);
        pose.mulPose(Axis.XP.rotationDegrees(age * 17)); pose.mulPose(Axis.ZP.rotationDegrees(age * 9));
        pose.scale(SCALE, SCALE, SCALE);
        ball.renderToBuffer(pose, buffers.getBuffer(ball.renderType(ROCK)), 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        ball.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(GLOW)), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        pose.popPose();
        super.render(entity, yaw, partial, pose, buffers, light);
    }
    private static double wag(float age, int i) { return Math.sin(age * 1.3 - i * 0.45) * 0.025 * i; }
    @Override public ResourceLocation getTextureLocation(SauronFireballEntity entity) { return ROCK; }
}
