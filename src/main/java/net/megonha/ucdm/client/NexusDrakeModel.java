package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.NexusDrakeEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Converted from Recursos/NexusDrake.bbmodel (Blockbench box-UV, 128x128). Blockbench's x and y axes are mirrored into
 * Minecraft model space (y measured down from 24 px), so rotations become (-x, -y, z); rotated cubes become pivoted
 * "cube_rN" children. The export pivots its head, body and tail at the origin, so they were given real pivots (neck,
 * hips, tail base) and regrouped: nexus (root) > body > head / arm1 / arm2 / tail, and nexus > leg1 / leg2. arm1 is
 * the right arm (model -x).
 */
public class NexusDrakeModel extends HierarchicalModel<NexusDrakeEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "nexus_drake"), "main");
	/** Claw centres relative to the arm pivots, the chest core relative to the body, the right shoulder top and the tail hammer, in model pixels. */
	private static final float[] RIGHT_HAND = {-7.8F, 20.3F, 0.4F}, LEFT_HAND = {7.8F, 20.3F, 0.4F}, CHEST = {0F, -22F, -8.5F},
			SHOULDER = {-6.5F, -31F, 1F}, TAIL_HAMMER = {0F, 7F, 33.5F};
	private final ModelPart root;
	private final ModelPart nexus;
	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart arm1;
	private final ModelPart arm2;
	private final ModelPart tail;
	private final ModelPart leg1;
	private final ModelPart leg2;

	public NexusDrakeModel(ModelPart root) {
		this.root = root;
		this.nexus = root.getChild("nexus");
		this.body = root.getChild("nexus").getChild("body");
		this.head = root.getChild("nexus").getChild("body").getChild("head");
		this.arm1 = root.getChild("nexus").getChild("body").getChild("arm1");
		this.arm2 = root.getChild("nexus").getChild("body").getChild("arm2");
		this.tail = root.getChild("nexus").getChild("body").getChild("tail");
		this.leg1 = root.getChild("nexus").getChild("leg1");
		this.leg2 = root.getChild("nexus").getChild("leg2");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition nexus = partdefinition.addOrReplaceChild("nexus", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition body = nexus.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-5.0F, -18.0F, -5.0F, 10.0F, 12.0F, 9.0F, new CubeDeformation(0.0F))
			.texOffs(76, 14).addBox(-0.5F, -19.0F, 1.0F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.06F))
			.texOffs(32, 105).addBox(-0.5F, -18.0F, 4.0F, 1.0F, 13.0F, 1.0F, new CubeDeformation(0.0F))
			.texOffs(110, 104).addBox(-0.5F, -32.0F, 1.0F, 1.0F, 11.0F, 2.0F, new CubeDeformation(0.06F))
			.texOffs(0, 78).addBox(-0.5F, -32.0F, -8.0F, 1.0F, 1.0F, 9.0F, new CubeDeformation(0.0F))
			.texOffs(28, 112).addBox(-0.5F, -31.0F, -8.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
			.texOffs(38, 66).addBox(-0.5F, -6.0F, 3.0F, 1.0F, 9.0F, 1.0F, new CubeDeformation(0.0F))
			.texOffs(82, 73).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 5.0F, new CubeDeformation(0.0F))
			.texOffs(36, 98).addBox(-2.0F, -4.0F, -2.0F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
			.texOffs(54, 98).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F))
			.texOffs(0, 108).addBox(-2.0F, 6.0F, -1.0F, 4.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
			.texOffs(0, 40).addBox(-4.0F, -6.0F, -3.0F, 8.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
			.texOffs(72, 19).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
			.texOffs(72, 26).addBox(-3.0F, -1.0F, -3.0F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -26.0F, 0.0F));
		body.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(24, 66).addBox(-1.0F, -11.6046F, -2.5824F, 2.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, -10.0F, 2.5F, -0.5996F, 0.1245F, 0.1796F));
		body.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(36, 104).addBox(-1.0F, -8.6046F, 2.4176F, 2.0F, 1.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, -10.0F, 2.5F, -0.5996F, 0.1245F, 0.1796F));
		body.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(110, 0).addBox(-1.0F, -10.6046F, 2.4176F, 2.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, -10.0F, 2.5F, -0.5996F, 0.1245F, 0.1796F));
		body.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(108, 98).addBox(-1.0F, -6.6046F, 2.4176F, 2.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, -10.0F, 2.5F, -0.5996F, 0.1245F, 0.1796F));
		body.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(0, 62).addBox(-1.0F, -4.6046F, 2.4176F, 2.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, -10.0F, 2.5F, -0.5996F, 0.1245F, 0.1796F));
		body.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(68, 73).addBox(-1.0F, -11.6046F, -2.5824F, 2.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, -10.0F, 2.5F, -0.5996F, -0.1245F, -0.1796F));
		body.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(110, 49).addBox(-1.0F, -10.6046F, 2.4176F, 2.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, -10.0F, 2.5F, -0.5996F, -0.1245F, -0.1796F));
		body.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(52, 104).addBox(-1.0F, -8.6046F, 2.4176F, 2.0F, 1.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, -10.0F, 2.5F, -0.5996F, -0.1245F, -0.1796F));
		body.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(110, 6).addBox(-1.0F, -6.6046F, 2.4176F, 2.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, -10.0F, 2.5F, -0.5996F, -0.1245F, -0.1796F));
		body.addOrReplaceChild("cube_r10", CubeListBuilder.create().texOffs(10, 62).addBox(-1.0F, -4.6046F, 2.4176F, 2.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, -10.0F, 2.5F, -0.5996F, -0.1245F, -0.1796F));
		body.addOrReplaceChild("cube_r11", CubeListBuilder.create().texOffs(20, 83).addBox(-2.0F, -7.0F, -2.0F, 4.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -18.0F, 0.0F, 0.3491F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r12", CubeListBuilder.create().texOffs(14, 108).addBox(0.0F, -7.0F, 2.0F, 1.0F, 8.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.475F, -18.0F, 0.0F, 0.3491F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r13", CubeListBuilder.create().texOffs(28, 40).addBox(-1.0F, -1.0F, -1.5F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, 4.0F, 0.5F, 0.0F, 0.0F, 0.7854F));
		body.addOrReplaceChild("cube_r14", CubeListBuilder.create().texOffs(28, 45).addBox(-1.0F, -1.0F, -1.5F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 4.0F, 0.5F, 0.0F, 0.0F, -0.7854F));
		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(38, 19).addBox(-4.0F, -1.0F, -5.0F, 8.0F, 9.0F, 9.0F, new CubeDeformation(0.0F))
			.texOffs(68, 61).addBox(-3.0F, 1.0F, -10.0F, 6.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -30.0F, -2.0F));
		head.addOrReplaceChild("cube_r15", CubeListBuilder.create().texOffs(90, 61).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 3.0F, 3.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(7.0F, 1.0F, 2.0F, 0.0F, 0.0F, -0.5236F));
		head.addOrReplaceChild("cube_r16", CubeListBuilder.create().texOffs(96, 26).addBox(-4.0F, -4.0F, -4.0F, 7.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(13.5F, -4.0F, 2.025F, 0.0F, 0.0F, -0.7854F));
		head.addOrReplaceChild("cube_r17", CubeListBuilder.create().texOffs(36, 92).addBox(-4.0F, -4.0F, -4.0F, 7.0F, 3.0F, 3.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(17.8F, -9.8F, 2.05F, 0.0F, 0.0F, -1.0472F));
		head.addOrReplaceChild("cube_r18", CubeListBuilder.create().texOffs(72, 98).addBox(-4.0F, -4.0F, -4.0F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(20.4F, -16.5F, 2.05F, 0.0F, 0.0F, -1.309F));
		head.addOrReplaceChild("cube_r19", CubeListBuilder.create().texOffs(100, 73).addBox(-17.6629F, 4.2265F, -4.0F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(16.6F, -1.5F, 2.05F, 0.0F, 0.0F, 1.5708F));
		head.addOrReplaceChild("cube_r20", CubeListBuilder.create().texOffs(92, 43).addBox(-13.156F, 0.9906F, -4.0F, 7.0F, 3.0F, 3.0F, new CubeDeformation(0.12F)), PartPose.offsetAndRotation(16.6F, -1.5F, 2.075F, 0.0F, 0.0F, 1.309F));
		head.addOrReplaceChild("cube_r21", CubeListBuilder.create().texOffs(0, 102).addBox(6.6629F, 0.2265F, -4.025F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(9.4F, -3.5F, 2.075F, 0.0F, 0.0F, -0.3927F));
		head.addOrReplaceChild("cube_r22", CubeListBuilder.create().texOffs(56, 92).addBox(0.2911F, -1.579F, -4.0F, 7.0F, 3.0F, 3.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(9.4F, -3.5F, 2.075F, 0.0F, 0.0F, -0.1309F));
		head.addOrReplaceChild("cube_r23", CubeListBuilder.create().texOffs(90, 67).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 3.0F, 3.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-7.0F, 1.0F, 2.0F, 0.0F, 0.0F, 0.5236F));
		head.addOrReplaceChild("cube_r24", CubeListBuilder.create().texOffs(96, 92).addBox(-3.0F, -4.0F, -4.0F, 7.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-13.5F, -4.0F, 2.025F, 0.0F, 0.0F, 0.7854F));
		head.addOrReplaceChild("cube_r25", CubeListBuilder.create().texOffs(92, 37).addBox(-3.0F, -4.0F, -4.0F, 7.0F, 3.0F, 3.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-17.8F, -9.8F, 2.05F, 0.0F, 0.0F, 1.0472F));
		head.addOrReplaceChild("cube_r26", CubeListBuilder.create().texOffs(90, 98).addBox(-2.0F, -4.0F, -4.0F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-20.4F, -16.5F, 2.05F, 0.0F, 0.0F, 1.309F));
		head.addOrReplaceChild("cube_r27", CubeListBuilder.create().texOffs(0, 96).addBox(6.156F, 0.9906F, -4.0F, 7.0F, 3.0F, 3.0F, new CubeDeformation(0.12F)), PartPose.offsetAndRotation(-16.6F, -1.5F, 2.075F, 0.0F, 0.0F, -1.309F));
		head.addOrReplaceChild("cube_r28", CubeListBuilder.create().texOffs(102, 85).addBox(11.6629F, 4.2265F, -4.0F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-16.6F, -1.5F, 2.05F, 0.0F, 0.0F, -1.5708F));
		head.addOrReplaceChild("cube_r29", CubeListBuilder.create().texOffs(76, 92).addBox(-7.2911F, -1.579F, -4.0F, 7.0F, 3.0F, 3.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-9.4F, -3.5F, 2.075F, 0.0F, 0.0F, 0.1309F));
		head.addOrReplaceChild("cube_r30", CubeListBuilder.create().texOffs(102, 79).addBox(-12.6629F, 0.2265F, -4.025F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.4F, -3.5F, 2.075F, 0.0F, 0.0F, 0.3927F));
		head.addOrReplaceChild("cube_r31", CubeListBuilder.create().texOffs(112, 16).addBox(-3.0F, -3.0F, -2.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(0.5F, 10.0F, -7.975F, 0.0F, 0.0F, -0.1745F));
		head.addOrReplaceChild("cube_r32", CubeListBuilder.create().texOffs(20, 78).addBox(-3.0F, -3.0F, -2.0F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 10.0F, -6.475F, 0.0F, 0.0F, -0.1745F));
		head.addOrReplaceChild("cube_r33", CubeListBuilder.create().texOffs(112, 36).addBox(-3.0F, -3.0F, -2.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 10.0F, -3.475F, 0.0F, 0.0F, -0.1745F));
		head.addOrReplaceChild("cube_r34", CubeListBuilder.create().texOffs(110, 55).addBox(-3.0F, -3.0F, -2.0F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 10.0F, -4.975F, 0.0F, 0.0F, -0.1745F));
		head.addOrReplaceChild("cube_r35", CubeListBuilder.create().texOffs(112, 39).addBox(2.0F, -3.0F, -2.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 10.0F, -3.475F, 0.0F, 0.0F, 0.1745F));
		head.addOrReplaceChild("cube_r36", CubeListBuilder.create().texOffs(52, 111).addBox(2.0F, -3.0F, -2.0F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 10.0F, -4.975F, 0.0F, 0.0F, 0.1745F));
		head.addOrReplaceChild("cube_r37", CubeListBuilder.create().texOffs(72, 111).addBox(2.0F, -3.0F, -2.0F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 10.0F, -6.475F, 0.0F, 0.0F, 0.1745F));
		head.addOrReplaceChild("cube_r38", CubeListBuilder.create().texOffs(18, 112).addBox(2.0F, -3.0F, -2.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-0.5F, 10.0F, -7.975F, 0.0F, 0.0F, 0.1745F));
		head.addOrReplaceChild("cube_r39", CubeListBuilder.create().texOffs(40, 111).addBox(1.0F, -3.0F, -2.0F, 1.0F, 6.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.2F, 10.4F, -7.275F, 0.1745F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r40", CubeListBuilder.create().texOffs(44, 111).addBox(1.0F, -3.0F, -2.0F, 1.0F, 6.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.8F, 10.4F, -7.275F, 0.1745F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r41", CubeListBuilder.create().texOffs(0, 48).addBox(-2.0F, 1.0F, -3.0F, 1.0F, 4.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, -3.0F, -8.0F, 0.4011F, 0.0019F, -0.4279F));
		head.addOrReplaceChild("cube_r42", CubeListBuilder.create().texOffs(22, 52).addBox(1.0F, 1.0F, -3.0F, 1.0F, 4.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -3.0F, -8.0F, 0.4011F, -0.0019F, 0.4279F));
		PartDefinition arm1 = body.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-4.0F, -16.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r43", CubeListBuilder.create().texOffs(82, 84).addBox(-2.0F, -3.0F, -2.0F, 6.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, 2.0F, 0.0F, 0.0F, 0.0F, -0.7854F));
		arm1.addOrReplaceChild("cube_r44", CubeListBuilder.create().texOffs(68, 49).addBox(-13.0F, -2.0F, -1.0F, 11.0F, 3.0F, 3.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-2.5F, 0.5F, -0.025F, 0.0F, 0.0F, -1.1345F));
		arm1.addOrReplaceChild("cube_r45", CubeListBuilder.create().texOffs(36, 83).addBox(-12.0F, -8.0F, 0.0F, 1.0F, 6.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, 0.5F, -0.025F, 0.0F, 0.0F, -1.1345F));
		arm1.addOrReplaceChild("cube_r46", CubeListBuilder.create().texOffs(42, 66).addBox(-10.0F, -9.0F, 0.0F, 1.0F, 7.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, 0.5F, -0.025F, 0.0F, 0.0F, -1.1345F));
		arm1.addOrReplaceChild("cube_r47", CubeListBuilder.create().texOffs(94, 14).addBox(-8.0F, -7.0F, 0.0F, 1.0F, 5.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, 0.5F, -0.025F, 0.0F, 0.0F, -1.1345F));
		arm1.addOrReplaceChild("cube_r48", CubeListBuilder.create().texOffs(42, 73).addBox(-6.0F, -5.0F, 0.0F, 1.0F, 3.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, 0.5F, -0.025F, 0.0F, 0.0F, -1.1345F));
		arm1.addOrReplaceChild("cube_r49", CubeListBuilder.create().texOffs(72, 33).addBox(-13.0F, -2.0F, -1.0F, 11.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.5F, 9.5F, 0.475F, 0.0F, 0.0F, -1.4835F));
		arm1.addOrReplaceChild("cube_r50", CubeListBuilder.create().texOffs(112, 61).addBox(-11.0F, -4.0F, 0.0F, 1.0F, 2.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.5F, 9.5F, 0.475F, 0.0F, 0.0F, -1.4835F));
		arm1.addOrReplaceChild("cube_r51", CubeListBuilder.create().texOffs(36, 89).addBox(-9.0F, -5.0F, 0.0F, 1.0F, 3.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.5F, 9.5F, 0.475F, 0.0F, 0.0F, -1.4835F));
		arm1.addOrReplaceChild("cube_r52", CubeListBuilder.create().texOffs(20, 62).addBox(-7.0F, -6.0F, 0.0F, 1.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.5F, 9.5F, 0.475F, 0.0F, 0.0F, -1.4835F));
		arm1.addOrReplaceChild("cube_r53", CubeListBuilder.create().texOffs(56, 111).addBox(-3.0938F, 0.1427F, -0.9503F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.6016F, 21.3122F, 1.775F, -1.5472F, 0.3024F, -1.3029F));
		arm1.addOrReplaceChild("cube_r54", CubeListBuilder.create().texOffs(102, 0).addBox(-5.3819F, 0.192F, -2.1156F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-9.6016F, 21.3122F, 1.775F, -1.6808F, 0.2832F, -1.7585F));
		arm1.addOrReplaceChild("cube_r55", CubeListBuilder.create().texOffs(82, 111).addBox(-4.5189F, 0.2007F, -5.1952F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.6016F, 21.3122F, 1.775F, -1.8431F, 0.1352F, -2.5032F));
		arm1.addOrReplaceChild("cube_r56", CubeListBuilder.create().texOffs(86, 14).addBox(0.8691F, -2.3417F, -0.8915F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-9.6016F, 21.3122F, 1.775F, 1.5944F, 0.3024F, 1.8387F));
		arm1.addOrReplaceChild("cube_r57", CubeListBuilder.create().texOffs(22, 48).addBox(2.8699F, -2.2837F, -5.889F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-9.6016F, 21.3122F, 1.775F, 1.2985F, 0.1352F, 0.6384F));
		arm1.addOrReplaceChild("cube_r58", CubeListBuilder.create().texOffs(106, 32).addBox(3.1094F, -2.2924F, -2.39F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.6016F, 21.3122F, 1.775F, 1.4608F, 0.2832F, 1.3831F));
		arm1.addOrReplaceChild("cube_r59", CubeListBuilder.create().texOffs(86, 16).addBox(0.1523F, -1.7585F, -1.0452F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-9.6016F, 21.3122F, 1.775F, 1.5147F, 0.0072F, 1.8263F));
		arm1.addOrReplaceChild("cube_r60", CubeListBuilder.create().texOffs(22, 50).addBox(2.4536F, -1.7006F, -5.2856F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-9.6016F, 21.3122F, 1.775F, 1.5427F, -0.049F, 0.6491F));
		arm1.addOrReplaceChild("cube_r61", CubeListBuilder.create().texOffs(106, 34).addBox(2.3948F, -1.7092F, -2.2263F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.6016F, 21.3122F, 1.775F, 1.5169F, -0.0171F, 1.3906F));
		arm1.addOrReplaceChild("cube_r62", CubeListBuilder.create().texOffs(66, 90).addBox(0.2328F, -1.7691F, -0.1537F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-9.1016F, 21.3122F, 1.275F, 1.7901F, 0.2129F, 0.6789F));
		arm1.addOrReplaceChild("cube_r63", CubeListBuilder.create().texOffs(94, 111).addBox(2.6682F, -1.7111F, 4.2838F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-9.6016F, 20.4122F, 1.375F, 1.853F, -0.1159F, 1.817F));
		arm1.addOrReplaceChild("cube_r64", CubeListBuilder.create().texOffs(22, 112).addBox(2.5518F, -1.7198F, 1.08F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.1016F, 21.3122F, 1.275F, 1.8582F, 0.1018F, 1.1065F));
		PartDefinition arm2 = body.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(4.0F, -16.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r65", CubeListBuilder.create().texOffs(0, 88).addBox(-4.0F, -3.0F, -2.0F, 6.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 2.0F, 0.0F, 0.0F, 0.0F, 0.7854F));
		arm2.addOrReplaceChild("cube_r66", CubeListBuilder.create().texOffs(68, 55).addBox(2.0F, -2.0F, -1.0F, 11.0F, 3.0F, 3.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(2.5F, 0.5F, -0.025F, 0.0F, 0.0F, 1.1345F));
		arm2.addOrReplaceChild("cube_r67", CubeListBuilder.create().texOffs(66, 83).addBox(11.0F, -8.0F, 0.0F, 1.0F, 6.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, 0.5F, -0.025F, 0.0F, 0.0F, 1.1345F));
		arm2.addOrReplaceChild("cube_r68", CubeListBuilder.create().texOffs(66, 76).addBox(9.0F, -9.0F, 0.0F, 1.0F, 7.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, 0.5F, -0.025F, 0.0F, 0.0F, 1.1345F));
		arm2.addOrReplaceChild("cube_r69", CubeListBuilder.create().texOffs(100, 79).addBox(7.0F, -7.0F, 0.0F, 1.0F, 5.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, 0.5F, -0.025F, 0.0F, 0.0F, 1.1345F));
		arm2.addOrReplaceChild("cube_r70", CubeListBuilder.create().texOffs(18, 102).addBox(5.0F, -5.0F, 0.0F, 1.0F, 3.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, 0.5F, -0.025F, 0.0F, 0.0F, 1.1345F));
		arm2.addOrReplaceChild("cube_r71", CubeListBuilder.create().texOffs(76, 0).addBox(2.0F, -2.0F, -1.0F, 11.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(7.5F, 9.5F, 0.475F, 0.0F, 0.0F, 1.4835F));
		arm2.addOrReplaceChild("cube_r72", CubeListBuilder.create().texOffs(112, 63).addBox(10.0F, -4.0F, 0.0F, 1.0F, 2.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(7.5F, 9.5F, 0.475F, 0.0F, 0.0F, 1.4835F));
		arm2.addOrReplaceChild("cube_r73", CubeListBuilder.create().texOffs(112, 46).addBox(8.0F, -5.0F, 0.0F, 1.0F, 3.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(7.5F, 9.5F, 0.475F, 0.0F, 0.0F, 1.4835F));
		arm2.addOrReplaceChild("cube_r74", CubeListBuilder.create().texOffs(112, 42).addBox(6.0F, -6.0F, 0.0F, 1.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(7.5F, 9.5F, 0.475F, 0.0F, 0.0F, 1.4835F));
		arm2.addOrReplaceChild("cube_r75", CubeListBuilder.create().texOffs(64, 111).addBox(0.0938F, 0.1427F, -0.9503F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(9.6016F, 21.3122F, 1.775F, -1.5472F, -0.3024F, 1.3029F));
		arm2.addOrReplaceChild("cube_r76", CubeListBuilder.create().texOffs(102, 2).addBox(2.3819F, 0.192F, -2.1156F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(9.6016F, 21.3122F, 1.775F, -1.6808F, -0.2832F, 1.7585F));
		arm2.addOrReplaceChild("cube_r77", CubeListBuilder.create().texOffs(88, 111).addBox(2.5189F, 0.2007F, -5.1952F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(9.6016F, 21.3122F, 1.775F, -1.8431F, -0.1352F, 2.5032F));
		arm2.addOrReplaceChild("cube_r78", CubeListBuilder.create().texOffs(74, 90).addBox(-3.8691F, -2.3417F, -0.8915F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(9.6016F, 21.3122F, 1.775F, 1.5944F, -0.3024F, -1.8387F));
		arm2.addOrReplaceChild("cube_r79", CubeListBuilder.create().texOffs(76, 111).addBox(-4.8699F, -2.2837F, -5.889F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(9.6016F, 21.3122F, 1.775F, 1.2985F, -0.1352F, -0.6384F));
		arm2.addOrReplaceChild("cube_r80", CubeListBuilder.create().texOffs(110, 12).addBox(-6.1094F, -2.2924F, -2.39F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(9.6016F, 21.3122F, 1.775F, 1.4608F, -0.2832F, -1.3831F));
		arm2.addOrReplaceChild("cube_r81", CubeListBuilder.create().texOffs(98, 32).addBox(-3.1523F, -1.7585F, -1.0452F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(9.6016F, 21.3122F, 1.775F, 1.5147F, -0.0072F, -1.8263F));
		arm2.addOrReplaceChild("cube_r82", CubeListBuilder.create().texOffs(30, 50).addBox(-5.4536F, -1.7006F, -5.2856F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(9.6016F, 21.3122F, 1.775F, 1.5427F, 0.049F, -0.6491F));
		arm2.addOrReplaceChild("cube_r83", CubeListBuilder.create().texOffs(110, 14).addBox(-5.3948F, -1.7092F, -2.2263F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(9.6016F, 21.3122F, 1.775F, 1.5169F, 0.0171F, -1.3906F));
		arm2.addOrReplaceChild("cube_r84", CubeListBuilder.create().texOffs(98, 34).addBox(-3.2328F, -1.7691F, -0.1537F, 3.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(9.1016F, 21.3122F, 1.275F, 1.7901F, -0.2129F, -0.6789F));
		arm2.addOrReplaceChild("cube_r85", CubeListBuilder.create().texOffs(104, 111).addBox(-4.6682F, -1.7111F, 4.2838F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(9.6016F, 20.4122F, 1.375F, 1.853F, 0.1159F, -1.817F));
		arm2.addOrReplaceChild("cube_r86", CubeListBuilder.create().texOffs(112, 24).addBox(-4.5518F, -1.7198F, 1.08F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(9.1016F, 21.3122F, 1.275F, 1.8582F, -0.1018F, -1.1065F));
		PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0F, 4.0F, 2.0F));
		tail.addOrReplaceChild("cube_r87", CubeListBuilder.create().texOffs(44, 52).addBox(-2.0F, -3.0F, -2.0F, 4.0F, 4.0F, 8.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-0.025F, 1.0F, 1.0F, -0.3927F, 0.0F, 0.0F));
		tail.addOrReplaceChild("cube_r88", CubeListBuilder.create().texOffs(44, 64).addBox(-2.0F, -3.0F, -2.0F, 4.0F, 4.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.05F, 4.0F, 7.0F, -0.7418F, 0.0F, 0.0F));
		tail.addOrReplaceChild("cube_r89", CubeListBuilder.create().texOffs(0, 66).addBox(-2.0F, -3.0F, -2.0F, 4.0F, 4.0F, 8.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-0.025F, 8.5F, 12.9F, -0.3927F, 0.0F, 0.0F));
		tail.addOrReplaceChild("cube_r90", CubeListBuilder.create().texOffs(68, 37).addBox(-2.0F, -3.0F, -6.0F, 4.0F, 4.0F, 8.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-0.025F, 8.1F, 29.1F, 0.3927F, 0.0F, 0.0F));
		tail.addOrReplaceChild("cube_r91", CubeListBuilder.create().texOffs(38, 37).addBox(-3.0F, -4.0F, 2.0F, 6.0F, 6.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.025F, 8.1F, 29.1F, 0.3927F, 0.0F, 0.0F));
		tail.addOrReplaceChild("cube_r92", CubeListBuilder.create().texOffs(0, 21).addBox(-4.0F, -12.0F, 1.0F, 8.0F, 8.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.025F, 8.1F, 29.1F, 0.3927F, 0.0F, 0.0F));
		tail.addOrReplaceChild("cube_r93", CubeListBuilder.create().texOffs(38, 0).addBox(-4.0F, 2.0F, 1.0F, 8.0F, 8.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.025F, 8.1F, 29.1F, 0.3927F, 0.0F, 0.0F));
		tail.addOrReplaceChild("cube_r94", CubeListBuilder.create().texOffs(76, 4).addBox(-2.0F, -3.0F, -2.0F, 4.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.05F, 10.5F, 19.9F, 0.0436F, 0.0F, 0.0F));
		PartDefinition leg1 = nexus.addOrReplaceChild("leg1", CubeListBuilder.create()
			.texOffs(20, 95).addBox(-3.0F, -2.0F, -2.0F, 3.0F, 5.0F, 5.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-2.0F, -20.0F, 0.0F, 0.0F, 0.0F, 0.0436F));
		leg1.addOrReplaceChild("cube_r95", CubeListBuilder.create().texOffs(96, 4).addBox(-1.5F, -2.0F, -2.0F, 3.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.525F, 4.0F, 0.7F, 0.3491F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r96", CubeListBuilder.create().texOffs(38, 76).addBox(-1.5F, -6.0F, -2.0F, 3.0F, 12.0F, 4.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(-1.5F, 14.0F, 0.7F, -0.3491F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r97", CubeListBuilder.create().texOffs(36, 111).addBox(-0.5F, -12.0F, 0.0F, 1.0F, 6.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, 14.0F, 1.2F, -0.3491F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r98", CubeListBuilder.create().texOffs(100, 111).addBox(-0.5F, -14.0F, 1.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, 14.0F, 1.2F, -0.3491F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r99", CubeListBuilder.create().texOffs(68, 104).addBox(-1.0F, -1.0F, -2.5F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, 19.0672F, -1.822F, 0.0F, 0.0F, -0.0436F));
		leg1.addOrReplaceChild("cube_r100", CubeListBuilder.create().texOffs(82, 104).addBox(-1.0F, -1.0F, -2.5F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 18.9672F, -1.822F, 0.0F, 0.0F, -0.0436F));
		PartDefinition leg2 = nexus.addOrReplaceChild("leg2", CubeListBuilder.create()
			.texOffs(96, 16).addBox(0.0F, -2.0F, -2.0F, 3.0F, 5.0F, 5.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(2.0F, -20.0F, 0.0F, 0.0F, 0.0F, -0.0436F));
		leg2.addOrReplaceChild("cube_r101", CubeListBuilder.create().texOffs(96, 49).addBox(-1.5F, -2.0F, -2.0F, 3.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.525F, 4.0F, 0.7F, 0.3491F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r102", CubeListBuilder.create().texOffs(52, 76).addBox(-1.5F, -6.0F, -2.0F, 3.0F, 12.0F, 4.0F, new CubeDeformation(0.06F)), PartPose.offsetAndRotation(1.5F, 14.0F, 0.7F, -0.3491F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r103", CubeListBuilder.create().texOffs(48, 111).addBox(-0.5F, -12.0F, 0.0F, 1.0F, 6.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, 14.0F, 1.2F, -0.3491F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r104", CubeListBuilder.create().texOffs(112, 20).addBox(-0.5F, -14.0F, 1.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, 14.0F, 1.2F, -0.3491F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r105", CubeListBuilder.create().texOffs(96, 104).addBox(-1.0F, -1.0F, -2.5F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, 19.0672F, -1.822F, 0.0F, 0.0F, 0.0436F));
		leg2.addOrReplaceChild("cube_r106", CubeListBuilder.create().texOffs(18, 105).addBox(-1.0F, -1.0F, -2.5F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 18.9672F, -1.822F, 0.0F, 0.0F, 0.0436F));

		return LayerDefinition.create(meshdefinition, 128, 128);
	}

	@Override public ModelPart root() { return root; }

	@Override public void setupAnim(NexusDrakeEntity entity, float swing, float amount, float age, float yaw, float pitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		animate(entity.idleAnimation, NexusDrakeAnimation.IDLE, age);
		if (!entity.isCasting()) animateWalk(amount > 0.4F ? NexusDrakeAnimation.RUN : NexusDrakeAnimation.WALK, swing, amount, 2F, 2.5F);
		for (int i = 1; i < entity.castAnimations.length; i++) animate(entity.castAnimations[i], NexusDrakeAnimation.CAST[i], age);
		animate(entity.attackAnimation, NexusDrakeAnimation.ATTACK, age);
		animate(entity.deathAnimation, BossDeathAnimation.DEATH, age);
		head.yRot += Mth.clamp(yaw, -50, 50) * Mth.DEG_TO_RAD;
		head.xRot += Mth.clamp(pitch, -30, 30) * Mth.DEG_TO_RAD;
		HurtReaction.recoil(this, entity, age);
	}

	private void chain(PoseStack pose, ModelPart... parts) { for (ModelPart part : parts) part.translateAndRotate(pose); }
	private static void offset(PoseStack pose, float[] p) { pose.translate(p[0] / 16, p[1] / 16, p[2] / 16); }
	public void translateToHand(PoseStack pose, boolean right) { chain(pose, nexus, body, right ? arm1 : arm2); offset(pose, right ? RIGHT_HAND : LEFT_HAND); }
	public void translateToChest(PoseStack pose) { chain(pose, nexus, body); offset(pose, CHEST); }
	public void translateToShoulder(PoseStack pose) { chain(pose, nexus, body); offset(pose, SHOULDER); }
	public void translateToTailHammer(PoseStack pose) { chain(pose, nexus, body, tail); offset(pose, TAIL_HAMMER); }
}
