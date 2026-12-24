package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.network.RustedGolemPayload;
import net.megonha.ucdm.ritual.RustRitual;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.IronGolemModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.IronGolem;

/** The rust the Rusted Sword puts on an Iron Golem, lower with each blow, and the cracks before it bursts. */
public class RustedGolemLayer extends RenderLayer<IronGolem, IronGolemModel<IronGolem>> {
    private static final RenderType[] STAGES = new RenderType[RustRitual.HITS + 1];
    static {
        for (int i = 0; i < STAGES.length; i++) STAGES[i] = RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/golem_rust_" + (i + 1) + ".png"));
    }
    public RustedGolemLayer(RenderLayerParent<IronGolem, IronGolemModel<IronGolem>> parent) { super(parent); }
    @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, IronGolem golem, float swing, float amount, float partial, float age, float yaw, float pitch) {
        int stage = golem.getPersistentData().getInt(RustRitual.RUST);
        if (stage > 0 && !golem.isInvisible())
            getParentModel().renderToBuffer(pose, buffers.getBuffer(STAGES[Math.min(stage, STAGES.length) - 1]), light, LivingEntityRenderer.getOverlayCoords(golem, 0));
    }
    public static void receive(RustedGolemPayload payload) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(payload.golem()) instanceof IronGolem golem) golem.getPersistentData().putInt(RustRitual.RUST, payload.stage());
    }
}
