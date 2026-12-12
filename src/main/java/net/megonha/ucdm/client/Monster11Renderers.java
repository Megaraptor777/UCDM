package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.GigahornEntity;
import net.megonha.ucdm.entity.LushzardEntity;
import net.megonha.ucdm.entity.MonsterUpdate11;
import net.megonha.ucdm.entity.MudBallEntity;
import net.megonha.ucdm.entity.TattletoadEntity;
import net.megonha.ucdm.entity.TerrachioEntity;
import net.megonha.ucdm.entity.TurcrabEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * Renderers of Monster Update XI. The Lushzard's chest flower and the Terrachio's eyes glow; the Tattletoad holds its
 * weapon in its right hand and wears its outfit's clothes; the Turcrab holds what it stole in its right claw; the mud
 * balls are little spinning lumps of mud.
 */
public final class Monster11Renderers {
    private Monster11Renderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static void scale(net.minecraft.world.entity.LivingEntity entity, PoseStack pose, float scale) {
        float s = scale * (entity.isBaby() ? 0.5F : 1); pose.scale(s, s, s);
    }

    public static class Gigahorn extends MobRenderer<GigahornEntity, GigahornModel> {
        private static final ResourceLocation TEXTURE = texture("gigahorn");
        public Gigahorn(EntityRendererProvider.Context context) { super(context, new GigahornModel(context.bakeLayer(GigahornModel.LAYER_LOCATION)), 0.5F); }
        @Override protected void scale(GigahornEntity entity, PoseStack pose, float partial) { Monster11Renderers.scale(entity, pose, MonsterUpdate11.GIGAHORN_SCALE); }
        @Override public ResourceLocation getTextureLocation(GigahornEntity entity) { return TEXTURE; }
    }
    public static class Lushzard extends MobRenderer<LushzardEntity, LushzardModel> {
        private static final ResourceLocation TEXTURE = texture("lushzard");
        private static final RenderType GLOW = RenderType.eyes(texture("lushzard_glow"));
        public Lushzard(EntityRendererProvider.Context context) {
            super(context, new LushzardModel(context.bakeLayer(LushzardModel.LAYER_LOCATION)), 0.4F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
        }
        @Override protected void scale(LushzardEntity entity, PoseStack pose, float partial) { Monster11Renderers.scale(entity, pose, 1); }
        @Override public ResourceLocation getTextureLocation(LushzardEntity entity) { return TEXTURE; }
    }
    public static class Tattletoad extends MobRenderer<TattletoadEntity, TattletoadModel> {
        private static final ResourceLocation TEXTURE = texture("tattletoad");
        public Tattletoad(EntityRendererProvider.Context context) {
            super(context, new TattletoadModel(context.bakeLayer(TattletoadModel.LAYER_LOCATION)), 0.6F);
            addLayer(new Clothes(this, new TattletoadClothesModel(context.bakeLayer(TattletoadClothesModel.LAYER_LOCATION))));
            addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        }
        @Override protected void scale(TattletoadEntity entity, PoseStack pose, float partial) { Monster11Renderers.scale(entity, pose, MonsterUpdate11.TATTLETOAD_SCALE); }
        @Override public ResourceLocation getTextureLocation(TattletoadEntity entity) { return TEXTURE; }
    }
    /** The outfit's clothes, over the main one. */
    static class Clothes extends RenderLayer<TattletoadEntity, TattletoadModel> {
        private static final ResourceLocation TEXTURE = texture("tattletoad_clothes");
        private final TattletoadClothesModel clothes;
        Clothes(RenderLayerParent<TattletoadEntity, TattletoadModel> parent, TattletoadClothesModel clothes) { super(parent); this.clothes = clothes; }
        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, TattletoadEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
            int outfit = entity.outfit();
            if (outfit == TattletoadEntity.PLAIN || entity.isInvisible()) return;
            clothes.dress(getParentModel(), outfit);
            clothes.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, LivingEntityRenderer.getOverlayCoords(entity, 0));
        }
    }
    public static class Terrachio extends MobRenderer<TerrachioEntity, TerrachioModel> {
        private static final ResourceLocation TEXTURE = texture("terrachio");
        private static final RenderType GLOW = RenderType.eyes(texture("terrachio_glow"));
        public Terrachio(EntityRendererProvider.Context context) {
            super(context, new TerrachioModel(context.bakeLayer(TerrachioModel.LAYER_LOCATION)), 1.3F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
        }
        @Override protected void scale(TerrachioEntity entity, PoseStack pose, float partial) { Monster11Renderers.scale(entity, pose, MonsterUpdate11.TERRACHIO_SCALE); }
        @Override public ResourceLocation getTextureLocation(TerrachioEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(TerrachioEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
            return frustum.isVisible(entity.getBoundingBox().inflate(entity.stretch(1) > 0 ? 8 : 1.3, 0.5, entity.stretch(1) > 0 ? 8 : 1.3)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }
    public static class Turcrab extends MobRenderer<TurcrabEntity, TurcrabModel> {
        private static final ResourceLocation TEXTURE = texture("turcrab");
        public Turcrab(EntityRendererProvider.Context context) {
            super(context, new TurcrabModel(context.bakeLayer(TurcrabModel.LAYER_LOCATION)), 0.9F);
            addLayer(new Loot(this, context.getItemInHandRenderer()));
        }
        @Override protected void scale(TurcrabEntity entity, PoseStack pose, float partial) { Monster11Renderers.scale(entity, pose, MonsterUpdate11.TURCRAB_SCALE); }
        @Override public ResourceLocation getTextureLocation(TurcrabEntity entity) { return TEXTURE; }
    }
    /** What the Turcrab stole, held between the pincers of its right claw, pointing forward. */
    static class Loot extends RenderLayer<TurcrabEntity, TurcrabModel> {
        private final ItemInHandRenderer items;
        Loot(RenderLayerParent<TurcrabEntity, TurcrabModel> parent, ItemInHandRenderer items) { super(parent); this.items = items; }
        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, TurcrabEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
            ItemStack stack = entity.stolen();
            if (stack.isEmpty()) return;
            TurcrabModel model = getParentModel();
            pose.pushPose();
            model.bounce.translateAndRotate(pose);
            model.arm1.translateAndRotate(pose);
            pose.translate(-1 / 16F, 3.5F / 16F, -7.5F / 16F);
            pose.mulPose(Axis.XP.rotationDegrees(-90));   // the claw points forward, not down like an arm
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.scale(0.75F, 0.75F, 0.75F);
            items.renderItem(entity, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffers, light);
            pose.popPose();
        }
    }

    /** A lump of mud, spinning as it flies; the big one is twice the size. */
    public static class MudBall extends EntityRenderer<MudBallEntity> {
        private final BlockRenderDispatcher blocks;
        public MudBall(EntityRendererProvider.Context context) { super(context); blocks = context.getBlockRenderDispatcher(); shadowRadius = 0.15F; }
        @Override public void render(MudBallEntity ball, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float size = ball.isBig() ? 0.62F : 0.32F, spin = (ball.tickCount + partial) * 18;
            pose.pushPose();
            pose.translate(0, size / 2, 0);
            pose.mulPose(Axis.YP.rotationDegrees(spin)); pose.mulPose(Axis.XP.rotationDegrees(spin * 0.7F));
            pose.scale(size, size, size);
            pose.translate(-0.5, -0.5, -0.5);
            blocks.renderSingleBlock(Blocks.MUD.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            super.render(ball, yaw, partial, pose, buffers, light);
        }
        @SuppressWarnings("deprecation")
        @Override public ResourceLocation getTextureLocation(MudBallEntity ball) { return TextureAtlas.LOCATION_BLOCKS; }
    }
}
