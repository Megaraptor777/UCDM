package net.megonha.ucdm.client;

import net.megonha.ucdm.item.FlippersItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** The Bogaras Flippers as worn: a light-blue diver's flipper on each foot. The boxes are written by Recursos/bogaras/gerar_itens.py. */
public final class FlippersModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "bogaras_flippers"), "main");
    /** Of the left foot: texture u and v, corner x, y, z (x outwards, from the hip down) and size. */
    private static final float[][] BOXES = {
            // <caixas>
            {0, 21, -2.5F, 5.5F, -2.5F, 5F, 1.5F, 5F},   // punho
            {0, 12, -2.4F, 6.9F, -2.4F, 5F, 3.5F, 5F},   // cano
            {21, 12, -2.5F, 9.5F, -3.5F, 5F, 2.5F, 6F},   // pe
            {21, 21, -2.7F, 8.4F, -2.7F, 5.5F, 1F, 5.5F},   // fivela
            {0, 28, -2.3F, 10.5F, -6F, 5F, 1.4F, 3F},   // raiz
            {44, 21, -2.6F, 10.8F, -9F, 5.5F, 1.1F, 3.5F},   // meio
            {17, 28, -2.9F, 11F, -12F, 6.5F, 0.8F, 3.5F},   // ponta
            {47, 28, -2.9F, 11.05F, -13F, 1.5F, 0.7F, 1.5F},   // dedo1
            {38, 28, -0.65F, 11.05F, -13.5F, 2F, 0.7F, 2F},   // dedo2
            {54, 28, 2.1F, 11.05F, -13F, 1.5F, 0.7F, 1.5F},   // dedo3
            {23, 0, -2.4F, 10.4F, -12.6F, 0.5F, 1.2F, 8F},   // nervo1
            {0, 0, -0.15F, 10.1F, -13.1F, 1F, 1.5F, 10F},   // nervo2
            {41, 0, 2.6F, 10.4F, -12.6F, 0.5F, 1.2F, 8F},   // nervo3
            // </caixas>
    };
    /** From this box on it is the blade, turned a little outwards so that the two never touch. */
    private static final int BLADE = 4;
    private static final float SPLAY = 0.2F;
    private FlippersModel() { }

    public static LayerDefinition create() { return boots(BOXES, BLADE, SPLAY); }
    /** A pair of boots out of the boxes of the left one; from box {@code blade} on they are turned {@code splay} outwards, as a part of their own. */
    static LayerDefinition boots(float[][] boxes, int blade, float splay) {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        for (int side : new int[]{1, -1}) {   // left, right
            CubeListBuilder boot = CubeListBuilder.create().mirror(side < 0), tip = CubeListBuilder.create().mirror(side < 0);
            for (int i = 0; i < boxes.length; i++) {
                float[] b = boxes[i];
                (i < blade ? boot : tip).texOffs((int) b[0], (int) b[1]).addBox(side > 0 ? b[2] : -b[2] - b[5], b[3], b[4], b[5], b[6], b[7]);
            }
            mesh.getRoot().addOrReplaceChild(side > 0 ? "left_leg" : "right_leg", boot, PartPose.offset(1.9F * side, 12, 0))
                    .addOrReplaceChild("blade", tip, PartPose.rotation(0, -splay * side, 0));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static void registerItem(RegisterClientExtensionsEvent event) { wear(event, LAYER, FlippersItem.FLIPPERS.get()); }
    /** Whoever wears those boots is drawn with that model. */
    static void wear(RegisterClientExtensionsEvent event, ModelLayerLocation layer, net.minecraft.world.item.Item boots) {
        event.registerItem(new IClientItemExtensions() {
            private HumanoidModel<LivingEntity> model;
            @Override public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                if (slot != EquipmentSlot.FEET) return original;
                if (model == null) model = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(layer));
                return model;
            }
        }, boots);
    }
}
