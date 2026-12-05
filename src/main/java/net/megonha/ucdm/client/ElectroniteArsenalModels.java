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
 * Electronite's Storm Arsenal: shoulder machine guns, the crown laser turret, mechanical arms with a hammer, saw,
 * scythe or harpoon gun, and its ordnance (grenades, bomb, missile, refrigerator). Generated together with the shared
 * box-UV atlas {@code electronite_arsenal.png} (256x256). Model space: -y is up and -z forward.
 */
public final class ElectroniteArsenalModels {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/electronite_arsenal.png");
    private ElectroniteArsenalModels() { }

    /** Turret. */
    public static final class Turret extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_turret"), "main");
        private final ModelPart root;
        public final ModelPart base, gun;
        public Turret(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.base = root.getChild("base");
            this.gun = root.getChild("base").getChild("gun");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition base = root.addOrReplaceChild("base", CubeListBuilder.create().texOffs(58, 62).addBox(-3.5F, -3.0F, -3.5F, 7.0F, 3.0F, 7.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            PartDefinition gun = base.addOrReplaceChild("gun", CubeListBuilder.create().texOffs(140, 46).addBox(-2.5F, -2.0F, -5.0F, 5.0F, 4.0F, 9.0F).texOffs(6, 74).addBox(2.5F, -1.5F, -2.0F, 2.0F, 3.0F, 4.0F).texOffs(8, 62).addBox(-2.05F, -1.25F, -14.0F, 2.0F, 2.0F, 9.0F).texOffs(30, 62).addBox(0.05F, -1.25F, -14.0F, 2.0F, 2.0F, 9.0F).texOffs(48, 74).addBox(-2.0F, -3.0F, -3.0F, 4.0F, 1.0F, 5.0F), PartPose.offsetAndRotation(0.0F, -4.5F, 0.0F, 0.0F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    /** LaserTurret. */
    public static final class LaserTurret extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_laserturret"), "main");
        private final ModelPart root;
        public final ModelPart base, head;
        public LaserTurret(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.base = root.getChild("base");
            this.head = root.getChild("base").getChild("head");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition base = root.addOrReplaceChild("base", CubeListBuilder.create().texOffs(86, 62).addBox(-4.0F, -2.0F, -4.0F, 8.0F, 2.0F, 8.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            PartDefinition head = base.addOrReplaceChild("head", CubeListBuilder.create().texOffs(194, 46).addBox(-3.0F, -3.0F, -3.5F, 6.0F, 5.0F, 7.0F).texOffs(118, 62).addBox(-1.5F, -2.0F, -10.25F, 3.0F, 3.0F, 7.0F).texOffs(88, 74).addBox(-2.0F, -2.5F, -11.0F, 4.0F, 4.0F, 1.0F), PartPose.offsetAndRotation(0.0F, -3.5F, 0.0F, 0.0F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    /** MechArm. */
    public static final class MechArm extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_mecharm"), "main");
        private final ModelPart root;
        public final ModelPart upper, lower, wrist;
        public MechArm(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.upper = root.getChild("upper");
            this.lower = root.getChild("upper").getChild("lower");
            this.wrist = root.getChild("upper").getChild("lower").getChild("wrist");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition upper = root.addOrReplaceChild("upper", CubeListBuilder.create().texOffs(138, 62).addBox(-2.5F, -2.5F, -2.5F, 5.0F, 5.0F, 5.0F).texOffs(68, 0).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 16.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            PartDefinition lower = upper.addOrReplaceChild("lower", CubeListBuilder.create().texOffs(188, 62).addBox(-2.5F, -2.0F, -2.5F, 5.0F, 4.0F, 5.0F).texOffs(84, 0).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 16.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 16.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            PartDefinition wrist = lower.addOrReplaceChild("wrist", CubeListBuilder.create().texOffs(66, 74).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 2.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 16.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    /** Hammer. */
    public static final class Hammer extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_hammer"), "main");
        private final ModelPart root;
        public final ModelPart main;
        public Hammer(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.main = root.getChild("main");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create().texOffs(220, 46).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 10.0F, 2.0F).texOffs(202, 0).addBox(-6.0F, 10.0F, -4.0F, 12.0F, 8.0F, 8.0F).texOffs(228, 46).addBox(-7.0F, 11.0F, -3.0F, 1.0F, 6.0F, 6.0F).texOffs(242, 46).addBox(6.0F, 11.0F, -3.0F, 1.0F, 6.0F, 6.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    /** Saw. */
    public static final class Saw extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_saw"), "main");
        private final ModelPart root;
        public final ModelPart main, disc;
        public Saw(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.main = root.getChild("main");
            this.disc = root.getChild("main").getChild("disc");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create().texOffs(208, 62).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 6.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            PartDefinition disc = main.addOrReplaceChild("disc", CubeListBuilder.create().texOffs(96, 0).addBox(-9.0F, -9.0F, -0.5F, 18.0F, 18.0F, 1.0F).texOffs(18, 74).addBox(-2.0F, -2.0F, -1.5F, 4.0F, 4.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 12.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    /** Scythe. */
    public static final class Scythe extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_scythe"), "main");
        private final ModelPart root;
        public final ModelPart main, blade, blade2, blade3;
        public Scythe(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.main = root.getChild("main");
            this.blade = root.getChild("main").getChild("blade");
            this.blade2 = root.getChild("main").getChild("blade").getChild("blade2");
            this.blade3 = root.getChild("main").getChild("blade").getChild("blade2").getChild("blade3");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create().texOffs(60, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 20.0F, 2.0F).texOffs(32, 74).addBox(-2.0F, 18.0F, -2.0F, 4.0F, 3.0F, 4.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            PartDefinition blade = main.addOrReplaceChild("blade", CubeListBuilder.create().texOffs(130, 74).addBox(0.0F, -1.5F, -0.5F, 9.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 19.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            PartDefinition blade2 = blade.addOrReplaceChild("blade2", CubeListBuilder.create().texOffs(150, 74).addBox(0.0F, -1.5F, -1.0F, 7.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(9.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.611F));
            PartDefinition blade3 = blade2.addOrReplaceChild("blade3", CubeListBuilder.create().texOffs(222, 74).addBox(0.0F, -1.0F, -0.5F, 6.0F, 2.0F, 1.0F), PartPose.offsetAndRotation(7.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.698F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    /** HarpoonGun. */
    public static final class HarpoonGun extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_harpoongun"), "main");
        private final ModelPart root;
        public final ModelPart main;
        public HarpoonGun(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.main = root.getChild("main");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create().texOffs(120, 46).addBox(-2.5F, 0.0F, -2.5F, 5.0F, 9.0F, 5.0F).texOffs(98, 74).addBox(-1.5F, 9.0F, -1.5F, 3.0F, 2.0F, 3.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    /** HarpoonHead. */
    public static final class HarpoonHead extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_harpoonhead"), "main");
        private final ModelPart root;
        public final ModelPart main;
        public HarpoonHead(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.main = root.getChild("main");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create().texOffs(168, 46).addBox(-0.5F, -0.5F, -6.0F, 1.0F, 1.0F, 12.0F).texOffs(110, 74).addBox(-1.5F, -1.5F, -7.0F, 3.0F, 3.0F, 2.0F).texOffs(82, 74).addBox(-1.0F, -2.5F, -5.6F, 2.0F, 5.0F, 1.0F).texOffs(236, 74).addBox(-2.5F, -1.0F, -4.6F, 5.0F, 2.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    /** Grenade. */
    public static final class Grenade extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_grenade"), "main");
        private final ModelPart root;
        public final ModelPart main;
        public Grenade(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.main = root.getChild("main");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create().texOffs(220, 62).addBox(-2.0F, -2.5F, -2.0F, 4.0F, 5.0F, 4.0F).texOffs(248, 74).addBox(-1.0F, -3.5F, -1.0F, 2.0F, 1.0F, 2.0F).texOffs(166, 74).addBox(1.85F, -3.5F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    /** ShockGrenade. */
    public static final class ShockGrenade extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_shockgrenade"), "main");
        private final ModelPart root;
        public final ModelPart main;
        public ShockGrenade(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.main = root.getChild("main");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create().texOffs(236, 62).addBox(-2.0F, -2.5F, -2.0F, 4.0F, 5.0F, 4.0F).texOffs(0, 82).addBox(-1.0F, -3.5F, -1.0F, 2.0F, 1.0F, 2.0F).texOffs(170, 74).addBox(1.85F, -3.5F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    /** Bomb. */
    public static final class Bomb extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_bomb"), "main");
        private final ModelPart root;
        public final ModelPart main;
        public Bomb(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.main = root.getChild("main");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create().texOffs(0, 46).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 8.0F, 8.0F).texOffs(32, 46).addBox(-3.0F, -5.0F, -3.0F, 6.0F, 10.0F, 6.0F).texOffs(158, 62).addBox(-5.0F, -2.5F, -2.5F, 10.0F, 5.0F, 5.0F).texOffs(134, 0).addBox(-3.5F, -3.5F, -5.0F, 7.0F, 7.0F, 10.0F).texOffs(174, 74).addBox(-1.5F, -6.0F, -1.5F, 3.0F, 1.0F, 3.0F).texOffs(186, 74).addBox(-0.5F, -9.0F, -0.5F, 1.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    /** Missile. */
    public static final class Missile extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_missile"), "main");
        private final ModelPart root;
        public final ModelPart main;
        public Missile(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.main = root.getChild("main");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create().texOffs(168, 0).addBox(-2.0F, -2.0F, -7.0F, 4.0F, 4.0F, 13.0F).texOffs(120, 74).addBox(-1.5F, -1.5F, -9.0F, 3.0F, 3.0F, 2.0F).texOffs(8, 82).addBox(-0.5F, -0.5F, -10.0F, 1.0F, 1.0F, 1.0F).texOffs(190, 74).addBox(-4.5F, -0.5F, 2.6F, 9.0F, 1.0F, 3.0F).texOffs(0, 62).addBox(-0.5F, -4.5F, 2.2F, 1.0F, 9.0F, 3.0F).texOffs(214, 74).addBox(-1.5F, -1.5F, 6.0F, 3.0F, 3.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
    /** Fridge. */
    public static final class Fridge extends Model {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "electronite_fridge"), "main");
        private final ModelPart root;
        public final ModelPart main;
        public Fridge(ModelPart root) {
            super(RenderType::entityCutoutNoCull); this.root = root;
            this.main = root.getChild("main");
        }
        public static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition(); PartDefinition root = mesh.getRoot();
            PartDefinition main = root.addOrReplaceChild("main", CubeListBuilder.create().texOffs(0, 0).addBox(-8.0F, -32.0F, -7.0F, 16.0F, 32.0F, 14.0F).texOffs(56, 46).addBox(-8.5F, -33.0F, -7.5F, 17.0F, 1.0F, 15.0F).texOffs(52, 62).addBox(3.75F, -29.0F, -8.0F, 2.0F, 10.0F, 1.0F).texOffs(0, 74).addBox(3.75F, -17.0F, -8.0F, 2.0F, 7.0F, 1.0F).texOffs(12, 82).addBox(-7.5F, -20.5F, -7.6F, 15.0F, 1.0F, 1.0F), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
            return LayerDefinition.create(mesh, 256, 256);
        }
        @Override public void renderToBuffer(PoseStack pose, VertexConsumer vertices, int light, int overlay, int color) { root.render(pose, vertices, light, overlay, color); }
    }
}
