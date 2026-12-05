package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.ScathraxEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Scathrax, the Demon of Black Blood (generated with its 256x256 box-UV texture and glow map): a gaunt black vampire
 * with a beaked face, curved three-segment horns and a spiked crown, a collar of blood spikes and two tall tendrils on
 * its back, a red crystal in the chest, long arms with four hooked claws, legs tapering to points and a tattered
 * crimson cape (cape1 > cape2 and the side flaps cape_l / cape_r) whose holes and ragged hem are cut out of the texture.
 * The head and arms hang from the body, so they follow every lean of the torso.
 * arm1 is the right arm (model -x). No two outward faces share a plane.
 */
public class ScathraxModel extends HierarchicalModel<ScathraxEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "scathrax"), "main");
	private final ModelPart root;
	private final ModelPart scathrax;
	private final ModelPart body;
	private final ModelPart cape1;
	private final ModelPart cape2;
	private final ModelPart cape_l;
	private final ModelPart cape_r;
	private final ModelPart head;
	private final ModelPart arm1;
	private final ModelPart arm1_fore;
	private final ModelPart arm1_hand;
	private final ModelPart arm2;
	private final ModelPart arm2_fore;
	private final ModelPart arm2_hand;
	private final ModelPart leg1;
	private final ModelPart leg1_shin;
	private final ModelPart leg2;
	private final ModelPart leg2_shin;

	public ScathraxModel(ModelPart root) {
		this.root = root;
		this.scathrax = root.getChild("scathrax");
		this.body = root.getChild("scathrax").getChild("body");
		this.cape1 = root.getChild("scathrax").getChild("body").getChild("cape1");
		this.cape2 = root.getChild("scathrax").getChild("body").getChild("cape1").getChild("cape2");
		this.cape_l = root.getChild("scathrax").getChild("body").getChild("cape_l");
		this.cape_r = root.getChild("scathrax").getChild("body").getChild("cape_r");
		this.head = root.getChild("scathrax").getChild("body").getChild("head");
		this.arm1 = root.getChild("scathrax").getChild("body").getChild("arm1");
		this.arm1_fore = root.getChild("scathrax").getChild("body").getChild("arm1").getChild("arm1_fore");
		this.arm1_hand = root.getChild("scathrax").getChild("body").getChild("arm1").getChild("arm1_fore").getChild("arm1_hand");
		this.arm2 = root.getChild("scathrax").getChild("body").getChild("arm2");
		this.arm2_fore = root.getChild("scathrax").getChild("body").getChild("arm2").getChild("arm2_fore");
		this.arm2_hand = root.getChild("scathrax").getChild("body").getChild("arm2").getChild("arm2_fore").getChild("arm2_hand");
		this.leg1 = root.getChild("scathrax").getChild("leg1");
		this.leg1_shin = root.getChild("scathrax").getChild("leg1").getChild("leg1_shin");
		this.leg2 = root.getChild("scathrax").getChild("leg2");
		this.leg2_shin = root.getChild("scathrax").getChild("leg2").getChild("leg2_shin");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition scathrax = partdefinition.addOrReplaceChild("scathrax", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, -6.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition body = scathrax.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(4, 33).addBox(-3.0F, -3.0F, -2.0F, 6.0F, 4.0F, 4.0F)
			.texOffs(24, 33).addBox(-2.5F, -7.0F, -2.0F, 5.0F, 4.0F, 4.0F)
			.texOffs(140, 0).addBox(-4.5F, -16.0F, -2.5F, 9.0F, 9.0F, 5.0F)
			.texOffs(200, 33).addBox(-1.0F, -13.0F, -3.2F, 2.0F, 3.0F, 1.0F)
			.texOffs(8, 42).addBox(-0.5F, -6.5F, -2.4F, 1.0F, 2.0F, 1.0F)
			.texOffs(64, 33).addBox(-5.5F, -17.0F, -2.0F, 3.0F, 3.0F, 4.0F)
			.texOffs(78, 33).addBox(2.5F, -17.0F, -2.0F, 3.0F, 3.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition collar1 = body.addOrReplaceChild("collar1", CubeListBuilder.create()
			.texOffs(224, 0).addBox(-1.0F, -9.0F, -0.5F, 2.0F, 9.0F, 1.0F), PartPose.offsetAndRotation(-4.0F, -16.0F, 0.0F, 0.0F, 0.0F, -0.6109F));
		PartDefinition collar2 = body.addOrReplaceChild("collar2", CubeListBuilder.create()
			.texOffs(230, 0).addBox(-1.0F, -9.0F, -0.5F, 2.0F, 9.0F, 1.0F), PartPose.offsetAndRotation(4.0F, -16.0F, 0.0F, 0.0F, 0.0F, 0.6109F));
		PartDefinition collar3 = body.addOrReplaceChild("collar3", CubeListBuilder.create()
			.texOffs(42, 33).addBox(-0.5F, -7.0F, -0.5F, 1.0F, 7.0F, 1.0F), PartPose.offsetAndRotation(-2.5F, -16.0F, -1.0F, 0.2094F, 0.0F, -0.3142F));
		PartDefinition collar4 = body.addOrReplaceChild("collar4", CubeListBuilder.create()
			.texOffs(46, 33).addBox(-0.5F, -7.0F, -0.5F, 1.0F, 7.0F, 1.0F), PartPose.offsetAndRotation(2.5F, -16.0F, -1.0F, 0.2094F, 0.0F, 0.3142F));
		PartDefinition collar5 = body.addOrReplaceChild("collar5", CubeListBuilder.create()
			.texOffs(92, 33).addBox(-0.5F, -6.0F, -0.5F, 1.0F, 6.0F, 1.0F), PartPose.offsetAndRotation(-5.0F, -15.0F, 0.5F, 0.0F, 0.0F, -1.2566F));
		PartDefinition collar6 = body.addOrReplaceChild("collar6", CubeListBuilder.create()
			.texOffs(96, 33).addBox(-0.5F, -6.0F, -0.5F, 1.0F, 6.0F, 1.0F), PartPose.offsetAndRotation(5.0F, -15.0F, 0.5F, 0.0F, 0.0F, 1.2566F));
		PartDefinition tendril1 = body.addOrReplaceChild("tendril1", CubeListBuilder.create()
			.texOffs(108, 0).addBox(-0.5F, -16.0F, -0.5F, 1.0F, 16.0F, 1.0F), PartPose.offsetAndRotation(-2.0F, -16.0F, 2.0F, -0.1745F, 0.0F, -0.2094F));
		PartDefinition tendril1_tip = tendril1.addOrReplaceChild("tendril1_tip", CubeListBuilder.create()
			.texOffs(100, 33).addBox(-0.5F, -6.35F, -0.5F, 1.0F, 6.0F, 1.0F), PartPose.offsetAndRotation(0.0F, -16.0F, 0.0F, 0.0F, 0.0F, 0.5236F));
		PartDefinition tendril2 = body.addOrReplaceChild("tendril2", CubeListBuilder.create()
			.texOffs(112, 0).addBox(-0.5F, -16.0F, -0.5F, 1.0F, 16.0F, 1.0F), PartPose.offsetAndRotation(2.0F, -16.0F, 2.0F, -0.1745F, 0.0F, 0.2094F));
		PartDefinition tendril2_tip = tendril2.addOrReplaceChild("tendril2_tip", CubeListBuilder.create()
			.texOffs(104, 33).addBox(-0.5F, -6.35F, -0.5F, 1.0F, 6.0F, 1.0F), PartPose.offsetAndRotation(0.0F, -16.0F, 0.0F, 0.0F, 0.0F, -0.5236F));
		PartDefinition cape1 = body.addOrReplaceChild("cape1", CubeListBuilder.create()
			.texOffs(74, 0).addBox(-8.0F, 0.0F, 0.0F, 16.0F, 20.0F, 1.0F), PartPose.offsetAndRotation(0.0F, -16.0F, 2.8F, 0.1396F, 0.0F, 0.0F));
		PartDefinition cape2 = cape1.addOrReplaceChild("cape2", CubeListBuilder.create()
			.texOffs(32, 0).addBox(-10.0F, 0.0F, 0.0F, 20.0F, 22.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 20.0F, 0.0F, 0.0873F, 0.0F, 0.0F));
		PartDefinition cape_l = body.addOrReplaceChild("cape_l", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-0.5F, 0.0F, 0.0F, 1.0F, 26.0F, 7.0F), PartPose.offsetAndRotation(-6.5F, -15.0F, 1.5F, 0.0F, 0.0F, 0.1745F));
		PartDefinition cape_r = body.addOrReplaceChild("cape_r", CubeListBuilder.create()
			.texOffs(16, 0).addBox(-0.5F, 0.0F, 0.0F, 1.0F, 26.0F, 7.0F), PartPose.offsetAndRotation(6.5F, -15.0F, 1.5F, 0.0F, 0.0F, -0.1745F));
		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(152, 33).addBox(-1.0F, -3.0F, -1.0F, 2.0F, 3.0F, 2.0F)
			.texOffs(236, 0).addBox(-2.0F, -9.0F, -2.0F, 4.0F, 6.0F, 4.0F)
			.texOffs(50, 33).addBox(-1.0F, -7.0F, -7.0F, 2.0F, 3.0F, 5.0F)
			.texOffs(206, 33).addBox(-0.5F, -5.0F, -9.0F, 1.0F, 2.0F, 2.0F)
			.texOffs(12, 42).addBox(-0.5F, -8.5F, -2.6F, 1.0F, 1.0F, 1.0F), PartPose.offsetAndRotation(0.0F, -16.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition horn1 = head.addOrReplaceChild("horn1", CubeListBuilder.create()
			.texOffs(108, 33).addBox(-1.0F, -5.0F, -1.0F, 2.0F, 5.0F, 2.0F), PartPose.offsetAndRotation(-1.5F, -8.5F, 0.0F, -0.1745F, 0.0F, -0.6109F));
		PartDefinition horn1_mid = horn1.addOrReplaceChild("horn1_mid", CubeListBuilder.create()
			.texOffs(124, 33).addBox(-1.0F, -4.65F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(0.0F, -5.0F, 0.0F, 0.0F, 0.0F, 0.4363F));
		PartDefinition horn1_tip = horn1_mid.addOrReplaceChild("horn1_tip", CubeListBuilder.create()
			.texOffs(160, 33).addBox(-0.5F, -4.35F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(0.0F, -4.0F, 0.0F, 0.0F, 0.0F, 0.6109F));
		PartDefinition horn2 = head.addOrReplaceChild("horn2", CubeListBuilder.create()
			.texOffs(116, 33).addBox(-1.0F, -5.0F, -1.0F, 2.0F, 5.0F, 2.0F), PartPose.offsetAndRotation(1.5F, -8.5F, 0.0F, -0.1745F, 0.0F, 0.6109F));
		PartDefinition horn2_mid = horn2.addOrReplaceChild("horn2_mid", CubeListBuilder.create()
			.texOffs(132, 33).addBox(-1.0F, -4.65F, -1.0F, 2.0F, 4.0F, 2.0F), PartPose.offsetAndRotation(0.0F, -5.0F, 0.0F, 0.0F, 0.0F, -0.4363F));
		PartDefinition horn2_tip = horn2_mid.addOrReplaceChild("horn2_tip", CubeListBuilder.create()
			.texOffs(164, 33).addBox(-0.5F, -4.35F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(0.0F, -4.0F, 0.0F, 0.0F, 0.0F, -0.6109F));
		PartDefinition crown1 = head.addOrReplaceChild("crown1", CubeListBuilder.create()
			.texOffs(140, 33).addBox(-0.5F, -5.0F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(0.0F, -9.0F, 0.5F, -0.3142F, 0.0F, 0.0F));
		PartDefinition crown2 = head.addOrReplaceChild("crown2", CubeListBuilder.create()
			.texOffs(144, 33).addBox(-0.5F, -5.0F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(-1.0F, -9.0F, 1.0F, -0.4363F, 0.0F, -0.384F));
		PartDefinition crown3 = head.addOrReplaceChild("crown3", CubeListBuilder.create()
			.texOffs(148, 33).addBox(-0.5F, -5.0F, -0.5F, 1.0F, 5.0F, 1.0F), PartPose.offsetAndRotation(1.0F, -9.0F, 1.0F, -0.4363F, 0.0F, 0.384F));
		PartDefinition arm1 = body.addOrReplaceChild("arm1", CubeListBuilder.create()
			.texOffs(168, 0).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 11.0F, 3.0F), PartPose.offsetAndRotation(-6.0F, -15.0F, 0.0F, 0.0F, 0.0F, 0.3491F));
		PartDefinition arm1_fore = arm1.addOrReplaceChild("arm1_fore", CubeListBuilder.create()
			.texOffs(192, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 10.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 11.0F, 0.0F, -0.1745F, 0.0F, 0.0F));
		PartDefinition arm1_hand = arm1_fore.addOrReplaceChild("arm1_hand", CubeListBuilder.create()
			.texOffs(212, 33).addBox(-1.5F, 0.0F, -1.0F, 3.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition arm1_claw0 = arm1_hand.addOrReplaceChild("arm1_claw0", CubeListBuilder.create()
			.texOffs(168, 33).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(-1.65F, 2.0F, -0.6F, -0.3142F, 0.0F, -0.2094F));
		PartDefinition arm1_claw0_tip = arm1_claw0.addOrReplaceChild("arm1_claw0_tip", CubeListBuilder.create()
			.texOffs(222, 33).addBox(-0.5F, 0.35F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.4887F, 0.0F, 0.0F));
		PartDefinition arm1_claw1 = arm1_hand.addOrReplaceChild("arm1_claw1", CubeListBuilder.create()
			.texOffs(172, 33).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(-0.55F, 2.0F, -1.1F, -0.3142F, 0.0F, -0.0698F));
		PartDefinition arm1_claw1_tip = arm1_claw1.addOrReplaceChild("arm1_claw1_tip", CubeListBuilder.create()
			.texOffs(226, 33).addBox(-0.5F, 0.35F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.4887F, 0.0F, 0.0F));
		PartDefinition arm1_claw2 = arm1_hand.addOrReplaceChild("arm1_claw2", CubeListBuilder.create()
			.texOffs(176, 33).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(0.55F, 2.0F, -0.6F, -0.3142F, 0.0F, 0.0698F));
		PartDefinition arm1_claw2_tip = arm1_claw2.addOrReplaceChild("arm1_claw2_tip", CubeListBuilder.create()
			.texOffs(230, 33).addBox(-0.5F, 0.35F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.4887F, 0.0F, 0.0F));
		PartDefinition arm1_claw3 = arm1_hand.addOrReplaceChild("arm1_claw3", CubeListBuilder.create()
			.texOffs(180, 33).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(1.2F, 2.0F, 0.6F, 0.3142F, 0.0F, 0.2443F));
		PartDefinition arm1_claw3_tip = arm1_claw3.addOrReplaceChild("arm1_claw3_tip", CubeListBuilder.create()
			.texOffs(234, 33).addBox(-0.5F, 0.35F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, -0.4887F, 0.0F, 0.0F));
		PartDefinition arm2 = body.addOrReplaceChild("arm2", CubeListBuilder.create()
			.texOffs(180, 0).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 11.0F, 3.0F), PartPose.offsetAndRotation(6.0F, -15.0F, 0.0F, 0.0F, 0.0F, -0.3491F));
		PartDefinition arm2_fore = arm2.addOrReplaceChild("arm2_fore", CubeListBuilder.create()
			.texOffs(200, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 10.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 11.0F, 0.0F, -0.1745F, 0.0F, 0.0F));
		PartDefinition arm2_hand = arm2_fore.addOrReplaceChild("arm2_hand", CubeListBuilder.create()
			.texOffs(238, 33).addBox(-1.5F, 0.0F, -1.0F, 3.0F, 2.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition arm2_claw0 = arm2_hand.addOrReplaceChild("arm2_claw0", CubeListBuilder.create()
			.texOffs(184, 33).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(1.65F, 2.0F, -0.6F, -0.3142F, 0.0F, 0.2094F));
		PartDefinition arm2_claw0_tip = arm2_claw0.addOrReplaceChild("arm2_claw0_tip", CubeListBuilder.create()
			.texOffs(248, 33).addBox(-0.5F, 0.35F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.4887F, 0.0F, 0.0F));
		PartDefinition arm2_claw1 = arm2_hand.addOrReplaceChild("arm2_claw1", CubeListBuilder.create()
			.texOffs(188, 33).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(0.55F, 2.0F, -1.1F, -0.3142F, 0.0F, 0.0698F));
		PartDefinition arm2_claw1_tip = arm2_claw1.addOrReplaceChild("arm2_claw1_tip", CubeListBuilder.create()
			.texOffs(252, 33).addBox(-0.5F, 0.35F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.4887F, 0.0F, 0.0F));
		PartDefinition arm2_claw2 = arm2_hand.addOrReplaceChild("arm2_claw2", CubeListBuilder.create()
			.texOffs(192, 33).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(-0.55F, 2.0F, -0.6F, -0.3142F, 0.0F, -0.0698F));
		PartDefinition arm2_claw2_tip = arm2_claw2.addOrReplaceChild("arm2_claw2_tip", CubeListBuilder.create()
			.texOffs(0, 42).addBox(-0.5F, 0.35F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.4887F, 0.0F, 0.0F));
		PartDefinition arm2_claw3 = arm2_hand.addOrReplaceChild("arm2_claw3", CubeListBuilder.create()
			.texOffs(196, 33).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(-1.2F, 2.0F, 0.6F, 0.3142F, 0.0F, -0.2443F));
		PartDefinition arm2_claw3_tip = arm2_claw3.addOrReplaceChild("arm2_claw3_tip", CubeListBuilder.create()
			.texOffs(4, 42).addBox(-0.5F, 0.35F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, -0.4887F, 0.0F, 0.0F));
		PartDefinition leg1 = scathrax.addOrReplaceChild("leg1", CubeListBuilder.create()
			.texOffs(116, 0).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 12.0F, 3.0F), PartPose.offsetAndRotation(-2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition leg1_shin = leg1.addOrReplaceChild("leg1_shin", CubeListBuilder.create()
			.texOffs(208, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 10.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 12.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition leg1_foot = leg1_shin.addOrReplaceChild("leg1_foot", CubeListBuilder.create()
			.texOffs(252, 0).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 8.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition leg2 = scathrax.addOrReplaceChild("leg2", CubeListBuilder.create()
			.texOffs(128, 0).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 12.0F, 3.0F), PartPose.offsetAndRotation(2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition leg2_shin = leg2.addOrReplaceChild("leg2_shin", CubeListBuilder.create()
			.texOffs(216, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 10.0F, 2.0F), PartPose.offsetAndRotation(0.0F, 12.0F, 0.0F, 0.0F, 0.0F, 0.0F));
		PartDefinition leg2_foot = leg2_shin.addOrReplaceChild("leg2_foot", CubeListBuilder.create()
			.texOffs(0, 33).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 8.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, 0.0F, 0.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 256, 256);
	}

	@Override public ModelPart root() { return root; }

	@Override public void setupAnim(ScathraxEntity entity, float swing, float amount, float age, float yaw, float pitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		animate(entity.deathAnimation, BossDeathAnimation.DEATH, age);
		animate(entity.idleAnimation, ScathraxAnimation.IDLE, age);
		if (!entity.isCasting()) animateWalk(amount > 0.35F ? ScathraxAnimation.RUN : ScathraxAnimation.WALK, swing, amount, 2F, 2.5F);
		for (int i = 1; i < entity.castAnimations.length; i++) animate(entity.castAnimations[i], ScathraxAnimation.CAST[i], age);
		animate(entity.attackAnimation, ScathraxAnimation.ATTACK, age);
		head.yRot += Mth.clamp(yaw, -60, 60) * Mth.DEG_TO_RAD;
		head.xRot += Mth.clamp(pitch, -35, 35) * Mth.DEG_TO_RAD;
	}

	/** Moves the pose stack to the centre of a palm (where the blood jets leave). */
	public void translateToPalm(PoseStack pose, boolean right) {
		scathrax.translateAndRotate(pose); body.translateAndRotate(pose);
		for (ModelPart part : right ? new ModelPart[]{arm1, arm1_fore, arm1_hand} : new ModelPart[]{arm2, arm2_fore, arm2_hand}) part.translateAndRotate(pose);
		pose.translate(0, 1.5F / 16, 0);
	}
	/** Moves the pose stack to the crystal in the chest. */
	public void translateToChest(PoseStack pose) { scathrax.translateAndRotate(pose); body.translateAndRotate(pose); pose.translate(0, -11.5F / 16, -3.2F / 16); }
}
