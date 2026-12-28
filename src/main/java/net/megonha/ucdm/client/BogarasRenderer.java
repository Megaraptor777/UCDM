package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BogarasEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The Bogaras, with the animations of its own model (Recursos/bogaras). Its eyes always glow; each charge it holds lights a third of
 * its spots, and before a discharge they light up from the tail to the head. In water an electric ring shows how far that one reaches.
 */
public class BogarasRenderer extends MobRenderer<BogarasEntity, BbEntityModel<BogarasEntity>> {
    /** Of a model unit, in sixteenths of a block (see modelo.py). */
    private static final float SCALE = 1.12F;
    private static final String[] NECK = {"pescoco1", "pescoco2", "pescoco3", "nuca", "cabeca"};
    private static final int SIDES = 60, SPOKES = 9;
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/bogaras.png");
    private static final RenderType EYES = RenderType.eyes(id("textures/entity/bogaras_olho.png"));
    private static final RenderType[] SPOTS = {RenderType.eyes(id("textures/entity/bogaras_carga1.png")), RenderType.eyes(id("textures/entity/bogaras_carga2.png")), RenderType.eyes(id("textures/entity/bogaras_carga3.png"))};

    public BogarasRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/bogaras.json"), BogarasRenderer::animate), 1.4F);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, BogarasEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (beast.isInvisible()) return;
                boolean dead = beast.isDeadOrDying();
                if (!dead) glow(pose, buffers, EYES, 1);
                for (int i = 0; i < 3; i++) glow(pose, buffers, SPOTS[i], dead ? 0 : beast.lit(i, partial) * (0.92F + 0.08F * Mth.sin(age * 0.5F - i)));
            }
            private void glow(PoseStack pose, MultiBufferSource buffers, RenderType type, float bright) {
                int level = (int) (255 * Mth.clamp(bright, 0, 1));
                if (level > 3) getParentModel().renderToBuffer(pose, buffers.getBuffer(type), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | level << 16 | level << 8 | level);
            }
        });
    }

    static void animate(BogarasEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        float climb = smooth(beast.climb(partial)), swim = smooth(beast.swim(partial)) * (1 - climb), land = 1 - climb - swim, pace = smooth(beast.pace(partial)), gait = beast.gait(partial), stride = beast.stride(partial);
        model.apply(pose, "idle", age / 20, land * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), land * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), land * pace * gait);
        model.apply(pose, "float", age / 20, swim * (1 - pace));
        model.apply(pose, "swim", stride * model.length("swim"), swim * pace);
        model.apply(pose, "climb", age / 20 * 1.6F, climb);
        // these only move the neck, the tail and the fins, on top of whatever the legs are doing; swimming, its neck is already stretched out
        float low = Math.max(swim * (0.4F + 0.2F * pace), land * pace * 0.3F);
        float bite = BogarasEntity.biteClip(age - beast.actionStarted), biting = beast.shown() == null ? 0 : smooth(Mth.clamp(Math.min(bite / 3, (16 - bite) / 4), 0, 1));
        if (beast.shown() != null) model.apply(pose, beast.shown(), bite / 20, model.limb("queixo", 1, 1 - low));
        float shock = beast.shocking(partial) < 0 ? -1 : BogarasEntity.shockClip(beast.shocking(partial)) / 20;
        if (shock >= 0) model.apply(pose, "shock", shock, model.limb("queixo", 1 - biting, 1));   // only one of them has the jaw at a time
        model.apply(pose, "roar", (age - beast.roarStarted) / 20, model.limb("queixo", (1 - biting) * (shock >= 0 && shock < 1.1F ? 0.3F : 1), (1 - low) * (1 - biting)));
        if (beast.hurtTime > 0) model.apply(pose, "flinch", (10 - beast.hurtTime + partial) / 20, 1);
        pose.rotate(model.bone("corpo"), -beast.pitch(partial) * swim * Mth.DEG_TO_RAD, 0, 0);
        float yaw = Mth.clamp(headYaw, -70, 70) * Mth.DEG_TO_RAD, pitch = Mth.clamp(headPitch, -40, 40) * Mth.DEG_TO_RAD * (1 - 0.6F * swim);
        for (String bone : NECK) pose.rotate(model.bone(bone), pitch / NECK.length, yaw / NECK.length, 0);
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override public void render(BogarasEntity beast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(beast, yaw, partial, pose, buffers, light);
        float t = beast.shocking(partial);
        if (t < 0 || t > BogarasEntity.WARNING + 8 || !beast.isInWater() || beast.isDeadOrDying()) return;
        boolean out = t >= BogarasEntity.WARNING;   // faint while it warns, bright when it discharges
        float grown = smooth(Mth.clamp(t / (BogarasEntity.WARNING * 0.6F), 0, 1)), strength = out ? 1 - (t - BogarasEntity.WARNING) / 8 : 0.4F * grown;
        double radius = (beast.getBbWidth() / 2 + BogarasEntity.WATER_REACH) * grown, y = Mth.clamp(beast.getFluidHeight(FluidTags.WATER) - 0.12, 0.2, 1.9);
        VertexConsumer lines = buffers.getBuffer(RenderType.lightning()); PoseStack.Pose at = pose.last(); int seed = (int) t * 7919 + beast.getId();
        for (int ring = 0; ring < (out ? 3 : 2); ring++)
            for (int i = 0; i < SIDES; i++) bolt(lines, at, onRing(radius, y, i, seed + ring * 101), onRing(radius, y, (i + 1) % SIDES, seed + ring * 101), 0.05F, strength);
        if (!out) return;
        for (int k = 0; k < SPOKES; k++) {
            double a = Mth.TWO_PI * (k + noise(seed, k)) / SPOKES; Vec3 last = null;
            for (int i = 0; i <= 8; i++) {
                double r = Mth.lerp(i / 8.0, beast.getBbWidth() * 0.45, radius), b = a + (noise(seed + k, i) - 0.5) * 0.3; Vec3 next = new Vec3(Math.cos(b) * r, y + (noise(seed - k, i) - 0.5) * 0.4, Math.sin(b) * r);
                if (last != null) bolt(lines, at, last, next, 0.05F, strength * 0.8F);
                last = next;
            }
        }
    }
    private static Vec3 onRing(double radius, double y, int i, int seed) {
        double a = Mth.TWO_PI * i / SIDES, r = radius - noise(seed, i) * 0.22; return new Vec3(Math.cos(a) * r, y + (noise(seed + 31, i) - 0.5) * 0.3, Math.sin(a) * r);
    }
    private static float noise(int seed, int i) { int h = (seed * 73856093) ^ (i * 19349663); h = (h ^ h >>> 13) * 1274126177; return ((h ^ h >>> 16) & 0xFFFF) / 65535F; }
    /** A crossed pair of glowing ribbons from one point to another, seen from every side: blue around a white core. */
    private static void bolt(VertexConsumer lines, PoseStack.Pose at, Vec3 a, Vec3 b, float width, float strength) {
        Vec3 way = b.subtract(a).normalize(), across = new Vec3(-way.z, 0, way.x).normalize(), up = way.cross(across);
        for (Vec3 side : new Vec3[]{across, up}) { ribbon(lines, at, a, b, side.scale(width * 2.4), 70, 170, 255, strength * 0.4F); ribbon(lines, at, a, b, side.scale(width * 0.8), 215, 245, 255, strength); }
    }
    private static void ribbon(VertexConsumer lines, PoseStack.Pose at, Vec3 a, Vec3 b, Vec3 side, int red, int green, int blue, float strength) {
        int alpha = (int) (255 * Mth.clamp(strength, 0, 1)); Vec3[] corners = {a.add(side), a.subtract(side), b.subtract(side), b.add(side)};
        for (int turn = 0; turn < 2; turn++) for (int i = 0; i < 4; i++) { Vec3 v = corners[turn == 0 ? i : 3 - i]; lines.addVertex(at, (float) v.x, (float) v.y, (float) v.z).setColor(red, green, blue, alpha); }
    }

    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(BogarasEntity beast) { return 0; }
    @Override protected void scale(BogarasEntity beast, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    /** The head, the tail and the ring reach far past the hitbox. */
    @Override public boolean shouldRender(BogarasEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBox().inflate(4.2, 1, 4.2)) || super.shouldRender(beast, frustum, x, y, z); }
    @Override public ResourceLocation getTextureLocation(BogarasEntity beast) { return TEXTURE; }
}
