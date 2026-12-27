package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.AbacaxitosEntity;
import net.megonha.ucdm.entity.GrimLurkerEntity;
import net.megonha.ucdm.entity.RepolhisoEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Renderers of the Monster Update creatures. Babies are drawn at half size. */
public final class MonsterRenderers {
    private MonsterRenderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }

    public static class Repolhiso extends MobRenderer<RepolhisoEntity, RepolhisoModel> {
        private static final ResourceLocation TEXTURE = texture("repolhiso");
        public Repolhiso(EntityRendererProvider.Context context) { super(context, new RepolhisoModel(context.bakeLayer(RepolhisoModel.LAYER_LOCATION)), 0.35F); }
        @Override protected void scale(RepolhisoEntity entity, PoseStack pose, float partialTick) { if (entity.isBaby()) pose.scale(0.5F, 0.5F, 0.5F); }
        @Override public ResourceLocation getTextureLocation(RepolhisoEntity entity) { return TEXTURE; }
    }

    public static class Abacaxitos extends MobRenderer<AbacaxitosEntity, AbacaxitosModel> {
        private static final ResourceLocation TEXTURE = texture("abacaxitos");
        public Abacaxitos(EntityRendererProvider.Context context) { super(context, new AbacaxitosModel(context.bakeLayer(AbacaxitosModel.LAYER_LOCATION)), 0.6F); }
        @Override protected void scale(AbacaxitosEntity entity, PoseStack pose, float partialTick) { if (entity.isBaby()) pose.scale(0.5F, 0.5F, 0.5F); }
        @Override public ResourceLocation getTextureLocation(AbacaxitosEntity entity) { return TEXTURE; }
    }

    public static class KokoSeko extends MobRenderer<net.megonha.ucdm.entity.KokoSekoEntity, KokoSekoModel> {
        private static final ResourceLocation TEXTURE = texture("koko_seko");
        public KokoSeko(EntityRendererProvider.Context context) { super(context, new KokoSekoModel(context.bakeLayer(KokoSekoModel.LAYER_LOCATION)), 0.4F); }
        @Override protected void scale(net.megonha.ucdm.entity.KokoSekoEntity entity, PoseStack pose, float partialTick) { if (entity.isBaby()) pose.scale(0.5F, 0.5F, 0.5F); }
        @Override public ResourceLocation getTextureLocation(net.megonha.ucdm.entity.KokoSekoEntity entity) { return TEXTURE; }
    }

    /** The Jumpy Lurker: the lurker body at half size, with glowing blue eyes. */
    public static class JumpyLurker extends MobRenderer<net.megonha.ucdm.entity.JumpyLurkerEntity, JumpyLurkerModel> {
        private static final ResourceLocation TEXTURE = texture("jumpy_lurker");
        private static final net.minecraft.client.renderer.RenderType EYES = net.minecraft.client.renderer.RenderType.eyes(texture("jumpy_lurker_glow"));
        public JumpyLurker(EntityRendererProvider.Context context) {
            super(context, new JumpyLurkerModel(context.bakeLayer(JumpyLurkerModel.LAYER_LOCATION)), 0.8F);
            addLayer(new net.minecraft.client.renderer.entity.layers.EyesLayer<>(this) { @Override public net.minecraft.client.renderer.RenderType renderType() { return EYES; } });
        }
        @Override protected void scale(net.megonha.ucdm.entity.JumpyLurkerEntity entity, PoseStack pose, float partialTick) { pose.scale(0.5F, 0.5F, 0.5F); }
        @Override public ResourceLocation getTextureLocation(net.megonha.ucdm.entity.JumpyLurkerEntity entity) { return TEXTURE; }
    }

    /** The Pancake, drawn twice the model's size. */
    public static class Pancake extends MobRenderer<net.megonha.ucdm.entity.PancakeEntity, PancakeModel> {
        private static final ResourceLocation TEXTURE = texture("pancake");
        public Pancake(EntityRendererProvider.Context context) { super(context, new PancakeModel(context.bakeLayer(PancakeModel.LAYER_LOCATION)), 1.3F); }
        @Override protected void scale(net.megonha.ucdm.entity.PancakeEntity entity, PoseStack pose, float partialTick) { pose.scale(2, 2, 2); }
        @Override public ResourceLocation getTextureLocation(net.megonha.ucdm.entity.PancakeEntity entity) { return TEXTURE; }
    }

    public static class GrimLurker extends MobRenderer<GrimLurkerEntity, GrimLurkerModel> {
        private static final ResourceLocation TEXTURE = texture("grim_lurker");
        public GrimLurker(EntityRendererProvider.Context context) { super(context, new GrimLurkerModel(context.bakeLayer(GrimLurkerModel.LAYER_LOCATION)), 1.6F); }
        @Override public ResourceLocation getTextureLocation(GrimLurkerEntity entity) { return TEXTURE; }
    }
}
