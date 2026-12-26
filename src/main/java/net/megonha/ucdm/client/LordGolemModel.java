package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.LordGolemEntity;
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
 * Lord Golem (Blockbench export inside a "bounce" pivot, drawn at three times its size by the renderer). The torso bends at
 * the waist and carries the head and both arms (arm1 on its right, arm2 on its left), so nothing ever comes loose.
 * The "ball" is the black-and-cyan cube it curls into for Scaled Armadillo. Every move is posed by hand.
 */
public class LordGolemModel extends HierarchicalModel<LordGolemEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "lord_golem"), "main");
    final ModelPart root, bounce, body, head, arm1, arm2, leg1, leg2, ball;

    public LordGolemModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        body = bounce.getChild("body"); head = body.getChild("head"); arm1 = body.getChild("arm1"); arm2 = body.getChild("arm2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2"); ball = bounce.getChild("ball");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-10F, -24F, -4F, 20F, 26F, 10F, new CubeDeformation(0.0F))
				.texOffs(72, 86).addBox(-3.5F, -38F, -2F, 7.0F, 14F, 6F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -18F, 0.0F));
		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(90, 0).addBox(-18F, -12F, -5F, 12F, 4F, 4F, new CubeDeformation(0.0F))
				.texOffs(90, 8).addBox(6F, -12F, -5F, 12F, 4F, 4F, new CubeDeformation(0.0F))
				.texOffs(0, 60).addBox(-6F, -14F, -7F, 12F, 14F, 9F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -36F, 3F));
		PartDefinition arm1 = body.addOrReplaceChild("arm1", CubeListBuilder.create()
				.texOffs(60, 0).addBox(-7F, 6F, -3F, 7F, 24F, 8F, new CubeDeformation(0.0F))
				.texOffs(0, 36).addBox(-9F, -6F, -5F, 11F, 12F, 12F, new CubeDeformation(0.0F)), PartPose.offset(-10F, -20F, 0.0F));
		PartDefinition arm2 = body.addOrReplaceChild("arm2", CubeListBuilder.create()
				.texOffs(42, 60).addBox(0.0F, 6F, -3F, 7F, 24F, 8F, new CubeDeformation(0.0F))
				.texOffs(46, 36).addBox(-2F, -6F, -5F, 11F, 12F, 12F, new CubeDeformation(0.0F)), PartPose.offset(10F, -20F, 0.0F));
		PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
				.texOffs(72, 60).addBox(-4.5F, -0.5F, -3F, 8F, 18F, 8F, new CubeDeformation(0.0F)), PartPose.offset(-4.5F, -17.5F, 0.0F));
		PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
				.texOffs(0, 83).addBox(-3.5F, -0.5F, -3F, 8F, 18F, 8F, new CubeDeformation(0.0F)), PartPose.offset(4.5F, -17.5F, 0.0F));
        // The rolling cube of Scaled Armadillo (30 px, centred 15 px above the feet).
        bounce.addOrReplaceChild("ball", CubeListBuilder.create().texOffs(0, 128).addBox(-15.0F, -15.0F, -15.0F, 30.0F, 30.0F, 30.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, -15.0F, 0.0F));
        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override public ModelPart root() { return root; }

    private static float window(float t, float start, float end, float ease) {
        if (t <= start || t >= end) return 0;
        return Math.min(1, Math.min((t - start) / ease, (end - t) / ease));
    }
    private static float seconds(net.minecraft.world.entity.AnimationState state, float age) {
        state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F;
    }
    private void scaleBody(float scale) { body.xScale = body.yScale = body.zScale = scale; leg1.xScale = leg1.yScale = leg1.zScale = scale; leg2.xScale = leg2.yScale = leg2.zScale = scale; }

    @Override public void setupAnim(LordGolemEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        ball.visible = false; body.visible = leg1.visible = leg2.visible = true;   // visibility is not part of the pose: restore it each frame
        amount = Math.min(amount, 1);
        float still = 1 - amount, gait = swing * 0.45F;
        // A slow, heavy stride, the arms swinging like an iron golem's.
        leg1.xRot += Mth.cos(gait) * 0.6F * amount; leg2.xRot -= Mth.cos(gait) * 0.6F * amount;
        arm1.xRot -= Mth.cos(gait) * 0.45F * amount; arm2.xRot += Mth.cos(gait) * 0.45F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.2F * amount;
        body.zRot += Mth.sin(gait) * 0.04F * amount;
        // Idle: a low hum of power, the arms swaying a little and the head scanning.
        body.xRot += Mth.sin(age * 0.05F) * 0.02F * still;
        arm1.zRot += 0.05F + Mth.sin(age * 0.06F) * 0.03F; arm2.zRot -= 0.05F + Mth.sin(age * 0.06F) * 0.03F;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.7F + Mth.sin(age * 0.03F) * 0.15F * still;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.6F;

        if (entity.attackAnimation.isStarted()) {   // both fists raised and brought down together
            float t = seconds(entity.attackAnimation, age) / 0.9F;
            if (t >= 1) entity.attackAnimation.stop();
            else {
                float raise = t < 0.4F ? t / 0.4F : Math.max(0, 1 - (t - 0.4F) / 0.6F), slam = t < 0.4F ? 0 : Mth.sin((t - 0.4F) / 0.6F * Mth.PI);
                arm1.xRot += -2.3F * raise + 0.6F * slam; arm2.xRot += -2.3F * raise + 0.6F * slam;
                body.xRot += 0.25F * slam - 0.1F * raise;
            }
        }
        if (entity.castAnimation.isStarted()) castPose(entity, entity.shownCast, seconds(entity.castAnimation, age), age);
        animate(entity.deathAnimation, BossDeathAnimation.DEATH, age);
        HurtReaction.recoil(this, entity, age);
    }

    private void castPose(LordGolemEntity entity, int cast, float t, float age) {
        switch (cast) {
            case LordGolemEntity.LASER -> {   // braced, leaning back a little, the eye straight at its prey; the big ray shakes the whole body
                float w = window(t, 0, LordGolemEntity.LASER_CAST / 20F, 0.3F), firing = window(t, LordGolemEntity.LASER_START / 20F, LordGolemEntity.LASER_END / 20F, 0.1F);
                float big = entity.concentrated() ? 1 : 0;
                body.xRot -= (0.12F + 0.12F * big) * w;
                arm1.xRot += 0.35F * w; arm2.xRot += 0.35F * w; arm1.zRot += 0.35F * w; arm2.zRot -= 0.35F * w;
                leg1.xRot -= 0.15F * w; leg2.xRot += 0.25F * w;   // one foot set back against the recoil
                float shake = Mth.sin(age * 3.7F) * (0.01F + 0.03F * big) * firing;
                body.zRot += shake; head.xRot += 0.08F * w + shake;
            }
            case LordGolemEntity.ROLL -> {   // it folds up into the cube, rolls, and unfolds again
                float curl = Mth.clamp(t / (LordGolemEntity.ROLL_CURL / 20F), 0, 1), open = Mth.clamp((t - LordGolemEntity.ROLL_END / 20F) / ((LordGolemEntity.ROLL_CAST - LordGolemEntity.ROLL_END) / 20F), 0, 1);
                float folded = t < LordGolemEntity.ROLL_END / 20F ? curl : 1 - open;
                if (folded >= 0.999F) {
                    for (ModelPart part : new ModelPart[]{body, leg1, leg2}) part.visible = false;
                    ball.visible = true;
                    ball.xRot = (t - LordGolemEntity.ROLL_CURL / 20F) * 14F;   // tumbling forward: the top rolls ahead (-z), the bottom back
                } else {
                    body.xRot += 1.3F * folded; head.xRot += 0.8F * folded;
                    arm1.xRot -= 1.6F * folded; arm2.xRot -= 1.6F * folded; arm1.zRot -= 0.5F * folded; arm2.zRot += 0.5F * folded;
                    leg1.xRot -= 1.2F * folded; leg2.xRot -= 1.2F * folded;
                    scaleBody(1 - 0.55F * folded);
                    bounce.y += 10 * folded;
                    if (folded > 0.5F) { ball.visible = true; float s = (folded - 0.5F) * 2; ball.xScale = ball.yScale = ball.zScale = s; }
                }
            }
            case LordGolemEntity.BLAST -> {   // arms raised high, the body arched back as the light gathers, then everything thrown open
                float at = LordGolemEntity.BLAST_AT / 20F;
                float gather = window(t, 0, at + 0.02F, 0.4F), burst = window(t, at - 0.03F, LordGolemEntity.BLAST_CAST / 20F, 0.08F);
                arm1.xRot -= 2.9F * gather; arm2.xRot -= 2.9F * gather;
                arm1.zRot += 1.2F * burst; arm2.zRot -= 1.2F * burst; arm1.xRot -= 1.2F * burst; arm2.xRot -= 1.2F * burst;
                body.xRot -= 0.25F * gather - 0.15F * burst;
                head.xRot -= 0.3F * gather;
                body.zRot += Mth.sin(age * 4.3F) * 0.015F * gather;
            }
            case LordGolemEntity.SPIKES -> {   // both fists raised overhead and slammed into the ground
                float at = LordGolemEntity.SPIKES_AT / 20F;
                float raise = window(t, 0, at, 0.5F), slam = window(t, at - 0.1F, LordGolemEntity.SPIKES_CAST / 20F, 0.08F);
                arm1.xRot -= 2.8F * raise + 0.9F * slam; arm2.xRot -= 2.8F * raise + 0.9F * slam;
                body.xRot += 0.75F * slam - 0.15F * raise;
                bounce.y += 3 * slam;
                head.xRot += 0.3F * slam;
            }
            case LordGolemEntity.BOULDER -> {   // bends to plunge its hands into the ground, heaves the chunk overhead and hurls it
                float rip = LordGolemEntity.BOULDER_RIP / 20F, thrown = LordGolemEntity.BOULDER_THROW / 20F;
                float bend = window(t, 0, rip + 0.25F, 0.3F), lift = window(t, rip, thrown + 0.05F, 0.25F), toss = window(t, thrown - 0.05F, LordGolemEntity.BOULDER_CAST / 20F, 0.1F);
                body.xRot += 0.9F * bend + 0.35F * toss - 0.1F * lift;
                arm1.xRot -= 1.3F * bend + 3.0F * lift + 0.9F * toss; arm2.xRot -= 1.3F * bend + 3.0F * lift + 0.9F * toss;
                arm1.zRot -= 0.2F * lift; arm2.zRot += 0.2F * lift;
                bounce.y += 4 * bend;
                leg1.xRot -= 0.3F * bend; leg2.xRot += 0.3F * toss;
            }
            default -> { }
        }
    }

    /** Moves the pose to the red eye (on the head, 7.5 px above its pivot and 7.2 px forward). */
    public void translateToEye(PoseStack pose) {
        root.translateAndRotate(pose); bounce.translateAndRotate(pose); body.translateAndRotate(pose); head.translateAndRotate(pose);
        pose.translate(0, -7.5F / 16F, -7.2F / 16F);
    }
}
