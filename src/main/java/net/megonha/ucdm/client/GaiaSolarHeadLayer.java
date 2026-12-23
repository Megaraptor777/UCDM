package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.entity.GaiaHeadGeometry;
import net.megonha.ucdm.entity.MaterNaturaGaiaEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Hands the beam renderer the jaws exactly where this frame drew them, in the same vertex space. */
public final class GaiaSolarHeadLayer extends RenderLayer<MaterNaturaGaiaEntity, BbEntityModel<MaterNaturaGaiaEntity>> {
    public GaiaSolarHeadLayer(RenderLayerParent<MaterNaturaGaiaEntity, BbEntityModel<MaterNaturaGaiaEntity>> parent) { super(parent); }

    @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MaterNaturaGaiaEntity gaia,
                                 float limbSwing, float limbAmount, float partialTick, float age, float headYaw, float headPitch) {
        if (!gaia.isCastingSolar()) return;
        var model = getParentModel();
        pose.pushPose();
        model.model().transformTo(pose, model.pose(), model.model().bone("cabeca"));
        Vec3 mouth = GaiaHeadGeometry.MOUTH_PIXELS;
        Vector3f point = pose.last().pose().transformPosition(new Vector3f((float) mouth.x / 16, (float) mouth.y / 16, (float) mouth.z / 16));
        pose.popPose();
        SolarBeamRenderer.attachHead(gaia, new Vec3(point.x, point.y, point.z));
    }
}
