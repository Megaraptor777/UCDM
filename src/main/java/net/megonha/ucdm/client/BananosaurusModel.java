package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.BananosaurusEntity;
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
 * Bananossauro: a banana-yellow Mesozoic beast with a four-part tail (model by the author).
 */
public class BananosaurusModel extends HierarchicalModel<BananosaurusEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "bananosaurus"), "main");
    final ModelPart root, head, body, tail1, tail2, tail3, tail4, arm1, arm2, leg1, leg2;

    public BananosaurusModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        body = root.getChild("body");
        tail1 = body.getChild("tail1");
        tail2 = tail1.getChild("tail2");
        tail3 = tail2.getChild("tail3");
        tail4 = tail3.getChild("tail4");
        arm1 = root.getChild("arm1");
        arm2 = root.getChild("arm2");
        leg1 = root.getChild("leg1");
        leg2 = root.getChild("leg2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition root = meshdefinition.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(42, 46).addBox(-3.5F, -7.2164F, -7.9763F, 7.0F, 9.0F, 10.0F, new CubeDeformation(0.0F)).texOffs(0, 24).addBox(-2.5F, -6.1414F, -23.5513F, 5.0F, 7.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -4.0F, -16.0F, 0.2182F, 0.0F, 0.0F));
        head.addOrReplaceChild("head_r1", CubeListBuilder.create().texOffs(54, 65).addBox(-3.0F, -6.0F, -21.0F, 4.0F, 4.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -12.2164F, 19.0237F, 0.5236F, 0.0F, 0.0F));
        head.addOrReplaceChild("head_r2", CubeListBuilder.create().texOffs(76, 79).addBox(-2.0F, -1.0F, 1.0F, 3.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -7.6805F, 4.1673F, 1.2654F, 0.0F, 0.0F));
        head.addOrReplaceChild("head_r3", CubeListBuilder.create().texOffs(82, 31).addBox(-1.0F, -0.4641F, 0.0436F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -12.2164F, 6.0237F, 1.8762F, 0.0F, 0.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(44, 0).addBox(-4.0F, -2.0F, -12.0F, 8.0F, 11.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -12.0F, -5.0F, 10.0F, 12.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 10.0F, 0.0F, -0.1309F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r2", CubeListBuilder.create().texOffs(34, 91).addBox(0.0F, -8.0F, -8.0F, 0.0F, 10.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -5.0F, 1.0F, 0.4363F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r3", CubeListBuilder.create().texOffs(30, 91).addBox(0.0F, -9.0F, 6.0F, 0.0F, 11.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -5.0F, 4.0F, -0.8279F, 0.009F, 0.004F));
        body.addOrReplaceChild("body_r4", CubeListBuilder.create().texOffs(32, 47).addBox(0.0F, -14.0F, 6.0F, 0.0F, 16.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -5.0F, -5.0F, -0.217F, 0.009F, 0.004F));
        body.addOrReplaceChild("body_r5", CubeListBuilder.create().texOffs(36, 47).addBox(0.0F, -12.0F, 6.0F, 0.0F, 14.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -2.0F, -9.0F, 0.132F, 0.009F, 0.004F));
        body.addOrReplaceChild("body_r6", CubeListBuilder.create().texOffs(50, 80).addBox(0.0F, -12.0F, -8.0F, 0.0F, 14.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.0F, 12.0F, -0.5247F, -0.009F, 0.004F));
        body.addOrReplaceChild("body_r7", CubeListBuilder.create().texOffs(0, 65).addBox(-3.0F, -16.0F, -11.0F, 6.0F, 15.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, 0.8727F, 0.0F, 0.0F));
        PartDefinition tail1 = body.addOrReplaceChild("tail1", CubeListBuilder.create(), PartPose.offset(0.0F, 6.0F, 7.0F));
        tail1.addOrReplaceChild("tail1_r1", CubeListBuilder.create().texOffs(42, 24).addBox(-4.0F, -11.0F, -5.0F, 8.0F, 10.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 6.0F, 4.8F, -0.1309F, 0.0F, 0.0F));
        PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create(), PartPose.offset(0.0F, 2.0F, 11.0F));
        tail2.addOrReplaceChild("tail2_r1", CubeListBuilder.create().texOffs(0, 47).addBox(-3.0F, -10.0F, -6.0F, 6.0F, 8.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 6.0F, 6.0F, -0.1309F, 0.0F, 0.0F));
        PartDefinition tail3 = tail2.addOrReplaceChild("tail3", CubeListBuilder.create(), PartPose.offset(0.0F, 1.5F, 9.0F));
        tail3.addOrReplaceChild("tail3_r1", CubeListBuilder.create().texOffs(26, 65).addBox(-2.0F, -8.0F, -6.0F, 4.0F, 5.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, 6.0F, -0.1309F, 0.0F, 0.0F));
        PartDefinition tail4 = tail3.addOrReplaceChild("tail4", CubeListBuilder.create(), PartPose.offset(0.0F, 1.0F, 9.0F));
        tail4.addOrReplaceChild("tail4_r1", CubeListBuilder.create().texOffs(54, 79).addBox(-1.0F, -7.0F, -6.0F, 2.0F, 3.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 5.5F, 6.0F, -0.1309F, 0.0F, 0.0F));
        PartDefinition arm1 = root.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-4.0F, 8.0F, -9.0F));
        arm1.addOrReplaceChild("arm1_r1", CubeListBuilder.create().texOffs(10, 87).addBox(-1.0F, -2.0F, -2.0F, 2.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, -1.0F, 0.0F, 0.2618F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r2", CubeListBuilder.create().texOffs(76, 88).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.975F, 3.375F, -0.725F, -0.5236F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r3", CubeListBuilder.create().texOffs(44, 20).addBox(-1.0F, 4.0F, -1.0F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.975F, 3.375F, -0.725F, -0.5236F, 0.0F, 0.0F));
        PartDefinition arm2 = root.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(4.0F, 8.0F, -9.0F));
        arm2.addOrReplaceChild("arm2_r1", CubeListBuilder.create().texOffs(86, 88).addBox(-1.0F, -2.0F, -2.0F, 2.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -1.0F, 0.0F, 0.2618F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r2", CubeListBuilder.create().texOffs(20, 91).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.975F, 3.375F, -0.725F, -0.5236F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r3", CubeListBuilder.create().texOffs(44, 22).addBox(-1.0F, 4.0F, -1.0F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.975F, 3.375F, -0.725F, -0.5236F, 0.0F, 0.0F));
        PartDefinition leg1 = root.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(78, 17).addBox(-3.0F, 14.0F, -6.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.0F, 8.0F, 2.0F));
        leg1.addOrReplaceChild("leg1_r1", CubeListBuilder.create().texOffs(82, 63).addBox(-2.0F, -7.0F, -1.0F, 2.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.95F, 15.0F, -3.0F, -0.4363F, 0.0F, 0.0F));
        leg1.addOrReplaceChild("leg1_r2", CubeListBuilder.create().texOffs(26, 80).addBox(-2.0F, -4.0F, -2.0F, 2.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.975F, 7.2F, -0.4F, 0.4363F, 0.0F, 0.0F));
        leg1.addOrReplaceChild("leg1_r3", CubeListBuilder.create().texOffs(76, 46).addBox(-3.0F, -4.0F, -3.0F, 4.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, -0.8F, -0.4F, -0.2182F, 0.0F, 0.0F));
        PartDefinition leg2 = root.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(82, 24).addBox(1.0F, 14.0F, -6.0F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(4.0F, 8.0F, 2.0F));
        leg2.addOrReplaceChild("leg2_r1", CubeListBuilder.create().texOffs(0, 87).addBox(0.0F, -7.0F, -1.0F, 2.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.95F, 15.0F, -3.0F, -0.4363F, 0.0F, 0.0F));
        leg2.addOrReplaceChild("leg2_r2", CubeListBuilder.create().texOffs(38, 80).addBox(0.0F, -4.0F, -2.0F, 2.0F, 7.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.975F, 7.2F, -0.4F, 0.4363F, 0.0F, 0.0F));
        leg2.addOrReplaceChild("leg2_r3", CubeListBuilder.create().texOffs(78, 0).addBox(-1.0F, -4.0F, -3.0F, 4.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -0.8F, -0.4F, -0.2182F, 0.0F, 0.0F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    /** Heavy, swaying steps with a whip of a tail; a lazy sit facing the sea; crocodile-like swimming; a full spin for the tail sweep; a roar. */
    @Override public void setupAnim(BananosaurusEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = age - entity.tickCount;
        float sit = Mth.lerp(partial, entity.sitBlendO, entity.sitBlend);
        float swim = Mth.lerp(partial, entity.swimBlendO, entity.swimBlend);
        float effort = Math.min(amount, 1);
        amount = effort * (1 - sit) * (1 - swim);
        float gait = swing * 0.45F;
        leg1.xRot = Mth.cos(gait) * 0.7F * amount; leg2.xRot = Mth.cos(gait + Mth.PI) * 0.7F * amount;
        body.zRot = Mth.sin(gait) * 0.05F * amount;
        body.y -= Math.abs(Mth.cos(gait)) * 1.2F * amount;
        head.y -= Math.abs(Mth.cos(gait)) * 1.2F * amount;
        arm1.xRot = Mth.sin(age * 0.05F) * 0.08F; arm2.xRot = -arm1.xRot;
        ModelPart[] tail = {tail1, tail2, tail3, tail4};
        for (int i = 0; i < tail.length; i++) {
            tail[i].yRot = Mth.sin(gait - i * 0.6F) * 0.12F * amount + Mth.sin(age * 0.04F - i * 0.7F) * 0.06F;
            tail[i].xRot = 0.03F * i * (1 - sit);
        }
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.6F;
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.4F + Mth.sin(age * 0.06F) * 0.03F;
        if (attackTime > 0) {   // a big chomp
            float s = Mth.sin(attackTime * Mth.PI);
            head.xRot += 0.45F * s; head.z -= 3 * s; body.xRot += 0.08F * s;
        }
        if (sit > 0) {   // roosting like a bird: belly on the sand, legs folded back along the flanks, chest up, hands resting in front
            float drop = 10.5F * sit, chest = 0.12F * sit;
            body.y += drop; body.xRot -= chest;
            tail1.xRot += chest;   // the tail stays flat on the sand
            head.y += drop - 1.9F * sit;   // the raised chest lifts the neck a little
            arm1.y += drop - 1.1F * sit; arm2.y += drop - 1.1F * sit;
            arm1.xRot -= 0.55F * sit; arm2.xRot -= 0.55F * sit;
            leg1.y += 8 * sit; leg2.y += 8 * sit;
            leg1.xRot = 1.45F * sit; leg2.xRot = 1.45F * sit;
            head.xRot -= 0.1F * sit;
        }
        if (swim > 0) {   // like a crocodile: legs kicking back in turns, hands tucked to the chest, the tail sculling wide
            float stroke = age * (0.16F + 0.14F * effort);
            leg1.xRot += (0.9F + Mth.sin(stroke) * 0.6F) * swim;
            leg2.xRot += (0.9F + Mth.sin(stroke + Mth.PI) * 0.6F) * swim;
            leg1.zRot -= 0.15F * swim; leg2.zRot += 0.15F * swim;
            arm1.xRot += (1.0F + Mth.sin(stroke + 0.5F) * 0.25F) * swim;
            arm2.xRot += (1.0F + Mth.sin(stroke + 0.5F + Mth.PI) * 0.25F) * swim;
            for (int i = 0; i < tail.length; i++) tail[i].yRot += Mth.sin(stroke * 0.8F - i * 0.9F) * (0.18F + 0.07F * i) * swim;
            body.yRot += Mth.sin(stroke * 0.8F + 0.9F) * 0.06F * swim;
            head.yRot += Mth.sin(stroke * 0.8F + 1.8F) * 0.05F * swim;
            head.xRot -= 0.15F * swim;   // snout held up out of the water
            float bob = Mth.sin(stroke * 0.5F) * swim;
            for (ModelPart part : new ModelPart[]{head, body, arm1, arm2, leg1, leg2}) part.y += bob;
        }
        if (entity.sweepAnimation.isStarted()) {
            entity.sweepAnimation.updateTime(age, 1);
            float t = entity.sweepAnimation.getAccumulatedTime() / 1000F / 0.8F;
            if (t >= 1) entity.sweepAnimation.stop();
            else {   // one full turn, the tail flung out wide
                float spin = t < 0.15F ? 0 : (t - 0.15F) / 0.85F;
                root.yRot = Mth.TWO_PI * (spin * spin * (3 - 2 * spin));
                float out = Mth.sin(t * Mth.PI);
                for (int i = 0; i < tail.length; i++) tail[i].yRot += 0.15F * out;
                body.y += 1.5F * out; head.y += 1.5F * out;
            }
        }
        if (entity.roarAnimation.isStarted()) {
            entity.roarAnimation.updateTime(age, 1);
            float t = entity.roarAnimation.getAccumulatedTime() / 1000F / 1.4F;
            if (t >= 1) entity.roarAnimation.stop();
            else { float s = Mth.sin(t * Mth.PI); head.xRot -= 0.7F * s; head.yRot += Mth.sin(age * 1.4F) * 0.08F * s; arm1.xRot -= 0.6F * s; arm2.xRot -= 0.6F * s; }
        }
        HurtReaction.recoil(this, entity, age);
    }
}
