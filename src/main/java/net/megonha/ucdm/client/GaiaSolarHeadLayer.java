package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.entity.MaterNaturaGaiaEntity;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The light of the Solar Ray in her throat; hands the beam renderer the throat exactly where this frame drew it, in the same vertex space. */
public final class GaiaSolarHeadLayer extends RenderLayer<MaterNaturaGaiaEntity, BbEntityModel<MaterNaturaGaiaEntity>> {
    /** Her mouth, and how far her neck and her head go to point it. */
    static final MouthAim MOUTH = new MouthAim(new String[]{"pescoco_1", "pescoco_2", "pescoco_3", "pescoco_4", "cabeca"}, new float[]{20, 26, 28, 30, 60}, new Vector3f(0, 108.8F, -66), new Vector3f(0, 98.5F, -82));
    private static final RenderType THROAT = RenderType.eyes(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/mater_natura_gaia_throat.png"));
    public GaiaSolarHeadLayer(RenderLayerParent<MaterNaturaGaiaEntity, BbEntityModel<MaterNaturaGaiaEntity>> parent) { super(parent); }

    @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MaterNaturaGaiaEntity gaia,
                                 float limbSwing, float limbAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (!gaia.isCastingSolar()) return;
        var model = getParentModel();
        float t = gaia.animationTicks(partialTick), glow = Mth.clamp((t - 6) / 12, 0, 1) * Mth.clamp((106 - t) / 6, 0, 1) * (0.85F + 0.15F * Mth.sin(age * 1.3F));
        if (glow > 0.02F && !gaia.isInvisible()) {
            int level = (int) (255 * glow);
            model.model().render(pose, buffers.getBuffer(THROAT), model.pose(), model.model().bone("cabeca"), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | level << 16 | level << 8 | level);
        }
        if (t >= 19 && !gaia.ray.flashed && gaia.ray.lips != null) {   // the instant before it leaves
            Vec3 lips = gaia.ray.lips; gaia.ray.flashed = true;
            gaia.level().addParticle(ParticleTypes.FLASH, lips.x, lips.y, lips.z, 0, 0, 0);
            ElectroniteEffects.receive(new EnergySpherePayload(lips, 3, 0xFFE070, 10));
        }
        pose.pushPose();
        MOUTH.toThroat(pose, model.model(), model.pose());
        Vector3f point = pose.last().pose().transformPosition(new Vector3f());
        pose.popPose();
        SolarBeamRenderer.attachHead(gaia, new Vec3(point.x, point.y, point.z));
    }
}
