package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.IceCubeEntity;
import net.megonha.ucdm.entity.SukitoEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Sukito, with the animations of its own model (Recursos/sukito). Its cup is see-through: first its body is drawn, then its juice,
 * cut at a surface that stays level however the cup leans, and then the glass, with the face printed on it. The ice cube it throws is
 * drawn where the model has it, and when it dies its juice makes a puddle.
 */
public class SukitoRenderer extends MobRenderer<SukitoEntity, BbEntityModel<SukitoEntity>> {
    /** Blocks for each pixel of its model, against the 1/16 of the game's: two and a half blocks up to the end of the straw. */
    public static final float SCALE = 16 * 2.5F / 75.3F;
    /** The ice cube, in pixels of its model. */
    private static final float ICE = 9;
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/sukito.png");
    private static final String[] LIDS = {"palpebra_e", "palpebra_d"};

    public SukitoRenderer(EntityRendererProvider.Context context) {
        super(context, new Body(), 0.45F);
        addLayer(new Cup(this));
        addLayer(new Puddle(this));
    }
    /** Without the juice and the glass, which come later. Falling, it does not stay red. */
    private static class Body extends BbEntityModel<SukitoEntity> {
        private boolean dead;
        Body() { super(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/sukito.json"), SukitoRenderer::animate); }
        @Override public void setupAnim(SukitoEntity sukito, float swing, float amount, float age, float headYaw, float headPitch) { dead = sukito.isDeadOrDying(); super.setupAnim(sukito, swing, amount, age, headYaw, headPitch); }
        @Override public void renderToBuffer(PoseStack stack, VertexConsumer vertices, int light, int overlay, int color) {
            BbModel.Pose pose = pose();
            pose.hide(model().bone("vidro"), true); pose.hide(model().bone("suco"), true);
            super.renderToBuffer(stack, vertices, light, dead ? OverlayTexture.NO_OVERLAY : overlay, color);
            pose.hide(model().bone("vidro"), false); pose.hide(model().bone("suco"), false);
        }
    }

    static void animate(SukitoEntity sukito, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - sukito.tickCount, closed = sukito.blink(partial);
        if (sukito.isDeadOrDying()) {
            float t = sukito.deathTime + partial;
            model.apply(pose, "death", t / 20, 1);
            closed = Mth.clamp((t - 1) / 2, 0, 1);
            if (t >= SukitoEntity.BODY_GONE) pose.scale(model.bone("quadril"), 0, 0, 0);
        } else {
            // throwing, punching or hurt, its arms are only that
            float since = age - sukito.actionStarted, blow = 0, ouch = 0, flinch = (10 - sukito.hurtTime + partial) / 20 * 0.9F;
            String clip = sukito.shown();
            if (clip != null) blow = envelope(since / 20, model.length(clip));
            if (sukito.hurtTime > 0) ouch = envelope(flinch, model.length("flinch"));
            float walk = smooth(sukito.walking(partial));
            float[] base = arms(model, (1 - blow) * (1 - ouch), 1), idle = base.clone();
            for (int i = 0; i < base.length; i++) { idle[i] *= 1 - walk; base[i] *= walk; }
            model.apply(pose, "idle", age / 20, idle);
            model.apply(pose, "walk", Mth.positiveModulo(sukito.stride(partial), 1), base);
            if (blow > 0) model.apply(pose, clip, since / 20, arms(model, blow * (1 - ouch), 1));
            if (ouch > 0) model.apply(pose, "flinch", flinch, arms(model, ouch, 1));
            pose.rotate(model.bone("copo"), Mth.clamp(headPitch, -35, 35) * Mth.DEG_TO_RAD * 0.25F * (1 - blow), Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * 0.5F * (1 - blow), 0);
        }
        for (String lid : LIDS) { int bone = model.bone(lid); pose.scale(bone, closed > 0 ? 1 : 0, closed, closed > 0 ? 1 : 0); pose.move(bone, 0, 0, -0.75F); }
    }
    private static float[] arms(BbModel model, float on, float off) {
        float[] out = model.limb("braco_d", on, off), left = model.limb("braco_e", on, off);
        if (on != off) for (int i = 0; i < out.length; i++) if (left[i] == on) out[i] = on;
        return out;
    }
    /** Comes in over three ticks and goes out over four. */
    private static float envelope(float t, float length) { return smooth(Mth.clamp(Math.min(t / 0.15F, (length - t) / 0.2F), 0, 1)); }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override protected float getFlipDegrees(SukitoEntity sukito) { return 0; }
    @Override protected void scale(SukitoEntity sukito, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    @Override protected float getShadowRadius(SukitoEntity sukito) { return sukito.isDeadOrDying() ? 0 : super.getShadowRadius(sukito); }
    @Override public ResourceLocation getTextureLocation(SukitoEntity sukito) { return TEXTURE; }

    static void ice(PoseStack stack, MultiBufferSource buffers, int light) {
        stack.translate(-0.5, -0.5, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.ICE.defaultBlockState(), stack, buffers, light, OverlayTexture.NO_OVERLAY);
    }

    /** What is inside the cup, and the cup. */
    private static class Cup extends RenderLayer<SukitoEntity, BbEntityModel<SukitoEntity>> {
        private Juice juice;
        Cup(RenderLayerParent<SukitoEntity, BbEntityModel<SukitoEntity>> parent) { super(parent); }
        @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, SukitoEntity sukito, float swing, float amount, float partial, float age, float headYaw, float headPitch) {
            if (sukito.isInvisible() || sukito.isDeadOrDying() && sukito.deathTime + partial >= SukitoEntity.BODY_GONE) return;
            BbModel model = getParentModel().model();
            BbModel.Pose pose = getParentModel().pose();
            int overlay = sukito.isDeadOrDying() ? OverlayTexture.NO_OVERLAY : getOverlayCoords(sukito, 0);
            if (juice == null) juice = new Juice(model.quads(model.bone("suco")));
            int bone = model.bone("suco");
            // up, as the cup sees it, and how its juice sloshes (the model faces -z, and has y down and its left on +x)
            Vector3f up = model.turned(pose, bone).conjugate().transform(new Vector3f(sukito.sloshAside(partial), -1, -sukito.sloshAhead(partial))).normalize();
            stack.pushPose();
            model.transformTo(stack, pose, bone);
            juice.draw(stack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), sukito.isDeadOrDying() ? sukito.juice(partial) : 0.05F + 0.89F * sukito.juice(partial), up, light, overlay);
            stack.popPose();
            float since = age - sukito.actionStarted;
            if (sukito.action() == SukitoEntity.THROW && !sukito.thrown && !sukito.isDeadOrDying() && since > 2 && since < SukitoEntity.RELEASE + 0.5F) {
                stack.pushPose();
                model.transformTo(stack, pose, model.bone("gelo"));
                float size = ICE / 16 * Mth.clamp((since - 2) / 1.5F, 0.05F, 1);
                stack.scale(-size, -size, size);
                ice(stack, buffers, light);
                stack.popPose();
            }
            model.render(stack, buffers.getBuffer(RenderType.entityTranslucent(TEXTURE)), pose, model.bone("vidro"), light, overlay, -1);
        }
    }

    /** The juice: the three parts of the inside of the cup (each a solid of six faces), cut at its surface. */
    private static final class Juice {
        private static final int POINTS = 640;
        private static final float FOAM = 1;
        /** The surface is the foam's colour, but more orange. */
        private static final int SURFACE = 0xFFFFDA98;
        private final float[][] faces = new float[18][];
        private final Vector3f[] points = new Vector3f[POINTS];
        private final float[] heights = new float[POINTS];
        private float halfX, halfZ;
        private float[] top;

        Juice(float[] quads) {
            float highest = Float.MAX_VALUE;
            for (int f = 0; f < 18; f++) {
                faces[f] = Arrays.copyOfRange(quads, f * BbModel.QUAD, (f + 1) * BbModel.QUAD);
                for (int c = 0; c < 4; c++) highest = Math.min(highest, faces[f][c * 5 + 1]);
            }
            for (float[] face : faces) for (int c = 0; c < 4; c++) if (face[c * 5 + 1] < highest + 0.01F) face[c * 5 + 1] -= 1.4F;   // up to the lid, where it can slosh
            for (float[] face : faces) if (face[21] < -0.9F && face[1] < highest) top = face;
            for (int c = 0; c < 4; c++) { halfX = Math.max(halfX, Math.abs(top[c * 5])); halfZ = Math.max(halfZ, Math.abs(top[c * 5 + 2])); }
            // points spread evenly over all of its inside, to tell how high a given amount of juice comes up in a cup that leans
            int got = 0;
            for (int i = 1; got < POINTS; i++) {
                Vector3f p = new Vector3f((halton(i, 2) * 2 - 1) * halfX, (highest - 1.4F) * halton(i, 3), (halton(i, 5) * 2 - 1) * halfZ);
                if (inside(p)) points[got++] = p;
            }
        }
        private static float halton(int i, int base) { float f = 1, r = 0; for (; i > 0; i /= base) { f /= base; r += f * (i % base); } return r; }
        private boolean inside(Vector3f p) {
            for (int part = 0; part < 3; part++) {
                boolean in = true;
                for (int f = part * 6; in && f < part * 6 + 6; f++) { float[] q = faces[f]; in = (p.x - q[0]) * q[20] + (p.y - q[1]) * q[21] + (p.z - q[2]) * q[22] <= 0.01F; }
                if (in) return true;
            }
            return false;
        }
        /** Draws it up to where {@code full} of it (0 to 1) reaches. */
        void draw(PoseStack.Pose at, VertexConsumer out, float full, Vector3f up, int light, int overlay) {
            if (full <= 0.004F) return;
            for (int i = 0; i < POINTS; i++) heights[i] = points[i].dot(up);
            Arrays.sort(heights);
            float k = Mth.clamp(full, 0, 1) * (POINTS - 1), level = Mth.lerp(k - (int) k, heights[(int) k], heights[Math.min(POINTS - 1, (int) k + 1)]);
            float foamU = (top[3] + top[13]) / 2, foamV = (top[4] + top[14]) / 2;
            for (int part = 0; part < 3; part++) {
                List<float[]> rim = new ArrayList<>();
                for (int f = part * 6; f < part * 6 + 6; f++) {
                    float[] q = faces[f];
                    if (q[21] < -0.9F && q != top) continue;   // under the next part
                    List<float[]> cut = new ArrayList<>(6);
                    float[] a = null, b = null;
                    for (int c = 0; c < 4; c++) {
                        int i = c * 5, j = (c + 1) % 4 * 5;
                        float hi = q[i] * up.x + q[i + 1] * up.y + q[i + 2] * up.z - level, hj = q[j] * up.x + q[j + 1] * up.y + q[j + 2] * up.z - level;
                        if (hi <= 0) cut.add(new float[]{q[i], q[i + 1], q[i + 2], q[i + 3], q[i + 4]});
                        if (hi <= 0 != hj <= 0) {
                            float t = hi / (hi - hj);
                            float[] p = new float[5];
                            for (int n = 0; n < 5; n++) p[n] = Mth.lerp(t, q[i + n], q[j + n]);
                            cut.add(p); rim.add(p);
                            if (a == null) a = p; else b = p;
                        }
                    }
                    if (cut.size() < 3) continue;
                    fan(at, out, cut, q[20], q[21], q[22], light, overlay, q == top ? SURFACE : -1);
                    if (a == null || b == null || Math.abs(q[21]) > 0.9F) continue;
                    // foam where the surface meets the glass
                    Vector3f n = new Vector3f(q[20], q[21], q[22]), down = new Vector3f(up).negate().add(new Vector3f(n).mul(up.dot(n)));
                    if (down.lengthSquared() < 0.05F) continue;
                    down.normalize(FOAM); n.mul(0.04F);
                    float[] c = foam(b, n, down, foamU, foamV), d = foam(a, n, down, foamU, foamV);
                    fan(at, out, List.of(foam(a, n, null, foamU, foamV), foam(b, n, null, foamU, foamV), c, d), q[20], q[21], q[22], light, overlay, -1);
                }
                if (rim.size() < 3) continue;
                // the surface: its corners in order round their middle
                Vector3f middle = new Vector3f(), x = Math.abs(up.y) < 0.9F ? new Vector3f(0, 1, 0).cross(up).normalize() : new Vector3f(1, 0, 0).cross(up).normalize(), y = new Vector3f(up).cross(x);
                for (float[] p : rim) middle.add(p[0], p[1], p[2]);
                middle.div(rim.size());
                List<float[]> surface = new ArrayList<>(rim.size());
                for (float[] p : rim) surface.add(new float[]{p[0], p[1], p[2], foamU, foamV, (float) Math.atan2((p[0] - middle.x) * y.x + (p[1] - middle.y) * y.y + (p[2] - middle.z) * y.z, (p[0] - middle.x) * x.x + (p[1] - middle.y) * x.y + (p[2] - middle.z) * x.z)});
                surface.sort((p, q) -> Float.compare(p[5], q[5]));
                fan(at, out, surface, up.x, up.y, up.z, light, overlay, SURFACE);
            }
        }
        private static float[] foam(float[] p, Vector3f out, Vector3f down, float u, float v) { return new float[]{p[0] + out.x + (down == null ? 0 : down.x), p[1] + out.y + (down == null ? 0 : down.y), p[2] + out.z + (down == null ? 0 : down.z), u, v}; }
        /** A convex shape, as quads that share its first corner. */
        private static void fan(PoseStack.Pose at, VertexConsumer out, List<float[]> corners, float nx, float ny, float nz, int light, int overlay, int color) {
            for (int i = 1; i + 1 < corners.size(); i += 2) {
                float[][] four = {corners.get(0), corners.get(i), corners.get(i + 1), corners.get(Math.min(i + 2, corners.size() - 1))};
                for (float[] p : four) out.addVertex(at, p[0] / 16, p[1] / 16, p[2] / 16).setColor(color).setUv(p[3], p[4]).setOverlay(overlay).setLight(light).setNormal(at, nx, ny, nz);
            }
        }
    }

    /** The juice it spilled: a puddle in front of its fallen cup that spreads, and then dries up from its edge. */
    private static class Puddle extends RenderLayer<SukitoEntity, BbEntityModel<SukitoEntity>> {
        /** In pixels of its model: the size of its squares, how far it spreads and where from. */
        private static final float CELL = 2.4F, WIDEST = 27, AHEAD = 44;
        Puddle(RenderLayerParent<SukitoEntity, BbEntityModel<SukitoEntity>> parent) { super(parent); }
        @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, SukitoEntity sukito, float swing, float amount, float partial, float age, float headYaw, float headPitch) {
            if (!sukito.isDeadOrDying() || sukito.isInvisible()) return;
            float t = sukito.deathTime + partial, grown = smooth(Mth.clamp((t - 9) / 17, 0, 1)) * (1 - smooth(Mth.clamp((t - 42) / 14, 0, 1)));
            if (grown <= 0.02F) return;
            BbModel model = getParentModel().model();
            float[] quads = model.quads(model.bone("suco"));
            float[] pale = null, deep = null;
            for (int f = 0; f < quads.length; f += BbModel.QUAD) {
                float[] uv = {(quads[f + 3] + quads[f + 13]) / 2, (quads[f + 4] + quads[f + 14]) / 2};
                if (quads[f + 21] < -0.9F) pale = uv; else if (quads[f + 21] > 0.9F) deep = uv;
            }
            VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(TEXTURE));
            PoseStack.Pose at = stack.last();
            float radius = WIDEST * grown, y = 1.5F - (0.02F + (sukito.getId() & 7) * 0.001F) / SCALE;
            float yaw = sukito.yBodyRot * Mth.DEG_TO_RAD, cos = Mth.cos(yaw), sin = Mth.sin(yaw);
            int reach = Mth.ceil(WIDEST / CELL) + 1;
            BlockPos last = null;
            boolean floor = false;
            for (int i = -reach; i <= reach; i++) for (int j = -reach; j <= reach; j++) {
                float x = i * CELL, z = j * CELL, angle = (float) Mth.atan2(z, x), edge = radius * (0.86F + 0.10F * Mth.sin(angle * 3 + sukito.getId()) + 0.06F * Mth.sin(angle * 7 + 2)), off = Mth.sqrt(x * x + z * z);
                if (off > edge) continue;
                // only over solid ground (the model has its left on +x, and faces -z)
                float left = x * SCALE / 16, ahead = (AHEAD - z) * SCALE / 16;
                BlockPos under = BlockPos.containing(sukito.getX() + cos * left - sin * ahead, sukito.getY() - 0.06, sukito.getZ() + sin * left + cos * ahead);
                if (!under.equals(last)) { last = under; floor = floor(sukito, under); }
                if (!floor) continue;
                float[] uv = off > edge - CELL * 1.2F ? deep : pale;
                float half = CELL / 2 / 16, cx = x / 16, cz = (z - AHEAD) / 16;
                int color = off > edge - CELL * 1.2F ? 0xF0FFFFFF : 0xE8FFB040;
                corner(out, at, cx - half, y, cz - half, uv, light, color); corner(out, at, cx - half, y, cz + half, uv, light, color);
                corner(out, at, cx + half, y, cz + half, uv, light, color); corner(out, at, cx + half, y, cz - half, uv, light, color);
            }
        }
        private static boolean floor(SukitoEntity sukito, BlockPos pos) {
            VoxelShape shape = sukito.level().getBlockState(pos).getCollisionShape(sukito.level(), pos);
            return !shape.isEmpty() && Math.abs(pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) - sukito.getY()) < 0.06
                    && sukito.level().getBlockState(pos.above()).getCollisionShape(sukito.level(), pos.above()).isEmpty();
        }
        private static void corner(VertexConsumer out, PoseStack.Pose at, float x, float y, float z, float[] uv, int light, int color) {
            out.addVertex(at, x, y, z).setColor(color).setUv(uv[0], uv[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, 0, -1, 0);
        }
    }

    /** The ice cube on its way, tumbling. */
    public static class IceCube extends EntityRenderer<IceCubeEntity> {
        public IceCube(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(IceCubeEntity cube, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            stack.pushPose();
            stack.translate(0, cube.getBbHeight() / 2, 0);
            float spin = (cube.tickCount + partial) * 24, size = ICE * SCALE / 16;
            stack.mulPose(Axis.YP.rotationDegrees(yaw)); stack.mulPose(Axis.XP.rotationDegrees(spin)); stack.mulPose(Axis.ZP.rotationDegrees(spin * 0.4F));
            stack.scale(size, size, size);
            ice(stack, buffers, light);
            stack.popPose();
            super.render(cube, yaw, partial, stack, buffers, light);
        }
        @SuppressWarnings("deprecation")
        @Override public ResourceLocation getTextureLocation(IceCubeEntity cube) { return TextureAtlas.LOCATION_BLOCKS; }
    }
}
