// Made with Blockbench 5.1.4
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class Zasworder<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("modid", "zasworder"), "main");
	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart arm1;
	private final ModelPart arm2;
	private final ModelPart leg1;
	private final ModelPart leg2;

	public Zasworder(ModelPart root) {
		this.head = root.getChild("head");
		this.body = root.getChild("body");
		this.arm1 = root.getChild("arm1");
		this.arm2 = root.getChild("arm2");
		this.leg1 = root.getChild("leg1");
		this.leg2 = root.getChild("leg2");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create().texOffs(90, 23).addBox(-4.0F, -8.0F, -5.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(76, 72).addBox(-3.0F, -6.0F, -17.0F, 6.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
		.texOffs(90, 45).addBox(-3.0F, 0.0F, -17.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(56, 100).addBox(-1.5F, 0.0F, -17.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(104, 67).addBox(0.5F, 0.0F, -17.0F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(94, 20).addBox(2.0F, 0.0F, -17.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(40, 50).addBox(-3.0F, 0.0F, -15.0F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(40, 56).addBox(2.0F, 0.0F, -15.0F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(40, 62).addBox(2.0F, 0.0F, -13.0F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(40, 67).addBox(-3.0F, 0.0F, -13.0F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -11.0F, -8.0F));

		PartDefinition cube_r1 = head.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(0, 105).addBox(1.0F, 2.0F, -5.0F, 1.0F, 5.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, -11.0F, -12.0F, 0.3927F, 0.0F, 0.3491F));

		PartDefinition cube_r2 = head.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(84, 104).addBox(-2.0F, 2.0F, -5.0F, 1.0F, 5.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, -11.0F, -12.0F, 0.3927F, 0.0F, -0.3491F));

		PartDefinition cube_r3 = head.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(112, 82).addBox(-2.0F, 1.0F, 0.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -4.0F, 1.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition cube_r4 = head.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(14, 121).addBox(-3.0F, -5.0F, 0.0F, 2.0F, 13.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.0F, -10.0F, 0.0F, 0.0F, 0.0F, -0.9599F));

		PartDefinition cube_r5 = head.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(98, 120).addBox(1.0F, -5.0F, 0.0F, 2.0F, 13.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(7.0F, -10.0F, 0.0F, 0.0F, 0.0F, 0.9599F));

		PartDefinition cube_r6 = head.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(36, 121).addBox(1.0F, -1.0F, 0.0F, 2.0F, 9.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, -14.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition cube_r7 = head.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(44, 105).addBox(-3.0F, -1.0F, 0.0F, 2.0F, 9.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, -14.0F, 0.0F, 0.0F, 0.0F, -0.7854F));

		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(44, 48).addBox(-5.0F, -22.0F, 0.0F, 10.0F, 12.0F, 12.0F, new CubeDeformation(0.0F))
		.texOffs(0, 25).addBox(-5.0F, -23.0F, -11.975F, 10.0F, 13.0F, 12.0F, new CubeDeformation(0.0F))
		.texOffs(88, 48).addBox(-4.0F, -35.0F, -11.0F, 8.0F, 12.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(28, 91).addBox(-1.0F, -21.0F, 12.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition cube_r8 = body.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(94, 0).addBox(-2.0F, 1.0F, 0.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -16.0F, 23.0F, -0.1745F, 0.0F, 0.0F));

		PartDefinition cube_r9 = body.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(56, 104).addBox(-2.0F, 1.0F, 0.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -22.0F, 6.0F, 0.4363F, 0.0F, 0.0F));

		PartDefinition cube_r10 = body.addOrReplaceChild("cube_r10", CubeListBuilder.create().texOffs(0, 91).addBox(-2.0F, 1.0F, 0.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -22.0F, -1.0F, 0.6109F, 0.0F, 0.0F));

		PartDefinition cube_r11 = body.addOrReplaceChild("cube_r11", CubeListBuilder.create().texOffs(76, 90).addBox(-2.0F, 1.0F, 0.0F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -24.0F, -7.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition cube_r12 = body.addOrReplaceChild("cube_r12", CubeListBuilder.create().texOffs(104, 90).addBox(-2.0F, 1.0F, 0.0F, 2.0F, 2.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -31.0F, -7.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition cube_r13 = body.addOrReplaceChild("cube_r13", CubeListBuilder.create().texOffs(80, 120).addBox(1.0F, 2.0F, -9.0F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(96, 67).addBox(1.0F, 2.0F, -11.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, -15.975F, -11.5F, 0.0F, 0.3491F, 0.0F));

		PartDefinition cube_r14 = body.addOrReplaceChild("cube_r14", CubeListBuilder.create().texOffs(62, 118).addBox(1.0F, 2.0F, 3.0F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, -16.0F, -20.0F, 0.0F, -0.3491F, 0.0F));

		PartDefinition cube_r15 = body.addOrReplaceChild("cube_r15", CubeListBuilder.create().texOffs(88, 67).addBox(-3.0F, 2.0F, -11.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(108, 119).addBox(-4.0F, 2.0F, -9.0F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, -15.975F, -11.5F, 0.0F, -0.3491F, 0.0F));

		PartDefinition cube_r16 = body.addOrReplaceChild("cube_r16", CubeListBuilder.create().texOffs(56, 91).addBox(-4.0F, 2.0F, 3.0F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, -16.0F, -20.0F, 0.0F, 0.3491F, 0.0F));

		PartDefinition cube_r17 = body.addOrReplaceChild("cube_r17", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -4.0F, 6.0F, 7.0F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -11.0F, 24.0F, -0.5236F, 0.0F, 0.0F));

		PartDefinition cube_r18 = body.addOrReplaceChild("cube_r18", CubeListBuilder.create().texOffs(0, 50).addBox(-4.0F, -5.0F, -4.0F, 8.0F, 10.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -15.0F, 14.0F, -0.3491F, 0.0F, 0.0F));

		PartDefinition arm1 = partdefinition.addOrReplaceChild("arm1", CubeListBuilder.create().texOffs(0, 121).addBox(-3.0F, -2.0F, -2.0F, 3.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-5.0F, 9.0F, -8.0F));

		PartDefinition cube_r19 = arm1.addOrReplaceChild("cube_r19", CubeListBuilder.create().texOffs(122, 0).addBox(-6.0F, 0.0F, -15.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(44, 25).addBox(-7.0F, 0.0F, -10.0F, 3.0F, 3.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-6.0F, -3.5F, -13.975F, 0.0F, -0.829F, 0.4363F));

		PartDefinition cube_r20 = arm1.addOrReplaceChild("cube_r20", CubeListBuilder.create().texOffs(0, 72).addBox(-7.0F, 0.0F, -15.0F, 3.0F, 3.0F, 16.0F, new CubeDeformation(0.0F))
		.texOffs(90, 39).addBox(-8.0F, 0.0F, 1.0F, 13.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, -3.0F, -2.975F, 0.0F, 0.0F, 0.4363F));

		PartDefinition arm2 = partdefinition.addOrReplaceChild("arm2", CubeListBuilder.create().texOffs(22, 121).addBox(0.0F, -2.0F, -2.0F, 3.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(5.0F, 9.0F, -8.0F));

		PartDefinition cube_r21 = arm2.addOrReplaceChild("cube_r21", CubeListBuilder.create().texOffs(122, 7).addBox(4.0F, 0.0F, -15.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(48, 0).addBox(4.0F, 0.0F, -10.0F, 3.0F, 3.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(6.0F, -3.5F, -13.975F, 0.0F, 0.829F, -0.4363F));

		PartDefinition cube_r22 = arm2.addOrReplaceChild("cube_r22", CubeListBuilder.create().texOffs(38, 72).addBox(4.0F, 0.0F, -15.0F, 3.0F, 3.0F, 16.0F, new CubeDeformation(0.0F))
		.texOffs(94, 14).addBox(-5.0F, 0.0F, 1.0F, 13.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, -3.0F, -2.975F, 0.0F, 0.0F, -0.4363F));

		PartDefinition leg1 = partdefinition.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(118, 45).addBox(0.0F, 12.0F, -4.5F, 4.0F, 2.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offset(5.0F, 10.0F, 6.0F));

		PartDefinition cube_r23 = leg1.addOrReplaceChild("cube_r23", CubeListBuilder.create().texOffs(112, 67).addBox(-5.0F, -8.0F, -3.0F, 4.0F, 10.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.975F, 11.0F, 0.0F, 0.3491F, 0.0F, 0.0F));

		PartDefinition cube_r24 = leg1.addOrReplaceChild("cube_r24", CubeListBuilder.create().texOffs(24, 105).addBox(-5.0F, -2.0F, -3.0F, 4.0F, 10.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, -2.0F, 0.0F, -0.3491F, 0.0F, 0.0F));

		PartDefinition leg2 = partdefinition.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(118, 54).addBox(-4.0F, 12.0F, -4.5F, 4.0F, 2.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offset(-5.0F, 10.0F, 6.0F));

		PartDefinition cube_r25 = leg2.addOrReplaceChild("cube_r25", CubeListBuilder.create().texOffs(44, 118).addBox(1.0F, -8.0F, -3.0F, 4.0F, 10.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.975F, 11.0F, 0.0F, 0.3491F, 0.0F, 0.0F));

		PartDefinition cube_r26 = leg2.addOrReplaceChild("cube_r26", CubeListBuilder.create().texOffs(108, 103).addBox(1.0F, -2.0F, -3.0F, 4.0F, 10.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, -2.0F, 0.0F, -0.3491F, 0.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 256, 256);
	}

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {

	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		head.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		body.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		arm1.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		arm2.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		leg1.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		leg2.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}
}