package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.AppleniteEntity;
import net.megonha.ucdm.entity.BeterabixEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renderers of the Monster Update IV creatures. The Applenite and the Beterabix are drawn at their models' own size
 * (their young at half). The Killer Kazuo is drawn by {@link ApeRenderer}, the Giga Lurker by {@link GigaLurkerRenderer} and
 * the Speedon by {@link SpeedonRenderer}.
 */
public final class Monster4Renderers {
    private Monster4Renderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }

    public static class Applenite extends MobRenderer<AppleniteEntity, AppleniteModel> {
        private static final ResourceLocation TEXTURE = texture("applenite");
        public Applenite(EntityRendererProvider.Context context) { super(context, new AppleniteModel(context.bakeLayer(AppleniteModel.LAYER_LOCATION)), 0.5F); }
        @Override protected void scale(AppleniteEntity entity, PoseStack pose, float partialTick) { float s = entity.isBaby() ? 0.5F : 1; pose.scale(s, s, s); }
        @Override public ResourceLocation getTextureLocation(AppleniteEntity entity) { return TEXTURE; }
    }

    public static class Beterabix extends MobRenderer<BeterabixEntity, BeterabixModel> {
        private static final ResourceLocation TEXTURE = texture("beterabix");
        public Beterabix(EntityRendererProvider.Context context) { super(context, new BeterabixModel(context.bakeLayer(BeterabixModel.LAYER_LOCATION)), 0.5F); }
        @Override protected void scale(BeterabixEntity entity, PoseStack pose, float partialTick) { float s = entity.isBaby() ? 0.5F : 1; pose.scale(s, s, s); }
        @Override public ResourceLocation getTextureLocation(BeterabixEntity entity) { return TEXTURE; }
    }
}
