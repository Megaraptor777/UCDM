package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.PancakeEntity;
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
 * Pancake, a living stack of pancakes with butter on top.
 */
public class PancakeModel extends HierarchicalModel<PancakeEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "pancake"), "main");
    final ModelPart root, bounce, pancakebody;

    public PancakeModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        pancakebody = bounce.getChild("pancakebody");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition pancakebody = bounce.addOrReplaceChild("pancakebody", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-9F, -28F, -8F, 18F, 28F, 16F, new CubeDeformation(0.0F))
				.texOffs(0, 44).addBox(-8F, -28F, 8F, 16F, 28F, 1F, new CubeDeformation(0.0F))
				.texOffs(34, 44).addBox(-8F, -28F, -9F, 16F, 28F, 1F, new CubeDeformation(0.0F))
				.texOffs(68, 0).addBox(-3F, -34F, -3F, 6F, 6F, 6F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));
		pancakebody.addOrReplaceChild("pancakebody_r1", CubeListBuilder.create().texOffs(68, 12).addBox(-1F, -8F, -1F, 1F, 8F, 1F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -33F, 1F, 0.0F, 0.0F, 0.7854F));
		pancakebody.addOrReplaceChild("pancakebody_r2", CubeListBuilder.create().texOffs(68, 21).addBox(0.0F, -5F, -1.0F, 1F, 5F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -33F, 0.975F, 0.0F, 0.0F, -0.7854F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    /**
     * It moves in heavy hops (stretching on the way up, squashing flat on landing), wobbles like dough while idle,
     * slams down to attack and, when it swallows an animal, leans in, gulps and bulges.
     */
    @Override public void setupAnim(PancakeEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float hop = Mth.sin(swing * 0.6F), lift = Math.max(0, hop);
        float squash = Math.max(0, -hop);
        bounce.y -= lift * 5 * amount;
        pancakebody.yScale = 1 + (0.12F * lift - 0.2F * squash) * amount;
        pancakebody.xScale = pancakebody.zScale = 1 + (0.15F * squash - 0.05F * lift) * amount;
        float still = 1 - amount;
        pancakebody.zRot = Mth.sin(age * 0.09F) * 0.04F * still + Mth.sin(swing * 0.3F) * 0.05F * amount;
        pancakebody.xRot = Mth.sin(age * 0.07F + 1) * 0.03F * still;
        pancakebody.yRot = yaw * Mth.DEG_TO_RAD * 0.25F;
        if (attackTime > 0) {
            float a = attackTime, up = a < 0.4F ? a / 0.4F : 0, slam = a < 0.4F ? 0 : Mth.sin((a - 0.4F) / 0.6F * Mth.PI);
            bounce.y -= 4 * up; pancakebody.xRot += 0.35F * slam;
            pancakebody.yScale *= 1 - 0.18F * slam; pancakebody.xScale *= 1 + 0.12F * slam; pancakebody.zScale *= 1 + 0.12F * slam;
        }
        if (entity.eatAnimation.isStarted()) {
            entity.eatAnimation.updateTime(age, 1);
            float t = entity.eatAnimation.getAccumulatedTime() / 1000F / 1.4F;
            if (t >= 1) entity.eatAnimation.stop();
            else {
                float lean = t < 0.35F ? t / 0.35F : Math.max(0, 1 - (t - 0.35F) / 0.25F);
                float gulp = t < 0.35F ? 0 : Mth.sin(Mth.clamp((t - 0.35F) / 0.65F, 0, 1) * Mth.PI);
                pancakebody.xRot += 0.6F * lean;
                bounce.z -= 4 * lean;
                pancakebody.xScale *= 1 + 0.25F * gulp; pancakebody.zScale *= 1 + 0.25F * gulp; pancakebody.yScale *= 1 - 0.1F * gulp;
            }
        }
        HurtReaction.recoil(this, entity, age);
    }
}
