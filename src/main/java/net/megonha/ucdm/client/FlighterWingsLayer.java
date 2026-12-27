package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import java.util.WeakHashMap;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.item.FlighterWingsItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Flighter Wings on someone's back: the wings of the Flighter's own model, smaller; folded behind it, and open wide while it glides. */
public class FlighterWingsLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/flighter.json");
    private static final RenderType SKIN = RenderType.armorCutoutNoCull(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/flighter.png"));
    private static final float SIZE = 0.55F;
    /** Of everyone seen with them on: how open they are, 0 to 1, and when that was. */
    private static final Map<LivingEntity, float[]> OPEN = new WeakHashMap<>();

    public FlighterWingsLayer(RenderLayerParent<T, M> parent) { super(parent); }

    /** Players of either build, and armour stands. */
    public static void add(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) if (event.getSkin(skin) instanceof LivingEntityRenderer<?, ?> renderer) put(renderer);
        if (event.getRenderer(EntityType.ARMOR_STAND) instanceof LivingEntityRenderer<?, ?> renderer) put(renderer);
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void put(LivingEntityRenderer renderer) { if (renderer.getModel() instanceof HumanoidModel) renderer.addLayer(new FlighterWingsLayer(renderer)); }

    @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, T wearer, float swing, float amount, float partial, float age, float yaw, float pitch) {
        if (!FlighterWingsItem.worn(wearer) || wearer.isInvisible()) return;
        boolean glides = wearer.isFallFlying();
        float[] state = OPEN.computeIfAbsent(wearer, w -> new float[]{glides ? 1 : 0, age});
        state[0] = Mth.approach(state[0], glides ? 1 : 0, 0.12F * Mth.clamp(age - state[1], 0, 5)); state[1] = age;
        float open = state[0] * state[0] * (3 - 2 * state[0]), step = Math.min(amount, 1) * (1 - open);
        BbModel model = BbModel.get(MODEL);
        BbModel.Pose pose = model.newPose();
        pose.rotate(model.bone("corpo"), -27.5F * Mth.DEG_TO_RAD, 0, 0);   // the body leans in the model; a back is straight
        float shown = open * 0.94F + 0.03F * open * Mth.sin(age * 0.35F) + (1 - open) * (0.03F + 0.02F * Mth.sin(age * 0.07F) + 0.06F * step * (1 + Mth.sin(swing * 0.66F)) + (wearer.isCrouching() ? 0.12F : 0));
        model.apply(pose, "worn", shown * model.length("worn"), 1);
        stack.pushPose();
        getParentModel().body.translateAndRotate(stack);
        stack.translate(0, 3.2F / 16, 3.3F / 16);   // between the shoulder blades
        stack.scale(SIZE, SIZE, SIZE);
        stack.translate(0, 0.932F / 16, -3.134F / 16);   // where its shoulders are
        VertexConsumer skin = ItemRenderer.getArmorFoilBuffer(buffers, SKIN, wearer.getItemBySlot(EquipmentSlot.CHEST).hasFoil());
        model.render(stack, skin, pose, model.bone("asa1_e"), light, OverlayTexture.NO_OVERLAY, -1);
        model.render(stack, skin, pose, model.bone("asa1_d"), light, OverlayTexture.NO_OVERLAY, -1);
        stack.popPose();
    }
}
