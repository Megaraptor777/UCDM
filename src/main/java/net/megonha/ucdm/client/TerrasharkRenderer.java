package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.TerrasharkEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The Terrashark, with the animations of its own model (Recursos/terrashark). */
public class TerrasharkRenderer extends MobRenderer<TerrasharkEntity, BbEntityModel<TerrasharkEntity>> {
    /** Of a model unit, in sixteenths of a block (see modelo.py). */
    private static final float SCALE = 1.312F;
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/terrashark.png");

    public TerrasharkRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/terrashark.json"), TerrasharkRenderer::animate), 1.2F);
    }

    static void animate(TerrasharkEntity shark, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - shark.tickCount, swim = smooth(shark.swim(partial));
        if (shark.isDeadOrDying()) {
            String clip = shark.drowned() ? "death_swim" : "death";
            model.apply(pose, clip, Math.min((shark.deathTime + partial) / 20, model.length(clip)), 1); return;
        }
        float acts = smooth(shark.acts(partial)), whole = shark.wholeBody() ? acts : 0, climb = smooth(shark.climb(partial)) * (1 - whole);
        swim *= 1 - climb;
        float land = (1 - climb - swim) * (1 - whole), pace = smooth(shark.pace(partial)), gait = shark.gait(partial), stride = shark.stride(partial), wet = swim * (1 - whole);
        model.apply(pose, "idle", age / 20, land * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), land * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), land * pace * gait);
        model.apply(pose, "float", age / 20, wet * (1 - pace));
        model.apply(pose, "swim", stride * model.length("swim"), wet * pace);
        model.apply(pose, "climb", age / 20 * 1.4F, climb);
        // from here on, on top of whatever the legs are doing; only the bite moves the jaw while it lasts
        if (shark.shown() != null && acts > 0) model.apply(pose, shark.shown(), Math.min(shark.shownFor(partial) / 20, model.length(shark.shown())), acts);
        float roaring = (age - shark.roarStarted) / 20, roar = Mth.clamp(roaring < 0 || roaring > 1.4F ? 0 : Math.min(roaring * 6, (1.4F - roaring) * 4), 0, 1);
        model.apply(pose, "frenzy", age / 20, shark.frenzy(partial) * (1 - acts) * (1 - roar));
        if (roar > 0) model.apply(pose, "roar", roaring, model.limb("queixo", 1 - acts, 1 - acts * 0.7F));
        if (shark.hurtTime > 0) model.apply(pose, "flinch", (10 - shark.hurtTime + partial) / 25, 0.7F * (1 - acts * 0.6F));
        pose.rotate(model.bone("corpo"), -shark.pitch(partial) * swim * Mth.DEG_TO_RAD, 0, shark.turn(partial) * 3 * swim * Mth.DEG_TO_RAD);
        float yaw = Mth.clamp(headYaw, -50, 50) * Mth.DEG_TO_RAD * (1 - 0.5F * whole), pitch = Mth.clamp(headPitch, -30, 30) * Mth.DEG_TO_RAD * (1 - 0.6F * swim) * (1 - 0.5F * whole);
        pose.rotate(model.bone("pescoco"), pitch * 0.4F, yaw * 0.4F, 0); pose.rotate(model.bone("cabeca"), pitch * 0.6F, yaw * 0.6F, 0);
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    /** It dies with its own animations, not with the vanilla flip. */
    @Override protected float getFlipDegrees(TerrasharkEntity shark) { return 0; }
    @Override protected void scale(TerrasharkEntity shark, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    /** The head and the tail reach far past the hitbox. */
    @Override public boolean shouldRender(TerrasharkEntity shark, Frustum frustum, double x, double y, double z) { return frustum.isVisible(shark.getBoundingBox().inflate(3, 1, 3)) || super.shouldRender(shark, frustum, x, y, z); }
    @Override public ResourceLocation getTextureLocation(TerrasharkEntity shark) { return TEXTURE; }
}
