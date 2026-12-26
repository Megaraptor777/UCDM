package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.MmEntity;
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
 * MM: a wide walking candy with white gloved arms and shoes (model by the author).
 */
public class MmModel extends HierarchicalModel<MmEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "mm"), "main");
    final ModelPart root, head, body, right_arm, right_leg, left_leg, left_arm;

    public MmModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        body = root.getChild("body");
        right_arm = root.getChild("right_arm");
        right_leg = root.getChild("right_leg");
        left_leg = root.getChild("left_leg");
        left_arm = root.getChild("left_arm");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition root = meshdefinition.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 5.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0F, -14.0F, -4.0F, 14.0F, 19.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 11.0F, 0.0F));
        PartDefinition right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(0, 35).addBox(-3.0F, -2.0F, -2.0F, 3.0F, 11.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-7.0F, 7.0F, 0.0F));
        PartDefinition right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(28, 35).addBox(-2.0F, 6.0F, -3.0F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)).texOffs(42, 35).addBox(-2.0F, 0.0F, -1.0F, 3.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-2.0F, 16.0F, 0.0F));
        PartDefinition left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(28, 41).addBox(-1.0F, 6.0F, -3.0F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)).texOffs(42, 43).addBox(-1.0F, 0.0F, -1.0F, 3.0F, 6.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(2.0F, 16.0F, 0.0F));
        PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(14, 35).addBox(0.0F, -2.0F, -2.0F, 3.0F, 11.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(7.0F, 7.0F, 0.0F));
        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override public ModelPart root() { return root; }

    /** A waddle with swinging arms; hugging, both arms wrap forward and squeeze; asleep, it sits down slumped. */
    @Override public void setupAnim(MmEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = age - entity.tickCount;
        float sleep = Mth.lerp(partial, entity.sleepBlendO, entity.sleepBlend), hug = Mth.lerp(partial, entity.hugBlendO, entity.hugBlend);
        amount = Math.min(amount, 1) * (1 - sleep);
        float gait = swing * 0.7F;
        right_leg.xRot = Mth.cos(gait) * 1.0F * amount;
        left_leg.xRot = Mth.cos(gait + Mth.PI) * 1.0F * amount;
        right_arm.xRot = Mth.cos(gait + Mth.PI) * 0.7F * amount;
        left_arm.xRot = Mth.cos(gait) * 0.7F * amount;
        body.zRot = Mth.sin(gait) * 0.08F * amount;
        body.y -= Math.abs(Mth.cos(gait)) * 1.0F * amount;
        // Idle: a slow, wobbly breath like a jelly candy.
        float breath = Mth.sin(age * 0.09F) * (1 - amount);
        body.y += breath * 0.4F;
        right_arm.zRot = 0.08F + breath * 0.05F; left_arm.zRot = -0.08F - breath * 0.05F;
        if (attackTime > 0) {
            float s = Mth.sin(attackTime * Mth.PI);
            right_arm.xRot -= 1.6F * s; left_arm.xRot -= 1.6F * s; body.xRot += 0.15F * s;
        }
        if (hug > 0) {   // arms out in front and wrapped inward, squeezing in pulses
            float squeeze = 0.12F * Mth.sin(age * 0.6F);
            right_arm.xRot = Mth.lerp(hug, right_arm.xRot, -1.45F);
            left_arm.xRot = Mth.lerp(hug, left_arm.xRot, -1.45F);
            right_arm.yRot = Mth.lerp(hug, right_arm.yRot, -0.55F - squeeze);
            left_arm.yRot = Mth.lerp(hug, left_arm.yRot, 0.55F + squeeze);
            body.xRot += 0.12F * hug;
        }
        if (entity.crushAnimation.isStarted()) {
            entity.crushAnimation.updateTime(age, 1);
            float t = entity.crushAnimation.getAccumulatedTime() / 1000F / 0.4F;
            if (t >= 1) entity.crushAnimation.stop();
            else { float s = Mth.sin(t * Mth.PI); right_arm.yRot -= 0.5F * s; left_arm.yRot += 0.5F * s; body.y += 1.5F * s; }
        }
        if (sleep > 0) {   // sat down: legs out in front, slumped back, arms limp
            right_leg.xRot = Mth.lerp(sleep, right_leg.xRot, -1.45F);
            left_leg.xRot = Mth.lerp(sleep, left_leg.xRot, -1.45F);
            right_leg.yRot = -0.25F * sleep; left_leg.yRot = 0.25F * sleep;
            for (ModelPart part : new ModelPart[]{body, right_arm, left_arm}) part.y += 6 * sleep;
            right_leg.y += 6 * sleep; left_leg.y += 6 * sleep;
            body.xRot -= 0.18F * sleep + Mth.sin(age * 0.07F) * 0.02F * sleep;
            right_arm.zRot = Mth.lerp(sleep, right_arm.zRot, 0.35F); left_arm.zRot = Mth.lerp(sleep, left_arm.zRot, -0.35F);
        }
        HurtReaction.recoil(this, entity, age);
    }
}
