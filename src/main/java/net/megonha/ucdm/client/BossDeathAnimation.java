package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.BossCategory;
import net.megonha.ucdm.entity.BossDeath;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/**
 * The bosses' shared death. DEATH is a limp pose for whatever limbs a model has (channels for parts a model lacks are
 * simply skipped): the head drops, arms and wings hang and sway, legs buckle and tails slump. {@link #collapse} is the
 * whole-body motion applied by the renderer: a shudder, a slow fall forward and a final sink into the ground.
 */
public final class BossDeathAnimation {
    private BossDeathAnimation() { }
    private static AnimationChannel rot(float... timeXyz) {
        Keyframe[] frames = new Keyframe[timeXyz.length / 4];
        for (int i = 0; i < frames.length; i++)
            frames[i] = new Keyframe(timeXyz[i * 4], KeyframeAnimations.degreeVec(timeXyz[i * 4 + 1], timeXyz[i * 4 + 2], timeXyz[i * 4 + 3]), AnimationChannel.Interpolations.CATMULLROM);
        return new AnimationChannel(AnimationChannel.Targets.ROTATION, frames);
    }
    public static final AnimationDefinition DEATH;
    static {
        var builder = AnimationDefinition.Builder.withLength(3.0F);
        builder.addAnimation("head", rot(0, 0, 0, 0, 0.3F, -25, 8, 0, 0.6F, -20, -8, 0, 1.4F, 30, 0, 0, 3, 38, 0, 0));
        builder.addAnimation("neck", rot(0, 0, 0, 0, 0.6F, -15, 0, 0, 1.4F, 25, 0, 0, 3, 30, 0, 0));
        for (String arm : new String[]{"arm1", "arm3"}) builder.addAnimation(arm, rot(0, 0, 0, 0, 0.3F, -60, 0, 30, 0.7F, -30, 0, 20, 1.4F, 20, 0, 18, 2.2F, 28, 0, 12, 3, 25, 0, 14));
        for (String arm : new String[]{"arm2", "arm4"}) builder.addAnimation(arm, rot(0, 0, 0, 0, 0.35F, -55, 0, -30, 0.75F, -28, 0, -20, 1.4F, 20, 0, -18, 2.2F, 28, 0, -12, 3, 25, 0, -14));
        for (String leg : new String[]{"leg1", "leg3"}) builder.addAnimation(leg, rot(0, 0, 0, 0, 0.6F, 6, 0, 0, 1.4F, -24, 0, 4, 3, -30, 0, 6));
        for (String leg : new String[]{"leg2", "leg4"}) builder.addAnimation(leg, rot(0, 0, 0, 0, 0.6F, -6, 0, 0, 1.4F, 18, 0, -4, 3, 22, 0, -6));
        builder.addAnimation("wing1", rot(0, 0, 0, 0, 0.5F, 0, 0, -30, 1.4F, 0, 0, 25, 3, 0, 0, 40));
        builder.addAnimation("wing2", rot(0, 0, 0, 0, 0.5F, 0, 0, 30, 1.4F, 0, 0, -25, 3, 0, 0, -40));
        builder.addAnimation("tail", rot(0, 0, 0, 0, 0.5F, 12, 10, 0, 1.4F, -18, -6, 0, 3, -24, 0, 0));
        for (int i = 1; i <= 4; i++) builder.addAnimation("tail" + i, rot(0, 0, 0, 0, 0.5F + i * 0.1F, 6, 8, 0, 1.6F + i * 0.1F, -10, -4, 0, 3, -12, 0, 0));
        DEATH = builder.build();
    }

    /** Renderer motion for a dying boss: shudder (first quarter), fall forward toward its face, then sink a little. */
    public static void collapse(LivingEntity boss, PoseStack pose, float partial) {
        if (!boss.isDeadOrDying() || boss instanceof net.megonha.ucdm.entity.MadeInSauronEntity || boss instanceof net.megonha.ucdm.entity.SaurophaganaxEntity || boss instanceof net.megonha.ucdm.entity.ZasworderEntity || boss instanceof net.megonha.ucdm.entity.MonochromaticEntity || boss instanceof net.megonha.ucdm.entity.MaterNaturaGaiaEntity || boss instanceof net.megonha.ucdm.entity.KakarekoEntity || boss instanceof net.megonha.ucdm.entity.PenasydEntity || boss instanceof net.megonha.ucdm.entity.PyrotitanEntity || boss instanceof net.megonha.ucdm.entity.LushfiendEntity || boss instanceof net.megonha.ucdm.entity.KingLurkerEntity || boss instanceof net.megonha.ucdm.entity.XalthurionEntity || boss instanceof net.megonha.ucdm.entity.ScathraxEntity ||   // they collapse with animations of their own
                 BossCategory.of(boss) == null && !(boss instanceof net.megonha.ucdm.entity.RocketTyrantEntity)) return;
        float p = BossDeath.progress(boss, partial), age = boss.tickCount + partial;
        float shudder = p < 0.3F ? (0.3F - p) / 0.3F : 0;
        float fall = Mth.clamp((p - 0.2F) / 0.6F, 0, 1); fall = fall * fall * (3 - 2 * fall);
        float sink = Mth.clamp((p - 0.75F) / 0.25F, 0, 1);
        pose.translate(0, -sink * boss.getBbHeight() * 0.18F, 0);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.sin(age * 2.1F) * 4 * shudder));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 2.7F) * 3 * shudder));
        pose.mulPose(Axis.XP.rotationDegrees(-62 * fall));   // the model faces -z here: a negative pitch topples it forward
    }
}
