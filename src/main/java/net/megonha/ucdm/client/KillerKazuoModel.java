package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.KillerKazuoEntity;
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
 * Killer Kazuo: a hulking red ape of the jungle (model by the author), drawn at 3.6 times its size. It runs on its
 * knuckles, hammers its chest when it spots prey, leaps at it with its arms thrown back and brings both fists down
 * on it in a crushing slam. The torso bends at the hips and carries the head and both arms, so nothing comes apart.
 */
public class KillerKazuoModel extends HierarchicalModel<KillerKazuoEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "killer_kazuo"), "main");
    final ModelPart root, bounce, head, body, arm1, arm2, leg1, leg2;

    public KillerKazuoModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce"); body = bounce.getChild("body"); head = body.getChild("head");
        arm1 = body.getChild("arm1"); arm2 = body.getChild("arm2"); leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8F, -11F, -12F, 16F, 16F, 16F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -12F, 4F));
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-4.5F, -4F, -8F, 9.0F, 9F, 8F, new CubeDeformation(0.0F))
                .texOffs(53, 67).addBox(-2.5F, 0.0F, -9F, 5.0F, 4F, 1F, new CubeDeformation(0.0F))
                .texOffs(20, 49).addBox(-7.5F, -2F, -4F, 3.0F, 5F, 1F, new CubeDeformation(0.0F))
                .texOffs(68, 67).addBox(4.5F, -2F, -4F, 3.0F, 5F, 1F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -8F, -12F));
        PartDefinition arm1 = body.addOrReplaceChild("arm1", CubeListBuilder.create()
                .texOffs(34, 32).addBox(-6F, 8F, -4F, 6F, 8F, 6F, new CubeDeformation(0.0F))
                .texOffs(58, 45).addBox(-5F, 2F, -3F, 5F, 6F, 5F, new CubeDeformation(0.0F))
                .texOffs(64, 7).addBox(-4F, -4F, -2.1F, 4F, 6F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-5F, -4F, -10F));
        PartDefinition arm2 = body.addOrReplaceChild("arm2", CubeListBuilder.create()
                .texOffs(34, 46).addBox(0.0F, 8F, -4F, 6F, 8F, 6F, new CubeDeformation(0.0F))
                .texOffs(58, 56).addBox(0.0F, 2F, -3F, 5F, 6F, 5F, new CubeDeformation(0.0F))
                .texOffs(64, 17).addBox(0.0F, -4F, -2.1F, 4F, 6F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(5F, -4F, -10F));
        PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
                .texOffs(36, 60).addBox(-4F, 5F, -2F, 4F, 7F, 4F, new CubeDeformation(0.0F))
                .texOffs(58, 32).addBox(-5F, -3F, -3F, 5F, 8F, 5F, new CubeDeformation(0.0F))
                .texOffs(64, 0).addBox(-4F, 12F, -4F, 4F, 1F, 6F, new CubeDeformation(0.0F)), PartPose.offset(-6F, -13F, 5F));
        PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
                .texOffs(20, 60).addBox(0.0F, 5F, -2F, 4F, 7F, 4F, new CubeDeformation(0.0F))
                .texOffs(0, 62).addBox(0.0F, 12F, -4F, 4F, 1F, 6F, new CubeDeformation(0.0F))
                .texOffs(0, 49).addBox(0.0F, -3F, -3F, 5F, 8F, 5F, new CubeDeformation(0.0F)), PartPose.offset(6F, -13F, 5F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    private static float seconds(net.minecraft.world.entity.AnimationState state, float age) {
        state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F;
    }

    @Override public void setupAnim(KillerKazuoEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float still = 1 - amount;
        float gait = swing * 0.6F;
        // A knuckle-walk: the arms swing with the legs on the other side, the body heaving up and down.
        arm1.xRot = Mth.cos(gait) * 0.8F * amount; arm2.xRot = -Mth.cos(gait) * 0.8F * amount;
        leg1.xRot = -Mth.cos(gait) * 0.9F * amount; leg2.xRot = Mth.cos(gait) * 0.9F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.6F * amount;
        body.zRot = Mth.sin(gait) * 0.05F * amount;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.8F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.6F;
        // Idle: heavy breathing; hunting, it twitches and jerks its head around, never still.
        float breath = Mth.sin(age * 0.08F);
        body.xRot = -breath * 0.03F * still; head.y += breath * 0.3F * still;
        if (entity.isAggressive()) { head.zRot += Mth.sin(age * 0.9F) * 0.12F; head.yRot += Mth.sin(age * 0.53F) * 0.25F; }
        // The leap: arms thrown back, legs tucked, chest out.
        float leap = entity.leapBlend(age - entity.tickCount);
        arm1.xRot += 1.1F * leap; arm2.xRot += 1.1F * leap; arm1.zRot -= 0.5F * leap; arm2.zRot += 0.5F * leap;
        leg1.xRot += 0.7F * leap; leg2.xRot += 0.7F * leap; body.xRot -= 0.25F * leap; head.xRot -= 0.3F * leap;
        // The slam: both fists raised high over the head, then brought down together.
        if (attackTime > 0) {
            float t = attackTime, raise = t < 0.45F ? t / 0.45F : Math.max(0, 1 - (t - 0.45F) / 0.2F), slam = t < 0.45F ? 0 : Mth.sin(Math.min(1, (t - 0.45F) / 0.55F) * Mth.PI);
            arm1.xRot += -2.8F * raise + 0.5F * slam; arm2.xRot += -2.8F * raise + 0.5F * slam;
            body.xRot += -0.25F * raise + 0.3F * slam; head.xRot += 0.3F * slam;
            bounce.y += 1.5F * slam;
        }
        // The roar: it rears up and beats its chest, fist after fist.
        if (entity.roarAnimation.isStarted()) {
            float t = seconds(entity.roarAnimation, age);
            if (t > 1.6F) entity.roarAnimation.stop();
            else {
                float w = Math.min(1, Math.min(t / 0.2F, (1.6F - t) / 0.25F)), beat = Mth.sin(t * 22);
                body.xRot -= 0.35F * w; head.xRot -= 0.5F * w;
                arm1.xRot += (-1.4F + 0.5F * beat) * w; arm2.xRot += (-1.4F - 0.5F * beat) * w;
                arm1.zRot += 0.6F * w; arm2.zRot -= 0.6F * w;
            }
        }
    }
}
