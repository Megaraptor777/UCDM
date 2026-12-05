package net.megonha.ucdm.client;

import java.util.ArrayList;
import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.PenasydEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public class PenasydArmLayer extends RenderLayer<PenasydEntity, PenasydModel> {
    public PenasydArmLayer(RenderLayerParent<PenasydEntity, PenasydModel> parent) { super(parent); }
    @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, PenasydEntity entity,
                                 float swing, float amount, float partial, float age, float yaw, float pitch) {
        var points = new ArrayList<Vec3>();
        for (int arm = 0; arm < 4; arm++) {
            Vec3 p = getParentModel().armEmitterModelPosition(arm);
            Vector3f point = pose.last().pose().transformPosition(new Vector3f((float) p.x, (float) p.y, (float) p.z));
            points.add(new Vec3(point.x, point.y, point.z));
        }
        SolarBeamRenderer.attachGoldArms(entity, points);
    }
}
