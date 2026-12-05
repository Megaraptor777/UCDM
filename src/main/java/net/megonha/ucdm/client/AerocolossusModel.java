package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.AerocolossusEntity;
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
 * Aerocolossus, the celestial dragon (the author's model, Recursos/aerocolossus/Aerocolossus.bbmodel, turned into Java by
 * Recursos/aerocolossus/gerar_modelo.py from modelo.java.txt: edit those, not this file). The head (with its jaw and
 * crest), the body (neck, torso and chest, and a tail of five segments, each carrying its spine), both wings and both
 * legs. In flight the wings beat slowly and heavily (a quick downstroke that twists and sweeps forward, the body riding
 * each beat a moment later), glide held wide, sweep back at supersonic speed, fold for the drill and spread flat and still
 * for the Steel Wings; the tail trails the beat and swings into turns, the legs trail behind. On the ground it stands and
 * strides on its two legs, the wings folded at its sides.
 */
public class AerocolossusModel extends HierarchicalModel<AerocolossusEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "aerocolossus"), "main");
    final ModelPart root, bounce, head, jaw, body, wing1, wing2, leg1, leg2;
    final ModelPart[] tail = new ModelPart[5];

    public AerocolossusModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce");
        head = bounce.getChild("head"); jaw = head.getChild("jaw");
        body = bounce.getChild("body");
        ModelPart parent = body;
        for (int i = 0; i < tail.length; i++) { tail[i] = parent.getChild("tail" + (i + 1)); parent = tail[i]; }
        wing1 = bounce.getChild("wing1"); wing2 = bounce.getChild("wing2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
        PartDefinition head = bounce.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(144, 145).addBox(-5F, -8F, -13F, 10F, 12F, 16F, new CubeDeformation(0.0F))
                .texOffs(140, 0).addBox(-4F, -4F, -37F, 8F, 5F, 24F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -42F, -20F));
        head.addOrReplaceChild("head_r1", CubeListBuilder.create().texOffs(176, 192).addBox(-3.0F, -6F, -20F, 6.0F, 4F, 11F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-0.025F, 11F, 5F, -0.2182F, 0.0F, 0.0F));
        head.addOrReplaceChild("head_r2", CubeListBuilder.create().texOffs(102, 156).addBox(-1F, -8F, -8F, 2F, 16F, 16F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -8F, 2F, -0.7854F, 0.0F, 0.0F));
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(144, 119).addBox(-3F, -1F, -22F, 6F, 4F, 22F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 2F, -13F));
        PartDefinition body = bounce.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 200).addBox(-2F, -19F, -12.5F, 4F, 14F, 4.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, -22F, 0.0F));
        body.addOrReplaceChild("body_r1", CubeListBuilder.create().texOffs(40, 194).addBox(-2F, -16.4766F, 1.0563F, 4F, 16.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -5.7667F, -5.3234F, -0.8727F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r2", CubeListBuilder.create().texOffs(16, 200).addBox(-2F, -16.4766F, 6.0563F, 4F, 14.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -5.7667F, -5.3234F, -1.0472F, 0.0F, 0.0F));
        body.addOrReplaceChild("body_r3", CubeListBuilder.create().texOffs(56, 194).addBox(-2F, -13.9766F, -3.4437F, 4F, 16.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -5.7667F, -5.3234F, -0.4363F, 0.0F, 0.0F));
        PartDefinition neck_bend = body.addOrReplaceChild("neck_bend", CubeListBuilder.create()
                .texOffs(0, 180).addBox(-4F, 23.4374F, 3.2772F, 8F, 8.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -38F, -2.5F, -0.9599F, 0.0F, 0.0F));
        PartDefinition torso_bend = body.addOrReplaceChild("torso_bend", CubeListBuilder.create()
                .texOffs(0, 82).addBox(-7.5F, 32.033F, 3.2494F, 15.0F, 8.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -38F, -2.5F, -0.2618F, 0.0F, 0.0F));
        torso_bend.addOrReplaceChild("torso_bend_r1", CubeListBuilder.create().texOffs(142, 95).addBox(-8F, 20.6655F, 8.6475F, 16F, 10.0F, 14.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 3.5F, -5.5F, -0.3927F, 0.0F, 0.0F));
        PartDefinition tail1 = body.addOrReplaceChild("tail1", CubeListBuilder.create(), PartPose.offset(0.0F, 3F, 6F));
        tail1.addOrReplaceChild("tail1_r1", CubeListBuilder.create().texOffs(0, 156).addBox(-5.5F, -3.5F, -2.5F, 11.0F, 8F, 16F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -1.5F, 2.5F, -0.2618F, 0.0F, 0.0F));
        tail1.addOrReplaceChild("tail1_r2", CubeListBuilder.create().texOffs(196, 160).addBox(-2F, -21.4766F, 16.0563F, 4F, 9.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -7.2667F, -11.3234F, -0.9163F, 0.0F, 0.0F));
        PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create(), PartPose.offset(0.0F, 4F, 14.5F));
        tail2.addOrReplaceChild("tail2_r1", CubeListBuilder.create().texOffs(54, 156).addBox(-4F, -4.0F, -1.5F, 8F, 7.0F, 16F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -0.5F, 1.0F, -0.3054F, 0.0F, 0.0F));
        tail2.addOrReplaceChild("tail2_r2", CubeListBuilder.create().texOffs(200, 133).addBox(-2F, -27.9766F, 26.0563F, 4F, 8.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -9.7667F, -25.8234F, -0.8727F, 0.0F, 0.0F));
        PartDefinition tail3 = tail2.addOrReplaceChild("tail3", CubeListBuilder.create(), PartPose.offset(0.0F, 3.5F, 14.5F));
        tail3.addOrReplaceChild("tail3_r1", CubeListBuilder.create().texOffs(184, 173).addBox(-4.25F, -3.0F, 14.0F, 8.0F, 7.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -4.0F, -13.5F, -0.2182F, 0.0F, 0.0F));
        tail3.addOrReplaceChild("tail3_r2", CubeListBuilder.create().texOffs(140, 29).addBox(-2F, -25.9766F, 26.0563F, 4F, 6.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -8.2667F, -28.3234F, -0.829F, 0.0F, 0.0F));
        PartDefinition tail4 = tail3.addOrReplaceChild("tail4", CubeListBuilder.create(), PartPose.offset(0.0F, 2.5F, 11.5F));
        tail4.addOrReplaceChild("tail4_r1", CubeListBuilder.create().texOffs(100, 188).addBox(-3.5F, 0.0F, 25.0F, 7.0F, 6.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -6.5F, -25.0F, -0.1309F, 0.0F, 0.0F));
        tail4.addOrReplaceChild("tail4_r2", CubeListBuilder.create().texOffs(156, 29).addBox(-2F, -23.9766F, 26.0563F, 4F, 4.0F, 4.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -6.7667F, -28.8234F, -0.7854F, 0.0F, 0.0F));
        PartDefinition tail5 = tail4.addOrReplaceChild("tail5", CubeListBuilder.create(), PartPose.offset(0.0F, 1.5F, 11.0F));
        tail5.addOrReplaceChild("tail5_r1", CubeListBuilder.create().texOffs(138, 188).addBox(-3.75F, -1.8F, -1.0F, 7.0F, 5.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, -0.6919F, 0.3571F, -0.0436F, 0.0F, 0.0F));
        PartDefinition wing1 = bounce.addOrReplaceChild("wing1", CubeListBuilder.create(), PartPose.offset(-8.5F, -25.0182F, -6.2343F));
        wing1.addOrReplaceChild("wing1_r1", CubeListBuilder.create().texOffs(0, 132).addBox(-11.0F, -2.2278F, -10.0681F, 16.0F, 4.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.2823F, 0.3786F, -0.1068F));
        wing1.addOrReplaceChild("wing1_r2", CubeListBuilder.create().texOffs(0, 40).addBox(-49.0F, -1.2278F, -4.0681F, 48.0F, 1.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.2823F, 0.3786F, -0.1068F));
        wing1.addOrReplaceChild("wing1_r3", CubeListBuilder.create().texOffs(136, 40).addBox(-14.0F, -0.7125F, -23.5F, 23.0F, 1.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-15.021F, 8.4135F, 33.2457F, -0.2823F, -0.3786F, 0.1068F));
        wing1.addOrReplaceChild("wing1_r4", CubeListBuilder.create().texOffs(0, 110).addBox(-2.0F, -0.7375F, -8.5F, 12.0F, 1.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-48.5433F, 6.4044F, 25.7477F, -0.5258F, 1.029F, -0.4614F));
        wing1.addOrReplaceChild("wing1_r5", CubeListBuilder.create().texOffs(0, 0).addBox(-61.5F, -2.2028F, -15.0681F, 54F, 4.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.2823F, 0.3786F, -0.1068F));
        wing1.addOrReplaceChild("wing1_r6", CubeListBuilder.create().texOffs(138, 173).addBox(-0.6F, -1.9875F, -11.6875F, 12.0F, 4.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-66.9145F, 4.9977F, 19.4352F, -0.2875F, -0.4205F, 0.1201F));
        wing1.addOrReplaceChild("wing1_r7", CubeListBuilder.create().texOffs(70, 82).addBox(-32.5F, -2.2153F, 1.4319F, 15F, 4.0F, 21.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(18.0F, 0.0F, 0.0F, -0.2823F, -0.3786F, 0.1068F));
        PartDefinition wing2 = bounce.addOrReplaceChild("wing2", CubeListBuilder.create(), PartPose.offset(8.5F, -25.0182F, -6.2343F));
        wing2.addOrReplaceChild("wing2_r1", CubeListBuilder.create().texOffs(72, 132).addBox(-5.0F, -2.2278F, -10.0681F, 16.0F, 4.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.2823F, -0.3786F, 0.1068F));
        wing2.addOrReplaceChild("wing2_r2", CubeListBuilder.create().texOffs(0, 61).addBox(1.0F, -1.2278F, -4.0681F, 48.0F, 1.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.2823F, -0.3786F, 0.1068F));
        wing2.addOrReplaceChild("wing2_r3", CubeListBuilder.create().texOffs(136, 57).addBox(-9.0F, -0.7125F, -23.5F, 23.0F, 1.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(15.021F, 8.4135F, 33.2457F, -0.2823F, 0.3786F, -0.1068F));
        wing2.addOrReplaceChild("wing2_r4", CubeListBuilder.create().texOffs(142, 74).addBox(-10.0F, -0.7375F, -8.5F, 12.0F, 1.0F, 20.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(48.5433F, 6.4044F, 25.7477F, -0.5258F, -1.029F, 0.4614F));
        wing2.addOrReplaceChild("wing2_r5", CubeListBuilder.create().texOffs(0, 20).addBox(7.5F, -2.2028F, -15.0681F, 54F, 4.0F, 16.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.2823F, -0.3786F, 0.1068F));
        wing2.addOrReplaceChild("wing2_r6", CubeListBuilder.create().texOffs(54, 179).addBox(-11.4F, -1.9875F, -11.6875F, 12.0F, 4.0F, 11.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(66.9145F, 4.9977F, 19.4352F, -0.2875F, 0.4205F, -0.1201F));
        wing2.addOrReplaceChild("wing2_r7", CubeListBuilder.create().texOffs(70, 107).addBox(17.5F, -2.2153F, 1.4319F, 15F, 4.0F, 21.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(-18.0F, 0.0F, 0.0F, -0.2823F, 0.3786F, -0.1068F));
        PartDefinition leg1 = bounce.addOrReplaceChild("leg1", CubeListBuilder.create()
                .texOffs(72, 194).addBox(-2.5F, 0.0814F, -2.454F, 5.0F, 10.0001F, 5.0F, new CubeDeformation(0.0F))
                .texOffs(200, 119).addBox(-2.0F, 10.0919F, -1.6152F, 4.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
                .texOffs(172, 29).addBox(-2.0F, 19.0919F, -4.6152F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(172, 33).addBox(1.0F, 19.0919F, -4.6152F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(180, 29).addBox(-0.5F, 19.0919F, -4.6152F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-4.5F, -20F, 3.5F));
        PartDefinition leg2 = bounce.addOrReplaceChild("leg2", CubeListBuilder.create()
                .texOffs(196, 145).addBox(-2.5F, 0.0814F, -2.454F, 5.0F, 10.0001F, 5.0F, new CubeDeformation(0.0F))
                .texOffs(202, 95).addBox(-2.0F, 10.0919F, -1.6152F, 4.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
                .texOffs(180, 33).addBox(1.0F, 19.0919F, -4.6152F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(40, 180).addBox(-2.0F, 19.0919F, -4.6152F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F))
                .texOffs(40, 184).addBox(-0.5F, 19.0919F, -4.6152F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(4.5F, -20F, 3.5F));
        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override public ModelPart root() { return root; }

    private static float window(float t, float start, float end, float ease) {
        if (t <= start || t >= end) return 0;
        return Math.min(1, Math.min((t - start) / ease, (end - t) / ease));
    }

    @Override public void setupAnim(AerocolossusEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float partial = age - entity.tickCount;
        int cast = entity.cast();
        float t = entity.castTicks() + partial;   // ticks into the cast
        // every value below is eased on the entity a tick at a time, and the phases only ever advance: no snapping, no shaking
        float depth = entity.pose(AerocolossusEntity.DEPTH, partial), lift = entity.pose(AerocolossusEntity.LIFT, partial);
        float sweep = entity.pose(AerocolossusEntity.SWEEP, partial), fold = entity.pose(AerocolossusEntity.FOLD, partial);
        float tuck = entity.pose(AerocolossusEntity.TUCK, partial), stand = entity.pose(AerocolossusEntity.STAND, partial);
        float walking = entity.pose(AerocolossusEntity.WALKING, partial), bank = entity.pose(AerocolossusEntity.BANK, partial) * Mth.DEG_TO_RAD;
        float fast = entity.speedBlend(partial), p = entity.wingPhase(partial), stride = entity.stride(partial);
        // --- the wingbeat: a quick, powerful downstroke and a slower recovery; the wing twists and sweeps through it ---
        float open = (1 - fold) * (1 - tuck);
        float stroke = Mth.sin(p + 0.4F * Mth.sin(p));            // +1 wings up, -1 wings down
        float travel = Mth.cos(p + 0.4F * Mth.sin(p));            // negative while they come down
        float beat = depth / 0.5F;                                 // 1 at a full cruising beat
        float flap = stroke * depth * open;
        // wing1 spreads toward -x in model space: a positive roll raises it; wing2 mirrors it
        wing1.zRot = flap + lift * open + 0.15F * fold + 0.5F * tuck;
        // a positive yaw sweeps wing1 back: forward on the downstroke, back on the way up, folded back along the body
        wing1.yRot = -sweep * open + 0.1F * travel * beat * open + 1.25F * fold + 1.2F * tuck;
        wing1.xRot = -0.12F * travel * beat * open + 0.2F * fold + 0.12F * tuck;               // the leading edge bites down, then feathers up
        wing2.zRot = -wing1.zRot; wing2.yRot = -wing1.yRot; wing2.xRot = wing1.xRot;
        // folded on the ground the wings rest at its sides, swaying with its gait
        float sway = Mth.sin(stride) * 0.06F * walking * tuck;
        wing1.zRot += sway; wing2.zRot += sway;
        // the body rides each beat a moment after the wings, rising as they come down and pitching slightly with it
        float airborne = 1 - stand;
        float bob = Mth.sin(p + 0.4F * Mth.sin(p) - 0.8F) * depth * 2.6F * open * airborne;
        float rock = Mth.cos(p - 0.8F) * 0.035F * beat * open * airborne;
        bounce.y += bob; bounce.xRot += rock;
        // --- on its feet: legs straight under it, striding; the body dips as the legs spread so the planted foot stays put ---
        float trail = 0.35F + 0.5F * fast + 0.6F * fold;
        float leg = Mth.sin(stride) * 0.55F * walking;
        leg1.xRot = Mth.lerp(stand, trail + Mth.sin(p - 1.6F) * 0.06F * beat, leg);
        leg2.xRot = Mth.lerp(stand, trail + Mth.sin(p - 1.9F) * 0.06F * beat, -leg);
        bounce.y += stand * 20 * (1 - Mth.cos(leg));
        bounce.zRot += Mth.sin(stride) * 0.035F * walking * stand;                   // a heavy waddle
        // --- the head: following its gaze, held steady against the beat, nodding with the stride ---
        head.yRot = Mth.clamp(yaw, -35, 35) * Mth.DEG_TO_RAD;
        head.xRot = Mth.clamp(pitch, -30, 30) * Mth.DEG_TO_RAD - rock + Mth.cos(stride * 2) * 0.05F * walking * stand;
        head.y -= bob * 0.45F;
        head.y += Mth.sin(age * 0.07F) * 0.6F * stand * (1 - walking);               // breathing, standing still
        if (cast == AerocolossusEntity.SCREAM) {
            float gape = Math.min(window(t, 0, AerocolossusEntity.SCREAM_CAST, 6) * 0.35F, 1) + window(t, AerocolossusEntity.SCREAM_AT - 2, AerocolossusEntity.SCREAM_CAST, 5) * 0.55F;
            jaw.xRot = gape;
            head.xRot -= 0.25F * window(t, AerocolossusEntity.SCREAM_AT - 2, AerocolossusEntity.SCREAM_CAST, 5);
            head.yRot += Mth.sin(age * 2.1F) * 0.03F * window(t, AerocolossusEntity.SCREAM_AT, AerocolossusEntity.SCREAM_CAST, 3);
        } else if (cast == AerocolossusEntity.SOUL_TORNADO) {
            head.xRot -= 0.5F * window(t, 0, AerocolossusEntity.SOUL_CAST, 8);
            jaw.xRot = 0.6F * window(t, AerocolossusEntity.SOUL_RAISE - 10, AerocolossusEntity.SOUL_CAST, 6);
        } else if (cast == AerocolossusEntity.DRILL) {
            head.xRot *= 1 - fold; head.yRot *= 1 - fold;
        }
        float bite = entity.bite(partial);   // the snap of its bite: the neck lunges and the jaw drops
        jaw.xRot = Math.max(jaw.xRot, 0.6F * bite);
        head.xRot += 0.3F * bite; head.z -= 5 * bite;
        // --- the tail undulates and trails the beat, swings out into turns, and is lifted clear of the ground ---
        float calm = cast == AerocolossusEntity.DRILL || cast == AerocolossusEntity.STEEL_WINGS ? 0.25F : 1;
        for (int i = 0; i < tail.length; i++) {
            tail[i].yRot = Mth.sin(age * 0.13F - i * 0.7F) * 0.11F * calm - bank * 0.12F + Mth.sin(stride - i * 0.6F) * 0.07F * walking * stand;
            tail[i].xRot = Mth.sin(age * 0.11F - i * 0.5F) * 0.05F * calm + 0.03F * fast
                    + Mth.sin(p - 1.4F - i * 0.55F) * 0.05F * beat * open * airborne + (i == 0 ? 0.12F * stand : 0);
        }
        if (entity.isDeadOrDying()) animate(entity.deathAnimation, BossDeathAnimation.DEATH, age);
    }

    /** Moves the pose to the single eye on its brow, where the ray leaves from. */
    public void translateToEye(PoseStack pose) {
        root.translateAndRotate(pose); bounce.translateAndRotate(pose); head.translateAndRotate(pose);
        pose.translate(0, -6 / 16F, -13.4F / 16F);
    }
}
