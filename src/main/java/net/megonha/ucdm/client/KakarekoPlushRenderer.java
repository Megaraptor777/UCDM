package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.block.KakarekoPlush;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Draws the Kakareko plush block (and its item, in the hand and the inventory) with the plush model from the author's
 * Bad Dreamer II: sitting, head tilted, stubby arms forward, half the size of the model, with a faintly glowing red
 * eye. A squeeze squashes it flat and wide, flaps its arms and lets it spring back with a wobble.
 */
public class KakarekoPlushRenderer implements BlockEntityRenderer<KakarekoPlush.PlushBlockEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "kakareko_plush"), "main");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "textures/block/kakareko_plush.png");
    private static final ResourceLocation EYE = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "textures/block/kakareko_plush_eye.png");

    private final ModelPart root, head, armLeft, armRight, tail;

    public KakarekoPlushRenderer(BlockEntityRendererProvider.Context context) { this(context.bakeLayer(LAYER)); }
    KakarekoPlushRenderer(ModelPart root) {
        this.root = root; head = root.getChild("head"); armLeft = root.getChild("arm_left");
        armRight = root.getChild("arm_right"); tail = root.getChild("tail");
    }

    /** The plush geometry from Bad Dreamer II (tools/gen_plush.py there), 64x64 box UV. */
    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5F, -7F, -1F, 7F, 5F, 8F)
                .texOffs(30, 0).addBox(-3F, -12F, -3.5F, 6F, 7F, 5F)
                .texOffs(52, 0).addBox(0.5F, -5F, -4.5F, 3F, 5F, 3F)
                .texOffs(0, 13).addBox(-3.5F, -5F, -4.5F, 3F, 5F, 3F)
                .texOffs(12, 13).addBox(2.5F, -3F, 1F, 3F, 3F, 5F)
                .texOffs(28, 13).addBox(-5.5F, -3F, 1F, 3F, 3F, 5F), PartPose.offset(0F, 24F, 0F));
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 21).addBox(-4F, -8F, -4F, 8F, 8F, 7F)
                .texOffs(30, 21).addBox(-2.5F, -5F, -8F, 5F, 5F, 4F)
                .texOffs(48, 21).addBox(1F, 0F, -7.6F, 1F, 2F, 1F)
                .texOffs(52, 21).addBox(-2F, 0F, -7.6F, 1F, 2F, 1F)
                .texOffs(56, 21).addBox(1.6F, -10F, -1F, 2F, 3F, 1F)
                .texOffs(0, 36).addBox(-3.6F, -10F, -1F, 2F, 3F, 1F)
                .texOffs(6, 36).addBox(-1F, -9F, -3F, 2F, 2F, 8F)
                .texOffs(26, 36).addBox(-1F, -7F, 3F, 2F, 6F, 2F), PartPose.offset(0F, 12F, -1F));
        root.addOrReplaceChild("arm_left", CubeListBuilder.create()
                .texOffs(34, 36).addBox(0F, 0F, -1F, 2F, 6F, 2F), PartPose.offset(3F, 13F, -1F));
        root.addOrReplaceChild("arm_right", CubeListBuilder.create()
                .texOffs(42, 36).addBox(-2F, 0F, -1F, 2F, 6F, 2F), PartPose.offset(-3F, 13F, -1F));
        root.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(0, 46).addBox(-1.5F, -1.5F, 0F, 3F, 3F, 5F), PartPose.offset(0F, 19F, 6F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void render(KakarekoPlush.PlushBlockEntity plush, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Direction facing = plush.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        draw(pose, buffers, light, overlay, 180 - facing.toYRot(), plush.squash(partialTick));
    }

    void draw(PoseStack pose, MultiBufferSource buffers, int light, int overlay, float yaw, float squash) {
        // Resting pose (the curious head tilt, arms reaching forward, tail curled up), plus the squeeze.
        head.xRot = 0; head.yRot = 0; head.zRot = 0.18F - squash * 0.12F;
        armLeft.xRot = -0.5F - squash * 0.5F; armRight.xRot = -0.5F - squash * 0.5F;
        armLeft.zRot = -0.25F - squash * 0.6F; armRight.zRot = 0.25F + squash * 0.6F;
        tail.xRot = -0.35F - squash * 0.4F; tail.yRot = 0;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(1 + squash * 0.22F, 1 - squash * 0.35F, 1 + squash * 0.22F);   // squashed from the top, bulging out
        pose.scale(0.5F, 0.5F, 0.5F);
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501, 0);
        root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, overlay);
        root.render(pose, buffers.getBuffer(RenderType.eyes(EYE)), 0xF00000, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    /** The item draws the same plush, at rest, through the item's builtin/entity model. */
    public static void registerItem(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    Minecraft minecraft = Minecraft.getInstance();
                    renderer = new BlockEntityWithoutLevelRenderer(minecraft.getBlockEntityRenderDispatcher(), minecraft.getEntityModels()) {
                        private KakarekoPlushRenderer plush;
                        @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
                            if (plush == null) plush = new KakarekoPlushRenderer(Minecraft.getInstance().getEntityModels().bakeLayer(LAYER));
                            plush.draw(pose, buffers, light, overlay, 180, 0);
                        }
                        @Override public void onResourceManagerReload(net.minecraft.server.packs.resources.ResourceManager manager) { plush = null; }
                    };
                }
                return renderer;
            }
        }, KakarekoPlush.ITEM.get());
    }
}
