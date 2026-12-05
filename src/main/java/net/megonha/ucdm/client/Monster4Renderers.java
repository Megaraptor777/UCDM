package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.AppleniteEntity;
import net.megonha.ucdm.entity.BeterabixEntity;
import net.megonha.ucdm.entity.GigaLurkerEntity;
import net.megonha.ucdm.entity.KillerKazuoEntity;
import net.megonha.ucdm.entity.SpeedonEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Renderers of the Monster Update IV creatures. The Applenite and the Beterabix are drawn at their models' own size
 * (their young at half), the Killer Kazuo at 3.6 times its size and the Giga Lurker at 2.75 times. The Kazuo's and the
 * Giga Lurker's eyes and the Speedon's orange lines glow in the dark.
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

    public static class KillerKazuo extends MobRenderer<KillerKazuoEntity, KillerKazuoModel> {
        private static final ResourceLocation TEXTURE = texture("killer_kazuo");
        private static final RenderType EYES = RenderType.eyes(texture("killer_kazuo_glow"));
        public KillerKazuo(EntityRendererProvider.Context context) {
            super(context, new KillerKazuoModel(context.bakeLayer(KillerKazuoModel.LAYER_LOCATION)), 2.5F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return EYES; } });
        }
        @Override protected void scale(KillerKazuoEntity entity, PoseStack pose, float partialTick) { pose.scale(3.6F, 3.6F, 3.6F); }
        @Override public ResourceLocation getTextureLocation(KillerKazuoEntity entity) { return TEXTURE; }
    }

    public static class GigaLurker extends MobRenderer<GigaLurkerEntity, GigaLurkerModel> {
        private static final ResourceLocation TEXTURE = texture("giga_lurker");
        private static final RenderType EYES = RenderType.eyes(texture("giga_lurker_glow"));
        public GigaLurker(EntityRendererProvider.Context context) {
            super(context, new GigaLurkerModel(context.bakeLayer(GigaLurkerModel.LAYER_LOCATION)), 4.5F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return EYES; } });
        }
        @Override protected void scale(GigaLurkerEntity entity, PoseStack pose, float partialTick) { pose.scale(2.75F, 2.75F, 2.75F); }
        @Override public ResourceLocation getTextureLocation(GigaLurkerEntity entity) { return TEXTURE; }
        /** The head reaches far past the hitbox: draw it whenever any of it could be on screen. */
        @Override public boolean shouldRender(GigaLurkerEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
            return frustum.isVisible(entity.getBoundingBox().inflate(9)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }

    public static class Speedon extends MobRenderer<SpeedonEntity, SpeedonModel> {
        private static final ResourceLocation TEXTURE = texture("speedon");
        private static final RenderType GLOW = RenderType.eyes(texture("speedon_glow"));
        public Speedon(EntityRendererProvider.Context context) {
            super(context, new SpeedonModel(context.bakeLayer(SpeedonModel.LAYER_LOCATION)), 0.7F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
        }
        @Override public ResourceLocation getTextureLocation(SpeedonEntity entity) { return TEXTURE; }
    }
}
