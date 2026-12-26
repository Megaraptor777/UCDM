package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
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
import net.minecraft.util.Mth;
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
    public static class Terrachio extends MobRenderer<TerrachioEntity, BbEntityModel<TerrachioEntity>> {
        private static final ResourceLocation TEXTURE = texture("terrachio");
        private static final RenderType GLOW = RenderType.eyes(texture("terrachio_glow"));
        public Terrachio(EntityRendererProvider.Context context) {
            super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/terrachio.json"), Terrachio::animate), 1.5F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
            addLayer(new Scoop(this, context.getBlockRenderDispatcher()));
        }
        static void animate(TerrachioEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
            float partial = age - entity.tickCount, since = entity.sinceAction(partial) / 20F, swim = entity.swimming(partial);
            int action = entity.action();
            float move = Mth.clamp(amount * 2.5F, 0, 1) * (1 - swim), run = Mth.clamp((amount - 0.4F) / 0.3F, 0, 1);
            String name = switch (action) {
                case TerrachioEntity.GRAB -> "grab";
                case TerrachioEntity.THROW -> "throw";
                case TerrachioEntity.PUNCH -> entity.withLeftArm() ? "punch_m" : "punch";
                case TerrachioEntity.LEAP -> "jump";
                case TerrachioEntity.LAND -> "land";
                default -> null;
            };
            float lift = entity.lift(partial);   // it leans back as it shoots up, and raises its fists to strike the ground as it comes down
            pose.rotate(model.bone("torso"), -0.3F * Math.max(0, lift), 0, 0);
            for (String side : new String[]{"arm_l", "arm_r"}) pose.rotate(model.bone(side), 0.35F * Math.max(0, lift) + 0.75F * Math.min(0, lift), 0, 0);
            float hit = HurtReaction.blow(entity, partial, 0), late = HurtReaction.blow(entity, partial, 1.5F), twist = HurtReaction.twist(entity);
            if (hit > 0 || late > 0) {   // the chest is thrown back, the fists come off the ground and the head follows
                pose.rotate(model.bone("torso"), -0.16F * hit, 0.12F * twist * hit, 0); pose.rotate(model.bone("head"), -0.24F * late, 0.24F * twist * late, 0.16F * twist * late);
                pose.rotate(model.bone("arm_l"), -0.22F * hit, 0, -0.24F * hit); pose.rotate(model.bone("arm_r"), -0.22F * hit, 0, 0.24F * hit);
                for (int i = 1; i <= 3; i++) pose.rotate(model.bone("drag_tail_" + i), 0, -0.14F * twist * late, 0);
            }
            if (name != null) {
                // Its body is seen a couple of ticks late, so the landing waits for it to be on the ground.
                model.apply(pose, name, action == TerrachioEntity.LAND ? Math.max(0, since - 0.1F) : since, 1);
                if (action == TerrachioEntity.GRAB) reach(entity, model, pose, since);
                return;
            }
            if (action == TerrachioEntity.HOP) { model.apply(pose, "jump", since + 0.15F, 1); move *= 0.2F; }
            if (action == TerrachioEntity.TOUCHDOWN) { model.apply(pose, "land", Math.max(0, since - 0.1F) * 2, 1); move *= Mth.clamp(since * 2, 0.2F, 1); }
            model.apply(pose, "idle", age / 20F, 1 - Math.max(move * 0.8F, swim));
            model.apply(pose, "walk", swing * 0.36F, move * (1 - run));
            model.apply(pose, "run", swing * 0.085F, move * run);
            if (swim > 0) {   // it paddles, one arm after the other, trailing its tail
                float beat = Mth.sin(age * 0.25F);
                pose.rotate(model.bone("torso"), 0.45F * swim, 0, 0);
                pose.rotate(model.bone("head"), -0.4F * swim, 0, 0);
                pose.rotate(model.bone("arm_l"), (-0.9F + 0.9F * beat) * swim, 0, 0.25F * swim);
                pose.rotate(model.bone("arm_r"), (-0.9F - 0.9F * beat) * swim, 0, -0.25F * swim);
                for (int i = 1; i <= 3; i++) pose.rotate(model.bone("drag_tail_" + i), i == 1 ? 0.1F * swim : 0, (0.1F + 0.07F * i) * Mth.sin(age * 0.25F - i * 0.5F) * swim, 0);
            }
            pose.rotate(model.bone("head"), Mth.clamp(headPitch, -30, 30) * Mth.DEG_TO_RAD * 0.7F, Mth.clamp(headYaw, -45, 45) * Mth.DEG_TO_RAD * 0.8F, 0);
        }
        /** The arms stretch as far as whoever they are after, spreading just enough for the hands not to cross. */
        private static void reach(TerrachioEntity entity, BbModel model, BbModel.Pose pose, float since) {
            float stretch = entity.stretch(), out = Mth.clamp((since - 0.65F) / 0.15F, 0, 1) * (1 - Mth.clamp((since - 1.2F) / 0.45F, 0, 1));
            float spread = Mth.clamp((stretch - 1.4F) / 3.6F, 0, 1) * 0.12F * out;
            for (String side : new String[]{"l", "r"}) {
                pose.stretch(model.bone("fist_claws_" + side), stretch);
                for (int i = 0; i < 12; i++) pose.stretch(model.bone("link_" + side + "_" + i), stretch);
            }
            pose.rotate(model.bone("arm_l"), 0, -spread, 0);
            pose.rotate(model.bone("arm_r"), 0, spread, 0);
        }
        @Override protected void scale(TerrachioEntity entity, PoseStack pose, float partial) { Monster11Renderers.scale(entity, pose, MonsterUpdate11.TERRACHIO_SCALE); }
        @Override public ResourceLocation getTextureLocation(TerrachioEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(TerrachioEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
            double around = entity.action() == TerrachioEntity.GRAB ? 8 : 2.2;
            return frustum.isVisible(entity.getBoundingBox().inflate(around, 1.5, around)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }
    /** The mud it scooped up, in its right hand until it throws it. */
    static class Scoop extends RenderLayer<TerrachioEntity, BbEntityModel<TerrachioEntity>> {
        private final BlockRenderDispatcher blocks;
        Scoop(RenderLayerParent<TerrachioEntity, BbEntityModel<TerrachioEntity>> parent, BlockRenderDispatcher blocks) { super(parent); this.blocks = blocks; }
        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, TerrachioEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
            float since = entity.sinceAction(partial);
            if (entity.action() != TerrachioEntity.THROW || since < TerrachioEntity.THROW_SCOOP || since > TerrachioEntity.THROW_RELEASE || entity.isInvisible()) return;
            BbEntityModel<TerrachioEntity> model = getParentModel();
            float size = MudBall.size(entity.bigBall()) / MonsterUpdate11.TERRACHIO_SCALE;
            pose.pushPose();
            model.model().transformTo(pose, model.pose(), model.model().bone("fist_claws_r"));
            pose.translate(0, 0.75F, -0.45F);   // in the palm
            pose.scale(size, size, size);
            pose.translate(-0.5, -0.5, -0.5);
            blocks.renderSingleBlock(Blocks.MUD.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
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
        static float size(boolean big) { return big ? 0.62F : 0.32F; }
        public MudBall(EntityRendererProvider.Context context) { super(context); blocks = context.getBlockRenderDispatcher(); shadowRadius = 0.15F; }
        @Override public void render(MudBallEntity ball, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float size = size(ball.isBig()), spin = (ball.tickCount + partial) * 18;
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
