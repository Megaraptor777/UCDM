package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.MmEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renderers of the Monster Update III creatures. The Bananossauro is drawn at 2.8 times its model's size (+40% since
 * 0.18.0) and the MM at twice its own.
 */
public final class Monster3Renderers {
    private Monster3Renderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }

    public static class Mm extends MobRenderer<MmEntity, MmModel> {
        private static final ResourceLocation TEXTURE = texture("mm"), ASLEEP = texture("mm_asleep");
        public Mm(EntityRendererProvider.Context context) { super(context, new MmModel(context.bakeLayer(MmModel.LAYER_LOCATION)), 1.4F); }
        @Override protected void scale(MmEntity entity, PoseStack pose, float partialTick) { pose.scale(2, 2, 2); }
        @Override public ResourceLocation getTextureLocation(MmEntity entity) { return entity.sleepBlend > 0.4F ? ASLEEP : TEXTURE; }   // its eyes shut as it sits down
    }
}
