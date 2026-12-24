// Made with Blockbench 5.2.1
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class Monochromatic<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("modid", "monochromatic"), "main");
	private final ModelPart monochromatic;
	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart tail;
	private final ModelPart arm1;
	private final ModelPart arm2;

	public Monochromatic(ModelPart root) {
		this.monochromatic = root.getChild("monochromatic");
		this.head = this.monochromatic.getChild("head");
		this.body = this.monochromatic.getChild("body");
		this.tail = this.monochromatic.getChild("tail");
		this.arm1 = this.monochromatic.getChild("arm1");
		this.arm2 = this.monochromatic.getChild("arm2");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition monochromatic = partdefinition.addOrReplaceChild("monochromatic", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition head = monochromatic.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offsetAndRotation(-0.0909F, -49.5455F, -30.1818F, 0.1745F, 0.0F, 0.0F));

		PartDefinition head_r1 = head.addOrReplaceChild("head_r1", CubeListBuilder.create().texOffs(122, 119).addBox(-8.0F, 30.0F, -65.0F, 16.0F, 14.0F, 15.0F, new CubeDeformation(0.0F))
		.texOffs(0, 83).addBox(-9.0F, 12.0F, -65.0F, 18.0F, 18.0F, 15.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0909F, 50.2552F, 20.2947F, -1.5708F, 0.0F, 0.0F));

		PartDefinition head_r2 = head.addOrReplaceChild("head_r2", CubeListBuilder.create().texOffs(26, 204).addBox(-7.0F, 25.0F, -53.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(195, 197).addBox(-18.0F, 25.0F, -53.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(11.0909F, 32.2552F, 26.2947F, -1.5708F, 0.0F, 0.0F));

		PartDefinition head_r3 = head.addOrReplaceChild("head_r3", CubeListBuilder.create().texOffs(182, 197).addBox(-7.0F, 25.0F, -53.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(169, 197).addBox(-12.0F, 25.0F, -53.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(26, 197).addBox(-1.0F, 25.0F, -53.0F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0909F, 32.2552F, 31.2947F, -1.5708F, 0.0F, 0.0F));

		PartDefinition head_r4 = head.addOrReplaceChild("head_r4", CubeListBuilder.create().texOffs(146, 26).addBox(-12.0F, 25.0F, -53.0F, 8.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.0909F, 35.2552F, 31.2947F, -1.5708F, 0.0F, 0.0F));

		PartDefinition head_r5 = head.addOrReplaceChild("head_r5", CubeListBuilder.create().texOffs(169, 26).addBox(-12.0F, 25.0F, -53.0F, 8.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.0909F, 29.2552F, 20.2947F, -1.5708F, 0.0F, 0.0F));

		PartDefinition head_r6 = head.addOrReplaceChild("head_r6", CubeListBuilder.create().texOffs(83, 36).addBox(-13.0F, 25.0F, -53.0F, 10.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.0909F, 32.2552F, 20.2947F, -1.5708F, 0.0F, 0.0F));

		PartDefinition head_r7 = head.addOrReplaceChild("head_r7", CubeListBuilder.create().texOffs(110, 36).addBox(-12.0F, 25.0F, -53.0F, 8.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(156, 194).addBox(-4.0F, 14.0F, -53.0F, 3.0F, 14.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(74, 177).addBox(-15.0F, 14.0F, -53.0F, 3.0F, 14.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.0909F, 35.2552F, 20.2947F, -1.5708F, 0.0F, 0.0F));

		PartDefinition head_r8 = head.addOrReplaceChild("head_r8", CubeListBuilder.create().texOffs(83, 196).addBox(1.0F, -2.0F, -6.0F, 2.0F, 4.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(193, 100).addBox(5.0F, -2.0F, -6.0F, 2.0F, 4.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.9091F, -8.7448F, 8.2947F, -2.8798F, 0.0F, 0.0F));

		PartDefinition body = monochromatic.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-7.5F, -7.0F, -12.0F, 15.0F, 19.0F, 26.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -12.0F, 0.0F));

		PartDefinition head_r9 = body.addOrReplaceChild("head_r9", CubeListBuilder.create().texOffs(0, 151).addBox(1.0F, -2.0F, -18.0F, 2.0F, 4.0F, 20.0F, new CubeDeformation(0.0F))
		.texOffs(45, 152).addBox(-3.0F, -2.0F, -18.0F, 2.0F, 4.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -6.0F, 6.0F, -2.0071F, 0.0F, 0.0F));

		PartDefinition head_r10 = body.addOrReplaceChild("head_r10", CubeListBuilder.create().texOffs(146, 0).addBox(1.0F, -2.0F, -19.0F, 2.0F, 4.0F, 21.0F, new CubeDeformation(0.0F))
		.texOffs(122, 149).addBox(-3.0F, -2.0F, -19.0F, 2.0F, 4.0F, 21.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -8.0F, -8.0F, -2.1817F, 0.0F, 0.0F));

		PartDefinition head_r11 = body.addOrReplaceChild("head_r11", CubeListBuilder.create().texOffs(169, 149).addBox(1.0F, -2.0F, -17.0F, 2.0F, 4.0F, 19.0F, new CubeDeformation(0.0F))
		.texOffs(169, 173).addBox(-3.0F, -2.0F, -17.0F, 2.0F, 4.0F, 19.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -18.0F, -18.0F, -2.3998F, 0.0F, 0.0F));

		PartDefinition head_r12 = body.addOrReplaceChild("head_r12", CubeListBuilder.create().texOffs(131, 175).addBox(1.0F, -2.0F, -12.0F, 2.0F, 4.0F, 14.0F, new CubeDeformation(0.0F))
		.texOffs(41, 177).addBox(-3.0F, -2.0F, -12.0F, 2.0F, 4.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -32.0F, -22.0F, -2.5744F, 0.0F, 0.0F));

		PartDefinition body_r1 = body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(61, 119).addBox(-6.0F, -6.0F, -12.0F, 12.0F, 14.0F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -29.0F, -26.0F, -1.309F, 0.0F, 0.0F));

		PartDefinition body_r2 = body.addOrReplaceChild("body_r2", CubeListBuilder.create().texOffs(69, 46).addBox(-7.0F, -5.0F, -40.0F, 13.0F, 15.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 12.0F, -8.0F, -1.1781F, 0.0F, 0.0F));

		PartDefinition body_r3 = body.addOrReplaceChild("body_r3", CubeListBuilder.create().texOffs(0, 46).addBox(-7.0F, -14.0F, -22.0F, 14.0F, 16.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 12.0F, -8.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition tail = monochromatic.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(-0.5F, -8.0F, 14.0F));

		PartDefinition head_r13 = tail.addOrReplaceChild("head_r13", CubeListBuilder.create().texOffs(193, 85).addBox(1.0F, -2.0F, -8.0F, 2.0F, 4.0F, 10.0F, new CubeDeformation(0.0F))
		.texOffs(131, 194).addBox(5.0F, -2.0F, -8.0F, 2.0F, 4.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.5F, -13.0F, 36.0F, -1.8762F, 0.0F, 0.0F));

		PartDefinition head_r14 = tail.addOrReplaceChild("head_r14", CubeListBuilder.create().texOffs(90, 152).addBox(1.0F, -2.0F, -10.0F, 2.0F, 4.0F, 12.0F, new CubeDeformation(0.0F))
		.texOffs(193, 19).addBox(-3.0F, -2.0F, -10.0F, 2.0F, 4.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -10.0F, 22.0F, -1.8762F, 0.0F, 0.0F));

		PartDefinition head_r15 = tail.addOrReplaceChild("head_r15", CubeListBuilder.create().texOffs(185, 114).addBox(1.0F, -2.0F, -12.0F, 2.0F, 4.0F, 14.0F, new CubeDeformation(0.0F))
		.texOffs(193, 0).addBox(-3.0F, -2.0F, -12.0F, 2.0F, 4.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -10.0F, 7.0F, -2.0071F, 0.0F, 0.0F));

		PartDefinition body_r4 = tail.addOrReplaceChild("body_r4", CubeListBuilder.create().texOffs(136, 36).addBox(-2.0F, -4.0F, 45.0F, 7.0F, 8.0F, 21.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 11.0F, 34.0F, 1.0005F, 0.0F, 0.0F));

		PartDefinition body_r5 = tail.addOrReplaceChild("body_r5", CubeListBuilder.create().texOffs(134, 82).addBox(-3.0F, -5.0F, 24.0F, 8.0F, 10.0F, 21.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 3.0F, 28.0F, 0.7824F, 0.0F, 0.0F));

		PartDefinition body_r6 = tail.addOrReplaceChild("body_r6", CubeListBuilder.create().texOffs(0, 117).addBox(-4.0F, -6.0F, 20.0F, 9.0F, 12.0F, 21.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 4.0F, 13.0F, 0.5206F, 0.0F, 0.0F));

		PartDefinition body_r7 = tail.addOrReplaceChild("body_r7", CubeListBuilder.create().texOffs(69, 82).addBox(-5.0F, -9.0F, 0.0F, 11.0F, 15.0F, 21.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 1.0F, 14.0F, 0.346F, 0.0F, 0.0F));

		PartDefinition body_r8 = tail.addOrReplaceChild("body_r8", CubeListBuilder.create().texOffs(83, 0).addBox(-6.0F, -18.0F, -12.0F, 13.0F, 17.0F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 8.0F, 11.0F, 0.0436F, 0.0F, 0.0F));

		PartDefinition arm1 = monochromatic.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offsetAndRotation(-8.0F, -16.0F, -16.0F, 0.0436F, 0.0F, 0.0F));

		PartDefinition cube_r1 = arm1.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(90, 175).addBox(-2.475F, -1.0067F, -15.7323F, 4.0F, 4.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 8.4873F, -5.506F, -0.6545F, 0.0F, 0.0F));

		PartDefinition cube_r2 = arm1.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(117, 196).addBox(0.1053F, -2.4672F, -12.6285F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(161, 66).addBox(0.1053F, -3.4672F, -9.6285F, 3.0F, 5.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 0.4873F, -16.506F, 0.2038F, -0.0853F, -1.5406F));

		PartDefinition cube_r3 = arm1.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(104, 196).addBox(-2.0F, -2.4672F, -12.3131F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(136, 66).addBox(-2.0F, -3.4672F, -9.3131F, 3.0F, 5.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 0.4873F, -16.506F, 0.2038F, 0.0857F, -1.5053F));

		PartDefinition cube_r4 = arm1.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(41, 196).addBox(-3.0F, 3.0F, -3.0F, 4.0F, 8.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(193, 36).addBox(-4.0F, -6.0F, -4.0F, 5.0F, 9.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 1.0F, 0.0F, -0.6545F, 0.0F, 0.0F));

		PartDefinition arm2 = monochromatic.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offsetAndRotation(8.0F, -16.0F, -16.0F, 0.0436F, 0.0F, 0.0F));

		PartDefinition cube_r5 = arm2.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(0, 176).addBox(-1.525F, -1.0067F, -15.7323F, 4.0F, 4.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 8.4873F, -5.506F, -0.6545F, 0.0F, 0.0F));

		PartDefinition cube_r6 = arm2.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(13, 197).addBox(-3.1053F, -2.4672F, -12.6285F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(193, 70).addBox(-3.1053F, -3.4672F, -9.6285F, 3.0F, 5.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 0.4873F, -16.506F, 0.2038F, 0.0853F, 1.5406F));

		PartDefinition cube_r7 = arm2.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(0, 197).addBox(-1.0F, -2.4672F, -12.3131F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(185, 133).addBox(-1.0F, -3.4672F, -9.3131F, 3.0F, 5.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 0.4873F, -16.506F, 0.2038F, -0.0857F, 1.5053F));

		PartDefinition cube_r8 = arm2.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(62, 196).addBox(-1.0F, 3.0F, -3.0F, 4.0F, 8.0F, 6.0F, new CubeDeformation(0.0F))
		.texOffs(193, 53).addBox(-1.0F, -6.0F, -4.0F, 5.0F, 9.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 1.0F, 0.0F, -0.6545F, 0.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 256, 256);
	}

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {

	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		monochromatic.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}
}