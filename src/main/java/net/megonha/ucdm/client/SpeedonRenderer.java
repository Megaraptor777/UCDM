package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.SpeedonEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** The Speedon, with the animations of its own model (Recursos/speedon): its lines light up from the tail to the head, arcs crackle over it, and its bolt leaps to whom it bites. */
public class SpeedonRenderer extends MobRenderer<SpeedonEntity, BbEntityModel<SpeedonEntity>> {
    /** Of a model unit, in sixteenths of a block (ESCALA in modelo.py). */
    private static final float SCALE = 0.6963F;
    private static final String[] ARCS = {"arco_cauda", "arco_dorso", "arco_braco", "arco_pe"};
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static RenderType light(String stretch) { return RenderType.eyes(id("textures/entity/speedon_luz_" + stretch + ".png")); }
    private static final ResourceLocation TEXTURE = id("textures/entity/speedon.png");
    /** From the tail to the head, and the arcs. */
    private static final RenderType[] LIGHTS = {light("cauda"), light("anca"), light("peito"), light("cabeca")};
    private static final RenderType ARC_LIGHT = light("arcos");

    public SpeedonRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/speedon.json"), SpeedonRenderer::animate), 0.7F);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, SpeedonEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (beast.isInvisible()) return;
                boolean picture = !beast.isAddedToLevel();
                for (int i = 0; i < LIGHTS.length; i++) glow(pose, buffers, LIGHTS[i], picture ? 0.6F : beast.lit(i, partial) * (0.94F + 0.06F * Mth.sin(age * 0.7F - i)));
                if (!beast.isDeadOrDying()) glow(pose, buffers, ARC_LIGHT, 0.9F);
            }
            private void glow(PoseStack pose, MultiBufferSource buffers, RenderType type, float bright) {
                int level = (int) (255 * Mth.clamp(bright, 0, 1));
                if (level > 3) getParentModel().renderToBuffer(pose, buffers.getBuffer(type), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | level << 16 | level << 8 | level);
            }
        });
    }

    static void animate(SpeedonEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount; boolean dies = beast.isDeadOrDying(), picture = !beast.isAddedToLevel();   // in books and screens, bristled, as in its picture
        arcs(beast, model, pose, age, dies, picture);
        if (dies) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        float pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = beast.stride(partial);
        model.apply(pose, "idle", age / 20, 1 - pace);
        model.apply(pose, "walk", stride % 1, pace * (1 - gait));
        model.apply(pose, "run", stride % 1, pace * gait);
        if (!picture) model.apply(pose, "calm", age / 40 % 1, 1 - beast.plumes(partial));
        float bite = beast.biteFor(partial) / 20, biting = bite >= 0 && bite < model.length("bite") ? 1 : 0;
        if (biting > 0) model.apply(pose, "bite", bite, 1);
        if (beast.hurtTime > 0) model.apply(pose, "flinch", (10 - beast.hurtTime + partial) / 20, 1);
        // it leans into the curve, its head level, its tail thrown to the outside
        float lean = beast.lean(partial) * Mth.DEG_TO_RAD; pose.rotate(model.bone("bacia"), 0, 0, lean); pose.rotate(model.bone("cabeca"), 0, 0, -lean * 0.7F);
        for (int i = 1; i <= 4; i++) pose.rotate(model.bone("cauda" + i), 0, lean * 0.22F, 0);
        float yaw = Mth.clamp(headYaw, -75, 75) * Mth.DEG_TO_RAD, pitch = Mth.clamp(headPitch, -40, 40) * Mth.DEG_TO_RAD;
        pose.rotate(model.bone("pescoco1"), pitch * 0.25F, yaw * 0.35F, 0); pose.rotate(model.bone("pescoco2"), pitch * 0.25F, yaw * 0.35F, 0); pose.rotate(model.bone("cabeca"), pitch * 0.5F, yaw * 0.3F, 0);
    }
    /** Each arc is there for a couple of ticks at a time, in one of its two shapes: more often when it hunts, all at once as it is about to bite. */
    private static void arcs(SpeedonEntity beast, BbModel model, BbModel.Pose pose, float age, boolean dies, boolean picture) {
        float bite = beast.biteFor(age - beast.tickCount), often = dies ? 0 : bite >= 0 && bite < 14 ? 0.95F : Mth.lerp(beast.hunt(age - beast.tickCount), 0.22F, 0.7F); int beat = (int) (age / 2) * 31 + beast.getId();
        for (int i = 0; i < ARCS.length; i++) for (int side = 0; side < (i < 2 ? 1 : 2); side++) {
            String end = i < 2 ? "" : side == 0 ? "_d" : "_e"; int k = i * 2 + side; boolean there = picture || noise(beat, k) < often, second = !picture && noise(beat + 7, k) < 0.5F;
            pose.hide(model.bone(ARCS[i] + "_a" + end), !there || second); pose.hide(model.bone(ARCS[i] + "_b" + end), !there || !second);
        }
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override public void render(SpeedonEntity beast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(beast, yaw, partial, pose, buffers, light);
        Entity victim = beast.struck(); float t = beast.struckFor(partial);
        if (victim == null || t < 0 || t > 7) return;
        Vec3 here = beast.getPosition(partial); float body = Mth.rotLerp(partial, beast.yBodyRotO, beast.yBodyRot), head = Mth.rotLerp(partial, beast.yHeadRotO, beast.yHeadRot);
        Vec3 from = beast.mouth(body, head).subtract(beast.position()), to = victim.getPosition(partial).add(0, victim.getBbHeight() * 0.6, 0).subtract(here), back = new Vec3(0, 1.5, 0);
        VertexConsumer lines = buffers.getBuffer(RenderType.lightning()); int seed = (int) t * 7919 + beast.getId(); float strength = 1 - t / 8;
        for (int k = 0; k < 3; k++) {   // from its back along its head, and into them
            Vec3 start = k == 0 ? from : back.add(from.subtract(back).scale(0.3 * k)), last = start; double wide = 0.12 + 0.07 * start.distanceTo(to);
            for (int i = 1; i <= 7; i++) {
                Vec3 next = start.lerp(to, i / 7.0); if (i < 7) next = next.add((noise(seed + k * 13, i) - 0.5) * 2 * wide, (noise(seed + k * 13 + 5, i) - 0.5) * 2 * wide, (noise(seed + k * 13 + 9, i) - 0.5) * 2 * wide);
                bolt(lines, pose.last(), last, next, k == 0 ? 0.045F : 0.025F, strength * (k == 0 ? 1 : 0.7F)); last = next;
            }
        }
    }
    private static float noise(int seed, int i) { int h = (seed * 73856093) ^ (i * 19349663); h = (h ^ h >>> 13) * 1274126177; return ((h ^ h >>> 16) & 0xFFFF) / 65535F; }
    /** A thin glowing beam from one point to another, the same from every side: a white core in a blue sheath. */
    private static void bolt(VertexConsumer lines, PoseStack.Pose at, Vec3 a, Vec3 b, float width, float strength) {
        Vec3 way = b.subtract(a).normalize(), across = new Vec3(-way.z, 0, way.x).normalize(); if (across.lengthSqr() < 0.5) across = new Vec3(1, 0, 0);
        Vec3 up = way.cross(across), more = way.scale(width);   // a little longer than it is, so that the joints have no gaps
        beam(lines, at, a.subtract(more), b.add(more), across.scale(width * 0.45), up.scale(width * 0.45), 240, 255, 255, strength); beam(lines, at, a.subtract(more), b.add(more), across.scale(width), up.scale(width), 40, 190, 255, strength * 0.55F);
    }
    private static void beam(VertexConsumer lines, PoseStack.Pose at, Vec3 a, Vec3 b, Vec3 side, Vec3 up, int red, int green, int blue, float strength) {
        int alpha = (int) (255 * Mth.clamp(strength, 0, 1)); Vec3[] ring = {side.add(up), up.subtract(side), side.add(up).scale(-1), side.subtract(up)};
        for (int i = 0; i < 4; i++) for (Vec3 v : new Vec3[]{a.add(ring[i]), a.add(ring[i + 1 & 3]), b.add(ring[i + 1 & 3]), b.add(ring[i])}) lines.addVertex(at, (float) v.x, (float) v.y, (float) v.z).setColor(red, green, blue, alpha);
    }

    /** It dies with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(SpeedonEntity beast) { return 0; }
    @Override protected void scale(SpeedonEntity beast, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    /** Its head, its tail and its bolt reach far past the hitbox. */
    @Override public boolean shouldRender(SpeedonEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBox().inflate(3, 1, 3)) || super.shouldRender(beast, frustum, x, y, z); }
    @Override public ResourceLocation getTextureLocation(SpeedonEntity beast) { return TEXTURE; }
}
