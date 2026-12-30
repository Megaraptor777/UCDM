package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.trap.CageTrapBlock;
import net.megonha.ucdm.trap.CageTrapBlockEntity;
import net.megonha.ucdm.trap.CageTrapItem;
import net.megonha.ucdm.trap.CageTraps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/** The doors of a cage, that drop like a portcullis, its bait, and the creature in it: made small, looking about, and jolting the cage now and then. */
public class CageTrapRenderer implements BlockEntityRenderer<CageTrapBlockEntity> {
    private static final Map<CageTraps.Tier, ModelResourceLocation> DOORS = new EnumMap<>(CageTraps.Tier.class);
    static { for (var tier : CageTraps.Tier.values()) DOORS.put(tier, ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "block/" + tier.block() + "_doors"))); }
    /** How far up the doors go, and how long the cage shakes. */
    private static final float UP = 11 / 16F, SHAKES = 10;
    private static final Map<CustomData, Entity> CARRIED = new WeakHashMap<>();

    public CageTrapRenderer(BlockEntityRendererProvider.Context context) { }
    public static void models(ModelEvent.RegisterAdditional event) { DOORS.values().forEach(event::register); }

    @Override public void render(CageTrapBlockEntity cage, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = cage.getBlockState(); Level level = cage.getLevel(); if (level == null || state.getValue(CageTrapBlock.STAGE) == CageTrapBlock.Stage.BENT) return;
        float time = level.getGameTime() % 24000 + partial, since = level.getGameTime() - cage.shookAt + partial, shake = since >= 0 && since < SHAKES ? Mth.sin(since * 2.6F) * (1 - since / SHAKES) : 0;
        pose.pushPose(); pose.translate(0.5, 0, 0.5); pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(HorizontalDirectionalBlock.FACING).toYRot()));
        pose.pushPose(); pose.translate(-0.5 + shake * 0.02, (1 - cage.door(partial)) * UP, -0.5); model(state, DOORS.get(cage.tier()), pose, buffers, light, overlay); pose.popPose();
        if (cage.occupied()) {
            if (cage.shownOf != cage.caged()) { cage.shownOf = cage.caged(); cage.shown = creature(cage.caged(), level); }
            creature(cage.shown, time + cage.getBlockPos().hashCode() % 100, shake, partial, pose, buffers, light);
        } else if (!cage.bait().isEmpty()) {
            pose.translate(0, 0.36 + Mth.sin(time * 0.1F) * 0.03, 0); pose.mulPose(Axis.YP.rotationDegrees(time * 2)); pose.scale(0.5F, 0.5F, 0.5F);
            Minecraft.getInstance().getItemRenderer().renderStatic(cage.bait(), ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
        }
        pose.popPose();
    }
    private static void model(BlockState state, ModelResourceLocation where, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        model(state, Minecraft.getInstance().getModelManager().getModel(where), pose, buffers, light, overlay);
    }
    private static void model(BlockState state, BakedModel model, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), state, model, 1, 1, 1, light, overlay, ModelData.EMPTY, RenderType.cutout());
    }
    private static Entity creature(CustomData data, Level level) {
        try { return still(EntityType.loadEntityRecursive(data.copyTag(), level, entity -> entity)); } catch (RuntimeException broken) { return null; }   // one of a mod that is gone, or that cannot be made here
    }
    /**
     * It never ticks, so what it was doing and what it did a tick before must be the same: otherwise it would swing from one to the other, over
     * and over, at every tick (its body and its head from north to wherever it looked when it was caught, most of all).
     */
    private static Entity still(Entity entity) {
        if (entity == null) return null;
        entity.setYRot(0); entity.setXRot(0); entity.setDeltaMovement(0, 0, 0); entity.setOldPosAndRot(); entity.walkDistO = entity.walkDist; entity.setTicksFrozen(0);
        if (entity instanceof LivingEntity living) {
            living.yBodyRot = living.yBodyRotO = 0; living.yHeadRot = living.yHeadRotO = 0; living.attackAnim = living.oAttackAnim = 0; living.hurtTime = living.deathTime = 0;
        }
        return entity;
    }
    /** Small enough for the cage, but for a neck or a tail between the bars. */
    private static void creature(Entity entity, float time, float shake, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (entity == null) return;
        float size = Math.min(0.72F / entity.getBbHeight(), 0.5F / entity.getBbWidth()), look = Mth.sin(time * 0.045F) * 28 + Mth.sin(time * 0.013F) * 20;
        entity.tickCount = (int) time; entity.setYRot(0); entity.yRotO = 0; entity.setXRot(0); entity.xRotO = 0; entity.setOnGround(true);
        pose.pushPose(); pose.translate(shake * 0.03, 0.16 + Math.abs(shake) * 0.05, 0); pose.mulPose(Axis.YP.rotationDegrees(look + shake * 14)); pose.scale(size, size, size);
        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher(); dispatcher.setRenderShadow(false);
        try { dispatcher.render(entity, 0, 0, 0, 0, time - (int) time, pose, buffers, light); } finally { dispatcher.setRenderShadow(Minecraft.getInstance().options.entityShadows().get()); }
        pose.popPose();
    }
    @Override public AABB getRenderBoundingBox(CageTrapBlockEntity cage) { return new AABB(cage.getBlockPos()).inflate(0.6).expandTowards(0, 1, 0); }

    /** In the hand and in the inventory: the same cage, shut, with whoever is in it. */
    public static void registerItem(RegisterClientExtensionsEvent event) {
        var extension = new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new BlockEntityWithoutLevelRenderer(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()) {
                    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) { item(stack, pose, buffers, light, overlay); }
                };
                return renderer;
            }
        };
        event.registerItem(extension, CageTraps.CAGE_ITEMS.values().stream().map(item -> (net.minecraft.world.item.Item) item.get()).toArray(net.minecraft.world.item.Item[]::new));
    }
    private static void item(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!(stack.getItem() instanceof CageTrapItem item)) return;
        BlockState state = item.getBlock().defaultBlockState().setValue(CageTrapBlock.STAGE, CageTrapBlock.Stage.SHUT).setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH);
        model(state, Minecraft.getInstance().getBlockRenderer().getBlockModel(state), pose, buffers, light, overlay); model(state, DOORS.get(item.tier()), pose, buffers, light, overlay);
        CustomData data = stack.get(CageTraps.CAGED.get()); Level level = Minecraft.getInstance().level; if (data == null || level == null) return;
        Entity entity = CARRIED.get(data); if (entity == null || entity.level() != level) { entity = creature(data, level); if (entity == null) return; CARRIED.put(data, entity); }
        pose.pushPose(); pose.translate(0.5, 0, 0.5); creature(entity, level.getGameTime() % 24000 + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true), 0, 0, pose, buffers, light); pose.popPose();
    }
}
