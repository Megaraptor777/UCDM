package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.ArkarnisEntity;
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
 * Arkarnis: a black night stalker with bone ridges and a long tail (model by the author).
 */
public class ArkarnisModel extends HierarchicalModel<ArkarnisEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "arkarnis"), "main");
    final ModelPart root, Arkarnis, head, body, tail, tail_tip, arm1, arm2, leg1, leg2;

    public ArkarnisModel(ModelPart root) {
        this.root = root;
        Arkarnis = root.getChild("Arkarnis");
        head = Arkarnis.getChild("head");
        body = Arkarnis.getChild("body");
        tail = body.getChild("tail");
        tail_tip = tail.getChild("tail_tip");
        arm1 = Arkarnis.getChild("arm1");
        arm2 = Arkarnis.getChild("arm2");
        leg1 = Arkarnis.getChild("leg1");
        leg2 = Arkarnis.getChild("leg2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition root = meshdefinition.getRoot();
        PartDefinition Arkarnis = root.addOrReplaceChild("Arkarnis", CubeListBuilder.create(), PartPose.offset(0.0F, -7.0F, -9.0F));
        PartDefinition head = Arkarnis.addOrReplaceChild("head", CubeListBuilder.create().texOffs(38, 43).addBox(-4.5F, -9.0F, -5.0F, 9.0F, 9.0F, 9.0F, new CubeDeformation(0.0F)).texOffs(80, 0).addBox(-6.0F, -9.4F, -3.0F, 2.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)).texOffs(82, 57).addBox(3.0F, -9.4F, -3.0F, 2.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)).texOffs(78, 84).addBox(-1.0F, -10.0F, -3.0F, 2.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)).texOffs(0, 44).addBox(-3.0F, -7.0F, -15.0F, 6.0F, 7.0F, 10.0F, new CubeDeformation(0.0F)).texOffs(32, 54).addBox(-3.0F, 0.0F, -15.0F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(68, 21).addBox(-0.5F, 0.0F, -15.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(56, 17).addBox(2.0F, 0.0F, -15.0F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(68, 17).addBox(2.0F, 0.0F, -13.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(60, 21).addBox(2.0F, 0.0F, -11.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(48, 22).addBox(2.0F, 0.0F, -9.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(64, 21).addBox(-3.0F, 0.0F, -11.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(52, 22).addBox(-3.0F, 0.0F, -9.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(72, 17).addBox(-3.0F, 0.0F, -13.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.3491F, 0.0F, 0.0F));
        head.addOrReplaceChild("head_r1", CubeListBuilder.create().texOffs(76, 28).addBox(3.0F, 2.8666F, 8.635F, 2.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9.0F, -6.4F, -5.0F, 0.6109F, 0.0F, 0.0F));
        head.addOrReplaceChild("head_r2", CubeListBuilder.create().texOffs(78, 74).addBox(13.0F, 2.8666F, 8.635F, 2.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-10.0F, -6.4F, -5.0F, 0.6109F, 0.0F, 0.0F));
        head.addOrReplaceChild("head_r3", CubeListBuilder.create().texOffs(28, 61).addBox(-5.0F, 2.8666F, 8.635F, 2.0F, 2.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.0F, -7.0F, -5.0F, 0.6109F, 0.0F, 0.0F));
        PartDefinition body = Arkarnis.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 9.0F, 13.0F, 0.3927F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -5.0F, -9.0F, 8.0F, 8.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 8.0F, 5.0F, -0.48F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r2", CubeListBuilder.create().texOffs(0, 24).addBox(-4.0F, -6.0F, -1.0F, 9.0F, 10.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, -1.0F, -4.0F, -1.1781F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r3", CubeListBuilder.create().texOffs(48, 0).addBox(-4.0F, -5.0F, -9.0F, 8.0F, 9.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -1.0F, -4.0F, -1.1781F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r4", CubeListBuilder.create().texOffs(56, 61).addBox(-4.0F, -4.0F, -15.0F, 7.0F, 7.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -1.0F, -4.0F, -1.1781F, 0.0F, 0.0F));
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0F, 10.0F, 11.0F));
        tail.addOrReplaceChild("tail_r1", CubeListBuilder.create().texOffs(38, 24).addBox(-4.0F, -3.169F, -0.2325F, 7.0F, 7.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 0.0F, 0.0F, -0.5672F, 0.0F, 0.0F));
        PartDefinition tail_tip = tail.addOrReplaceChild("tail_tip", CubeListBuilder.create(), PartPose.offset(0.0F, -2.0F, 12.0F));
        tail_tip.addOrReplaceChild("tail_tip_r1", CubeListBuilder.create().texOffs(0, 61).addBox(-4.0F, -3.0F, 19.0F, 6.0F, 6.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, -3.0F, -18.0F, -0.6545F, 0.0F, 0.0F));
        PartDefinition arm1 = Arkarnis.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-4.0F, 10.0F, 9.0F));
        arm1.addOrReplaceChild("arm1_r1", CubeListBuilder.create().texOffs(96, 19).addBox(-2.0F, -4.0F, -2.0F, 3.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 1.0F, -1.0F, -0.7854F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r2", CubeListBuilder.create().texOffs(92, 94).addBox(-1.0F, -2.0F, -6.0F, 2.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 2.0F, -1.0F, 0.7854F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r3", CubeListBuilder.create().texOffs(96, 28).addBox(-1.0F, -6.2929F, -1.636F, 2.0F, 8.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.975F, 5.0F, -6.0F, 1.0472F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r4", CubeListBuilder.create().texOffs(32, 44).addBox(-1.0F, -8.2929F, -0.636F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.475F, 4.5F, -6.0F, 1.0472F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r5", CubeListBuilder.create().texOffs(48, 17).addBox(0.0F, -8.2929F, -0.636F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.525F, 4.5F, -6.0F, 1.0472F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r6", CubeListBuilder.create().texOffs(60, 17).addBox(0.0F, -7.2929F, -0.636F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.525F, 4.5F, -7.0F, 1.309F, 0.0F, 0.0F));
        PartDefinition arm2 = Arkarnis.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(4.0F, 10.0F, 9.0F));
        arm2.addOrReplaceChild("arm2_r1", CubeListBuilder.create().texOffs(20, 96).addBox(-1.0F, -4.0F, -2.0F, 3.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 1.0F, -1.0F, -0.7854F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r2", CubeListBuilder.create().texOffs(96, 10).addBox(-1.0F, -2.0F, -6.0F, 2.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 2.0F, -1.0F, 0.7854F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r3", CubeListBuilder.create().texOffs(34, 96).addBox(-1.0F, -6.2929F, -1.636F, 2.0F, 8.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.975F, 5.0F, -6.0F, 1.0472F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r4", CubeListBuilder.create().texOffs(32, 49).addBox(0.0F, -8.2929F, -0.636F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.475F, 4.5F, -6.0F, 1.0472F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r5", CubeListBuilder.create().texOffs(52, 17).addBox(-1.0F, -8.2929F, -0.636F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.525F, 4.5F, -6.0F, 1.0472F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r6", CubeListBuilder.create().texOffs(64, 17).addBox(-1.0F, -7.2929F, -0.636F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.525F, 4.5F, -7.0F, 1.309F, 0.0F, 0.0F));
        PartDefinition leg1 = Arkarnis.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(76, 17).addBox(-0.7836F, 11.9565F, -9.019F, 2.0F, 3.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, 16.0F, 14.0F, 0.0436F, 0.2182F, 0.0F));
        leg1.addOrReplaceChild("leg1_r1", CubeListBuilder.create().texOffs(74, 43).addBox(-2.0F, -7.0F, -4.0F, 5.0F, 8.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7836F, 2.9565F, 1.981F, 0.3054F, 0.0F, 0.0F));
        leg1.addOrReplaceChild("leg1_r2", CubeListBuilder.create().texOffs(0, 75).addBox(-1.0F, -1.0F, -3.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.7836F, 3.9565F, 1.981F, -0.3054F, 0.0F, 0.0F));
        leg1.addOrReplaceChild("leg1_r3", CubeListBuilder.create().texOffs(32, 86).addBox(-1.0F, -1.0F, -8.0F, 2.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.2164F, 13.9565F, -1.019F, 0.0F, 0.5236F, 0.0F));
        leg1.addOrReplaceChild("leg1_r4", CubeListBuilder.create().texOffs(52, 88).addBox(-1.0F, -1.0F, -8.0F, 2.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.2164F, 13.9565F, -1.019F, 0.0F, -0.5236F, 0.0F));
        PartDefinition leg2 = Arkarnis.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(32, 75).addBox(-1.2164F, 11.9574F, -8.9754F, 2.0F, 3.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(4.0F, 16.0F, 14.0F, 0.0436F, -0.2182F, 0.0F));
        leg2.addOrReplaceChild("leg2_r1", CubeListBuilder.create().texOffs(56, 74).addBox(-3.0F, -4.1388F, -4.9021F, 5.0F, 8.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.7836F, -0.0426F, 2.0246F, 0.3054F, 0.0F, 0.0F));
        leg2.addOrReplaceChild("leg2_r2", CubeListBuilder.create().texOffs(16, 75).addBox(-3.0F, -1.0F, -3.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.7836F, 3.9574F, 2.0246F, -0.3054F, 0.0F, 0.0F));
        leg2.addOrReplaceChild("leg2_r3", CubeListBuilder.create().texOffs(0, 91).addBox(-1.0F, -1.0F, -8.0F, 2.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.2164F, 13.9574F, -0.9754F, 0.0F, -0.5236F, 0.0F));
        leg2.addOrReplaceChild("leg2_r4", CubeListBuilder.create().texOffs(72, 94).addBox(-1.0F, -1.0F, -8.0F, 2.0F, 2.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.2164F, 13.9574F, -0.9754F, 0.0F, 0.5236F, 0.0F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    /** Translucency while stalking (eased; the eyes stay lit). */
    float alpha = 1;
    boolean solid;

    @Override public void renderToBuffer(com.mojang.blaze3d.vertex.PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, int light, int overlay, int color) {
        float a = solid ? 1 : alpha;
        super.renderToBuffer(pose, buffer, light, overlay, ((int) ((color >>> 24) * a) << 24) | (color & 0xFFFFFF));
    }

    /** A heavy prowl that sinks low and slows while stalking; a crouch and spring for the sonic dash; a lunging bite. */
    @Override public void setupAnim(ArkarnisEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = age - entity.tickCount;
        float stealth = Mth.lerp(partial, entity.stealthO, entity.stealth);
        alpha = 1 - 0.68F * stealth;
        amount = Math.min(amount, 1);
        float gait = swing * 0.6F;
        leg1.xRot += Mth.cos(gait) * 0.8F * amount; leg2.xRot += Mth.cos(gait + Mth.PI) * 0.8F * amount;
        arm1.xRot += Mth.cos(gait + Mth.PI) * 0.7F * amount; arm2.xRot += Mth.cos(gait) * 0.7F * amount;
        Arkarnis.y += Math.abs(Mth.sin(gait)) * -0.8F * amount + 3 * stealth;   // sinks low when stalking
        head.xRot += pitch * Mth.DEG_TO_RAD * 0.5F + 0.2F * stealth;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.7F;
        tail.yRot = Mth.sin(gait * 0.5F) * 0.25F * amount + Mth.sin(age * 0.05F) * 0.15F;
        tail_tip.yRot = Mth.sin(age * 0.05F - 0.8F) * 0.25F;
        tail.xRot += -0.15F * stealth;
        if (attackTime > 0) {
            float s = Mth.sin(attackTime * Mth.PI);
            head.xRot += 0.55F * s; head.z -= 3 * s;
            arm1.xRot -= 1.2F * s; arm2.xRot -= 1.0F * s;
        }
        if (entity.dashAnimation.isStarted()) {
            entity.dashAnimation.updateTime(age, 1);
            float t = entity.dashAnimation.getAccumulatedTime() / 1000F / 1.05F;   // 0.6 s crouch, then the dash
            if (t >= 1) entity.dashAnimation.stop();
            else if (t < 0.57F) {
                float c = Mth.sin(t / 0.57F * Mth.HALF_PI);
                Arkarnis.y += 4 * c; body.xRot += 0.2F * c; head.xRot -= 0.2F * c;
                arm1.xRot += 0.6F * c; arm2.xRot += 0.6F * c; leg1.xRot -= 0.5F * c; leg2.xRot -= 0.5F * c;
            } else {
                float d = Mth.sin((t - 0.57F) / 0.43F * Mth.PI);
                Arkarnis.y -= 2 * d; body.xRot -= 0.25F * d;
                arm1.xRot -= 1.3F * d; arm2.xRot -= 1.3F * d; leg1.xRot += 1.1F * d; leg2.xRot += 1.1F * d;
                tail.xRot += 0.3F * d;
            }
        }
        HurtReaction.recoil(this, entity, age);
    }
}
