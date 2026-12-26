package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.RepolhisoEntity;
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
 * Repolhiso (Blockbench export, wrapped in a "bounce" pivot on the ground). Animated by hand in code: it hops on its
 * stubby feet, squashing on landing and stretching in the air, wobbles side to side, breathes when still and waves
 * its two little leaves around.
 */
public class RepolhisoModel extends HierarchicalModel<RepolhisoEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "repolhiso"), "main");
    private final ModelPart root, bounce, head, rightLeg, leftLeg, leafA, leafB;

    public RepolhisoModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        head = bounce.getChild("head");
        rightLeg = bounce.getChild("right_leg");
        leftLeg = bounce.getChild("left_leg");
        leafA = head.getChild("cube_r1");
        leafB = head.getChild("cube_r2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
		PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition head = bounce.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5.0F, -9.0F, -4.0F, 10.0F, 8.0F, 8.0F, new CubeDeformation(0.0F))
				.texOffs(18, 26).addBox(-4.0F, -9.0F, 4.0F, 8.0F, 8.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(0, 25).addBox(-4.0F, -9.0F, -5.0F, 8.0F, 8.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(24, 17).addBox(-4.0F, -10.0F, -4.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
				.texOffs(0, 16).addBox(-4.0F, -1.0F, -4.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
				.texOffs(0, 16).addBox(-1.0F, -11.0F, -1.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -3.0F, 0.0F));
		head.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(28, 6).addBox(-1.0F, -1.0F, 0.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, -11.0F, -0.5F, 0.0F, 0.0F, -0.48F));
		head.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(28, 4).addBox(-3.0F, -1.0F, 0.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, -11.0F, -0.5F, 0.0F, 0.0F, 0.48F));
		PartDefinition right_leg = bounce.addOrReplaceChild("right_leg", CubeListBuilder.create()
				.texOffs(0, 4).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(32, 31).addBox(-1.0F, 2.0F, -3.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-1.5F, -3.0F, 0.0F));
		PartDefinition left_leg = bounce.addOrReplaceChild("left_leg", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(32, 12).addBox(-1.0F, 2.0F, -3.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(1.5F, -3.0F, 0.0F));
        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override public ModelPart root() { return root; }

    @Override public void setupAnim(RepolhisoEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float still = 1 - amount, gait = swing * 0.9F;
        float hop = Math.abs(Mth.sin(gait)) * amount;                      // 0 at each landing, 1 at the top of a hop
        float breathe = Mth.sin(age * 0.12F) * 0.04F * still;
        bounce.y -= hop * 2.4F;
        float stretch = 1 + breathe + (hop - 0.45F) * 0.22F * amount;      // squash on landing, stretch in the air
        bounce.yScale = stretch; bounce.xScale = bounce.zScale = 1 / Mth.sqrt(stretch);
        bounce.zRot = Mth.sin(gait) * 0.14F * amount + Mth.sin(age * 0.07F) * 0.04F * still;
        bounce.xRot = 0.12F * amount;                                      // leans into the run
        rightLeg.xRot = Mth.cos(gait) * 1.1F * amount;
        leftLeg.xRot = -Mth.cos(gait) * 1.1F * amount;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.4F;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.25F;
        // Curious head tilt now and then while idle.
        head.zRot = Mth.sin(age * 0.045F) * Mth.sin(age * 0.011F) * 0.18F * still;
        float flutter = Mth.sin(age * 0.25F) * 0.12F + hop * 0.35F;
        leafA.zRot += flutter; leafB.zRot -= flutter;
        leafA.xRot += Mth.sin(age * 0.19F + 1) * 0.08F; leafB.xRot -= Mth.sin(age * 0.21F) * 0.08F;
        HurtReaction.recoil(this, entity, age);
    }
}
