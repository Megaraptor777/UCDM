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
import net.minecraft.util.Mth;

/**
 * Frozen Ninja throwing star: a coal hub with four tapering ice blades, each offset sideways toward its tip so the
 * star reads as a pinwheel when spinning. Flat in the XZ plane, about 36 px (2.25 blocks) across; 64x32 texture.
 */
public class FrozenShurikenModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "frozen_shuriken"), "main");
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/frozen_shuriken.png");
    private final ModelPart root;

    public FrozenShurikenModel(ModelPart root) { super(RenderType::entityCutoutNoCull); this.root = root; }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition star = mesh.getRoot().addOrReplaceChild("star", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.0F, -1.5F, -4.0F, 8, 3, 8)          // coal hub
                .texOffs(32, 0).addBox(-2.0F, -2.5F, -2.0F, 4, 5, 4),        // raised core with the frost gem
                PartPose.ZERO);
        for (int arm = 0; arm < 4; arm++) {
            star.addOrReplaceChild("blade" + arm, CubeListBuilder.create()
                    .texOffs(0, 12).addBox(4.0F, -1.0F, -2.0F, 5, 2, 4)      // tapering ice blade, drifting sideways
                    .texOffs(20, 12).addBox(9.0F, -1.0F, -1.0F, 4, 2, 3)
                    .texOffs(0, 20).addBox(13.0F, -1.0F, 0.0F, 3, 2, 2)
                    .texOffs(12, 20).addBox(16.0F, -0.5F, 1.0F, 2, 1, 1),
                    PartPose.rotation(0, arm * Mth.HALF_PI, 0));
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) {
        root.render(pose, vertices, light, overlay, color);
    }
}
