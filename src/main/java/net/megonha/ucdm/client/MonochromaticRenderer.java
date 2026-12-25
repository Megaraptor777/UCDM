package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.MonochromaticEntity;
import net.megonha.ucdm.entity.SerpentTrail;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Monochromatic at 3x, always in full light, with the animations of his own model (Recursos/monochromatic/exportar_modelo.py). The
 * model is straight; the animations bend it, and every joint of the body behind the chest is also turned along the path he has made,
 * whatever he is doing: when he stops, strikes or turns round, his tail stays where it lay instead of swinging with him.
 */
public class MonochromaticRenderer extends MobRenderer<MonochromaticEntity, BbEntityModel<MonochromaticEntity>> {
    private static final int BRIGHT = 15728880;
    /** The most a joint bends along the path: past it the body cuts the corner instead of folding. */
    private static final float SHARPEST = 22 * Mth.DEG_TO_RAD, STEEPEST = 80 * Mth.DEG_TO_RAD, PIECE = 10;
    /** How much each joint of the neck, from the chest up, has turned to look aside. */
    private static final String[] NECK = {"pescoco4", "pescoco3", "pescoco2", "pescoco1", "cabeca"};
    private static final float[] LOOK = {0, 0.12F, 0.32F, 0.62F, 1};
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/monochromatic.png");
    private static final RenderType GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/monochromatic_glow.png"));

    public MonochromaticRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/monochromatic.json"), MonochromaticRenderer::animate), 2F);
        addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
    }

    static void animate(MonochromaticEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - entity.tickCount;
        if (entity.crown() == MonochromaticEntity.CROWN_BROKEN) pose.scale(model.bone("coroa"), 0.001F, 0.001F, 0.001F);
        if (entity.isDeadOrDying()) {
            model.apply(pose, "morte", BossDeath.progress(entity, partial) * model.length("morte"), 1);
            follow(entity, model, pose, null, pose, null, partial); return;
        }
        String act = entity.shownAnimation();
        float acting = act == null ? 0 : entity.acting(partial), behind = act == null ? 0 : entity.tailActing(partial);
        float[] shows = weights(model, acting, behind); BbModel.Pose blow = null, still = pose;
        if (acting > 0 || behind > 0) {
            float seconds = Math.min(entity.shownSeconds(partial), model.length(act)); float[] none = new float[shows.length];
            model.apply(blow = model.newPose(), act, seconds, 1); model.apply(pose, act, seconds, shows);
            bases(entity, model, still = model.newPose(), age, partial, rest(none));
        }
        bases(entity, model, pose, age, partial, rest(shows));
        if (entity.hurtTime > 0) {   // he flinches
            float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.08F;
            pose.rotate(model.bone("pescoco3"), -flinch, 0, 0);
            pose.rotate(model.bone("cabeca"), -flinch, flinch, 0);
        }
        float look = Mth.clamp(headPitch, -35, 35) * Mth.DEG_TO_RAD * (1 - acting);
        pose.rotate(model.bone("pescoco1"), look * 0.3F, 0, 0);
        pose.rotate(model.bone("cabeca"), look * 0.5F, 0, 0);
        follow(entity, model, pose, blow, still, shows, partial);
        float aside = Mth.clamp(Mth.wrapDegrees(headYaw), -55, 55) * Mth.DEG_TO_RAD * (1 - acting);
        int[] neck = new int[NECK.length]; Quaternionf[] turns = new Quaternionf[NECK.length];
        for (int i = 0; i < neck.length; i++) { neck[i] = model.bone(NECK[i]); turns[i] = new Quaternionf().rotationY(aside * LOOK[i]); }
        model.bend(pose, neck, turns);
    }
    /** How much of the blow or skill each bone shows: his front all of it at once; the body behind the chest at its own, slower pace. */
    private static float[] weights(BbModel model, float acting, float behind) {
        float[] out = new float[model.size()]; java.util.Arrays.fill(out, acting);
        for (int i = 1; i <= MonochromaticEntity.BODY; i++) out[model.bone("corpo" + i)] = Mth.lerp(Mth.clamp((i - 1) / 5F, 0, 1), acting, behind);
        return out;
    }
    private static float[] rest(float[] shows) { float[] out = new float[shows.length]; for (int i = 0; i < out.length; i++) out[i] = 1 - shows[i]; return out; }
    /** What he does when he strikes nobody: reared or on the move, on the ground or in the air. */
    private static void bases(MonochromaticEntity entity, BbModel model, BbModel.Pose pose, float age, float partial, float[] rest) {
        float pace = entity.pace(partial), air = entity.airborne(partial);
        base(model, pose, "idle", age / 20F, rest, (1 - pace) * (1 - air));
        base(model, pose, "paira", age / 20F, rest, (1 - pace) * air);
        base(model, pose, "rasteja", entity.crawled(partial) * model.length("rasteja"), rest, pace * (1 - air));
        base(model, pose, "fly", entity.stride(partial) * model.length("fly"), rest, pace * air);
    }
    private static void base(BbModel model, BbModel.Pose pose, String animation, float seconds, float[] rest, float weight) {
        if (weight <= 0) return;
        float[] weights = new float[rest.length];
        for (int i = 0; i < weights.length; i++) weights[i] = rest[i] * weight;
        model.apply(pose, animation, seconds, weights);
    }

    /** The chest and the body behind it in one pose: how each piece is turned and where it begins. */
    private static final class Spine {
        final Quaternionf[] turned; final Vector3f[] place;
        Spine(BbModel model, BbModel.Pose pose, int[] chain) {
            turned = new Quaternionf[chain.length]; place = new Vector3f[chain.length + 1];
            turned[0] = model.turned(pose, chain[0]); place[0] = model.place(pose, chain[0]);
            for (int i = 1; i <= chain.length; i++) {
                Vector3f step = i < chain.length ? model.offset(pose, chain[i], new Vector3f()) : new Vector3f(0, 0, PIECE);
                place[i] = turned[i - 1].transform(step).add(place[i - 1]);
                if (i < chain.length) turned[i] = new Quaternionf(turned[i - 1]).mul(model.own(pose, chain[i]));
            }
        }
    }
    /**
     * Lays the body along the path: each piece points as its pose has it, turned as the path is where that piece lies, and keeps the
     * height over the path that its pose gives it. The blow ({@code act}, or null) and what he was doing ({@code still}) are blended piece by
     * piece by where each one points, not joint by joint: a joint half bent at the chest would drive the whole tail into the ground.
     */
    private static void follow(MonochromaticEntity entity, BbModel model, BbModel.Pose pose, BbModel.Pose act, BbModel.Pose still, float[] shows, float partial) {
        int[] chain = new int[MonochromaticEntity.BODY + 1]; chain[0] = model.bone("peito");
        for (int i = 1; i < chain.length; i++) chain[i] = model.bone("corpo" + i);
        Spine from = new Spine(model, still, chain), to = act == null ? from : new Spine(model, act, chain);
        float weight = entity.trailing(partial), climb = entity.climb(partial), bank = entity.bank(partial);
        SerpentTrail.Path path = entity.path(partial);
        float body = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot), yaw = 0, pitch = -climb;
        Quaternionf[] ends = new Quaternionf[chain.length]; Vector3f at = model.place(pose, chain[0]), way = new Vector3f(), step = new Vector3f();
        ends[0] = new Quaternionf().rotationZYX(bank, 0, pitch).mul(model.turned(pose, chain[0]));
        double along = MonochromaticEntity.CHEST, ground = path.at(0).y;
        at.add(ends[0].transform(model.offset(pose, chain[1], step)));
        for (int i = 1; i < chain.length; i++) {
            float shown = act == null ? 0 : shows[chain[i]];
            Quaternionf posed = new Quaternionf(from.turned[i]).slerp(to.turned[i], shown);
            // what this piece advances along the path: little where it is reared or folded, nothing where it comes back
            double advances = Math.max(0, posed.transform(way.set(0, 0, 1)).z) * MonochromaticEntity.SEGMENT;
            Vec3 ahead = path.heading(along + advances / 2);
            float toYaw = yaw, toPitch = (float) -path.slope(along + advances / 2);
            if (ahead.horizontalDistanceSqr() > 0.05) toYaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(ahead.z, ahead.x)) - 90 - body) * Mth.DEG_TO_RAD;
            along += advances;
            // where the path turns right back he always bends to the same side, or the tail would flicker from one to the other
            float turn = wrap(toYaw - yaw); if (turn < -2.7F) turn += Mth.TWO_PI;
            yaw += Mth.clamp(turn, -SHARPEST, SHARPEST); pitch = Mth.clamp(pitch + Mth.clamp(toPitch - pitch, -SHARPEST, SHARPEST), -STEEPEST, STEEPEST);
            Quaternionf end = new Quaternionf().rotationZYX(0, yaw * weight, pitch * weight).rotateZ(bank * Math.max(0, 1 - i / 14F)).mul(posed);
            if (i + 1 < chain.length) model.offset(pose, chain[i + 1], step); else step.set(0, 0, PIECE);
            end.transform(way.set(step));
            float wanted = Mth.lerp(shown, from.place[i + 1].y, to.place[i + 1].y) - (float) (path.at(along).y - ground) * weight * 16 / MonochromaticEntity.SCALE;
            float flat = Mth.sqrt(way.x * way.x + way.z * way.z);
            if (flat > PIECE * 0.2F) {   // back to its height, little by little
                float up = Mth.clamp((at.y + way.y - wanted) / PIECE, -0.35F, 0.35F) * Math.min(1, flat / PIECE);
                end.premul(new Quaternionf().rotationAxis(up, way.z / flat, 0, -way.x / flat)); end.transform(way.set(step));
            }
            at.add(way); ends[i] = end;
        }
        model.orient(pose, chain, ends);
    }
    private static float wrap(float radians) { return (float) Math.atan2(Mth.sin(radians), Mth.cos(radians)); }

    /** He glides over the steps of the ground. */
    @Override public Vec3 getRenderOffset(MonochromaticEntity entity, float partialTick) { return super.getRenderOffset(entity, partialTick).add(0, entity.lift(partialTick), 0); }
    @Override protected void scale(MonochromaticEntity entity, PoseStack pose, float partialTick) { pose.scale(MonochromaticEntity.SCALE, MonochromaticEntity.SCALE, MonochromaticEntity.SCALE); }
    @Override public void render(MonochromaticEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) { super.render(entity, yaw, partialTick, pose, buffers, BRIGHT); }
    /** Leaving the statue, his shadow grows with him. */
    @Override protected float getShadowRadius(MonochromaticEntity entity) { return super.getShadowRadius(entity) * (entity.isEmerging() ? Mth.clamp(entity.shownSeconds(0) / 2.8F - 0.25F, 0.12F, 1) : 1); }
    /** He dies with his own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(MonochromaticEntity entity) { return 0; }
    /** The body reaches far past the chest's hitbox. */
    @Override public boolean shouldRender(MonochromaticEntity entity, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(entity.getBoundingBox().inflate(52)) || super.shouldRender(entity, frustum, x, y, z);
    }
    @Override public ResourceLocation getTextureLocation(MonochromaticEntity entity) { return TEXTURE; }
}
