package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.ElectroniteEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Electronite, modelled after its reference painting (generated with its 512x512 box-UV texture): a violet cylinder in
 * stacked octagonal tiers (three crossed boxes each) with grille bands, a row of lamps,
 * blue porthole eyes and a stepped cone; ball shoulders, accordion arms, heavy forearms and three-clawed hands; short
 * round legs with side discs. arm1 is the right arm (model -x). No two faces share a plane, so nothing z-fights.
 */
public class ElectroniteModel extends HierarchicalModel<ElectroniteEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite"), "main");
	/** Palm centres (between the claws) relative to the arm pivots, the chest hatch relative to the body pivot and the cone's tip relative to the head, in model pixels. */
	private static final float[] RIGHT_PALM = {-3F, 27.5F, 0F}, LEFT_PALM = {3F, 27.5F, 0F}, CHEST = {0F, -2F, -12.5F}, CROWN = {0F, -24F, 0F};
	private final ModelPart root;
	private final ModelPart electronite;
	private final ModelPart body;
	private final ModelPart head;
	private final ModelPart arm1;
	private final ModelPart arm2;
	private final ModelPart leg1;
	private final ModelPart leg2;

	public ElectroniteModel(ModelPart root) {
		this.root = root;
		this.electronite = root.getChild("electronite");
		this.body = root.getChild("electronite").getChild("body");
		this.head = root.getChild("electronite").getChild("head");
		this.arm1 = root.getChild("electronite").getChild("arm1");
		this.arm2 = root.getChild("electronite").getChild("arm2");
		this.leg1 = root.getChild("electronite").getChild("leg1");
		this.leg2 = root.getChild("electronite").getChild("leg2");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition electronite = partdefinition.addOrReplaceChild("electronite", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition body = electronite.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(80, 0).addBox(-12.0F, 11.0F, -8.0F, 24.0F, 11.0F, 16.0F)
			.texOffs(240, 53).addBox(-8.0F, 11.0F, -12.0F, 16.0F, 11.0F, 4.0F)
			.texOffs(280, 53).addBox(-8.0F, 11.0F, 8.0F, 16.0F, 11.0F, 4.0F)
			.texOffs(320, 53).addBox(-11.0F, 11.0F, -11.0F, 3.0F, 11.0F, 3.0F)
			.texOffs(332, 53).addBox(-11.0F, 11.0F, 8.0F, 3.0F, 11.0F, 3.0F)
			.texOffs(344, 53).addBox(8.0F, 11.0F, -11.0F, 3.0F, 11.0F, 3.0F)
			.texOffs(356, 53).addBox(8.0F, 11.0F, 8.0F, 3.0F, 11.0F, 3.0F)
			.texOffs(268, 33).addBox(-8.0F, 22.0F, -8.0F, 16.0F, 2.0F, 16.0F)
			.texOffs(36, 33).addBox(-13.0F, 8.0F, -8.0F, 26.0F, 3.0F, 16.0F)
			.texOffs(408, 69).addBox(-8.0F, 8.0F, -13.0F, 16.0F, 3.0F, 5.0F)
			.texOffs(450, 69).addBox(-8.0F, 8.0F, 8.0F, 16.0F, 3.0F, 5.0F)
			.texOffs(312, 80).addBox(-11.0F, 8.0F, -11.0F, 3.0F, 3.0F, 3.0F)
			.texOffs(324, 80).addBox(-11.0F, 8.0F, 8.0F, 3.0F, 3.0F, 3.0F)
			.texOffs(336, 80).addBox(8.0F, 8.0F, -11.0F, 3.0F, 3.0F, 3.0F)
			.texOffs(348, 80).addBox(8.0F, 8.0F, 8.0F, 3.0F, 3.0F, 3.0F)
			.texOffs(0, 0).addBox(-12.0F, -9.0F, -8.0F, 24.0F, 17.0F, 16.0F)
			.texOffs(244, 0).addBox(-8.0F, -9.0F, -12.0F, 16.0F, 17.0F, 4.0F)
			.texOffs(284, 0).addBox(-8.0F, -9.0F, 8.0F, 16.0F, 17.0F, 4.0F)
			.texOffs(496, 0).addBox(-11.0F, -9.0F, -11.0F, 3.0F, 17.0F, 3.0F)
			.texOffs(0, 33).addBox(-11.0F, -9.0F, 8.0F, 3.0F, 17.0F, 3.0F)
			.texOffs(12, 33).addBox(8.0F, -9.0F, -11.0F, 3.0F, 17.0F, 3.0F)
			.texOffs(24, 33).addBox(8.0F, -9.0F, 8.0F, 3.0F, 17.0F, 3.0F)
			.texOffs(120, 33).addBox(-13.0F, -12.0F, -8.0F, 26.0F, 3.0F, 16.0F)
			.texOffs(0, 80).addBox(-8.0F, -12.0F, -13.0F, 16.0F, 3.0F, 5.0F)
			.texOffs(42, 80).addBox(-8.0F, -12.0F, 8.0F, 16.0F, 3.0F, 5.0F)
			.texOffs(360, 80).addBox(-11.0F, -12.0F, -11.0F, 3.0F, 3.0F, 3.0F)
			.texOffs(372, 80).addBox(-11.0F, -12.0F, 8.0F, 3.0F, 3.0F, 3.0F)
			.texOffs(384, 80).addBox(8.0F, -12.0F, -11.0F, 3.0F, 3.0F, 3.0F)
			.texOffs(396, 80).addBox(8.0F, -12.0F, 8.0F, 3.0F, 3.0F, 3.0F)
			.texOffs(324, 0).addBox(-11.0F, -19.0F, -7.0F, 22.0F, 7.0F, 14.0F)
			.texOffs(476, 53).addBox(-7.0F, -19.0F, -11.0F, 14.0F, 7.0F, 4.0F)
			.texOffs(0, 69).addBox(-7.0F, -19.0F, 7.0F, 14.0F, 7.0F, 4.0F)
			.texOffs(172, 69).addBox(-10.0F, -19.0F, -10.0F, 3.0F, 7.0F, 3.0F)
			.texOffs(184, 69).addBox(-10.0F, -19.0F, 7.0F, 3.0F, 7.0F, 3.0F)
			.texOffs(196, 69).addBox(7.0F, -19.0F, -10.0F, 3.0F, 7.0F, 3.0F)
			.texOffs(208, 69).addBox(7.0F, -19.0F, 7.0F, 3.0F, 7.0F, 3.0F)
			.texOffs(332, 33).addBox(-12.0F, -21.0F, -8.0F, 24.0F, 2.0F, 16.0F)
			.texOffs(408, 80).addBox(-8.0F, -21.0F, -12.0F, 16.0F, 2.0F, 4.0F)
			.texOffs(448, 80).addBox(-8.0F, -21.0F, 8.0F, 16.0F, 2.0F, 4.0F)
			.texOffs(192, 88).addBox(-11.0F, -21.0F, -11.0F, 3.0F, 2.0F, 3.0F)
			.texOffs(204, 88).addBox(-11.0F, -21.0F, 8.0F, 3.0F, 2.0F, 3.0F)
			.texOffs(216, 88).addBox(8.0F, -21.0F, -11.0F, 3.0F, 2.0F, 3.0F)
			.texOffs(228, 88).addBox(8.0F, -21.0F, 8.0F, 3.0F, 2.0F, 3.0F), PartPose.offsetAndRotation(0.0F, -23.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition head = electronite.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(204, 33).addBox(-10.0F, -7.0F, -6.0F, 20.0F, 7.0F, 12.0F)
			.texOffs(36, 69).addBox(-6.0F, -7.0F, -10.0F, 12.0F, 7.0F, 4.0F)
			.texOffs(68, 69).addBox(-6.0F, -7.0F, 6.0F, 12.0F, 7.0F, 4.0F)
			.texOffs(296, 69).addBox(-8.0F, -7.0F, -8.0F, 2.0F, 7.0F, 2.0F)
			.texOffs(304, 69).addBox(-8.0F, -7.0F, 6.0F, 2.0F, 7.0F, 2.0F)
			.texOffs(312, 69).addBox(6.0F, -7.0F, -8.0F, 2.0F, 7.0F, 2.0F)
			.texOffs(320, 69).addBox(6.0F, -7.0F, 6.0F, 2.0F, 7.0F, 2.0F)
			.texOffs(0, 53).addBox(-11.0F, -9.0F, -7.0F, 22.0F, 2.0F, 14.0F)
			.texOffs(0, 88).addBox(-7.0F, -9.0F, -11.0F, 14.0F, 2.0F, 4.0F)
			.texOffs(36, 88).addBox(-7.0F, -9.0F, 7.0F, 14.0F, 2.0F, 4.0F)
			.texOffs(240, 88).addBox(-10.0F, -9.0F, -10.0F, 3.0F, 2.0F, 3.0F)
			.texOffs(252, 88).addBox(-10.0F, -9.0F, 7.0F, 3.0F, 2.0F, 3.0F)
			.texOffs(264, 88).addBox(7.0F, -9.0F, -10.0F, 3.0F, 2.0F, 3.0F)
			.texOffs(276, 88).addBox(7.0F, -9.0F, 7.0F, 3.0F, 2.0F, 3.0F)
			.texOffs(72, 53).addBox(-9.0F, -13.0F, -6.0F, 18.0F, 4.0F, 12.0F)
			.texOffs(228, 80).addBox(-6.0F, -13.0F, -9.0F, 12.0F, 4.0F, 3.0F)
			.texOffs(258, 80).addBox(-6.0F, -13.0F, 6.0F, 12.0F, 4.0F, 3.0F)
			.texOffs(72, 88).addBox(-8.0F, -13.0F, -8.0F, 2.0F, 4.0F, 2.0F)
			.texOffs(80, 88).addBox(-8.0F, -13.0F, 6.0F, 2.0F, 4.0F, 2.0F)
			.texOffs(88, 88).addBox(6.0F, -13.0F, -8.0F, 2.0F, 4.0F, 2.0F)
			.texOffs(96, 88).addBox(6.0F, -13.0F, 6.0F, 2.0F, 4.0F, 2.0F)
			.texOffs(368, 53).addBox(-7.0F, -16.0F, -5.0F, 14.0F, 3.0F, 10.0F)
			.texOffs(288, 88).addBox(-5.0F, -16.0F, -7.0F, 10.0F, 3.0F, 2.0F)
			.texOffs(312, 88).addBox(-5.0F, -16.0F, 5.0F, 10.0F, 3.0F, 2.0F)
			.texOffs(336, 88).addBox(-7.0F, -16.0F, -7.0F, 2.0F, 3.0F, 2.0F)
			.texOffs(344, 88).addBox(-7.0F, -16.0F, 5.0F, 2.0F, 3.0F, 2.0F)
			.texOffs(352, 88).addBox(5.0F, -16.0F, -7.0F, 2.0F, 3.0F, 2.0F)
			.texOffs(360, 88).addBox(5.0F, -16.0F, 5.0F, 2.0F, 3.0F, 2.0F)
			.texOffs(328, 69).addBox(-5.0F, -19.0F, -3.0F, 10.0F, 3.0F, 6.0F)
			.texOffs(368, 88).addBox(-3.0F, -19.0F, -5.0F, 6.0F, 3.0F, 2.0F)
			.texOffs(384, 88).addBox(-3.0F, -19.0F, 3.0F, 6.0F, 3.0F, 2.0F)
			.texOffs(424, 88).addBox(-4.0F, -19.0F, -4.0F, 1.0F, 3.0F, 1.0F)
			.texOffs(428, 88).addBox(-4.0F, -19.0F, 3.0F, 1.0F, 3.0F, 1.0F)
			.texOffs(432, 88).addBox(3.0F, -19.0F, -4.0F, 1.0F, 3.0F, 1.0F)
			.texOffs(436, 88).addBox(3.0F, -19.0F, 3.0F, 1.0F, 3.0F, 1.0F)
			.texOffs(288, 80).addBox(-3.5F, -21.0F, -2.5F, 7.0F, 2.0F, 5.0F)
			.texOffs(452, 88).addBox(-2.5F, -21.0F, -3.5F, 5.0F, 2.0F, 1.0F)
			.texOffs(464, 88).addBox(-2.5F, -21.0F, 2.5F, 5.0F, 2.0F, 1.0F)
			.texOffs(440, 88).addBox(-2.0F, -23.0F, -1.0F, 4.0F, 2.0F, 2.0F)
			.texOffs(476, 88).addBox(-1.0F, -23.0F, -2.0F, 2.0F, 2.0F, 1.0F)
			.texOffs(482, 88).addBox(-1.0F, -23.0F, 1.0F, 2.0F, 2.0F, 1.0F)
			.texOffs(488, 88).addBox(-1.0F, -24.0F, -1.0F, 2.0F, 1.0F, 2.0F), PartPose.offsetAndRotation(0.0F, -44.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition arm1 = electronite.addOrReplaceChild("arm1", CubeListBuilder.create()
			.texOffs(132, 53).addBox(-7.0F, -4.0F, -4.0F, 9.0F, 8.0F, 8.0F)
			.texOffs(416, 53).addBox(-8.0F, -3.0F, -3.0F, 1.0F, 6.0F, 6.0F)
			.texOffs(430, 53).addBox(-5.0F, 4.0F, -2.0F, 4.0F, 8.0F, 4.0F)
			.texOffs(84, 80).addBox(-6.0F, 4.5F, -3.0F, 6.0F, 2.0F, 6.0F)
			.texOffs(108, 80).addBox(-6.0F, 7.0F, -3.0F, 6.0F, 2.0F, 6.0F)
			.texOffs(132, 80).addBox(-6.0F, 9.5F, -3.0F, 6.0F, 2.0F, 6.0F)
			.texOffs(360, 69).addBox(-6.0F, 12.0F, -3.0F, 6.0F, 3.0F, 6.0F)
			.texOffs(412, 33).addBox(-7.0F, 15.0F, -4.0F, 8.0F, 9.0F, 8.0F)
			.texOffs(100, 69).addBox(-7.5F, 21.0F, -4.5F, 9.0F, 2.0F, 9.0F)
			.texOffs(220, 69).addBox(-6.0F, 23.5F, -3.0F, 6.0F, 4.0F, 6.0F), PartPose.offsetAndRotation(-13.0F, -29.0F, 0.0F, 0.0F, 0.0F, 0.1396F));
		PartDefinition arm1_claw0 = arm1.addOrReplaceChild("arm1_claw0", CubeListBuilder.create()
			.texOffs(104, 88).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(-4.4F, 27.0F, -2.0F, -0.2094F, 0.0F, 0.0F));
		PartDefinition arm1_claw0_tip = arm1_claw0.addOrReplaceChild("arm1_claw0_tip", CubeListBuilder.create()
			.texOffs(400, 88).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.6632F, 0.0F, 0.0F));
		PartDefinition arm1_claw1 = arm1.addOrReplaceChild("arm1_claw1", CubeListBuilder.create()
			.texOffs(112, 88).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(-1.6F, 27.0F, -2.0F, -0.2094F, 0.0F, 0.0F));
		PartDefinition arm1_claw1_tip = arm1_claw1.addOrReplaceChild("arm1_claw1_tip", CubeListBuilder.create()
			.texOffs(404, 88).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.6632F, 0.0F, 0.0F));
		PartDefinition arm1_claw2 = arm1.addOrReplaceChild("arm1_claw2", CubeListBuilder.create()
			.texOffs(120, 88).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(-3.0F, 27.0F, 1.6F, 0.2094F, 0.0F, 0.0F));
		PartDefinition arm1_claw2_tip = arm1_claw2.addOrReplaceChild("arm1_claw2_tip", CubeListBuilder.create()
			.texOffs(408, 88).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, -0.6632F, 0.0F, 0.0F));
		PartDefinition arm2 = electronite.addOrReplaceChild("arm2", CubeListBuilder.create()
			.texOffs(166, 53).addBox(-2.0F, -4.0F, -4.0F, 9.0F, 8.0F, 8.0F)
			.texOffs(446, 53).addBox(7.0F, -3.0F, -3.0F, 1.0F, 6.0F, 6.0F)
			.texOffs(460, 53).addBox(1.0F, 4.0F, -2.0F, 4.0F, 8.0F, 4.0F)
			.texOffs(156, 80).addBox(0.0F, 4.5F, -3.0F, 6.0F, 2.0F, 6.0F)
			.texOffs(180, 80).addBox(0.0F, 7.0F, -3.0F, 6.0F, 2.0F, 6.0F)
			.texOffs(204, 80).addBox(0.0F, 9.5F, -3.0F, 6.0F, 2.0F, 6.0F)
			.texOffs(384, 69).addBox(0.0F, 12.0F, -3.0F, 6.0F, 3.0F, 6.0F)
			.texOffs(444, 33).addBox(-1.0F, 15.0F, -4.0F, 8.0F, 9.0F, 8.0F)
			.texOffs(136, 69).addBox(-1.5F, 21.0F, -4.5F, 9.0F, 2.0F, 9.0F)
			.texOffs(244, 69).addBox(0.0F, 23.5F, -3.0F, 6.0F, 4.0F, 6.0F), PartPose.offsetAndRotation(13.0F, -29.0F, 0.0F, 0.0F, 0.0F, -0.1396F));
		PartDefinition arm2_claw0 = arm2.addOrReplaceChild("arm2_claw0", CubeListBuilder.create()
			.texOffs(128, 88).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(4.4F, 27.0F, -2.0F, -0.2094F, 0.0F, 0.0F));
		PartDefinition arm2_claw0_tip = arm2_claw0.addOrReplaceChild("arm2_claw0_tip", CubeListBuilder.create()
			.texOffs(412, 88).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.6632F, 0.0F, 0.0F));
		PartDefinition arm2_claw1 = arm2.addOrReplaceChild("arm2_claw1", CubeListBuilder.create()
			.texOffs(136, 88).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(1.6F, 27.0F, -2.0F, -0.2094F, 0.0F, 0.0F));
		PartDefinition arm2_claw1_tip = arm2_claw1.addOrReplaceChild("arm2_claw1_tip", CubeListBuilder.create()
			.texOffs(416, 88).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.6632F, 0.0F, 0.0F));
		PartDefinition arm2_claw2 = arm2.addOrReplaceChild("arm2_claw2", CubeListBuilder.create()
			.texOffs(144, 88).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(3.0F, 27.0F, 1.6F, 0.2094F, 0.0F, 0.0F));
		PartDefinition arm2_claw2_tip = arm2_claw2.addOrReplaceChild("arm2_claw2_tip", CubeListBuilder.create()
			.texOffs(420, 88).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, -0.6632F, 0.0F, 0.0F));
		PartDefinition leg1 = electronite.addOrReplaceChild("leg1", CubeListBuilder.create()
			.texOffs(160, 0).addBox(-4.5F, -1.5F, -6.0F, 9.0F, 10.0F, 12.0F)
			.texOffs(200, 53).addBox(-5.5F, 0.0F, -4.5F, 1.0F, 7.0F, 9.0F)
			.texOffs(268, 69).addBox(-6.5F, 1.5F, -3.0F, 1.0F, 4.0F, 6.0F)
			.texOffs(396, 0).addBox(-5.0F, 8.0F, -8.0F, 10.0F, 6.0F, 15.0F)
			.texOffs(152, 88).addBox(-4.0F, 9.0F, -10.0F, 8.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(-7.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition leg2 = electronite.addOrReplaceChild("leg2", CubeListBuilder.create()
			.texOffs(202, 0).addBox(-4.5F, -1.5F, -6.0F, 9.0F, 10.0F, 12.0F)
			.texOffs(220, 53).addBox(4.5F, 0.0F, -4.5F, 1.0F, 7.0F, 9.0F)
			.texOffs(282, 69).addBox(5.5F, 1.5F, -3.0F, 1.0F, 4.0F, 6.0F)
			.texOffs(446, 0).addBox(-5.0F, 8.0F, -8.0F, 10.0F, 6.0F, 15.0F)
			.texOffs(172, 88).addBox(-4.0F, 9.0F, -10.0F, 8.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(7.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 512, 512);
	}

	@Override public ModelPart root() { return root; }

	@Override public void setupAnim(ElectroniteEntity entity, float swing, float amount, float age, float yaw, float pitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		animate(entity.deathAnimation, BossDeathAnimation.DEATH, age);
		animate(entity.idleAnimation, ElectroniteAnimation.IDLE, age);
		if (!entity.isChanneling())
			animateWalk(entity.isHunting() ? ElectroniteAnimation.RUN : ElectroniteAnimation.WALK, swing, amount, entity.isHunting() ? 1.5F : 2F, entity.isHunting() ? 2.5F : 2F);
		for (int i = 1; i < entity.castAnimations.length; i++) animate(entity.castAnimations[i], ElectroniteAnimation.CAST[i], age, i == ElectroniteEntity.NO_BRAKES ? 1.6F : 1);
		animate(entity.throwAnimation, ElectroniteAnimation.THROW, age);
		animate(entity.fridgeThrowAnimation, ElectroniteAnimation.FRIDGE_THROW, age);
		animate(entity.leapAirAnimation, ElectroniteAnimation.LEAP_AIR, age);
		animate(entity.landAnimation, ElectroniteAnimation.LEAP_LAND, age);
		animate(entity.attackAnimation, ElectroniteAnimation.ATTACK, age);
		// The head is a cone on a cylinder: it turns freely but only nods a little.
		head.yRot += Mth.clamp(yaw, -45, 45) * Mth.DEG_TO_RAD;
		head.xRot += Mth.clamp(pitch, -12, 12) * Mth.DEG_TO_RAD;
		HurtReaction.recoil(this, entity, age);
	}

	/** Moves the pose stack along the part chain from the model root to the given part. */
	private void chain(PoseStack pose, ModelPart... parts) { for (ModelPart part : parts) part.translateAndRotate(pose); }
	public void translateToHand(PoseStack pose, boolean right) {
		chain(pose, electronite, right ? arm1 : arm2); float[] p = right ? RIGHT_PALM : LEFT_PALM;
		pose.translate(p[0] / 16, p[1] / 16, p[2] / 16);
	}
	public void translateToBody(PoseStack pose) { chain(pose, electronite, body); }
	public void translateToChest(PoseStack pose) { translateToBody(pose); pose.translate(CHEST[0] / 16, CHEST[1] / 16, CHEST[2] / 16); }
	public void translateToCrown(PoseStack pose) { chain(pose, electronite, head); pose.translate(CROWN[0] / 16, CROWN[1] / 16, CROWN[2] / 16); }
}
