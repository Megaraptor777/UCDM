package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.JumpyLurkerEntity;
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
 * Jumpy Lurker, the small, leaping cousin of the Grim Lurker (Blockbench export inside a "bounce" pivot).
 */
public class JumpyLurkerModel extends HierarchicalModel<JumpyLurkerEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "jumpy_lurker"), "main");
    final ModelPart root, bounce, head, body, arm1, arm2, leg1, leg2, leg3, leg4;

    public JumpyLurkerModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        head = bounce.getChild("head");
        body = bounce.getChild("body");
        arm1 = bounce.getChild("arm1");
        arm2 = bounce.getChild("arm2");
        leg1 = bounce.getChild("leg1");
        leg2 = bounce.getChild("leg2");
        leg3 = bounce.getChild("leg3");
        leg4 = bounce.getChild("leg4");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition head = bounce.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(60, 90).addBox(-6F, -12F, -10F, 12F, 12F, 16F, new CubeDeformation(0.0F))
				.texOffs(108, 0).addBox(-4F, -8F, -20F, 8F, 7F, 10F, new CubeDeformation(0.0F))
				.texOffs(104, 118).addBox(-4F, -1F, -13F, 0.0F, 3F, 1F, new CubeDeformation(0.0F))
				.texOffs(110, 118).addBox(4F, -1F, -13F, 0.0F, 3F, 1F, new CubeDeformation(0.0F))
				.texOffs(92, 88).addBox(4F, -1F, -12F, 0.0F, 1F, 1F, new CubeDeformation(0.0F))
				.texOffs(94, 88).addBox(4F, -1F, -14.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(96, 88).addBox(4F, -1F, -17.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(98, 88).addBox(-4F, -1F, -18F, 0.0F, 1F, 1F, new CubeDeformation(0.0F))
				.texOffs(104, 88).addBox(-2.5F, -1F, -20F, 1.0F, 1F, 0.0F, new CubeDeformation(0.0F))
				.texOffs(108, 45).addBox(-1.5F, -1F, -20F, 1.0F, 3F, 0.0F, new CubeDeformation(0.0F))
				.texOffs(110, 45).addBox(0.5F, -1F, -20F, 1.0F, 3F, 0.0F, new CubeDeformation(0.0F))
				.texOffs(104, 89).addBox(1.5F, -1F, -20F, 1.0F, 1F, 0.0F, new CubeDeformation(0.0F))
				.texOffs(100, 88).addBox(-4F, -1F, -15F, 0.0F, 1F, 1F, new CubeDeformation(0.0F))
				.texOffs(102, 88).addBox(-4F, -1F, -12F, 0.0F, 1F, 1F, new CubeDeformation(0.0F))
				.texOffs(112, 118).addBox(4F, -1F, -15.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(114, 118).addBox(4F, -1F, -18.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(106, 118).addBox(-4F, -1F, -16F, 0.0F, 3F, 1F, new CubeDeformation(0.0F))
				.texOffs(108, 118).addBox(-4F, -1F, -19F, 0.0F, 3F, 1F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -42F, -24F));
		PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 48).addBox(-8F, -26F, -14F, 16F, 12F, 30F, new CubeDeformation(0.0F))
				.texOffs(0, 0).addBox(-12F, -32F, 16F, 24F, 18F, 30F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(0, 90).addBox(-6F, -13F, -37.2F, 12F, 12F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r2", CubeListBuilder.create().texOffs(92, 48).addBox(-4F, -10.0F, -7.0F, 8F, 10.0F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -37.6181F, -27.7186F, -1.309F, 0.0F, 0.0F));
		PartDefinition arm1 = bounce.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-8F, -24F, -10F));
		arm1.addOrReplaceChild("arm1_r1", CubeListBuilder.create().texOffs(84, 118).addBox(-3F, -2.5F, -2.5F, 4F, 6F, 6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("arm1_r2", CubeListBuilder.create().texOffs(0, 120).addBox(-1F, -0.5F, -10.5F, 2F, 4F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("arm1_r3", CubeListBuilder.create().texOffs(52, 132).addBox(-1F, -8.5F, -10.5F, 2F, 8F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("arm1_r4", CubeListBuilder.create().texOffs(128, 17).addBox(-2.4F, -10.5F, -16.5F, 2.0F, 2F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("arm1_r5", CubeListBuilder.create().texOffs(128, 27).addBox(0.4F, -10.5F, -16.5F, 2.0F, 2F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		PartDefinition arm2 = bounce.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(8F, -24F, -10F));
		arm2.addOrReplaceChild("arm2_r1", CubeListBuilder.create().texOffs(20, 120).addBox(-1F, -2.5F, -2.5F, 4F, 6F, 6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("arm2_r2", CubeListBuilder.create().texOffs(40, 120).addBox(-1F, -0.5F, -10.5F, 2F, 4F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("arm2_r3", CubeListBuilder.create().texOffs(116, 136).addBox(-1F, -8.5F, -10.5F, 2F, 8F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("arm2_r4", CubeListBuilder.create().texOffs(128, 37).addBox(0.4F, -10.5F, -16.5F, 2.0F, 2F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("arm2_r5", CubeListBuilder.create().texOffs(80, 130).addBox(-2.4F, -10.5F, -16.5F, 2.0F, 2F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
				.texOffs(124, 76).addBox(-4F, -2F, -4F, 4F, 6F, 6F, new CubeDeformation(0.0F))
				.texOffs(136, 96).addBox(-10F, 0.0F, -2F, 6F, 2F, 2F, new CubeDeformation(0.0F))
				.texOffs(108, 17).addBox(-18F, -6F, -4F, 4F, 8F, 6F, new CubeDeformation(0.0F))
				.texOffs(0, 132).addBox(-16F, 2F, -2F, 2F, 18F, 2F, new CubeDeformation(0.0F)), PartPose.offset(-8F, -20F, 0.0F));
		leg1.addOrReplaceChild("leg1_r1", CubeListBuilder.create().texOffs(32, 132).addBox(-6F, -3F, -1F, 8F, 2F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12F, 1F, -1F, 0.0F, 0.0F, 0.7854F));
		PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
				.texOffs(104, 124).addBox(0.0F, -2F, -4F, 4F, 6F, 6F, new CubeDeformation(0.0F))
				.texOffs(100, 136).addBox(4F, 0.0F, -2F, 6F, 2F, 2F, new CubeDeformation(0.0F))
				.texOffs(108, 31).addBox(14F, -6F, -4F, 4F, 8F, 6F, new CubeDeformation(0.0F))
				.texOffs(8, 132).addBox(14F, 2F, -2F, 2F, 18F, 2F, new CubeDeformation(0.0F)), PartPose.offset(8F, -20F, 0.0F));
		leg2.addOrReplaceChild("leg2_r1", CubeListBuilder.create().texOffs(32, 136).addBox(-2F, -3F, -1F, 8F, 2F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(12F, 1F, -1F, 0.0F, 0.0F, -0.7854F));
		PartDefinition leg3 = bounce.addOrReplaceChild("leg3", CubeListBuilder.create()
				.texOffs(124, 124).addBox(-4F, -2F, -4F, 4F, 6F, 6F, new CubeDeformation(0.0F))
				.texOffs(136, 100).addBox(-10F, 0.0F, -2F, 6F, 2F, 2F, new CubeDeformation(0.0F))
				.texOffs(116, 88).addBox(-18F, -6F, -4F, 4F, 8F, 6F, new CubeDeformation(0.0F))
				.texOffs(16, 132).addBox(-16F, 2F, -2F, 2F, 18F, 2F, new CubeDeformation(0.0F)), PartPose.offset(-8F, -20F, 10F));
		leg3.addOrReplaceChild("leg3_r1", CubeListBuilder.create().texOffs(136, 88).addBox(-6F, -3F, -1F, 8F, 2F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12F, 1F, -1F, 0.0F, 0.0F, 0.7854F));
		PartDefinition leg4 = bounce.addOrReplaceChild("leg4", CubeListBuilder.create()
				.texOffs(60, 126).addBox(0.0F, -2F, -4F, 4F, 6F, 6F, new CubeDeformation(0.0F))
				.texOffs(136, 104).addBox(4F, 0.0F, -2F, 6F, 2F, 2F, new CubeDeformation(0.0F))
				.texOffs(116, 102).addBox(14F, -6F, -4F, 4F, 8F, 6F, new CubeDeformation(0.0F))
				.texOffs(24, 132).addBox(14F, 2F, -2F, 2F, 18F, 2F, new CubeDeformation(0.0F)), PartPose.offset(8F, -20F, 10F));
		leg4.addOrReplaceChild("leg4_r1", CubeListBuilder.create().texOffs(136, 92).addBox(-2F, -3F, -1F, 8F, 2F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(12F, 1F, -1F, 0.0F, 0.0F, -0.7854F));
        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override public ModelPart root() { return root; }

    /** Legs on the model's -x side (leg1, leg3) lift with +zRot; the other side is mirrored. */
    private static void stride(ModelPart leg, float phase, float amount, boolean minusX) {
        float side = minusX ? 1 : -1;
        leg.yRot += Mth.sin(phase) * 0.4F * amount * side;
        leg.zRot += Math.max(0, Mth.cos(phase)) * 0.45F * amount * side;
    }

    /**
     * Scuttles in diagonal pairs and scrambles up walls like the Grim Lurker, crouches before a leap and flies with its
     * legs stretched back and claws forward, swipes with both claws and rears its head back to spit venom.
     */
    @Override public void setupAnim(JumpyLurkerEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float partial = Mth.frac(age);
        float climb = Mth.lerp(partial, entity.climbBlendO, entity.climbBlend), air = Mth.lerp(partial, entity.airBlendO, entity.airBlend);
        float walk = amount * (1 - climb) * (1 - air), still = Math.max(0, 1 - amount - climb - air);
        float gait = swing * 0.8F, scramble = age * 0.5F;
        stride(leg1, gait, walk, true); stride(leg4, gait, walk, false);
        stride(leg3, gait + Mth.PI, walk, true); stride(leg2, gait + Mth.PI, walk, false);
        stride(leg1, scramble, 0.8F * climb, true); stride(leg4, scramble, 0.8F * climb, false);
        stride(leg3, scramble + Mth.PI, 0.8F * climb, true); stride(leg2, scramble + Mth.PI, 0.8F * climb, false);
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.6F * walk;
        bounce.xRot = -0.35F * climb;
        // Mid-air: legs swept back, claws thrown forward, body pitched along the arc.
        for (ModelPart leg : new ModelPart[]{leg1, leg2, leg3, leg4}) leg.xRot += 0.7F * air;
        leg1.zRot += 0.3F * air; leg3.zRot += 0.3F * air; leg2.zRot -= 0.3F * air; leg4.zRot -= 0.3F * air;
        arm1.xRot -= 0.9F * air; arm2.xRot -= 0.9F * air;
        bounce.xRot += 0.25F * air;
        // Crouch before the leap.
        float crouch = Mth.lerp(partial, entity.crouchO, entity.crouch);
        bounce.y += 4 * crouch;
        for (ModelPart leg : new ModelPart[]{leg1, leg3}) leg.zRot += 0.35F * crouch;
        for (ModelPart leg : new ModelPart[]{leg2, leg4}) leg.zRot -= 0.35F * crouch;
        float pulse = Mth.sin(age * 0.12F) * 0.04F * still;
        body.yScale = 1 + pulse;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.8F + Mth.sin(age * 0.05F) * 0.12F * still;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.6F + Mth.sin(age * 0.08F) * 0.06F;
        float flex = Mth.sin(age * 0.13F) * 0.08F * still;
        arm1.xRot += Mth.sin(age * 0.09F) * 0.06F - flex + Mth.sin(gait) * 0.2F * walk;
        arm2.xRot += Mth.sin(age * 0.09F + 1) * 0.06F - flex - Mth.sin(gait) * 0.2F * walk;
        float a = attackTime;
        if (a > 0) {
            float raise = a < 0.35F ? a / 0.35F : 1 - (a - 0.35F) / 0.65F;
            float slam = a < 0.35F ? 0 : Mth.sin((a - 0.35F) / 0.65F * Mth.PI);
            arm1.xRot += -0.9F * raise + 0.8F * slam; arm2.xRot += -0.9F * raise + 0.8F * slam;
            head.xRot += 0.3F * slam - 0.2F * raise;
            bounce.z -= 2.5F * slam;
        }
        if (entity.spitAnimation.isStarted()) {
            entity.spitAnimation.updateTime(age, 1);
            float t = entity.spitAnimation.getAccumulatedTime() / 1000F / 0.8F;
            if (t >= 1) entity.spitAnimation.stop();
            else {
                float back = t < 0.6F ? Mth.sin(t / 0.6F * Mth.HALF_PI) : 0;
                float thrust = t < 0.6F ? 0 : Mth.sin((t - 0.6F) / 0.4F * Mth.PI);
                head.xRot += -0.45F * back + 0.4F * thrust;
                head.z += 3 * back - 5 * thrust;
                head.yScale = 1 + 0.12F * thrust; head.zScale = 1 + 0.12F * back;
            }
        }
        HurtReaction.recoil(this, entity, age);
    }
}
