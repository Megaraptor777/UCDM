package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.VankyuEntity;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;
import org.joml.Vector3f;

/**
 * Converted from Recursos/Vankyu.bbmodel (Blockbench box-UV, 256x256). Blockbench's x and y axes are mirrored into
 * Minecraft model space (y measured down from 24 px), so rotations become (-x, -y, z); rotated cubes become pivoted
 * "cube_rN" children and nested bones keep their hierarchy.
 */
public class VankyuModel extends HierarchicalModel<VankyuEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "vankyu"), "main");
	/** Palm centres relative to the arm pivots, in model pixels (computed from the palm cubes and their rotation). */
	private static final float[] SWORD_HAND = {-19.331F, 49.3562F, -14.0411F}, GRAB_HAND = {19.331F, 49.3562F, -14.0411F};
	private static final Vector3f CACHE = new Vector3f();
	private final ModelPart root;
	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart arm1;
	private final ModelPart arm2;
	private final ModelPart leg1;
	private final ModelPart leg2;

	public VankyuModel(ModelPart root) {
		this.root = root;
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

		PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(192, 0).addBox(-3.5F, -13.3F, -2.95F, 7.0F, 3.0F, 8.0F, new CubeDeformation(0.0F))
			.texOffs(0, 210).addBox(-3.1F, -4.3F, -1.95F, 6.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -61.0F, 0.0F));
		head.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(170, 103).addBox(-6.0F, -5.0F, -3.0F, 9.0F, 5.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, -7.2F, -1.3F, -0.1848F, 0.1166F, 0.5564F));
		PartDefinition bone6 = head.addOrReplaceChild("bone6", CubeListBuilder.create(), PartPose.offset(-2.2F, -5.0F, -4.2F));
		bone6.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(150, 47).addBox(-2.0F, -1.0F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.2F, -0.1848F, 0.1166F, 0.5564F));
		bone6.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(158, 47).addBox(-2.0F, -1.0F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, -1.0F, 0.4F, -0.1848F, 0.1166F, 0.5564F));
		bone6.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(178, 170).addBox(-2.0F, -1.0F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.6F, 1.1F, 0.0F, -0.1848F, 0.1166F, 0.5564F));
		bone6.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(158, 218).addBox(-3.0F, -1.0F, 0.0F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.2F, -5.5F, 0.2F, -0.1848F, 0.1166F, 0.5564F));
		bone6.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(0, 218).addBox(-3.0F, -1.0F, 0.0F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7F, -4.5F, 0.0F, -0.1848F, 0.1166F, 0.5564F));
		bone6.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(206, 217).addBox(-3.0F, -1.0F, 0.0F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -2.9F, -0.3F, -0.1848F, 0.1166F, 0.5564F));
		PartDefinition bone7 = head.addOrReplaceChild("bone7", CubeListBuilder.create(), PartPose.offset(2.2F, -5.0F, -4.2F));
		bone7.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(166, 47).addBox(0.0F, -1.0F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.2F, -0.1848F, -0.1166F, -0.5564F));
		bone7.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(174, 47).addBox(0.0F, -1.0F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -1.0F, 0.4F, -0.1848F, -0.1166F, -0.5564F));
		bone7.addOrReplaceChild("cube_r10", CubeListBuilder.create().texOffs(0, 183).addBox(0.0F, -1.0F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.6F, 1.1F, 0.0F, -0.1848F, -0.1166F, -0.5564F));
		bone7.addOrReplaceChild("cube_r11", CubeListBuilder.create().texOffs(176, 218).addBox(-1.0F, -1.0F, 0.0F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.2F, -5.5F, 0.2F, -0.1848F, -0.1166F, -0.5564F));
		bone7.addOrReplaceChild("cube_r12", CubeListBuilder.create().texOffs(116, 218).addBox(-1.0F, -1.0F, 0.0F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.7F, -4.5F, 0.0F, -0.1848F, -0.1166F, -0.5564F));
		bone7.addOrReplaceChild("cube_r13", CubeListBuilder.create().texOffs(216, 65).addBox(-1.0F, -1.0F, 0.0F, 4.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.6F, -3.0F, -0.3F, -0.1848F, -0.1166F, -0.5564F));
		PartDefinition bone4 = head.addOrReplaceChild("bone4", CubeListBuilder.create(), PartPose.offset(14.0F, -15.3F, -2.525F));
		bone4.addOrReplaceChild("cube_r14", CubeListBuilder.create().texOffs(204, 104).addBox(-5.0F, -6.0F, -1.0F, 7.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.829F, 0.0F, -0.2618F));
		bone4.addOrReplaceChild("cube_r15", CubeListBuilder.create().texOffs(210, 122).addBox(-5.0F, -6.0F, 0.0F, 7.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(6.7F, -1.9F, 2.1F, 0.0F, 0.0F, -0.829F));
		bone4.addOrReplaceChild("cube_r16", CubeListBuilder.create().texOffs(178, 85).addBox(-5.0F, -6.0F, 1.0F, 6.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(10.7F, -8.9F, 1.6F, 0.0F, 0.0F, -1.2217F));
		bone4.addOrReplaceChild("cube_r17", CubeListBuilder.create().texOffs(100, 73).addBox(-5.0F, -5.0F, 2.0F, 6.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.4F, -8.9F, 1.0F, 0.0F, 0.0F, -1.4399F));
		bone4.addOrReplaceChild("cube_r18", CubeListBuilder.create().texOffs(62, 158).addBox(-5.0F, -6.0F, 1.0F, 6.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.3F, -2.9F, 1.6F, 0.0F, 0.0F, -1.2217F));
		bone4.addOrReplaceChild("cube_r19", CubeListBuilder.create().texOffs(162, 210).addBox(-5.0F, -6.0F, -1.0F, 7.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.2F, 3.6F, 2.575F, 0.0F, 0.0F, -0.7854F));
		PartDefinition bone5 = head.addOrReplaceChild("bone5", CubeListBuilder.create(), PartPose.offset(-14.0F, -15.3F, -2.525F));
		bone5.addOrReplaceChild("cube_r20", CubeListBuilder.create().texOffs(140, 205).addBox(-2.0F, -6.0F, -1.0F, 7.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.829F, 0.0F, 0.2618F));
		bone5.addOrReplaceChild("cube_r21", CubeListBuilder.create().texOffs(216, 59).addBox(-2.0F, -6.0F, 0.0F, 7.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-6.7F, -1.9F, 2.1F, 0.0F, 0.0F, 0.829F));
		bone5.addOrReplaceChild("cube_r22", CubeListBuilder.create().texOffs(212, 80).addBox(-1.0F, -6.0F, 1.0F, 6.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-10.7F, -8.9F, 1.6F, 0.0F, 0.0F, 1.2217F));
		bone5.addOrReplaceChild("cube_r23", CubeListBuilder.create().texOffs(114, 73).addBox(-1.0F, -5.0F, 2.0F, 6.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.4F, -8.9F, 1.0F, 0.0F, 0.0F, 1.4399F));
		bone5.addOrReplaceChild("cube_r24", CubeListBuilder.create().texOffs(212, 165).addBox(-1.0F, -6.0F, 1.0F, 6.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.3F, -2.9F, 1.6F, 0.0F, 0.0F, 1.2217F));
		bone5.addOrReplaceChild("cube_r25", CubeListBuilder.create().texOffs(184, 210).addBox(-2.0F, -6.0F, -1.0F, 7.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.2F, 3.6F, 2.575F, 0.0F, 0.0F, 0.7854F));
		PartDefinition bone = head.addOrReplaceChild("bone", CubeListBuilder.create(), PartPose.offset(-1.0F, -11.8F, -1.55F));
		bone.addOrReplaceChild("cube_r26", CubeListBuilder.create().texOffs(134, 183).addBox(0.0F, -6.0F, -3.0F, 2.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0873F, 0.0F, 0.0F));
		bone.addOrReplaceChild("cube_r27", CubeListBuilder.create().texOffs(80, 121).addBox(-1.0F, -6.0F, -3.0F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 2.5F, 1.8F, 0.4363F, 0.0F, 0.0F));
		PartDefinition bone2 = head.addOrReplaceChild("bone2", CubeListBuilder.create(), PartPose.offsetAndRotation(-3.0F, -13.5F, -0.95F, 1.6032F, 1.246F, 1.0787F));
		bone2.addOrReplaceChild("cube_r28", CubeListBuilder.create().texOffs(34, 106).addBox(0.0F, -6.0F, -3.0F, 2.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0873F, 0.0F, 0.0F));
		bone2.addOrReplaceChild("cube_r29", CubeListBuilder.create().texOffs(220, 40).addBox(-1.0F, -6.0F, -3.0F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 2.5F, 1.8F, 0.4363F, 0.0F, 0.0F));
		PartDefinition bone3 = head.addOrReplaceChild("bone3", CubeListBuilder.create(), PartPose.offsetAndRotation(3.0F, -13.5F, -0.95F, 1.6032F, -1.246F, -1.0787F));
		bone3.addOrReplaceChild("cube_r30", CubeListBuilder.create().texOffs(136, 50).addBox(-2.0F, -6.0F, -3.0F, 2.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0873F, 0.0F, 0.0F));
		bone3.addOrReplaceChild("cube_r31", CubeListBuilder.create().texOffs(42, 221).addBox(-2.0F, -6.0F, -3.0F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 2.5F, 1.8F, 0.4363F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r32", CubeListBuilder.create().texOffs(26, 173).addBox(-3.0F, -5.0F, -3.0F, 9.0F, 5.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, -7.2F, -1.275F, -0.1848F, -0.1166F, -0.5564F));
		head.addOrReplaceChild("cube_r33", CubeListBuilder.create().texOffs(194, 128).addBox(-3.0F, -5.0F, -3.0F, 9.0F, 5.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, -7.2F, 2.575F, 0.0F, 0.0F, -0.5672F));
		head.addOrReplaceChild("cube_r34", CubeListBuilder.create().texOffs(196, 11).addBox(-6.0F, -5.0F, -3.0F, 9.0F, 5.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, -7.2F, 2.6F, 0.0F, 0.0F, 0.5672F));
		head.addOrReplaceChild("cube_r35", CubeListBuilder.create().texOffs(0, 129).addBox(-6.0F, -5.0F, -7.0F, 9.0F, 5.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.2F, -3.3F, 3.5F, 0.0F, 0.0F, 0.7854F));
		head.addOrReplaceChild("cube_r36", CubeListBuilder.create().texOffs(170, 90).addBox(-3.0F, -5.0F, -3.0F, 9.0F, 5.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, -3.2F, -0.475F, 0.0F, 0.0F, -0.7854F));
		head.addOrReplaceChild("cube_r37", CubeListBuilder.create().texOffs(212, 157).addBox(-4.0F, -5.0F, -2.0F, 5.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 3.3F, 0.025F, 0.0F, 0.0F, 0.3491F));
		head.addOrReplaceChild("cube_r38", CubeListBuilder.create().texOffs(42, 213).addBox(-1.0F, -5.0F, -2.0F, 5.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 3.3F, 0.075F, 0.0F, 0.0F, -0.3491F));
		head.addOrReplaceChild("cube_r39", CubeListBuilder.create().texOffs(204, 91).addBox(-8.0F, -7.0F, -2.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7F, -14.5F, 1.55F, 0.0F, 0.2618F, 1.5708F));
		head.addOrReplaceChild("cube_r40", CubeListBuilder.create().texOffs(204, 91).addBox(-9.0F, -7.0F, 1.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7F, -14.5F, 1.55F, 0.0F, 0.2618F, 1.5708F));
		head.addOrReplaceChild("cube_r41", CubeListBuilder.create().texOffs(204, 91).addBox(-15.3F, -7.0F, -1.3F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7F, -14.5F, 1.55F, 0.0F, 0.3927F, 1.5708F));
		head.addOrReplaceChild("cube_r42", CubeListBuilder.create().texOffs(204, 91).addBox(-19.2F, -9.2F, -2.1F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7F, -14.5F, 1.55F, 0.0F, 0.5236F, 1.5708F));
		head.addOrReplaceChild("cube_r43", CubeListBuilder.create().texOffs(204, 91).addBox(-5.0F, -7.0F, -3.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7F, -14.5F, 1.55F, 0.0F, 0.0F, 1.0908F));
		head.addOrReplaceChild("cube_r44", CubeListBuilder.create().texOffs(204, 91).addBox(-5.0F, -12.0F, -3.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7F, -14.5F, 1.55F, -0.6109F, 0.0F, 1.0908F));
		head.addOrReplaceChild("cube_r45", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-5.0F, -12.0F, -3.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(0.7F, -14.5F, 1.55F, -0.6109F, 0.0F, -1.0908F));
		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(108, 31).addBox(-7.0F, -9.0F, -5.0F, 11.0F, 9.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offset(1.5F, -31.3F, 3.05F));
		body.addOrReplaceChild("cube_r46", CubeListBuilder.create().texOffs(0, 0).addBox(-11.0F, -9.0F, -3.0F, 19.0F, 14.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -21.0F, -4.0F, 0.1309F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r47", CubeListBuilder.create().texOffs(128, 117).addBox(-11.0F, -2.0F, -3.0F, 19.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.025F, -26.5F, -6.3F, -0.3927F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r48", CubeListBuilder.create().texOffs(108, 17).addBox(-11.0F, -5.0F, -3.0F, 19.0F, 9.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.025F, -19.6F, -6.3F, 0.3927F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r49", CubeListBuilder.create().texOffs(50, 56).addBox(-9.0F, -6.0F, -3.0F, 15.0F, 9.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -11.0F, -2.0F, 0.1309F, 0.0F, 0.0F));
		PartDefinition bone8 = body.addOrReplaceChild("bone8", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 2.1F, -1.9F, -0.0436F, 0.0F, 0.0F));
		bone8.addOrReplaceChild("cube_r50", CubeListBuilder.create().texOffs(44, 98).addBox(-9.0F, -6.0F, -3.0F, 15.0F, 4.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0873F, 0.0F, 0.0F));
		bone8.addOrReplaceChild("cube_r51", CubeListBuilder.create().texOffs(164, 129).addBox(-4.0F, -6.0F, -3.0F, 5.0F, 8.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 4.0F, 0.0F, 0.0873F, 0.0F, 0.0F));
		bone8.addOrReplaceChild("cube_r52", CubeListBuilder.create().texOffs(166, 192).addBox(-4.0F, -6.0F, -3.0F, 3.0F, 8.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.6F, 2.9F, 0.0F, 0.0832F, 0.0262F, -0.3043F));
		bone8.addOrReplaceChild("cube_r53", CubeListBuilder.create().texOffs(192, 192).addBox(1.0F, -6.0F, -3.0F, 3.0F, 8.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.4F, 2.9F, -0.025F, 0.0832F, -0.0262F, 0.3043F));
		body.addOrReplaceChild("cube_r54", CubeListBuilder.create().texOffs(50, 26).addBox(-20.0F, -4.0F, -4.0F, 17.0F, 3.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.8F, 5.1F, -1.9F, 0.0756F, -0.0436F, 0.5219F));
		body.addOrReplaceChild("cube_r55", CubeListBuilder.create().texOffs(122, 129).addBox(-16.0F, -4.0F, -4.0F, 7.0F, 3.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.2F, -19.4F, -3.9F, 0.059F, -0.0643F, 0.8271F));
		body.addOrReplaceChild("cube_r56", CubeListBuilder.create().texOffs(146, 50).addBox(-16.0F, -4.0F, -2.0F, 11.0F, 2.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12.4F, -23.5F, -3.9F, 0.0335F, -0.0806F, 1.1767F));
		body.addOrReplaceChild("cube_r57", CubeListBuilder.create().texOffs(0, 142).addBox(-17.0F, -4.0F, -4.0F, 6.0F, 2.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8.8F, -15.1F, -3.9F, 0.0076F, -0.0869F, 1.4832F));
		body.addOrReplaceChild("cube_r58", CubeListBuilder.create().texOffs(40, 142).addBox(11.0F, -4.0F, -4.0F, 6.0F, 2.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.8F, -15.1F, -3.9F, 0.0076F, 0.0869F, -1.4832F));
		body.addOrReplaceChild("cube_r59", CubeListBuilder.create().texOffs(206, 210).addBox(11.0F, -4.0F, -6.0F, 6.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(6.4F, -23.3F, 5.5F, 0.0141F, 1.0032F, -1.4719F));
		body.addOrReplaceChild("cube_r60", CubeListBuilder.create().texOffs(212, 73).addBox(-17.0F, -4.0F, -6.0F, 6.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.5F, -23.3F, 5.5F, 0.0141F, -1.0032F, 1.4719F));
		body.addOrReplaceChild("cube_r61", CubeListBuilder.create().texOffs(136, 73).addBox(9.0F, -4.0F, -4.0F, 7.0F, 3.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.2F, -19.4F, -3.9F, 0.059F, 0.0643F, -0.8271F));
		body.addOrReplaceChild("cube_r62", CubeListBuilder.create().texOffs(122, 146).addBox(5.0F, -4.0F, -2.0F, 11.0F, 2.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(9.4F, -23.5F, -3.9F, 0.0335F, 0.0806F, -1.1767F));
		body.addOrReplaceChild("cube_r63", CubeListBuilder.create().texOffs(34, 112).addBox(-19.0F, -4.0F, -4.0F, 11.0F, 3.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.1F, 4.4F, -1.925F, 0.0843F, -0.0226F, 0.2608F));
		body.addOrReplaceChild("cube_r64", CubeListBuilder.create().texOffs(34, 127).addBox(8.0F, -4.0F, -4.0F, 11.0F, 3.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.1F, 4.4F, -1.925F, 0.0843F, 0.0226F, -0.2608F));
		body.addOrReplaceChild("cube_r65", CubeListBuilder.create().texOffs(50, 41).addBox(3.0F, -4.0F, -4.0F, 17.0F, 3.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.2F, 5.1F, -1.9F, 0.0756F, 0.0436F, -0.5219F));
		PartDefinition arm1 = partdefinition.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-10.0F, -56.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r66", CubeListBuilder.create().texOffs(0, 26).addBox(-9.0F, -8.0F, -4.0F, 12.0F, 11.0F, 13.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7F, 2.2F, 0.05F, 0.0F, 0.0F, -0.2182F));
		arm1.addOrReplaceChild("cube_r67", CubeListBuilder.create().texOffs(80, 147).addBox(-8.0F, -8.0F, -2.0F, 9.0F, 7.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.1F, 10.2F, 0.05F, 0.0F, 0.0F, 0.3491F));
		arm1.addOrReplaceChild("cube_r68", CubeListBuilder.create().texOffs(80, 198).addBox(-6.0F, 4.0F, 0.0F, 5.0F, 11.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.1F, 10.2F, 0.05F, 0.0F, 0.0F, 0.3491F));
		arm1.addOrReplaceChild("cube_r69", CubeListBuilder.create().texOffs(62, 0).addBox(-8.0F, 4.0F, -4.0F, 10.0F, 13.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12.7F, 16.1F, 2.85F, -0.5232F, 0.0218F, 0.0378F));
		arm1.addOrReplaceChild("cube_r70", CubeListBuilder.create().texOffs(204, 91).addBox(-8.0F, 4.0F, 4.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 14.5F, 0.55F, -0.4796F, 0.0201F, 0.0387F));
		arm1.addOrReplaceChild("cube_r71", CubeListBuilder.create().texOffs(204, 91).addBox(2.0F, -11.0F, 2.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 14.5F, 0.55F, -0.0436F, 0.0019F, 0.2181F));
		arm1.addOrReplaceChild("cube_r72", CubeListBuilder.create().texOffs(204, 91).addBox(1.1F, -23.7F, -8.3F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 14.5F, 0.55F, 0.0998F, -0.5146F, -0.0582F));
		arm1.addOrReplaceChild("cube_r73", CubeListBuilder.create().texOffs(204, 91).addBox(1.1F, -23.7F, 8.3F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 14.5F, -0.55F, -0.0998F, 0.5146F, -0.0582F));
		arm1.addOrReplaceChild("cube_r74", CubeListBuilder.create().texOffs(204, 91).addBox(9.0F, -36.3F, -1.8F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 14.5F, -0.55F, -0.3015F, 0.0939F, 0.2007F));
		arm1.addOrReplaceChild("cube_r75", CubeListBuilder.create().texOffs(204, 91).addBox(9.0F, -36.3F, -1.8F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 14.5F, -8.55F, -1.044F, 0.2046F, 0.0849F));
		arm1.addOrReplaceChild("cube_r76", CubeListBuilder.create().texOffs(204, 91).addBox(1.1F, -23.7F, 8.3F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 14.5F, -8.55F, -0.8952F, 0.3349F, -0.4024F));
		arm1.addOrReplaceChild("cube_r77", CubeListBuilder.create().texOffs(204, 91).addBox(1.1F, -23.7F, -8.3F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 14.5F, 12.55F, 0.8952F, -0.3349F, -0.4024F));
		arm1.addOrReplaceChild("cube_r78", CubeListBuilder.create().texOffs(204, 91).addBox(9.0F, -36.3F, 1.8F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 14.5F, 12.55F, 1.044F, -0.2046F, 0.0849F));
		arm1.addOrReplaceChild("cube_r79", CubeListBuilder.create().texOffs(204, 91).addBox(-6.0F, 21.0F, 5.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 14.5F, 0.55F, -0.4796F, 0.0201F, 0.0387F));
		arm1.addOrReplaceChild("cube_r80", CubeListBuilder.create().texOffs(204, 91).addBox(-6.0F, 15.0F, 3.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 14.5F, 0.55F, -0.5668F, 0.0234F, 0.0368F));
		arm1.addOrReplaceChild("cube_r81", CubeListBuilder.create().texOffs(204, 91).addBox(-6.0F, 15.0F, 3.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 21.5F, -1.45F, -0.5668F, 0.0234F, 0.0368F));
		arm1.addOrReplaceChild("cube_r82", CubeListBuilder.create().texOffs(204, 91).addBox(-8.0F, 4.0F, 4.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 21.5F, -1.45F, -0.4796F, 0.0201F, 0.0387F));
		arm1.addOrReplaceChild("cube_r83", CubeListBuilder.create().texOffs(204, 91).addBox(-6.0F, 21.0F, 5.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-22.7F, 21.5F, -1.45F, -0.4796F, 0.0201F, 0.0387F));
		arm1.addOrReplaceChild("cube_r84", CubeListBuilder.create().texOffs(26, 158).addBox(-7.0F, 17.0F, -3.0F, 8.0F, 5.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12.7F, 16.1F, 2.85F, -0.5232F, 0.0218F, 0.0378F));
		arm1.addOrReplaceChild("cube_r85", CubeListBuilder.create().texOffs(142, 173).addBox(-6.0F, 22.0F, -2.0F, 6.0F, 11.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12.7F, 16.1F, 2.85F, -0.5232F, 0.0218F, 0.0378F));
		arm1.addOrReplaceChild("cube_r86", CubeListBuilder.create().texOffs(146, 62).addBox(-7.0F, 33.0F, -3.0F, 8.0F, 1.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12.7F, 16.1F, 2.85F, -0.5232F, 0.0218F, 0.0378F));
		arm1.addOrReplaceChild("cube_r87", CubeListBuilder.create().texOffs(152, 0).addBox(-8.0F, 34.0F, -3.0F, 10.0F, 2.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12.7F, 16.1F, 2.85F, -0.5232F, 0.0218F, 0.0378F));
		arm1.addOrReplaceChild("cube_r88", CubeListBuilder.create().texOffs(102, 186).addBox(-8.0F, 36.0F, -3.0F, 6.0F, 3.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12.7F, 16.1F, 2.85F, -0.5232F, 0.0218F, 0.0378F));
		arm1.addOrReplaceChild("cube_r89", CubeListBuilder.create().texOffs(18, 220).addBox(-8.0F, 39.0F, -3.0F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12.7F, 14.0F, 2.85F, -0.5232F, 0.0218F, 0.0378F));
		arm1.addOrReplaceChild("cube_r90", CubeListBuilder.create().texOffs(144, 222).addBox(-7.0F, 45.0F, -3.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-14.5F, 13.5F, 2.85F, -0.5236F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r91", CubeListBuilder.create().texOffs(84, 223).addBox(-6.0F, 49.0F, -3.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-18.7F, 12.9F, 2.85F, -0.5219F, -0.0436F, -0.0756F));
		PartDefinition bone14 = arm1.addOrReplaceChild("bone14", CubeListBuilder.create(), PartPose.offsetAndRotation(-20.1F, 12.3F, 5.85F, -1.2195F, -0.9966F, 1.6315F));
		bone14.addOrReplaceChild("cube_r92", CubeListBuilder.create().texOffs(0, 224).addBox(-6.0F, 49.0F, -3.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.5219F, -0.0436F, -0.0756F));
		bone14.addOrReplaceChild("cube_r93", CubeListBuilder.create().texOffs(222, 176).addBox(-7.0F, 45.0F, -3.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.2F, 0.6F, 0.0F, -0.5236F, 0.0F, 0.0F));
		bone14.addOrReplaceChild("cube_r94", CubeListBuilder.create().texOffs(30, 220).addBox(-8.0F, 39.0F, -3.0F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(6.0F, 1.1F, 0.0F, -0.5232F, 0.0218F, 0.0378F));
		arm1.addOrReplaceChild("cube_r95", CubeListBuilder.create().texOffs(194, 85).addBox(-6.0F, 49.0F, -3.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-18.7F, 16.3F, 5.15F, -0.5219F, -0.0436F, -0.0756F));
		arm1.addOrReplaceChild("cube_r96", CubeListBuilder.create().texOffs(34, 99).addBox(-7.0F, 45.0F, -3.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-14.5F, 16.9F, 5.15F, -0.5236F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r97", CubeListBuilder.create().texOffs(80, 112).addBox(-8.0F, 39.0F, -3.0F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12.7F, 17.4F, 5.15F, -0.5232F, 0.0218F, 0.0378F));
		arm1.addOrReplaceChild("cube_r98", CubeListBuilder.create().texOffs(206, 223).addBox(-6.0F, 49.0F, -3.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-18.7F, 17.1F, 8.55F, -0.5219F, -0.0436F, -0.0756F));
		arm1.addOrReplaceChild("cube_r99", CubeListBuilder.create().texOffs(222, 47).addBox(-7.0F, 45.0F, -3.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-14.5F, 17.7F, 8.55F, -0.5236F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r100", CubeListBuilder.create().texOffs(194, 218).addBox(-8.0F, 39.0F, -3.0F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12.7F, 18.2F, 8.55F, -0.5232F, 0.0218F, 0.0378F));
		arm1.addOrReplaceChild("cube_r101", CubeListBuilder.create().texOffs(222, 54).addBox(-6.0F, 49.0F, -3.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-20.5F, 12.9F, 14.45F, -0.5219F, -0.0436F, -0.0756F));
		arm1.addOrReplaceChild("cube_r102", CubeListBuilder.create().texOffs(54, 222).addBox(-7.0F, 45.0F, -3.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-16.3F, 9.8F, 6.85F, -0.3491F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r103", CubeListBuilder.create().texOffs(0, 198).addBox(-7.0F, -1.0F, -1.0F, 7.0F, 5.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.1F, 10.2F, 0.05F, 0.0F, 0.0F, 0.3491F));
		arm1.addOrReplaceChild("cube_r104", CubeListBuilder.create().texOffs(44, 75).addBox(-9.0F, -8.0F, -4.0F, 11.0F, 11.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.7F, 1.0F, 0.35F, 0.0F, 0.0F, 0.6545F));
		arm1.addOrReplaceChild("cube_r105", CubeListBuilder.create().texOffs(80, 128).addBox(-9.0F, -6.0F, -3.0F, 11.0F, 9.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-13.7F, -6.0F, 0.35F, 0.0F, 0.0F, 0.9599F));
		arm1.addOrReplaceChild("cube_r106", CubeListBuilder.create().texOffs(186, 36).addBox(-9.0F, -4.0F, -1.0F, 11.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-17.7F, -14.0F, 0.35F, 0.0F, 0.0F, 1.309F));
		PartDefinition bone11 = arm1.addOrReplaceChild("bone11", CubeListBuilder.create(), PartPose.offset(-10.7F, 2.7F, 0.35F));
		bone11.addOrReplaceChild("cube_r107", CubeListBuilder.create().texOffs(176, 116).addBox(-9.0F, -4.0F, -1.0F, 11.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.3054F));
		bone11.addOrReplaceChild("cube_r108", CubeListBuilder.create().texOffs(108, 50).addBox(-9.0F, -2.0F, 0.0F, 11.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8.7F, -3.6F, 0.5F, 0.0F, 0.0F, 0.6981F));
		PartDefinition bone12 = arm1.addOrReplaceChild("bone12", CubeListBuilder.create(), PartPose.offsetAndRotation(-6.7F, 0.7F, 7.35F, 0.7148F, 0.8701F, 0.5857F));
		bone12.addOrReplaceChild("cube_r109", CubeListBuilder.create().texOffs(178, 73).addBox(-9.0F, -4.0F, -1.0F, 11.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.3054F));
		bone12.addOrReplaceChild("cube_r110", CubeListBuilder.create().texOffs(156, 24).addBox(-9.0F, -2.0F, 0.0F, 11.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8.7F, -3.6F, 0.5F, 0.0F, 0.0F, 0.6981F));
		PartDefinition bone13 = arm1.addOrReplaceChild("bone13", CubeListBuilder.create(), PartPose.offsetAndRotation(-6.7F, 0.7F, -3.35F, -0.7148F, -0.8701F, 0.5857F));
		bone13.addOrReplaceChild("cube_r111", CubeListBuilder.create().texOffs(178, 158).addBox(-9.0F, -4.0F, -5.0F, 11.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.3054F));
		bone13.addOrReplaceChild("cube_r112", CubeListBuilder.create().texOffs(194, 139).addBox(-9.0F, -2.0F, -3.0F, 11.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8.7F, -3.6F, -0.5F, 0.0F, 0.0F, 0.6981F));
		arm1.addOrReplaceChild("cube_r113", CubeListBuilder.create().texOffs(136, 90).addBox(-9.0F, -2.0F, 0.0F, 11.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-19.4F, -22.9F, 0.85F, 0.0F, 0.0F, 1.7017F));
		PartDefinition arm2 = partdefinition.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(10.0F, -56.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r114", CubeListBuilder.create().mirror().texOffs(0, 26).addBox(-3.0F, -8.0F, -4.0F, 12.0F, 11.0F, 13.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(0.7F, 2.2F, 0.05F, 0.0F, 0.0F, 0.2182F));
		arm2.addOrReplaceChild("cube_r115", CubeListBuilder.create().mirror().texOffs(80, 147).addBox(-1.0F, -8.0F, -2.0F, 9.0F, 7.0F, 9.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(7.1F, 10.2F, 0.05F, 0.0F, 0.0F, -0.3491F));
		arm2.addOrReplaceChild("cube_r116", CubeListBuilder.create().mirror().texOffs(80, 198).addBox(1.0F, 4.0F, 0.0F, 5.0F, 11.0F, 5.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(7.1F, 10.2F, 0.05F, 0.0F, 0.0F, -0.3491F));
		arm2.addOrReplaceChild("cube_r117", CubeListBuilder.create().mirror().texOffs(62, 0).addBox(-2.0F, 4.0F, -4.0F, 10.0F, 13.0F, 12.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(12.7F, 16.1F, 2.85F, -0.5232F, -0.0218F, -0.0378F));
		arm2.addOrReplaceChild("cube_r118", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-2.0F, 4.0F, 4.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 14.5F, 0.55F, -0.4796F, -0.0201F, -0.0387F));
		arm2.addOrReplaceChild("cube_r119", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-12.0F, -11.0F, 2.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 14.5F, 0.55F, -0.0436F, -0.0019F, -0.2181F));
		arm2.addOrReplaceChild("cube_r120", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-11.1F, -23.7F, -8.3F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 14.5F, 0.55F, 0.0998F, 0.5146F, 0.0582F));
		arm2.addOrReplaceChild("cube_r121", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-11.1F, -23.7F, 8.3F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 14.5F, -0.55F, -0.0998F, -0.5146F, 0.0582F));
		arm2.addOrReplaceChild("cube_r122", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-19.0F, -36.3F, -1.8F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 14.5F, -0.55F, -0.3015F, -0.0939F, -0.2007F));
		arm2.addOrReplaceChild("cube_r123", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-19.0F, -36.3F, -1.8F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 14.5F, -8.55F, -1.044F, -0.2046F, -0.0849F));
		arm2.addOrReplaceChild("cube_r124", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-11.1F, -23.7F, 8.3F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 14.5F, -8.55F, -0.8952F, -0.3349F, 0.4024F));
		arm2.addOrReplaceChild("cube_r125", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-11.1F, -23.7F, -8.3F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 14.5F, 12.55F, 0.8952F, 0.3349F, 0.4024F));
		arm2.addOrReplaceChild("cube_r126", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-19.0F, -36.3F, 1.8F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 14.5F, 12.55F, 1.044F, 0.2046F, -0.0849F));
		arm2.addOrReplaceChild("cube_r127", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-4.0F, 21.0F, 5.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 14.5F, 0.55F, -0.4796F, -0.0201F, -0.0387F));
		arm2.addOrReplaceChild("cube_r128", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-4.0F, 15.0F, 3.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 14.5F, 0.55F, -0.5668F, -0.0234F, -0.0368F));
		arm2.addOrReplaceChild("cube_r129", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-4.0F, 15.0F, 3.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 21.5F, -1.45F, -0.5668F, -0.0234F, -0.0368F));
		arm2.addOrReplaceChild("cube_r130", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-2.0F, 4.0F, 4.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 21.5F, -1.45F, -0.4796F, -0.0201F, -0.0387F));
		arm2.addOrReplaceChild("cube_r131", CubeListBuilder.create().mirror().texOffs(204, 91).addBox(-4.0F, 21.0F, 5.0F, 10.0F, 13.0F, 0.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(22.7F, 21.5F, -1.45F, -0.4796F, -0.0201F, -0.0387F));
		arm2.addOrReplaceChild("cube_r132", CubeListBuilder.create().mirror().texOffs(26, 158).addBox(-1.0F, 17.0F, -3.0F, 8.0F, 5.0F, 10.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(12.7F, 16.1F, 2.85F, -0.5232F, -0.0218F, -0.0378F));
		arm2.addOrReplaceChild("cube_r133", CubeListBuilder.create().mirror().texOffs(142, 173).addBox(0.0F, 22.0F, -2.0F, 6.0F, 11.0F, 8.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(12.7F, 16.1F, 2.85F, -0.5232F, -0.0218F, -0.0378F));
		arm2.addOrReplaceChild("cube_r134", CubeListBuilder.create().mirror().texOffs(146, 62).addBox(-1.0F, 33.0F, -3.0F, 8.0F, 1.0F, 10.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(12.7F, 16.1F, 2.85F, -0.5232F, -0.0218F, -0.0378F));
		arm2.addOrReplaceChild("cube_r135", CubeListBuilder.create().mirror().texOffs(152, 0).addBox(-2.0F, 34.0F, -3.0F, 10.0F, 2.0F, 10.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(12.7F, 16.1F, 2.85F, -0.5232F, -0.0218F, -0.0378F));
		arm2.addOrReplaceChild("cube_r136", CubeListBuilder.create().mirror().texOffs(102, 186).addBox(2.0F, 36.0F, -3.0F, 6.0F, 3.0F, 10.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(12.7F, 16.1F, 2.85F, -0.5232F, -0.0218F, -0.0378F));
		arm2.addOrReplaceChild("cube_r137", CubeListBuilder.create().mirror().texOffs(18, 220).addBox(5.0F, 39.0F, -3.0F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(12.7F, 14.0F, 2.85F, -0.5232F, -0.0218F, -0.0378F));
		arm2.addOrReplaceChild("cube_r138", CubeListBuilder.create().mirror().texOffs(144, 222).addBox(5.0F, 45.0F, -3.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(14.5F, 13.5F, 2.85F, -0.5236F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r139", CubeListBuilder.create().mirror().texOffs(84, 223).addBox(5.0F, 49.0F, -3.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(18.7F, 12.9F, 2.85F, -0.5219F, 0.0436F, 0.0756F));
		PartDefinition bone15 = arm2.addOrReplaceChild("bone15", CubeListBuilder.create(), PartPose.offsetAndRotation(20.1F, 12.3F, 5.85F, -1.2195F, 0.9966F, -1.6315F));
		bone15.addOrReplaceChild("cube_r140", CubeListBuilder.create().mirror().texOffs(0, 224).addBox(5.0F, 49.0F, -3.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.5219F, 0.0436F, 0.0756F));
		bone15.addOrReplaceChild("cube_r141", CubeListBuilder.create().mirror().texOffs(222, 176).addBox(5.0F, 45.0F, -3.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-4.2F, 0.6F, 0.0F, -0.5236F, 0.0F, 0.0F));
		bone15.addOrReplaceChild("cube_r142", CubeListBuilder.create().mirror().texOffs(30, 220).addBox(5.0F, 39.0F, -3.0F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-6.0F, 1.1F, 0.0F, -0.5232F, -0.0218F, -0.0378F));
		arm2.addOrReplaceChild("cube_r143", CubeListBuilder.create().mirror().texOffs(194, 85).addBox(5.0F, 49.0F, -3.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(18.7F, 16.3F, 5.15F, -0.5219F, 0.0436F, 0.0756F));
		arm2.addOrReplaceChild("cube_r144", CubeListBuilder.create().mirror().texOffs(34, 99).addBox(5.0F, 45.0F, -3.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(14.5F, 16.9F, 5.15F, -0.5236F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r145", CubeListBuilder.create().mirror().texOffs(80, 112).addBox(5.0F, 39.0F, -3.0F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(12.7F, 17.4F, 5.15F, -0.5232F, -0.0218F, -0.0378F));
		arm2.addOrReplaceChild("cube_r146", CubeListBuilder.create().mirror().texOffs(206, 223).addBox(5.0F, 49.0F, -3.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(18.7F, 17.1F, 8.55F, -0.5219F, 0.0436F, 0.0756F));
		arm2.addOrReplaceChild("cube_r147", CubeListBuilder.create().mirror().texOffs(222, 47).addBox(5.0F, 45.0F, -3.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(14.5F, 17.7F, 8.55F, -0.5236F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r148", CubeListBuilder.create().mirror().texOffs(194, 218).addBox(5.0F, 39.0F, -3.0F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(12.7F, 18.2F, 8.55F, -0.5232F, -0.0218F, -0.0378F));
		arm2.addOrReplaceChild("cube_r149", CubeListBuilder.create().mirror().texOffs(222, 54).addBox(5.0F, 49.0F, -3.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(20.5F, 12.9F, 14.45F, -0.5219F, 0.0436F, 0.0756F));
		arm2.addOrReplaceChild("cube_r150", CubeListBuilder.create().mirror().texOffs(54, 222).addBox(5.0F, 45.0F, -3.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(16.3F, 9.8F, 6.85F, -0.3491F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r151", CubeListBuilder.create().mirror().texOffs(0, 198).addBox(0.0F, -1.0F, -1.0F, 7.0F, 5.0F, 7.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(7.1F, 10.2F, 0.05F, 0.0F, 0.0F, -0.3491F));
		arm2.addOrReplaceChild("cube_r152", CubeListBuilder.create().mirror().texOffs(44, 75).addBox(-2.0F, -8.0F, -4.0F, 11.0F, 11.0F, 12.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(7.7F, 1.0F, 0.35F, 0.0F, 0.0F, -0.6545F));
		arm2.addOrReplaceChild("cube_r153", CubeListBuilder.create().mirror().texOffs(80, 128).addBox(-2.0F, -6.0F, -3.0F, 11.0F, 9.0F, 10.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(13.7F, -6.0F, 0.35F, 0.0F, 0.0F, -0.9599F));
		arm2.addOrReplaceChild("cube_r154", CubeListBuilder.create().mirror().texOffs(186, 36).addBox(-2.0F, -4.0F, -1.0F, 11.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(17.7F, -14.0F, 0.35F, 0.0F, 0.0F, -1.309F));
		PartDefinition bone16 = arm2.addOrReplaceChild("bone16", CubeListBuilder.create(), PartPose.offset(10.7F, 2.7F, 0.35F));
		bone16.addOrReplaceChild("cube_r155", CubeListBuilder.create().mirror().texOffs(176, 116).addBox(-2.0F, -4.0F, -1.0F, 11.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.3054F));
		bone16.addOrReplaceChild("cube_r156", CubeListBuilder.create().mirror().texOffs(108, 50).addBox(-2.0F, -2.0F, 0.0F, 11.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(8.7F, -3.6F, 0.5F, 0.0F, 0.0F, -0.6981F));
		PartDefinition bone17 = arm2.addOrReplaceChild("bone17", CubeListBuilder.create(), PartPose.offsetAndRotation(6.7F, 0.7F, 7.35F, 0.7148F, -0.8701F, -0.5857F));
		bone17.addOrReplaceChild("cube_r157", CubeListBuilder.create().mirror().texOffs(178, 73).addBox(-2.0F, -4.0F, -1.0F, 11.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.3054F));
		bone17.addOrReplaceChild("cube_r158", CubeListBuilder.create().mirror().texOffs(156, 24).addBox(-2.0F, -2.0F, 0.0F, 11.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(8.7F, -3.6F, 0.5F, 0.0F, 0.0F, -0.6981F));
		PartDefinition bone18 = arm2.addOrReplaceChild("bone18", CubeListBuilder.create(), PartPose.offsetAndRotation(6.7F, 0.7F, -3.35F, -0.7148F, 0.8701F, -0.5857F));
		bone18.addOrReplaceChild("cube_r159", CubeListBuilder.create().mirror().texOffs(178, 158).addBox(-2.0F, -4.0F, -5.0F, 11.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.3054F));
		bone18.addOrReplaceChild("cube_r160", CubeListBuilder.create().mirror().texOffs(194, 139).addBox(-2.0F, -2.0F, -3.0F, 11.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(8.7F, -3.6F, -0.5F, 0.0F, 0.0F, -0.6981F));
		arm2.addOrReplaceChild("cube_r161", CubeListBuilder.create().mirror().texOffs(136, 90).addBox(-2.0F, -2.0F, 0.0F, 11.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(19.4F, -22.9F, 0.85F, 0.0F, 0.0F, -1.7017F));
		PartDefinition leg1 = partdefinition.addOrReplaceChild("leg1", CubeListBuilder.create(), PartPose.offset(-5.0F, -30.0F, 2.0F));
		leg1.addOrReplaceChild("cube_r162", CubeListBuilder.create().texOffs(56, 198).addBox(-5.0F, -5.0F, -1.0F, 5.0F, 8.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, 4.7F, -1.95F, 0.0F, 0.0F, 0.7854F));
		leg1.addOrReplaceChild("cube_r163", CubeListBuilder.create().texOffs(94, 98).addBox(-7.0F, -6.0F, -2.0F, 8.0F, 21.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.5F, 8.7F, -2.95F, -0.5236F, 0.6545F, 0.0F));
		PartDefinition bone9 = leg1.addOrReplaceChild("bone9", CubeListBuilder.create()
			.texOffs(0, 158).addBox(-6.0F, -15.0F, -1.0F, 6.0F, 18.0F, 7.0F, new CubeDeformation(0.0F))
			.texOffs(182, 62).addBox(-7.0F, 3.0F, -2.0F, 8.0F, 2.0F, 9.0F, new CubeDeformation(0.0F))
			.texOffs(100, 56).addBox(-8.0F, 5.0F, -5.0F, 10.0F, 4.0F, 13.0F, new CubeDeformation(0.0F))
			.texOffs(22, 210).addBox(-5.0F, 5.1F, -10.0F, 4.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, 44.7F, -1.95F, 0.0F, 0.1309F, 0.0F));
		bone9.addOrReplaceChild("cube_r164", CubeListBuilder.create().texOffs(62, 163).addBox(-6.0F, -6.0F, -1.0F, 6.0F, 16.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.0F, -20.0F, -4.0F, 0.7109F, 0.2332F, -0.2622F));
		bone9.addOrReplaceChild("cube_r165", CubeListBuilder.create().texOffs(62, 213).addBox(-8.0F, -7.0F, 3.0F, 4.0F, 4.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.0F, 13.6F, -12.5F, 0.1962F, 0.4721F, 0.0902F));
		bone9.addOrReplaceChild("cube_r166", CubeListBuilder.create().texOffs(140, 213).addBox(4.0F, -7.0F, 3.0F, 4.0F, 4.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 13.6F, -12.5F, 0.1962F, -0.4721F, -0.0902F));
		PartDefinition leg2 = partdefinition.addOrReplaceChild("leg2", CubeListBuilder.create(), PartPose.offset(5.0F, -30.0F, 2.0F));
		leg2.addOrReplaceChild("cube_r167", CubeListBuilder.create().texOffs(198, 170).addBox(0.0F, -5.0F, -1.0F, 5.0F, 8.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, 4.7F, -1.95F, 0.0F, 0.0F, -0.7854F));
		leg2.addOrReplaceChild("cube_r168", CubeListBuilder.create().texOffs(0, 99).addBox(-1.0F, -6.0F, -2.0F, 8.0F, 21.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.5F, 8.7F, -2.95F, -0.5236F, -0.6545F, 0.0F));
		PartDefinition bone10 = leg2.addOrReplaceChild("bone10", CubeListBuilder.create()
			.texOffs(116, 158).addBox(0.0F, -15.0F, -1.0F, 6.0F, 18.0F, 7.0F, new CubeDeformation(0.0F))
			.texOffs(188, 48).addBox(-1.0F, 3.0F, -2.0F, 8.0F, 2.0F, 9.0F, new CubeDeformation(0.0F))
			.texOffs(106, 0).addBox(-2.0F, 5.0F, -5.0F, 10.0F, 4.0F, 13.0F, new CubeDeformation(0.0F))
			.texOffs(210, 112).addBox(1.0F, 5.1F, -10.0F, 4.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, 44.7F, -1.95F, 0.0F, -0.1309F, 0.0F));
		bone10.addOrReplaceChild("cube_r169", CubeListBuilder.create().texOffs(88, 163).addBox(0.0F, -6.0F, -1.0F, 6.0F, 16.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, -20.0F, -4.0F, 0.7109F, -0.2332F, 0.2622F));
		bone10.addOrReplaceChild("cube_r170", CubeListBuilder.create().texOffs(80, 214).addBox(4.0F, -7.0F, 3.0F, 4.0F, 4.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.0F, 13.6F, -12.5F, 0.1962F, -0.4721F, -0.0902F));
		bone10.addOrReplaceChild("cube_r171", CubeListBuilder.create().texOffs(98, 215).addBox(-8.0F, -7.0F, 3.0F, 4.0F, 4.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 13.6F, -12.5F, 0.1962F, 0.4721F, 0.0902F));

		return LayerDefinition.create(meshdefinition, 256, 256);
	}

	@Override public ModelPart root() { return root; }

	@Override public void setupAnim(VankyuEntity entity, float swing, float amount, float age, float yaw, float pitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		animate(entity.deathAnimation, BossDeathAnimation.DEATH, age);
		float partial = Mth.frac(age);
		blend(entity.sentinelAnimation, VankyuAnimation.SENTINEL, age, eased(partial, entity.sentinelBlendO, entity.sentinelBlend));
		blend(entity.idleAnimation, VankyuAnimation.IDLE, age, eased(partial, entity.idleBlendO, entity.idleBlend));
		if (!entity.isChanneling()) animateWalk(amount > 0.4F ? VankyuAnimation.RUN : VankyuAnimation.WALK, swing, amount, 2F, 2.5F);
		blend(entity.castAnimation, VankyuAnimation.CAST, age, eased(partial, entity.castBlendO, entity.castBlend));
		animate(entity.grabAnimation, VankyuAnimation.GRAB, age);
		animate(entity.slamAnimation, VankyuAnimation.SLAM, age);
		animate(entity.attackAnimation, entity.hasBlade() ? VankyuAnimation.BLADE_SLASH : VankyuAnimation.ATTACK, age);
		head.yRot += Mth.clamp(yaw, -45, 45) * Mth.DEG_TO_RAD;
		head.xRot += Mth.clamp(pitch, -30, 30) * Mth.DEG_TO_RAD;
		HurtReaction.recoil(this, entity, age);
	}

	/** Smoothstep of the interpolated blend weight, so poses ease in and out. */
	public static float eased(float partial, float previous, float current) {
		float t = Mth.lerp(partial, previous, current);
		return t * t * (3 - 2 * t);
	}
	/** Like animate(), but scales the pose by a weight so it can cross-fade with the others. */
	private void blend(AnimationState state, AnimationDefinition definition, float age, float weight) {
		state.updateTime(age, 1);
		if (weight > 0) state.ifStarted(s -> KeyframeAnimations.animate(this, definition, s.getAccumulatedTime(), weight, CACHE));
	}

	/** Moves the pose to the right palm (arm1), following the animated arm, to attach the Cryogenic Blade. */
	public void translateToSwordHand(PoseStack pose) {
		arm1.translateAndRotate(pose); pose.translate(SWORD_HAND[0] / 16, SWORD_HAND[1] / 16, SWORD_HAND[2] / 16);
	}
	public void translateToGrabHand(PoseStack pose) {
		arm2.translateAndRotate(pose); pose.translate(GRAB_HAND[0] / 16, GRAB_HAND[1] / 16, GRAB_HAND[2] / 16);
	}
}
