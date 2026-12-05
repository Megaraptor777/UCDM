package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * Gaia's Floral Bomb: a swollen seed pod wrapped in four pink petals (which open as it flies), a glowing pistil and a
 * vine fuse with a leaf. Generated with its 128x128 texture and glow map. Model space: -y up.
 */
public class FloralBombModel extends Model {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "floral_bomb"), "main");
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/floral_bomb.png");
    public static final ResourceLocation GLOW = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/floral_bomb_glow.png");
    private final ModelPart root;
    private final ModelPart[] petals;
    private final float[][] closed;

    public FloralBombModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull); this.root = root;
        ModelPart pod = root.getChild("pod");
        petals = new ModelPart[]{pod.getChild("petal_n"), pod.getChild("petal_s"), pod.getChild("petal_w"), pod.getChild("petal_e")};
        closed = new float[petals.length][];
        for (int i = 0; i < petals.length; i++) closed[i] = new float[]{petals[i].xRot, petals[i].zRot};
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
        PartDefinition pod = root.addOrReplaceChild("pod", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -5.0F, -5.0F, 10.0F, 10.0F, 10.0F).texOffs(40, 0).addBox(-3.0F, -6.0F, -3.0F, 6.0F, 12.0F, 6.0F).texOffs(64, 0).addBox(-6.0F, -4.0F, -4.0F, 12.0F, 8.0F, 8.0F).texOffs(0, 20).addBox(-3.5F, -3.5F, -6.0F, 7.0F, 7.0F, 12.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition pistil = pod.addOrReplaceChild("pistil", CubeListBuilder.create().texOffs(38, 20).addBox(-2.0F, -7.5F, -2.0F, 4.0F, 2.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition stem = pod.addOrReplaceChild("stem", CubeListBuilder.create().texOffs(54, 20).addBox(-1.0F, -6.0F, -1.0F, 2.0F, 6.0F, 2.0F), PartPose.offsetAndRotation(0.0F, -7.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition leaf = stem.addOrReplaceChild("leaf", CubeListBuilder.create().texOffs(62, 20).addBox(0.0F, -0.5F, -1.5F, 5.0F, 1.0F, 3.0F), PartPose.offsetAndRotation(1.0F, -4.0F, 0.0F, 0.0F, 0.0F, -0.4363F));
        PartDefinition petal_n = pod.addOrReplaceChild("petal_n", CubeListBuilder.create().texOffs(78, 20).addBox(-4.0F, -12.0F, -0.5F, 8.0F, 12.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 5.0F, -6.5F, 0.2618F, 0.0F, 0.0F));
        PartDefinition petal_s = pod.addOrReplaceChild("petal_s", CubeListBuilder.create().texOffs(96, 20).addBox(-4.0F, -12.0F, -0.5F, 8.0F, 12.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 5.0F, 6.5F, -0.2618F, 0.0F, 0.0F));
        PartDefinition petal_w = pod.addOrReplaceChild("petal_w", CubeListBuilder.create().texOffs(0, 39).addBox(-0.5F, -12.0F, -4.0F, 1.0F, 12.0F, 8.0F), PartPose.offsetAndRotation(6.5F, 5.0F, 0.0F, 0.0F, 0.0F, -0.2618F));
        PartDefinition petal_e = pod.addOrReplaceChild("petal_e", CubeListBuilder.create().texOffs(18, 39).addBox(-0.5F, -12.0F, -4.0F, 1.0F, 12.0F, 8.0F), PartPose.offsetAndRotation(-6.5F, 5.0F, 0.0F, 0.0F, 0.0F, 0.2618F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** 0 = petals hugging the pod, 1 = petals spread wide open. */
    public void open(float amount) {
        float extra = amount * 0.9F;
        petals[0].xRot = closed[0][0] + extra; petals[1].xRot = closed[1][0] - extra;
        petals[2].zRot = closed[2][1] - extra; petals[3].zRot = closed[3][1] + extra;
    }

    @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
}
