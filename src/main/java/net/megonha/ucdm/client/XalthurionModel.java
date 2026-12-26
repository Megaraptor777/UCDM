package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.XalthurionEntity;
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

/**
 * Xal'thurion (Blockbench export inside a "bounce" pivot, drawn at twice its size by the renderer): a centaur-like
 * giant with four legs, four arms (arm1/arm3 on its right, arm2/arm4 on its left), a crown of horns and six eyes.
 * The head is a child of the torso with its pivot at the neck, so it can never come loose from the body. Every move is
 * posed by hand: the four-legged gait, the four-armed strike and one pose per skill.
 */
public class XalthurionModel extends HierarchicalModel<XalthurionEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "xalthurion"), "main");
    /** The six eyes and the two horn tips, relative to the head pivot at the neck (model pixels). */
    static final float[][] EYES = {{-4, -13.46F}, {4, -13.46F}, {-4, -9.46F}, {4, -9.46F}, {-4, -5.46F}, {4, -5.46F}};
    static final float[][] HORNS = {{-28, -24.66F}, {27, -24.66F}};
    final ModelPart root, bounce, head, body, arm1, arm2, arm3, arm4, leg1, leg2, leg3, leg4;
    private final ModelPart[] rightArms, leftArms, arms;

    public XalthurionModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        body = bounce.getChild("body"); head = body.getChild("head");   // the head hangs from the torso and turns at the neck
        arm1 = bounce.getChild("arm1"); arm2 = bounce.getChild("arm2"); arm3 = bounce.getChild("arm3"); arm4 = bounce.getChild("arm4");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2"); leg3 = bounce.getChild("leg3"); leg4 = bounce.getChild("leg4");
        rightArms = new ModelPart[]{arm1, arm3}; leftArms = new ModelPart[]{arm2, arm4}; arms = new ModelPart[]{arm1, arm2, arm3, arm4};
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(58, 0).addBox(-4F, -50.3408F, -15.098F, 10F, 20.0F, 9.0F, new CubeDeformation(0.0F))
				.texOffs(0, 61).addBox(-4F, -66.3408F, -16.098F, 10F, 16.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(80, 85).addBox(-3F, -27.9F, 12F, 8F, 12.0F, 11F, new CubeDeformation(0.0F)), PartPose.offset(-1F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-5F, -13F, -12F, 10F, 14F, 19F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -16F, 5F, -0.0873F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r2", CubeListBuilder.create().texOffs(50, 33).addBox(-5.0F, -19F, 1F, 11.0F, 20F, 10F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -16F, -15F, 0.0873F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r3", CubeListBuilder.create().texOffs(0, 110).addBox(-4.0F, -1.0F, -6.0F, 7.0F, 10.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, -27.6F, 24.8F, 0.3927F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r4", CubeListBuilder.create().texOffs(118, 85).addBox(-2.5F, 5.2977F, 6.0442F, 5.0F, 6.0F, 13.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -36.6F, 32.7F, 0.2182F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r5", CubeListBuilder.create().texOffs(102, 134).addBox(-2F, 15.5977F, 11.0442F, 4F, 5.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -41.6F, 31.7F, 0.5672F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r6", CubeListBuilder.create().texOffs(40, 85).addBox(-3F, -4.5963F, -1.1433F, 6F, 8.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -25.6F, 30.7F, 0.3054F, 0.0F, 0.0F));
		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(0, 33).addBox(-6.5F, -16.0F, -6.098F, 13.0F, 16.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offset(1F, -66.3408F, -11F));
		head.addOrReplaceChild("head_r1", CubeListBuilder.create().texOffs(132, 0).addBox(-12.5F, -3.3408F, -2.098F, 14.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-6F, -11.6592F, -1F, 0.0F, 0.0F, -0.3927F));
		head.addOrReplaceChild("head_r2", CubeListBuilder.create().texOffs(112, 157).addBox(-12.5F, -9.3408F, -2.098F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-6F, -11.6592F, -1F, 0.0F, 0.0F, -0.3927F));
		head.addOrReplaceChild("head_r3", CubeListBuilder.create().texOffs(62, 146).addBox(-18.5F, -21.3408F, -2.098F, 6.0F, 18.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-6F, -11.6592F, -1F, 0.0F, 0.0F, -0.3927F));
		head.addOrReplaceChild("head_r4", CubeListBuilder.create().texOffs(150, 46).addBox(12.5F, -21.3408F, -2.098F, 6.0F, 18.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5F, -11.6592F, -1F, 0.0F, 0.0F, 0.3927F));
		head.addOrReplaceChild("head_r5", CubeListBuilder.create().texOffs(136, 157).addBox(6.5F, -9.3408F, -2.098F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5F, -11.6592F, -1F, 0.0F, 0.0F, 0.3927F));
		head.addOrReplaceChild("head_r6", CubeListBuilder.create().texOffs(62, 134).addBox(-1.5F, -3.3408F, -2.098F, 14.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5F, -11.6592F, -1F, 0.0F, 0.0F, 0.3927F));
		PartDefinition arm1 = bounce.addOrReplaceChild("arm1", CubeListBuilder.create()
				.texOffs(150, 70).addBox(-6F, -2.3408F, -2.198F, 7F, 8.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(-5F, -62F, -11.9F));
		arm1.addOrReplaceChild("arm1_r1", CubeListBuilder.create().texOffs(124, 52).addBox(0.921F, 10.7527F, -3.2F, 7.0F, 24.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8.9833F, 1.2334F, 4.102F, -0.9223F, -0.3189F, 1.3375F));
		arm1.addOrReplaceChild("arm1_r2", CubeListBuilder.create().texOffs(72, 108).addBox(-4.0419F, -5.367F, -4.2F, 8.0F, 18.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-7.9833F, 2.2334F, 1.102F, -0.5355F, -0.4718F, 0.9171F));
		arm1.addOrReplaceChild("arm1_r3", CubeListBuilder.create().texOffs(42, 160).addBox(-0.079F, 33.7527F, 0.5F, 4.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8.9833F, 1.2334F, 4.102F, -0.9223F, -0.3189F, 1.3375F));
		arm1.addOrReplaceChild("arm1_r4", CubeListBuilder.create().texOffs(160, 127).addBox(-0.079F, 33.7527F, -4.5F, 4.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8.9833F, 1.2334F, 4.102F, -0.9223F, -0.3189F, 1.3375F));
		arm1.addOrReplaceChild("arm1_r5", CubeListBuilder.create().texOffs(158, 32).addBox(-8.8495F, 30.6051F, -2.0F, 4.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8.9833F, 1.2334F, 4.102F, -0.7903F, -0.6178F, 1.05F));
		PartDefinition arm2 = bounce.addOrReplaceChild("arm2", CubeListBuilder.create()
				.texOffs(154, 84).addBox(-1F, -2.3408F, -2.198F, 7F, 8.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(5F, -62F, -11.9F));
		arm2.addOrReplaceChild("arm2_r1", CubeListBuilder.create().texOffs(36, 130).addBox(-7.921F, 10.7527F, -3.2F, 7.0F, 24.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.9833F, 1.2334F, 4.102F, -0.9223F, 0.3189F, -1.3375F));
		arm2.addOrReplaceChild("arm2_r2", CubeListBuilder.create().texOffs(104, 108).addBox(-3.9581F, -5.367F, -4.2F, 8.0F, 18.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(7.9833F, 2.2334F, 1.102F, -0.5355F, 0.4718F, -0.9171F));
		arm2.addOrReplaceChild("arm2_r3", CubeListBuilder.create().texOffs(160, 139).addBox(-3.921F, 33.7527F, 0.5F, 4.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.9833F, 1.2334F, 4.102F, -0.9223F, 0.3189F, -1.3375F));
		arm2.addOrReplaceChild("arm2_r4", CubeListBuilder.create().texOffs(160, 151).addBox(-3.921F, 33.7527F, -4.5F, 4.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.9833F, 1.2334F, 4.102F, -0.9223F, 0.3189F, -1.3375F));
		arm2.addOrReplaceChild("arm2_r5", CubeListBuilder.create().texOffs(26, 160).addBox(4.8495F, 30.6051F, -2.0F, 4.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(8.9833F, 1.2334F, 4.102F, -0.7903F, 0.6178F, -1.05F));
		PartDefinition arm3 = bounce.addOrReplaceChild("arm3", CubeListBuilder.create(), PartPose.offset(-5F, -57F, -11.5F));
		arm3.addOrReplaceChild("arm3_r1", CubeListBuilder.create().texOffs(134, 134).addBox(-8F, -3.3408F, -2.098F, 7F, 17.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3F, 18F, 0.2F, 0.0F, 0.0F, 0.7854F));
		arm3.addOrReplaceChild("arm3_r2", CubeListBuilder.create().texOffs(162, 98).addBox(-9F, 11.6592F, 1.402F, 3F, 8.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3F, 18F, 0.2F, 0.0F, 0.0F, 0.7854F));
		arm3.addOrReplaceChild("arm3_r3", CubeListBuilder.create().texOffs(162, 109).addBox(-9F, 11.6592F, -2.598F, 3F, 8.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3F, 18F, 0.2F, 0.0F, 0.0F, 0.7854F));
		arm3.addOrReplaceChild("arm3_r4", CubeListBuilder.create().texOffs(160, 163).addBox(-1.5F, -7.0F, -1.5F, 3.0F, 8.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-15.1334F, 28.0121F, 1.602F, 0.0F, 0.0F, 0.5236F));
		arm3.addOrReplaceChild("arm3_r5", CubeListBuilder.create().texOffs(128, 23).addBox(-8F, -2.3408F, -2.098F, 8F, 16.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4F, 3F, 0.0F, 0.0F, 0.0F, 0.3927F));
		PartDefinition arm4 = bounce.addOrReplaceChild("arm4", CubeListBuilder.create(), PartPose.offset(5F, -57F, -11.5F));
		arm4.addOrReplaceChild("arm4_r1", CubeListBuilder.create().texOffs(136, 104).addBox(1F, -3.3408F, -2.098F, 7F, 17.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3F, 18F, 0.2F, 0.0F, 0.0F, -0.7854F));
		arm4.addOrReplaceChild("arm4_r2", CubeListBuilder.create().texOffs(86, 168).addBox(6F, 11.6592F, 1.402F, 3F, 8.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3F, 18F, 0.2F, 0.0F, 0.0F, -0.7854F));
		arm4.addOrReplaceChild("arm4_r3", CubeListBuilder.create().texOffs(98, 168).addBox(6F, 11.6592F, -2.598F, 3F, 8.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3F, 18F, 0.2F, 0.0F, 0.0F, -0.7854F));
		arm4.addOrReplaceChild("arm4_r4", CubeListBuilder.create().texOffs(110, 169).addBox(-1.5F, -7.0F, -1.5F, 3.0F, 8.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(15.1334F, 28.0121F, 1.602F, 0.0F, 0.0F, -0.5236F));
		arm4.addOrReplaceChild("arm4_r5", CubeListBuilder.create().texOffs(0, 131).addBox(0.0F, -2.3408F, -2.098F, 8F, 16.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4F, 3F, 0.0F, 0.0F, 0.0F, -0.3927F));
		PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
				.texOffs(158, 12).addBox(-4.925F, 16F, -10.5F, 6.0F, 4F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(12, 171).addBox(-5.425F, 17.1F, -13F, 2.0F, 3.0F, 4F, new CubeDeformation(0.0F))
				.texOffs(172, 0).addBox(-0.425F, 17.1F, -13F, 2.0F, 3.0F, 4F, new CubeDeformation(0.0F))
				.texOffs(122, 169).addBox(-2.925F, 17.1F, -14F, 2.0F, 3.0F, 5F, new CubeDeformation(0.0F))
				.texOffs(0, 87).addBox(-6F, -6F, -5F, 8F, 13F, 10F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3F, -20F, -8F, 0.0F, 0.2182F, 0.0F));
		leg1.addOrReplaceChild("leg1_r1", CubeListBuilder.create().texOffs(40, 63).addBox(-2.95F, 4.8301F, -8.2942F, 6.0F, 7.0F, 15.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2F, 6.5F, -10.575F, 1.0472F, 0.0F, 0.0F));
		PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
				.texOffs(158, 22).addBox(-1.075F, 16F, -10.5F, 6.0F, 4F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(24, 172).addBox(3.425F, 17.1F, -13F, 2.0F, 3.0F, 4F, new CubeDeformation(0.0F))
				.texOffs(36, 172).addBox(-1.575F, 17.1F, -13F, 2.0F, 3.0F, 4F, new CubeDeformation(0.0F))
				.texOffs(136, 169).addBox(0.925F, 17.1F, -14F, 2.0F, 3.0F, 5F, new CubeDeformation(0.0F))
				.texOffs(92, 29).addBox(-2F, -6F, -5F, 8F, 13F, 10F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3F, -20F, -8F, 0.0F, -0.2182F, 0.0F));
		leg2.addOrReplaceChild("leg2_r1", CubeListBuilder.create().texOffs(82, 63).addBox(-3.05F, 4.8301F, -8.2942F, 6.0F, 7.0F, 15.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2F, 6.5F, -10.575F, 1.0472F, 0.0F, 0.0F));
		PartDefinition leg3 = bounce.addOrReplaceChild("leg3", CubeListBuilder.create()
				.texOffs(86, 151).addBox(-4.95F, 6.3301F, -2.8692F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(92, 52).addBox(-4.925F, 16F, -2.9F, 6.0F, 4F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(136, 127).addBox(-5.425F, 17.1F, -5.3F, 2.0F, 3.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(148, 127).addBox(-0.425F, 17.1F, -5.3F, 2.0F, 3.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(58, 170).addBox(-2.925F, 17.1F, -6.3F, 2.0F, 3.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(96, 0).addBox(-6F, -6F, -5F, 8F, 13F, 10F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3F, -20F, 4F, 0.0F, 0.3927F, 0.0F));
		PartDefinition leg4 = bounce.addOrReplaceChild("leg4", CubeListBuilder.create()
				.texOffs(0, 154).addBox(-1.05F, 6.3301F, -2.8692F, 6.0F, 10.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(132, 12).addBox(-1.075F, 16F, -2.9F, 6.0F, 4F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(162, 120).addBox(3.425F, 17.1F, -5.3F, 2.0F, 3.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(0, 171).addBox(-1.575F, 17.1F, -5.3F, 2.0F, 3.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(72, 170).addBox(0.925F, 17.1F, -6.3F, 2.0F, 3.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(36, 107).addBox(-2F, -6F, -5F, 8F, 13F, 10F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3F, -20F, 4F, 0.0F, -0.3927F, 0.0F));
        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override public ModelPart root() { return root; }

    /** Raises all four arms out to the sides (positive) or draws them in (negative). */
    private void spread(float amount) {
        for (ModelPart arm : rightArms) arm.zRot += amount;
        for (ModelPart arm : leftArms) arm.zRot -= amount;
    }
    private static float window(float t, float start, float end, float ease) {
        if (t <= start || t >= end) return 0;
        return Math.min(1, Math.min((t - start) / ease, (end - t) / ease));
    }
    private static float seconds(net.minecraft.world.entity.AnimationState state, float age) {
        state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F;
    }

    @Override public void setupAnim(XalthurionEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float still = 1 - amount, gait = swing * 0.5F;
        // A heavy four-legged walk in diagonal pairs, the arms swaying with it.
        leg1.xRot += Mth.cos(gait) * 0.55F * amount; leg4.xRot += Mth.cos(gait) * 0.55F * amount;
        leg2.xRot -= Mth.cos(gait) * 0.55F * amount; leg3.xRot -= Mth.cos(gait) * 0.55F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.4F * amount;
        arm1.xRot -= Mth.cos(gait) * 0.2F * amount; arm2.xRot += Mth.cos(gait) * 0.2F * amount;
        arm3.xRot += Mth.cos(gait) * 0.15F * amount; arm4.xRot -= Mth.cos(gait) * 0.15F * amount;
        // Idle: slow breathing, the arms flexing one after another and the head turning, looking over its domain.
        float breath = Mth.sin(age * 0.07F) * 0.015F * still;   // the chest swells sideways only, never pulling away from the neck
        body.xScale = 1 + breath; body.zScale = 1 + breath;
        for (int i = 0; i < 4; i++) arms[i].xRot += Mth.sin(age * 0.06F + i * 1.3F) * 0.07F;
        spread(Mth.sin(age * 0.05F) * 0.04F * still);
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.7F + Mth.sin(age * 0.03F) * 0.12F * still;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.5F;

        if (entity.attackAnimation.isStarted()) {   // all four arms rise and hammer down, the upper pair a moment before the lower
            float t = seconds(entity.attackAnimation, age) / 0.9F;
            if (t >= 1) entity.attackAnimation.stop();
            else for (int i = 0; i < 4; i++) {
                float s = Mth.clamp(t - (i >= 2 ? 0.08F : 0), 0, 1);
                float raise = s < 0.4F ? s / 0.4F : Math.max(0, 1 - (s - 0.4F) / 0.6F), slam = s < 0.4F ? 0 : Mth.sin((s - 0.4F) / 0.6F * Mth.PI);
                arms[i].xRot += -2.2F * raise + 0.7F * slam;
                head.xRot += (0.1F * slam - 0.05F * raise) / 4;
            }
        }
        if (entity.castAnimation.isStarted()) castPose(entity, entity.shownCast, seconds(entity.castAnimation, age), age);
        animate(entity.deathAnimation, BossDeathAnimation.DEATH, age);
        HurtReaction.recoil(this, entity, age);
    }

    private void castPose(XalthurionEntity entity, int cast, float t, float age) {
        switch (cast) {
            case XalthurionEntity.DEATH_RAY -> {   // arms flung wide, head thrust forward and shaking as the six eyes blaze
                float w = window(t, 0, XalthurionEntity.RAY_CAST / 20F, 0.3F);
                float charge = Math.min(1, t / (XalthurionEntity.RAY_START / 20F)), firing = window(t, XalthurionEntity.RAY_START / 20F, XalthurionEntity.RAY_END / 20F, 0.1F);
                spread(0.9F * w); for (ModelPart arm : arms) arm.xRot -= 0.3F * w;
                head.xRot += 0.18F * w;
                head.yRot += Mth.sin(age * 3.3F) * 0.03F * charge * (1 - firing);
                bounce.z += 1.5F * firing;   // the recoil of six beams at once
            }
            case XalthurionEntity.LEAP -> {
                float windup = XalthurionEntity.LEAP_WINDUP / 20F, land = (XalthurionEntity.LEAP_WINDUP + XalthurionEntity.LEAP_FLIGHT) / 20F;
                float crouch = window(t, 0, windup + 0.05F, 0.2F), flight = window(t, windup - 0.05F, land + 0.05F, 0.08F);
                float absorb = window(t, land - 0.02F, XalthurionEntity.LEAP_CAST / 20F, 0.15F);
                bounce.y += 6 * crouch + 3 * absorb;
                leg1.xRot += 0.4F * crouch - 0.9F * flight; leg2.xRot += 0.4F * crouch - 0.9F * flight;
                leg3.xRot -= 0.4F * crouch - 0.9F * flight; leg4.xRot -= 0.4F * crouch - 0.9F * flight;
                for (ModelPart arm : arms) arm.xRot += 0.6F * flight + 0.3F * crouch;
                spread(0.3F * flight);
                bounce.xRot += 0.15F * flight - 0.08F * crouch;
                head.xRot -= 0.2F * flight;
            }
            case XalthurionEntity.BLAST -> {   // all four hands raised high, gathering the sphere, then thrown open as it bursts
                float burstAt = XalthurionEntity.BLAST_AT / 20F;
                float gather = window(t, 0, burstAt + 0.02F, 0.4F), burst = window(t, burstAt - 0.03F, XalthurionEntity.BLAST_CAST / 20F, 0.08F);
                for (ModelPart arm : arms) arm.xRot -= 2.6F * gather;
                spread(-0.25F * gather + 1.3F * burst);
                head.xRot -= 0.35F * gather - 0.2F * burst;
                float shake = Mth.sin(age * 4.1F) * 0.015F * gather;
                bounce.zRot += shake; bounce.y += 1.5F * gather - 2 * burst;
            }
            case XalthurionEntity.TELEKINESIS -> {   // upper hands at the temples, lower hands reaching for its victims, the head tilting as it lifts them
                float w = window(t, 0, XalthurionEntity.TELE_CAST / 20F, 0.25F), hold = window(t, XalthurionEntity.TELE_GRAB / 20F, XalthurionEntity.TELE_THROW / 20F, 0.15F);
                float fling = window(t, XalthurionEntity.TELE_THROW / 20F - 0.05F, XalthurionEntity.TELE_CAST / 20F, 0.1F);
                arm1.xRot -= 2.3F * w; arm2.xRot -= 2.3F * w; arm1.zRot -= 0.45F * w; arm2.zRot += 0.45F * w;
                arm3.xRot -= 1.4F * w - 0.9F * fling; arm4.xRot -= 1.4F * w - 0.9F * fling;
                arm3.zRot += Mth.sin(age * 0.6F) * 0.12F * hold; arm4.zRot -= Mth.sin(age * 0.6F) * 0.12F * hold;
                head.xRot -= 0.25F * hold; head.zRot += Mth.sin(age * 0.25F) * 0.12F * hold;
                spread(0.7F * fling);
            }
            case XalthurionEntity.PENTAGON -> {   // the four hands trace the star in the air, then rise as the demon comes up
                float w = window(t, 0, XalthurionEntity.PENTAGON_CAST / 20F, 0.3F), rise = window(t, XalthurionEntity.PENTAGON_RISE / 20F - 0.2F, XalthurionEntity.PENTAGON_CAST / 20F, 0.15F);
                for (int i = 0; i < 4; i++) {
                    arms[i].xRot += (-1.2F + Mth.sin(age * 0.35F + i * 1.26F) * 0.45F) * w * (1 - rise) - 2.4F * rise;
                    arms[i].zRot += (i % 2 == 0 ? 1 : -1) * Mth.cos(age * 0.35F + i * 1.26F) * 0.35F * w * (1 - rise);
                }
                head.xRot += 0.45F * w * (1 - rise) - 0.4F * rise;
                bounce.y += 1.5F * rise;
            }
            case XalthurionEntity.DISSECT -> {   // the four arms cut in turn, fast, each swinging through from high to low
                float w = window(t, 0, (XalthurionEntity.DISSECT_FIRST + entity.slashCount() * XalthurionEntity.DISSECT_EVERY + 12) / 20F, 0.2F);
                float ticks = t * 20 - XalthurionEntity.DISSECT_FIRST + XalthurionEntity.DISSECT_EVERY;
                int current = Math.floorMod((int) Math.floor(ticks / XalthurionEntity.DISSECT_EVERY), 4);
                float p = Mth.frac(ticks / XalthurionEntity.DISSECT_EVERY);
                for (int i = 0; i < 4; i++) {
                    if (i == current && ticks >= 0) { arms[i].xRot += (-2.4F + 3.0F * p) * w; arms[i].yRot += (i % 2 == 0 ? 0.6F : -0.6F) * (1 - 2 * p) * w; }
                    else arms[i].xRot -= 1.2F * w;
                }
                spread(0.35F * w);
                bounce.yRot += Mth.sin(ticks * 0.9F) * 0.06F * w;
                head.xRot += 0.1F * w;
            }
            default -> { }
        }
    }

    /** Moves the pose to one of the six eyes on the face. */
    public void translateToEye(PoseStack pose, int index) {
        root.translateAndRotate(pose); bounce.translateAndRotate(pose); body.translateAndRotate(pose); head.translateAndRotate(pose);
        pose.translate(EYES[index][0] / 16F, EYES[index][1] / 16F, -6.4F / 16F);
    }
    /** Moves the pose to the tip of a horn (0 right, 1 left). */
    public void translateToHorn(PoseStack pose, int index) {
        root.translateAndRotate(pose); bounce.translateAndRotate(pose); body.translateAndRotate(pose); head.translateAndRotate(pose);
        pose.translate(HORNS[index][0] / 16F, HORNS[index][1] / 16F, 0);
    }
}
