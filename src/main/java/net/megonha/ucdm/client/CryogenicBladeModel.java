package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * The Legendary Cryogenic Blade held by Vankyu: a coal-black grip, pommel and spiked crossguard with an ice-blue
 * blade. Built around the grip centre, with the blade pointing up (model -y); 64x64 box-UV texture.
 */
public class CryogenicBladeModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "cryogenic_blade"), "main");
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/cryogenic_blade.png");
    private final ModelPart root;

    public CryogenicBladeModel(ModelPart root) { super(RenderType::entityCutoutNoCull); this.root = root; }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("blade", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1.5F, -4.0F, -1.5F, 3, 12, 3)        // grip
                .texOffs(0, 16).addBox(-2.5F, 8.0F, -2.5F, 5, 4, 5)         // pommel
                .texOffs(0, 26).addBox(-9.0F, -7.0F, -2.5F, 18, 3, 5)       // crossguard
                .texOffs(24, 0).addBox(-10.0F, -10.0F, -1.5F, 3, 4, 3)      // guard spikes
                .texOffs(24, 8).addBox(7.0F, -10.0F, -1.5F, 3, 4, 3)
                .texOffs(48, 0).addBox(-3.0F, -55.0F, -1.0F, 6, 48, 2)      // blade
                .texOffs(0, 36).addBox(-2.0F, -61.0F, -0.5F, 4, 6, 1)       // tip
                .texOffs(12, 36).addBox(-1.0F, -64.0F, -0.5F, 2, 3, 1),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) {
        root.render(pose, vertices, light, overlay, color);
    }
}
