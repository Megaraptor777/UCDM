package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.LushfiendEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Converted from Recursos/Lushfiend.bbmodel (Blockbench box-UV in 64x64 UV space; the 128x128 texture is twice that
 * resolution). Blockbench's x and y axes are mirrored into Minecraft model space (y measured down from 24 px), so
 * rotations become (-x, -y, z); rotated cubes become pivoted "cube_rN" children.
 */
public class LushfiendModel extends HierarchicalModel<LushfiendEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "lushfiend"), "main");
	private final ModelPart root;
	private final ModelPart head;
	private final ModelPart body;
	private final ModelPart arm1;
	private final ModelPart arm2;
	private final ModelPart leg1;
	private final ModelPart leg2;

	public LushfiendModel(ModelPart root) {
		this.root = root;
		this.head = root.getChild("head");
		this.body = root.getChild("body");
		this.arm1 = root.getChild("arm1");
		this.arm2 = root.getChild("arm2");
		this.leg1 = root.getChild("leg1");
		this.leg2 = root.getChild("leg2");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(34, 20).addBox(-1.975F, -4.0F, -5.0F, 4.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -3.0F));
		PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(0, 20).addBox(-5.0F, -13.0F, -3.0F, 10.0F, 7.0F, 7.0F, new CubeDeformation(0.0F))
			.texOffs(0, 34).addBox(-4.0F, -6.0F, -2.0F, 8.0F, 6.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 16.0F, -1.0F));
		body.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(40, 11).addBox(-1.0F, -3.0F, -3.0F, 3.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 2.0F, 4.0F, -0.5236F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(40, 49).addBox(-1.0F, -1.5F, 0.5981F, 2.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 2.7F, 9.0F, 0.1745F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r3", CubeListBuilder.create().texOffs(52, 0).addBox(-1.0F, -1.5F, 0.5981F, 1.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 1.9F, 13.7F, 0.3491F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r4", CubeListBuilder.create().texOffs(52, 30).addBox(-1.0F, -1.5F, 0.5981F, 1.0F, 1.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 0.6F, 18.4F, 0.6545F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r5", CubeListBuilder.create().texOffs(20, 52).addBox(-1.0F, -3.0F, -3.0F, 2.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 3.8F, 8.5F, -0.3054F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r6", CubeListBuilder.create().texOffs(26, 34).addBox(-2.0F, -7.0F, -2.0F, 4.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -12.0F, 1.0F, 0.4363F, 0.0F, 0.0F));
		body.addOrReplaceChild("cube_r7", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -6.975F, -5.0F, 10.0F, 0.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -10.0F, 4.0F, 1.5708F, -1.0036F, -1.5708F));
		body.addOrReplaceChild("cube_r8", CubeListBuilder.create().texOffs(0, 10).addBox(-5.0F, -7.0F, -5.0F, 10.0F, 0.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -10.0F, 4.0F, 2.3855F, -0.6711F, -2.6113F));
		PartDefinition arm1 = partdefinition.addOrReplaceChild("arm1", CubeListBuilder.create()
			.texOffs(40, 41).addBox(-3.0F, -2.0F, -2.0F, 3.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(-5.0F, 6.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r9", CubeListBuilder.create().texOffs(0, 45).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-1.0F, 2.0F, -1.0F, -0.7854F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r10", CubeListBuilder.create().texOffs(54, 18).addBox(-1.0F, 5.0F, 1.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 2.6F, -1.0F, -0.7854F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r11", CubeListBuilder.create().texOffs(54, 21).addBox(0.0F, 5.0F, 1.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-2.5F, 0.4F, -2.7F, -0.7854F, 0.0F, 0.0F));
		arm1.addOrReplaceChild("cube_r12", CubeListBuilder.create().texOffs(54, 24).addBox(0.0F, 5.0F, 1.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.5F, 0.4F, -2.7F, -0.7854F, 0.0F, 0.0F));
		PartDefinition arm2 = partdefinition.addOrReplaceChild("arm2", CubeListBuilder.create()
			.texOffs(26, 44).addBox(0.0F, -2.0F, -2.0F, 3.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(5.0F, 6.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r13", CubeListBuilder.create().texOffs(10, 45).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(1.0F, 2.0F, -1.0F, -0.7854F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r14", CubeListBuilder.create().texOffs(54, 27).addBox(0.0F, 5.0F, 1.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 2.6F, -1.0F, -0.7854F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r15", CubeListBuilder.create().texOffs(54, 39).addBox(-1.0F, 5.0F, 1.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.5F, 0.4F, -2.7F, -0.7854F, 0.0F, 0.0F));
		arm2.addOrReplaceChild("cube_r16", CubeListBuilder.create().texOffs(54, 42).addBox(-1.0F, 5.0F, 1.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.5F, 0.4F, -2.7F, -0.7854F, 0.0F, 0.0F));
		PartDefinition leg1 = partdefinition.addOrReplaceChild("leg1", CubeListBuilder.create()
			.texOffs(40, 0).addBox(-2.0F, 0.0F, -2.0F, 3.0F, 8.0F, 3.0F, new CubeDeformation(0.0F))
			.texOffs(20, 48).addBox(-2.5F, 7.1F, -3.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(52, 7).addBox(0.5F, 7.1F, -3.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(34, 30).addBox(-1.0F, 7.1F, -3.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(-2.0F, 16.0F, 0.0F));
		PartDefinition leg2 = partdefinition.addOrReplaceChild("leg2", CubeListBuilder.create()
			.texOffs(40, 30).addBox(-1.0F, 0.0F, -2.0F, 3.0F, 8.0F, 3.0F, new CubeDeformation(0.0F))
			.texOffs(32, 52).addBox(1.5F, 7.1F, -3.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(52, 36).addBox(-1.5F, 7.1F, -3.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
			.texOffs(20, 45).addBox(0.0F, 7.1F, -3.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(2.0F, 16.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 64, 64);
	}

	@Override public ModelPart root() { return root; }

	@Override public void setupAnim(LushfiendEntity entity, float swing, float amount, float age, float yaw, float pitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		animate(entity.deathAnimation, BossDeathAnimation.DEATH, age);
		animate(entity.idleAnimation, LushfiendAnimation.IDLE, age);
		if (!entity.isChanneling())
			animateWalk(entity.isHunting() ? LushfiendAnimation.RUN : LushfiendAnimation.WALK, swing, amount, entity.isHunting() ? 1.5F : 2F, 2.5F);
		animate(entity.castAnimation, LushfiendAnimation.CAST, age);
		animate(entity.swingAnimation, LushfiendAnimation.SWING, age);
		animate(entity.holdAnimation, LushfiendAnimation.HOLD, age);
		animate(entity.throwAnimation, LushfiendAnimation.THROW, age);
		animate(entity.attackAnimation, LushfiendAnimation.ATTACK, age);
		// The animations from the .bbmodel (idle, walk, attack) already move the head and arms along with the body; the
		// hand-authored ones (cast, hold, throw and the aggressive run) only turn the torso, so those carry them with it.
		boolean running = entity.isHunting() && !entity.isChanneling() && amount > 0.01F;
		boolean handAuthored = entity.castAnimation.isStarted() || entity.holdAnimation.isStarted() || entity.throwAnimation.isStarted()
				|| entity.swingAnimation.isStarted() || running;
		if (handAuthored && !entity.attackAnimation.isStarted()) for (ModelPart part : new ModelPart[]{head, arm1, arm2}) followBody(part);
		head.yRot += Mth.clamp(yaw, -45, 45) * Mth.DEG_TO_RAD;
		head.xRot += Mth.clamp(pitch, -30, 30) * Mth.DEG_TO_RAD;
	}

	/**
	 * In the .bbmodel the head and arms are siblings of the body, not its children, so a torso that leans or bends
	 * would leave them floating in place. This re-attaches a part: its pivot, measured from the body's rest pivot, is
	 * turned by the body's current rotation and carried to the body's current pivot, and it inherits that rotation.
	 */
	private void followBody(ModelPart part) {
		PartPose bodyRest = body.getInitialPose();
		if (Math.abs(body.xRot - bodyRest.xRot) < 1.0E-4F && Math.abs(body.yRot - bodyRest.yRot) < 1.0E-4F && Math.abs(body.zRot - bodyRest.zRot) < 1.0E-4F
				&& body.x == bodyRest.x && body.y == bodyRest.y && body.z == bodyRest.z) return;
		Vector3f offset = new Vector3f(part.x - bodyRest.x, part.y - bodyRest.y, part.z - bodyRest.z);
		offset.rotate(new Quaternionf().rotationZYX(body.zRot - bodyRest.zRot, body.yRot - bodyRest.yRot, body.xRot - bodyRest.xRot));
		part.x = body.x + offset.x; part.y = body.y + offset.y; part.z = body.z + offset.z;
		part.xRot += body.xRot - bodyRest.xRot; part.yRot += body.yRot - bodyRest.yRot; part.zRot += body.zRot - bodyRest.zRot;
	}
}
