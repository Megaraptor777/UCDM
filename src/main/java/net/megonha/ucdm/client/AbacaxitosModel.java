package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.AbacaxitosEntity;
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
 * Abacaxitos (Blockbench export inside a ground "bounce" pivot), animated in code: a penguin waddle with its stubby
 * limbs, a crown that sways and bristles when it is angry, and a head-butt that winds back before slamming forward.
 */
public class AbacaxitosModel extends HierarchicalModel<AbacaxitosEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "abacaxitos"), "main");
    private final ModelPart root, bounce, head, leg1, leg2, leafRight, leafLeft, leafFront, leafBack;

    public AbacaxitosModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        head = bounce.getChild("head");
        leg1 = bounce.getChild("leg1");
        leg2 = bounce.getChild("leg2");
        leafRight = head.getChild("cube_r1"); leafLeft = head.getChild("cube_r2");
        leafFront = head.getChild("cube_r3"); leafBack = head.getChild("cube_r4");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
		PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition head = bounce.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-7.0F, -17.0F, -7.0F, 14.0F, 12.0F, 14.0F, new CubeDeformation(0.0F))
				.texOffs(48, 56).addBox(-7.0F, -29.0F, -5.0F, 1.0F, 12.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(26, 50).addBox(6.0F, -29.0F, -5.0F, 1.0F, 12.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(0, 26).addBox(-6.0F, -29.0F, -6.0F, 12.0F, 12.0F, 12.0F, new CubeDeformation(0.0F))
				.texOffs(38, 40).addBox(-5.0F, -35.0F, -5.0F, 10.0F, 6.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(70, 48).addBox(-6.0F, -35.0F, -4.0F, 1.0F, 6.0F, 8.0F, new CubeDeformation(0.0F))
				.texOffs(70, 17).addBox(5.0F, -35.0F, -4.0F, 1.0F, 6.0F, 8.0F, new CubeDeformation(0.0F))
				.texOffs(0, 50).addBox(7.0F, -17.0F, -6.0F, 1.0F, 12.0F, 12.0F, new CubeDeformation(0.0F))
				.texOffs(44, 14).addBox(-8.0F, -17.0F, -6.0F, 1.0F, 12.0F, 12.0F, new CubeDeformation(0.0F))
				.texOffs(36, 26).addBox(-3.0F, -37.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(0, 34).addBox(-1.0F, -37.0F, 1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(70, 66).addBox(-1.0F, -50.0F, -1.0F, 2.0F, 15.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(6, 10).addBox(-1.0F, -37.0F, -3.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(0, 8).addBox(1.0F, -37.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(68, 44).addBox(-1.0F, -2.5F, -1.0F, 9.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.0F, -36.0F, 0.0F, 0.0F, 0.0F, -0.7854F));
		head.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(60, 62).addBox(-8.0F, -2.5F, -1.0F, 9.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, -36.0F, 0.0F, 0.0F, 0.0F, 0.7854F));
		head.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(55, 2).addBox(-1.0F, -1.0F, -6.0F, 2.0F, 2.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -38.0F, -4.0F, -0.7854F, 0.0F, 0.0F));
		head.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(42, 0).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -38.0F, 4.0F, 0.7854F, 0.0F, 0.0F));
		PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
				.texOffs(68, 32).addBox(-4.0F, -3.0F, -3.0F, 4.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(68, 0).addBox(-3.0F, 8.0F, -3.0F, 3.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(0, 26).addBox(-3.0F, 3.0F, 0.0F, 3.0F, 5.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-8.0F, -10.0F, 0.0F));
		PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
				.texOffs(58, 13).addBox(0.0F, -3.0F, -3.0F, 4.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(14, 50).addBox(0.0F, 8.0F, -3.0F, 3.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(0, 0).addBox(0.0F, 3.0F, 0.0F, 3.0F, 5.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(8.0F, -10.0F, 0.0F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    @Override public void setupAnim(AbacaxitosEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float still = 1 - amount, gait = swing * 0.75F;
        // Waddle: rock from foot to foot, a little hop on each step.
        float step = Math.abs(Mth.cos(gait)) * amount;
        bounce.zRot = Mth.sin(gait) * 0.16F * amount;
        bounce.y -= step * 1.2F;
        float breathe = Mth.sin(age * 0.09F) * 0.025F * still;
        float stretch = 1 + breathe + (step - 0.5F) * 0.08F * amount;
        bounce.yScale = stretch; bounce.xScale = bounce.zScale = 1 / Mth.sqrt(stretch);
        leg1.xRot = Mth.cos(gait) * 0.9F * amount; leg2.xRot = -Mth.cos(gait) * 0.9F * amount;
        leg1.zRot = -0.08F * still + Mth.sin(age * 0.09F) * 0.04F * still; leg2.zRot = -leg1.zRot;   // little arms at rest
        bounce.yRot = yaw * Mth.DEG_TO_RAD * 0.3F;

        // Crown: lazy sway, whipped around by the waddle, bristling straight up while angry.
        boolean angry = entity.isAggressive();
        float sway = Mth.sin(age * 0.11F) * 0.08F + Mth.sin(gait) * 0.15F * amount;
        float bristle = angry ? 0.3F + Mth.sin(age * 1.3F) * 0.06F : 0;
        leafRight.zRot += sway - bristle; leafLeft.zRot += sway + bristle;
        leafFront.xRot -= Mth.cos(age * 0.1F) * 0.07F + bristle; leafBack.xRot += Mth.cos(age * 0.1F) * 0.07F + bristle;
        if (angry) bounce.yRot += Mth.sin(age * 1.6F) * 0.05F;   // trembling with rage

        // Head-butt: lean back (anticipation), slam forward squashing, then settle.
        float a = attackTime;
        if (a > 0) {
            float lean = a < 0.3F ? -0.25F * (a / 0.3F) : Mth.sin((a - 0.3F) / 0.7F * Mth.PI) * 0.55F;
            bounce.xRot += lean;
            if (a > 0.45F && a < 0.75F) { bounce.yScale *= 0.9F; bounce.xScale *= 1.05F; bounce.zScale *= 1.05F; }
            leg1.xRot -= Mth.sin(a * Mth.PI) * 0.9F; leg2.xRot -= Mth.sin(a * Mth.PI) * 0.9F;
        }
        HurtReaction.recoil(this, entity, age);
    }
}
