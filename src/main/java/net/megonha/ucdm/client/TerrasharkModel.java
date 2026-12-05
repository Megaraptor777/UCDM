package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.TerrasharkEntity;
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
 * Terrashark: a land shark on four stubby legs, with a movable tail (model by the author). The tail flukes sit 1.5 px
 * further forward than in the Blockbench file, so their roots go into the tail instead of touching it at a corner.
 */
public class TerrasharkModel extends HierarchicalModel<TerrasharkEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "terrashark"), "main");
    final ModelPart root, body, snout, tail, tail_fin, leg1, leg2, leg3, leg4;

    public TerrasharkModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        snout = body.getChild("snout");
        tail = body.getChild("tail");
        tail_fin = tail.getChild("tail_fin");
        leg1 = root.getChild("leg1");
        leg2 = root.getChild("leg2");
        leg3 = root.getChild("leg3");
        leg4 = root.getChild("leg4");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition root = meshdefinition.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -15.0F, -13.0F, 8.0F, 9.0F, 24.0F, new CubeDeformation(0.0F)).texOffs(32, 59).addBox(0.5F, -21.0F, -3.2F, 0.0F, 9.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 24.0F, 0.0F));
        body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(18, 47).addBox(0.0F, -1.0F, 0.0F, 1.0F, 10.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -21.0F, 2.0F, -0.829F, 0.0F, 0.0F));
        PartDefinition snout = body.addOrReplaceChild("snout", CubeListBuilder.create().texOffs(48, 33).addBox(-4.0F, -5.0F, -1.0F, 8.0F, 9.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(64, 0).addBox(-4.0F, -4.0F, -2.0F, 8.0F, 7.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(64, 43).addBox(-4.0F, -3.0F, -3.0F, 8.0F, 5.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(66, 37).addBox(-4.0F, -2.0F, -4.0F, 8.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -10.0F, -13.0F));
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offset(0.0F, -9.0F, 8.0F));
        tail.addOrReplaceChild("tail_r1", CubeListBuilder.create().texOffs(0, 33).addBox(-3.0F, -9.0F, -13.0F, 6.0F, 7.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 6.0F, 13.0F, -0.1745F, 0.0F, 0.0F));
        tail.addOrReplaceChild("tail_r2", CubeListBuilder.create().texOffs(26, 33).addBox(-2.0F, -3.0F, -3.0F, 4.0F, 6.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 10.0F, -0.2618F, 0.0F, 0.0F));
        PartDefinition tail_fin = tail.addOrReplaceChild("tail_fin", CubeListBuilder.create(), PartPose.offset(0.0F, 2.0F, 12.0F));
        tail_fin.addOrReplaceChild("tail_fin_r1", CubeListBuilder.create().texOffs(0, 47).addBox(-1.0F, -2.0F, -3.0F, 2.0F, 4.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -0.2F, 3.0F, -0.2618F, 0.0F, 0.0F));
        tail_fin.addOrReplaceChild("tail_fin_r2", CubeListBuilder.create().texOffs(46, 46).addBox(-1.0F, -4.2024F, -0.5509F, 2.0F, 5.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 1.5F, 7.5F, 0.8727F, -0.2618F, -1.5708F));
        tail_fin.addOrReplaceChild("tail_fin_r3", CubeListBuilder.create().texOffs(26, 46).addBox(-1.0F, -3.5268F, -5.7118F, 2.0F, 5.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 1.5F, 7.5F, 2.3562F, -0.2618F, -1.5708F));
        PartDefinition leg1 = root.addOrReplaceChild("leg1", CubeListBuilder.create().texOffs(0, 70).addBox(-1.95F, 7.0F, -0.55F, 3.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)).texOffs(52, 43).addBox(-2.25F, 7.025F, -1.05F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(22, 53).addBox(0.25F, 7.025F, -1.05F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(66, 41).addBox(-1.0F, 7.025F, -1.05F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(64, 8).addBox(-1.975F, 1.5F, -0.575F, 3.0F, 6.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-3.0F, 16.0F, -3.0F));
        leg1.addOrReplaceChild("leg1_r1", CubeListBuilder.create().texOffs(0, 58).addBox(-1.0F, -5.0F, -1.0F, 3.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 2.0F, -1.0F, 0.5672F, 0.0F, 0.0F));
        PartDefinition leg2 = root.addOrReplaceChild("leg2", CubeListBuilder.create().texOffs(44, 70).addBox(-1.05F, 7.0F, -0.55F, 3.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)).texOffs(22, 55).addBox(1.25F, 7.025F, -1.05F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(56, 43).addBox(-1.25F, 7.025F, -1.05F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(70, 41).addBox(0.0F, 7.025F, -1.05F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(64, 18).addBox(-1.025F, 1.5F, -0.575F, 3.0F, 6.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(3.0F, 16.0F, -3.0F));
        leg2.addOrReplaceChild("leg2_r1", CubeListBuilder.create().texOffs(46, 58).addBox(-2.0F, -5.0F, -1.0F, 3.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 2.0F, -1.0F, 0.5672F, 0.0F, 0.0F));
        PartDefinition leg3 = root.addOrReplaceChild("leg3", CubeListBuilder.create().texOffs(16, 59).addBox(-2.0F, -3.5F, -3.0F, 3.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)).texOffs(64, 49).addBox(-2.0F, 3.5F, -2.0F, 3.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)).texOffs(58, 70).addBox(-2.05F, 8.0F, -2.0F, 3.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)).texOffs(48, 43).addBox(-2.25F, 8.025F, -2.55F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(22, 57).addBox(-1.0F, 8.025F, -2.55F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(22, 47).addBox(0.25F, 8.025F, -2.55F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(-3.0F, 15.0F, 6.0F));
        PartDefinition leg4 = root.addOrReplaceChild("leg4", CubeListBuilder.create().texOffs(62, 58).addBox(-1.0F, -3.5F, -3.0F, 3.0F, 7.0F, 5.0F, new CubeDeformation(0.0F)).texOffs(66, 28).addBox(-1.0F, 3.5F, -2.0F, 3.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)).texOffs(14, 71).addBox(-0.95F, 8.0F, -2.0F, 3.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)).texOffs(22, 49).addBox(1.25F, 8.025F, -2.55F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(60, 43).addBox(0.0F, 8.025F, -2.55F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(22, 51).addBox(-1.25F, 8.025F, -2.55F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(3.0F, 15.0F, 6.0F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    /** A shark's waddle on stubby legs with a whipping tail; swimming, the legs tuck in; it rams with its snout. */
    @Override public void setupAnim(TerrasharkEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        boolean water = entity.isInWater();
        float gait = swing * (water ? 0.6F : 1.1F);
        if (water) {
            for (ModelPart leg : new ModelPart[]{leg1, leg2, leg3, leg4}) leg.xRot = 0.9F;   // tucked back like fins
            tail.yRot = Mth.sin(age * 0.35F) * (0.25F + 0.25F * amount);
            tail_fin.yRot = Mth.sin(age * 0.35F - 0.9F) * 0.4F;
            body.yRot = -tail.yRot * 0.25F;
        } else {
            leg1.xRot = Mth.cos(gait) * 0.9F * amount; leg4.xRot = Mth.cos(gait) * 0.9F * amount;
            leg2.xRot = Mth.cos(gait + Mth.PI) * 0.9F * amount; leg3.xRot = Mth.cos(gait + Mth.PI) * 0.9F * amount;
            body.yRot = Mth.sin(gait) * 0.12F * amount;
            tail.yRot = Mth.sin(gait) * 0.35F * amount + Mth.sin(age * 0.1F) * 0.08F;
            tail_fin.yRot = Mth.sin(gait - 0.9F) * 0.4F * amount;
        }
        body.xRot = pitch * Mth.DEG_TO_RAD * 0.2F;
        if (attackTime > 0) { float s = Mth.sin(attackTime * Mth.PI); body.xRot += 0.15F * s; body.z -= 1.5F * s; }   // a ramming bite
        if (entity.lungeAnimation.isStarted()) {
            entity.lungeAnimation.updateTime(age, 1);
            float t = entity.lungeAnimation.getAccumulatedTime() / 1000F / 0.7F;
            if (t >= 1) entity.lungeAnimation.stop();
            else {   // stretched out through the leap, legs swept back
                float open = t < 0.75F ? Mth.sin(t / 0.75F * Mth.HALF_PI) : 1 - (t - 0.75F) / 0.25F;
                body.xRot -= 0.25F * Mth.sin(t * Mth.PI);
                for (ModelPart leg : new ModelPart[]{leg1, leg2, leg3, leg4}) leg.xRot = Mth.lerp(open, leg.xRot, 0.8F);
                tail.xRot += 0.3F * open;
            }
        }
    }
}
