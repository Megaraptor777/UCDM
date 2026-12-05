package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.MaterNaturaGaiaEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import org.joml.Vector3f;
import net.minecraft.world.phys.Vec3;

/** Capture the same vertex-space transform used by the head mesh, without reconstructing the renderer pose. */
public final class GaiaSolarHeadLayer extends RenderLayer<MaterNaturaGaiaEntity, MaterNaturaGaiaModel> {
    public GaiaSolarHeadLayer(RenderLayerParent<MaterNaturaGaiaEntity, MaterNaturaGaiaModel> parent) { super(parent); }

    @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MaterNaturaGaiaEntity gaia,
                                 float limbSwing, float limbAmount, float partialTick, float age, float headYaw, float headPitch) {
        Vec3 modelPoint = getParentModel().headEmitterModelPosition();
        Vector3f point = new Vector3f((float) modelPoint.x, (float) modelPoint.y, (float) modelPoint.z);
        pose.last().pose().transformPosition(point);
        SolarBeamRenderer.attachHead(gaia, new Vec3(point.x, point.y, point.z));
    }
}
