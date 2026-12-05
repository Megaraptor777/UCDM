package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.MonochromaticEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class MonochromaticArmLayer extends RenderLayer<MonochromaticEntity, MonochromaticModel> {
    public MonochromaticArmLayer(RenderLayerParent<MonochromaticEntity, MonochromaticModel> parent) { super(parent); }
    @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MonochromaticEntity entity,
                                 float swing, float amount, float partialTick, float age, float yaw, float pitch) {
        Vec3 left = getParentModel().armEmitterModelPosition(false), right = getParentModel().armEmitterModelPosition(true);
        Vector3f first = pose.last().pose().transformPosition(new Vector3f((float) left.x, (float) left.y, (float) left.z));
        Vector3f second = pose.last().pose().transformPosition(new Vector3f((float) right.x, (float) right.y, (float) right.z));
        SolarBeamRenderer.attachArms(entity, new Vec3(first.x, first.y, first.z), new Vec3(second.x, second.y, second.z));
    }
}
