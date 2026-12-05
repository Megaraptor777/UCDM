package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.KingLurkerEntity;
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
 * King Lurker (Blockbench export inside a "bounce" pivot, drawn at twice its size by the renderer). Every move is posed
 * by hand: the scuttling gait and the climb, the claw strike, the five dodges and one pose per skill.
 */
public class KingLurkerModel extends HierarchicalModel<KingLurkerEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "king_lurker"), "main");
    final ModelPart root, bounce, king, head, body, arm1, arm2, leg1, leg2, leg3, leg4;
    private final ModelPart[] legs;

    public KingLurkerModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        king = bounce.getChild("kinglurker");
        head = king.getChild("head");
        body = king.getChild("body");
        arm1 = king.getChild("arm1");
        arm2 = king.getChild("arm2");
        leg1 = king.getChild("leg1");
        leg2 = king.getChild("leg2");
        leg3 = king.getChild("leg3");
        leg4 = king.getChild("leg4");
        legs = new ModelPart[]{leg1, leg2, leg3, leg4};
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
		PartDefinition kinglurker = bounce.addOrReplaceChild("kinglurker", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
		PartDefinition head = kinglurker.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(60, 90).addBox(-6F, -12F, -10F, 12F, 12F, 16F, new CubeDeformation(0.0F))
				.texOffs(108, 24).addBox(-5F, -16F, -9F, 2F, 4F, 14F, new CubeDeformation(0.0F))
				.texOffs(116, 105).addBox(3F, -16F, -9F, 2F, 4F, 14F, new CubeDeformation(0.0F))
				.texOffs(116, 149).addBox(3F, -19F, -1F, 2F, 3F, 3F, new CubeDeformation(0.0F))
				.texOffs(126, 149).addBox(3F, -19F, -6F, 2F, 3F, 3F, new CubeDeformation(0.0F))
				.texOffs(146, 149).addBox(-5F, -19F, -6F, 2F, 3F, 3F, new CubeDeformation(0.0F))
				.texOffs(136, 149).addBox(-5F, -19F, -1F, 2F, 3F, 3F, new CubeDeformation(0.0F))
				.texOffs(84, 148).addBox(-3F, -18F, -9F, 6F, 6F, 2F, new CubeDeformation(0.0F))
				.texOffs(144, 73).addBox(-2F, -19F, -9F, 4F, 1F, 2F, new CubeDeformation(0.0F))
				.texOffs(148, 105).addBox(-3F, -16F, 3F, 6F, 4F, 2F, new CubeDeformation(0.0F))
				.texOffs(152, 56).addBox(-4F, -19F, 3F, 3F, 3F, 2F, new CubeDeformation(0.0F))
				.texOffs(152, 61).addBox(1F, -19F, 3F, 3F, 3F, 2F, new CubeDeformation(0.0F))
				.texOffs(44, 144).addBox(-14F, -15F, 0.0F, 4F, 8F, 4F, new CubeDeformation(0.0F))
				.texOffs(134, 123).addBox(-22F, -15F, 0.0F, 8F, 4F, 4F, new CubeDeformation(0.0F))
				.texOffs(0, 146).addBox(-10F, -11F, 0.0F, 4F, 4F, 4F, new CubeDeformation(0.0F))
				.texOffs(134, 131).addBox(14F, -15F, 0.0F, 8F, 4F, 4F, new CubeDeformation(0.0F))
				.texOffs(144, 44).addBox(10F, -15F, 0.0F, 4F, 8F, 4F, new CubeDeformation(0.0F))
				.texOffs(68, 148).addBox(6F, -11F, 0.0F, 4F, 4F, 4F, new CubeDeformation(0.0F))
				.texOffs(108, 0).addBox(-4F, -8F, -27F, 8F, 7F, 17F, new CubeDeformation(0.0F))
				.texOffs(112, 76).addBox(-4F, -1F, -13F, 0.0F, 3F, 1F, new CubeDeformation(0.0F))
				.texOffs(112, 80).addBox(4F, -1F, -13F, 0.0F, 3F, 1F, new CubeDeformation(0.0F))
				.texOffs(108, 46).addBox(4F, -1F, -12F, 0.0F, 1F, 1F, new CubeDeformation(0.0F))
				.texOffs(110, 46).addBox(4F, -1F, -14.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(112, 46).addBox(4F, -1F, -17.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(112, 88).addBox(-4F, -1F, -18F, 0.0F, 1F, 1F, new CubeDeformation(0.0F))
				.texOffs(114, 122).addBox(-3.5F, -1F, -27F, 1.0F, 1F, 0.0F, new CubeDeformation(0.0F))
				.texOffs(16, 150).addBox(-2.5F, -1F, -27F, 1.0F, 3F, 0.0F, new CubeDeformation(0.0F))
				.texOffs(152, 66).addBox(-0.5F, -1F, -27F, 1.0F, 3F, 0.0F, new CubeDeformation(0.0F))
				.texOffs(18, 150).addBox(1.5F, -1F, -27F, 1.0F, 3F, 0.0F, new CubeDeformation(0.0F))
				.texOffs(128, 42).addBox(2.5F, -1F, -27F, 1.0F, 1F, 0.0F, new CubeDeformation(0.0F))
				.texOffs(114, 46).addBox(-4F, -1F, -15F, 0.0F, 1F, 1F, new CubeDeformation(0.0F))
				.texOffs(114, 88).addBox(-4F, -1F, -12F, 0.0F, 1F, 1F, new CubeDeformation(0.0F))
				.texOffs(112, 84).addBox(4F, -1F, -15.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(114, 76).addBox(4F, -1F, -18.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(114, 118).addBox(4F, -1F, -21.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(116, 46).addBox(4F, -1F, -20.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(126, 46).addBox(-4F, -1F, -20.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(18, 146).addBox(-4F, -1F, -21.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(128, 145).addBox(4F, -1F, -24.3F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(118, 46).addBox(4F, -1F, -23.3F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(122, 46).addBox(-4F, -1F, -23.3F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(132, 145).addBox(-4F, -1F, -24.3F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(130, 145).addBox(4F, -1F, -26.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(120, 46).addBox(4F, -1F, -25.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(16, 146).addBox(-4F, -1F, -26.8F, 0.0F, 3F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(124, 46).addBox(-4F, -1F, -25.8F, 0.0F, 1F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(114, 80).addBox(-4F, -1F, -16F, 0.0F, 3F, 1F, new CubeDeformation(0.0F))
				.texOffs(114, 84).addBox(-4F, -1F, -19F, 0.0F, 3F, 1F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -42F, -24F));
		PartDefinition body = kinglurker.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 48).addBox(-8F, -6F, -14F, 16F, 12F, 30F, new CubeDeformation(0.0F))
				.texOffs(0, 0).addBox(-12F, -12F, 16F, 24F, 18F, 30F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -20F, 0.0F));
		body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(0, 90).addBox(-6F, -13F, -37.2F, 12F, 12F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 20F, 0.0F, -0.7854F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r2", CubeListBuilder.create().texOffs(92, 48).addBox(-4F, -10.0F, -7.0F, 8F, 10.0F, 18.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -17.6181F, -27.7186F, -1.309F, 0.0F, 0.0F));
		body.addOrReplaceChild("body_r3", CubeListBuilder.create().texOffs(117, 77).addBox(-3F, -15F, 1F, 17F, 28F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -7F, -3F, 1.5708F, -0.3491F, -1.5708F));
		body.addOrReplaceChild("body_r4", CubeListBuilder.create().texOffs(61, 119).addBox(14F, -13F, 1F, 6F, 24F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -7F, -3F, 1.5708F, -0.3491F, -1.5708F));
		body.addOrReplaceChild("body_r5", CubeListBuilder.create().texOffs(145, 57).addBox(20F, -9F, 1F, 3F, 16F, 0.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, -7F, -3F, 1.5708F, -0.3491F, -1.5708F));
		PartDefinition arm1 = kinglurker.addOrReplaceChild("arm1", CubeListBuilder.create(), PartPose.offset(-8F, -24F, -10F));
		arm1.addOrReplaceChild("arm1_r1", CubeListBuilder.create().texOffs(20, 120).addBox(-3F, -2.5F, -2.5F, 4F, 6F, 6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("arm1_r2", CubeListBuilder.create().texOffs(40, 120).addBox(-1F, -0.5F, -10.5F, 2F, 4F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("arm1_r3", CubeListBuilder.create().texOffs(100, 148).addBox(-1F, -8.5F, -10.5F, 2F, 8F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("arm1_r4", CubeListBuilder.create().texOffs(114, 135).addBox(-2.4F, -10.5F, -16.5F, 2.0F, 2F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("arm1_r5", CubeListBuilder.create().texOffs(134, 139).addBox(0.4F, -10.5F, -16.5F, 2.0F, 2F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		PartDefinition arm2 = kinglurker.addOrReplaceChild("arm2", CubeListBuilder.create(), PartPose.offset(8F, -24F, -10F));
		arm2.addOrReplaceChild("arm2_r1", CubeListBuilder.create().texOffs(114, 123).addBox(-1F, -2.5F, -2.5F, 4F, 6F, 6F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("arm2_r2", CubeListBuilder.create().texOffs(20, 132).addBox(-1F, -0.5F, -10.5F, 2F, 4F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("arm2_r3", CubeListBuilder.create().texOffs(108, 149).addBox(-1F, -8.5F, -10.5F, 2F, 8F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("arm2_r4", CubeListBuilder.create().texOffs(140, 24).addBox(0.4F, -10.5F, -16.5F, 2.0F, 2F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("arm2_r5", CubeListBuilder.create().texOffs(140, 34).addBox(-2.4F, -10.5F, -16.5F, 2.0F, 2F, 8F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1F, 0.5F, -1.5F, 0.9163F, 0.0F, 0.0F));
		PartDefinition leg1 = kinglurker.addOrReplaceChild("leg1", CubeListBuilder.create()
				.texOffs(40, 132).addBox(-4F, -2F, -4F, 4F, 6F, 6F, new CubeDeformation(0.0F))
				.texOffs(128, 44).addBox(-10F, 0.0F, -2F, 6F, 2F, 2F, new CubeDeformation(0.0F))
				.texOffs(92, 76).addBox(-18F, -6F, -4F, 4F, 8F, 6F, new CubeDeformation(0.0F))
				.texOffs(60, 143).addBox(-16F, 2F, -2F, 2F, 18F, 2F, new CubeDeformation(0.0F)), PartPose.offset(-8F, -20F, 0.0F));
		leg1.addOrReplaceChild("leg1_r1", CubeListBuilder.create().texOffs(108, 42).addBox(-6F, -3F, -1F, 8F, 2F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12F, 1F, -1F, 0.0F, 0.0F, 0.7854F));
		PartDefinition leg2 = kinglurker.addOrReplaceChild("leg2", CubeListBuilder.create()
				.texOffs(74, 132).addBox(0.0F, -2F, -4F, 4F, 6F, 6F, new CubeDeformation(0.0F))
				.texOffs(148, 111).addBox(4F, 0.0F, -2F, 6F, 2F, 2F, new CubeDeformation(0.0F))
				.texOffs(74, 118).addBox(14F, -6F, -4F, 4F, 8F, 6F, new CubeDeformation(0.0F))
				.texOffs(20, 144).addBox(14F, 2F, -2F, 2F, 18F, 2F, new CubeDeformation(0.0F)), PartPose.offset(8F, -20F, 0.0F));
		leg2.addOrReplaceChild("leg2_r1", CubeListBuilder.create().texOffs(68, 144).addBox(-2F, -3F, -1F, 8F, 2F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(12F, 1F, -1F, 0.0F, 0.0F, -0.7854F));
		PartDefinition leg3 = kinglurker.addOrReplaceChild("leg3", CubeListBuilder.create()
				.texOffs(94, 132).addBox(-4F, -2F, -4F, 4F, 6F, 6F, new CubeDeformation(0.0F))
				.texOffs(148, 115).addBox(-10F, 0.0F, -2F, 6F, 2F, 2F, new CubeDeformation(0.0F))
				.texOffs(94, 118).addBox(-18F, -6F, -4F, 4F, 8F, 6F, new CubeDeformation(0.0F))
				.texOffs(28, 144).addBox(-16F, 2F, -2F, 2F, 18F, 2F, new CubeDeformation(0.0F)), PartPose.offset(-8F, -20F, 10F));
		leg3.addOrReplaceChild("leg3_r1", CubeListBuilder.create().texOffs(88, 144).addBox(-6F, -3F, -1F, 8F, 2F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-12F, 1F, -1F, 0.0F, 0.0F, 0.7854F));
		PartDefinition leg4 = kinglurker.addOrReplaceChild("leg4", CubeListBuilder.create()
				.texOffs(0, 134).addBox(0.0F, -2F, -4F, 4F, 6F, 6F, new CubeDeformation(0.0F))
				.texOffs(148, 119).addBox(4F, 0.0F, -2F, 6F, 2F, 2F, new CubeDeformation(0.0F))
				.texOffs(0, 120).addBox(14F, -6F, -4F, 4F, 8F, 6F, new CubeDeformation(0.0F))
				.texOffs(36, 144).addBox(14F, 2F, -2F, 2F, 18F, 2F, new CubeDeformation(0.0F)), PartPose.offset(8F, -20F, 10F));
		leg4.addOrReplaceChild("leg4_r1", CubeListBuilder.create().texOffs(108, 145).addBox(-2F, -3F, -1F, 8F, 2F, 2F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(12F, 1F, -1F, 0.0F, 0.0F, -0.7854F));
        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override public ModelPart root() { return root; }

    /** Legs on the model's -x side (leg1, leg3) lift with +zRot; the other side is mirrored. */
    private static void stride(ModelPart leg, float phase, float amount, boolean minusX) {
        float side = minusX ? 1 : -1;
        leg.yRot += Mth.sin(phase) * 0.35F * amount * side;
        leg.zRot += Math.max(0, Mth.cos(phase)) * 0.4F * amount * side;
    }
    /** Spreads (positive) or gathers (negative) all four legs. */
    private void splay(float amount) {
        leg1.zRot -= amount; leg3.zRot -= amount; leg2.zRot += amount; leg4.zRot += amount;
    }
    /** 0 -> 1 -> 0 over [start, end] seconds, eased in and out over {@code ease} seconds. */
    private static float window(float t, float start, float end, float ease) {
        if (t <= start || t >= end) return 0;
        return Math.min(1, Math.min((t - start) / ease, (end - t) / ease));
    }
    private static float seconds(net.minecraft.world.entity.AnimationState state, float age) {
        state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F;
    }

    @Override public void setupAnim(KingLurkerEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float partial = Mth.frac(age);
        float climb = Mth.lerp(partial, entity.climbBlendO, entity.climbBlend);
        float walk = amount * (1 - climb), still = Math.max(0, 1 - amount - climb);
        float gait = swing * 0.55F, scramble = age * 0.35F;
        // A heavy scuttle in diagonal pairs; on walls a faster scramble with the body pitched up.
        stride(leg1, gait, walk, true); stride(leg4, gait, walk, false);
        stride(leg3, gait + Mth.PI, walk, true); stride(leg2, gait + Mth.PI, walk, false);
        stride(leg1, scramble, 0.8F * climb, true); stride(leg4, scramble, 0.8F * climb, false);
        stride(leg3, scramble + Mth.PI, 0.8F * climb, true); stride(leg2, scramble + Mth.PI, 0.8F * climb, false);
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.2F * walk;
        king.xRot = -0.35F * climb;
        body.yScale = 1 + Mth.sin(age * 0.08F) * 0.03F * still;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.6F + Mth.sin(age * 0.04F) * 0.1F * still;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.5F + Mth.sin(age * 0.06F) * 0.05F;
        arm1.xRot += Mth.sin(age * 0.07F) * 0.06F + Mth.sin(gait) * 0.18F * walk;
        arm2.xRot += Mth.sin(age * 0.07F + 1) * 0.06F - Mth.sin(gait) * 0.18F * walk;

        if (entity.attackAnimation.isStarted()) {   // both claws rise and come down together, the head lunging after them
            float t = seconds(entity.attackAnimation, age) / 0.9F;
            if (t >= 1) entity.attackAnimation.stop();
            else {
                float raise = t < 0.4F ? t / 0.4F : Math.max(0, 1 - (t - 0.4F) / 0.6F);
                float slam = t < 0.4F ? 0 : Mth.sin((t - 0.4F) / 0.6F * Mth.PI);
                arm1.xRot += -1.0F * raise + 0.9F * slam; arm2.xRot += -1.0F * raise + 0.9F * slam;
                arm1.zRot += 0.3F * raise; arm2.zRot -= 0.3F * raise;
                head.xRot += 0.35F * slam - 0.25F * raise; head.z -= 3 * slam;
                king.xRot += 0.1F * slam - 0.08F * raise;
            }
        }
        if (entity.castAnimation.isStarted()) castPose(entity.shownCast, seconds(entity.castAnimation, age), age);
        if (entity.dodgeAnimation.isStarted()) {
            float t = seconds(entity.dodgeAnimation, age);
            float length = entity.shownDodge == KingLurkerEntity.DODGE_JUMP ? KingLurkerEntity.DODGE_JUMP_TICKS / 20F : KingLurkerEntity.DODGE_TICKS / 20F;
            if (t >= length + 0.2F) entity.dodgeAnimation.stop();
            else dodgePose(entity.shownDodge, Mth.clamp(t / length, 0, 1));
        }
        animate(entity.deathAnimation, BossDeathAnimation.DEATH, age);
    }

    private void castPose(int cast, float t, float age) {
        switch (cast) {
            case KingLurkerEntity.FIELD -> {   // rears up, claws flung wide as the sphere closes around it
                float w = window(t, 0, KingLurkerEntity.FIELD_CAST / 20F, 0.25F), pulse = window(t, 0.35F, 0.65F, 0.1F);
                king.xRot -= 0.3F * w; bounce.y += 2 * w;
                arm1.xRot -= 0.8F * w; arm2.xRot -= 0.8F * w; arm1.zRot += 0.7F * w; arm2.zRot -= 0.7F * w;
                head.xRot -= 0.45F * w;
                splay(0.2F * w);
                body.xScale += 0.05F * pulse; body.yScale += 0.05F * pulse; body.zScale += 0.03F * pulse;
            }
            case KingLurkerEntity.CHILDREN, KingLurkerEntity.SOLDIERS -> {   // a roar to the sky, claws beating, then a stomp as they arrive
                float w = window(t, 0, KingLurkerEntity.SUMMON_CAST / 20F, 0.3F), stomp = window(t, KingLurkerEntity.SUMMON_AT / 20F - 0.05F, KingLurkerEntity.SUMMON_AT / 20F + 0.35F, 0.12F);
                head.xRot -= 0.65F * w; head.yRot += Mth.sin(age * 1.4F) * 0.08F * w;
                arm1.xRot += (-1.1F + Mth.sin(age * 0.9F) * 0.35F) * w; arm2.xRot += (-1.1F - Mth.sin(age * 0.9F) * 0.35F) * w;
                king.xRot -= 0.15F * w;
                splay(0.25F * w);
                bounce.y += 3 * stomp; splay(0.25F * stomp);
                body.yScale += Mth.sin(age * 0.9F) * 0.03F * w;
            }
            case KingLurkerEntity.GAMMA -> {   // crouches low, trembling as it charges, then holds steady with the forehead blazing
                float w = window(t, 0, KingLurkerEntity.GAMMA_CAST / 20F, 0.3F);
                float charge = t < KingLurkerEntity.GAMMA_START / 20F ? t / (KingLurkerEntity.GAMMA_START / 20F) : 1;
                float firing = window(t, KingLurkerEntity.GAMMA_START / 20F, KingLurkerEntity.GAMMA_END / 20F, 0.1F);
                bounce.y += 3 * w; splay(0.25F * w);
                arm1.xRot += 0.5F * w; arm2.xRot += 0.5F * w; arm1.zRot += 0.25F * w; arm2.zRot -= 0.25F * w;
                head.xRot -= 0.15F * w;
                head.yRot += Mth.sin(age * 3.1F) * 0.035F * charge * (1 - firing);
                head.zScale += 0.08F * firing; head.z += 1.5F * firing;   // the recoil of the beam pushing back on it
                king.zRot += Mth.sin(age * 2.3F) * 0.01F * firing;
            }
            case KingLurkerEntity.LEAP -> {   // gathers itself, then flies stretched out, then absorbs the landing
                float windup = KingLurkerEntity.LEAP_WINDUP / 20F, land = (KingLurkerEntity.LEAP_WINDUP + KingLurkerEntity.LEAP_FLIGHT) / 20F;
                float crouch = window(t, 0, windup + 0.05F, 0.2F), flight = window(t, windup - 0.05F, land + 0.05F, 0.08F);
                float absorb = window(t, land - 0.02F, KingLurkerEntity.LEAP_CAST / 20F, 0.15F);
                bounce.y += 6 * crouch + 3 * absorb; splay(0.45F * crouch + 0.3F * absorb);
                arm1.xRot += 0.5F * crouch - 1.2F * flight; arm2.xRot += 0.5F * crouch - 1.2F * flight;
                for (ModelPart leg : legs) leg.yRot += (leg == leg1 || leg == leg3 ? 0.5F : -0.5F) * flight;
                splay(-0.3F * flight);
                king.xRot += 0.2F * flight - 0.12F * crouch;
                head.xRot -= 0.25F * flight;
            }
            case KingLurkerEntity.BLAST -> {   // curls in on itself, swelling and shaking, then everything is flung outward
                float burstAt = KingLurkerEntity.BLAST_AT / 20F;
                float curl = window(t, 0, burstAt + 0.02F, 0.4F) * Math.min(1, t / burstAt);
                float burst = window(t, burstAt - 0.03F, KingLurkerEntity.BLAST_CAST / 20F, 0.08F);
                splay(-0.35F * curl + 0.6F * burst);
                arm1.yRot += 0.6F * curl; arm2.yRot -= 0.6F * curl; arm1.xRot += 0.4F * curl;
                arm1.zRot += 1.0F * burst; arm2.zRot -= 1.0F * burst; arm1.xRot -= 0.6F * burst; arm2.xRot -= 0.6F * burst;
                head.xRot += 0.4F * curl - 0.55F * burst;
                float swell = 0.12F * curl + 0.15F * burst, shake = Mth.sin(age * 4.1F) * 0.02F * curl;
                body.xScale += swell; body.yScale += swell; body.zScale += swell * 0.6F;
                king.zRot += shake; king.xRot += shake * 0.5F;
                bounce.y += 2 * curl - 1.5F * burst;
            }
            default -> { }
        }
    }

    private void dodgePose(int dodge, float t) {
        float w = Mth.sin(t * Mth.PI);
        switch (dodge) {
            case KingLurkerEntity.DODGE_LEFT, KingLurkerEntity.DODGE_RIGHT -> {   // a sideways skip, leaning into it, head turned back at the threat
                float side = dodge == KingLurkerEntity.DODGE_LEFT ? 1 : -1;
                king.zRot += 0.3F * side * w; bounce.y -= 2.5F * w;
                head.yRot -= 0.45F * side * w;
                (side > 0 ? leg1 : leg2).zRot += 0.4F * side * w; (side > 0 ? leg3 : leg4).zRot += 0.4F * side * w;
                (side > 0 ? leg2 : leg1).zRot += 0.25F * side * w; (side > 0 ? leg4 : leg3).zRot += 0.25F * side * w;
            }
            case KingLurkerEntity.DODGE_BACK -> {   // rears back with its claws up to guard
                king.xRot -= 0.3F * w; bounce.y -= 1.5F * w;
                arm1.xRot -= 0.9F * w; arm2.xRot -= 0.9F * w; head.z += 3 * w; head.xRot -= 0.25F * w;
            }
            case KingLurkerEntity.DODGE_FORWARD -> {   // ducks under and lunges ahead, legs sweeping back
                king.xRot += 0.25F * w; bounce.y += 2 * w;
                for (ModelPart leg : legs) leg.yRot += (leg == leg1 || leg == leg3 ? 0.4F : -0.4F) * w;
                head.xRot += 0.2F * w;
            }
            case KingLurkerEntity.DODGE_JUMP -> {   // legs tucked in mid-air, a half twist, splayed again for the landing
                float tuck = window(t, 0.1F, 0.85F, 0.15F), land = window(t, 0.8F, 1.01F, 0.08F);
                splay(-0.55F * tuck + 0.35F * land);
                king.yRot += Mth.sin(t * Mth.PI) * 0.3F;
                arm1.xRot -= 0.6F * tuck; arm2.xRot -= 0.6F * tuck;
                bounce.y += 2 * land;
            }
            default -> { }
        }
    }

    /** Moves the pose to the forehead above the jaws (on the head, 12 px up and 10 px forward of its pivot). */
    public void translateToForehead(PoseStack pose) {
        root.translateAndRotate(pose); bounce.translateAndRotate(pose); king.translateAndRotate(pose); head.translateAndRotate(pose);
        pose.translate(0, -11 / 16F, -10.5F / 16F);
    }
}
