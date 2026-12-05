package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.BogarasEntity;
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
 * Bogaras, the six-legged electric amphibian (Blockbench export inside a "bounce" pivot), animated in code: a tripod
 * gait on land, folded paddling legs and a weaving body in water, a snapping bite and a convulsing electric shock.
 */
public class BogarasModel extends HierarchicalModel<BogarasEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "bogaras"), "main");
    final ModelPart root, bounce, bogaras, head, body, leg1, leg2, leg3, leg4, leg5, leg6;

    public BogarasModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        bogaras = bounce.getChild("bogaras");
        body = bogaras.getChild("body");
        head = body.getChild("head");
        leg1 = bogaras.getChild("leg1");
        leg2 = bogaras.getChild("leg2");
        leg3 = bogaras.getChild("leg3");
        leg4 = bogaras.getChild("leg4");
        leg5 = bogaras.getChild("leg5");
        leg6 = bogaras.getChild("leg6");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition bogaras = bounce.addOrReplaceChild("bogaras", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
		PartDefinition body = bogaras.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-3F, -2F, -13F, 6F, 8F, 32F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -20F, 4F));
		body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(0, 40).addBox(-3.0F, -2F, -16F, 5.0F, 8F, 16F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 0.0F, -7F, -1.0472F, 0.0F, 0.0F));
		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(1.0F, -10.0F, -14.5F));
		head.addOrReplaceChild("head_r1", CubeListBuilder.create().texOffs(42, 40).addBox(-4F, -5.0615F, -13.609F, 6F, 8.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, -0.5F, -0.3927F, 0.0F, 0.0F));
		PartDefinition leg1 = bogaras.addOrReplaceChild("leg1", CubeListBuilder.create()
				.texOffs(42, 62).addBox(-7.9F, 4.5F, -1.975F, 4.0F, 13.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-3F, -16F, -3F));
		leg1.addOrReplaceChild("leg1_r1", CubeListBuilder.create().texOffs(76, 17).addBox(-1F, 1F, -2F, 4F, 12F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2F, -4F, 0.0F, 0.0F, 0.0F, 0.7854F));
		PartDefinition leg2 = bogaras.addOrReplaceChild("leg2", CubeListBuilder.create()
				.texOffs(58, 62).addBox(3.9F, 4.5F, -1.975F, 4.0F, 13.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(3F, -16F, -3F));
		leg2.addOrReplaceChild("leg2_r1", CubeListBuilder.create().texOffs(32, 79).addBox(-3F, 1F, -2F, 4F, 12F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2F, -4F, 0.0F, 0.0F, 0.0F, -0.7854F));
		PartDefinition leg3 = bogaras.addOrReplaceChild("leg3", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-7.9F, 4.5F, -1.975F, 4.0F, 13.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-3F, -16F, 8F));
		leg3.addOrReplaceChild("leg3_r1", CubeListBuilder.create().texOffs(48, 79).addBox(-1F, 1F, -2F, 4F, 12F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2F, -4F, 0.0F, 0.0F, 0.0F, 0.7854F));
		PartDefinition leg4 = bogaras.addOrReplaceChild("leg4", CubeListBuilder.create()
				.texOffs(16, 64).addBox(3.9F, 4.5F, -1.975F, 4.0F, 13.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(3F, -16F, 8F));
		leg4.addOrReplaceChild("leg4_r1", CubeListBuilder.create().texOffs(64, 79).addBox(-3F, 1F, -2F, 4F, 12F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2F, -4F, 0.0F, 0.0F, 0.0F, -0.7854F));
		PartDefinition leg5 = bogaras.addOrReplaceChild("leg5", CubeListBuilder.create()
				.texOffs(76, 0).addBox(-7.9F, 4.5F, -1.975F, 4.0F, 13.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-3F, -16F, 19F));
		leg5.addOrReplaceChild("leg5_r1", CubeListBuilder.create().texOffs(0, 81).addBox(-1F, 1F, -2F, 4F, 12F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2F, -4F, 0.0F, 0.0F, 0.0F, 0.7854F));
		PartDefinition leg6 = bogaras.addOrReplaceChild("leg6", CubeListBuilder.create()
				.texOffs(74, 62).addBox(3.9F, 4.5F, -1.975F, 4.0F, 13.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(3F, -16F, 19F));
		leg6.addOrReplaceChild("leg6_r1", CubeListBuilder.create().texOffs(80, 79).addBox(-3F, 1F, -2F, 4F, 12F, 4F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2F, -4F, 0.0F, 0.0F, 0.0F, -0.7854F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    /**
     * Tripod gait: legs 1, 4 and 5 step together, then 2, 3 and 6; in water the legs fold back and paddle. The head hangs
     * from the body at the tip of the neck, so whatever the body does, the head stays on the neck.
     */
    @Override public void setupAnim(BogarasEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float swim = Mth.lerp(Mth.frac(age), entity.swimBlendO, entity.swimBlend), walk = amount * (1 - swim);
        float gait = swing * 0.9F;
        ModelPart[] legs = {leg1, leg2, leg3, leg4, leg5, leg6};
        float[] phase = {0, Mth.PI, Mth.PI, 0, 0, Mth.PI};
        for (int i = 0; i < 6; i++) {
            legs[i].xRot = Mth.cos(gait + phase[i]) * 0.6F * walk;
            legs[i].y -= Math.max(0, Mth.sin(gait + phase[i])) * 1.5F * walk;
            // Swimming: folded back along the flanks, paddling in a wave from front to back.
            legs[i].xRot += swim * (1.1F + Mth.sin(age * 0.5F - i * 0.7F) * 0.35F);
        }
        bounce.y -= Math.abs(Mth.sin(gait)) * 0.8F * walk;
        // Undulating body and tilted nose while swimming, a slow breath on land.
        body.yRot = Mth.sin(age * 0.25F) * 0.12F * swim;
        bogaras.xRot = -pitch * Mth.DEG_TO_RAD * 0.5F * swim;
        body.yScale = 1 + Mth.sin(age * 0.08F) * 0.03F * (1 - swim);
        head.yRot = Mth.clamp(yaw * Mth.DEG_TO_RAD * 0.7F, -0.7F, 0.7F) - body.yRot * 0.6F;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.5F * (1 - swim);
        // Bite: the head lunges and snaps.
        if (attackTime > 0) {
            float lunge = Mth.sin(attackTime * Mth.PI);
            head.xRot += 0.45F * lunge; body.xRot += 0.06F * lunge; bounce.z -= 1.5F * lunge;
        }
        // Electric shock: the whole body convulses while the charge is released.
        if (entity.shockAnimation.isStarted()) {
            entity.shockAnimation.updateTime(age, 1);
            float t = entity.shockAnimation.getAccumulatedTime() / 1000F / 0.6F;
            if (t >= 1) entity.shockAnimation.stop();
            else {
                float jolt = (1 - t) * Mth.sin(t * 60);
                bogaras.zRot += 0.08F * jolt; bogaras.xRot += 0.05F * jolt;
                head.xRot -= 0.4F * Mth.sin(t * Mth.PI);
                for (ModelPart leg : legs) leg.zRot += 0.15F * jolt;
            }
        }
    }
}
