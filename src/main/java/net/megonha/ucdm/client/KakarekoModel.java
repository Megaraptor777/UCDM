package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.KakarekoEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Converted from Recursos/Kakareko.bbmodel (Blockbench box-UV, 128x128). Blockbench's x and y axes are mirrored
 * into Minecraft model space, y measured down from 24 px; rotated cubes become pivoted "cube_rN" children.
 */
public class KakarekoModel extends HierarchicalModel<KakarekoEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "kakareko"), "main");
	private final ModelPart root;
	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart arm1;
	private final ModelPart arm2;
	private final ModelPart leg1;
	private final ModelPart leg2;
	private final ModelPart leg3;
	private final ModelPart leg4;

	public KakarekoModel(ModelPart root) {
		this.root = root;
		this.head = root.getChild("head");
		this.body = root.getChild("body");
		this.arm1 = root.getChild("arm1");
		this.arm2 = root.getChild("arm2");
		this.leg1 = root.getChild("leg1");
		this.leg2 = root.getChild("leg2");
		this.leg3 = root.getChild("leg3");
		this.leg4 = root.getChild("leg4");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create()
		.texOffs(44, 13).addBox(-3.0F, -3.0F, -6.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(62, 34).addBox(-2.0F, -7.0F, -5.0F, 4.0F, 4.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(46, 66).addBox(-2.0F, -2.0F, -12.0F, 4.0F, 5.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -15.0F, -4.0F));
		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create()
		.texOffs(28, 40).addBox(-3.0F, 10.0F, -3.0F, 6.0F, 10.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(0, 0).addBox(-3.0F, 11.0F, 3.0F, 6.0F, 9.0F, 16.0F, new CubeDeformation(0.0F))
		.texOffs(0, 25).addBox(0.0F, 1.0F, 3.0F, 0.0F, 10.0F, 14.0F, new CubeDeformation(0.0F))
		.texOffs(28, 25).addBox(-5.0F, 2.0F, -4.0F, 10.0F, 8.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(62, 25).addBox(-3.0F, -2.0F, -4.0F, 6.0F, 4.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(68, 14).addBox(-2.5F, -7.0F, -4.0F, 5.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -10.0F, 0.0F));
		PartDefinition arm1 = partdefinition.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-5.0F, -8.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r1", CubeListBuilder.create()
		.texOffs(66, 66).addBox(1.0F, -3.0F, -2.0F, 4.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, 1.0F, 0.0F, -0.5236F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r2", CubeListBuilder.create()
		.texOffs(66, 77).addBox(2.0F, 3.0F, -1.0F, 3.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, 1.0F, 0.0F, -0.5236F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r3", CubeListBuilder.create()
		.texOffs(26, 56).addBox(2.0F, 11.0F, -4.0F, 3.0F, 4.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, 1.0F, 0.0F, -0.5236F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r4", CubeListBuilder.create()
		.texOffs(28, 78).addBox(2.0F, 11.0F, -6.0F, 3.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, 1.0F, 0.0F, -0.5236F, 0.0F, 0.0F));
		PartDefinition arm2 = partdefinition.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(5.0F, -8.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r5", CubeListBuilder.create()
		.texOffs(20, 67).addBox(-5.0F, -3.0F, -2.0F, 4.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, 1.0F, 0.0F, -0.5236F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r6", CubeListBuilder.create()
		.texOffs(14, 78).addBox(-5.0F, 3.0F, -1.0F, 3.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, 1.0F, 0.0F, -0.5236F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r7", CubeListBuilder.create()
		.texOffs(0, 62).addBox(-5.0F, 11.0F, -4.0F, 3.0F, 4.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, 1.0F, 0.0F, -0.5236F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r8", CubeListBuilder.create()
		.texOffs(78, 34).addBox(-5.0F, 11.0F, -6.0F, 3.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, 1.0F, 0.0F, -0.5236F, 0.0F, 0.0F));
		PartDefinition leg1 = partdefinition.addOrReplaceChild("leg1", CubeListBuilder.create()
		.texOffs(78, 42).addBox(-2.95F, 14.0F, -2.2F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-3.0F, 8.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r9", CubeListBuilder.create()
		.texOffs(44, 0).addBox(-2.975F, 3.0F, 2.0F, 3.0F, 3.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.0F, -1.0F, -1.1781F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r10", CubeListBuilder.create()
		.texOffs(70, 0).addBox(-3.0F, -4.0F, -2.0F, 3.0F, 10.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.0F, -1.0F, -0.5672F, 0.0F, 0.0F));
		PartDefinition leg2 = partdefinition.addOrReplaceChild("leg2", CubeListBuilder.create()
		.texOffs(78, 47).addBox(-0.05F, 14.0F, -2.2F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(3.0F, 8.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r11", CubeListBuilder.create()
		.texOffs(0, 49).addBox(-0.025F, 3.0F, 2.0F, 3.0F, 3.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.0F, -1.0F, -1.1781F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r12", CubeListBuilder.create()
		.texOffs(0, 73).addBox(0.0F, -4.0F, -2.0F, 3.0F, 10.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.0F, -1.0F, -0.5672F, 0.0F, 0.0F));
		PartDefinition leg3 = partdefinition.addOrReplaceChild("leg3", CubeListBuilder.create()
		.texOffs(78, 52).addBox(-2.95F, 14.0F, -2.2F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-3.0F, 8.0F, 14.0F));
		leg3.addOrReplaceChild("cube_r13", CubeListBuilder.create()
		.texOffs(52, 40).addBox(-2.975F, 3.0F, 2.0F, 3.0F, 3.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.0F, -1.0F, -1.1781F, 0.0F, 0.0F));
		leg3.addOrReplaceChild("cube_r14", CubeListBuilder.create()
		.texOffs(38, 77).addBox(-3.0F, -4.0F, -2.0F, 3.0F, 10.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.0F, -1.0F, -0.5672F, 0.0F, 0.0F));
		PartDefinition leg4 = partdefinition.addOrReplaceChild("leg4", CubeListBuilder.create()
		.texOffs(78, 57).addBox(-0.05F, 14.0F, -2.2F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(3.0F, 8.0F, 14.0F));
		leg4.addOrReplaceChild("cube_r15", CubeListBuilder.create()
		.texOffs(52, 53).addBox(-0.025F, 3.0F, 2.0F, 3.0F, 3.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.0F, -1.0F, -1.1781F, 0.0F, 0.0F));
		leg4.addOrReplaceChild("cube_r16", CubeListBuilder.create()
		.texOffs(52, 77).addBox(0.0F, -4.0F, -2.0F, 3.0F, 10.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.0F, -1.0F, -0.5672F, 0.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 128, 128);
	}

	@Override public ModelPart root() { return root; }

	@Override public void setupAnim(KakarekoEntity entity, float swing, float amount, float age, float yaw, float pitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		animate(entity.deathAnimation, BossDeathAnimation.DEATH, age);
		animate(entity.idleAnimation, KakarekoAnimation.IDLE, age);
		if (!entity.isChanneling()) animateWalk(amount > 0.35F ? KakarekoAnimation.RUN : KakarekoAnimation.WALK, swing, amount, 2F, 2.5F);
		animate(entity.castAnimation, KakarekoAnimation.CAST, age);
		animate(entity.attackAnimation, KakarekoAnimation.ATTACK, age);
		head.yRot += Mth.clamp(yaw, -40, 40) * Mth.DEG_TO_RAD;
		head.xRot += Mth.clamp(pitch, -30, 30) * Mth.DEG_TO_RAD;
	}
}
