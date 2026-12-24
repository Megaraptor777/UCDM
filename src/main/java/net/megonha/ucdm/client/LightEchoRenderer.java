package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.function.Function;
import net.megonha.ucdm.entity.LightEchoEntity;
import net.minecraft.Util;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/** An echo of light: the guardian's own renderer, with every texture of it turned to translucent golden light. */
public class LightEchoRenderer extends EntityRenderer<LightEchoEntity> {
    public LightEchoRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public void render(LightEchoEntity echo, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        LivingEntity figure = echo.figure(); float glow = echo.glow(partial);
        if (figure == null || glow <= 0) return;
        MultiBufferSource gold = type -> {
            var texture = NecromancyRender.texture(type);
            return texture.isPresent() && type.format() == DefaultVertexFormat.NEW_ENTITY && type.mode() == VertexFormat.Mode.QUADS && !type.toString().contains("glint")
                    ? new Fading(buffers.getBuffer(Types.ECHO.apply(texture.get())), glow) : NecromancyRender.NOTHING;
        };
        entityRenderDispatcher.getRenderer(figure).render(figure, echo.getYRot(), partial, pose, gold, LightTexture.FULL_BRIGHT);
    }
    private static ShaderInstance shader;
    public static void registerShaders(RegisterShadersEvent event) {
        try { event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath("ucdm", "rendertype_ucdm_light_echo"), DefaultVertexFormat.NEW_ENTITY), loaded -> shader = loaded); }
        catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }
    private static final class Types extends RenderType {
        private Types() { super("", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 0, false, false, () -> { }, () -> { }); }
        static final Function<ResourceLocation, RenderType> ECHO = Util.memoize(texture -> create("ucdm_light_echo", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, true,
                CompositeState.builder().setShaderState(new RenderStateShard.ShaderStateShard(() -> shader)).setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).createCompositeState(true)));
    }
    /** Half see-through, and more so as it comes and goes. */
    private record Fading(VertexConsumer to, float glow) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { to.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            to.setColor(red, green, blue, (int) (alpha * 0.72F * glow)); return this;
        }
        @Override public VertexConsumer setUv(float u, float v) { to.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { to.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { to.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { to.setNormal(x, y, z); return this; }
    }
    @Override public boolean shouldRender(LightEchoEntity echo, Frustum frustum, double x, double y, double z) { return frustum.isVisible(echo.getBoundingBox().inflate(14)); }
    @Override public ResourceLocation getTextureLocation(LightEchoEntity echo) { return InventoryMenu.BLOCK_ATLAS; }
}
