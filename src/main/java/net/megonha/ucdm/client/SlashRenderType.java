package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;

final class SlashRenderType extends RenderType {
    static final RenderType BLADE = create("ucdm_slash_blade", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS, 4096, false, false, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setWriteMaskState(COLOR_WRITE)
                    .setOutputState(PARTICLES_TARGET)
                    .createCompositeState(false));

    /** A body without its colours: only where its texture has something, in the colour of its vertices. */
    static RenderType silhouette(net.minecraft.resources.ResourceLocation texture) {
        return create("ucdm_silhouette", DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1536, false, false, CompositeState.builder()
                .setShaderState(new ShaderStateShard(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader))
                .setTextureState(new TextureStateShard(texture, false, false))
                .setCullState(NO_CULL)
                .createCompositeState(false));
    }

    /** Gold laid over a body, exactly on it. */
    static RenderType gilded(net.minecraft.resources.ResourceLocation texture) {
        return create("ucdm_gilded", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, true, CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER).setTextureState(new TextureStateShard(texture, false, false)).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).setLayeringState(VIEW_OFFSET_Z_LAYERING).createCompositeState(true));
    }

    private SlashRenderType() {
        super("ucdm_slash", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 4096, false, false, () -> { }, () -> { });
    }
}
