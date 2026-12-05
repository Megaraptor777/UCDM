package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.AbacaxitosEntity;
import net.megonha.ucdm.entity.ChupacabraEntity;
import net.megonha.ucdm.entity.GrimLurkerEntity;
import net.megonha.ucdm.entity.HarkerEntity;
import net.megonha.ucdm.entity.RepolhisoEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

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

    public static class Chupacabra extends MobRenderer<ChupacabraEntity, ChupacabraModel> {
        private static final ResourceLocation TEXTURE = texture("chupacabra");
        public Chupacabra(EntityRendererProvider.Context context) { super(context, new ChupacabraModel(context.bakeLayer(ChupacabraModel.LAYER_LOCATION)), 0.6F); }
        @Override public ResourceLocation getTextureLocation(ChupacabraEntity entity) { return TEXTURE; }
    }

    public static class Harker extends MobRenderer<HarkerEntity, HarkerModel> {
        private static final ResourceLocation TEXTURE = texture("harker");
        public Harker(EntityRendererProvider.Context context) {
            super(context, new HarkerModel(context.bakeLayer(HarkerModel.LAYER_LOCATION)), 0.8F);
            addLayer(new SwordInJaws(this, context.getItemInHandRenderer()));
        }
        @Override protected void scale(HarkerEntity entity, PoseStack pose, float partialTick) { if (entity.isBaby()) pose.scale(0.5F, 0.5F, 0.5F); }
        @Override public ResourceLocation getTextureLocation(HarkerEntity entity) { return TEXTURE; }
    }

    /**
     * The equipped sword, lying flat across the Harker's jaws and held by its grip, the blade sticking out to one
     * side. The sprite is laid down (90 degrees about X, so its plane is horizontal) and turned -45 degrees within that
     * plane so its diagonal blade runs sideways; the grip, a quarter up the diagonal, sits on the mouth.
     */
    static class SwordInJaws extends RenderLayer<HarkerEntity, HarkerModel> {
        private final ItemInHandRenderer items;
        SwordInJaws(RenderLayerParent<HarkerEntity, HarkerModel> parent, ItemInHandRenderer items) { super(parent); this.items = items; }
        @Override public void render(PoseStack pose, MultiBufferSource buffer, int light, HarkerEntity entity, float swing, float amount, float partialTick, float age, float yaw, float pitch) {
            ItemStack sword = entity.getMainHandItem();
            if (sword.isEmpty()) return;
            HarkerModel model = getParentModel();
            pose.pushPose();
            model.bounce.translateAndRotate(pose);
            model.head.translateAndRotate(pose);
            pose.translate(0, 2 / 16F, -12 / 16F);   // between the jaws, just behind the teeth
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.mulPose(Axis.ZP.rotationDegrees(-45));
            pose.scale(2, 2, 2);
            pose.translate(0.125F, 0, 0);             // grip (a quarter up the sprite's diagonal) on the mouth
            items.renderItem(entity, sword, ItemDisplayContext.GROUND, false, pose, buffer, light);
            pose.popPose();
        }
    }

    /** Bogaras, drawn twice the model's size; its electric spots glow brighter the more charges it holds, and flicker. */
    public static class Bogaras extends MobRenderer<net.megonha.ucdm.entity.BogarasEntity, BogarasModel> {
        private static final ResourceLocation TEXTURE = texture("bogaras"), GLOW = texture("bogaras_glow");
        public Bogaras(EntityRendererProvider.Context context) {
            super(context, new BogarasModel(context.bakeLayer(BogarasModel.LAYER_LOCATION)), 1.4F);
            addLayer(new RenderLayer<>(this) {
                @Override public void render(PoseStack pose, MultiBufferSource buffer, int light, net.megonha.ucdm.entity.BogarasEntity entity, float swing, float amount,
                                             float partialTick, float age, float yaw, float pitch) {
                    float charge = entity.charges() / (float) net.megonha.ucdm.entity.BogarasEntity.MAX_CHARGES;
                    float flicker = 0.85F + 0.15F * net.minecraft.util.Mth.sin(age * 0.9F) + (entity.shockAnimation.isStarted() ? 0.6F : 0);
                    int level = (int) (255 * net.minecraft.util.Mth.clamp((0.25F + 0.75F * charge) * flicker, 0, 1));
                    getParentModel().renderToBuffer(pose, buffer.getBuffer(net.minecraft.client.renderer.RenderType.eyes(GLOW)), 0xF00000,
                            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0xFF000000 | level << 16 | level << 8 | level);
                }
            });
        }
        @Override protected void scale(net.megonha.ucdm.entity.BogarasEntity entity, PoseStack pose, float partialTick) { pose.scale(2, 2, 2); }
        @Override public ResourceLocation getTextureLocation(net.megonha.ucdm.entity.BogarasEntity entity) { return TEXTURE; }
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

    public static class Sukito extends MobRenderer<net.megonha.ucdm.entity.SukitoEntity, SukitoModel> {
        private static final ResourceLocation TEXTURE = texture("sukito");
        public Sukito(EntityRendererProvider.Context context) { super(context, new SukitoModel(context.bakeLayer(SukitoModel.LAYER_LOCATION)), 0.5F); }
        @Override public ResourceLocation getTextureLocation(net.megonha.ucdm.entity.SukitoEntity entity) { return TEXTURE; }
    }

    public static class GrimLurker extends MobRenderer<GrimLurkerEntity, GrimLurkerModel> {
        private static final ResourceLocation TEXTURE = texture("grim_lurker");
        public GrimLurker(EntityRendererProvider.Context context) { super(context, new GrimLurkerModel(context.bakeLayer(GrimLurkerModel.LAYER_LOCATION)), 1.6F); }
        @Override public ResourceLocation getTextureLocation(GrimLurkerEntity entity) { return TEXTURE; }
    }
}
