package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.GigaLurkerEntity;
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
 * Giga Lurker: a Grim Lurker grown to monstrous size (model by the author), drawn at 2.75 times its size. Its four
 * long legs step in pairs like a spider's, the fangs in front strike, and the head rears back and lunges to spit.
 */
public class GigaLurkerModel extends HierarchicalModel<GigaLurkerEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "giga_lurker"), "main");
    final ModelPart root, bounce, head, body, arm1, arm2, leg1, leg2, leg3, leg4;

    public GigaLurkerModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce"); head = bounce.getChild("head"); body = bounce.getChild("body");
        arm1 = bounce.getChild("arm1"); arm2 = bounce.getChild("arm2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2"); leg3 = bounce.getChild("leg3"); leg4 = bounce.getChild("leg4");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition head = bounce.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(60, 90).addBox(-6F, -12F, -10F, 12F, 12F, 16F, new CubeDeformation(0.0F))
                .texOffs(100, 133).addBox(-11F, -16F, -4F, 8F, 4F, 4F, new CubeDeformation(0.0F))
                .texOffs(116, 86).addBox(-19F, -12F, -4F, 12F, 2F, 4F, new CubeDeformation(0.0F))
                .texOffs(124, 133).addBox(4F, -16F, -4F, 8F, 4F, 4F, new CubeDeformation(0.0F))
                .texOffs(116, 92).addBox(8F, -12F, -4F, 12F, 2F, 4F, new CubeDeformation(0.0F))
                .texOffs(108, 0).addBox(-4F, -8F, -27F, 8F, 7F, 17F, new CubeDeformation(0.0F))
                .texOffs(112, 86).addBox(-4F, -1F, -13F, 0.0F, 3F, 1F, new CubeDeformation(0.0F))
                .texOffs(114, 86).addBox(4F, -1F, -13F, 0.0F, 3F, 1F, new CubeDeformation(0.0F))
                .texOffs(108, 46).addBox(4F, -1F, -12F, 0.0F, 1F, 1F, new CubeDeformation(0.0F))
                .texOffs(110, 46).addBox(4F, -1F, -14.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(112, 46).addBox(4F, -1F, -17.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(114, 46).addBox(-4F, -1F, -18F, 0.0F, 1F, 1F, new CubeDeformation(0.0F))
                .texOffs(106, 120).addBox(-3.5F, -1F, -27F, 1.0F, 1F, 0.0F, new CubeDeformation(0.0F))
                .texOffs(102, 118).addBox(-2.5F, -1F, -27F, 1.0F, 3F, 0.0F, new CubeDeformation(0.0F))
                .texOffs(104, 118).addBox(-0.5F, -1F, -27F, 1.0F, 3F, 0.0F, new CubeDeformation(0.0F))
                .texOffs(100, 118).addBox(1.5F, -1F, -27F, 1.0F, 3F, 0.0F, new CubeDeformation(0.0F))
                .texOffs(108, 120).addBox(2.5F, -1F, -27F, 1.0F, 1F, 0.0F, new CubeDeformation(0.0F))
                .texOffs(116, 46).addBox(-4F, -1F, -15F, 0.0F, 1F, 1F, new CubeDeformation(0.0F))
                .texOffs(118, 46).addBox(-4F, -1F, -12F, 0.0F, 1F, 1F, new CubeDeformation(0.0F))
                .texOffs(136, 117).addBox(4F, -1F, -15.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(138, 117).addBox(4F, -1F, -18.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(60, 144).addBox(4F, -1F, -21.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(106, 118).addBox(4F, -1F, -20.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(120, 46).addBox(-4F, -1F, -20.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(66, 144).addBox(-4F, -1F, -21.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(144, 61).addBox(4F, -1F, -24.3F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(108, 118).addBox(4F, -1F, -23.3F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(112, 118).addBox(-4F, -1F, -23.3F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(64, 144).addBox(-4F, -1F, -24.3F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(62, 144).addBox(4F, -1F, -26.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(110, 118).addBox(4F, -1F, -25.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(144, 65).addBox(-4F, -1F, -26.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(114, 118).addBox(-4F, -1F, -25.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
                .texOffs(56, 144).addBox(-4F, -1F, -16F, 0.0F, 3F, 1F, new CubeDeformation(0.0F))
                .texOffs(58, 144).addBox(-4F, -1F, -19F, 0.0F, 3F, 1F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -42F, -24F));
        head.addOrReplaceChild("head_r1", CubeListBuilder.create().texOffs(120, 141).addBox(-5F, -3F, -3F, 6F, 3F, 5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -12F, -13F, -1.5708F, 0.6981F, -1.5708F));
        head.addOrReplaceChild("head_r2", CubeListBuilder.create().texOffs(140, 127).addBox(-1F, 1F, -2.0F, 10F, 1F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -12F, -11.5F, -1.5708F, 0.6981F, -1.5708F));
        head.addOrReplaceChild("head_r3", CubeListBuilder.create().texOffs(108, 29).addBox(-1F, 0.0F, -2F, 12F, 2F, 5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -12F, 8F, 1.5708F, -0.6981F, -1.5708F));
        head.addOrReplaceChild("head_r4", CubeListBuilder.create().texOffs(116, 98).addBox(-5F, -4F, -2F, 8F, 4F, 5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -12F, 8F, 1.5708F, -0.6981F, -1.5708F));
        PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 48).addBox(-8F, -26F, -14F, 16F, 12F, 30F, new CubeDeformation(0.0F))
                .texOffs(0, 0).addBox(-12F, -32F, 16F, 24F, 18F, 30F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(0, 90).addBox(-6F, -13F, -37.2F, 12F, 12F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r2", CubeListBuilder.create().texOffs(92, 48).addBox(-4F, -10.0F, -7.0F, 8F, 10.0F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -37.6181F, -27.7186F, -1.309F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r3", CubeListBuilder.create().texOffs(108, 36).addBox(-1F, 0.0F, -1F, 15F, 2F, 3F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -34F, -16F, 1.5708F, -0.3491F, -1.5708F));
        body.addOrReplaceChild("body_r4", CubeListBuilder.create().texOffs(92, 76).addBox(-1F, 0.0F, -1F, 26F, 2F, 3F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -27F, -11F, 1.5708F, -0.3491F, -1.5708F));
        body.addOrReplaceChild("body_r5", CubeListBuilder.create().texOffs(92, 81).addBox(-1F, 0.0F, -1F, 26F, 2F, 3F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -27F, -3F, 1.5708F, -0.3491F, -1.5708F));
        body.addOrReplaceChild("body_r6", CubeListBuilder.create().texOffs(108, 24).addBox(-1F, 0.0F, -1F, 24F, 2F, 3F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -24F, 5F, 1.5708F, -0.3491F, -1.5708F));
        PartDefinition arm1 = bounce.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-8F, -24F, -10F));
        arm1.addOrReplaceChild("arm1_r1", CubeListBuilder.create().texOffs(20, 120).addBox(-3F, -2.5F, -2.5F, 4F, 6F, 6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r2", CubeListBuilder.create().texOffs(40, 120).addBox(-1F, -0.5F, -10.5F, 2F, 4F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r3", CubeListBuilder.create().texOffs(144, 41).addBox(-1F, -8.5F, -10.5F, 2F, 8F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r4", CubeListBuilder.create().texOffs(0, 134).addBox(-2.4F, -10.5F, -16.5F, 2.0F, 2F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r5", CubeListBuilder.create().texOffs(136, 107).addBox(0.4F, -10.5F, -16.5F, 2.0F, 2F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
        PartDefinition arm2 = bounce.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(8F, -24F, -10F));
        arm2.addOrReplaceChild("arm2_r1", CubeListBuilder.create().texOffs(100, 121).addBox(-1F, -2.5F, -2.5F, 4F, 6F, 6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r2", CubeListBuilder.create().texOffs(120, 121).addBox(-1F, -0.5F, -10.5F, 2F, 4F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r3", CubeListBuilder.create().texOffs(144, 51).addBox(-1F, -8.5F, -10.5F, 2F, 8F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r4", CubeListBuilder.create().texOffs(140, 117).addBox(0.4F, -10.5F, -16.5F, 2.0F, 2F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r5", CubeListBuilder.create().texOffs(100, 141).addBox(-2.4F, -10.5F, -16.5F, 2.0F, 2F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
        PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
                .texOffs(20, 132).addBox(-4F, -2F, -4F, 4F, 6F, 6F, new CubeDeformation(0.0F))
                .texOffs(24, 144).addBox(-10F, 0.0F, -2F, 6F, 2F, 2F, new CubeDeformation(0.0F))
                .texOffs(116, 107).addBox(-18F, -6F, -4F, 4F, 8F, 6F, new CubeDeformation(0.0F))
                .texOffs(142, 141).addBox(-16F, 2F, -2F, 2F, 18F, 2F, new CubeDeformation(0.0F)), PartPose.offset(-8F, -20F, 0.0F));
        leg1.addOrReplaceChild("leg1_r1", CubeListBuilder.create().texOffs(92, 86).addBox(-6F, -3F, -1F, 8F, 2F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12F, 1F, -1F, 0.0F, 0.0F, 0.7854F));
        PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
                .texOffs(40, 132).addBox(0.0F, -2F, -4F, 4F, 6F, 6F, new CubeDeformation(0.0F))
                .texOffs(144, 33).addBox(4F, 0.0F, -2F, 6F, 2F, 2F, new CubeDeformation(0.0F))
                .texOffs(60, 118).addBox(14F, -6F, -4F, 4F, 8F, 6F, new CubeDeformation(0.0F))
                .texOffs(0, 144).addBox(14F, 2F, -2F, 2F, 18F, 2F, new CubeDeformation(0.0F)), PartPose.offset(8F, -20F, 0.0F));
        leg2.addOrReplaceChild("leg2_r1", CubeListBuilder.create().texOffs(142, 29).addBox(-2F, -3F, -1F, 8F, 2F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(12F, 1F, -1F, 0.0F, 0.0F, -0.7854F));
        PartDefinition leg3 = bounce.addOrReplaceChild("leg3", CubeListBuilder.create()
                .texOffs(60, 132).addBox(-4F, -2F, -4F, 4F, 6F, 6F, new CubeDeformation(0.0F))
                .texOffs(144, 37).addBox(-10F, 0.0F, -2F, 6F, 2F, 2F, new CubeDeformation(0.0F))
                .texOffs(80, 118).addBox(-18F, -6F, -4F, 4F, 8F, 6F, new CubeDeformation(0.0F))
                .texOffs(8, 144).addBox(-16F, 2F, -2F, 2F, 18F, 2F, new CubeDeformation(0.0F)), PartPose.offset(-8F, -20F, 10F));
        leg3.addOrReplaceChild("leg3_r1", CubeListBuilder.create().texOffs(142, 98).addBox(-6F, -3F, -1F, 8F, 2F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12F, 1F, -1F, 0.0F, 0.0F, 0.7854F));
        PartDefinition leg4 = bounce.addOrReplaceChild("leg4", CubeListBuilder.create()
                .texOffs(80, 132).addBox(0.0F, -2F, -4F, 4F, 6F, 6F, new CubeDeformation(0.0F))
                .texOffs(40, 144).addBox(4F, 0.0F, -2F, 6F, 2F, 2F, new CubeDeformation(0.0F))
                .texOffs(0, 120).addBox(14F, -6F, -4F, 4F, 8F, 6F, new CubeDeformation(0.0F))
                .texOffs(16, 144).addBox(14F, 2F, -2F, 2F, 18F, 2F, new CubeDeformation(0.0F)), PartPose.offset(8F, -20F, 10F));
        leg4.addOrReplaceChild("leg4_r1", CubeListBuilder.create().texOffs(142, 102).addBox(-2F, -3F, -1F, 8F, 2F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(12F, 1F, -1F, 0.0F, 0.0F, -0.7854F));
        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override public ModelPart root() { return root; }

    private static float seconds(net.minecraft.world.entity.AnimationState state, float age) {
        state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F;
    }

    @Override public void setupAnim(GigaLurkerEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float still = 1 - amount;
        float gait = swing * 0.5F;
        // A spider's gait: the legs move in diagonal pairs, swinging forward and lifting off the ground as they do.
        ModelPart[] legs = {leg1, leg2, leg3, leg4};
        float[] phase = {0, Mth.PI, Mth.PI, 0};
        for (int i = 0; i < 4; i++) {
            float side = legs[i].x < 0 ? 1 : -1;   // the lift is a roll toward the body, so its sign follows the side
            legs[i].yRot = Mth.cos(gait + phase[i]) * 0.35F * amount * side;
            legs[i].zRot = side * Math.max(0, Mth.sin(gait + phase[i])) * 0.3F * amount;
        }
        bounce.y -= Math.abs(Mth.sin(gait * 2)) * 0.8F * amount;
        // Idle: the fangs work slowly and the head sways, scenting the air.
        float idle = Mth.sin(age * 0.07F);
        arm1.xRot = idle * 0.08F; arm2.xRot = -idle * 0.08F;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.25F + Mth.sin(age * 0.03F) * 0.06F * still;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.2F;
        body.xRot = idle * 0.015F;
        // The bite: the fangs rear up and stab down.
        if (attackTime > 0) {
            float t = attackTime, rear = t < 0.4F ? t / 0.4F : 0, stab = t < 0.4F ? 0 : Mth.sin((t - 0.4F) / 0.6F * Mth.PI);
            arm1.xRot += -0.6F * rear + 0.7F * stab; arm2.xRot += -0.6F * rear + 0.7F * stab;
            head.xRot += 0.12F * stab;
        }
        // The spit: the head rears back, then lunges forward as the venom flies.
        if (entity.spitAnimation.isStarted()) {
            float t = seconds(entity.spitAnimation, age);
            if (t > 1.0F) entity.spitAnimation.stop();
            else {
                float rear = Math.min(1, t / 0.6F) * (t < 0.6F ? 1 : 0), lunge = t >= 0.6F ? Mth.sin((t - 0.6F) / 0.4F * Mth.PI) : 0;
                head.xRot += -0.25F * rear + 0.2F * lunge; body.xRot += -0.04F * rear + 0.03F * lunge;
            }
        }
        HurtReaction.recoil(this, entity, age);
    }
}
