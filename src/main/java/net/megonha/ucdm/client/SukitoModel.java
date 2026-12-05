package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.SukitoEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Sukito, an orange-juice box with legs, arms and a straw.
 */
public class SukitoModel extends HierarchicalModel<SukitoEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "sukito"), "main");
    final ModelPart root, bounce, body, arm1, arm2, leg1, leg2;

    public SukitoModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        body = bounce.getChild("body");
        arm1 = bounce.getChild("arm1");
        arm2 = bounce.getChild("arm2");
        leg1 = bounce.getChild("leg1");
        leg2 = bounce.getChild("leg2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 36).addBox(-4F, 0.0F, -4F, 8F, 6F, 8F, new CubeDeformation(0.0F))
				.texOffs(0, 18).addBox(-5F, -8F, -5F, 10F, 8F, 10F, new CubeDeformation(0.0F))
				.texOffs(0, 0).addBox(-6F, -16F, -5F, 12F, 8F, 10F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -12F, 0.0F));
		body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(44, 0).addBox(1F, -12F, -3F, 3F, 12F, 3F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -16F, 0.0F, 0.0F, 0.0F, 0.4363F));
		PartDefinition arm1 = bounce.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-4F, -16F, 0.0F));
		arm1.addOrReplaceChild("arm1_r1", CubeListBuilder.create().texOffs(32, 36).addBox(-2F, -3F, -1F, 3F, 13F, 3F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2F, 1F, 0.0F, 0.0F, 0.0F, 0.6545F));
		PartDefinition arm2 = bounce.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(4F, -16F, 0.0F));
		arm2.addOrReplaceChild("arm2_r1", CubeListBuilder.create().texOffs(40, 18).addBox(-1F, -3F, -1F, 3F, 13F, 3F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2F, 1F, 0.0F, 0.0F, 0.0F, -0.6545F));
		PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
				.texOffs(44, 34).addBox(-3F, 6F, -3F, 3F, 2F, 5F, new CubeDeformation(0.0F))
				.texOffs(44, 48).addBox(-3F, -1F, -1F, 3F, 7F, 3F, new CubeDeformation(0.0F)), PartPose.offset(-2F, -8F, 0.0F));
		PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
				.texOffs(44, 41).addBox(0.0F, 6F, -3F, 3F, 2F, 5F, new CubeDeformation(0.0F))
				.texOffs(0, 50).addBox(0.0F, -1F, -1F, 3F, 7F, 3F, new CubeDeformation(0.0F)), PartPose.offset(2F, -8F, 0.0F));
        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override public ModelPart root() { return root; }

    /** A stiff waddle with swinging arms; it winds an arm back and hurls an ice cube, and bobs while idle. */
    @Override public void setupAnim(SukitoEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float gait = swing * 0.8F;
        leg1.xRot = Mth.cos(gait) * 0.9F * amount;
        leg2.xRot = Mth.cos(gait + Mth.PI) * 0.9F * amount;
        arm1.xRot = Mth.cos(gait + Mth.PI) * 0.6F * amount;
        arm2.xRot = Mth.cos(gait) * 0.6F * amount;
        body.zRot = Mth.sin(gait) * 0.06F * amount;
        bounce.y -= Math.abs(Mth.cos(gait)) * 1.2F * amount;
        float still = 1 - amount;
        body.yRot = yaw * Mth.DEG_TO_RAD * 0.5F;
        body.xRot = pitch * Mth.DEG_TO_RAD * 0.2F;
        bounce.y -= Mth.sin(age * 0.1F) * 0.5F * still;
        arm1.zRot = Mth.sin(age * 0.08F) * 0.05F * still; arm2.zRot = -Mth.sin(age * 0.08F) * 0.05F * still;
        if (attackTime > 0) {
            float s = Mth.sin(attackTime * Mth.PI);
            arm1.xRot -= 1.2F * s; arm2.xRot -= 1.2F * s; body.xRot += 0.2F * s;
        }
        if (entity.throwAnimation.isStarted()) {
            entity.throwAnimation.updateTime(age, 1);
            float t = entity.throwAnimation.getAccumulatedTime() / 1000F / 0.7F;
            if (t >= 1) entity.throwAnimation.stop();
            else {
                float wind = t < 0.55F ? Mth.sin(t / 0.55F * Mth.HALF_PI) : 0;
                float hurl = t < 0.55F ? 0 : Mth.sin((t - 0.55F) / 0.45F * Mth.PI);
                if (t < 0.55F) arm1.xRot = Mth.lerp(wind, arm1.xRot, -2.6F);
                else arm1.xRot = -2.6F + 2.9F * Mth.sin((t - 0.55F) / 0.45F * Mth.HALF_PI);
                body.yRot += 0.35F * wind - 0.3F * hurl;
            }
        }
    }
}
