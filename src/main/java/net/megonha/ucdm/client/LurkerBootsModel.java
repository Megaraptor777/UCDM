package net.megonha.ucdm.client;

import net.megonha.ucdm.item.LurkerBootsItem;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** The Lurker Boots as worn: green scales, black claws. The boxes are written by Recursos/grim_lurker/gerar_itens.py. */
public final class LurkerBootsModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "lurker_boots"), "main");
    /** As those of {@link FlippersModel}. */
    private static final float[][] BOXES = {
            // <caixas>
            {0, 9, -2.7F, 5F, -2.7F, 5.4F, 1.5F, 5.4F},   // gola
            {0, 0, -2.45F, 6.4F, -2.45F, 4.9F, 4F, 4.9F},   // cano
            {23, 9, -2.6F, 7.4F, -2.6F, 5.2F, 0.5F, 5.2F},   // amarra1
            {0, 16, -2.6F, 8.9F, -2.6F, 5.2F, 0.5F, 5.2F},   // amarra2
            {21, 0, -2.55F, 9.6F, -3.9F, 5.1F, 2.4F, 6.4F},   // pe
            {13, 22, -1.8F, 9.05F, -3.3F, 3.6F, 0.8F, 1.6F},   // peito
            {26, 22, 2.3F, 6.9F, -0.5F, 1.1F, 1F, 1F},   // espinho1
            {32, 22, 3.1F, 6F, -0.25F, 0.6F, 1.3F, 0.5F},   // espinho2
            {7, 22, -0.5F, 9.9F, 2.3F, 1F, 1F, 1.5F},   // esporao
            {36, 22, -0.3F, 9.2F, 3.4F, 0.6F, 1.2F, 0.6F},   // esporao2
            {31, 16, -2.6F, 10.3F, -5F, 1.5F, 1.6F, 1.6F},   // dedo1
            {55, 16, -2.35F, 10.8F, -6.3F, 1F, 1.15F, 1.7F},   // garra1
            {23, 16, -0.75F, 10.1F, -5.4F, 1.5F, 1.8F, 1.9F},   // dedo2
            {47, 16, -0.55F, 10.75F, -6.8F, 1.1F, 1.2F, 1.8F},   // garra2
            {39, 16, 1.1F, 10.3F, -5F, 1.5F, 1.6F, 1.6F},   // dedo3
            {0, 22, 1.35F, 10.8F, -6.3F, 1F, 1.15F, 1.7F},   // garra3
            // </caixas>
    };
    private LurkerBootsModel() { }
    public static LayerDefinition create() { return FlippersModel.boots(BOXES, BOXES.length, 0); }
    public static void registerItem(RegisterClientExtensionsEvent event) { FlippersModel.wear(event, LAYER, LurkerBootsItem.BOOTS.get()); }
}
