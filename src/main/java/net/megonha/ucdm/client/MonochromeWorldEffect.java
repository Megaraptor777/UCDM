package net.megonha.ucdm.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.function.Function;
import net.megonha.ucdm.entity.MonochromaticEntity;
import net.megonha.ucdm.network.MonochromeWorldPayload;
import net.megonha.ucdm.ritual.ColorlessStatueBlock;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Monochrome World: the picture loses its colours, all but Monochromatic's own, and gets the seven back one by one as the player
 * hits him. After the level he is drawn a second time into a mask; before the interface, everything outside it turns grey.
 */
public final class MonochromeWorldEffect {
    private MonochromeWorldEffect() { }
    private static final int COLOURS = 7, FLASH = 30;
    private static ShaderInstance shader;
    /** The picture before the hand is drawn, the finished picture, and him alone. */
    private static RenderTarget before, scene, mask;
    private static boolean masked;
    private static Object world;
    private static int boss = -1, restored, ticks, whole = 1, flash;
    private static float grey, greyO, colours, coloursO;

    public static void receive(MonochromeWorldPayload payload) {
        var level = Minecraft.getInstance().level; if (level == null) return;
        if (ticks == 0 && payload.ticks() > 0) { whole = payload.ticks(); colours = coloursO = 0; }
        world = level; boss = payload.entityId(); restored = payload.restored(); ticks = payload.ticks();
        if (payload.flash()) flash = FLASH;
    }
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.level != world) { ticks = flash = 0; grey = greyO = 0; return; }
        if (minecraft.isPaused()) return;
        greyO = grey; coloursO = colours;
        if (ticks > 0) ticks--;
        if (flash > 0) flash--;
        grey = Mth.clamp(grey + (ticks > 0 ? 0.08F : flash > 0 ? -1 : -0.05F), 0, 1);
        colours = Mth.clamp(colours + Mth.clamp(restored - colours, -0.12F, 0.12F), 0, COLOURS);
    }
    public static void registerShaders(RegisterShadersEvent event) {
        try { event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath("ucdm", "monochrome_world"), DefaultVertexFormat.POSITION), loaded -> shader = loaded); }
        catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    private static final class Types extends RenderType {
        private Types() { super("", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 0, false, false, () -> { }, () -> { }); }
        /** His own pixels, where nothing stands before him. */
        static final Function<ResourceLocation, RenderType> MASK = Util.memoize(texture -> create("ucdm_monochrome_mask", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false,
                CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER).setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(NO_TRANSPARENCY).setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).setWriteMaskState(COLOR_WRITE).setLayeringState(POLYGON_OFFSET_LAYERING)
                        .setOutputState(new RenderStateShard.OutputStateShard("ucdm_monochrome_mask", () -> mask.bindWrite(false), () -> Minecraft.getInstance().getMainRenderTarget().bindWrite(false)))
                        .createCompositeState(false)));
    }
    private static MultiBufferSource.BufferSource source;

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        masked = false;
        if (grey <= 0 && greyO <= 0 || shader == null) return;
        var minecraft = Minecraft.getInstance(); RenderTarget main = minecraft.getMainRenderTarget();
        before = sized(before, main, false); scene = sized(scene, main, false); mask = sized(mask, main, true);
        copy(main, before);
        mask.setClearColor(0, 0, 0, 0); mask.clear(Minecraft.ON_OSX); mask.copyDepthFrom(main); main.bindWrite(false);
        masked = true;
        if (!(minecraft.level != null && minecraft.level.getEntity(boss) instanceof MonochromaticEntity mono)) return;
        if (source == null) source = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 18));
        MultiBufferSource own = type -> {
            var texture = NecromancyRender.texture(type);
            return texture.isPresent() && type.format() == DefaultVertexFormat.NEW_ENTITY && type.mode() == VertexFormat.Mode.QUADS && !type.toString().contains("eyes") ? source.getBuffer(Types.MASK.apply(texture.get())) : NecromancyRender.NOTHING;
        };
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false); Vec3 at = mono.getPosition(partial).subtract(event.getCamera().getPosition());
        var view = RenderSystem.getModelViewStack(); view.pushMatrix(); view.set(event.getModelViewMatrix()); RenderSystem.applyModelViewMatrix();
        PoseStack pose = new PoseStack(); pose.translate(at.x, at.y, at.z);
        minecraft.getEntityRenderDispatcher().getRenderer(mono).render(mono, mono.getViewYRot(partial), partial, pose, own, LightTexture.FULL_BRIGHT);
        source.endBatch();
        view.popMatrix(); RenderSystem.applyModelViewMatrix(); main.bindWrite(false);
    }
    private static RenderTarget sized(RenderTarget target, RenderTarget main, boolean depth) {
        if (target == null) return new TextureTarget(main.width, main.height, depth, Minecraft.ON_OSX);
        if (target.width != main.width || target.height != main.height) target.resize(main.width, main.height, Minecraft.ON_OSX);
        return target;
    }
    private static void copy(RenderTarget from, RenderTarget to) {
        GlStateManager._glBindFramebuffer(36008, from.frameBufferId); GlStateManager._glBindFramebuffer(36009, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, 16384, 9728);
        from.bindWrite(false);
    }

    /** The last thing before the interface: the colours leave the picture, hand and all. */
    public static void drain(RenderGuiEvent.Pre event) {
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), amount = Mth.lerp(partial, greyO, grey);
        if (amount > 0 && masked && shader != null) {
            RenderTarget main = Minecraft.getInstance().getMainRenderTarget(); copy(main, scene);
            RenderSystem.disableBlend(); RenderSystem.disableDepthTest(); RenderSystem.depthMask(false);
            RenderSystem.setShader(() -> shader);
            shader.setSampler("SceneSampler", scene); shader.setSampler("BeforeSampler", before); shader.setSampler("MaskSampler", mask);
            shader.safeGetUniform("Amount").set(amount); shader.safeGetUniform("Restored").set(ticks > 0 ? Mth.lerp(partial, coloursO, colours) : restored);
            var quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            quad.addVertex(-1, -1, 0); quad.addVertex(1, -1, 0); quad.addVertex(1, 1, 0); quad.addVertex(-1, 1, 0);
            BufferUploader.drawWithShader(quad.buildOrThrow());
            RenderSystem.depthMask(true); RenderSystem.enableDepthTest(); RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc();
        }
        if (flash > 0) {
            float bright = Mth.clamp((flash - partial) / (FLASH * 0.7F), 0, 1); var graphics = event.getGuiGraphics();
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), (int) (255 * bright) << 24 | 0xFFFFFF);
        }
    }

    /** The seven colours still to give back, and how long there is to do it. */
    public static void hud(GuiGraphics graphics, DeltaTracker delta) {
        if (ticks <= 0 || Minecraft.getInstance().options.hideGui) return;
        int left = graphics.guiWidth() / 2 - COLOURS * 7, top = 58;
        graphics.fill(left - 4, top - 4, left + COLOURS * 14 + 2, top + 18, 0x90101014);
        for (int i = 0; i < COLOURS; i++) {
            int x = left + i * 14, rgb = ColorlessStatueBlock.PAINT[i]; boolean back = i < restored;
            graphics.fill(x + 1, top, x + 11, top + 10, 0xFF26262A); graphics.fill(x, top + 1, x + 12, top + 9, 0xFF26262A);
            graphics.fill(x + 2, top + 1, x + 10, top + 9, back ? 0xFF000000 | rgb : 0xFF4A4A4E);
            graphics.fill(x + 2, top + 1, x + 10, top + 3, back ? 0x80FFFFFF : 0x30FFFFFF);
        }
        float time = Mth.clamp((ticks - delta.getGameTimeDeltaPartialTick(false)) / whole, 0, 1); int width = COLOURS * 14 - 2;
        graphics.fill(left, top + 12, left + width, top + 15, 0xFF26262A);
        graphics.fill(left, top + 12, left + Math.round(width * time), top + 15, time < 0.3F && ticks % 10 < 5 ? 0xFFFF5050 : 0xFFF4F4F4);
    }
}
