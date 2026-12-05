package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.MadeInSauronEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Made In Sauron, from the original Blockbench export (Recursos/MadeInSauron.java), rebuilt as a proper skeleton: the
 * neck carries the head, the tail is a chain of four segments and the front legs ("arm1"/"arm2" in the export) hang from the chest, so every pose of
 * the body drags them along naturally and each can move on its own (the cubes and UVs are unchanged; only their pivots
 * were regrouped). The dorsal sail is a zero-thickness plane: it is split into two faces 0.5 px apart so its sides
 * never z-fight.
 */
public class MadeInSauronModel extends HierarchicalModel<MadeInSauronEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "made_in_sauron"), "main");
	private final ModelPart root, head;

	public MadeInSauronModel(ModelPart root) {
		this.root = root;
		this.head = root.getChild("body").getChild("neck").getChild("head");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 48).addBox(-4.5F, -6.0F, -9.0F, 9.0F, 13.0F, 16.0F, new CubeDeformation(0.0F))
		.texOffs(0, 0).addBox(0.5F, -24.0F, -15.0F, 0.0F, 20.0F, 28.0F, new CubeDeformation(0.25F, 0.0F, 0.0F)), PartPose.offset(0.0F, 6.0F, 4.0F));
		body.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(94, 72).addBox(-5.0F, -8.0F, -5.0F, 10.0F, 12.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 3.0F, -8.0F, -0.1745F, 0.0F, 0.0F));
		body.addOrReplaceChild("chest_front", CubeListBuilder.create().texOffs(50, 48).addBox(-4.0F, -6.0F, -14.0F, 9.0F, 10.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 3.0F, -8.0F, -0.6109F, 0.0F, 0.0F));
		body.addOrReplaceChild("hips", CubeListBuilder.create().texOffs(42, 94).addBox(-5.0F, -8.0F, -5.0F, 10.0F, 12.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 3.0F, 6.0F, 0.1745F, 0.0F, 0.0F));

		// Neck (pivot at its base, in front of the chest) carrying the head.
		PartDefinition neck = body.addOrReplaceChild("neck", CubeListBuilder.create(), PartPose.offset(0.0F, -2.0F, -13.0F));
		neck.addOrReplaceChild("neck_lower", CubeListBuilder.create().texOffs(50, 72).addBox(-3.0F, -4.0F, -14.0F, 8.0F, 8.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, -1.0F, -4.0F, -1.0036F, 0.0F, 0.0F));
		neck.addOrReplaceChild("neck_upper", CubeListBuilder.create().texOffs(100, 0).addBox(-2.0F, -3.0F, -9.0F, 7.0F, 7.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, -10.0F, -10.0F, -1.2217F, 0.0F, 0.0F));
		PartDefinition head = neck.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, -17.0F, -14.0F));
		head.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(42, 77).addBox(1.0F, -9.0F, -19.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(124, 26).addBox(1.0F, -6.0F, -19.0F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, -3.8F, 3.5F, 0.0436F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(32, 116).addBox(-0.5F, -2.5F, -5.0F, 1.0F, 5.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, -7.5586F, -6.2304F, 0.5182F, 0.1526F, 0.5298F));
		head.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(106, 115).addBox(-0.5F, -2.5F, -5.0F, 1.0F, 5.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, -7.5586F, -6.2304F, 0.5182F, -0.1526F, -0.5298F));
		head.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(0, 99).addBox(-1.0F, -4.0F, -20.0F, 6.0F, 8.0F, 10.0F, new CubeDeformation(0.0F))
		.texOffs(96, 46).addBox(-2.0F, -5.0F, -10.0F, 8.0F, 9.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, -4.0F, 4.0F, 0.0436F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(96, 65).mirror().addBox(-6.0F, -5.0F, -5.0F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(94, 132).mirror().addBox(-3.0F, -8.0F, -5.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(94, 132).addBox(-20.0F, -8.0F, -5.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(96, 65).addBox(-20.0F, -5.0F, -5.0F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(10.0F, -3.0F, 5.0F, 0.0436F, 0.0F, 0.0F));

		// Tail: four chained segments, each pivoting where the previous one ends.
		PartDefinition tail1 = body.addOrReplaceChild("tail1", CubeListBuilder.create(), PartPose.offset(0.0F, 1.0F, 11.0F));
		tail1.addOrReplaceChild("tail1_cube", CubeListBuilder.create().texOffs(56, 0).addBox(-4.0F, -8.0F, -8.0F, 9.0F, 10.0F, 13.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 1.0F, 6.0F, 0.2182F, 0.0F, 0.0F));
		PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create(), PartPose.offset(0.0F, -2.0F, 10.0F));
		tail2.addOrReplaceChild("tail2_cube", CubeListBuilder.create().texOffs(56, 23).addBox(-4.0F, -7.0F, -8.0F, 8.0F, 9.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -2.0F, 5.0F, 0.5672F, 0.0F, 0.0F));
		PartDefinition tail3 = tail2.addOrReplaceChild("tail3", CubeListBuilder.create(), PartPose.offset(0.0F, -7.0F, 9.0F));
		tail3.addOrReplaceChild("tail3_cube", CubeListBuilder.create().texOffs(0, 77).addBox(-4.0F, -6.0F, -8.0F, 7.0F, 8.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -4.0F, 4.0F, 0.9599F, 0.0F, 0.0F));
		PartDefinition tail4 = tail3.addOrReplaceChild("tail4", CubeListBuilder.create(), PartPose.offset(0.0F, -8.0F, 8.0F));
		tail4.addOrReplaceChild("tail4_cube", CubeListBuilder.create().texOffs(82, 94).addBox(-4.0F, -6.0F, -8.0F, 6.0F, 7.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -4.0F, 4.0F, 0.6981F, 0.0F, 0.0F));

		// Front legs, from the chest down to the ground (the export calls them arms).
		PartDefinition arm1 = body.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-5.0F, 3.0F, -9.0F));
		arm1.addOrReplaceChild("cube_r15", CubeListBuilder.create().texOffs(18, 117).addBox(-1.5125F, 2.7825F, -3.471F, 3.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.4875F, -1.7271F, -0.4306F, 0.48F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r16", CubeListBuilder.create().texOffs(130, 0).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 14.1303F, -5.0679F, 0.0873F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r17", CubeListBuilder.create().texOffs(128, 65).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 14.1303F, -4.0679F, 0.1007F, -0.5214F, -0.0503F));
		arm1.addOrReplaceChild("cube_r18", CubeListBuilder.create().texOffs(114, 65).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, 14.1303F, -4.0679F, 0.1007F, 0.5214F, 0.0503F));
		arm1.addOrReplaceChild("cube_r19", CubeListBuilder.create().texOffs(32, 109).addBox(-1.5F, -1.5F, -2.0F, 3.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(32, 99).addBox(-1.475F, -1.5F, 0.0F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 13.7835F, -3.1267F, 0.3927F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r20", CubeListBuilder.create().texOffs(122, 94).addBox(-1.5125F, 9.1473F, -10.9182F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.4875F, -1.7271F, -0.4306F, 0.6981F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r21", CubeListBuilder.create().texOffs(70, 130).addBox(-1.4875F, 7.2636F, 3.6268F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.4875F, -1.7271F, -0.4306F, -0.2182F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r22", CubeListBuilder.create().texOffs(100, 32).addBox(-2.5125F, -2.9869F, -2.381F, 5.0F, 8.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.4875F, -1.7271F, -0.4306F, 0.0436F, 0.0F, 0.0F));
		PartDefinition arm2 = body.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(5.0F, 3.0F, -9.0F));
		arm2.addOrReplaceChild("cube_r23", CubeListBuilder.create().texOffs(16, 128).addBox(-1.4875F, 2.7825F, -3.471F, 3.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.4875F, -1.7271F, -0.4306F, 0.48F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r24", CubeListBuilder.create().texOffs(54, 130).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 14.1303F, -5.0679F, 0.0873F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r25", CubeListBuilder.create().texOffs(132, 58).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 14.1303F, -4.0679F, 0.1007F, 0.5214F, 0.0503F));
		arm2.addOrReplaceChild("cube_r26", CubeListBuilder.create().texOffs(130, 8).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, 14.1303F, -4.0679F, 0.1007F, -0.5214F, -0.0503F));
		arm2.addOrReplaceChild("cube_r27", CubeListBuilder.create().texOffs(122, 42).addBox(-1.5F, -1.5F, -2.0F, 3.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(32, 104).addBox(-1.525F, -1.5F, 0.0F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 13.7835F, -3.1267F, 0.3927F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r28", CubeListBuilder.create().texOffs(122, 103).addBox(-1.4875F, 9.1473F, -10.9182F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.4875F, -1.7271F, -0.4306F, 0.6981F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r29", CubeListBuilder.create().texOffs(82, 132).addBox(-1.5125F, 7.2636F, 3.6268F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.4875F, -1.7271F, -0.4306F, -0.2182F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r30", CubeListBuilder.create().texOffs(54, 116).addBox(-2.4875F, -2.9869F, -2.381F, 5.0F, 8.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.4875F, -1.7271F, -0.4306F, 0.0436F, 0.0F, 0.0F));

		// Hind legs stay planted on the root (hips).
		PartDefinition leg1 = partdefinition.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(100, 15).addBox(-7.0F, -5.0F, -3.0F, 5.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(0, 117).addBox(-5.5F, 13.1053F, -6.0679F, 2.0F, 3.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 8.0F, 9.0F));
		leg1.addOrReplaceChild("cube_r31", CubeListBuilder.create().texOffs(106, 130).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.5F, 15.1303F, -1.0679F, 0.0F, -0.5236F, 0.0F));
		leg1.addOrReplaceChild("cube_r32", CubeListBuilder.create().texOffs(30, 131).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.5F, 15.1303F, -1.0679F, 0.0F, 0.5236F, 0.0F));
		leg1.addOrReplaceChild("cube_r33", CubeListBuilder.create().texOffs(124, 15).addBox(-1.5F, -3.0F, -3.0F, 3.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.5F, 6.9913F, 0.901F, 0.3054F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r34", CubeListBuilder.create().texOffs(128, 112).addBox(0.0F, 8.0F, -1.0F, 3.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.975F, 0.5F, 1.0F, -0.1745F, 0.0F, 0.0F));
		PartDefinition leg2 = partdefinition.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(82, 115).addBox(2.0F, -5.0F, -3.0F, 5.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(122, 32).addBox(3.5F, 13.1053F, -6.0679F, 2.0F, 3.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 8.0F, 9.0F));
		leg2.addOrReplaceChild("cube_r35", CubeListBuilder.create().texOffs(132, 50).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.5F, 15.1303F, -1.0679F, 0.0F, 0.5236F, 0.0F));
		leg2.addOrReplaceChild("cube_r36", CubeListBuilder.create().texOffs(132, 42).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.5F, 15.1303F, -1.0679F, 0.0F, -0.5236F, 0.0F));
		leg2.addOrReplaceChild("cube_r37", CubeListBuilder.create().texOffs(0, 127).addBox(-1.5F, -3.0F, -3.0F, 3.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.5F, 6.9913F, 0.901F, 0.3054F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r38", CubeListBuilder.create().texOffs(128, 123).addBox(-3.0F, 8.0F, -1.0F, 3.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.975F, 0.5F, 1.0F, -0.1745F, 0.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 256, 256);
	}

	@Override public ModelPart root() { return root; }

	@Override
	public void setupAnim(MadeInSauronEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		animate(entity.deathAnimation, BossDeathAnimation.DEATH, ageInTicks);
		animate(entity.idleAnimation, MadeInSauronAnimation.IDLE, ageInTicks);
		if (!entity.isCasting())
			animateWalk(limbSwingAmount > 0.25F ? MadeInSauronAnimation.RUN : MadeInSauronAnimation.WALK, limbSwing, limbSwingAmount, 2.0F, 2.5F);
		for (int i = 1; i < entity.castAnimations.length; i++) animate(entity.castAnimations[i], MadeInSauronAnimation.CAST[i], ageInTicks);
		animate(entity.landAnimation, MadeInSauronAnimation.LAND, ageInTicks);
		animate(entity.attackAnimation, MadeInSauronAnimation.ATTACK, ageInTicks);
		head.yRot += Mth.clamp(netHeadYaw, -50, 50) * Mth.DEG_TO_RAD;
		head.xRot += Mth.clamp(headPitch, -35, 35) * Mth.DEG_TO_RAD;
	}
}
