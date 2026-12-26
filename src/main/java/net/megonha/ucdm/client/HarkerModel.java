package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.HarkerEntity;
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
 * Harker (Blockbench export inside a "bounce" pivot placed under the front paws, so tilting it sits the hind quarters
 * down). Animated in code: trot that turns into a gallop, sitting (ordered or watching a duel), a bristling stance
 * while dueling, a bite, and a sideways slash of the head when it carries a sword.
 */
public class HarkerModel extends HierarchicalModel<HarkerEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "harker"), "main");
    final ModelPart root, bounce, head, body, leg1, leg2, leg3, leg4;

    public HarkerModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        head = bounce.getChild("head"); body = bounce.getChild("body");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");
        leg3 = bounce.getChild("leg3"); leg4 = bounce.getChild("leg4");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
		PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, -5.0F));
		PartDefinition head = bounce.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(46, 24).addBox(-5.0F, -6.0F, -10.0F, 10.0F, 10.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(46, 44).addBox(-3.0F, -3.0F, -18.0F, 6.0F, 6.0F, 8.0F, new CubeDeformation(0.0F))
				.texOffs(64, 74).addBox(2.0F, -10.0F, -4.0F, 3.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(48, 21).addBox(3.0F, -11.0F, -4.0F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(72, 74).addBox(-5.0F, -10.0F, -4.0F, 3.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(54, 21).addBox(-5.0F, -11.0F, -4.0F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -16.0F, -4.0F));
		PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-6.0F, 0.0F, -8.0F, 12.0F, 12.0F, 12.0F, new CubeDeformation(0.0F))
				.texOffs(0, 24).addBox(-5.5F, 1.0F, 4.0F, 11.0F, 11.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -23.0F, 4.0F));
		PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
				.texOffs(14, 69).addBox(-3.05F, 11.8F, -1.5F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(22, 47).addBox(-4.0F, -4.0F, -3.0F, 5.0F, 8.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(-3.0F, -14.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(28, 69).addBox(-5.025F, 2.8309F, 5.6691F, 3.0F, 5.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 3.0F, -2.0F, -0.4363F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(74, 51).addBox(-5.0F, 4.6731F, 0.5254F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 3.0F, -2.0F, 0.4363F, 0.0F, 0.0F));
		leg1.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(0, 61).addBox(-5.5F, 0.6731F, -0.4746F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 3.0F, -2.0F, 0.4363F, 0.0F, 0.0F));
		PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
				.texOffs(0, 47).addBox(-1.0F, -4.0F, -3.0F, 5.0F, 8.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(0, 69).addBox(0.05F, 11.8F, -1.5F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(3.0F, -14.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(74, 44).addBox(4.0F, 4.6731F, 0.5254F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, 3.0F, -2.0F, 0.4363F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(48, 13).addBox(3.5F, 0.6731F, -0.4746F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, 3.0F, -2.0F, 0.4363F, 0.0F, 0.0F));
		leg2.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(66, 66).addBox(4.025F, 2.8309F, 5.6691F, 3.0F, 5.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, 3.0F, -2.0F, -0.4363F, 0.0F, 0.0F));
		PartDefinition leg3 = bounce.addOrReplaceChild("leg3", CubeListBuilder.create()
				.texOffs(70, 0).addBox(-3.05F, 11.8F, -1.5F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(48, 0).addBox(-4.0F, -3.0F, -3.0F, 5.0F, 7.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(-3.0F, -14.0F, 15.0F));
		leg3.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(32, 61).addBox(-5.025F, -0.9726F, 13.8259F, 3.0F, 5.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 3.0F, -11.0F, -0.4363F, 0.0F, 0.0F));
		leg3.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(40, 71).addBox(-5.0F, 8.4766F, 8.6821F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 3.0F, -11.0F, 0.4363F, 0.0F, 0.0F));
		leg3.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(16, 61).addBox(-5.5F, 4.4766F, 7.6821F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.0F, 3.0F, -11.0F, 0.4363F, 0.0F, 0.0F));
		PartDefinition leg4 = bounce.addOrReplaceChild("leg4", CubeListBuilder.create()
				.texOffs(44, 58).addBox(-1.0F, -3.0F, -3.0F, 5.0F, 7.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(70, 6).addBox(0.05F, 11.8F, -1.5F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(3.0F, -14.0F, 15.0F));
		leg4.addOrReplaceChild("cube_r10", CubeListBuilder.create().texOffs(52, 71).addBox(4.0F, 8.4766F, 8.6821F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, 3.0F, -11.0F, 0.4363F, 0.0F, 0.0F));
		leg4.addOrReplaceChild("cube_r11", CubeListBuilder.create().texOffs(64, 13).addBox(3.5F, 4.4766F, 7.6821F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, 3.0F, -11.0F, 0.4363F, 0.0F, 0.0F));
		leg4.addOrReplaceChild("cube_r12", CubeListBuilder.create().texOffs(66, 58).addBox(4.025F, -0.9726F, 13.8259F, 3.0F, 5.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-4.0F, 3.0F, -11.0F, -0.4363F, 0.0F, 0.0F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    @Override public void setupAnim(HarkerEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float still = 1 - amount;
        boolean ridden = entity.isVehicle();
        // Trot (diagonal pairs) blending into a gallop (front pair, then hind pair) as it speeds up.
        float gallop = Mth.clamp((amount - 0.55F) / 0.35F, 0, 1);
        // One fixed stride frequency: limbSwing is a running total, so scaling it by a speed-dependent factor would
        // make the phase jump every frame the speed changes (the legs would shake instead of walking).
        float gait = swing * 0.55F;
        float swingAmp = 0.95F * amount;
        float trot1 = Mth.cos(gait), trot2 = Mth.cos(gait + Mth.PI);
        float front = Mth.cos(gait), back = Mth.cos(gait + Mth.PI * 0.8F);
        leg1.xRot = Mth.lerp(gallop, trot1, front) * swingAmp;
        leg4.xRot = Mth.lerp(gallop, trot1, back) * swingAmp;
        leg2.xRot = Mth.lerp(gallop, trot2, front * 0.9F) * swingAmp;
        leg3.xRot = Mth.lerp(gallop, trot2, back * 0.9F) * swingAmp;
        bounce.y -= Math.abs(Mth.sin(gait)) * (0.8F + 1.6F * gallop) * amount;
        bounce.xRot = Mth.sin(gait) * 0.07F * gallop * amount;
        float breathe = Mth.sin(age * (entity.getTarget() != null || ridden ? 0.3F : 0.1F)) * 0.03F * still;
        body.yScale = 1 + breathe; body.xScale = 1 - breathe * 0.5F;
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD - Mth.sin(gait) * 0.1F * amount;
        if (ridden) head.xRot -= 0.15F;   // proud, head up while carrying its owner

        if (entity.isDueling()) {
            // Squared up: front low, rump high, head shaking with a growl.
            bounce.xRot += 0.12F; head.xRot -= 0.15F;
            head.zRot = Mth.sin(age * 1.4F) * 0.05F;
            body.xScale = 1.05F;
        }
        float sit = Mth.lerp(Mth.frac(age), entity.sitBlendO, entity.sitBlend);
        if (sit > 0) {
            // Hind quarters down on the ground, front legs straight, head up; blended in over half a second.
            float w = sit * sit * (3 - 2 * sit);
            bounce.xRot = Mth.lerp(w, bounce.xRot, -0.45F);
            bounce.y = Mth.lerp(w, bounce.y, 24);
            leg1.xRot = Mth.lerp(w, leg1.xRot, 0.45F); leg2.xRot = Mth.lerp(w, leg2.xRot, 0.45F);
            leg3.xRot = Mth.lerp(w, leg3.xRot, -0.67F); leg4.xRot = Mth.lerp(w, leg4.xRot, -0.67F);
            head.xRot = Mth.lerp(w, head.xRot, 0.3F + pitch * Mth.DEG_TO_RAD * 0.5F);
            if (entity.isWatching()) head.zRot += Mth.sin(age * 0.08F) * 0.12F * w;   // following the fight, enthralled
        }
        HurtReaction.recoil(this, entity, age);
        float a = attackTime;
        if (a <= 0) return;
        if (entity.hasSword()) {
            // Sword slash: wind the head to one side, then sweep it across with the whole body twisting along.
            float swingHead;
            if (a < 0.3F) swingHead = -0.8F * (a / 0.3F);
            else { float t = (a - 0.3F) / 0.7F; swingHead = Mth.lerp(Mth.sin(Math.min(1, t * 1.6F) * Mth.HALF_PI), -0.8F, 1.0F) * (1 - Math.max(0, t - 0.6F) / 0.4F); }
            head.yRot += swingHead;
            head.zRot += swingHead * 0.35F;
            bounce.yRot += swingHead * 0.25F;
            bounce.z -= Mth.sin(a * Mth.PI) * 2;
            leg1.xRot -= Mth.sin(a * Mth.PI) * 0.5F;
        } else {
            // Bite: head reared back, lunge, snap.
            if (a < 0.3F) { float t = a / 0.3F; head.xRot -= 0.45F * t; bounce.z += t; }
            else { float t = (a - 0.3F) / 0.7F, snap = Mth.sin(t * Mth.PI), rest = 1 - t; head.xRot += 0.5F * snap - 0.45F * rest * rest * rest; bounce.z += rest * rest - 3 * snap; }
            leg1.xRot -= Mth.sin(a * Mth.PI) * 0.6F; leg2.xRot -= Mth.sin(a * Mth.PI) * 0.6F;
        }
    }
}
