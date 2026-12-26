package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.MegahornEntity;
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
 * Megahorn (Blockbench export inside a "bounce" pivot, drawn at 40% of its size by the renderer), with beetle wing cases
 * (shell_left/right) on its back and the membranous wings folded inside them (wing_left/right): closed, each membrane
 * lies within its case, so neither shows through the other; in flight the cases swing open and the membranes beat.
 */
public class MegahornModel extends HierarchicalModel<MegahornEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "megahorn"), "main");
    final ModelPart root, bounce, head, body, leg, coxa, leg2, coxa2, arm, arm2, shellLeft, shellRight, wingLeft, wingRight;

    public MegahornModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        head = bounce.getChild("head");
        body = bounce.getChild("body");
        leg = bounce.getChild("leg"); coxa = leg.getChild("coxa");
        leg2 = bounce.getChild("leg2"); coxa2 = leg2.getChild("coxa2");
        arm = bounce.getChild("arm"); arm2 = bounce.getChild("arm2");
        shellLeft = body.getChild("shell_left"); shellRight = body.getChild("shell_right");
        wingLeft = body.getChild("wing_left"); wingRight = body.getChild("wing_right");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition head = bounce.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(78, 47).addBox(-6F, -1F, -8F, 12F, 2F, 1F, new CubeDeformation(0.0F))
				.texOffs(92, 55).addBox(-5F, -2F, -8F, 3F, 1F, 1F, new CubeDeformation(0.0F))
				.texOffs(130, 24).addBox(2F, -2F, -8F, 3F, 1F, 1F, new CubeDeformation(0.0F))
				.texOffs(100, 55).addBox(3F, -3F, -8F, 1F, 1F, 1F, new CubeDeformation(0.0F))
				.texOffs(122, 47).addBox(-4F, -3F, -8F, 1F, 1F, 1F, new CubeDeformation(0.0F))
				.texOffs(84, 95).addBox(-6F, -10F, -7F, 12F, 11F, 13F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -101F, -10F));
		head.addOrReplaceChild("head_r1", CubeListBuilder.create().texOffs(150, 181).addBox(-3.0F, -22F, -10F, 6.0F, 20F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.025F, -10F, 1F, 0.3491F, 0.0F, 0.0F));
		head.addOrReplaceChild("head_r2", CubeListBuilder.create().texOffs(182, 86).addBox(-2.0F, -16.0F, -10F, 5.0F, 14.0F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.525F, -23.5F, -6F, -0.1309F, 0.0F, 0.0F));
		head.addOrReplaceChild("head_r3", CubeListBuilder.create().texOffs(198, 39).addBox(-2.0F, -11.0F, -6F, 3.0F, 5.0F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.475F, -24.5F, -13F, -0.6109F, 0.0F, 0.0F));
		head.addOrReplaceChild("head_r4", CubeListBuilder.create().texOffs(188, 194).addBox(-2.0F, -11.0F, -5F, 3.0F, 5.0F, 5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.475F, -5.5F, -9F, -0.1309F, 0.0F, 0.0F));
		head.addOrReplaceChild("head_r5", CubeListBuilder.create().texOffs(170, 181).addBox(-3F, -7F, -10.0F, 6F, 5F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -5F, 1.6F, 0.1745F, 0.0F, 0.0F));
		PartDefinition bone = head.addOrReplaceChild("bone", CubeListBuilder.create()
				.texOffs(134, 110).addBox(7.9F, 3.0F, -13.525F, 4F, 4.0F, 4F, new CubeDeformation(0.0F))
				.texOffs(150, 110).addBox(23.9F, 3.0F, -13.525F, 4F, 4.0F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-17.9F, -12.9F, 6.525F, 0.1309F, 0.0F, 0.0F));
		bone.addOrReplaceChild("bone_r1", CubeListBuilder.create().texOffs(140, 41).addBox(2.0F, -5.0F, -13.0F, 4.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.1345F));
		bone.addOrReplaceChild("bone_r2", CubeListBuilder.create().texOffs(78, 50).addBox(2.0F, -5.0F, -13.0F, 4.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.7F, 5.1F, -0.025F, 0.0F, 0.0F, 0.5672F));
		bone.addOrReplaceChild("bone_r3", CubeListBuilder.create().texOffs(88, 24).addBox(-6.0F, -5.0F, -13.0F, 4.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(34.1F, 5.1F, -0.025F, 0.0F, 0.0F, -0.5672F));
		bone.addOrReplaceChild("bone_r4", CubeListBuilder.create().texOffs(142, 19).addBox(-6.0F, -5.0F, -13.0F, 4.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(35.8F, 0.0F, 0.0F, 0.0F, 0.0F, -1.1345F));
		PartDefinition bone2 = head.addOrReplaceChild("bone2", CubeListBuilder.create()
				.texOffs(0, 198).addBox(-6F, 1.0F, -14F, 4F, 4.0F, 4F, new CubeDeformation(0.0F))
				.texOffs(182, 172).addBox(-22F, 1.0F, -14F, 4F, 4.0F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(12F, -2.3F, 8F, -0.1745F, 0.0F, 0.0F));
		bone2.addOrReplaceChild("bone2_r1", CubeListBuilder.create().texOffs(116, 24).addBox(-6.0F, 2.0F, -13.0F, 4.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.2F, 2.9F, -0.5F, 0.0F, 0.0F, 0.5672F));
		bone2.addOrReplaceChild("bone2_r2", CubeListBuilder.create().texOffs(156, 19).addBox(-6.0F, 3.0F, -13.0F, 4.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5.9F, 8.0F, -0.475F, 0.0F, 0.0F, 1.1345F));
		bone2.addOrReplaceChild("bone2_r3", CubeListBuilder.create().texOffs(102, 24).addBox(2.0F, 2.0F, -13.0F, 4.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-28.2F, 2.9F, -0.5F, 0.0F, 0.0F, -0.5672F));
		bone2.addOrReplaceChild("bone2_r4", CubeListBuilder.create().texOffs(154, 41).addBox(2.0F, 3.0F, -13.0F, 4.0F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-29.9F, 8.0F, -0.475F, 0.0F, 0.0F, -1.1345F));
		PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.4F, -64F, 2F));
		body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-13.0F, -11F, -13F, 25.0F, 11F, 19F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -30F, 1F, 0.3054F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r2", CubeListBuilder.create().texOffs(0, 30).addBox(-12.0F, -11F, -13F, 23.0F, 11F, 16F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.2F, -20F, 4F, 0.1309F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r3", CubeListBuilder.create().texOffs(88, 0).addBox(-7.0F, -11.0F, -11.0F, 14.0F, 11.0F, 13.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.3F, -9.2F, 2.7F, -0.0436F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r4", CubeListBuilder.create().texOffs(128, 74).addBox(-5.0F, -11.0F, -11.0F, 10.0F, 6.0F, 13.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.3F, 1.8F, 2.7F, -0.0436F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r5", CubeListBuilder.create().texOffs(78, 30).addBox(-9.0F, -11.0F, -11.0F, 18.0F, 4.0F, 13.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.3F, 7.8F, 2.7F, -0.0436F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r6", CubeListBuilder.create().texOffs(142, 0).addBox(-9.0F, -14.0F, -11.0F, 10.0F, 6.0F, 13.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-14.2F, 7.5F, 2.6F, -0.0378F, 0.0218F, 0.5232F));
		body.addOrReplaceChild("body_r7", CubeListBuilder.create().texOffs(130, 143).addBox(-1.0F, -14.0F, -11.0F, 10.0F, 6.0F, 13.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(13.4F, 7.5F, 2.6F, -0.0378F, -0.0218F, -0.5232F));
		PartDefinition leg = bounce.addOrReplaceChild("leg", CubeListBuilder.create()
				.texOffs(48, 146).addBox(-4.0696F, -2.0734F, -7F, 10.0F, 5.0F, 13F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8F, -63F, 1F, 0.0F, 0.0F, 0.2182F));
		PartDefinition coxa = leg.addOrReplaceChild("coxa", CubeListBuilder.create()
				.texOffs(0, 57).addBox(-6.0F, -11.3F, -16.0F, 16.0F, 22.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(134, 93).addBox(-4.0F, 10.7F, -16.0F, 12.0F, 5.0F, 12.0F, new CubeDeformation(0.0F))
				.texOffs(174, 41).addBox(0.025F, 25.7F, -9.0F, 5.0F, 21.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(94, 162).addBox(-0.975F, 46.7F, -14.0F, 7.0F, 4.0F, 15.0F, new CubeDeformation(0.0F))
				.texOffs(104, 47).addBox(-2.975F, 45.7F, -17.0F, 4.0F, 5.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(44, 191).addBox(4.025F, 45.7F, -17.0F, 4.0F, 5.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(92, 50).addBox(-2.975F, 47.7F, -19.0F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(170, 19).addBox(4.025F, 47.7F, -19.0F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(182, 160).addBox(-2.0F, 8.7F, -19.0F, 8.0F, 9.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.0046F, 12.4195F, 7.1F, 0.0F, 0.0F, -0.2182F));
		coxa.addOrReplaceChild("coxa_r1", CubeListBuilder.create().texOffs(0, 171).addBox(-1.0F, -6.0F, -14.0F, 7.0F, 20.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 15.7F, -2.0F, 0.4363F, 0.0F, 0.0F));
		PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
				.texOffs(0, 153).addBox(-2.7851F, -2.4003F, -15F, 10.0F, 5.0F, 13F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(5F, -62F, 9F, 0.0F, 0.0F, -0.2182F));
		PartDefinition coxa2 = leg2.addOrReplaceChild("coxa2", CubeListBuilder.create()
				.texOffs(64, 57).addBox(-10.0F, -11.3F, -16.0F, 16.0F, 22.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(140, 24).addBox(-8.0F, 10.7F, -16.0F, 12.0F, 5.0F, 12.0F, new CubeDeformation(0.0F))
				.texOffs(178, 110).addBox(-5.025F, 25.7F, -9.0F, 5.0F, 21.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(138, 162).addBox(-6.025F, 46.7F, -14.0F, 7.0F, 4.0F, 15.0F, new CubeDeformation(0.0F))
				.texOffs(170, 194).addBox(-1.025F, 45.7F, -17.0F, 4.0F, 5.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(188, 29).addBox(-8.025F, 45.7F, -17.0F, 4.0F, 5.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(178, 138).addBox(-1.025F, 47.7F, -19.0F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(166, 110).addBox(-8.025F, 47.7F, -19.0F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(188, 0).addBox(-6.0F, 8.7F, -19.0F, 8.0F, 9.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.15F, 12.0926F, -0.9F, 0.0F, 0.0F, 0.2182F));
		coxa2.addOrReplaceChild("coxa2_r1", CubeListBuilder.create().texOffs(46, 164).addBox(-6.0F, -6.0F, -14.0F, 7.0F, 20.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 15.7F, -2.0F, 0.4363F, 0.0F, 0.0F));
		PartDefinition arm = bounce.addOrReplaceChild("arm", CubeListBuilder.create()
				.texOffs(48, 129).addBox(-8.7519F, -4.6034F, -5F, 9.0F, 7.0F, 9F, new CubeDeformation(0.0F))
				.texOffs(84, 119).addBox(-10.7519F, 2.3966F, -6F, 12.0F, 16.0F, 11F, new CubeDeformation(0.0F))
				.texOffs(174, 69).addBox(-8.7519F, 18.3966F, -4F, 8.0F, 10.0F, 7F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-13F, -95F, -1F, 0.0F, 0.0F, 0.2182F));
		arm.addOrReplaceChild("arm_r1", CubeListBuilder.create().texOffs(74, 181).addBox(-3.0F, -11.0F, -10.0F, 8.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.7519F, 38.1966F, 5.75F, 0.0F, 0.0F, -0.2182F));
		arm.addOrReplaceChild("arm_r2", CubeListBuilder.create().texOffs(0, 95).addBox(-5.0F, -11.0F, -11.0F, 11.0F, 24.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.2519F, 47.5966F, 5.05F, 0.0F, 0.0F, -0.2182F));
		arm.addOrReplaceChild("arm_r3", CubeListBuilder.create().texOffs(28, 171).addBox(4.0F, -11.0F, -9.0F, 2.0F, 22.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.2519F, 60.5966F, 5.05F, 0.0F, 0.0F, -0.2182F));
		arm.addOrReplaceChild("arm_r4", CubeListBuilder.create().texOffs(74, 164).addBox(4.0F, 11.0F, -8.0F, 2.0F, 13.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.2519F, 60.5966F, 5.05F, 0.0F, 0.0F, -0.2182F));
		arm.addOrReplaceChild("arm_r5", CubeListBuilder.create().texOffs(86, 164).addBox(4.0F, 24.0F, -7.0F, 2.0F, 10.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.2519F, 60.5966F, 5.05F, 0.0F, 0.0F, -0.2182F));
		arm.addOrReplaceChild("arm_r6", CubeListBuilder.create().texOffs(0, 129).addBox(-6.0F, -11.0F, -12.0F, 13.0F, 13.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(6.3481F, 69.5966F, 5.575F, 0.0F, 0.0F, -0.3927F));
		PartDefinition arm2 = bounce.addOrReplaceChild("arm2", CubeListBuilder.create()
				.texOffs(48, 129).mirror().addBox(-0.2481F, -4.6034F, -5F, 9.0F, 7.0F, 9F, new CubeDeformation(0.0F)).mirror(false)
				.texOffs(84, 119).mirror().addBox(-1.2481F, 2.3966F, -6F, 12.0F, 16.0F, 11F, new CubeDeformation(0.0F)).mirror(false)
				.texOffs(174, 69).mirror().addBox(0.7519F, 18.3966F, -4F, 8.0F, 10.0F, 7F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(13F, -95F, -1F, 0.0F, 0.0F, -0.2182F));
		arm2.addOrReplaceChild("arm2_r1", CubeListBuilder.create().texOffs(74, 181).mirror().addBox(-5.0F, -11.0F, -10.0F, 8.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(3.7519F, 38.1966F, 5.75F, 0.0F, 0.0F, 0.2182F));
		arm2.addOrReplaceChild("arm2_r2", CubeListBuilder.create().texOffs(0, 95).mirror().addBox(-6.0F, -11.0F, -11.0F, 11.0F, 24.0F, 10.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(1.2519F, 47.5966F, 5.05F, 0.0F, 0.0F, 0.2182F));
		arm2.addOrReplaceChild("arm2_r3", CubeListBuilder.create().texOffs(28, 171).mirror().addBox(-6.0F, -11.0F, -9.0F, 2.0F, 22.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(9.2519F, 60.5966F, 5.05F, 0.0F, 0.0F, 0.2182F));
		arm2.addOrReplaceChild("arm2_r4", CubeListBuilder.create().texOffs(74, 164).mirror().addBox(-6.0F, 11.0F, -8.0F, 2.0F, 13.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(9.2519F, 60.5966F, 5.05F, 0.0F, 0.0F, 0.2182F));
		arm2.addOrReplaceChild("arm2_r5", CubeListBuilder.create().texOffs(86, 164).mirror().addBox(-6.0F, 24.0F, -7.0F, 2.0F, 10.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(9.2519F, 60.5966F, 5.05F, 0.0F, 0.0F, 0.2182F));
		arm2.addOrReplaceChild("arm2_r6", CubeListBuilder.create().texOffs(0, 129).mirror().addBox(-7.0F, -11.0F, -12.0F, 13.0F, 13.0F, 11.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(-6.3481F, 69.5966F, 5.575F, 0.0F, 0.0F, 0.3927F));
        // Beetle wings (texture rows 216+, free in the original skin): hard cases over the back and membranes folded inside them.
        body.addOrReplaceChild("shell_left", CubeListBuilder.create().texOffs(0, 216).addBox(0.0F, 0.0F, 0.0F, 12.0F, 34.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(1.1F, -40.0F, 6.5F));
        body.addOrReplaceChild("shell_right", CubeListBuilder.create().texOffs(32, 216).addBox(-12.0F, 0.0F, 0.0F, 12.0F, 34.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-1.9F, -40.0F, 6.5F));
        body.addOrReplaceChild("wing_left", CubeListBuilder.create().texOffs(64, 216).addBox(0.5F, 1.0F, 1.5F, 11.0F, 32.0F, 0.0F, new CubeDeformation(0.0F)),
                PartPose.offset(1.1F, -40.0F, 6.5F));
        body.addOrReplaceChild("wing_right", CubeListBuilder.create().texOffs(96, 216).addBox(-11.5F, 1.0F, 1.5F, 11.0F, 32.0F, 0.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-1.9F, -40.0F, 6.5F));
        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override public ModelPart root() { return root; }

    private static float window(float t, float start, float end, float ease) {
        if (t <= start || t >= end) return 0;
        return Math.min(1, Math.min((t - start) / ease, (end - t) / ease));
    }
    private static float seconds(net.minecraft.world.entity.AnimationState state, float age) {
        state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F;
    }

    @Override public void setupAnim(MegahornEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float partial = Mth.frac(age);
        float fly = Mth.lerp(partial, entity.flyBlendO, entity.flyBlend);
        if (entity.dodgeAnimation.isStarted() && entity.shownDodge == MegahornEntity.DODGE_UP)   // the wings snap open for the upward dodge
            fly = Math.max(fly, Mth.sin(Mth.clamp(seconds(entity.dodgeAnimation, age) / 0.6F, 0, 1) * Mth.PI));
        float walk = amount * (1 - fly), still = Math.max(0, 1 - amount - fly);
        float gait = swing * 0.6662F;
        // A heavy two-legged stride, the long arms swinging against the legs.
        leg.xRot += Mth.cos(gait) * 0.7F * walk; leg2.xRot -= Mth.cos(gait) * 0.7F * walk;
        coxa.xRot += Math.max(0, -Mth.sin(gait)) * 0.5F * walk; coxa2.xRot += Math.max(0, Mth.sin(gait)) * 0.5F * walk;
        arm.xRot -= Mth.cos(gait) * 0.45F * walk; arm2.xRot += Mth.cos(gait) * 0.45F * walk;
        bounce.y -= Math.abs(Mth.cos(gait)) * 2F * walk;
        // Idle: slow breathing and the arms hanging, swaying a little.
        body.yScale = 1 + Mth.sin(age * 0.09F) * 0.02F * still;
        arm.zRot += Mth.sin(age * 0.07F) * 0.04F; arm2.zRot -= Mth.sin(age * 0.07F) * 0.04F;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.8F;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.6F + Mth.sin(age * 0.05F) * 0.04F * still;
        // Flight: wing cases open, membranes beating fast, legs trailing and the body pitched forward, bobbing.
        float flap = Mth.sin(age * 2.6F);
        shellLeft.zRot -= 0.55F * fly; shellRight.zRot += 0.55F * fly;
        shellLeft.yRot -= 0.4F * fly; shellRight.yRot += 0.4F * fly;
        shellLeft.xRot -= 0.2F * fly; shellRight.xRot -= 0.2F * fly;
        wingLeft.zRot -= (1.25F + flap * 0.45F) * fly; wingRight.zRot += (1.25F + flap * 0.45F) * fly;
        wingLeft.yRot -= 0.55F * fly; wingRight.yRot += 0.55F * fly;
        wingLeft.z += 1.5F * fly; wingRight.z += 1.5F * fly;
        leg.xRot += 0.4F * fly; leg2.xRot += 0.25F * fly; coxa.xRot += 0.35F * fly; coxa2.xRot += 0.45F * fly;
        arm.xRot -= 0.3F * fly; arm2.xRot -= 0.3F * fly;
        bounce.xRot += 0.28F * fly; bounce.y += Mth.sin(age * 0.3F) * 1.5F * fly;

        if (entity.attackAnimation.isStarted()) {   // both fists hammered down
            float t = seconds(entity.attackAnimation, age) / 0.7F;
            if (t >= 1) entity.attackAnimation.stop();
            else {
                float raise = t < 0.45F ? t / 0.45F : Math.max(0, 1 - (t - 0.45F) / 0.55F);
                float slam = t < 0.45F ? 0 : Mth.sin((t - 0.45F) / 0.55F * Mth.PI);
                arm.xRot += -2.4F * raise + 0.6F * slam; arm2.xRot += -2.4F * raise + 0.6F * slam;
                head.xRot += 0.3F * slam; bounce.xRot += 0.12F * slam;
            }
        }
        if (entity.castAnimation.isStarted()) {
            float t = seconds(entity.castAnimation, age);
            int cast = entity.shownCast;
            if (cast == MegahornEntity.POISON) {   // head thrown back, then thrust forward to blow the cloud out of the nose spike
                float back = window(t, 0, MegahornEntity.POISON_FIRE / 20F + 0.05F, 0.2F), thrust = window(t, MegahornEntity.POISON_FIRE / 20F - 0.05F, MegahornEntity.POISON_CAST / 20F, 0.1F);
                head.xRot += -0.45F * back + 0.55F * thrust; head.z += 2 * back - 3 * thrust;
                bounce.xRot += -0.08F * back + 0.15F * thrust;
                body.xScale += 0.04F * back; body.zScale += 0.04F * back;
            } else {   // the firing arm(s) aimed straight ahead, jolting back as the fist leaves
                float aim = window(t, 0, MegahornEntity.MISSILE_CAST / 20F, 0.15F), recoil = window(t, MegahornEntity.MISSILE_FIRE / 20F, MegahornEntity.MISSILE_FIRE / 20F + 0.3F, 0.06F);
                for (ModelPart firing : cast == MegahornEntity.MISSILE_BOTH ? new ModelPart[]{arm, arm2} : new ModelPart[]{cast == MegahornEntity.MISSILE_RIGHT ? arm : arm2}) {
                    firing.xRot += -1.55F * aim + 0.45F * recoil;
                    firing.zRot += (firing == arm ? -0.18F : 0.18F) * aim;
                }
                bounce.xRot -= 0.06F * recoil;
            }
        }
        if (entity.dodgeAnimation.isStarted()) {
            float t = seconds(entity.dodgeAnimation, age) / (MegahornEntity.DODGE_TICKS / 20F);
            if (t >= 1.3F) entity.dodgeAnimation.stop();
            else {
                float w = Mth.sin(Mth.clamp(t, 0, 1) * Mth.PI);
                if (entity.shownDodge == MegahornEntity.DODGE_UP) {   // legs tucked up as it shoots skyward
                    leg.xRot -= 0.6F * w; leg2.xRot -= 0.6F * w; coxa.xRot += 0.9F * w; coxa2.xRot += 0.9F * w;
                } else {   // a sidestep: leaning into it, the far leg kicking out, arms up to shield the head
                    float side = entity.shownDodge == MegahornEntity.DODGE_LEFT ? 1 : -1;
                    bounce.zRot += 0.35F * side * w;
                    (side > 0 ? leg2 : leg).zRot += 0.35F * side * w;
                    arm.xRot -= 0.8F * w; arm2.xRot -= 0.8F * w;
                    head.yRot -= 0.4F * side * w;
                }
            }
        }
        HurtReaction.recoil(this, entity, age);
    }
}
