package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.DryoskelEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/**
 * Dryoskel, a hooded dead forest (built for Blockbench in Recursos/Dryoskel.bbmodel, wrapped in a "bounce" pivot on the ground) and its
 * hand-made animations: a heavy, swaying, rooted walk; breathing with the vines swinging and the claws flexing; a
 * claw rake with wind-up and follow-through; one pose per skill; and five dodges (both sides, back, forward and a slow
 * jump). Model space: a negative xRot swings a hanging limb forward; arm1 hangs on the -x side (+zRot spreads it
 * outward), arm2 on the +x side (-zRot spreads it).
 */
public class DryoskelModel extends HierarchicalModel<DryoskelEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "dryoskel"), "main");
    final ModelPart root, bounce, body, head, arm1, forearm1, hand1, arm2, forearm2, hand2, leg1, leg2;
    private final ModelPart[] vines;

    public DryoskelModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        body = bounce.getChild("body"); head = body.getChild("head");
        arm1 = body.getChild("arm1"); forearm1 = arm1.getChild("forearm1"); hand1 = forearm1.getChild("hand1");
        arm2 = body.getChild("arm2"); forearm2 = arm2.getChild("forearm2"); hand2 = forearm2.getChild("hand2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");
        vines = new ModelPart[]{body.getChild("vine1"), body.getChild("vine2"), body.getChild("vine3"), body.getChild("vine4")};
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
		PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(48, 48).addBox(-9.0F, -4.0F, -5.0F, 18.0F, 8.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(194, 67).addBox(-5.0F, -13.0F, -3.5F, 10.0F, 9.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(104, 48).addBox(-10.0F, -19.0F, -6.0F, 20.0F, 7.0F, 11.0F, new CubeDeformation(0.0F))
				.texOffs(50, 26).addBox(-13.0F, -26.0F, -7.0F, 26.0F, 8.0F, 13.0F, new CubeDeformation(0.0F))
				.texOffs(240, 126).addBox(-3.0F, -21.0F, -7.6F, 6.0F, 6.0F, 0.6F, new CubeDeformation(0.0F))
				.texOffs(168, 135).addBox(-8.0F, -20.0F, -7.6F, 4.0F, 4.0F, 0.6F, new CubeDeformation(0.0F))
				.texOffs(166, 48).addBox(-11.0F, -27.5F, -8.0F, 22.0F, 3.0F, 15.0F, new CubeDeformation(0.0F))
				.texOffs(0, 26).addBox(-11.0F, -27.0F, 6.0F, 22.0F, 19.0F, 2.5F, new CubeDeformation(0.0F))
				.texOffs(176, 85).addBox(-6.0F, -13.0F, -5.0F, 12.0F, 4.0F, 10.0F, new CubeDeformation(0.3F))
				.texOffs(0, 101).addBox(-19.0F, -23.0F, -8.0F, 6.0F, 6.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(26, 101).addBox(13.0F, -23.0F, -8.0F, 6.0F, 6.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(0, 85).addBox(-21.0F, -28.0F, -6.0F, 9.0F, 6.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(38, 85).addBox(12.0F, -28.0F, -6.0F, 9.0F, 6.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(178, 135).addBox(-23.0F, -43.0F, -5.5F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(190, 135).addBox(20.0F, -43.0F, -5.5F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(128, 26).addBox(-2.0F, -24.0F, 5.0F, 4.0F, 18.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(226, 135).addBox(1.0F, -3.0F, -5.6F, 4.0F, 4.0F, 0.6F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -34.0F, 2.0F));
		body.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(220, 85).addBox(-2.0F, -4.0F, -2.5F, 4.0F, 9.0F, 3.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, -8.0F, -2.0F, 0.0F, 0.0F, 0.2094F));
		body.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(236, 85).addBox(-2.0F, -5.0F, -2.0F, 4.0F, 9.0F, 3.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, -6.0F, 3.0F, 0.0F, 0.0F, -0.2443F));
		body.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(76, 85).addBox(-1.0F, -14.0F, -1.0F, 2.0F, 14.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-17.0F, -27.0F, -4.0F, 0.2618F, 0.0F, -0.6109F));
		body.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(84, 85).addBox(-1.0F, -14.0F, -1.0F, 2.0F, 14.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(17.0F, -27.0F, -4.0F, 0.2618F, 0.0F, 0.6109F));
		body.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(102, 114).addBox(-1.5F, -9.0F, -1.0F, 1.5F, 9.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-19.0F, -27.0F, 1.0F, -0.1745F, 0.0F, -1.0472F));
		body.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(110, 114).addBox(0.0F, -9.0F, -1.0F, 1.5F, 9.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(19.0F, -27.0F, 1.0F, -0.1745F, 0.0F, 1.0472F));
		body.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(36, 126).addBox(-1.5F, -6.0F, -1.0F, 1.5F, 6.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-20.0F, -36.0F, -4.0F, 0.0F, 0.0F, -0.0873F));
		body.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(44, 126).addBox(0.0F, -6.0F, -1.0F, 1.5F, 6.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(20.0F, -36.0F, -4.0F, 0.0F, 0.0F, 0.0873F));
		body.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(92, 85).addBox(-1.0F, -14.0F, -1.0F, 2.0F, 14.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-14.0F, -26.0F, -1.0F, 0.0F, 0.0F, -0.4363F));
		body.addOrReplaceChild("cube_r10", CubeListBuilder.create().texOffs(100, 85).addBox(-1.0F, -14.0F, -1.0F, 2.0F, 14.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(14.0F, -26.0F, -1.0F, 0.0F, 0.0F, 0.4363F));
		body.addOrReplaceChild("cube_r11", CubeListBuilder.create().texOffs(178, 114).addBox(-1.5F, -8.0F, -1.0F, 1.5F, 7.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-16.0F, -35.0F, -1.0F, 0.0F, 0.0F, -0.8727F));
		body.addOrReplaceChild("cube_r12", CubeListBuilder.create().texOffs(186, 114).addBox(0.0F, -8.0F, -1.0F, 1.5F, 7.0F, 1.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(16.0F, -35.0F, -1.0F, 0.0F, 0.0F, 0.8727F));
		body.addOrReplaceChild("cube_r13", CubeListBuilder.create().texOffs(168, 101).addBox(-1.0F, -10.0F, -1.0F, 2.0F, 10.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-10.0F, -26.0F, 2.0F, -0.2618F, 0.0F, -0.1745F));
		body.addOrReplaceChild("cube_r14", CubeListBuilder.create().texOffs(176, 101).addBox(-1.0F, -10.0F, -1.0F, 2.0F, 10.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(10.0F, -26.0F, 2.0F, -0.2618F, 0.0F, 0.1745F));
		body.addOrReplaceChild("cube_r15", CubeListBuilder.create().texOffs(124, 142).addBox(-8.0F, -1.0F, -1.0F, 8.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-17.0F, -25.0F, -3.0F, 0.0F, 0.0F, 0.3491F));
		body.addOrReplaceChild("cube_r16", CubeListBuilder.create().texOffs(144, 142).addBox(0.0F, -1.0F, -1.0F, 8.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(17.0F, -25.0F, -3.0F, 0.0F, 0.0F, -0.3491F));
		body.addOrReplaceChild("cube_r17", CubeListBuilder.create().texOffs(202, 135).addBox(-2.0F, -1.0F, -1.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-24.0F, -27.0F, -3.0F, 0.0F, 0.0F, 0.3491F));
		body.addOrReplaceChild("cube_r18", CubeListBuilder.create().texOffs(214, 135).addBox(-1.0F, -1.0F, -1.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(24.0F, -27.0F, -3.0F, 0.0F, 0.0F, -0.3491F));
		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(184, 101).addBox(-3.5F, -2.0F, -3.0F, 7.0F, 5.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(142, 26).addBox(-4.5F, -12.0F, -5.0F, 9.0F, 11.0F, 9.0F, new CubeDeformation(0.0F))
				.texOffs(134, 135).addBox(-4.0F, -9.5F, -5.6F, 8.0F, 4.5F, 0.6F, new CubeDeformation(0.0F))
				.texOffs(164, 142).addBox(-4.6F, -5.5F, -6.0F, 1.6F, 2.0F, 1.5F, new CubeDeformation(0.0F))
				.texOffs(172, 142).addBox(3.0F, -5.5F, -6.0F, 1.6F, 2.0F, 1.5F, new CubeDeformation(0.0F))
				.texOffs(236, 135).addBox(-2.6F, -4.5F, -5.4F, 5.2F, 3.1F, 0.4F, new CubeDeformation(0.0F))
				.texOffs(180, 142).addBox(1.8F, -4.5F, -5.7F, 0.6F, 2.4F, 0.5F, new CubeDeformation(0.0F))
				.texOffs(30, 147).addBox(0.7F, -4.5F, -5.7F, 0.6F, 1.6F, 0.5F, new CubeDeformation(0.0F))
				.texOffs(184, 142).addBox(-0.3F, -4.5F, -5.7F, 0.6F, 2.8F, 0.5F, new CubeDeformation(0.0F))
				.texOffs(34, 147).addBox(-1.4F, -4.5F, -5.7F, 0.6F, 1.4F, 0.5F, new CubeDeformation(0.0F))
				.texOffs(188, 142).addBox(-2.4F, -4.5F, -5.7F, 0.6F, 2.2F, 0.5F, new CubeDeformation(0.0F))
				.texOffs(130, 67).addBox(-7.0F, -15.0F, -8.0F, 14.0F, 3.0F, 14.0F, new CubeDeformation(0.0F))
				.texOffs(52, 101).addBox(-4.5F, -17.0F, -6.5F, 9.0F, 2.0F, 10.5F, new CubeDeformation(0.0F))
				.texOffs(52, 126).addBox(-2.0F, -18.5F, -5.0F, 4.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(184, 0).addBox(-7.0F, -12.0F, -8.0F, 2.0F, 9.0F, 14.0F, new CubeDeformation(0.0F))
				.texOffs(216, 0).addBox(5.0F, -12.0F, -8.0F, 2.0F, 9.0F, 14.0F, new CubeDeformation(0.0F))
				.texOffs(194, 26).addBox(-6.6F, -3.0F, -7.0F, 2.0F, 6.0F, 12.5F, new CubeDeformation(0.0F))
				.texOffs(224, 26).addBox(4.6F, -3.0F, -7.0F, 2.0F, 6.0F, 12.5F, new CubeDeformation(0.0F))
				.texOffs(0, 67).addBox(-5.0F, -12.0F, 4.0F, 10.0F, 15.0F, 2.5F, new CubeDeformation(0.0F))
				.texOffs(12, 142).addBox(-6.5F, -12.6F, -9.2F, 13.0F, 2.0F, 2.2F, new CubeDeformation(0.0F))
				.texOffs(196, 142).addBox(-6.3F, -10.8F, -9.6F, 2.3F, 1.2F, 1.2F, new CubeDeformation(0.0F))
				.texOffs(206, 142).addBox(4.0F, -10.8F, -9.6F, 2.3F, 1.2F, 1.2F, new CubeDeformation(0.0F))
				.texOffs(152, 135).addBox(-7.6F, -2.0F, -8.4F, 1.0F, 3.0F, 2.4F, new CubeDeformation(0.0F))
				.texOffs(160, 135).addBox(6.6F, -2.0F, -8.4F, 1.0F, 3.0F, 2.4F, new CubeDeformation(0.0F))
				.texOffs(46, 147).addBox(-1.5F, -10.8F, -9.8F, 2.5F, 1.0F, 1.2F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -27.0F, -2.0F));
		head.addOrReplaceChild("cube_r19", CubeListBuilder.create().texOffs(56, 147).addBox(-1.2F, -0.5F, -0.2F, 2.4F, 1.0F, 0.4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.4F, -7.7F, -5.7F, 0.0F, 0.0F, -0.3142F));
		head.addOrReplaceChild("cube_r20", CubeListBuilder.create().texOffs(64, 147).addBox(-1.2F, -0.5F, -0.2F, 2.4F, 1.0F, 0.4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.4F, -7.7F, -5.7F, 0.0F, 0.0F, 0.3142F));
		head.addOrReplaceChild("cube_r21", CubeListBuilder.create().texOffs(194, 114).addBox(-3.2F, 0.0F, -5.2F, 6.4F, 2.5F, 5.2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -0.5F, -1.0F, -0.2443F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r22", CubeListBuilder.create().texOffs(38, 147).addBox(1.4F, -1.4F, -5.5F, 0.6F, 1.6F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -0.5F, -1.0F, -0.2443F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r23", CubeListBuilder.create().texOffs(192, 142).addBox(0.0F, -2.0F, -5.5F, 0.6F, 2.2F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -0.5F, -1.0F, -0.2443F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r24", CubeListBuilder.create().texOffs(42, 147).addBox(-1.8F, -1.6F, -5.5F, 0.6F, 1.8F, 0.5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -0.5F, -1.0F, -0.2443F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r25", CubeListBuilder.create().texOffs(0, 142).addBox(-1.5F, -0.5F, -3.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -13.0F, -8.5F, -0.384F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r26", CubeListBuilder.create().texOffs(220, 114).addBox(-2.5F, -2.0F, 0.0F, 5.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -14.0F, 5.0F, 0.4887F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r27", CubeListBuilder.create().texOffs(0, 135).addBox(-1.5F, -1.0F, 0.0F, 3.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -13.0F, 10.0F, 0.9599F, 0.0F, 0.0F));
		PartDefinition arm1 = body.addOrReplaceChild("arm1", CubeListBuilder.create()
				.texOffs(68, 0).addBox(-4.0F, 0.0F, -4.0F, 6.0F, 18.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(118, 114).addBox(-4.5F, 6.0F, -4.5F, 7.0F, 3.0F, 8.0F, new CubeDeformation(0.2F)), PartPose.offsetAndRotation(-17.0F, -24.0F, -1.0F, 0.0F, 0.0F, 0.1745F));
		arm1.addOrReplaceChild("cube_r28", CubeListBuilder.create().texOffs(216, 142).addBox(-5.0F, -1.0F, -1.0F, 5.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, 11.0F, -1.0F, 0.0F, 0.0F, 0.5236F));
		PartDefinition forearm1 = arm1.addOrReplaceChild("forearm1", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.0F, 0.0F, -5.0F, 8.0F, 17.0F, 9.0F, new CubeDeformation(0.0F))
				.texOffs(92, 101).addBox(-4.5F, 4.0F, -5.5F, 9.0F, 3.0F, 10.0F, new CubeDeformation(0.2F))
				.texOffs(212, 101).addBox(-4.5F, 12.0F, -5.5F, 9.0F, 2.0F, 10.0F, new CubeDeformation(0.2F))
				.texOffs(72, 126).addBox(-4.4F, 7.0F, -3.0F, 0.6F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-1.0F, 17.0F, 0.0F));
		forearm1.addOrReplaceChild("cube_r29", CubeListBuilder.create().texOffs(230, 142).addBox(-6.0F, -1.0F, -1.0F, 6.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, 4.0F, -1.0F, 0.0F, 0.0F, 0.6109F));
		PartDefinition hand1 = forearm1.addOrReplaceChild("hand1", CubeListBuilder.create()
				.texOffs(108, 85).addBox(-4.0F, 0.0F, -5.0F, 8.0F, 6.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 17.0F, 0.0F));
		hand1.addOrReplaceChild("cube_r30", CubeListBuilder.create().texOffs(82, 126).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, -4.0F, -0.1623F, 0.0F, -0.1396F));
		hand1.addOrReplaceChild("cube_r31", CubeListBuilder.create().texOffs(14, 135).addBox(-0.8F, 0.0F, -0.8F, 1.6F, 5.0F, 1.6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.7554F, 10.8749F, -4.8888F, -0.5149F, 0.0F, -0.3491F));
		hand1.addOrReplaceChild("cube_r32", CubeListBuilder.create().texOffs(44, 142).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0949F, 14.5553F, -7.1047F, -1.0123F, 0.0F, -0.5236F));
		hand1.addOrReplaceChild("cube_r33", CubeListBuilder.create().texOffs(90, 126).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, -1.9F, -0.1937F, 0.0F, -0.1396F));
		hand1.addOrReplaceChild("cube_r34", CubeListBuilder.create().texOffs(22, 135).addBox(-0.8F, 0.0F, -0.8F, 1.6F, 5.0F, 1.6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.7511F, 10.8446F, -2.9589F, -0.5672F, 0.0F, -0.3491F));
		hand1.addOrReplaceChild("cube_r35", CubeListBuilder.create().texOffs(48, 142).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0492F, 14.411F, -5.3767F, -1.0123F, 0.0F, -0.5236F));
		hand1.addOrReplaceChild("cube_r36", CubeListBuilder.create().texOffs(98, 126).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, 0.2F, -0.2251F, 0.0F, -0.1396F));
		hand1.addOrReplaceChild("cube_r37", CubeListBuilder.create().texOffs(30, 135).addBox(-0.8F, 0.0F, -0.8F, 1.6F, 5.0F, 1.6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.7461F, 10.809F, -1.0279F, -0.6196F, 0.0F, -0.3491F));
		hand1.addOrReplaceChild("cube_r38", CubeListBuilder.create().texOffs(52, 142).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.9991F, 14.2516F, -3.641F, -1.0123F, 0.0F, -0.5236F));
		hand1.addOrReplaceChild("cube_r39", CubeListBuilder.create().texOffs(106, 126).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, 2.3F, -0.2566F, 0.0F, -0.1396F));
		hand1.addOrReplaceChild("cube_r40", CubeListBuilder.create().texOffs(38, 135).addBox(-0.8F, 0.0F, -0.8F, 1.6F, 5.0F, 1.6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.7404F, 10.7682F, 0.9043F, -0.672F, 0.0F, -0.3491F));
		hand1.addOrReplaceChild("cube_r41", CubeListBuilder.create().texOffs(56, 142).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.9449F, 14.0775F, -1.897F, -1.0123F, 0.0F, -0.5236F));
		hand1.addOrReplaceChild("cube_r42", CubeListBuilder.create().texOffs(46, 135).addBox(-0.9F, 0.0F, -0.9F, 1.8F, 4.5F, 1.8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, 4.0F, -4.2F, -0.6981F, 0.0F, -0.6632F));
		hand1.addOrReplaceChild("cube_r43", CubeListBuilder.create().texOffs(60, 142).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.8865F, 6.4146F, -6.7712F, -1.1345F, 0.0F, -0.8727F));
		PartDefinition arm2 = body.addOrReplaceChild("arm2", CubeListBuilder.create()
				.texOffs(94, 0).addBox(-2.0F, 0.0F, -4.0F, 6.0F, 18.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(148, 114).addBox(-2.5F, 6.0F, -4.5F, 7.0F, 3.0F, 8.0F, new CubeDeformation(0.2F)), PartPose.offsetAndRotation(17.0F, -24.0F, -1.0F, 0.0F, 0.0F, -0.1745F));
		arm2.addOrReplaceChild("cube_r44", CubeListBuilder.create().texOffs(0, 147).addBox(0.0F, -1.0F, -1.0F, 5.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, 11.0F, -1.0F, 0.0F, 0.0F, -0.5236F));
		PartDefinition forearm2 = arm2.addOrReplaceChild("forearm2", CubeListBuilder.create()
				.texOffs(34, 0).addBox(-4.0F, 0.0F, -5.0F, 8.0F, 17.0F, 9.0F, new CubeDeformation(0.0F))
				.texOffs(130, 101).addBox(-4.5F, 4.0F, -5.5F, 9.0F, 3.0F, 10.0F, new CubeDeformation(0.2F))
				.texOffs(0, 114).addBox(-4.5F, 12.0F, -5.5F, 9.0F, 2.0F, 10.0F, new CubeDeformation(0.2F))
				.texOffs(114, 126).addBox(3.8F, 7.0F, -3.0F, 0.6F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(1.0F, 17.0F, 0.0F));
		forearm2.addOrReplaceChild("cube_r45", CubeListBuilder.create().texOffs(14, 147).addBox(0.0F, -1.0F, -1.0F, 6.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, 4.0F, -1.0F, 0.0F, 0.0F, -0.6109F));
		PartDefinition hand2 = forearm2.addOrReplaceChild("hand2", CubeListBuilder.create()
				.texOffs(142, 85).addBox(-4.0F, 0.0F, -5.0F, 8.0F, 6.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 17.0F, 0.0F));
		hand2.addOrReplaceChild("cube_r46", CubeListBuilder.create().texOffs(124, 126).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, -4.0F, -0.1623F, 0.0F, 0.1396F));
		hand2.addOrReplaceChild("cube_r47", CubeListBuilder.create().texOffs(54, 135).addBox(-0.8F, 0.0F, -0.8F, 1.6F, 5.0F, 1.6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7554F, 10.8749F, -4.8888F, -0.5149F, 0.0F, 0.3491F));
		hand2.addOrReplaceChild("cube_r48", CubeListBuilder.create().texOffs(64, 142).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0949F, 14.5553F, -7.1047F, -1.0123F, 0.0F, 0.5236F));
		hand2.addOrReplaceChild("cube_r49", CubeListBuilder.create().texOffs(132, 126).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, -1.9F, -0.1937F, 0.0F, 0.1396F));
		hand2.addOrReplaceChild("cube_r50", CubeListBuilder.create().texOffs(62, 135).addBox(-0.8F, 0.0F, -0.8F, 1.6F, 5.0F, 1.6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7511F, 10.8446F, -2.9589F, -0.5672F, 0.0F, 0.3491F));
		hand2.addOrReplaceChild("cube_r51", CubeListBuilder.create().texOffs(68, 142).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0492F, 14.411F, -5.3767F, -1.0123F, 0.0F, 0.5236F));
		hand2.addOrReplaceChild("cube_r52", CubeListBuilder.create().texOffs(140, 126).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, 0.2F, -0.2251F, 0.0F, 0.1396F));
		hand2.addOrReplaceChild("cube_r53", CubeListBuilder.create().texOffs(70, 135).addBox(-0.8F, 0.0F, -0.8F, 1.6F, 5.0F, 1.6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7461F, 10.809F, -1.0279F, -0.6196F, 0.0F, 0.3491F));
		hand2.addOrReplaceChild("cube_r54", CubeListBuilder.create().texOffs(72, 142).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.9991F, 14.2516F, -3.641F, -1.0123F, 0.0F, 0.5236F));
		hand2.addOrReplaceChild("cube_r55", CubeListBuilder.create().texOffs(148, 126).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, 2.3F, -0.2566F, 0.0F, 0.1396F));
		hand2.addOrReplaceChild("cube_r56", CubeListBuilder.create().texOffs(78, 135).addBox(-0.8F, 0.0F, -0.8F, 1.6F, 5.0F, 1.6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7404F, 10.7682F, 0.9043F, -0.672F, 0.0F, 0.3491F));
		hand2.addOrReplaceChild("cube_r57", CubeListBuilder.create().texOffs(76, 142).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.9449F, 14.0775F, -1.897F, -1.0123F, 0.0F, 0.5236F));
		hand2.addOrReplaceChild("cube_r58", CubeListBuilder.create().texOffs(86, 135).addBox(-0.9F, 0.0F, -0.9F, 1.8F, 4.5F, 1.8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, 4.0F, -4.2F, -0.6981F, 0.0F, 0.6632F));
		hand2.addOrReplaceChild("cube_r59", CubeListBuilder.create().texOffs(80, 142).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 3.5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.8865F, 6.4146F, -6.7712F, -1.1345F, 0.0F, 0.8727F));
		PartDefinition vine1 = body.addOrReplaceChild("vine1", CubeListBuilder.create()
				.texOffs(122, 67).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 16.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(100, 142).addBox(-1.5F, 14.0F, -1.5F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-8.0F, -12.0F, -8.0F));
		PartDefinition vine2 = body.addOrReplaceChild("vine2", CubeListBuilder.create()
				.texOffs(178, 26).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 18.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(7.0F, -10.0F, -8.0F));
		PartDefinition vine3 = body.addOrReplaceChild("vine3", CubeListBuilder.create()
				.texOffs(186, 26).addBox(-1.0F, 0.0F, 0.0F, 2.0F, 18.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.0F, -18.0F, 7.0F));
		PartDefinition vine4 = body.addOrReplaceChild("vine4", CubeListBuilder.create()
				.texOffs(186, 67).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 15.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(112, 142).addBox(-1.5F, 13.0F, -1.5F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(10.0F, -21.0F, -7.0F));
		PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
				.texOffs(120, 0).addBox(-4.0F, 0.0F, -4.0F, 8.0F, 16.0F, 8.0F, new CubeDeformation(0.0F))
				.texOffs(156, 126).addBox(-4.4F, 8.0F, -3.0F, 0.6F, 4.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(0, 48).addBox(-3.0F, 15.0F, -3.0F, 6.0F, 13.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(38, 114).addBox(-3.5F, 16.0F, -4.5F, 7.0F, 3.0F, 9.0F, new CubeDeformation(0.1F))
				.texOffs(26, 67).addBox(-6.0F, 28.0F, -6.0F, 12.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
				.texOffs(84, 142).addBox(-8.0F, 31.0F, 2.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-6.0F, -34.0F, 2.0F));
		leg1.addOrReplaceChild("cube_r60", CubeListBuilder.create().texOffs(166, 126).addBox(-1.5F, -2.0F, -5.0F, 3.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, 33.0F, -6.0F, 0.0F, 0.3491F, 0.0F));
		leg1.addOrReplaceChild("cube_r61", CubeListBuilder.create().texOffs(0, 126).addBox(-1.5F, -2.0F, -6.0F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.5F, 33.0F, -6.0F, 0.0F, -0.2618F, 0.0F));
		leg1.addOrReplaceChild("cube_r62", CubeListBuilder.create().texOffs(94, 135).addBox(-6.0F, -1.0F, -2.0F, 6.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, 32.0F, -2.0F, 0.0F, 0.0F, -0.2618F));
		leg1.addOrReplaceChild("cube_r63", CubeListBuilder.create().texOffs(182, 126).addBox(-1.5F, -2.0F, 0.0F, 3.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, 33.0F, 6.0F, 0.0F, -0.1745F, 0.0F));
		PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
				.texOffs(152, 0).addBox(-4.0F, 0.0F, -4.0F, 8.0F, 16.0F, 8.0F, new CubeDeformation(0.0F))
				.texOffs(198, 126).addBox(3.8F, 8.0F, -3.0F, 0.6F, 4.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(24, 48).addBox(-3.0F, 15.0F, -3.0F, 6.0F, 13.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(70, 114).addBox(-3.5F, 16.0F, -4.5F, 7.0F, 3.0F, 9.0F, new CubeDeformation(0.1F))
				.texOffs(74, 67).addBox(-6.0F, 28.0F, -6.0F, 12.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
				.texOffs(92, 142).addBox(6.0F, 31.0F, 2.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(6.0F, -34.0F, 2.0F));
		leg2.addOrReplaceChild("cube_r64", CubeListBuilder.create().texOffs(208, 126).addBox(-1.5F, -2.0F, -5.0F, 3.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, 33.0F, -6.0F, 0.0F, -0.3491F, 0.0F));
		leg2.addOrReplaceChild("cube_r65", CubeListBuilder.create().texOffs(18, 126).addBox(-1.5F, -2.0F, -6.0F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.5F, 33.0F, -6.0F, 0.0F, 0.2618F, 0.0F));
		leg2.addOrReplaceChild("cube_r66", CubeListBuilder.create().texOffs(114, 135).addBox(0.0F, -1.0F, -2.0F, 6.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, 32.0F, -2.0F, 0.0F, 0.0F, 0.2618F));
		leg2.addOrReplaceChild("cube_r67", CubeListBuilder.create().texOffs(224, 126).addBox(-1.5F, -2.0F, 0.0F, 3.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, 33.0F, 6.0F, 0.0F, 0.1745F, 0.0F));
        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override public ModelPart root() { return root; }

    private static float seg(float t, float from, float to) { return Mth.clamp((t - from) / (to - from), 0, 1); }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }
    private static float out(float x) { return 1 - (1 - x) * (1 - x); }
    private static float seconds(AnimationState state, float age) { state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F; }
    /** Both arms by side: +1 spreads arm1 outward, so arm2 takes the opposite sign. */
    private void arms(float xRot, float spread) { arm1.xRot += xRot; arm2.xRot += xRot; arm1.zRot += spread; arm2.zRot -= spread; }

    @Override public void setupAnim(DryoskelEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float still = 1 - amount;
        // Lumbering walk: one fixed stride rate, the trunk rolling over each planted root-foot.
        float gait = swing * 0.5F;
        leg1.xRot = Mth.cos(gait) * 0.6F * amount; leg2.xRot = -Mth.cos(gait) * 0.6F * amount;
        arm1.xRot = -Mth.cos(gait) * 0.35F * amount; arm2.xRot = Mth.cos(gait) * 0.35F * amount;
        forearm1.xRot = -0.15F * amount - Math.max(0, Mth.sin(gait)) * 0.3F * amount;
        forearm2.xRot = -0.15F * amount - Math.max(0, -Mth.sin(gait)) * 0.3F * amount;
        body.zRot = Mth.sin(gait) * 0.07F * amount; body.yRot = Mth.sin(gait) * 0.05F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.3F * amount;
        body.xRot = 0.08F * amount;
        // Breathing, a slow creak of the head and the claws flexing; the vines sway with every movement.
        float breathe = Mth.sin(age * 0.07F);
        body.yScale = 1 + breathe * 0.02F * still; body.xScale = 1 - breathe * 0.012F * still;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.7F + Mth.sin(age * 0.03F) * 0.1F * still;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.5F + Mth.sin(age * 0.05F) * 0.05F;
        head.zRot = Mth.sin(age * 0.021F) * 0.06F * still;
        hand1.xRot = Mth.sin(age * 0.09F) * 0.12F; hand2.xRot = Mth.sin(age * 0.09F + 1.7F) * 0.12F;
        for (int i = 0; i < vines.length; i++) {
            vines[i].xRot = Mth.sin(age * 0.08F + i * 1.3F) * 0.1F - body.xRot - Mth.sin(gait) * 0.15F * amount;
            vines[i].zRot = Mth.sin(age * 0.06F + i) * 0.08F - body.zRot;
        }

        attack(entity, age);
        skill(entity, age);
        dodge(entity, age);
    }

    /** Claw rake: arm1 drawn back high with the trunk twisting, raked down and across at 0.4 s, then a heavy follow-through. */
    private void attack(DryoskelEntity entity, float age) {
        if (!entity.attackAnimation.isStarted()) return;
        float t = seconds(entity.attackAnimation, age);
        if (t >= 1.1F) return;
        float windup = smooth(seg(t, 0, 0.32F)), strike = out(seg(t, 0.32F, 0.45F)), recover = smooth(seg(t, 0.5F, 1.1F));
        float lift = t < 0.32F ? windup : 1 - strike;
        arm1.xRot += (-2.3F * lift + -0.5F * strike) * (1 - recover);
        arm1.zRot += (0.35F * lift - 0.3F * strike) * (1 - recover);
        forearm1.xRot += -0.6F * lift * (1 - recover);
        body.yRot += (0.3F * lift - 0.35F * strike) * (1 - recover);
        body.xRot += (-0.08F * lift + 0.22F * strike) * (1 - recover);
        arm2.xRot += (-0.6F * strike) * (1 - recover);
        head.xRot += 0.2F * strike * (1 - recover);
    }

    private void skill(DryoskelEntity entity, float age) {
        int cast = entity.cast();
        if (cast == 0 || !entity.castAnimation.isStarted()) return;
        float t = seconds(entity.castAnimation, age);
        switch (cast) {
            case DryoskelEntity.ABSORB -> {
                // Massive Absorption: arms flung wide and up, head thrown back, rising and trembling as the jungle pours in.
                float open = smooth(seg(t, 0, 0.6F)), close = smooth(seg(t, 2.6F, 3.0F)), w = open * (1 - close);
                arms(-1.1F * w, 1.0F * w);
                forearm1.xRot -= 0.4F * w; forearm2.xRot -= 0.4F * w;
                head.xRot -= 0.5F * w; body.xRot -= 0.15F * w;
                bounce.y -= 2 * w + Mth.sin(age * 2.1F) * 0.25F * w;
                for (ModelPart vine : vines) vine.xRot -= 0.7F * w;
            }
            case DryoskelEntity.VINES -> {
                // Wild Vine: plunges both claws into the ground, then tears them upward as the vines burst out (0.6 s).
                float reach = smooth(seg(t, 0, 0.5F)), tear = out(seg(t, 0.55F, 0.75F)), rest = smooth(seg(t, 0.9F, 1.3F));
                float down = reach * (1 - tear);
                body.xRot += (0.45F * down - 0.1F * tear) * (1 - rest);
                arms((-0.9F * down - 2.3F * tear) * (1 - rest), 0.25F * tear * (1 - rest));
                bounce.y += 3 * down * (1 - rest);
                head.xRot += (0.3F * down - 0.4F * tear) * (1 - rest);
            }
            case DryoskelEntity.SUMMON -> {
                // Fight For Me: a roar with the claws raised high, then both slammed into the earth at 1.25 s.
                float raise = smooth(seg(t, 0, 0.8F)), slam = out(seg(t, 1.1F, 1.3F)), rest = smooth(seg(t, 1.7F, 2.2F));
                arms(Mth.lerp(slam, -2.8F * raise, -0.7F) * (1 - rest), Mth.lerp(slam, 0.3F * raise, 0.15F) * (1 - rest));
                head.xRot += Mth.lerp(slam, -0.6F * raise, 0.35F) * (1 - rest);
                body.xRot += Mth.lerp(slam, -0.12F * raise, 0.45F) * (1 - rest);
                bounce.y += Mth.lerp(slam, -1.5F * raise, 4) * (1 - rest);
                if (t > 0.8F && t < 1.1F) head.zRot += Mth.sin(age * 3) * 0.08F;   // roaring
            }
            case DryoskelEntity.JET -> {
                // Poison Jet: palms drawn to the chest while the venom gathers (0.75 s), then thrust forward and held.
                float gather = smooth(seg(t, 0, 0.6F)), thrust = out(seg(t, 0.65F, 0.8F)), rest = smooth(seg(t, 3.3F, 3.6F));
                float g = gather * (1 - thrust);
                arms((-1.0F * g - 1.5F * thrust) * (1 - rest), (-0.45F * g - 0.12F * thrust) * (1 - rest));
                forearm1.xRot += -1.1F * g * (1 - rest); forearm2.xRot += -1.1F * g * (1 - rest);
                hand1.xRot += -0.5F * thrust * (1 - rest); hand2.xRot += -0.5F * thrust * (1 - rest);
                if (thrust > 0 && rest < 1) { body.xRot -= 0.05F; bounce.z += Mth.sin(age * 2.6F) * 0.3F; }   // recoil
            }
            case DryoskelEntity.SWING -> {
                // Vine swing: one claw high on the vine, the other reaching ahead, legs tucked as it flies.
                float w = smooth(seg(t, 0, 0.25F)) * (1 - smooth(seg(t, 1.3F, 1.6F)));
                arm1.xRot -= 2.9F * w; arm1.zRot -= 0.2F * w;
                arm2.xRot -= 1.3F * w;
                leg1.xRot -= 0.9F * w; leg2.xRot += 0.4F * w;
                body.xRot -= 0.2F * w;
                for (ModelPart vine : vines) vine.xRot += 0.6F * w;
            }
            default -> { }
        }
    }

    /** Supernatural Sense: five dodges, each with its own body language; the jump plays in slow motion. */
    private void dodge(DryoskelEntity entity, float age) {
        int kind = entity.dodgeKind();
        if (kind == 0 || !entity.dodgeAnimation.isStarted()) return;
        float t = seconds(entity.dodgeAnimation, age);
        float length = kind == DryoskelEntity.DODGE_JUMP ? 1.5F : 0.6F;
        if (t >= length) return;
        float in = out(seg(t, 0, length * 0.25F)), back = smooth(seg(t, length * 0.55F, length)), w = in * (1 - back);
        switch (kind) {
            case DryoskelEntity.DODGE_LEFT, DryoskelEntity.DODGE_RIGHT -> {
                float side = kind == DryoskelEntity.DODGE_LEFT ? 1 : -1;
                body.zRot += 0.4F * side * w; head.zRot -= 0.25F * side * w;
                leg1.zRot += 0.3F * w; leg2.zRot -= 0.3F * w;
                arms(-0.3F * w, 0.6F * w);
                bounce.y += 2 * w;
            }
            case DryoskelEntity.DODGE_BACK -> {
                body.xRot -= 0.35F * w; head.xRot += 0.2F * w;
                arms(-1.1F * w, -0.3F * w);                       // claws up to guard
                leg1.xRot -= 0.5F * w; leg2.xRot += 0.3F * w;
            }
            case DryoskelEntity.DODGE_FORWARD -> {
                body.xRot += 0.5F * w; head.xRot -= 0.3F * w;
                arms(0.8F * w, 0.2F * w);                        // claws swept back, a low dash
                leg1.xRot += 0.5F * w; leg2.xRot -= 0.6F * w;
                bounce.y += 3 * w;
            }
            case DryoskelEntity.DODGE_JUMP -> {
                // Knees tucked, claws spread like a falling leaf, a slow full-body roll.
                leg1.xRot -= 1.1F * w; leg2.xRot -= 0.6F * w;
                arms(-1.6F * w, 1.2F * w);
                body.xRot -= 0.25F * w;
                bounce.zRot += Mth.sin(Mth.clamp(t / length, 0, 1) * Mth.PI) * 0.35F;
                for (ModelPart vine : vines) vine.xRot -= 0.8F * w;
            }
            default -> { }
        }
    }

    /** The middle of a palm (where the poison jet leaves), following every animated joint. */
    public void translateToPalm(PoseStack pose, boolean right) {
        bounce.translateAndRotate(pose); body.translateAndRotate(pose);
        (right ? arm1 : arm2).translateAndRotate(pose); (right ? forearm1 : forearm2).translateAndRotate(pose); (right ? hand1 : hand2).translateAndRotate(pose);
        pose.translate(0, 5 / 16F, -2 / 16F);
    }
}
