package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.BeterabixEntity;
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
 * Beterabix: a beetroot on two legs, with a crown of leaves (model by the author). It waddles like its apple cousin;
 * angry, it leans forward with its leaves bristling, and it attacks with a headbutt.
 */
public class BeterabixModel extends HierarchicalModel<BeterabixEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "beterabix"), "main");
    final ModelPart root, bounce, body, leg1, leg2;

    public BeterabixModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce"); body = bounce.getChild("headbody");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition headbody = bounce.addOrReplaceChild("headbody", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6F, -19F, -6F, 12F, 12F, 12F, new CubeDeformation(0.0F))
                .texOffs(36, 41).addBox(-2F, -23F, -2F, 4F, 4F, 4F, new CubeDeformation(0.0F))
                .texOffs(24, 41).addBox(-2F, -34F, -1F, 4F, 15F, 2F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));
        headbody.addOrReplaceChild("headbody_r1", CubeListBuilder.create().texOffs(24, 24).addBox(-1F, -19F, 2F, 4F, 15F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, -15F, -3F, 0.0F, 0.0F, 0.4363F));
        headbody.addOrReplaceChild("headbody_r2", CubeListBuilder.create().texOffs(36, 24).addBox(-3F, -19F, 2F, 4F, 15F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -15F, -3F, 0.0F, 0.0F, -0.4363F));
        headbody.addOrReplaceChild("headbody_r3", CubeListBuilder.create().texOffs(12, 24).addBox(2F, -19F, -3F, 2F, 15F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3F, -15F, 1F, 0.4363F, 0.0F, 0.0F));
        headbody.addOrReplaceChild("headbody_r4", CubeListBuilder.create().texOffs(0, 24).addBox(2F, -19F, -1F, 2F, 15F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-3F, -15F, -1F, -0.4363F, 0.0F, 0.0F));
        PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
                .texOffs(0, 43).addBox(-2F, 5F, -3F, 3F, 2F, 4F, new CubeDeformation(0.0F))
                .texOffs(14, 43).addBox(-2F, 0.0F, -1F, 3F, 5F, 2F, new CubeDeformation(0.0F)), PartPose.offset(-2F, -7F, 0.0F));
        PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
                .texOffs(48, 6).addBox(-1F, 0.0F, -1F, 3F, 5F, 2F, new CubeDeformation(0.0F))
                .texOffs(48, 0).addBox(-1F, 5F, -3F, 3F, 2F, 4F, new CubeDeformation(0.0F)), PartPose.offset(2F, -7F, 0.0F));
        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override public ModelPart root() { return root; }

    private static float seconds(net.minecraft.world.entity.AnimationState state, float age) {
        state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F;
    }

    @Override public void setupAnim(BeterabixEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float still = 1 - amount;
        float gait = swing * 0.8F;
        leg1.xRot = Mth.cos(gait) * 1.1F * amount; leg2.xRot = -Mth.cos(gait) * 1.1F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.2F * amount;
        body.zRot = Mth.sin(gait) * 0.1F * amount;
        body.yRot = yaw * Mth.DEG_TO_RAD * 0.3F;
        // Its leaves sway; angry, they bristle (spread out and shiver) and it leans into the charge.
        boolean angry = entity.isAggressive();
        float bristle = angry ? 0.25F + Mth.sin(age * 1.3F) * 0.05F : Mth.sin(age * 0.08F) * 0.05F;
        for (int i = 1; i <= 4; i++) {
            ModelPart leaf = body.getChild("headbody_r" + i);
            float side = i % 2 == 0 ? -1 : 1;
            if (i <= 2) leaf.zRot += side * bristle; else leaf.xRot += side * bristle;
        }
        if (angry) body.xRot += 0.18F;
        // The headbutt: it rears back, then slams its whole body forward.
        if (attackTime > 0) {
            float t = attackTime, rear = t < 0.4F ? t / 0.4F : 0, slam = t < 0.4F ? 0 : Mth.sin((t - 0.4F) / 0.6F * Mth.PI);
            body.xRot += -0.35F * rear + 0.7F * slam;
            bounce.z -= 2.5F * slam;
        }
        HurtReaction.recoil(this, entity, age);
    }
}
