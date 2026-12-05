package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.BerinkongEntity;
import net.megonha.ucdm.entity.BoongalongEntity;
import net.megonha.ucdm.entity.FireLurkerEntity;
import net.megonha.ucdm.entity.IceLurkerEntity;
import net.megonha.ucdm.entity.MegaloraptorEntity;
import net.megonha.ucdm.entity.MoggerEntity;
import net.megonha.ucdm.entity.MonsterUpdate7;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;

/**
 * Renderers of Monster Update VII. The Berinkong is drawn at 2.55 times its model's size and the Boongalong at 1.5 times;
 * the rest at their models' size. The Fire Lurker's and Ice Lurker's eyes and the Berinkong's red eyes glow. The
 * Mogger's block of ice is a real block of ice, tumbling.
 */
public final class Monster7Renderers {
    private Monster7Renderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }
    private static <T extends net.minecraft.world.entity.Mob, M extends net.minecraft.client.model.EntityModel<T>> void eyes(MobRenderer<T, M> renderer, String glow) {
        RenderType type = RenderType.eyes(texture(glow));
        renderer.addLayer(new EyesLayer<>(renderer) { @Override public RenderType renderType() { return type; } });
    }

    public static class Berinkong extends MobRenderer<BerinkongEntity, BerinkongModel> {
        private static final ResourceLocation TEXTURE = texture("berinkong");
        public Berinkong(EntityRendererProvider.Context context) { super(context, new BerinkongModel(context.bakeLayer(BerinkongModel.LAYER_LOCATION)), 1.4F); eyes(this, "berinkong_glow"); }
        @Override protected void scale(BerinkongEntity entity, PoseStack pose, float partial) { float s = MonsterUpdate7.BERINKONG_SCALE; pose.scale(s, s, s); }
        @Override public ResourceLocation getTextureLocation(BerinkongEntity entity) { return TEXTURE; }
    }
    public static class Boongalong extends MobRenderer<BoongalongEntity, BoongalongModel> {
        private static final ResourceLocation TEXTURE = texture("boongalong");
        public Boongalong(EntityRendererProvider.Context context) { super(context, new BoongalongModel(context.bakeLayer(BoongalongModel.LAYER_LOCATION)), 0.8F); }
        @Override protected void scale(BoongalongEntity entity, PoseStack pose, float partial) { float s = MonsterUpdate7.BOONGALONG_SIZE; pose.scale(s, s, s); }
        @Override public ResourceLocation getTextureLocation(BoongalongEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(BoongalongEntity entity, Frustum frustum, double x, double y, double z) {
            return frustum.isVisible(entity.getBoundingBox().inflate(2, 1, 2)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }
    public static class FireLurker extends MobRenderer<FireLurkerEntity, FireLurkerModel> {
        private static final ResourceLocation TEXTURE = texture("fire_lurker");
        public FireLurker(EntityRendererProvider.Context context) { super(context, new FireLurkerModel(context.bakeLayer(FireLurkerModel.LAYER_LOCATION)), 1.6F); eyes(this, "fire_lurker_glow"); }
        @Override public ResourceLocation getTextureLocation(FireLurkerEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(FireLurkerEntity entity, Frustum frustum, double x, double y, double z) {
            return frustum.isVisible(entity.getBoundingBox().inflate(2.5, 1, 2.5)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }
    public static class IceLurker extends MobRenderer<IceLurkerEntity, IceLurkerModel> {
        private static final ResourceLocation TEXTURE = texture("ice_lurker");
        public IceLurker(EntityRendererProvider.Context context) { super(context, new IceLurkerModel(context.bakeLayer(IceLurkerModel.LAYER_LOCATION)), 1.6F); eyes(this, "ice_lurker_glow"); }
        @Override public ResourceLocation getTextureLocation(IceLurkerEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(IceLurkerEntity entity, Frustum frustum, double x, double y, double z) {
            return frustum.isVisible(entity.getBoundingBox().inflate(2.5, 1, 2.5)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }
    public static class Megaloraptor extends MobRenderer<MegaloraptorEntity, MegaloraptorModel> {
        private static final ResourceLocation TEXTURE = texture("megaloraptor");
        public Megaloraptor(EntityRendererProvider.Context context) { super(context, new MegaloraptorModel(context.bakeLayer(MegaloraptorModel.LAYER_LOCATION)), 0.7F); }
        @Override public ResourceLocation getTextureLocation(MegaloraptorEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(MegaloraptorEntity entity, Frustum frustum, double x, double y, double z) {
            return frustum.isVisible(entity.getBoundingBox().inflate(2, 0.5, 2)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }
    public static class Mogger extends MobRenderer<MoggerEntity, MoggerModel> {
        private static final ResourceLocation TEXTURE = texture("mogger");
        public Mogger(EntityRendererProvider.Context context) { super(context, new MoggerModel(context.bakeLayer(MoggerModel.LAYER_LOCATION)), 0.4F); }
        @Override public ResourceLocation getTextureLocation(MoggerEntity entity) { return TEXTURE; }
    }

    /** The Mogger's block of ice: a full block of ice, tumbling through the air. */
    public static class IceChunk extends EntityRenderer<MoggerEntity.IceChunk> {
        private final net.minecraft.client.renderer.block.BlockRenderDispatcher blocks;
        public IceChunk(EntityRendererProvider.Context context) { super(context); blocks = context.getBlockRenderDispatcher(); }
        @Override public void render(MoggerEntity.IceChunk chunk, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            float spin = (chunk.tickCount + partial) * 18;
            pose.translate(0, 0.45, 0);
            pose.mulPose(Axis.XP.rotationDegrees(spin)); pose.mulPose(Axis.YP.rotationDegrees(spin * 0.7F));
            pose.scale(0.9F, 0.9F, 0.9F);
            pose.translate(-0.5, -0.5, -0.5);
            blocks.renderSingleBlock(Blocks.ICE.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            super.render(chunk, yaw, partial, pose, buffers, light);
        }
        @SuppressWarnings("deprecation")
        @Override public ResourceLocation getTextureLocation(MoggerEntity.IceChunk chunk) { return TextureAtlas.LOCATION_BLOCKS; }
    }
}
