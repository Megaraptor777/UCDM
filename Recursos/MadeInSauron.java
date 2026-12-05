// Made with Blockbench 5.2.1
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class MadeInSauron<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("modid", "madeinsauron"), "main");
	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart arm1;
	private final ModelPart arm2;
	private final ModelPart leg1;
	private final ModelPart leg2;

	public MadeInSauron(ModelPart root) {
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

		PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, -13.0F, -23.0F));

		PartDefinition cube_r1 = head.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(42, 77).addBox(1.0F, -9.0F, -19.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(124, 26).addBox(1.0F, -6.0F, -19.0F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, -3.8F, 3.5F, 0.0436F, 0.0F, 0.0F));

		PartDefinition cube_r2 = head.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(32, 116).addBox(-0.5F, -2.5F, -5.0F, 1.0F, 5.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, -7.5586F, -6.2304F, 0.5182F, 0.1526F, 0.5298F));

		PartDefinition cube_r3 = head.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(106, 115).addBox(-0.5F, -2.5F, -5.0F, 1.0F, 5.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, -7.5586F, -6.2304F, 0.5182F, -0.1526F, -0.5298F));

		PartDefinition cube_r4 = head.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(0, 99).addBox(-1.0F, -4.0F, -20.0F, 6.0F, 8.0F, 10.0F, new CubeDeformation(0.0F))
		.texOffs(96, 46).addBox(-2.0F, -5.0F, -10.0F, 8.0F, 9.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, -4.0F, 4.0F, 0.0436F, 0.0F, 0.0F));

		PartDefinition cube_r5 = head.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(96, 65).mirror().addBox(-6.0F, -5.0F, -5.0F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(94, 132).mirror().addBox(-3.0F, -8.0F, -5.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(94, 132).addBox(-20.0F, -8.0F, -5.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(96, 65).addBox(-20.0F, -5.0F, -5.0F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(10.0F, -3.0F, 5.0F, 0.0436F, 0.0F, 0.0F));

		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 48).addBox(-4.5F, -6.0F, -9.0F, 9.0F, 13.0F, 16.0F, new CubeDeformation(0.0F))
		.texOffs(0, 0).addBox(0.5F, -24.0F, -15.0F, 0.0F, 20.0F, 28.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 6.0F, 4.0F));

		PartDefinition cube_r6 = body.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(100, 0).addBox(-2.0F, -3.0F, -9.0F, 7.0F, 7.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, -12.0F, -23.0F, -1.2217F, 0.0F, 0.0F));

		PartDefinition cube_r7 = body.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(50, 72).addBox(-3.0F, -4.0F, -14.0F, 8.0F, 8.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, -3.0F, -17.0F, -1.0036F, 0.0F, 0.0F));

		PartDefinition cube_r8 = body.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(50, 48).addBox(-4.0F, -6.0F, -14.0F, 9.0F, 10.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 3.0F, -8.0F, -0.6109F, 0.0F, 0.0F));

		PartDefinition cube_r9 = body.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(94, 72).addBox(-5.0F, -8.0F, -5.0F, 10.0F, 12.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 3.0F, -8.0F, -0.1745F, 0.0F, 0.0F));

		PartDefinition cube_r10 = body.addOrReplaceChild("cube_r10", CubeListBuilder.create().texOffs(82, 94).addBox(-4.0F, -6.0F, -8.0F, 6.0F, 7.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -20.0F, 42.0F, 0.6981F, 0.0F, 0.0F));

		PartDefinition cube_r11 = body.addOrReplaceChild("cube_r11", CubeListBuilder.create().texOffs(0, 77).addBox(-4.0F, -6.0F, -8.0F, 7.0F, 8.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -12.0F, 34.0F, 0.9599F, 0.0F, 0.0F));

		PartDefinition cube_r12 = body.addOrReplaceChild("cube_r12", CubeListBuilder.create().texOffs(56, 23).addBox(-4.0F, -7.0F, -8.0F, 8.0F, 9.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -3.0F, 26.0F, 0.5672F, 0.0F, 0.0F));

		PartDefinition cube_r13 = body.addOrReplaceChild("cube_r13", CubeListBuilder.create().texOffs(56, 0).addBox(-4.0F, -8.0F, -8.0F, 9.0F, 10.0F, 13.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 2.0F, 17.0F, 0.2182F, 0.0F, 0.0F));

		PartDefinition cube_r14 = body.addOrReplaceChild("cube_r14", CubeListBuilder.create().texOffs(42, 94).addBox(-5.0F, -8.0F, -5.0F, 10.0F, 12.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 3.0F, 6.0F, 0.1745F, 0.0F, 0.0F));

		PartDefinition arm1 = partdefinition.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-5.0F, 9.0F, -5.0F));

		PartDefinition cube_r15 = arm1.addOrReplaceChild("cube_r15", CubeListBuilder.create().texOffs(18, 117).addBox(-1.5125F, 2.7825F, -3.471F, 3.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.4875F, -1.7271F, -0.4306F, 0.48F, 0.0F, 0.0F));

		PartDefinition cube_r16 = arm1.addOrReplaceChild("cube_r16", CubeListBuilder.create().texOffs(130, 0).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 14.1303F, -5.0679F, 0.0873F, 0.0F, 0.0F));

		PartDefinition cube_r17 = arm1.addOrReplaceChild("cube_r17", CubeListBuilder.create().texOffs(128, 65).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 14.1303F, -4.0679F, 0.1007F, -0.5214F, -0.0503F));

		PartDefinition cube_r18 = arm1.addOrReplaceChild("cube_r18", CubeListBuilder.create().texOffs(114, 65).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, 14.1303F, -4.0679F, 0.1007F, 0.5214F, 0.0503F));

		PartDefinition cube_r19 = arm1.addOrReplaceChild("cube_r19", CubeListBuilder.create().texOffs(32, 109).addBox(-1.5F, -1.5F, -2.0F, 3.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(32, 99).addBox(-1.475F, -1.5F, 0.0F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 13.7835F, -3.1267F, 0.3927F, 0.0F, 0.0F));

		PartDefinition cube_r20 = arm1.addOrReplaceChild("cube_r20", CubeListBuilder.create().texOffs(122, 94).addBox(-1.5125F, 9.1473F, -10.9182F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.4875F, -1.7271F, -0.4306F, 0.6981F, 0.0F, 0.0F));

		PartDefinition cube_r21 = arm1.addOrReplaceChild("cube_r21", CubeListBuilder.create().texOffs(70, 130).addBox(-1.4875F, 7.2636F, 3.6268F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.4875F, -1.7271F, -0.4306F, -0.2182F, 0.0F, 0.0F));

		PartDefinition cube_r22 = arm1.addOrReplaceChild("cube_r22", CubeListBuilder.create().texOffs(100, 32).addBox(-2.5125F, -2.9869F, -2.381F, 5.0F, 8.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.4875F, -1.7271F, -0.4306F, 0.0436F, 0.0F, 0.0F));

		PartDefinition arm2 = partdefinition.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(5.0F, 9.0F, -5.0F));

		PartDefinition cube_r23 = arm2.addOrReplaceChild("cube_r23", CubeListBuilder.create().texOffs(16, 128).addBox(-1.4875F, 2.7825F, -3.471F, 3.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.4875F, -1.7271F, -0.4306F, 0.48F, 0.0F, 0.0F));

		PartDefinition cube_r24 = arm2.addOrReplaceChild("cube_r24", CubeListBuilder.create().texOffs(54, 130).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 14.1303F, -5.0679F, 0.0873F, 0.0F, 0.0F));

		PartDefinition cube_r25 = arm2.addOrReplaceChild("cube_r25", CubeListBuilder.create().texOffs(132, 58).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 14.1303F, -4.0679F, 0.1007F, 0.5214F, 0.0503F));

		PartDefinition cube_r26 = arm2.addOrReplaceChild("cube_r26", CubeListBuilder.create().texOffs(130, 8).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, 14.1303F, -4.0679F, 0.1007F, -0.5214F, -0.0503F));

		PartDefinition cube_r27 = arm2.addOrReplaceChild("cube_r27", CubeListBuilder.create().texOffs(122, 42).addBox(-1.5F, -1.5F, -2.0F, 3.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(32, 104).addBox(-1.525F, -1.5F, 0.0F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 13.7835F, -3.1267F, 0.3927F, 0.0F, 0.0F));

		PartDefinition cube_r28 = arm2.addOrReplaceChild("cube_r28", CubeListBuilder.create().texOffs(122, 103).addBox(-1.4875F, 9.1473F, -10.9182F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.4875F, -1.7271F, -0.4306F, 0.6981F, 0.0F, 0.0F));

		PartDefinition cube_r29 = arm2.addOrReplaceChild("cube_r29", CubeListBuilder.create().texOffs(82, 132).addBox(-1.5125F, 7.2636F, 3.6268F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.4875F, -1.7271F, -0.4306F, -0.2182F, 0.0F, 0.0F));

		PartDefinition cube_r30 = arm2.addOrReplaceChild("cube_r30", CubeListBuilder.create().texOffs(54, 116).addBox(-2.4875F, -2.9869F, -2.381F, 5.0F, 8.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.4875F, -1.7271F, -0.4306F, 0.0436F, 0.0F, 0.0F));

		PartDefinition leg1 = partdefinition.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(100, 15).addBox(-7.0F, -5.0F, -3.0F, 5.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(0, 117).addBox(-5.5F, 13.1053F, -6.0679F, 2.0F, 3.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 8.0F, 9.0F));

		PartDefinition cube_r31 = leg1.addOrReplaceChild("cube_r31", CubeListBuilder.create().texOffs(106, 130).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.5F, 15.1303F, -1.0679F, 0.0F, -0.5236F, 0.0F));

		PartDefinition cube_r32 = leg1.addOrReplaceChild("cube_r32", CubeListBuilder.create().texOffs(30, 131).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.5F, 15.1303F, -1.0679F, 0.0F, 0.5236F, 0.0F));

		PartDefinition cube_r33 = leg1.addOrReplaceChild("cube_r33", CubeListBuilder.create().texOffs(124, 15).addBox(-1.5F, -3.0F, -3.0F, 3.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.5F, 6.9913F, 0.901F, 0.3054F, 0.0F, 0.0F));

		PartDefinition cube_r34 = leg1.addOrReplaceChild("cube_r34", CubeListBuilder.create().texOffs(128, 112).addBox(0.0F, 8.0F, -1.0F, 3.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.975F, 0.5F, 1.0F, -0.1745F, 0.0F, 0.0F));

		PartDefinition leg2 = partdefinition.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(82, 115).addBox(2.0F, -5.0F, -3.0F, 5.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(122, 32).addBox(3.5F, 13.1053F, -6.0679F, 2.0F, 3.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 8.0F, 9.0F));

		PartDefinition cube_r35 = leg2.addOrReplaceChild("cube_r35", CubeListBuilder.create().texOffs(132, 50).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.5F, 15.1303F, -1.0679F, 0.0F, 0.5236F, 0.0F));

		PartDefinition cube_r36 = leg2.addOrReplaceChild("cube_r36", CubeListBuilder.create().texOffs(132, 42).addBox(-1.0F, -1.0F, -4.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.5F, 15.1303F, -1.0679F, 0.0F, -0.5236F, 0.0F));

		PartDefinition cube_r37 = leg2.addOrReplaceChild("cube_r37", CubeListBuilder.create().texOffs(0, 127).addBox(-1.5F, -3.0F, -3.0F, 3.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.5F, 6.9913F, 0.901F, 0.3054F, 0.0F, 0.0F));

		PartDefinition cube_r38 = leg2.addOrReplaceChild("cube_r38", CubeListBuilder.create().texOffs(128, 123).addBox(-3.0F, 8.0F, -1.0F, 3.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.975F, 0.5F, 1.0F, -0.1745F, 0.0F, 0.0F));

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