package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.ArvorisEntity;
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
 * Arvoris: a leafy two-legged stalker with a long tail (model by the author).
 */
public class ArvorisModel extends HierarchicalModel<ArvorisEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "arvoris"), "main");
    final ModelPart root, head, body, tail, right_arm, left_arm, right_leg, left_leg;

    public ArvorisModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        body = root.getChild("body");
        tail = body.getChild("tail");
        right_arm = root.getChild("right_arm");
        left_arm = root.getChild("left_arm");
        right_leg = root.getChild("right_leg");
        left_leg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition root = meshdefinition.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(60, 0).addBox(-5.0F, -9.0F, -6.0F, 10.0F, 9.0F, 9.0F, new CubeDeformation(0.0F)).texOffs(74, 78).addBox(-4.0F, -7.0F, -15.0F, 8.0F, 6.0F, 9.0F, new CubeDeformation(0.0F)).texOffs(48, 58).addBox(-4.0F, -1.0F, -15.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(48, 62).addBox(-4.0F, -1.0F, -13.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(48, 66).addBox(-4.0F, -1.0F, -11.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(36, 81).addBox(-4.0F, -1.0F, -9.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(32, 84).addBox(4.0F, -1.0F, -9.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(34, 84).addBox(4.0F, -1.0F, -11.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(36, 85).addBox(4.0F, -1.0F, -13.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(32, 88).addBox(4.0F, -1.0F, -15.0F, 0.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(34, 88).addBox(2.0F, -1.0F, -15.0F, 1.0F, 3.0F, 0.0F, new CubeDeformation(0.0F)).texOffs(88, 74).addBox(-3.0F, -1.0F, -15.0F, 1.0F, 3.0F, 0.0F, new CubeDeformation(0.0F)).texOffs(32, 81).addBox(-1.0F, -1.0F, -15.0F, 2.0F, 3.0F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -11.0F, -12.0F, 0.0873F, 0.0F, 0.0F));
        head.addOrReplaceChild("head_r1", CubeListBuilder.create().texOffs(50, 55).addBox(-1.0F, -3.0F, -8.0F, 1.0F, 5.0F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.7988F, -8.0F, -2.8695F, 0.4363F, 0.1745F, 0.0F));
        head.addOrReplaceChild("head_r2", CubeListBuilder.create().texOffs(0, 58).addBox(0.0F, -3.0F, -8.0F, 1.0F, 5.0F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3.7988F, -8.0F, -2.8695F, 0.4363F, -0.1745F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 7.0F, 0.0F));
        body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(0, 30).addBox(-4.0F, -8.0F, -9.0F, 8.0F, 11.0F, 17.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 3.0F, 0.0F, -0.3491F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r2", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -15.0F, 7.0F, 7.0F, 23.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, -6.0F, -8.0F, -1.1781F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r3", CubeListBuilder.create().texOffs(50, 30).addBox(-4.0F, -8.0F, -14.0F, 7.0F, 9.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 10.0F, 16.0F, -0.3491F, 0.0F, 0.0F));
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0F, 7.0F, 18.0F));
        tail.addOrReplaceChild("tail_r1", CubeListBuilder.create().texOffs(38, 78).addBox(-4.0F, -7.0F, 2.0F, 6.0F, 7.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 3.0F, -2.0F, -0.3491F, 0.0F, 0.0F));
        PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-4.0F, 6.0F, -6.0F));
        right_arm.addOrReplaceChild("right_arm_r1", CubeListBuilder.create().texOffs(96, 30).addBox(-1.0F, -4.0F, -2.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 2.0F, 0.0F, -0.5672F, 0.0F, 0.0F));
        right_arm.addOrReplaceChild("right_arm_r2", CubeListBuilder.create().texOffs(0, 81).addBox(-1.0F, -2.0F, -4.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.975F, 3.0F, 0.0F, 0.7854F, 0.0F, 0.0F));
        right_arm.addOrReplaceChild("right_arm_r3", CubeListBuilder.create().texOffs(14, 89).addBox(-1.0F, -10.0F, -6.0F, 2.0F, 10.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.975F, 3.0F, 0.0F, 0.7854F, 0.0F, 0.0F));
        right_arm.addOrReplaceChild("right_arm_r4", CubeListBuilder.create().texOffs(96, 44).addBox(-1.0F, -10.0F, -10.0F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.475F, 1.5F, 1.0F, 0.7854F, 0.0F, 0.0F));
        right_arm.addOrReplaceChild("right_arm_r5", CubeListBuilder.create().texOffs(96, 49).addBox(-0.5F, -0.5F, -2.0F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.95F, 3.5393F, -13.1744F, 1.309F, 0.0F, 0.0F));
        right_arm.addOrReplaceChild("right_arm_r6", CubeListBuilder.create().texOffs(40, 97).addBox(-0.5125F, -0.2525F, -3.8031F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.4625F, -1.0107F, -10.2744F, 0.7854F, 0.5236F, 0.0F));
        right_arm.addOrReplaceChild("right_arm_r7", CubeListBuilder.create().texOffs(30, 97).addBox(-0.4875F, -2.1236F, -7.1455F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.4625F, -1.0107F, -10.2744F, 1.309F, 0.5236F, 0.0F));
        right_arm.addOrReplaceChild("right_arm_r8", CubeListBuilder.create().texOffs(60, 97).addBox(-0.4875F, -0.2525F, -3.8031F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5375F, -1.0107F, -10.2744F, 0.7854F, -0.5236F, 0.0F));
        right_arm.addOrReplaceChild("right_arm_r9", CubeListBuilder.create().texOffs(50, 97).addBox(-0.5125F, -2.1236F, -7.1455F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5375F, -1.0107F, -10.2744F, 1.309F, -0.5236F, 0.0F));
        PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(4.0F, 6.0F, -6.0F));
        left_arm.addOrReplaceChild("left_arm_r1", CubeListBuilder.create().texOffs(96, 37).addBox(-1.0F, -4.0F, -2.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 2.0F, 0.0F, -0.5672F, 0.0F, 0.0F));
        left_arm.addOrReplaceChild("left_arm_r2", CubeListBuilder.create().texOffs(16, 81).addBox(-1.0F, -2.0F, -4.0F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.975F, 3.0F, 0.0F, 0.7854F, 0.0F, 0.0F));
        left_arm.addOrReplaceChild("left_arm_r3", CubeListBuilder.create().texOffs(22, 89).addBox(-1.0F, -10.0F, -6.0F, 2.0F, 10.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.975F, 3.0F, 0.0F, 0.7854F, 0.0F, 0.0F));
        left_arm.addOrReplaceChild("left_arm_r4", CubeListBuilder.create().texOffs(98, 0).addBox(0.0F, -10.0F, -10.0F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.475F, 1.5F, 1.0F, 0.7854F, 0.0F, 0.0F));
        left_arm.addOrReplaceChild("left_arm_r5", CubeListBuilder.create().texOffs(98, 5).addBox(-0.5F, -0.5F, -2.0F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.95F, 3.5393F, -13.1744F, 1.309F, 0.0F, 0.0F));
        left_arm.addOrReplaceChild("left_arm_r6", CubeListBuilder.create().texOffs(98, 10).addBox(-0.4875F, -0.2525F, -3.8031F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.4625F, -1.0107F, -10.2744F, 0.7854F, -0.5236F, 0.0F));
        left_arm.addOrReplaceChild("left_arm_r7", CubeListBuilder.create().texOffs(98, 54).addBox(-0.5125F, -2.1236F, -7.1455F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.4625F, -1.0107F, -10.2744F, 1.309F, -0.5236F, 0.0F));
        left_arm.addOrReplaceChild("left_arm_r8", CubeListBuilder.create().texOffs(98, 59).addBox(-0.5125F, -0.2525F, -3.8031F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5375F, -1.0107F, -10.2744F, 0.7854F, 0.5236F, 0.0F));
        left_arm.addOrReplaceChild("left_arm_r9", CubeListBuilder.create().texOffs(98, 93).addBox(-0.4875F, -2.1236F, -7.1455F, 1.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5375F, -1.0107F, -10.2744F, 1.309F, 0.5236F, 0.0F));
        PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(60, 18).addBox(-3.0F, -3.0F, -2.0F, 5.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)).texOffs(38, 58).addBox(-2.0F, 4.0F, -1.0F, 2.0F, 9.0F, 3.0F, new CubeDeformation(0.0F)).texOffs(88, 67).addBox(-1.5F, 13.0F, -4.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.0F, 10.0F, 3.0F));
        right_leg.addOrReplaceChild("right_leg_r1", CubeListBuilder.create().texOffs(38, 70).addBox(-1.0F, 2.0F, -4.0F, 1.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 11.0F, 1.0F, 0.0F, -0.3927F, 0.0F));
        right_leg.addOrReplaceChild("right_leg_r2", CubeListBuilder.create().texOffs(74, 93).addBox(0.0F, 2.0F, -4.0F, 1.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.0F, 11.0F, 1.0F, 0.0F, 0.3927F, 0.0F));
        PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(80, 18).addBox(-2.0F, -3.0F, -2.0F, 5.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)).texOffs(88, 55).addBox(0.0F, 4.0F, -1.0F, 2.0F, 9.0F, 3.0F, new CubeDeformation(0.0F)).texOffs(0, 89).addBox(0.5F, 13.0F, -4.0F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(4.0F, 10.0F, 3.0F));
        left_leg.addOrReplaceChild("left_leg_r1", CubeListBuilder.create().texOffs(86, 93).addBox(0.0F, 2.0F, -4.0F, 1.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 11.0F, 1.0F, 0.0F, 0.3927F, 0.0F));
        left_leg.addOrReplaceChild("left_leg_r2", CubeListBuilder.create().texOffs(0, 96).addBox(-1.0F, 2.0F, -4.0F, 1.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 11.0F, 1.0F, 0.0F, -0.3927F, 0.0F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    /** A running raptor's stride with a swaying tail; crouched flat when hiding, sprawled for the leap. */
    @Override public void setupAnim(ArvorisEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = age - entity.tickCount;
        float hide = Mth.lerp(partial, entity.hideBlendO, entity.hideBlend), sit = Mth.lerp(partial, entity.sitBlendO, entity.sitBlend);
        amount = Math.min(amount, 1);
        float gait = swing * 0.9F;
        right_leg.xRot = Mth.cos(gait) * 1.0F * amount;
        left_leg.xRot = Mth.cos(gait + Mth.PI) * 1.0F * amount;
        right_arm.xRot = Mth.cos(gait + Mth.PI) * 0.4F * amount - 0.2F;
        left_arm.xRot = Mth.cos(gait) * 0.4F * amount - 0.2F;
        body.y -= Math.abs(Mth.sin(gait)) * 1.2F * amount;
        head.y -= Math.abs(Mth.sin(gait)) * 1.2F * amount;
        tail.yRot = Mth.sin(gait) * 0.25F * amount + Mth.sin(age * 0.08F) * 0.12F;
        tail.xRot = -0.1F * amount;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.8F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.6F + Mth.sin(age * 0.07F) * 0.03F;
        if (attackTime > 0) {
            float s = Mth.sin(attackTime * Mth.PI);
            head.xRot += 0.5F * s; head.z -= 2 * s;
            right_arm.xRot -= 1.3F * s; left_arm.xRot -= 1.1F * s;
        }
        float low = Math.max(hide, sit);
        if (low > 0) {   // flat in the undergrowth (or sitting by its owner)
            for (ModelPart part : new ModelPart[]{head, body, right_arm, left_arm}) part.y += 7 * low;
            right_leg.y += 4 * low; left_leg.y += 4 * low;
            right_leg.xRot = Mth.lerp(low, right_leg.xRot, -1.2F); left_leg.xRot = Mth.lerp(low, left_leg.xRot, -1.2F);
            head.xRot += 0.25F * hide;
            tail.yRot += Mth.sin(age * 0.25F) * 0.15F * hide;   // the tip twitches while it waits
        }
        if (entity.leapAnimation.isStarted()) {
            entity.leapAnimation.updateTime(age, 1);
            float t = entity.leapAnimation.getAccumulatedTime() / 1000F / 0.9F;
            if (t >= 1) entity.leapAnimation.stop();
            else {
                float s = Mth.sin(t * Mth.PI);
                body.xRot -= 0.35F * s; head.xRot -= 0.3F * s;
                right_leg.xRot = 0.9F * s; left_leg.xRot = 0.9F * s;
                right_arm.xRot -= 1.4F * s; left_arm.xRot -= 1.4F * s;
                tail.xRot += 0.4F * s;
            }
        }
        HurtReaction.recoil(this, entity, age);
    }
}
