// Made with Blockbench 5.2.2
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class Penasyd<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("modid", "penasyd"), "main");
	private final ModelPart Penasyd;
	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart tail;
	private final ModelPart arm1;
	private final ModelPart arm2;
	private final ModelPart arm3;
	private final ModelPart arm4;
	private final ModelPart leg1;
	private final ModelPart leg2;

	public Penasyd(ModelPart root) {
		this.Penasyd = root.getChild("Penasyd");
		this.head = this.Penasyd.getChild("head");
		this.body = this.Penasyd.getChild("body");
		this.tail = this.body.getChild("tail");
		this.arm1 = this.Penasyd.getChild("arm1");
		this.arm2 = this.Penasyd.getChild("arm2");
		this.arm3 = this.Penasyd.getChild("arm3");
		this.arm4 = this.Penasyd.getChild("arm4");
		this.leg1 = this.Penasyd.getChild("leg1");
		this.leg2 = this.Penasyd.getChild("leg2");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition Penasyd = partdefinition.addOrReplaceChild("Penasyd", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 9.0F));

		PartDefinition head = Penasyd.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -13.0F, -12.0F, 10.0F, 14.0F, 16.0F, new CubeDeformation(0.0F))
		.texOffs(84, 58).addBox(-4.025F, -10.0F, -18.0F, 8.0F, 11.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -76.0F, -15.0F));

		PartDefinition cube_r1 = head.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(132, 11).addBox(0.0F, -2.7071F, 0.4645F, 10.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(6.0F, -10.0F, -11.5F, 1.3697F, -0.748F, -1.0675F));

		PartDefinition cube_r2 = head.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(114, 49).addBox(-10.0F, -2.7071F, 0.4645F, 10.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-6.0F, -10.0F, -11.5F, 1.3697F, 0.748F, 1.0675F));

		PartDefinition cube_r3 = head.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(110, 17).addBox(-10.0F, -2.7071F, -1.5355F, 10.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, -11.0F, -11.0F, 1.5708F, 0.3927F, 1.5708F));

		PartDefinition body = Penasyd.addOrReplaceChild("body", CubeListBuilder.create().texOffs(134, 79).addBox(-2.0F, -4.0F, -2.0F, 4.0F, 8.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(100, 110).addBox(-4.0F, -12.0F, -2.0F, 8.0F, 8.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(58, 38).addBox(-16.0F, -36.0F, -10.0F, 14.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(96, 102).addBox(2.0F, -36.0F, -10.0F, 14.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -32.0F, 0.0F));

		PartDefinition cube_r4 = body.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(110, 0).addBox(-3.0F, -37.0F, -3.0F, 6.0F, 12.0F, 5.0F, new CubeDeformation(0.0F))
		.texOffs(48, 46).addBox(-9.0F, -16.0F, -3.0F, 18.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(0, 30).addBox(-11.0F, -25.0F, -4.0F, 22.0F, 9.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(86, 122).addBox(-3.0F, -10.0F, -2.0F, 6.0F, 11.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -12.0F, 0.0F, 0.4363F, 0.0F, 0.0F));

		PartDefinition cube_r5 = body.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(0, 46).addBox(-2.0F, -2.0F, -1.0F, 4.0F, 4.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -6.0F, 1.0F, -0.5672F, 0.0F, 0.0F));

		PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offsetAndRotation(-0.025F, 4.2F, 17.0F, -0.5672F, 0.0F, 0.0F));

		PartDefinition cube_r6 = tail.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(86, 137).addBox(-2.0F, -2.0F, -15.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(114, 37).addBox(2.0F, -2.0F, -15.0F, 4.0F, 4.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(52, 137).addBox(14.0F, -2.0F, -15.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(114, 25).addBox(10.0F, -2.0F, -15.0F, 4.0F, 4.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(138, 25).addBox(6.0F, 6.0F, -15.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(76, 110).addBox(6.0F, 2.0F, -15.0F, 4.0F, 4.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(136, 55).addBox(6.0F, -10.0F, -15.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(112, 57).addBox(6.0F, -6.0F, -15.0F, 4.0F, 4.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(52, 0).addBox(6.0F, -2.0F, -19.0F, 4.0F, 4.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.975F, -6.0729F, 43.7073F, 0.3491F, 0.0F, 0.0F));

		PartDefinition cube_r7 = tail.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(48, 58).addBox(-2.0F, -2.4215F, -13.6914F, 4.0F, 4.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.025F, 0.6271F, 26.7073F, 0.0873F, 0.0F, 0.0F));

		PartDefinition cube_r8 = tail.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(58, 20).addBox(-2.0F, -2.4215F, -0.3086F, 4.0F, 4.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.6271F, -0.2927F, -0.0873F, 0.0F, 0.0F));

		PartDefinition arm1 = Penasyd.addOrReplaceChild("arm1", CubeListBuilder.create().texOffs(22, 98).addBox(-4.0866F, 2.6194F, -1.975F, 4.0F, 24.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(54, 126).addBox(-5.0866F, -2.3806F, -2.975F, 5.0F, 5.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12.0F, -69.0F, -8.0F, 0.0F, 0.0F, 0.3927F));

		PartDefinition cube_r9 = arm1.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(116, 122).addBox(-2.0F, 0.0F, -3.0F, 4.0F, 24.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(106, 122).addBox(-2.0F, 0.0F, 2.0F, 4.0F, 24.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(138, 38).addBox(-2.0F, 24.0F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(40, 76).addBox(-3.0F, 0.0F, -2.0F, 6.0F, 24.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0866F, 25.6194F, 1.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition arm2 = Penasyd.addOrReplaceChild("arm2", CubeListBuilder.create().texOffs(38, 104).addBox(0.0866F, 2.6194F, -1.975F, 4.0F, 24.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(126, 121).addBox(0.0866F, -2.3806F, -2.975F, 5.0F, 5.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(12.0F, -69.0F, -8.0F, 0.0F, 0.0F, -0.3927F));

		PartDefinition cube_r10 = arm2.addOrReplaceChild("cube_r10", CubeListBuilder.create().texOffs(20, 126).addBox(-2.0F, 0.0F, -3.0F, 4.0F, 24.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(124, 69).addBox(-2.0F, 0.0F, 2.0F, 4.0F, 24.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(138, 43).addBox(-2.0F, 24.0F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(60, 76).addBox(-3.0F, 0.0F, -2.0F, 6.0F, 24.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0866F, 25.6194F, 1.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition arm3 = Penasyd.addOrReplaceChild("arm3", CubeListBuilder.create().texOffs(80, 76).addBox(-2.3208F, -0.1306F, -1.8094F, 4.0F, 26.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.0F, -62.0F, -10.0F, -0.1745F, 0.0F, 0.3054F));

		PartDefinition cube_r11 = arm3.addOrReplaceChild("cube_r11", CubeListBuilder.create().texOffs(0, 120).addBox(-2.0F, 0.0F, -3.0F, 4.0F, 24.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(114, 69).addBox(-2.0F, 0.0F, 2.0F, 4.0F, 24.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(136, 63).addBox(-2.0F, 24.0F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(0, 70).addBox(-3.0F, 0.0F, -2.0F, 6.0F, 24.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.3208F, 24.8694F, 1.1656F, -0.7854F, 0.0F, 0.0F));

		PartDefinition arm4 = Penasyd.addOrReplaceChild("arm4", CubeListBuilder.create().texOffs(94, 0).addBox(-1.6792F, -0.1306F, -1.8094F, 4.0F, 26.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(9.0F, -62.0F, -10.0F, -0.1745F, 0.0F, -0.3054F));

		PartDefinition cube_r12 = arm4.addOrReplaceChild("cube_r12", CubeListBuilder.create().texOffs(76, 122).addBox(-2.0F, 0.0F, -3.0F, 4.0F, 24.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(10, 120).addBox(-2.0F, 0.0F, 2.0F, 4.0F, 24.0F, 1.0F, new CubeDeformation(0.0F))
		.texOffs(138, 33).addBox(-2.0F, 24.0F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(20, 70).addBox(-3.0F, 0.0F, -2.0F, 6.0F, 24.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.3208F, 24.8694F, 1.1656F, -0.7854F, 0.0F, 0.0F));

		PartDefinition leg1 = Penasyd.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(114, 94).addBox(-5.05F, 26.6049F, -6.1448F, 5.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(124, 110).addBox(-4.05F, 25.6049F, -13.1448F, 3.0F, 3.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, -29.0F, 0.0F, 0.0F, 0.0F, 0.0436F));

		PartDefinition cube_r13 = leg1.addOrReplaceChild("cube_r13", CubeListBuilder.create().texOffs(96, 30).addBox(-3.0F, -13.0F, -3.0F, 5.0F, 23.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.025F, 19.0F, 1.0F, -0.4678F, 0.0F, 0.0F));

		PartDefinition cube_r14 = leg1.addOrReplaceChild("cube_r14", CubeListBuilder.create().texOffs(132, 94).addBox(-1.0F, -0.3951F, -7.1448F, 3.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.95F, 27.025F, -6.0F, -0.0436F, -0.3927F, 0.0F));

		PartDefinition cube_r15 = leg1.addOrReplaceChild("cube_r15", CubeListBuilder.create().texOffs(30, 132).addBox(-2.0F, -0.3951F, -7.1448F, 3.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.05F, 27.025F, -6.0F, 0.0436F, 0.3927F, 0.0F));

		PartDefinition cube_r16 = leg1.addOrReplaceChild("cube_r16", CubeListBuilder.create().texOffs(0, 98).addBox(-3.0F, -3.0F, -4.0F, 5.0F, 16.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, -3.0F, 1.0F, 0.4678F, 0.0F, 0.0F));

		PartDefinition leg2 = Penasyd.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(132, 104).addBox(0.05F, 26.6049F, -6.1448F, 5.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
		.texOffs(132, 0).addBox(1.05F, 25.6049F, -13.1448F, 3.0F, 3.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, -29.0F, 0.0F, 0.0F, 0.0F, -0.0436F));

		PartDefinition cube_r17 = leg2.addOrReplaceChild("cube_r17", CubeListBuilder.create().texOffs(96, 75).addBox(-2.0F, -13.0F, -3.0F, 5.0F, 23.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.025F, 19.0F, 1.0F, -0.4678F, 0.0F, 0.0F));

		PartDefinition cube_r18 = leg2.addOrReplaceChild("cube_r18", CubeListBuilder.create().texOffs(134, 69).addBox(-2.0F, -0.3951F, -7.1448F, 3.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.95F, 27.025F, -6.0F, -0.0436F, 0.3927F, 0.0F));

		PartDefinition cube_r19 = leg2.addOrReplaceChild("cube_r19", CubeListBuilder.create().texOffs(126, 132).addBox(-1.0F, -0.3951F, -7.1448F, 3.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.05F, 27.025F, -6.0F, 0.0436F, -0.3927F, 0.0F));

		PartDefinition cube_r20 = leg2.addOrReplaceChild("cube_r20", CubeListBuilder.create().texOffs(54, 104).addBox(-2.0F, -3.0F, -4.0F, 5.0F, 16.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, -3.0F, 1.0F, 0.4678F, 0.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 256, 256);
	}

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {

	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		Penasyd.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}
}