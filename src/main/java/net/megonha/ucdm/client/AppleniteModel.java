package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.AppleniteEntity;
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
 * Applenite: a little apple on two stubby legs, with a stem and two leaves on top (model by the author). It waddles,
 * rocking from side to side, and its leaves flutter; when it is in love it hops on the spot.
 */
public class AppleniteModel extends HierarchicalModel<AppleniteEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "applenite"), "main");
    final ModelPart root, bounce, body, leafLeft, leafRight, leg1, leg2;

    public AppleniteModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce"); body = bounce.getChild("body");
        leafLeft = body.getChild("body_r1"); leafRight = body.getChild("body_r2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7F, -20F, -5F, 6F, 15F, 10F, new CubeDeformation(0.0F))
                .texOffs(32, 22).addBox(-8F, -19F, -4F, 1F, 14F, 8F, new CubeDeformation(0.0F))
                .texOffs(0, 25).addBox(1F, -20F, -5F, 6F, 15F, 10F, new CubeDeformation(0.0F))
                .texOffs(32, 44).addBox(7F, -19F, -4F, 1F, 14F, 8F, new CubeDeformation(0.0F))
                .texOffs(32, 0).addBox(-1F, -19F, -4F, 2F, 14F, 8F, new CubeDeformation(0.0F))
                .texOffs(50, 36).addBox(-1F, -25F, -1F, 2F, 6F, 2F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(50, 44).addBox(-7F, -13F, -1F, 2F, 6F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(9F, -25F, 0.0F, 0.0F, 0.0F, -1.0908F));
        body.addOrReplaceChild("body_r2", CubeListBuilder.create().texOffs(52, 0).addBox(5F, -13F, -1F, 2F, 6F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-9F, -25F, 0.0F, 0.0F, 0.0F, 1.0908F));
        PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
                .texOffs(0, 50).addBox(-2F, 4F, -4F, 3F, 1F, 5F, new CubeDeformation(0.0F))
                .texOffs(50, 22).addBox(-2F, -1F, -1F, 3F, 5F, 2F, new CubeDeformation(0.0F)), PartPose.offset(-3F, -5F, 0.0F));
        PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
                .texOffs(16, 50).addBox(-1F, 4F, -4F, 3F, 1F, 5F, new CubeDeformation(0.0F))
                .texOffs(50, 29).addBox(-1F, -1F, -1F, 3F, 5F, 2F, new CubeDeformation(0.0F)), PartPose.offset(3F, -5F, 0.0F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    private static float seconds(net.minecraft.world.entity.AnimationState state, float age) {
        state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F;
    }

    @Override public void setupAnim(AppleniteEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float still = 1 - amount;
        float gait = swing * 0.9F;
        // A waddle: short quick steps, the whole apple rocking from side to side and bobbing.
        leg1.xRot = Mth.cos(gait) * 1.1F * amount; leg2.xRot = -Mth.cos(gait) * 1.1F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.4F * amount;
        body.zRot = Mth.sin(gait) * 0.12F * amount;
        // The leaves flutter, faster when it walks; idle, it sways gently.
        float flutter = Mth.sin(age * (0.12F + 0.25F * amount)) * (0.08F + 0.12F * amount);
        leafLeft.zRot += flutter; leafRight.zRot -= flutter;
        body.zRot += Mth.sin(age * 0.05F) * 0.04F * still;
        body.yRot = yaw * Mth.DEG_TO_RAD * 0.3F;
        if (entity.isInLove()) bounce.y -= Math.abs(Mth.sin(age * 0.45F)) * 2.5F;   // little happy hops
        HurtReaction.recoil(this, entity, age);
    }
}
