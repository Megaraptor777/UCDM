package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.SaurophaganaxEntity;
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
 * Royal Saurophaganax (Blockbench export inside a "bounce" pivot, drawn at four times its size by the renderer). The torso
 * carries the neck (which carries the head and its jaw, hinged at the back of the skull), both little arms and a tail of four segments that
 * follow each other like a whip; the legs hang from the hips. Every move is posed by hand.
 */
public class SaurophaganaxModel extends HierarchicalModel<SaurophaganaxEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "saurophaganax"), "main");
    final ModelPart root, bounce, body, neck, head, jaw, arm1, arm2, leg1, leg2;
    final ModelPart[] tail;

    public SaurophaganaxModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        body = bounce.getChild("body"); neck = body.getChild("neck"); head = neck.getChild("head"); jaw = head.getChild("jaw");
        arm1 = body.getChild("arm1"); arm2 = body.getChild("arm2");
        ModelPart t1 = body.getChild("tail1"), t2 = t1.getChild("tail2"), t3 = t2.getChild("tail3");
        tail = new ModelPart[]{t1, t2, t3, t3.getChild("tail4")};
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.525F, -3F, -2F, 9.0F, 10F, 10F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -18F, 0.0F));
        body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(38, 19).addBox(-4.5F, -5.5F, -3.5F, 9.0F, 10.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 1.7F, -4F, -0.2618F, 0.0F, 0.0F));
        PartDefinition neck = body.addOrReplaceChild("neck", CubeListBuilder.create(), PartPose.offset(0.0F, -1F, -5F));
        neck.addOrReplaceChild("neck_r1", CubeListBuilder.create().texOffs(74, 0).addBox(-4.5F, -5.5F, -2.5F, 3.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 1.45F, -3.75F, -0.2823F, -0.3786F, 0.1068F));
        neck.addOrReplaceChild("neck_r2", CubeListBuilder.create().texOffs(78, 60).addBox(-1.5F, -2.0F, -1.5F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.337F, 0.7504F, -2.1683F, -0.3486F, -0.711F, 0.2329F));
        neck.addOrReplaceChild("neck_r3", CubeListBuilder.create().texOffs(74, 67).addBox(1.5F, -5.5F, -2.5F, 3.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 1.45F, -3.75F, -0.2823F, 0.3786F, -0.1068F));
        neck.addOrReplaceChild("neck_r4", CubeListBuilder.create().texOffs(56, 79).addBox(-1.5F, -2.0F, -1.5F, 3.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.337F, 0.7504F, -2.1683F, -0.3486F, 0.711F, -0.2329F));
        neck.addOrReplaceChild("neck_r5", CubeListBuilder.create().texOffs(0, 39).addBox(-3.0F, -8F, -3.5F, 5.0F, 15F, 7F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -1F, -2.5F, 0.9163F, 0.0F, 0.0F));
        neck.addOrReplaceChild("neck_r6", CubeListBuilder.create().texOffs(0, 61).addBox(-3.0F, 0.0F, -3.5F, 5.0F, 6F, 7F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, -1F, -2.5F, 0.3927F, 0.0F, 0.0F));
        PartDefinition head = neck.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(38, 36).addBox(-3F, -5.5076F, -8.4981F, 6F, 8.0F, 9F, new CubeDeformation(0.0F))
                .texOffs(24, 53).addBox(-2.5F, -4.5076F, -17.4981F, 5.0F, 7.0F, 9F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -4.0436F, -6.5019F));
        head.addOrReplaceChild("head_r1", CubeListBuilder.create().texOffs(68, 36).addBox(-0.5F, -1.5F, -1.5F, 1F, 4.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.5F, -5.5491F, -9.079F, -0.3605F, -0.1486F, 0.1016F));
        head.addOrReplaceChild("head_r2", CubeListBuilder.create().texOffs(24, 69).addBox(-0.5F, -1.5F, -1.5F, 1F, 4.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.5F, -5.5491F, -9.079F, -0.3605F, 0.1486F, -0.1016F));
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(0, 100).addBox(-2.5F, -0.35F, -16.5F, 5.0F, 2.0F, 10F, new CubeDeformation(0.0F))
                .texOffs(0, 113).addBox(-3F, -0.35F, -6.5F, 6F, 2.0F, 7F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 2.8436F, -0.9981F));
        PartDefinition arm1 = body.addOrReplaceChild("arm1", CubeListBuilder.create()
                .texOffs(44, 69).addBox(-0.975F, 0.3F, -2.2F, 2.0F, 4F, 2F, new CubeDeformation(0.0F))
                .texOffs(70, 33).addBox(-0.5F, 4.125F, -7.425F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(-5F, 2.7F, -5.8F));
        arm1.addOrReplaceChild("arm1_r1", CubeListBuilder.create().texOffs(88, 16).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.025F, 0.0F, 0.0F, -0.9599F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r2", CubeListBuilder.create().texOffs(24, 39).addBox(-1F, 0.0F, -2F, 2F, 2F, 5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.3F, -3.2F, -0.2618F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r3", CubeListBuilder.create().texOffs(68, 49).addBox(-1.0F, 0.0F, 0.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 1.9F, -5.4F, -0.7418F, 0.0F, 0.0F));
        arm1.addOrReplaceChild("arm1_r4", CubeListBuilder.create().texOffs(74, 33).addBox(-1.0F, 0.0F, 0.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.1F, 4.125F, -7.325F, 0.0F, 0.2269F, 0.2618F));
        arm1.addOrReplaceChild("arm1_r5", CubeListBuilder.create().texOffs(78, 33).addBox(0.0F, 0.0F, 0.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.1F, 4.125F, -7.325F, 0.0F, -0.2269F, -0.2618F));
        arm1.addOrReplaceChild("arm1_r6", CubeListBuilder.create().texOffs(72, 49).addBox(-1F, 0.0F, 0.0F, 1F, 3.0F, 1F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 1.8F, -5.2F, -0.7109F, -0.2332F, -0.2622F));
        arm1.addOrReplaceChild("arm1_r7", CubeListBuilder.create().texOffs(18, 74).addBox(0.0F, 0.0F, 0.0F, 1F, 3.0F, 1F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 1.8F, -5.2F, -0.7109F, 0.2332F, 0.2622F));
        PartDefinition arm2 = body.addOrReplaceChild("arm2", CubeListBuilder.create()
                .texOffs(88, 40).addBox(-1.025F, 0.3F, -2.2F, 2.0F, 4F, 2F, new CubeDeformation(0.0F))
                .texOffs(68, 82).addBox(-0.5F, 4.125F, -7.425F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(5F, 2.7F, -5.8F));
        arm2.addOrReplaceChild("arm2_r1", CubeListBuilder.create().texOffs(88, 23).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 4.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.025F, 0.0F, 0.0F, -0.9599F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r2", CubeListBuilder.create().texOffs(24, 46).addBox(-1F, 0.0F, -2F, 2F, 2F, 5F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.3F, -3.2F, -0.2618F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r3", CubeListBuilder.create().texOffs(18, 78).addBox(0.0F, 0.0F, 0.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 1.9F, -5.4F, -0.7418F, 0.0F, 0.0F));
        arm2.addOrReplaceChild("arm2_r4", CubeListBuilder.create().texOffs(48, 75).addBox(0.0F, 0.0F, 0.0F, 1F, 3.0F, 1F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 1.8F, -5.2F, -0.7109F, 0.2332F, 0.2622F));
        arm2.addOrReplaceChild("arm2_r5", CubeListBuilder.create().texOffs(44, 75).addBox(-1F, 0.0F, 0.0F, 1F, 3.0F, 1F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 1.8F, -5.2F, -0.7109F, -0.2332F, -0.2622F));
        arm2.addOrReplaceChild("arm2_r6", CubeListBuilder.create().texOffs(82, 33).addBox(0.0F, 0.0F, 0.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.1F, 4.125F, -7.325F, 0.0F, -0.2269F, -0.2618F));
        arm2.addOrReplaceChild("arm2_r7", CubeListBuilder.create().texOffs(68, 79).addBox(-1.0F, 0.0F, 0.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.1F, 4.125F, -7.325F, 0.0F, 0.2269F, 0.2618F));
        PartDefinition tail1 = body.addOrReplaceChild("tail1", CubeListBuilder.create(), PartPose.offset(0.0F, 3F, 7F));
        tail1.addOrReplaceChild("tail1_r1", CubeListBuilder.create().texOffs(0, 20).addBox(-4F, -7F, -7F, 8F, 8F, 11F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 3F, 6F, -0.2182F, 0.0F, 0.0F));
        PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create(), PartPose.offset(0.0F, 3F, 9F));
        tail2.addOrReplaceChild("tail2_r1", CubeListBuilder.create().texOffs(38, 0).addBox(-3F, -5F, -8F, 6F, 7F, 12F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2F, 7F, -0.3927F, 0.0F, 0.0F));
        PartDefinition tail3 = tail2.addOrReplaceChild("tail3", CubeListBuilder.create(), PartPose.offset(0.0F, 4F, 10.5F));
        tail3.addOrReplaceChild("tail3_r1", CubeListBuilder.create().texOffs(52, 53).addBox(-3.0F, -3.0F, -7.0F, 5.0F, 6.0F, 8.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 1.5F, 6.2F, -0.5672F, 0.0F, 0.0F));
        PartDefinition tail4 = tail3.addOrReplaceChild("tail4", CubeListBuilder.create(), PartPose.offset(0.0F, 4F, 6.0F));
        tail4.addOrReplaceChild("tail4_r1", CubeListBuilder.create().texOffs(52, 67).addBox(-2F, -1.0F, -7.0F, 4F, 5.0F, 7.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 1.5F, 6.2F, -0.7854F, 0.0F, 0.0F));
        PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
                .texOffs(18, 82).addBox(-2.2F, 13F, -2F, 1.0F, 1F, 5F, new CubeDeformation(0.0F))
                .texOffs(30, 82).addBox(0.2F, 13F, -2F, 1.0F, 1F, 5F, new CubeDeformation(0.0F))
                .texOffs(0, 88).addBox(-1F, 13F, -2F, 1F, 1F, 5F, new CubeDeformation(0.0F)), PartPose.offset(-4F, -14F, 4F));
        leg1.addOrReplaceChild("leg1_r1", CubeListBuilder.create().texOffs(74, 77).addBox(-2.025F, -6.0F, -1.0F, 3.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 8.35F, -0.725F, 0.6109F, 0.0F, 0.0F));
        leg1.addOrReplaceChild("leg1_r2", CubeListBuilder.create().texOffs(74, 10).addBox(-2F, -6.0F, 0.0F, 3F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 12.45F, 0.625F, 0.1745F, 0.0F, 0.0F));
        leg1.addOrReplaceChild("leg1_r3", CubeListBuilder.create().texOffs(24, 88).addBox(-2F, -1.95F, -0.375F, 3F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 13.6F, 0.775F, -0.0873F, 0.0F, 0.0F));
        leg1.addOrReplaceChild("leg1_r4", CubeListBuilder.create().texOffs(88, 35).addBox(-1.975F, -3.0F, 1.0F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 11.35F, 0.425F, 1.0036F, 0.0F, 0.0F));
        leg1.addOrReplaceChild("leg1_r5", CubeListBuilder.create().texOffs(70, 19).addBox(-2F, -6.0F, -3.0F, 3F, 8.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 3.3F, -1.45F, -0.3927F, 0.0F, 0.0F));
        PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
                .texOffs(86, 10).addBox(1.2F, 13F, -2F, 1.0F, 1F, 5F, new CubeDeformation(0.0F))
                .texOffs(56, 86).addBox(-1.2F, 13F, -2F, 1.0F, 1F, 5F, new CubeDeformation(0.0F))
                .texOffs(12, 88).addBox(0.0F, 13F, -2F, 1F, 1F, 5F, new CubeDeformation(0.0F)), PartPose.offset(4F, -14F, 4F));
        leg2.addOrReplaceChild("leg2_r1", CubeListBuilder.create().texOffs(78, 49).addBox(-0.975F, -6.0F, -1.0F, 3.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 8.35F, -0.725F, 0.6109F, 0.0F, 0.0F));
        leg2.addOrReplaceChild("leg2_r2", CubeListBuilder.create().texOffs(44, 79).addBox(-1F, -6.0F, 0.0F, 3F, 6.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 12.45F, 0.625F, 0.1745F, 0.0F, 0.0F));
        leg2.addOrReplaceChild("leg2_r3", CubeListBuilder.create().texOffs(88, 30).addBox(-1F, -1.95F, -0.375F, 3F, 2.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 13.6F, 0.775F, -0.0873F, 0.0F, 0.0F));
        leg2.addOrReplaceChild("leg2_r4", CubeListBuilder.create().texOffs(36, 88).addBox(-1.025F, -3.0F, 1.0F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 11.35F, 0.425F, 1.0036F, 0.0F, 0.0F));
        leg2.addOrReplaceChild("leg2_r5", CubeListBuilder.create().texOffs(0, 74).addBox(-1F, -6.0F, -3.0F, 3F, 8.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 3.3F, -1.45F, -0.3927F, 0.0F, 0.0F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    private static float window(float t, float start, float end, float ease) {
        if (t <= start || t >= end) return 0;
        return Math.min(1, Math.min((t - start) / ease, (end - t) / ease));
    }
    private static float seconds(net.minecraft.world.entity.AnimationState state, float age) {
        state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F;
    }
    /** The tail swings as a whip: each segment follows the one before it a little later and a little more. */
    private void tailWave(float yaw, float pitch, float phase) {
        for (int i = 0; i < tail.length; i++) {
            tail[i].yRot += yaw * Mth.sin(phase - i * 0.6F) * (0.6F + 0.25F * i);
            tail[i].xRot += pitch * (0.5F + 0.2F * i);
        }
    }
    /**
     * The tail is carried clear of the ground: as drawn its tip dips under the feet, so the chain is lifted a little at
     * the base and the tip; and whatever a pose does, no segment ever bends down past level with the one before it.
     */
    private void liftTail() {
        tail[0].xRot += 0.16F; tail[3].xRot += 0.06F;
        for (ModelPart segment : tail) segment.xRot = Math.max(segment.xRot, -0.05F);
    }

    @Override public void setupAnim(SaurophaganaxEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        root.visible = !entity.isVanished();   // visibility is not part of the pose: restore it each frame
        amount = Math.min(amount, 1);
        float still = 1 - amount, gait = swing * 0.55F;
        // A heavy predator's stride: long steps, the body dipping and rolling, the neck and tail balancing each other.
        leg1.xRot += Mth.cos(gait) * 0.75F * amount; leg2.xRot -= Mth.cos(gait) * 0.75F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.1F * amount;
        body.zRot += Mth.sin(gait) * 0.05F * amount;
        body.xRot += Mth.sin(gait * 2) * 0.03F * amount;
        neck.xRot -= Mth.sin(gait * 2) * 0.05F * amount;
        arm1.xRot += Mth.cos(gait) * 0.2F * amount; arm2.xRot -= Mth.cos(gait) * 0.2F * amount;
        // Two sways, each on its own steady clock and only faded in and out by how fast it walks, so a change of pace
        // never jumps the tail to another point of its swing: one in step with the stride, one slow while it stands.
        tailWave(0.12F * amount, 0, gait);
        tailWave(0.06F * still, 0, age * 0.04F);
        // Idle: slow breathing that lifts the chest, the jaw parting now and then, the head following its prey.
        float breath = Mth.sin(age * 0.07F);
        body.xRot -= breath * 0.025F * still; neck.xRot += breath * 0.03F * still;
        jaw.xRot += Math.max(0, Mth.sin(age * 0.045F)) * 0.12F * still;
        arm1.zRot -= 0.05F + breath * 0.04F; arm2.zRot += 0.05F + breath * 0.04F;
        neck.yRot = yaw * Mth.DEG_TO_RAD * 0.35F; head.yRot = yaw * Mth.DEG_TO_RAD * 0.35F;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.5F;

        if (entity.attackAnimation.isStarted()) {   // a lunging bite: the jaws gape, the neck snaps down and forward, they slam shut
            float t = seconds(entity.attackAnimation, age) / 0.6F;
            if (t >= 1) entity.attackAnimation.stop();
            else {
                float open = t < 0.45F ? t / 0.45F : Math.max(0, 1 - (t - 0.45F) / 0.12F), lunge = Mth.sin(Mth.clamp((t - 0.3F) / 0.7F, 0, 1) * Mth.PI);
                jaw.xRot += 0.7F * open; neck.xRot += 0.45F * lunge - 0.2F * open * (1 - lunge); head.xRot += 0.2F * lunge;
                body.xRot += 0.12F * lunge; tail[0].xRot -= 0.12F * lunge;
            }
        }
        if (entity.castAnimation.isStarted()) castPose(entity, entity.shownCast, seconds(entity.castAnimation, age), age);
        liftTail();
        animate(entity.deathAnimation, BossDeathAnimation.DEATH, age);
    }

    private void castPose(SaurophaganaxEntity entity, int cast, float t, float age) {
        switch (cast) {
            case SaurophaganaxEntity.FLAME -> {   // a deep breath (the chest swells, the head rises), then the jaws open wide and the fire pours out
                float fire = SaurophaganaxEntity.FLAME_START / 20F;
                float inhale = window(t, 0, fire + 0.1F, 0.4F), breathe = window(t, fire - 0.05F, SaurophaganaxEntity.FLAME_END / 20F, 0.15F);
                neck.xRot -= 0.45F * inhale - 0.1F * breathe; head.xRot -= 0.25F * inhale; body.xRot -= 0.15F * inhale;
                body.xScale = body.zScale = 1 + 0.04F * inhale;
                jaw.xRot += 0.15F * inhale + 0.7F * breathe;
                float shake = Mth.sin(age * 3.3F) * 0.03F * breathe;
                head.zRot += shake; neck.yRot += shake;
                leg1.xRot -= 0.15F * breathe; leg2.xRot += 0.2F * breathe;   // braced against the recoil
                tailWave(0.05F * breathe, 0.1F * breathe, age * 0.3F);
                arm1.xRot -= 0.4F * breathe; arm2.xRot -= 0.4F * breathe;
            }
            case SaurophaganaxEntity.FIREBALLS -> {   // the head jerks forward with every ball it spits
                float w = window(t, 0, SaurophaganaxEntity.FIREBALL_CAST / 20F, 0.25F);
                float since = (t * 20 - SaurophaganaxEntity.FIREBALL_FIRST) / SaurophaganaxEntity.FIREBALL_GAP;
                float spit = since >= 0 && since < entity.fireballCount() ? Mth.sin((since - (float) Math.floor(since)) * Mth.PI) : 0;
                neck.xRot -= 0.2F * w - 0.25F * spit; head.xRot += 0.15F * spit;
                jaw.xRot += 0.25F * w + 0.6F * spit;
                body.xRot -= 0.06F * w;
            }
            case SaurophaganaxEntity.MAGMA_RAIN -> {   // it rears up and roars at the sky, spewing lava straight up
                float w = window(t, 0, SaurophaganaxEntity.RAIN_CAST / 20F, 0.4F), roar = window(t, 0.6F, SaurophaganaxEntity.RAIN_SPEW / 20F + 0.6F, 0.2F);
                body.xRot -= 0.35F * w; neck.xRot -= 0.75F * w; head.xRot -= 0.35F * w;
                jaw.xRot += 0.35F * w + 0.6F * roar;
                arm1.xRot -= 0.7F * w; arm2.xRot -= 0.7F * w; arm1.zRot -= 0.4F * w; arm2.zRot += 0.4F * w;
                leg1.xRot += 0.35F * w; leg2.xRot += 0.35F * w;   // sitting back on its legs
                tailWave(0.08F * w, 0.25F * w, age * 0.25F);
                head.zRot += Mth.sin(age * 2.9F) * 0.05F * roar;
            }
            case SaurophaganaxEntity.SCORCHING -> {   // the jaws stretched wide around a growing sun, the whole body shaking harder, then the heave
                float launch = SaurophaganaxEntity.SCORCH_LAUNCH / 20F;
                float charge = Mth.clamp(t / launch, 0, 1), hold = window(t, 0, launch + 0.1F, 0.3F), heave = window(t, launch - 0.1F, SaurophaganaxEntity.SCORCH_CAST / 20F, 0.15F);
                neck.xRot -= 0.25F * hold - 0.35F * heave; head.xRot -= 0.1F * hold - 0.2F * heave;
                jaw.xRot += 0.8F * hold * (0.6F + 0.4F * charge) + 0.25F * heave;
                body.xRot -= 0.2F * hold - 0.3F * heave;
                leg1.xRot -= 0.3F * hold; leg2.xRot += 0.35F * hold;
                arm1.xRot -= 0.6F * hold; arm2.xRot -= 0.6F * hold;
                float shake = Mth.sin(age * 4.1F) * 0.05F * charge * hold;
                body.zRot += shake; head.zRot -= shake; bounce.x += shake * 6;
                tailWave(0.04F * hold, 0.2F * hold, age * 0.3F);
            }
            case SaurophaganaxEntity.MAYFLY -> {   // a flat-out sprint, body low and level, tail stiff behind (it vanishes into the wind after)
                float w = window(t, 0, SaurophaganaxEntity.MAYFLY_CAST / 20F, 0.2F), sprint = age * 1.1F;
                leg1.xRot += Mth.cos(sprint) * 1.0F * w; leg2.xRot -= Mth.cos(sprint) * 1.0F * w;
                body.xRot += 0.18F * w; neck.xRot += 0.2F * w; head.xRot -= 0.15F * w;
                arm1.xRot += 0.6F * w; arm2.xRot += 0.6F * w;
                bounce.y -= Math.abs(Mth.sin(sprint)) * 1.5F * w;
                for (ModelPart segment : tail) segment.xRot += 0.04F * w;   // held straight out, a little raised
                jaw.xRot += 0.2F * w;
            }
            default -> { }
        }
    }

    /** Moves the pose to the front of the mouth (on the head, 2.54 px under its pivot and 17.5 px ahead). */
    public void translateToMouth(PoseStack pose) {
        root.translateAndRotate(pose); bounce.translateAndRotate(pose); body.translateAndRotate(pose); neck.translateAndRotate(pose); head.translateAndRotate(pose);
        pose.translate(0, 2.54F / 16F, -17.5F / 16F);
    }
}
