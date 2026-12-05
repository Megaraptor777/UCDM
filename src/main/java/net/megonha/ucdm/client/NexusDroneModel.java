package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.NexusDroneEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Nexus Drake's combat drone: a white armoured hull with a violet optic, a cross of struts carrying four rotors and a
 * gun barrel underneath. The rotors spin, the hull banks with its speed and the gun tracks the pitch toward the target.
 * Rotors float half a pixel above the struts and every box has integer sizes, so no faces share a plane.
 */
public class NexusDroneModel extends HierarchicalModel<NexusDroneEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "nexus_drone"), "main");
    private final ModelPart root, hull, gun;
    private final ModelPart[] rotors = new ModelPart[4];

    public NexusDroneModel(ModelPart root) {
        this.root = root;
        this.hull = root.getChild("hull");
        this.gun = hull.getChild("gun");
        for (int i = 0; i < 4; i++) rotors[i] = hull.getChild("rotor" + i);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition hull = root.addOrReplaceChild("hull", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.0F, -2.5F, -4.0F, 8.0F, 5.0F, 8.0F)          // hull
                .texOffs(32, 0).addBox(-2.0F, -1.5F, -5.0F, 4.0F, 2.0F, 1.0F)         // optic
                .texOffs(0, 13).addBox(-3.0F, -3.5F, -3.0F, 6.0F, 1.0F, 6.0F)         // top plate
                .texOffs(0, 20).addBox(-9.0F, -1.0F, -0.5F, 5.0F, 1.0F, 1.0F)         // struts, outside the hull
                .texOffs(0, 20).addBox(4.0F, -1.0F, -0.5F, 5.0F, 1.0F, 1.0F)
                .texOffs(0, 22).addBox(-0.5F, -1.0F, -9.0F, 1.0F, 1.0F, 5.0F)
                .texOffs(0, 22).addBox(-0.5F, -1.0F, 4.0F, 1.0F, 1.0F, 5.0F),
                PartPose.offset(0.0F, 18.0F, 0.0F));
        float[][] spots = {{-8.5F, 0}, {8.5F, 0}, {0, -8.5F}, {0, 8.5F}};
        for (int i = 0; i < 4; i++)
            hull.addOrReplaceChild("rotor" + i, CubeListBuilder.create()
                    .texOffs(24, 13).addBox(-3.0F, -0.5F, -0.5F, 6.0F, 1.0F, 1.0F)    // blades
                    .texOffs(24, 16).addBox(-0.5F, -0.5F, -3.0F, 1.0F, 1.0F, 6.0F)
                    .texOffs(40, 13).addBox(-1.0F, -1.5F, -1.0F, 2.0F, 1.0F, 2.0F),   // hub
                    PartPose.offset(spots[i][0], -1.5F, spots[i][1]));
        hull.addOrReplaceChild("gun", CubeListBuilder.create()
                .texOffs(44, 0).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 2.0F, 3.0F)
                .texOffs(32, 4).addBox(-0.5F, 0.5F, -6.0F, 1.0F, 1.0F, 5.0F),
                PartPose.offset(0.0F, 2.5F, 0.0F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override public ModelPart root() { return root; }

    @Override public void setupAnim(NexusDroneEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        for (int i = 0; i < 4; i++) rotors[i].yRot = age * (i % 2 == 0 ? 1.6F : -1.6F);
        hull.y += Mth.sin(age * 0.2F) * 0.6F;
        hull.xRot = Mth.clamp(amount, 0, 1) * 0.35F;                 // nose down while flying forward
        hull.zRot = Mth.sin(age * 0.11F) * 0.06F;
        gun.xRot = Mth.clamp(pitch, -60, 60) * Mth.DEG_TO_RAD;
    }
}
