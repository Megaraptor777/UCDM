package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.megonha.ucdm.entity.BossUpdate;
import net.minecraft.Util;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * How Rocket Tyrant's necromancy looks: whatever carries its mark (the risen and the doppelgangers) is drawn again,
 * every part of it (body, armour, held items) with its own texture, through a shader that turns it black and white and
 * half see-through. Enchantment glints are left out.
 */
public final class NecromancyRender {
    private NecromancyRender() { }
    private static ShaderInstance shader;
    private static boolean drawing;
    private static final Map<RenderType, Optional<ResourceLocation>> TEXTURES = new HashMap<>();
    /** The creatures the server said carry the mark, by id, for the level they were seen in. */
    private static final java.util.Set<Integer> MARKED = new java.util.HashSet<>();
    private static Object markedLevel;
    /** When, in that level's time, each of those climbing out of the ground will be out. */
    private static final Map<Integer, Long> RISING = new HashMap<>();
    public static void receive(net.megonha.ucdm.network.NecromancyMarkPayload payload) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level != markedLevel) { MARKED.clear(); RISING.clear(); markedLevel = level; }
        MARKED.add(payload.entityId());
        if (payload.rising() > 0 && level != null) RISING.put(payload.entityId(), level.getGameTime() + payload.rising()); else RISING.remove(payload.entityId());
    }
    static boolean marked(LivingEntity entity) {
        if (entity.level() != markedLevel) { MARKED.clear(); RISING.clear(); markedLevel = entity.level(); }
        return MARKED.contains(entity.getId()) || entity.hasEffect(BossUpdate.NECROMANCY);
    }

    /** How much of it is still under the ground, 1 to 0. */
    private static float buried(LivingEntity entity, float partial) {
        Long out = RISING.get(entity.getId());
        if (out == null) return 0;
        float left = (out - entity.level().getGameTime() - partial) / net.megonha.ucdm.entity.RocketNecromancy.RISE;
        if (left <= 0) { RISING.remove(entity.getId()); return 0; }
        left = Math.min(1, left);
        return left * left * (3 - 2 * left);
    }

    public static void registerShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath("ucdm", "rendertype_ucdm_necromancy"),
                    DefaultVertexFormat.NEW_ENTITY), loaded -> shader = loaded);
        } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    /** The translucent black-and-white entity render type, one per texture. */
    static final class Types extends RenderType {
        private Types() { super("", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 0, false, false, () -> { }, () -> { }); }
        static final Function<ResourceLocation, RenderType> NECROMANCY = Util.memoize(texture -> create("ucdm_necromancy", DefaultVertexFormat.NEW_ENTITY,
                VertexFormat.Mode.QUADS, 1536, true, true, CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(() -> shader))
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY)
                        .createCompositeState(true)));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void render(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity entity = event.getEntity();
        if (drawing || shader == null || !marked(entity) || !(event.getRenderer() instanceof LivingEntityRenderer renderer)) return;
        event.setCanceled(true);
        MultiBufferSource source = event.getMultiBufferSource();
        MultiBufferSource necromancy = type -> {
            Optional<ResourceLocation> texture = texture(type);
            return texture.isPresent() && !type.toString().contains("glint") ? source.getBuffer(Types.NECROMANCY.apply(texture.get())) : NOTHING;
        };
        drawing = true;
        event.getPoseStack().pushPose();
        event.getPoseStack().translate(0, -buried(entity, event.getPartialTick()) * (entity.getBbHeight() + 0.1F), 0);
        try { renderer.render(entity, entity.getYRot(), event.getPartialTick(), event.getPoseStack(), necromancy, event.getPackedLight()); }
        finally { drawing = false; event.getPoseStack().popPose(); }
    }

    /** The texture a render type draws with (read from its state), if it has one. */
    static Optional<ResourceLocation> texture(RenderType type) {
        return TEXTURES.computeIfAbsent(type, key -> {
            try {
                Field state = field(key.getClass(), "state");
                if (state == null) return Optional.empty();
                Object composite = state.get(key);
                Field shard = field(composite.getClass(), "textureState");
                if (shard == null) return Optional.empty();
                Object texture = shard.get(composite);
                Method cutout = method(texture.getClass(), "cutoutTexture");
                return cutout == null ? Optional.empty() : (Optional<ResourceLocation>) cutout.invoke(texture);
            } catch (ReflectiveOperationException | RuntimeException e) { return Optional.empty(); }
        });
    }
    private static Field field(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass())
            try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f; } catch (NoSuchFieldException ignored) { }
        return null;
    }
    private static Method method(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass())
            try { Method m = c.getDeclaredMethod(name); m.setAccessible(true); return m; } catch (NoSuchMethodException ignored) { }
        return null;
    }
    /** Swallows what is not drawn (glints, untextured layers). */
    static final VertexConsumer NOTHING = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int red, int green, int blue, int alpha) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    };
}
