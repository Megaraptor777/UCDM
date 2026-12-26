package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.MothokEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Converted from Recursos/Mothok.bbmodel (Blockbench box-UV, 256x256), including the relief teeth added to its lower
 * jaw. Blockbench's x and y axes are mirrored into Minecraft model space (y measured down from 24 px), so rotations
 * become (-x, -y, z); rotated cubes become pivoted "cube_rN" children and nested bones keep their hierarchy.
 */
public class MothokModel extends HierarchicalModel<MothokEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "mothok"), "main");
	private final ModelPart root;
	private final ModelPart Mothok;
	private final ModelPart head;
	private final ModelPart head2;
	private final ModelPart lower_jaw;
	private final ModelPart body;
	private final ModelPart tail;
	private final ModelPart arm1;
	private final ModelPart arm2;
	private final ModelPart leg1;
	private final ModelPart leg2;

	public MothokModel(ModelPart root) {
		this.root = root;
		this.Mothok = root.getChild("Mothok");
		this.head = root.getChild("Mothok").getChild("head");
		this.head2 = root.getChild("Mothok").getChild("head").getChild("head2");
		this.lower_jaw = root.getChild("Mothok").getChild("head").getChild("lower jaw");
		this.body = root.getChild("Mothok").getChild("body");
		this.tail = root.getChild("Mothok").getChild("body").getChild("tail");
		this.arm1 = root.getChild("Mothok").getChild("arm1");
		this.arm2 = root.getChild("Mothok").getChild("arm2");
		this.leg1 = root.getChild("Mothok").getChild("leg1");
		this.leg2 = root.getChild("Mothok").getChild("leg2");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition Mothok = partdefinition.addOrReplaceChild("Mothok", CubeListBuilder.create(), PartPose.offset(0.0F, 25.0F, 0.0F));
		PartDefinition head = Mothok.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.9423F, -27.4855F, -30.3333F));
		PartDefinition head2 = head.addOrReplaceChild("head2", CubeListBuilder.create()
			.texOffs(178, 94).addBox(-8.0F, -9.0F, -10.0F, 14.0F, 15.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0577F, 0.4855F, 0.3333F));
		head2.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(182, 165).addBox(-1.5F, -2.5F, -4.5F, 2.0F, 9.0F, 15.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.5753F, -8.5F, -14.636F, 0.5194F, -0.0978F, -0.3718F));
		head2.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(184, 56).addBox(-0.5F, -2.5F, -4.5F, 2.0F, 9.0F, 15.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5753F, -8.5F, -14.636F, 0.5194F, 0.0978F, 0.3718F));
		head.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(108, 58).addBox(-7.0F, -6.6782F, -25.4625F, 12.0F, 10.0F, 26.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0577F, -2.5145F, -7.6667F, 0.3491F, 0.0F, 0.0F));
		PartDefinition lower_jaw = head.addOrReplaceChild("lower jaw", CubeListBuilder.create(), PartPose.offset(-1.0173F, -0.5395F, -6.6917F));
		lower_jaw.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(178, 120).addBox(-11.0F, -27.0F, -40.0F, 20.0F, 11.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 30.0F, 29.0F, -0.1745F, 0.0F, 0.0F));
		lower_jaw.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(108, 125).addBox(-2.0F, -33.0F, -54.0F, 10.0F, 6.0F, 25.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(7.15F, 31.0F, 30.975F, 0.1329F, 0.173F, 0.023F));
		lower_jaw.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(108, 94).addBox(-8.0F, -33.0F, -54.0F, 10.0F, 6.0F, 25.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.0F, 31.0F, 31.0F, 0.1329F, -0.173F, -0.023F));
		lower_jaw.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(0, 0).addBox(-8.325F, -35.475F, -53.475F, 0.0F, 4.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.0F, 31.0F, 31.0F, 0.1329F, -0.173F, -0.023F));
		lower_jaw.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(0, 0).addBox(8.325F, -35.475F, -53.45F, 0.0F, 4.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(7.15F, 31.0F, 30.975F, 0.1329F, 0.173F, 0.023F));
		lower_jaw.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(50, 0).addBox(-8.0F, -35.475F, -54.275F, 10.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.0F, 31.0F, 31.0F, 0.1329F, -0.173F, -0.023F));
		lower_jaw.addOrReplaceChild("cube_r10", CubeListBuilder.create().texOffs(50, 0).addBox(-2.0F, -35.475F, -54.25F, 10.0F, 4.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(7.15F, 31.0F, 30.975F, 0.1329F, 0.173F, 0.023F));
		PartDefinition body = Mothok.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(182, 139).addBox(-6.0F, -7.5581F, -12.2522F, 12.0F, 14.0F, 12.0F, new CubeDeformation(0.0F))
			.texOffs(0, 79).addBox(-13.0F, -9.5581F, -40.2522F, 26.0F, 19.0F, 28.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -26.0F, 11.0F, -0.0436F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r11", CubeListBuilder.create().texOffs(0, 126).addBox(-8.0F, -8.0F, -8.0F, 16.0F, 16.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.025F, 0.4419F, 6.7478F, -0.1309F, 0.0F, 0.0F));
		PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create()
			.texOffs(0, 0).addBox(0.0F, -24.0F, -5.0F, 0.0F, 38.0F, 41.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 3.4419F, 20.7478F));
		tail.addOrReplaceChild("cube_r12", CubeListBuilder.create().texOffs(64, 156).addBox(-7.0F, -7.0F, -8.0F, 14.0F, 14.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.2618F, 0.0F, 0.0F));
		tail.addOrReplaceChild("cube_r13", CubeListBuilder.create().texOffs(162, 0).addBox(-2.0F, -9.0F, -8.0F, 4.0F, 3.0F, 25.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -3.0F, 0.0F, 0.2618F, 0.0F, 0.0F));
		tail.addOrReplaceChild("cube_r14", CubeListBuilder.create().texOffs(0, 158).addBox(-2.025F, -6.0F, 17.0F, 4.0F, 3.0F, 25.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -3.0F, 0.0F, 0.4363F, 0.0F, 0.0F));
		tail.addOrReplaceChild("cube_r15", CubeListBuilder.create().texOffs(162, 28).addBox(-6.0F, -6.0F, -8.0F, 12.0F, 12.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.0F, 13.0F, -0.4363F, 0.0F, 0.0F));
		tail.addOrReplaceChild("cube_r16", CubeListBuilder.create().texOffs(124, 156).addBox(-5.0F, -5.0F, -8.0F, 10.0F, 10.0F, 19.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 11.0F, 24.0F, -0.6109F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r17", CubeListBuilder.create().texOffs(82, 0).addBox(0.0F, -33.046F, -52.3202F, 0.0F, 18.0F, 40.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 3.4419F, 20.7478F, 0.3491F, 0.0F, 0.0F));
		PartDefinition arm1 = Mothok.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(15.0F, -25.0F, -21.0F));
		arm1.addOrReplaceChild("cube_r18", CubeListBuilder.create().texOffs(64, 126).addBox(-17.6F, -30.2F, -13.2F, 8.0F, 11.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(15.2F, 23.0F, 11.4F, 0.1309F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r19", CubeListBuilder.create().texOffs(32, 186).addBox(-3.4F, -10.4F, -3.6F, 7.0F, 14.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.97F, 8.6F, 9.0F, 0.9163F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r20", CubeListBuilder.create().texOffs(60, 186).addBox(-3.4F, -3.2F, -3.6F, 7.0F, 14.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 12.2F, 7.8F, -0.5236F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r21", CubeListBuilder.create().texOffs(124, 185).addBox(-16.6F, -5.0F, -14.4F, 7.0F, 5.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(15.23F, 24.2F, 7.8F, 0.0432F, 0.0027F, -0.0135F));
		arm1.addOrReplaceChild("cube_r22", CubeListBuilder.create().texOffs(88, 186).addBox(-15.6F, -10.0F, -21.4F, 0.0F, 7.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(15.23F, 24.2F, 7.8F, 0.2177F, 0.0027F, -0.0135F));
		arm1.addOrReplaceChild("cube_r23", CubeListBuilder.create().texOffs(88, 186).addBox(-15.6F, -10.0F, -21.4F, 0.0F, 7.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(20.23F, 24.2F, 7.8F, 0.2177F, 0.0027F, -0.0135F));
		arm1.addOrReplaceChild("cube_r24", CubeListBuilder.create().texOffs(88, 186).addBox(-15.6F, -10.0F, -21.4F, 0.0F, 7.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(17.63F, 24.2F, 7.8F, 0.2177F, 0.0027F, -0.0135F));
		arm1.addOrReplaceChild("cube_r25", CubeListBuilder.create().texOffs(186, 189).addBox(5.0F, -32.2927F, -11.362F, 0.0F, 9.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.025F, 13.669F, 39.4675F, 1.1345F, 0.0F, 0.0F));
		PartDefinition arm2 = Mothok.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(-15.0F, -25.0F, -21.0F));
		arm2.addOrReplaceChild("cube_r26", CubeListBuilder.create().mirror().texOffs(64, 126).addBox(9.6F, -30.2F, -13.2F, 8.0F, 11.0F, 11.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-15.2F, 23.0F, 11.4F, 0.1309F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r27", CubeListBuilder.create().mirror().texOffs(32, 186).addBox(-3.6F, -10.4F, -3.6F, 7.0F, 14.0F, 7.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-1.97F, 8.6F, 9.0F, 0.9163F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r28", CubeListBuilder.create().mirror().texOffs(60, 186).addBox(-3.6F, -3.2F, -3.6F, 7.0F, 14.0F, 7.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-2.0F, 12.2F, 7.8F, -0.5236F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r29", CubeListBuilder.create().mirror().texOffs(124, 185).addBox(9.6F, -5.0F, -14.4F, 7.0F, 5.0F, 12.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-15.23F, 24.2F, 7.8F, 0.0432F, -0.0027F, 0.0135F));
		arm2.addOrReplaceChild("cube_r30", CubeListBuilder.create().mirror().texOffs(88, 186).addBox(15.6F, -10.0F, -21.4F, 0.0F, 7.0F, 12.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-15.23F, 24.2F, 7.8F, 0.2177F, -0.0027F, 0.0135F));
		arm2.addOrReplaceChild("cube_r31", CubeListBuilder.create().mirror().texOffs(88, 186).addBox(15.6F, -10.0F, -21.4F, 0.0F, 7.0F, 12.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-20.23F, 24.2F, 7.8F, 0.2177F, -0.0027F, 0.0135F));
		arm2.addOrReplaceChild("cube_r32", CubeListBuilder.create().mirror().texOffs(88, 186).addBox(15.6F, -10.0F, -21.4F, 0.0F, 7.0F, 12.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-17.63F, 24.2F, 7.8F, 0.2177F, -0.0027F, 0.0135F));
		arm2.addOrReplaceChild("cube_r33", CubeListBuilder.create().mirror().texOffs(186, 189).addBox(-5.0F, -32.2927F, -11.362F, 0.0F, 9.0F, 11.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(2.025F, 13.669F, 39.4675F, 1.1345F, 0.0F, 0.0F));
		PartDefinition leg1 = Mothok.addOrReplaceChild("leg1", CubeListBuilder.create()
			.texOffs(0, 186).addBox(0.0F, -4.5349F, -5.6892F, 6.0F, 12.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.0F, -24.0F, 17.0F, 0.3927F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r34", CubeListBuilder.create().texOffs(184, 80).addBox(-15.0F, -3.7383F, -6.0057F, 6.0F, 4.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(15.025F, 21.169F, -9.2075F, -0.3491F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r35", CubeListBuilder.create().texOffs(162, 189).addBox(-3.0F, -6.6526F, 1.7601F, 6.0F, 12.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.0F, 13.169F, -5.2325F, -1.0472F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r36", CubeListBuilder.create().texOffs(112, 202).addBox(-3.0F, -2.4037F, 0.8567F, 6.0F, 11.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.975F, 9.269F, -1.5325F, 0.48F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r37", CubeListBuilder.create().texOffs(186, 189).addBox(-2.0F, 3.5963F, -2.1433F, 0.0F, 9.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.975F, 9.269F, -1.5325F, 0.8727F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r38", CubeListBuilder.create().texOffs(136, 202).addBox(-21.6F, -11.5F, 9.9F, 0.0F, 5.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(22.23F, 20.369F, -30.4325F, -0.3495F, 0.0027F, -0.0135F));
		leg1.addOrReplaceChild("cube_r39", CubeListBuilder.create().texOffs(136, 202).addBox(-16.6005F, -11.4415F, 9.9358F, 0.0F, 5.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(22.23F, 20.369F, -30.4325F, -0.3495F, 0.0027F, -0.0135F));
		leg1.addOrReplaceChild("cube_r40", CubeListBuilder.create().texOffs(136, 202).addBox(-19.2002F, -11.4719F, 9.9172F, 0.0F, 5.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(22.23F, 20.369F, -30.4325F, -0.3495F, 0.0027F, -0.0135F));
		PartDefinition leg2 = Mothok.addOrReplaceChild("leg2", CubeListBuilder.create()
			.mirror().texOffs(0, 186).addBox(-6.0F, -4.5349F, -5.6892F, 6.0F, 12.0F, 10.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-8.0F, -24.0F, 17.0F, 0.3927F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r41", CubeListBuilder.create().mirror().texOffs(184, 80).addBox(9.0F, -3.7383F, -6.0057F, 6.0F, 4.0F, 10.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-15.025F, 21.169F, -9.2075F, -0.3491F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r42", CubeListBuilder.create().mirror().texOffs(162, 189).addBox(-3.0F, -6.6526F, 1.7601F, 6.0F, 12.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-3.0F, 13.169F, -5.2325F, -1.0472F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r43", CubeListBuilder.create().mirror().texOffs(112, 202).addBox(-3.0F, -2.4037F, 0.8567F, 6.0F, 11.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-2.975F, 9.269F, -1.5325F, 0.48F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r44", CubeListBuilder.create().mirror().texOffs(186, 189).addBox(2.0F, 3.5963F, -2.1433F, 0.0F, 9.0F, 11.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-4.975F, 9.269F, -1.5325F, 0.8727F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r45", CubeListBuilder.create().mirror().texOffs(136, 202).addBox(21.6F, -11.5F, 9.9F, 0.0F, 5.0F, 8.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-22.23F, 20.369F, -30.4325F, -0.3495F, -0.0027F, 0.0135F));
		leg2.addOrReplaceChild("cube_r46", CubeListBuilder.create().mirror().texOffs(136, 202).addBox(16.6005F, -11.4415F, 9.9358F, 0.0F, 5.0F, 8.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-22.23F, 20.369F, -30.4325F, -0.3495F, -0.0027F, 0.0135F));
		leg2.addOrReplaceChild("cube_r47", CubeListBuilder.create().mirror().texOffs(136, 202).addBox(19.2002F, -11.4719F, 9.9172F, 0.0F, 5.0F, 8.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-22.23F, 20.369F, -30.4325F, -0.3495F, -0.0027F, 0.0135F));

		return LayerDefinition.create(meshdefinition, 256, 256);
	}

	@Override public ModelPart root() { return root; }

	@Override public void setupAnim(MothokEntity entity, float swing, float amount, float age, float yaw, float pitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		animate(entity.deathAnimation, BossDeathAnimation.DEATH, age);
		animate(entity.sleepAnimation, MothokAnimation.SLEEP, age);
		animate(entity.idleAnimation, MothokAnimation.IDLE, age);
		if (!entity.isSleeping() && !entity.isChanneling())
			animateWalk(entity.isHunting() ? MothokAnimation.RUN : MothokAnimation.WALK, swing, amount, entity.isHunting() ? 1.5F : 2F, 2.5F);
		animate(entity.roarAnimation, MothokAnimation.ROAR, age);
		animate(entity.crouchAnimation, MothokAnimation.LEAP_CROUCH, age);
		animate(entity.leapAnimation, MothokAnimation.LEAP_AIR, age);
		animate(entity.attackAnimation, MothokAnimation.ATTACK, age);
		// The hand-authored poses only move the torso; the head and legs are siblings of the body in the model, so carry them along.
		boolean handAuthored = entity.roarAnimation.isStarted() || entity.crouchAnimation.isStarted() || entity.leapAnimation.isStarted();
		if (handAuthored && !entity.attackAnimation.isStarted()) for (ModelPart part : new ModelPart[]{head, arm1, arm2, leg1, leg2}) followBody(part);
		keepTailAboveGround();
		if (!entity.isSleeping()) {
			head.yRot += Mth.clamp(yaw, -35, 35) * Mth.DEG_TO_RAD;
			head.xRot += Mth.clamp(pitch, -20, 20) * Mth.DEG_TO_RAD;
		}
		HurtReaction.recoil(this, entity, age);
	}

	/**
	 * The tail's lowest corners (tail-local model pixels). Several poses from the .bbmodel swing the tail below the feet
	 * (up to ~16 px in the bite), so after animating it is lifted just enough to keep every corner above the ground.
	 */
	private static final float[][] TAIL_LOW_POINTS = {{5, 21.405F, 30.143F}, {6, 13.819F, 17.715F}, {5, 13.214F, 35.879F}, {5, 10.507F, 14.579F}};
	private static final float GROUND = 24 / 16F;
	/**
	 * Lifts the tail by the smallest angle that keeps it above the ground, found by bisection so the correction changes
	 * smoothly from frame to frame (fixed steps made the tail flick between two angles while touching the ground).
	 */
	private void keepTailAboveGround() {
		if (lowestTailPoint() <= GROUND) return;
		float base = tail.xRot, low = 0, high = 45 * Mth.DEG_TO_RAD;
		for (int i = 0; i < 12; i++) {
			float middle = (low + high) / 2;
			tail.xRot = base + middle;
			if (lowestTailPoint() > GROUND) low = middle; else high = middle;
		}
		tail.xRot = base + high;
	}
	/** Largest model-space y (the lowest point, since model y points down) among the tail's corners in the current pose. */
	private float lowestTailPoint() {
		var pose = new com.mojang.blaze3d.vertex.PoseStack();
		Mothok.translateAndRotate(pose); body.translateAndRotate(pose); tail.translateAndRotate(pose);
		float lowest = -Float.MAX_VALUE;
		for (float[] point : TAIL_LOW_POINTS) {
			Vector3f value = pose.last().pose().transformPosition(new Vector3f(point[0] / 16, point[1] / 16, point[2] / 16));
			lowest = Math.max(lowest, value.y);
		}
		return lowest;
	}

	/** Re-attaches a sibling part to the body: turned around the body's pivot by the body's rotation, inheriting it. */
	private void followBody(ModelPart part) {
		PartPose bodyRest = body.getInitialPose();
		Vector3f offset = new Vector3f(part.x - bodyRest.x, part.y - bodyRest.y, part.z - bodyRest.z);
		offset.rotate(new Quaternionf().rotationZYX(body.zRot - bodyRest.zRot, body.yRot - bodyRest.yRot, body.xRot - bodyRest.xRot));
		part.x = body.x + offset.x; part.y = body.y + offset.y; part.z = body.z + offset.z;
		part.xRot += body.xRot - bodyRest.xRot; part.yRot += body.yRot - bodyRest.yRot; part.zRot += body.zRot - bodyRest.zRot;
	}
}
