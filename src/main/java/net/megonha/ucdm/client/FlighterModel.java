package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.FlighterEntity;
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
 * Flighter: a winged hunter with three-segment leather wings and a long snout (model by the author), and two short
 * legs under its belly to walk on (added here, textured by Recursos/monster3/melhorar_texturas.py).
 */
public class FlighterModel extends HierarchicalModel<FlighterEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "flighter"), "main");
    final ModelPart root, head, body, tail, leg1, leg2, wing1, wing1_mid, wing1_tip, wing2, wing2_mid, wing2_tip;

    public FlighterModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        body = root.getChild("body");
        tail = body.getChild("tail");
        leg1 = body.getChild("leg1"); leg2 = body.getChild("leg2");
        wing1 = root.getChild("wing1");
        wing1_mid = wing1.getChild("wing1_mid");
        wing1_tip = wing1_mid.getChild("wing1_tip");
        wing2 = root.getChild("wing2");
        wing2_mid = wing2.getChild("wing2_mid");
        wing2_tip = wing2_mid.getChild("wing2_tip");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition root = meshdefinition.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(64, 70).addBox(-4.0F, -6.0F, -14.0F, 8.0F, 10.0F, 14.0F, new CubeDeformation(0.0F)).texOffs(44, 78).addBox(2.0F, -11.0F, -6.0F, 1.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)).texOffs(44, 87).addBox(2.0F, -12.0F, -5.0F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)).texOffs(52, 87).addBox(-3.0F, -12.0F, -5.0F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)).texOffs(54, 78).addBox(-3.0F, -11.0F, -6.0F, 1.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)).texOffs(38, 94).addBox(-4.0F, -2.0F, -21.0F, 8.0F, 6.0F, 7.0F, new CubeDeformation(0.0F)).texOffs(60, 87).addBox(-3.0F, 4.0F, -20.0F, 1.0F, 6.0F, 1.0F, new CubeDeformation(0.0F)).texOffs(68, 94).addBox(2.0F, 4.0F, -20.0F, 1.0F, 6.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -3.0F, -22.0F));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, 0.1363F, -8.9647F, 12.0F, 10.0F, 24.0F, new CubeDeformation(0.0F)).texOffs(72, 0).addBox(-2.0F, 1.1363F, -24.9647F, 4.0F, 6.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -7.0F, 1.0F));
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 90).addBox(-5.0F, -2.8637F, 0.0353F, 10.0F, 6.0F, 9.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 5.0F, 15.0F));
        // The legs: a thigh and a clawed foot each, hanging from the belly behind the wings.
        for (int side : new int[]{-1, 1})
            body.addOrReplaceChild(side < 0 ? "leg1" : "leg2", CubeListBuilder.create().texOffs(0, 108).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F, new CubeDeformation(0.0F))
                    .texOffs(10, 108).addBox(-1.5F, 5.0F, -3.0F, 3.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(3.0F * side, 10.1363F, 2.0F));
        PartDefinition wing1 = root.addOrReplaceChild("wing1", CubeListBuilder.create().texOffs(0, 34).addBox(-12.0F, -1.0872F, -8.067F, 12.0F, 2.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offset(-6.0F, -3.7818F, 3.3425F));
        PartDefinition wing1_mid = wing1.addOrReplaceChild("wing1_mid", CubeListBuilder.create().texOffs(64, 34).addBox(-12.0F, -1.069F, -8.0245F, 12.0F, 2.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offset(-12.0F, -0.0182F, -0.0425F));
        PartDefinition wing1_tip = wing1_mid.addOrReplaceChild("wing1_tip", CubeListBuilder.create().texOffs(72, 22).addBox(-12.0F, -1.069F, -6.0245F, 12.0F, 2.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offset(-12.0F, 0.0F, 0.0F));
        PartDefinition wing2 = root.addOrReplaceChild("wing2", CubeListBuilder.create().texOffs(0, 56).addBox(0.0F, -1.0872F, -8.067F, 12.0F, 2.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offset(6.0F, -3.7818F, 3.3425F));
        PartDefinition wing2_mid = wing2.addOrReplaceChild("wing2_mid", CubeListBuilder.create().texOffs(64, 52).addBox(0.0F, -1.069F, -8.0245F, 12.0F, 2.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offset(12.0F, -0.0182F, -0.0425F));
        PartDefinition wing2_tip = wing2_mid.addOrReplaceChild("wing2_tip", CubeListBuilder.create().texOffs(0, 78).addBox(0.0F, -1.069F, -6.0245F, 12.0F, 2.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offset(12.0F, 0.0F, 0.0F));
        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override public ModelPart root() { return root; }

    /**
     * Beating wings that fold at the elbow and tip; diving, they sweep back and the body points at the prey; asleep, they
     * fold up. In flight the legs are tucked back; on foot the wings fold at its sides and the legs walk. Its ground
     * attacks: the bite (the snout lunging forward and down) and the wing slam (the wings thrown open and up, then
     * swept forward together).
     */
    @Override public void setupAnim(FlighterEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = age - entity.tickCount;
        float dive = Mth.lerp(partial, entity.diveBlendO, entity.diveBlend);
        float beat = age * 0.55F;
        float walk = Mth.lerp(partial, entity.walkBlendO, entity.walkBlend), air = 1 - walk;
        float flap = Mth.sin(beat) * 0.55F * (1 - dive) * air;
        wing1.zRot = flap + 0.1F; wing2.zRot = -flap - 0.1F;
        wing1_mid.zRot = Mth.sin(beat - 0.6F) * 0.35F * (1 - dive) * air; wing2_mid.zRot = -wing1_mid.zRot;
        wing1_tip.zRot = Mth.sin(beat - 1.2F) * 0.3F * (1 - dive) * air; wing2_tip.zRot = -wing1_tip.zRot;
        // Diving: wings swept back and half folded, body pitched down at the target.
        wing1.yRot = -0.8F * dive; wing2.yRot = 0.8F * dive;
        wing1.zRot += 0.25F * dive; wing2.zRot -= 0.25F * dive;
        wing1_mid.yRot = -0.5F * dive; wing2_mid.yRot = 0.5F * dive;
        for (ModelPart part : new ModelPart[]{body, head, wing1, wing2}) part.y += Mth.sin(beat) * 0.8F * (1 - dive) * air;
        // Legs: tucked back in flight, walking on the ground.
        float gait = swing * 0.9F, step = Math.min(amount, 1) * walk;
        leg1.xRot = 1.25F * air + Mth.cos(gait) * 0.9F * step; leg2.xRot = 1.25F * air - Mth.cos(gait) * 0.9F * step;
        body.zRot = Mth.sin(gait) * 0.06F * step;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.7F;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.6F;
        tail.xRot = Mth.sin(beat + 1) * 0.15F + 0.1F;
        tail.yRot = Mth.sin(age * 0.1F) * 0.2F;
        if (attackTime > 0 && walk < 0.5F) head.xRot += Mth.sin(attackTime * Mth.PI) * 0.6F;
        // On foot: wings folded at its sides (as when asleep), opened only by the wing slam.
        float strike = entity.strikeProgress(partial);
        boolean slam = strike > 0 && entity.shownStrike == FlighterEntity.WING_SLAM, bite = strike > 0 && entity.shownStrike == FlighterEntity.BITE;
        float open = !slam ? 0 : strike < 0.45F ? Mth.sin(strike / 0.45F * Mth.HALF_PI) : Math.max(0, 1 - (strike - 0.45F) / 0.55F);
        float sweep = !slam || strike < 0.35F || strike > 0.8F ? 0 : Mth.sin((strike - 0.35F) / 0.45F * Mth.PI);
        float fold = walk * (1 - open);
        if (walk > 0) {
            wing1.zRot = Mth.lerp(fold, wing1.zRot, 1.35F) - 0.7F * open * walk + 0.8F * sweep * walk; wing2.zRot = -wing1.zRot;
            wing1_mid.zRot = Mth.lerp(fold, wing1_mid.zRot, -2.75F); wing2_mid.zRot = -wing1_mid.zRot;
            wing1_tip.zRot = Mth.lerp(fold, wing1_tip.zRot, 2.6F); wing2_tip.zRot = -wing1_tip.zRot;
            wing1.yRot = Mth.lerp(fold, wing1.yRot, -0.25F) + 1.1F * sweep * walk; wing2.yRot = -wing1.yRot;
            body.xRot += 0.12F * sweep * walk;
        }
        if (bite) {   // the snout lunges forward and down, and snaps back
            float s = Mth.sin(strike * Mth.PI);
            head.z -= 4 * s; head.y += 1.5F * s; head.xRot += 0.45F * s; body.xRot += 0.08F * s;
        }
        float roost = Mth.lerp(partial, entity.roostBlendO, entity.roostBlend);
        if (roost > 0) {   // asleep under the rock (the renderer turns it belly up): wings folded like a fan, head tucked, slow breathing
            float breath = Mth.sin(age * 0.08F) * 0.3F;
            wing1.zRot = Mth.lerp(roost, wing1.zRot, 1.35F); wing2.zRot = -Mth.lerp(roost, -wing2.zRot, 1.35F);
            wing1_mid.zRot = Mth.lerp(roost, wing1_mid.zRot, -2.75F); wing2_mid.zRot = -Mth.lerp(roost, -wing2_mid.zRot, -2.75F);
            wing1_tip.zRot = Mth.lerp(roost, wing1_tip.zRot, 2.6F); wing2_tip.zRot = -Mth.lerp(roost, -wing2_tip.zRot, 2.6F);
            wing1.yRot = Mth.lerp(roost, wing1.yRot, -0.25F); wing2.yRot = -wing1.yRot;
            head.xRot = Mth.lerp(roost, head.xRot, -0.5F); head.yRot *= 1 - roost;
            tail.xRot = Mth.lerp(roost, tail.xRot, 0); tail.yRot *= 1 - roost;
            body.y += breath * roost; wing1.y += breath * roost; wing2.y += breath * roost;
        }
        HurtReaction.recoil(this, entity, age);
    }
}
