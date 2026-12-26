package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.SpeedonEntity;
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
 * Speedon: a lean, golden, supersonic runner traced with glowing orange (model by the author). It gallops with its
 * whole body, neck stretched and tail streaming straight back, faster the faster it goes; it strikes with a snapping
 * lunge. The head hangs from the neck and the tail has a jointed tip, so nothing comes apart.
 */
public class SpeedonModel extends HierarchicalModel<SpeedonEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "speedon"), "main");
    final ModelPart root, bounce, body, neck, head, tail, tailTip, arm1, arm2, leg1, leg2;

    public SpeedonModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce"); body = bounce.getChild("body"); neck = body.getChild("neck"); head = neck.getChild("head");
        tail = body.getChild("tail"); tailTip = tail.getChild("tail_tip");
        arm1 = bounce.getChild("arm1"); arm2 = bounce.getChild("arm2"); leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(46, 0).addBox(-5F, -7F, -7F, 10F, 10F, 6F, new CubeDeformation(0.0F))
                .texOffs(42, 24).addBox(-5F, -8F, -1F, 10F, 11F, 9F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -14F, 0.0F));
        PartDefinition neck = body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(32, 61).addBox(-3F, -13F, -6.5F, 6F, 14F, 7F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -7.5F));
        PartDefinition head = neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(42, 44).addBox(-3.5F, -8F, -5F, 7.0F, 8F, 9F, new CubeDeformation(0.0F))
                .texOffs(0, 46).addBox(-3F, -7F, -15F, 6F, 7F, 10F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -12F, -2.5F));
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -5F, 0.0F, 8F, 9F, 15F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -1F, 8F));
        PartDefinition tail_tip = tail.addOrReplaceChild("tail_tip", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-3F, -3F, 0.0F, 6F, 7F, 15F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 15F));
        PartDefinition arm1 = bounce.addOrReplaceChild("arm1", CubeListBuilder.create()
                .texOffs(78, 0).addBox(-1F, -3F, -1F, 2F, 5F, 4F, new CubeDeformation(0.0F))
                .texOffs(32, 46).addBox(-1F, 2F, -1F, 2F, 6F, 3F, new CubeDeformation(0.0F))
                .texOffs(32, 55).addBox(-1F, 5F, -4F, 2F, 3F, 3F, new CubeDeformation(0.0F))
                .texOffs(24, 63).addBox(-1F, 5F, -5F, 2F, 5F, 1F, new CubeDeformation(0.0F)), PartPose.offset(-6F, -14F, -5F));
        PartDefinition arm2 = bounce.addOrReplaceChild("arm2", CubeListBuilder.create()
                .texOffs(78, 9).addBox(-1F, -3F, -1F, 2F, 5F, 4F, new CubeDeformation(0.0F))
                .texOffs(12, 78).addBox(-1F, 2F, -1F, 2F, 6F, 3F, new CubeDeformation(0.0F))
                .texOffs(78, 18).addBox(-1F, 5F, -4F, 2F, 3F, 3F, new CubeDeformation(0.0F))
                .texOffs(24, 69).addBox(-1F, 5F, -5F, 2F, 5F, 1F, new CubeDeformation(0.0F)), PartPose.offset(6F, -14F, -5F));
        PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
                .texOffs(74, 44).addBox(-2F, -4F, -3F, 3F, 8F, 6F, new CubeDeformation(0.0F))
                .texOffs(76, 76).addBox(-2F, 4F, -1F, 3F, 8F, 3F, new CubeDeformation(0.0F))
                .texOffs(46, 16).addBox(-2F, 12F, -3F, 3F, 2F, 5F, new CubeDeformation(0.0F)), PartPose.offset(-6F, -14F, 3F));
        PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
                .texOffs(58, 76).addBox(-1F, -4F, -3F, 3F, 8F, 6F, new CubeDeformation(0.0F))
                .texOffs(0, 78).addBox(-1F, 4F, -1F, 3F, 8F, 3F, new CubeDeformation(0.0F))
                .texOffs(62, 16).addBox(-1F, 12F, -3F, 3F, 2F, 5F, new CubeDeformation(0.0F)), PartPose.offset(6F, -14F, 3F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    private static float seconds(net.minecraft.world.entity.AnimationState state, float age) {
        state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F;
    }

    @Override public void setupAnim(SpeedonEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float still = 1 - amount;
        float gait = swing * 0.75F;
        // A gallop: the front and back legs of each side swing opposite, the body pitching with every stride.
        arm1.xRot = Mth.cos(gait) * 1.1F * amount; arm2.xRot = Mth.cos(gait + Mth.PI) * 1.1F * amount;
        leg1.xRot = Mth.cos(gait + Mth.PI) * 1.2F * amount; leg2.xRot = Mth.cos(gait) * 1.2F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 2F * amount;
        body.xRot = Mth.sin(gait * 2) * 0.05F * amount;
        // At speed the neck stretches forward and the tail streams straight back; idle, the tail sways.
        neck.xRot = 0.35F * amount + Mth.sin(age * 0.06F) * 0.04F * still;
        head.xRot = -0.3F * amount + pitch * Mth.DEG_TO_RAD * 0.5F;
        neck.yRot = yaw * Mth.DEG_TO_RAD * 0.4F; head.yRot = yaw * Mth.DEG_TO_RAD * 0.3F;
        tail.xRot = 0.25F * amount + Mth.sin(age * 0.07F) * 0.05F * still;
        tail.yRot = Mth.sin(gait) * 0.15F * amount + Mth.sin(age * 0.05F) * 0.12F * still;
        tailTip.yRot = Mth.sin(gait - 0.8F) * 0.2F * amount + Mth.sin(age * 0.05F - 0.6F) * 0.15F * still;
        // The strike: the neck snaps forward and the head darts at its prey.
        if (attackTime > 0) {
            float strike = Mth.sin(attackTime * Mth.PI);
            neck.xRot += 0.5F * strike; head.xRot += 0.3F * strike; body.xRot += 0.1F * strike;
        }
        HurtReaction.recoil(this, entity, age);
    }
}
