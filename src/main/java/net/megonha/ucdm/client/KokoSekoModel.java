package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.KokoSekoEntity;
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
 * Koko Seko, a little round critter that hops and waddles.
 */
public class KokoSekoModel extends HierarchicalModel<KokoSekoEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "koko_seko"), "main");
    final ModelPart root, bounce, body;

    public KokoSekoModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        body = bounce.getChild("body");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-6F, -8F, -7F, 12F, 8F, 14F, new CubeDeformation(0.0F))
				.texOffs(0, 22).addBox(-4.5F, -16F, -7F, 9.0F, 8F, 11F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(32, 33).addBox(-3F, -8F, -3F, 6F, 8F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -14F, -4F, -0.4363F, 0.0F, 0.0F));
        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override public ModelPart root() { return root; }

    /** It waddles in little hops, squashing on each landing, and sways its head end while idle. */
    @Override public void setupAnim(KokoSekoEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float hop = Math.abs(Mth.sin(swing * 0.9F));
        bounce.y -= hop * 3.5F * amount;
        float landing = 1 - hop;
        body.yScale = 1 - 0.12F * landing * amount + 0.05F * hop * amount;
        body.xScale = body.zScale = 1 + 0.08F * landing * amount;
        body.zRot = Mth.sin(swing * 0.45F) * 0.12F * amount;
        float still = 1 - amount;
        body.yRot = yaw * Mth.DEG_TO_RAD * 0.3F + Mth.sin(age * 0.05F) * 0.1F * still;
        body.xRot = pitch * Mth.DEG_TO_RAD * 0.2F + Mth.sin(age * 0.12F) * 0.03F * still;
        body.yScale *= 1 + Mth.sin(age * 0.15F) * 0.025F * still;
        HurtReaction.recoil(this, entity, age);
    }
}
