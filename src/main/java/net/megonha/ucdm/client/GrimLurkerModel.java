package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.GrimLurkerEntity;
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
 * Grim Lurker (Blockbench export inside a ground "bounce" pivot), animated in code: four spindly legs scuttle in
 * diagonal pairs (lifted on each step, faster while climbing), the mantis arms twitch and swipe down on a bite, the
 * long neck sways, and the head rears back and lunges when it spits venom.
 */
public class GrimLurkerModel extends HierarchicalModel<GrimLurkerEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "grim_lurker"), "main");
    private static final float SPIT_SECONDS = 1.0F;
    private final ModelPart root, bounce, head, body, arm1, arm2, leg1, leg2, leg3, leg4;

    public GrimLurkerModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        head = bounce.getChild("head"); body = bounce.getChild("body");
        arm1 = bounce.getChild("arm1"); arm2 = bounce.getChild("arm2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");
        leg3 = bounce.getChild("leg3"); leg4 = bounce.getChild("leg4");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
		PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition head = bounce.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(60, 90).addBox(-6.0F, -12.0F, -10.0F, 12.0F, 12.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(76, 118).addBox(3.0F, -16.0F, -2.0F, 8.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(92, 76).addBox(7.0F, -12.0F, -2.0F, 12.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(92, 82).addBox(-19.0F, -12.0F, -2.0F, 12.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(0, 120).addBox(-11.0F, -16.0F, -2.0F, 8.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(108, 0).addBox(-4.0F, -8.0F, -20.0F, 8.0F, 7.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(124, 84).addBox(-4.0F, -1.0F, -13.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(92, 88).addBox(-4.0F, -1.0F, -18.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(56, 120).addBox(-1.5F, -1.0F, -20.0F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(96, 88).addBox(-4.0F, -1.0F, -15.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(100, 88).addBox(-4.0F, -1.0F, -12.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(128, 84).addBox(-4.0F, -1.0F, -16.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(40, 130).addBox(-4.0F, -1.0F, -19.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(56, 125).addBox(0.5F, -1.0F, -20.0F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(56, 130).addBox(3.0F, -1.0F, -19.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(104, 88).addBox(3.0F, -1.0F, -18.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(132, 84).addBox(3.0F, -1.0F, -16.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(108, 88).addBox(3.0F, -1.0F, -15.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(40, 134).addBox(3.0F, -1.0F, -13.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(112, 88).addBox(3.0F, -1.0F, -12.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -42.0F, -24.0F));
		PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 48).addBox(-8.0F, -26.0F, -14.0F, 16.0F, 12.0F, 30.0F, new CubeDeformation(0.0F))
				.texOffs(0, 0).addBox(-12.0F, -32.0F, 16.0F, 24.0F, 18.0F, 30.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(0, 90).addBox(-6.0F, -13.0F, -37.2F, 12.0F, 12.0F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(92, 48).addBox(-4.0F, -10.0F, -7.0F, 8.0F, 10.0F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -37.6181F, -27.7186F, -1.309F, 0.0F, 0.0F));
		PartDefinition arm1 = bounce.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-8.0F, -24.0F, -10.0F));
		arm1.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(108, 17).addBox(0.0F, -0.5F, -15.5F, 4.0F, 4.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 0.5F, -1.5F, 0.9541F, 0.2351F, 0.3175F));
		arm1.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(116, 112).addBox(0.0F, -0.5F, -3.5F, 5.0F, 5.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 0.5F, -1.5F, 0.9541F, 0.2351F, 0.3175F));
		arm1.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(44, 120).addBox(0.6F, -12.5F, -15.5F, 3.0F, 12.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 0.5F, -1.5F, 0.9541F, 0.2351F, 0.3175F));
		arm1.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(108, 41).addBox(-1.0933F, -1.2196F, -3.8764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.9958F, 2.7004F, -19.928F, 0.9541F, 0.2351F, 0.2739F));
		arm1.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(0, 128).addBox(-1.1183F, -2.5196F, -9.0764F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.9958F, 2.7004F, -19.928F, 1.3468F, 0.2351F, 0.2739F));
		arm1.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(120, 41).addBox(-1.1183F, -2.5196F, -7.0764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.9958F, 2.7004F, -18.928F, 1.3468F, 0.2351F, 0.3175F));
		arm1.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(116, 133).addBox(-1.0933F, -1.2196F, -3.8764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-5.9958F, 2.7004F, -18.928F, 0.9541F, 0.2351F, 0.3175F));
		arm1.addOrReplaceChild("cube_r10", CubeListBuilder.create().texOffs(128, 133).addBox(-1.0933F, -1.2196F, -3.8764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.9958F, 3.8004F, -19.228F, 0.9541F, 0.2351F, 0.2302F));
		arm1.addOrReplaceChild("cube_r11", CubeListBuilder.create().texOffs(132, 41).addBox(-1.1183F, -2.5196F, -7.0764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.9958F, 3.8004F, -19.228F, 1.3468F, 0.2351F, 0.2302F));
		PartDefinition arm2 = bounce.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(8.0F, -24.0F, -10.0F));
		arm2.addOrReplaceChild("cube_r12", CubeListBuilder.create().texOffs(108, 17).mirror().addBox(-4.0F, -0.5F, -15.5F, 4.0F, 4.0F, 12.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(1.0F, 0.5F, -1.5F, 0.9541F, -0.2351F, -0.3175F));
		arm2.addOrReplaceChild("cube_r13", CubeListBuilder.create().texOffs(116, 112).mirror().addBox(-5.0F, -0.5F, -3.5F, 5.0F, 5.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(1.0F, 0.5F, -1.5F, 0.9541F, -0.2351F, -0.3175F));
		arm2.addOrReplaceChild("cube_r14", CubeListBuilder.create().texOffs(44, 120).mirror().addBox(-3.6F, -12.5F, -15.5F, 3.0F, 12.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(1.0F, 0.5F, -1.5F, 0.9541F, -0.2351F, -0.3175F));
		arm2.addOrReplaceChild("cube_r15", CubeListBuilder.create().texOffs(108, 41).mirror().addBox(-0.9067F, -1.2196F, -3.8764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(3.9958F, 2.7004F, -19.928F, 0.9541F, -0.2351F, -0.2739F));
		arm2.addOrReplaceChild("cube_r16", CubeListBuilder.create().texOffs(0, 128).mirror().addBox(-0.8817F, -2.5196F, -9.0764F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(3.9958F, 2.7004F, -19.928F, 1.3468F, -0.2351F, -0.2739F));
		arm2.addOrReplaceChild("cube_r17", CubeListBuilder.create().texOffs(120, 41).mirror().addBox(-0.8817F, -2.5196F, -7.0764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(5.9958F, 2.7004F, -18.928F, 1.3468F, -0.2351F, -0.3175F));
		arm2.addOrReplaceChild("cube_r18", CubeListBuilder.create().texOffs(116, 133).mirror().addBox(-0.9067F, -1.2196F, -3.8764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(5.9958F, 2.7004F, -18.928F, 0.9541F, -0.2351F, -0.3175F));
		arm2.addOrReplaceChild("cube_r19", CubeListBuilder.create().texOffs(128, 133).mirror().addBox(-0.9067F, -1.2196F, -3.8764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(1.9958F, 3.8004F, -19.228F, 0.9541F, -0.2351F, -0.2302F));
		arm2.addOrReplaceChild("cube_r20", CubeListBuilder.create().texOffs(132, 41).mirror().addBox(-0.8817F, -2.5196F, -7.0764F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(1.9958F, 3.8004F, -19.228F, 1.3468F, -0.2351F, -0.2302F));
		PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
				.texOffs(76, 126).addBox(-9.7F, 1.2F, -1.975F, 7.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8.0F, -22.0F, 0.0F, 0.0F, -0.3491F, 0.0F));
		leg1.addOrReplaceChild("cube_r21", CubeListBuilder.create().texOffs(56, 134).addBox(-2.185F, 18.4641F, -0.6F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-15.0F, -1.4F, -0.8F, -0.2618F, 0.0F, 0.1745F));
		leg1.addOrReplaceChild("cube_r22", CubeListBuilder.create().texOffs(16, 130).addBox(-2.685F, 12.4641F, -1.1F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-15.0F, -1.4F, -0.8F, -0.2618F, 0.0F, 0.1745F));
		leg1.addOrReplaceChild("cube_r23", CubeListBuilder.create().texOffs(100, 118).addBox(-3.185F, 0.4641F, -1.6F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-15.0F, -1.4F, -0.8F, -0.2618F, 0.0F, 0.1745F));
		leg1.addOrReplaceChild("cube_r24", CubeListBuilder.create().texOffs(116, 123).addBox(-3.585F, -4.5359F, -2.0F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-15.0F, -1.4F, -0.8F, -0.2618F, 0.0F, 0.1745F));
		leg1.addOrReplaceChild("cube_r25", CubeListBuilder.create().texOffs(108, 33).addBox(-6.0F, -3.0F, -1.0F, 10.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-11.8F, 1.6F, -1.0F, 0.0F, 0.0F, 0.7854F));
		leg1.addOrReplaceChild("cube_r26", CubeListBuilder.create().texOffs(116, 96).addBox(-2.0F, -3.0F, -1.0F, 9.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, 3.0F, -1.0F, 0.0F, 0.0F, -0.6109F));
		PartDefinition leg3 = bounce.addOrReplaceChild("leg3", CubeListBuilder.create()
				.texOffs(76, 126).mirror().addBox(2.7F, 1.2F, -1.975F, 7.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(8.0F, -22.0F, 0.0F, 0.0F, 0.3491F, 0.0F));
		leg3.addOrReplaceChild("cube_r27", CubeListBuilder.create().texOffs(56, 134).mirror().addBox(0.185F, 18.4641F, -0.6F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(15.0F, -1.4F, -0.8F, -0.2618F, 0.0F, -0.1745F));
		leg3.addOrReplaceChild("cube_r28", CubeListBuilder.create().texOffs(16, 130).mirror().addBox(-0.315F, 12.4641F, -1.1F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(15.0F, -1.4F, -0.8F, -0.2618F, 0.0F, -0.1745F));
		leg3.addOrReplaceChild("cube_r29", CubeListBuilder.create().texOffs(100, 118).mirror().addBox(-0.815F, 0.4641F, -1.6F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(15.0F, -1.4F, -0.8F, -0.2618F, 0.0F, -0.1745F));
		leg3.addOrReplaceChild("cube_r30", CubeListBuilder.create().texOffs(116, 123).mirror().addBox(-1.415F, -4.5359F, -2.0F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(15.0F, -1.4F, -0.8F, -0.2618F, 0.0F, -0.1745F));
		leg3.addOrReplaceChild("cube_r31", CubeListBuilder.create().texOffs(108, 33).mirror().addBox(-4.0F, -3.0F, -1.0F, 10.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(11.8F, 1.6F, -1.0F, 0.0F, 0.0F, -0.7854F));
		leg3.addOrReplaceChild("cube_r32", CubeListBuilder.create().texOffs(116, 96).mirror().addBox(-7.0F, -3.0F, -1.0F, 9.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(2.0F, 3.0F, -1.0F, 0.0F, 0.0F, 0.6109F));
		PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
				.texOffs(124, 76).addBox(-9.3059F, 1.2F, -1.6029F, 7.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-8.0F, -22.0F, 7.0F, 0.0F, 0.3491F, 0.0F));
		leg2.addOrReplaceChild("cube_r33", CubeListBuilder.create().texOffs(64, 134).addBox(-2.185F, 18.4641F, -1.4F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-14.6059F, -1.4F, 1.2221F, 0.2618F, 0.0F, 0.1745F));
		leg2.addOrReplaceChild("cube_r34", CubeListBuilder.create().texOffs(28, 130).addBox(-2.685F, 12.4641F, -1.9F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-14.6059F, -1.4F, 1.2221F, 0.2618F, 0.0F, 0.1745F));
		leg2.addOrReplaceChild("cube_r35", CubeListBuilder.create().texOffs(60, 118).addBox(-3.185F, 0.4641F, -2.4F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-14.6059F, -1.4F, 1.2221F, 0.2618F, 0.0F, 0.1745F));
		leg2.addOrReplaceChild("cube_r36", CubeListBuilder.create().texOffs(24, 120).addBox(-3.585F, -4.5359F, -3.0F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-14.6059F, -1.4F, 1.2221F, 0.2618F, 0.0F, 0.1745F));
		leg2.addOrReplaceChild("cube_r37", CubeListBuilder.create().texOffs(116, 88).addBox(-6.0F, -3.0F, -3.0F, 10.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-11.4059F, 1.6F, 1.4222F, 0.0F, 0.0F, 0.7854F));
		leg2.addOrReplaceChild("cube_r38", CubeListBuilder.create().texOffs(116, 104).addBox(-2.0F, -3.0F, -3.0F, 9.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.6059F, 3.0F, 1.4222F, 0.0F, 0.0F, -0.6109F));
		PartDefinition leg4 = bounce.addOrReplaceChild("leg4", CubeListBuilder.create()
				.texOffs(124, 76).mirror().addBox(2.3059F, 1.2F, -1.6029F, 7.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(8.0F, -22.0F, 7.0F, 0.0F, -0.3491F, 0.0F));
		leg4.addOrReplaceChild("cube_r39", CubeListBuilder.create().texOffs(64, 134).mirror().addBox(0.185F, 18.4641F, -1.4F, 2.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(14.6059F, -1.4F, 1.2221F, 0.2618F, 0.0F, -0.1745F));
		leg4.addOrReplaceChild("cube_r40", CubeListBuilder.create().texOffs(28, 130).mirror().addBox(-0.315F, 12.4641F, -1.9F, 3.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(14.6059F, -1.4F, 1.2221F, 0.2618F, 0.0F, -0.1745F));
		leg4.addOrReplaceChild("cube_r41", CubeListBuilder.create().texOffs(60, 118).mirror().addBox(-0.815F, 0.4641F, -2.4F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(14.6059F, -1.4F, 1.2221F, 0.2618F, 0.0F, -0.1745F));
		leg4.addOrReplaceChild("cube_r42", CubeListBuilder.create().texOffs(24, 120).mirror().addBox(-1.415F, -4.5359F, -3.0F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(14.6059F, -1.4F, 1.2221F, 0.2618F, 0.0F, -0.1745F));
		leg4.addOrReplaceChild("cube_r43", CubeListBuilder.create().texOffs(116, 88).mirror().addBox(-4.0F, -3.0F, -3.0F, 10.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(11.4059F, 1.6F, 1.4222F, 0.0F, 0.0F, -0.7854F));
		leg4.addOrReplaceChild("cube_r44", CubeListBuilder.create().texOffs(116, 104).mirror().addBox(-7.0F, -3.0F, -3.0F, 9.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)).mirror(false), PartPose.offsetAndRotation(1.6059F, 3.0F, 1.4222F, 0.0F, 0.0F, 0.6109F));
        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override public ModelPart root() { return root; }

    /** Legs on the model's -x side (leg1, leg2) lift with +zRot and swing back with +yRot; the other side is mirrored. */
    private static void stride(ModelPart leg, float phase, float amount, boolean minusX) {
        float side = minusX ? 1 : -1;
        leg.yRot += Mth.sin(phase) * 0.38F * amount * side;
        leg.zRot += Math.max(0, Mth.cos(phase)) * 0.4F * amount * side;
    }

    @Override public void setupAnim(GrimLurkerEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float climb = Mth.lerp(Mth.frac(age), entity.climbBlendO, entity.climbBlend);
        float walk = amount * (1 - climb), still = Math.max(0, 1 - amount - climb);
        // Two independent gaits mixed by weight (never one phase rescaled, which would make the legs jump):
        // the walking stride follows limbSwing, the scramble up a wall runs on its own clock.
        float gait = swing * 0.7F, scramble = age * 0.45F;
        stride(leg1, gait, walk, true); stride(leg4, gait, walk, false);
        stride(leg3, gait + Mth.PI, walk, false); stride(leg2, gait + Mth.PI, walk, true);
        stride(leg1, scramble, 0.8F * climb, true); stride(leg4, scramble, 0.8F * climb, false);
        stride(leg3, scramble + Mth.PI, 0.8F * climb, false); stride(leg2, scramble + Mth.PI, 0.8F * climb, true);
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.4F * walk;
        bounce.zRot = Mth.sin(gait) * 0.04F * walk;
        bounce.xRot = -0.35F * climb;   // rearing up against the wall
        // Idle: the abdomen pulses, the neck sways like a cobra, the claws flex slowly.
        float pulse = Mth.sin(age * 0.1F) * 0.04F * still;
        body.yScale = 1 + pulse;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.8F + Mth.sin(age * 0.04F) * 0.12F * still;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.6F + Mth.sin(age * 0.07F) * 0.06F;
        head.z += Mth.sin(age * 0.04F) * 0.8F * still;
        float flex = Mth.sin(age * 0.11F) * 0.08F * still;
        arm1.xRot = Mth.sin(age * 0.08F) * 0.06F - flex + Mth.sin(gait) * 0.2F * walk;
        arm2.xRot = Mth.sin(age * 0.08F + 1) * 0.06F - flex - Mth.sin(gait) * 0.2F * walk;

        // Swipe: both claws raised high, then hammered down.
        float a = attackTime;
        if (a > 0) {
            float raise = a < 0.35F ? a / 0.35F : 1 - (a - 0.35F) / 0.65F;
            float slam = a < 0.35F ? 0 : Mth.sin((a - 0.35F) / 0.65F * Mth.PI);
            arm1.xRot += -0.9F * raise + 0.8F * slam; arm2.xRot += -0.9F * raise + 0.8F * slam;
            head.xRot += 0.3F * slam - 0.2F * raise;
            bounce.z -= 2.5F * slam;
        }
        // Spit: head reared back (anticipation) then thrust forward, the whole body following.
        if (entity.spitAnimation.isStarted()) {
            entity.spitAnimation.updateTime(age, 1);
            float t = entity.spitAnimation.getAccumulatedTime() / 1000F / SPIT_SECONDS;
            if (t >= 1) entity.spitAnimation.stop();
            else {
                float back = t < 0.6F ? Mth.sin(t / 0.6F * Mth.HALF_PI) : 0;
                float thrust = t < 0.6F ? 0 : Mth.sin((t - 0.6F) / 0.4F * Mth.PI);
                head.xRot += -0.45F * back + 0.4F * thrust;
                head.z += 3 * back - 5 * thrust;
                bounce.xRot += -0.08F * back + 0.08F * thrust;
                head.yScale = 1 + 0.12F * thrust; head.zScale = 1 + 0.12F * back;
            }
        }
        HurtReaction.recoil(this, entity, age);
    }
}
