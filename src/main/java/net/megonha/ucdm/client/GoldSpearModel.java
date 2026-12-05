package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.GoldSpearEntity;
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

/**
 * Penasyd's golden spear, remodelled: a ruby-capped pommel, a banded shaft with a red leather grip between two gold
 * rings, a jewelled collar, a winged crossguard and a leaf-shaped blade with a raised central ridge tapering to a
 * point. The tip points along -y, like the original export, so GoldSpearRenderer orients it unchanged.
 */
public class GoldSpearModel extends HierarchicalModel<GoldSpearEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "gold_spear"), "main");
	private final ModelPart root;

	public GoldSpearModel(ModelPart root) { this.root = root; }

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();
		PartDefinition gold_spear = partdefinition.addOrReplaceChild("gold_spear", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-1F, -30F, -1F, 2F, 29F, 2F, new CubeDeformation(0F))
				.texOffs(9, 0).addBox(-0.5F, -43F, -1F, 1F, 10F, 2F, new CubeDeformation(0F))
				.texOffs(16, 0).addBox(-1F, -15F, -1F, 2F, 8F, 2F, new CubeDeformation(0.3F))
				.texOffs(25, 0).addBox(-1.5F, -1F, -1.5F, 3F, 3F, 3F, new CubeDeformation(0F))
				.texOffs(38, 0).addBox(-6F, -36F, -1F, 1F, 4F, 2F, new CubeDeformation(0F))
				.texOffs(45, 0).addBox(5F, -36F, -1F, 1F, 4F, 2F, new CubeDeformation(0F))
				.texOffs(52, 0).addBox(-1.5F, -32F, -1.5F, 3F, 2F, 3F, new CubeDeformation(0F))
				.texOffs(0, 32).addBox(-2F, -37F, -0.5F, 4F, 4F, 1F, new CubeDeformation(0F))
				.texOffs(11, 32).addBox(-1.5F, -41F, -0.5F, 3F, 4F, 1F, new CubeDeformation(0F))
				.texOffs(20, 32).addBox(-1.5F, -7F, -1.5F, 3F, 1F, 3F, new CubeDeformation(0F))
				.texOffs(33, 32).addBox(-1.5F, -16F, -1.5F, 3F, 1F, 3F, new CubeDeformation(0F))
				.texOffs(46, 32).addBox(-5F, -35F, -1F, 1F, 2F, 2F, new CubeDeformation(0F))
				.texOffs(53, 32).addBox(4F, -35F, -1F, 1F, 2F, 2F, new CubeDeformation(0F))
				.texOffs(0, 38).addBox(-1F, -44F, -0.5F, 2F, 3F, 1F, new CubeDeformation(0F))
				.texOffs(7, 38).addBox(-5F, -33F, -1F, 10F, 1F, 2F, new CubeDeformation(0F))
				.texOffs(32, 38).addBox(-0.5F, -46F, -0.5F, 1F, 2F, 1F, new CubeDeformation(0F))
				.texOffs(37, 38).addBox(-0.5F, 1.6F, -0.5F, 1F, 1F, 1F, new CubeDeformation(0F))
				.texOffs(42, 38).addBox(-0.5F, -31.6F, -2F, 1F, 1F, 1F, new CubeDeformation(0F)), PartPose.offset(0.0F, 24.0F, 0.0F));
		return LayerDefinition.create(meshdefinition, 64, 64);
	}

	@Override public ModelPart root() { return root; }
	@Override public void setupAnim(GoldSpearEntity entity, float swing, float amount, float age, float yaw, float pitch) { root.getAllParts().forEach(ModelPart::resetPose); }
}
