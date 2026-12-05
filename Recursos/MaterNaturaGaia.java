// Made with Blockbench 5.2.1
// Exported for Minecraft version 1.17 or later with Mojang mappings
// Paste this class into your mod and generate all required imports


public class MaterNaturaGaia<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("modid", "maternaturagaia"), "main");
	private final ModelPart gaia;
	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart arm1;
	private final ModelPart arm2;
	private final ModelPart wing1;
	private final ModelPart wing2;
	private final ModelPart leg1;
	private final ModelPart leg2;
	private final ModelPart leg3;
	private final ModelPart leg4;

	public MaterNaturaGaia(ModelPart root) {
		this.gaia = root.getChild("gaia");
		this.head = this.gaia.getChild("head");
		this.body = this.gaia.getChild("body");
		this.arm1 = this.gaia.getChild("arm1");
		this.arm2 = this.gaia.getChild("arm2");
		this.wing1 = this.gaia.getChild("wing1");
		this.wing2 = this.gaia.getChild("wing2");
		this.leg1 = this.gaia.getChild("leg1");
		this.leg2 = this.gaia.getChild("leg2");
		this.leg3 = this.gaia.getChild("leg3");
		this.leg4 = this.gaia.getChild("leg4");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition gaia = partdefinition.addOrReplaceChild("gaia", CubeListBuilder.create(), PartPose.offset(0.0F, 8.0F, 7.0F));

		PartDefinition head = gaia.addOrReplaceChild("head", CubeListBuilder.create().texOffs(106, 87).addBox(-3.5F, -7.2196F, -4.6527F, 7.0F, 7.0F, 7.0F, new CubeDeformation(0.0F))
		.texOffs(108, 33).addBox(-2.5F, -7.2196F, -12.6527F, 5.0F, 7.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -34.5F, -19.5F, 0.1745F, 0.0F, 0.0F));

		PartDefinition head_r1 = head.addOrReplaceChild("head_r1", CubeListBuilder.create().texOffs(142, 87).mirror().addBox(-8.0F, -9.0F, 0.0F, 5.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(108, 66).mirror().addBox(-1.0F, -13.0F, 0.0F, 9.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(92, 146).mirror().addBox(6.0F, -11.0F, 0.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(104, 29).addBox(1.0F, 1.0F, 0.0F, 17.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -7.4696F, -2.6527F, 0.0F, 0.0F, -0.7854F));

		PartDefinition head_r2 = head.addOrReplaceChild("head_r2", CubeListBuilder.create().texOffs(104, 29).mirror().addBox(-18.0F, 1.0F, 0.0F, 17.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false)
		.texOffs(142, 87).addBox(3.0F, -9.0F, 0.0F, 5.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(92, 146).addBox(-8.0F, -11.0F, 0.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(108, 66).addBox(-8.0F, -13.0F, 0.0F, 9.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -7.4696F, -2.6527F, 0.0F, 0.0F, 0.7854F));

		PartDefinition head_r3 = head.addOrReplaceChild("head_r3", CubeListBuilder.create().texOffs(142, 109).addBox(-0.5F, -16.6943F, -9.4494F, 2.0F, 7.25F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, -6.8446F, -7.8527F, 0.0436F, 0.0F, 0.0F));

		PartDefinition head_r4 = head.addOrReplaceChild("head_r4", CubeListBuilder.create().texOffs(88, 136).addBox(-0.5F, -12.9394F, -4.7004F, 2.0F, 7.25F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, -6.8446F, -7.8527F, 0.48F, 0.0F, 0.0F));

		PartDefinition head_r5 = head.addOrReplaceChild("head_r5", CubeListBuilder.create().texOffs(36, 138).addBox(-1.0F, -7.3481F, -2.1549F, 3.0F, 7.25F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, -6.8446F, -7.8527F, 0.8727F, 0.0F, 0.0F));

		PartDefinition body = gaia.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, -5.0F, -6.5F, 12.0F, 11.0F, 23.0F, new CubeDeformation(0.0F))
		.texOffs(70, 0).addBox(-5.0F, -7.0F, -4.5F, 10.0F, 2.0F, 19.0F, new CubeDeformation(0.0F))
		.texOffs(38, 105).addBox(-5.0F, -3.0F, 16.5F, 10.0F, 8.0F, 9.0F, new CubeDeformation(0.0F))
		.texOffs(76, 105).addBox(-4.0F, -3.0F, 25.5F, 8.0F, 7.0F, 8.0F, new CubeDeformation(0.0F))
		.texOffs(106, 72).addBox(-3.0F, -3.0F, 33.5F, 6.0F, 6.0F, 9.0F, new CubeDeformation(0.0F))
		.texOffs(108, 48).addBox(-2.0F, -3.0F, 42.5F, 4.0F, 5.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition neck_r1 = body.addOrReplaceChild("neck_r1", CubeListBuilder.create().texOffs(142, 91).addBox(-1.0F, -25.0F, -39.0F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(110, 140).addBox(-1.0F, -28.0F, -44.0F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 16.0F, -0.5F, -0.7854F, 0.0F, 0.0F));

		PartDefinition neck_r2 = body.addOrReplaceChild("neck_r2", CubeListBuilder.create().texOffs(142, 100).addBox(-1.0F, -33.0F, -46.0F, 2.0F, 7.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 16.0F, -0.5F, -0.6981F, 0.0F, 0.0F));

		PartDefinition neck_r3 = body.addOrReplaceChild("neck_r3", CubeListBuilder.create().texOffs(0, 34).addBox(-3.0F, -4.7F, -41.0F, 6.0F, 5.0F, 27.0F, new CubeDeformation(0.0F))
		.texOffs(70, 21).addBox(-5.0F, -5.0F, -14.0F, 10.0F, 6.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 3.0F, -10.5F, -1.2654F, 0.0F, 0.0F));

		PartDefinition body_r1 = body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(134, 107).addBox(-1.0F, -36.0F, 2.5F, 2.0F, 18.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 12.0F, -14.0F, -0.1309F, 0.0F, 0.0F));

		PartDefinition body_r2 = body.addOrReplaceChild("body_r2", CubeListBuilder.create().texOffs(118, 127).addBox(-1.0F, -38.0F, 2.5F, 2.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(48, 138).addBox(-1.0F, -27.0F, 30.5F, 2.0F, 8.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(136, 0).addBox(-1.0F, -29.0F, 26.5F, 2.0F, 13.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(0, 136).addBox(-1.0F, -31.0F, 22.5F, 2.0F, 15.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(134, 87).addBox(-1.0F, -34.0F, 18.5F, 2.0F, 18.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(28, 123).addBox(-1.0F, -36.0F, 14.5F, 2.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(20, 123).addBox(-1.0F, -38.0F, 10.5F, 2.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
		.texOffs(60, 122).addBox(-1.0F, -40.0F, 6.5F, 2.0F, 22.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 12.0F, -10.0F, -0.1309F, 0.0F, 0.0F));

		PartDefinition body_r3 = body.addOrReplaceChild("body_r3", CubeListBuilder.create().texOffs(100, 146).addBox(-1.0F, -21.0F, 30.5F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 12.0F, 4.0F, -0.1309F, 0.0F, 0.0F));

		PartDefinition body_r4 = body.addOrReplaceChild("body_r4", CubeListBuilder.create().texOffs(76, 146).addBox(-1.0F, -23.0F, 30.5F, 2.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 12.0F, -1.0F, -0.1309F, 0.0F, 0.0F));

		PartDefinition body_r5 = body.addOrReplaceChild("body_r5", CubeListBuilder.create().texOffs(68, 144).addBox(-1.0F, -25.0F, 30.5F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 12.0F, -6.0F, -0.1309F, 0.0F, 0.0F));

		PartDefinition body_r6 = body.addOrReplaceChild("body_r6", CubeListBuilder.create().texOffs(0, 104).addBox(-5.5F, -5.5F, -4.0F, 11.0F, 11.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -1.5F, -7.5F, 0.7418F, 0.0F, 0.0F));

		PartDefinition arm1 = gaia.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-2.5F, 1.0F, -8.0F));

		PartDefinition arm1_r1 = arm1.addOrReplaceChild("arm1_r1", CubeListBuilder.create().texOffs(108, 101).addBox(-6.0F, -27.0F, 0.0F, 3.0F, 3.0F, 10.0F, new CubeDeformation(0.0F))
		.texOffs(142, 118).addBox(-5.5F, -33.0F, 0.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, 24.0F, 11.5F, 0.7854F, 0.0F, 0.0F));

		PartDefinition arm5_r1 = arm1.addOrReplaceChild("arm5_r1", CubeListBuilder.create().texOffs(134, 146).addBox(-0.7075F, -0.7255F, -0.5F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.6294F, -1.1966F, -11.3037F, 0.6155F, 0.1781F, -0.4658F));

		PartDefinition arm6_r1 = arm1.addOrReplaceChild("arm6_r1", CubeListBuilder.create().texOffs(146, 142).addBox(-0.9575F, -3.2075F, -0.5F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.6294F, -1.1966F, -11.3037F, 0.6257F, -0.1311F, -0.0414F));

		PartDefinition arm4_r1 = arm1.addOrReplaceChild("arm4_r1", CubeListBuilder.create().texOffs(30, 145).addBox(-0.2925F, -0.7255F, -0.5F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.1294F, -1.1966F, -13.3037F, 0.9877F, -0.2201F, 0.143F));

		PartDefinition arm5_r2 = arm1.addOrReplaceChild("arm5_r2", CubeListBuilder.create().texOffs(34, 148).addBox(-0.0425F, -2.2075F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.1294F, -1.1966F, -13.3037F, 0.9877F, 0.2201F, -0.143F));

		PartDefinition arm4_r2 = arm1.addOrReplaceChild("arm4_r2", CubeListBuilder.create().texOffs(146, 68).addBox(-0.9575F, -2.2075F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.1294F, -0.1966F, -13.3037F, 1.0765F, -0.2316F, 0.1231F));

		PartDefinition arm3_r1 = arm1.addOrReplaceChild("arm3_r1", CubeListBuilder.create().texOffs(56, 138).addBox(-0.7075F, -0.7255F, -0.5F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.1294F, -0.1966F, -13.3037F, 1.0765F, 0.2316F, -0.1231F));

		PartDefinition arm1_r2 = arm1.addOrReplaceChild("arm1_r2", CubeListBuilder.create().texOffs(130, 62).addBox(-2.5F, -2.5F, -2.5F, 4.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, -0.5F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition arm2 = gaia.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(2.5F, 1.0F, -8.0F));

		PartDefinition arm2_r1 = arm2.addOrReplaceChild("arm2_r1", CubeListBuilder.create().texOffs(108, 114).addBox(3.0F, -27.0F, 0.0F, 3.0F, 3.0F, 10.0F, new CubeDeformation(0.0F))
		.texOffs(144, 0).addBox(3.5F, -33.0F, 0.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, 24.0F, 11.5F, 0.7854F, 0.0F, 0.0F));

		PartDefinition arm6_r2 = arm2.addOrReplaceChild("arm6_r2", CubeListBuilder.create().texOffs(142, 146).addBox(-0.2925F, -0.7255F, -0.5F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.6294F, -1.1966F, -11.3037F, 0.6155F, -0.1781F, 0.4658F));

		PartDefinition arm7_r1 = arm2.addOrReplaceChild("arm7_r1", CubeListBuilder.create().texOffs(146, 146).addBox(-0.0425F, -3.2075F, -0.5F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.6294F, -1.1966F, -11.3037F, 0.6257F, 0.1311F, 0.0414F));

		PartDefinition arm5_r3 = arm2.addOrReplaceChild("arm5_r3", CubeListBuilder.create().texOffs(138, 146).addBox(-0.7075F, -0.7255F, -0.5F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.1294F, -1.1966F, -13.3037F, 0.9877F, 0.2201F, -0.143F));

		PartDefinition arm6_r3 = arm2.addOrReplaceChild("arm6_r3", CubeListBuilder.create().texOffs(42, 148).addBox(-0.9575F, -2.2075F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.1294F, -1.1966F, -13.3037F, 0.9877F, -0.2201F, 0.143F));

		PartDefinition arm5_r4 = arm2.addOrReplaceChild("arm5_r4", CubeListBuilder.create().texOffs(38, 148).addBox(-0.0425F, -2.2075F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.1294F, -0.1966F, -13.3037F, 1.0765F, 0.2316F, -0.1231F));

		PartDefinition arm4_r3 = arm2.addOrReplaceChild("arm4_r3", CubeListBuilder.create().texOffs(146, 136).addBox(-0.2925F, -0.7255F, -0.5F, 1.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.1294F, -0.1966F, -13.3037F, 1.0765F, -0.2316F, 0.1231F));

		PartDefinition arm2_r2 = arm2.addOrReplaceChild("arm2_r2", CubeListBuilder.create().texOffs(134, 127).addBox(-1.5F, -2.5F, -2.5F, 4.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, -0.5F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition wing1 = gaia.addOrReplaceChild("wing1", CubeListBuilder.create(), PartPose.offsetAndRotation(-5.0F, -3.0F, -5.25F, 0.0F, 0.0F, -1.5708F));

		PartDefinition wing1_r1 = wing1.addOrReplaceChild("wing1_r1", CubeListBuilder.create().texOffs(0, 66).addBox(-11.0F, -29.2444F, -35.4589F, 0.0F, 17.0F, 21.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(11.5F, 15.0F, -7.75F, -1.309F, 0.0F, 0.0F));

		PartDefinition wing1_r2 = wing1.addOrReplaceChild("wing1_r2", CubeListBuilder.create().texOffs(42, 72).addBox(-11.0F, -50.6233F, -4.0778F, 0.0F, 17.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(11.525F, 15.0F, -7.875F, -0.2182F, 0.0F, 0.0F));

		PartDefinition wing1_r3 = wing1.addOrReplaceChild("wing1_r3", CubeListBuilder.create().texOffs(128, 0).addBox(-5.0F, -52.6233F, -6.0778F, 2.0F, 19.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.0F, 15.0F, -7.75F, -0.2182F, 0.0F, 0.0F));

		PartDefinition wing1_r4 = wing1.addOrReplaceChild("wing1_r4", CubeListBuilder.create().texOffs(68, 122).addBox(-5.0F, -33.0589F, 10.2444F, 2.0F, 20.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.0F, 15.0F, -7.75F, 0.2618F, 0.0F, 0.0F));

		PartDefinition wing2 = gaia.addOrReplaceChild("wing2", CubeListBuilder.create(), PartPose.offsetAndRotation(5.0F, -3.0F, -5.25F, 0.0F, 0.0F, 1.5708F));

		PartDefinition wing2_r1 = wing2.addOrReplaceChild("wing2_r1", CubeListBuilder.create().texOffs(66, 34).addBox(11.0F, -29.2444F, -35.4589F, 0.0F, 17.0F, 21.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-11.5F, 15.0F, -7.75F, -1.309F, 0.0F, 0.0F));

		PartDefinition wing2_r2 = wing2.addOrReplaceChild("wing2_r2", CubeListBuilder.create().texOffs(74, 72).addBox(11.0F, -50.6233F, -4.0778F, 0.0F, 17.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-11.525F, 14.9F, -7.75F, -0.2182F, 0.0F, 0.0F));

		PartDefinition wing2_r3 = wing2.addOrReplaceChild("wing2_r3", CubeListBuilder.create().texOffs(134, 33).addBox(3.0F, -52.6233F, -6.0778F, 2.0F, 19.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, 15.0F, -7.75F, -0.2182F, 0.0F, 0.0F));

		PartDefinition wing2_r4 = wing2.addOrReplaceChild("wing2_r4", CubeListBuilder.create().texOffs(126, 127).addBox(3.0F, -33.0589F, 10.2444F, 2.0F, 20.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, 15.0F, -7.75F, 0.2618F, 0.0F, 0.0F));

		PartDefinition leg1 = gaia.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(136, 81).addBox(-3.0F, 11.0F, -1.2F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(98, 120).addBox(-4.0F, 12.025F, -3.2F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(144, 8).addBox(-1.0F, 12.025F, -3.2F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.0F, 2.0F, -2.0F));

		PartDefinition leg3_r1 = leg1.addOrReplaceChild("leg3_r1", CubeListBuilder.create().texOffs(0, 123).addBox(-7.0F, 7.0F, -1.5F, 5.0F, 8.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, -9.5F, -4.0F, 0.3491F, 0.0F, 0.0F));

		PartDefinition leg2_r1 = leg1.addOrReplaceChild("leg2_r1", CubeListBuilder.create().texOffs(8, 136).addBox(-6.0F, 6.0F, -2.5F, 3.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.025F, 0.5F, 5.5F, -0.3491F, 0.0F, 0.0F));

		PartDefinition leg1_r1 = leg1.addOrReplaceChild("leg1_r1", CubeListBuilder.create().texOffs(134, 54).addBox(-6.0F, -9.0F, -2.5F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, 12.0F, 5.5F, 0.3491F, 0.0F, 0.0F));

		PartDefinition leg2 = gaia.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(142, 19).addBox(0.0F, 11.0F, -1.2F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(20, 145).addBox(2.0F, 12.025F, -3.2F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(8, 146).addBox(-1.0F, 12.025F, -3.2F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(4.0F, 2.0F, -2.0F));

		PartDefinition leg4_r1 = leg2.addOrReplaceChild("leg4_r1", CubeListBuilder.create().texOffs(98, 127).addBox(2.0F, 7.0F, -1.5F, 5.0F, 8.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, -9.5F, -4.0F, 0.3491F, 0.0F, 0.0F));

		PartDefinition leg3_r2 = leg2.addOrReplaceChild("leg3_r2", CubeListBuilder.create().texOffs(136, 71).addBox(3.0F, 6.0F, -2.5F, 3.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.025F, 0.5F, 5.5F, -0.3491F, 0.0F, 0.0F));

		PartDefinition leg2_r2 = leg2.addOrReplaceChild("leg2_r2", CubeListBuilder.create().texOffs(98, 140).addBox(3.0F, -9.0F, -2.5F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, 12.0F, 5.5F, 0.3491F, 0.0F, 0.0F));

		PartDefinition leg3 = gaia.addOrReplaceChild("leg3", CubeListBuilder.create().texOffs(142, 31).addBox(-3.0F, 11.0F, -1.2F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(146, 53).addBox(-4.0F, 12.025F, -3.2F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(56, 146).addBox(-1.0F, 12.025F, -3.2F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.0F, 2.0F, 7.0F));

		PartDefinition leg4_r2 = leg3.addOrReplaceChild("leg4_r2", CubeListBuilder.create().texOffs(76, 120).addBox(-7.0F, 5.0F, -1.5F, 5.0F, 10.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, -9.5F, -4.0F, 0.3491F, 0.0F, 0.0F));

		PartDefinition leg3_r3 = leg3.addOrReplaceChild("leg3_r3", CubeListBuilder.create().texOffs(76, 136).addBox(-6.0F, 6.0F, -2.5F, 3.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.025F, 0.5F, 5.5F, -0.3491F, 0.0F, 0.0F));

		PartDefinition leg2_r3 = leg3.addOrReplaceChild("leg2_r3", CubeListBuilder.create().texOffs(142, 25).addBox(-6.0F, -9.0F, -2.5F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, 12.0F, 5.5F, 0.3491F, 0.0F, 0.0F));

		PartDefinition leg4 = gaia.addOrReplaceChild("leg4", CubeListBuilder.create().texOffs(142, 43).addBox(0.0F, 11.0F, -1.2F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(146, 58).addBox(2.0F, 12.025F, -3.2F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
		.texOffs(146, 63).addBox(-1.0F, 12.025F, -3.2F, 2.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(4.0F, 2.0F, 7.0F));

		PartDefinition leg5_r1 = leg4.addOrReplaceChild("leg5_r1", CubeListBuilder.create().texOffs(38, 122).addBox(2.0F, 5.0F, -1.5F, 5.0F, 10.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, -9.5F, -4.0F, 0.3491F, 0.0F, 0.0F));

		PartDefinition leg4_r3 = leg4.addOrReplaceChild("leg4_r3", CubeListBuilder.create().texOffs(134, 136).addBox(3.0F, 6.0F, -2.5F, 3.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.025F, 0.5F, 5.5F, -0.3491F, 0.0F, 0.0F));

		PartDefinition leg3_r4 = leg4.addOrReplaceChild("leg3_r4", CubeListBuilder.create().texOffs(142, 37).addBox(3.0F, -9.0F, -2.5F, 3.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, 12.0F, 5.5F, 0.3491F, 0.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 256, 256);
	}

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {

	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		gaia.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}
}