package net.megonha.ucdm.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import net.megonha.ucdm.fluid.Liquids;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Vector3f;

/** How the liquids look: their textures, which let light through or not, and the murk of being inside one. */
public final class LiquidsClient {
    private LiquidsClient() { }

    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> Liquids.ALL.stream().filter(Liquids.Liquid::translucent).forEach(liquid -> {
            ItemBlockRenderTypes.setRenderLayer(liquid.source().get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(liquid.flowing().get(), RenderType.translucent());
        }));
    }

    public static void register(RegisterClientExtensionsEvent event) {
        for (Liquids.Liquid liquid : Liquids.ALL) event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override public ResourceLocation getStillTexture() { return liquid.still(); }
            @Override public ResourceLocation getFlowingTexture() { return liquid.flow(); }
            @Override public Vector3f modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance, float darkenWorldAmount, Vector3f color) {
                int fog = liquid.fog();
                return new Vector3f((fog >> 16 & 255) / 255F, (fog >> 8 & 255) / 255F, (fog & 255) / 255F);
            }
            @Override public void modifyFogRender(Camera camera, FogRenderer.FogMode mode, float renderDistance, float partialTick, float near, float far, FogShape shape) {
                RenderSystem.setShaderFogStart(0);
                RenderSystem.setShaderFogEnd(camera.getEntity().isSpectator() ? liquid.sight() * 8 : liquid.sight());
            }
        }, liquid.type().get());
    }
}
