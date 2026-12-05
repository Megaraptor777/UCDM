package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.ChupacabraEntity;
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
 * Chupacabra (Blockbench export inside a ground "bounce" pivot), animated in code: a hunched, bounding gallop, a
 * sniffing idle with its head bobbing, a stretched-out pounce in the air and a bite that rears up before snapping down.
 */
public class ChupacabraModel extends HierarchicalModel<ChupacabraEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "chupacabra"), "main");
    private final ModelPart root, bounce, head, body, arm1, arm2, leg1, leg2;

    public ChupacabraModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        head = bounce.getChild("head"); body = bounce.getChild("body");
        arm1 = bounce.getChild("arm1"); arm2 = bounce.getChild("arm2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
		PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition head = bounce.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(30, 24).addBox(-4.0F, -4.0F, -8.0F, 8.0F, 7.0F, 8.0F, new CubeDeformation(0.0F))
				.texOffs(30, 39).addBox(-3.0F, -2.0F, -15.0F, 6.0F, 5.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(56, 48).addBox(-3.0F, 3.0F, -15.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(60, 48).addBox(-1.5F, 3.0F, -15.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(30, 61).addBox(0.5F, 3.0F, -15.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(62, 32).addBox(-3.0F, 3.0F, -10.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(62, 34).addBox(-3.0F, 3.0F, -12.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(62, 36).addBox(-3.0F, 3.0F, -14.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(30, 65).addBox(2.0F, 3.0F, -10.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(64, 48).addBox(2.0F, 3.0F, -12.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(30, 63).addBox(2.0F, 3.0F, -14.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(58, 20).addBox(2.0F, 3.0F, -15.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -16.0F, -9.0F));
		PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.0F, -20.0F, -4.0F, 8.0F, 11.0F, 13.0F, new CubeDeformation(0.0F))
				.texOffs(16, 51).addBox(-3.5F, -18.0F, 9.0F, 7.0F, 8.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(0, 24).addBox(0.0F, -27.0F, -7.0F, 0.0F, 11.0F, 15.0F, new CubeDeformation(0.0F))
				.texOffs(42, 0).addBox(-3.5F, -19.0F, -9.0F, 7.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));
		PartDefinition arm1 = bounce.addOrReplaceChild("arm1", CubeListBuilder.create()
				.texOffs(56, 39).addBox(-2.0F, -2.7833F, -2.3949F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(0, 62).addBox(-2.0F, 2.2167F, -1.3949F, 2.0F, 5.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(34, 51).addBox(-2.0F, 5.2167F, -7.3949F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(10, 62).addBox(-2.0F, 5.2167F, -8.3949F, 2.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.0F, -10.0F, -1.0F));
		PartDefinition arm2 = bounce.addOrReplaceChild("arm2", CubeListBuilder.create()
				.texOffs(58, 11).addBox(0.0F, -2.7833F, -2.3949F, 2.0F, 5.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(62, 20).addBox(0.0F, 2.2167F, -1.3949F, 2.0F, 5.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(50, 51).addBox(0.0F, 5.2167F, -7.3949F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(62, 28).addBox(0.0F, 5.2167F, -8.3949F, 2.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(4.0F, -10.0F, -1.0F));
		PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
				.texOffs(42, 11).addBox(-3.0F, -3.0F, -2.0F, 3.0F, 7.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(34, 59).addBox(-2.0F, 4.0F, -1.0F, 2.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(44, 59).addBox(-2.0F, 11.0F, -3.0F, 2.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.0F, -12.0F, 5.0F));
		PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
				.texOffs(0, 50).addBox(0.0F, -3.0F, -2.0F, 3.0F, 7.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(58, 59).addBox(0.0F, 4.0F, -1.0F, 2.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(16, 61).addBox(0.0F, 11.0F, -3.0F, 2.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(4.0F, -12.0F, 5.0F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    @Override public void setupAnim(ChupacabraEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float still = 1 - amount, gait = swing * 0.62F;
        // Bounding gallop: front pair and hind pair alternate, slightly out of step inside each pair.
        arm1.xRot = Mth.cos(gait) * 1.0F * amount;
        arm2.xRot = Mth.cos(gait + 0.6F) * 1.0F * amount;
        leg1.xRot = Mth.cos(gait + Mth.PI) * 1.1F * amount;
        leg2.xRot = Mth.cos(gait + Mth.PI + 0.6F) * 1.1F * amount;
        bounce.xRot = Mth.sin(gait) * 0.09F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.6F * amount;
        float stretch = 1 + Mth.sin(age * 0.15F) * 0.03F * still + (Math.abs(Mth.sin(gait)) - 0.5F) * 0.08F * amount;
        body.yScale = stretch;
        // Sniffing: quick little nods, head scanning around, lowered while hunting.
        head.yRot = yaw * Mth.DEG_TO_RAD + Mth.sin(age * 0.05F) * 0.2F * still;
        head.xRot = pitch * Mth.DEG_TO_RAD + Mth.sin(age * 0.6F) * 0.04F * still - Mth.sin(gait) * 0.12F * amount;
        if (entity.isAggressive()) { head.xRot += 0.12F; bounce.y += 0.8F; }   // stalking crouch

        // Pounce: stretched out in mid-air, forelegs reaching, hind legs kicked back.
        if (!entity.onGround() && !entity.isInWater()) {
            bounce.xRot -= 0.2F;
            arm1.xRot = arm2.xRot = -1.0F; leg1.xRot = leg2.xRot = 0.9F;
            body.zScale = 1.08F;
        }
        // Bite: rear up and back, then lunge and snap down hard.
        float a = attackTime;
        if (a > 0) {
            if (a < 0.35F) { float t = a / 0.35F; head.xRot -= 0.5F * t; bounce.z += 1.5F * t; bounce.xRot -= 0.12F * t; }
            else {
                float t = (a - 0.35F) / 0.65F, back = 1 - t, snap = Mth.sin(t * Mth.PI);
                head.xRot += 0.45F * snap - 0.5F * back * back * back;
                bounce.z += 1.5F * back * back - 3 * snap; bounce.xRot += 0.15F * snap - 0.12F * back * back;
            }
            arm1.xRot -= Mth.sin(a * Mth.PI) * 0.7F; arm2.xRot -= Mth.sin(a * Mth.PI) * 0.6F;
        }
    }
}
