package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import com.mojang.authlib.GameProfile;
import net.megonha.ucdm.entity.BloodHuskEntity;
import net.megonha.ucdm.entity.ScathraxEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

/**
 * What Scathrax's blood does beyond him: his husks, drawn with the model of whoever died as a dark red silhouette; the pool that
 * hides whatever of him has not come out of it yet; and the Black Rain, which falls around the camera only where the sky is open.
 */
public final class ScathraxBlood {
    private ScathraxBlood() { }

    // --- Coming out of a pool: whatever would be past it is drawn in at its surface ---
    /** Everything drawn through it stays between those two heights, given from the origin of the pose it is drawn in. */
    record Between(MultiBufferSource buffers, float low, float high) implements MultiBufferSource {
        @Override public VertexConsumer getBuffer(RenderType type) { return new Clamped(buffers.getBuffer(type), low, high); }
    }
    private record Clamped(VertexConsumer to, float low, float high) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { to.addVertex(x, Mth.clamp(y, low, high), z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { to.setColor(r, g, b, a); return this; }
        @Override public VertexConsumer setUv(float u, float v) { to.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { to.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { to.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { to.setNormal(x, y, z); return this; }
    }

    // --- Husks ---
    /** Turns whatever is drawn through it into one dark red shape: the textures only say where there is something. */
    private static final class Silhouette implements MultiBufferSource {
        private static final Pattern TEXTURE = Pattern.compile("Optional\\[([a-z0-9_.-]+:[a-z0-9_./-]+)]");
        private static final Map<RenderType, RenderType> FLAT = new HashMap<>();
        private static final VertexConsumer NOTHING = new VertexConsumer() {
            @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
            @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
            @Override public VertexConsumer setUv(float u, float v) { return this; }
            @Override public VertexConsumer setUv1(int u, int v) { return this; }
            @Override public VertexConsumer setUv2(int u, int v) { return this; }
            @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        };
        private final MultiBufferSource buffers; private final float lit;
        Silhouette(MultiBufferSource buffers, float lit) { this.buffers = buffers; this.lit = lit; }
        @Override public VertexConsumer getBuffer(RenderType type) {
            RenderType flat = FLAT.computeIfAbsent(type, Silhouette::flat);
            return flat == type ? NOTHING : new Shape(buffers.getBuffer(flat), lit);
        }
        /** The same texture without its colours, or {@code type} itself when it has none a body would wear (glints, texts, glows). */
        private static RenderType flat(RenderType type) {
            String name = type.toString(); Matcher texture = TEXTURE.matcher(name);
            if (type.mode() != com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS || type.format() != com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY || name.contains("eyes") || !texture.find()) return type;
            return SlashRenderType.silhouette(ResourceLocation.parse(texture.group(1)));
        }
    }
    private static final class Shape implements VertexConsumer {
        private final VertexConsumer to; private final float lit; private float x, y, z, u, v; private boolean solid;
        Shape(VertexConsumer to, float lit) { this.to = to; this.lit = lit; }
        @Override public VertexConsumer addVertex(float x, float y, float z) { this.x = x; this.y = y; this.z = z; return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { solid = a > 20; return this; }
        @Override public VertexConsumer setUv(float u, float v) { this.u = u; this.v = v; return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        /** The last thing said of each vertex: just enough of the light on that side for the shape to be read. */
        @Override public VertexConsumer setNormal(float nx, float ny, float nz) {
            float shade = lit * (0.78F + 0.2F * ny + 0.12F * Math.abs(nx));
            to.addVertex(x, y, z).setUv(u, v).setColor((int) (118 * shade), (int) (7 * shade), (int) (15 * shade), solid ? 255 : 0); return this;
        }
    }
    public static class Husk extends EntityRenderer<BloodHuskEntity> {
        private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/scathrax.png");
        public Husk(EntityRendererProvider.Context context) { super(context); shadowRadius = 0.4F; }
        @Override public void render(BloodHuskEntity husk, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            LivingEntity body = likeness(husk);
            if (body == null) return;
            follow(husk, body);
            float t = husk.tickCount + partial, out = Mth.clamp(t / BloodHuskEntity.RISE, 0, 1), rest = husk.isDeadOrDying() ? 0 : 1; out = 1 - (1 - out) * (1 - out);
            pose.pushPose();
            float height = husk.getBbHeight();
            pose.translate(0, -(1 - out) * (height + 0.3F) + (1 - rest) * -0.2F, 0);   // it stands up out of its own pool
            draw(body, Mth.rotLerp(partial, husk.yRotO, husk.getYRot()), partial, pose, new Between(new Silhouette(buffers, 0.45F + 0.55F * ScathraxRenderers.brightness(light)), -0.02F + (float) pose.last().pose().m31() + (1 - out) * (height + 0.3F), 1000), light);
            pose.popPose();
        }
        @SuppressWarnings("unchecked") private <E extends LivingEntity> void draw(E body, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            ((EntityRenderer<E>) entityRenderDispatcher.getRenderer(body)).render(body, yaw, partial, pose, buffers, light);
        }
        @Nullable private static LivingEntity likeness(BloodHuskEntity husk) {
            if (husk.likeness != null) return husk.likeness;
            CompoundTag shape = husk.shape();
            if (!shape.contains("Type") || !(husk.level() instanceof ClientLevel level)) return null;
            if (shape.hasUUID("Player")) husk.likeness = new RemotePlayer(level, new GameProfile(shape.getUUID("Player"), shape.getString("PlayerName")));
            else if (husk.victimType().map(type -> type.create(level)).orElse(null) instanceof LivingEntity living) husk.likeness = living;
            else if (EntityType.ZOMBIE.create(level) instanceof LivingEntity stranger) husk.likeness = stranger;
            if (husk.likeness instanceof Mob mob) { mob.setNoAi(true); if (shape.getBoolean("Baby")) mob.setBaby(true); }
            return husk.likeness;
        }
        /** The one who died moves as its husk does. */
        private static void follow(BloodHuskEntity husk, LivingEntity body) {
            body.setPos(husk.getX(), husk.getY(), husk.getZ()); body.xo = body.xOld = husk.xo; body.yo = body.yOld = husk.yo; body.zo = body.zOld = husk.zo;
            body.setYRot(husk.getYRot()); body.yRotO = husk.yRotO; body.setXRot(husk.getXRot()); body.xRotO = husk.xRotO;
            body.yBodyRot = husk.yBodyRot; body.yBodyRotO = husk.yBodyRotO; body.yHeadRot = husk.yHeadRot; body.yHeadRotO = husk.yHeadRotO;
            body.attackAnim = husk.attackAnim; body.oAttackAnim = husk.oAttackAnim; body.swinging = husk.swinging; body.swingTime = husk.swingTime; body.hurtTime = 0; body.setOnGround(husk.onGround());
            if (body.tickCount != husk.tickCount) { body.tickCount = husk.tickCount; body.walkAnimation.update(Math.min(1, (float) Math.hypot(husk.getX() - husk.xo, husk.getZ() - husk.zo) * 4), 0.4F); }
        }
        @Override public ResourceLocation getTextureLocation(BloodHuskEntity entity) { return TEXTURE; }
    }

    // --- The Black Rain ---
    private static final int NEAR = 10;
    private static final List<Vec3> CLOUDS = new ArrayList<>();
    private static float wet, wetO;
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance(); CLOUDS.clear(); wetO = wet;
        if (minecraft.level == null || minecraft.gameRenderer.getMainCamera() == null) { wet = 0; return; }
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition(); boolean under = false;
        for (var entity : minecraft.level.entitiesForRendering()) if (entity instanceof ScathraxEntity scathrax && scathrax.raining() && scathrax.isAlive()) { CLOUDS.add(scathrax.position()); under |= Math.hypot(eye.x - scathrax.getX(), eye.z - scathrax.getZ()) < 36; }
        wet = Mth.approach(wet, under ? 1 : 0, 0.05F);
        if (minecraft.isPaused() || CLOUDS.isEmpty()) return;
        var random = minecraft.level.random; BlockPos at = BlockPos.containing(eye);
        for (int i = 0; i < 36; i++) {   // drops burst where they land
            int x = at.getX() + random.nextInt(25) - 12, z = at.getZ() + random.nextInt(25) - 12;
            if (!rains(x + 0.5, z + 0.5)) continue;
            int y = minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (Math.abs(y - eye.y) > 12) continue;
            double px = x + random.nextDouble(), pz = z + random.nextDouble();
            minecraft.level.addParticle(i % 3 == 0 ? ParticleTypes.DAMAGE_INDICATOR : DROP, px, y + 0.06, pz, 0, i % 3 == 0 ? 0 : 0.06, 0);
            if (i == 0 && random.nextInt(3) == 0) minecraft.level.playLocalSound(px, y, pz, SoundEvents.WEATHER_RAIN, SoundSource.WEATHER, 0.35F, 0.55F, false);
        }
    }
    private static final net.minecraft.core.particles.DustParticleOptions DROP = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.35F, 0.01F, 0.04F), 0.8F);
    private static boolean rains(double x, double z) {
        for (Vec3 cloud : CLOUDS) if (Math.hypot(x - cloud.x, z - cloud.z) <= 34) return true;
        return false;
    }
    /** Short dark streaks in each open column around the camera, falling at their own pace. */
    public static void render(RenderLevelStageEvent event) {
        var minecraft = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || CLOUDS.isEmpty() || minecraft.level == null || !minecraft.level.dimensionType().hasSkyLight()) return;
        Vec3 eye = event.getCamera().getPosition(); Matrix4f matrix = new Matrix4f(event.getPoseStack().last().pose());
        float time = minecraft.level.getGameTime() % 100000 + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        VertexConsumer vertices = minecraft.renderBuffers().bufferSource().getBuffer(SlashRenderType.BLADE); int cx = Mth.floor(eye.x), cz = Mth.floor(eye.z);
        for (int x = cx - NEAR; x <= cx + NEAR; x++) for (int z = cz - NEAR; z <= cz + NEAR; z++) {
            if (!rains(x + 0.5, z + 0.5)) continue;
            int ground = minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (ground > eye.y + NEAR) continue;
            long seed = Mth.getSeed(x, 0, z); double low = Math.max(ground, eye.y - NEAR), high = eye.y + NEAR;
            float lit = ScathraxRenderers.brightness(LevelRenderer.getLightColor(minecraft.level, new BlockPos(x, Math.max(ground, Mth.floor(eye.y)), z)));
            for (int k = 0; k < 3; k++) {
                long s = seed >> k * 12; double px = x + (s & 15) / 16.0 - eye.x, pz = z + (s >> 4 & 15) / 16.0 - eye.z, away = Math.hypot(px, pz);
                if (away > NEAR || away < 0.6) continue;
                double speed = 0.85 + (s >> 8 & 3) * 0.12, length = 0.7 + (s >> 9 & 3) * 0.2, span = 2.0 * NEAR, top = high - (time * speed + (s >> 5 & 63) * 0.7) % span, bottom = Math.max(low, top - length);
                if (top <= low) continue;
                double wx = -pz / away * 0.022, wz = px / away * 0.022; int alpha = (int) (215 * (1 - away / NEAR * 0.75)), r = (int) (96 * lit + 14), b = (int) (14 * lit);
                ScathraxRenderers.vertex(vertices, matrix, new Vec3(px - wx, top - eye.y, pz - wz), r, 3, b, 0); ScathraxRenderers.vertex(vertices, matrix, new Vec3(px + wx, top - eye.y, pz + wz), r, 3, b, 0);
                ScathraxRenderers.vertex(vertices, matrix, new Vec3(px + wx, bottom - eye.y, pz + wz), r, 3, b, alpha); ScathraxRenderers.vertex(vertices, matrix, new Vec3(px - wx, bottom - eye.y, pz - wz), r, 3, b, alpha);
            }
        }
        minecraft.renderBuffers().bufferSource().endBatch(SlashRenderType.BLADE);
    }
    /** The air itself darkens to blood under it. */
    public static void fog(ViewportEvent.ComputeFogColor event) {
        float much = Mth.lerp((float) event.getPartialTick(), wetO, wet) * 0.55F;
        if (much <= 0) return;
        event.setRed(Mth.lerp(much, event.getRed(), 0.16F)); event.setGreen(Mth.lerp(much, event.getGreen(), 0.02F)); event.setBlue(Mth.lerp(much, event.getBlue(), 0.03F));
    }
}
