package net.megonha.ucdm.client;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

/**
 * Hand-authored keyframes for VankyuModel, in Minecraft model space: negative xRot swings a hanging limb forward,
 * arm1 is the right arm (model -x, holds the Cryogenic Blade) and arm2 the left (grabs). For arm1 a negative zRot
 * brings the hand inward and a positive one outward; arm2 mirrors that. posVec takes +y as up.
 */
public final class VankyuAnimation {
    private VankyuAnimation() { }

    private static final AnimationChannel.Interpolation SMOOTH = AnimationChannel.Interpolations.CATMULLROM;
    private static final AnimationChannel.Interpolation LINEAR = AnimationChannel.Interpolations.LINEAR;

    private static AnimationChannel rotation(AnimationChannel.Interpolation interpolation, float... timeXyz) {
        Keyframe[] frames = new Keyframe[timeXyz.length / 4];
        for (int i = 0; i < frames.length; i++)
            frames[i] = new Keyframe(timeXyz[i * 4], KeyframeAnimations.degreeVec(timeXyz[i * 4 + 1], timeXyz[i * 4 + 2], timeXyz[i * 4 + 3]), interpolation);
        return new AnimationChannel(AnimationChannel.Targets.ROTATION, frames);
    }

    private static AnimationChannel position(AnimationChannel.Interpolation interpolation, float... timeXyz) {
        Keyframe[] frames = new Keyframe[timeXyz.length / 4];
        for (int i = 0; i < frames.length; i++)
            frames[i] = new Keyframe(timeXyz[i * 4], KeyframeAnimations.posVec(timeXyz[i * 4 + 1], timeXyz[i * 4 + 2], timeXyz[i * 4 + 3]), interpolation);
        return new AnimationChannel(AnimationChannel.Targets.POSITION, frames);
    }

    /**
     * Sentinel knight: both hands rest side by side on the grip of the Cryogenic Blade planted point-down in front of
     * it (VankyuRenderer draws the blade at PLANTED_GRIP). The arm angles were solved so each palm lands exactly on the
     * grip, so the arms stay still; only the head and chest move with slow, deep breaths.
     */
    public static final AnimationDefinition SENTINEL = AnimationDefinition.Builder.withLength(4.0F).looping()
            .addAnimation("arm1", rotation(SMOOTH, 0, -16.1F, -11.8F, -25.9F, 4, -16.1F, -11.8F, -25.9F))
            .addAnimation("arm2", rotation(SMOOTH, 0, -16.1F, 11.8F, 25.9F, 4, -16.1F, 11.8F, 25.9F))
            .addAnimation("head", rotation(SMOOTH, 0, 14, 0, 0, 2, 16, 0, 0, 4, 14, 0, 0))
            .addAnimation("body", position(SMOOTH, 0, 0, 0, 0, 2, 0, 0.5F, 0, 4, 0, 0, 0))
            .build();
    /** Grip centre of the planted blade in model pixels (y down from the model origin, -z forward). */
    public static final float[] PLANTED_GRIP = {0, -8, -30.54F};

    /** Combat stance: claws spread, head raised, a slow and restrained sway. */
    public static final AnimationDefinition IDLE = AnimationDefinition.Builder.withLength(3.2F).looping()
            .addAnimation("head", rotation(SMOOTH, 0, -4, 0, 0, 0.8F, -3, 4, 0, 1.6F, -2, 0, 0, 2.4F, -3, -4, 0, 3.2F, -4, 0, 0))
            .addAnimation("body", rotation(SMOOTH, 0, 3, 0, 0, 1.6F, 4.5F, 0, 0, 3.2F, 3, 0, 0))
            .addAnimation("body", position(SMOOTH, 0, 0, -0.4F, 0, 1.6F, 0, 0, 0, 3.2F, 0, -0.4F, 0))
            .addAnimation("arm1", rotation(SMOOTH, 0, -10, 0, 10, 1.6F, -14, 0, 13, 3.2F, -10, 0, 10))
            .addAnimation("arm2", rotation(SMOOTH, 0, -10, 0, -10, 1.6F, -14, 0, -13, 3.2F, -10, 0, -10))
            .build();

    /** Heavy stride: a long, deliberate leg swing, arms swaying opposite, the torso rolling with each step. */
    public static final AnimationDefinition WALK = AnimationDefinition.Builder.withLength(1.6F).looping()
            .addAnimation("leg1", rotation(SMOOTH, 0, 22, 0, 0, 0.4F, 0, 0, 0, 0.8F, -22, 0, 0, 1.2F, 0, 0, 0, 1.6F, 22, 0, 0))
            .addAnimation("leg2", rotation(SMOOTH, 0, -22, 0, 0, 0.4F, 0, 0, 0, 0.8F, 22, 0, 0, 1.2F, 0, 0, 0, 1.6F, -22, 0, 0))
            .addAnimation("arm1", rotation(SMOOTH, 0, -12, 0, 4, 0.8F, 10, 0, 4, 1.6F, -12, 0, 4))
            .addAnimation("arm2", rotation(SMOOTH, 0, 10, 0, -4, 0.8F, -12, 0, -4, 1.6F, 10, 0, -4))
            .addAnimation("body", rotation(SMOOTH, 0, 2, 3, 0, 0.8F, 2, -3, 0, 1.6F, 2, 3, 0))
            .addAnimation("body", position(SMOOTH, 0, 0, 0, 0, 0.4F, 0, -0.6F, 0, 0.8F, 0, 0, 0, 1.2F, 0, -0.6F, 0, 1.6F, 0, 0, 0))
            .addAnimation("head", rotation(SMOOTH, 0, 2, -2, 0, 0.8F, 2, 2, 0, 1.6F, 2, -2, 0))
            .build();

    /** Charging run: torso pitched forward, legs and claws pumping. */
    public static final AnimationDefinition RUN = AnimationDefinition.Builder.withLength(0.8F).looping()
            .addAnimation("leg1", rotation(SMOOTH, 0, 38, 0, 0, 0.2F, 0, 0, 0, 0.4F, -38, 0, 0, 0.6F, 0, 0, 0, 0.8F, 38, 0, 0))
            .addAnimation("leg2", rotation(SMOOTH, 0, -38, 0, 0, 0.2F, 0, 0, 0, 0.4F, 38, 0, 0, 0.6F, 0, 0, 0, 0.8F, -38, 0, 0))
            .addAnimation("arm1", rotation(SMOOTH, 0, -32, 0, 8, 0.4F, 22, 0, 8, 0.8F, -32, 0, 8))
            .addAnimation("arm2", rotation(SMOOTH, 0, 22, 0, -8, 0.4F, -32, 0, -8, 0.8F, 22, 0, -8))
            .addAnimation("body", rotation(SMOOTH, 0, 10, 4, 0, 0.4F, 10, -4, 0, 0.8F, 10, 4, 0))
            .addAnimation("body", position(SMOOTH, 0, 0, 0, 0, 0.2F, 0, 0.8F, 0, 0.4F, 0, 0, 0, 0.6F, 0, 0.8F, 0, 0.8F, 0, 0, 0))
            .addAnimation("head", rotation(SMOOTH, 0, -8, 0, 0, 0.8F, -8, 0, 0))
            .build();

    /**
     * Claw strike: an eased wind-up lifts the right arm overhead, a brief hold, the crash down at 0.5 s (when the hit
     * lands) and a long, settling recovery back to the stance.
     */
    public static final AnimationDefinition ATTACK = AnimationDefinition.Builder.withLength(1.3F)
            .addAnimation("arm1", rotation(SMOOTH, 0, 0, 0, 0, 0.18F, -60, 0, 10, 0.34F, -140, 0, 20, 0.42F, -150, 0, 21,
                    0.52F, 20, 0, 5, 0.62F, 26, 0, 5, 0.9F, 10, 0, 3, 1.3F, 0, 0, 0))
            .addAnimation("arm2", rotation(SMOOTH, 0, 0, 0, 0, 0.34F, 15, 0, -8, 0.42F, 18, 0, -9, 0.52F, -18, 0, -5, 0.9F, -6, 0, -2, 1.3F, 0, 0, 0))
            .addAnimation("body", rotation(SMOOTH, 0, 0, 0, 0, 0.34F, -6, 12, 0, 0.42F, -8, 14, 0, 0.52F, 12, -10, 0, 0.9F, 4, -3, 0, 1.3F, 0, 0, 0))
            .addAnimation("head", rotation(SMOOTH, 0, 0, 0, 0, 0.42F, -10, 0, 0, 0.52F, 10, 0, 0, 0.9F, 3, 0, 0, 1.3F, 0, 0, 0))
            .build();

    /** Cryogenic Blade slash: wind-up to the right, a clean horizontal sweep at 0.45 s and a measured follow-through. */
    public static final AnimationDefinition BLADE_SLASH = AnimationDefinition.Builder.withLength(1.2F)
            .addAnimation("arm1", rotation(SMOOTH, 0, -40, 0, 0, 0.2F, -80, 50, 20, 0.32F, -95, 65, 25, 0.45F, -88, -10, 18,
                    0.55F, -85, -70, 10, 0.75F, -70, -50, 6, 1.2F, -40, 0, 0))
            .addAnimation("arm2", rotation(SMOOTH, 0, 0, 0, 0, 0.32F, -18, 0, -14, 0.55F, 10, 0, -5, 0.9F, 3, 0, -1, 1.2F, 0, 0, 0))
            .addAnimation("body", rotation(SMOOTH, 0, 0, 0, 0, 0.32F, 0, 28, 0, 0.45F, 3, 0, 0, 0.55F, 6, -32, 0, 0.85F, 2, -12, 0, 1.2F, 0, 0, 0))
            .addAnimation("head", rotation(SMOOTH, 0, 0, 0, 0, 0.32F, 0, -14, 0, 0.55F, 0, 14, 0, 0.85F, 0, 5, 0, 1.2F, 0, 0, 0))
            .build();

    /** Skill channel: both arms raised up and out, head tilted back, a slow swell of cold fire through the body. */
    public static final AnimationDefinition CAST = AnimationDefinition.Builder.withLength(3.0F).looping()
            .addAnimation("arm1", rotation(SMOOTH, 0, -115, 0, 40, 0.75F, -120, 3, 44, 1.5F, -116, 0, 42, 2.25F, -121, -3, 45, 3, -115, 0, 40))
            .addAnimation("arm2", rotation(SMOOTH, 0, -115, 0, -40, 0.75F, -120, -3, -44, 1.5F, -116, 0, -42, 2.25F, -121, 3, -45, 3, -115, 0, -40))
            .addAnimation("head", rotation(SMOOTH, 0, -20, 0, 0, 1.5F, -23, 0, 0, 3, -20, 0, 0))
            .addAnimation("body", rotation(SMOOTH, 0, -6, 0, 0, 1.5F, -8, 0, 0, 3, -6, 0, 0))
            .addAnimation("body", position(SMOOTH, 0, 0, 0.6F, 0, 1.5F, 0, 1.1F, 0, 3, 0, 0.6F, 0))
            .build();

    /** Weakness Recognition: the left arm reaches out and holds the victim still in front of the chest. */
    public static final AnimationDefinition GRAB = AnimationDefinition.Builder.withLength(2.25F)
            .addAnimation("arm2", rotation(LINEAR, net.megonha.ucdm.entity.VankyuEntity.GRAB_ARM_KEYS))   // shared with the server's palm position
            .addAnimation("arm1", rotation(SMOOTH, 0, 0, 0, 0, 0.8F, -10, 0, 12, 1.9F, -10, 0, 12, 2.25F, 0, 0, 0))
            .addAnimation("body", rotation(SMOOTH, 0, 0, 0, 0, 0.5F, 10, -10, 0, 0.8F, -4, -12, 0, 1.9F, -4, -12, 0, 2.25F, 0, 0, 0))
            .addAnimation("head", rotation(SMOOTH, 0, 0, 0, 0, 0.8F, 6, -15, 0, 1.9F, 6, -15, 0, 2.25F, 0, 0, 0))
            .build();

    /**
     * Glacial Slam: both hands lift the Cryogenic Blade high overhead while the body leans back and rises on its toes
     * (anticipation), a held, trembling beat at the top, then it is driven straight down into the ground at 1.15 s
     * (VankyuEntity.SLAM_IMPACT) with the whole body crashing forward into a low lunge, and a slow, heavy recovery.
     */
    public static final AnimationDefinition SLAM = AnimationDefinition.Builder.withLength(2.0F)
            .addAnimation("arm1", rotation(LINEAR, 0, 0, 0, 0, 0.45F, -110, 0, -6, 0.9F, -168, 0, -14, 1.0F, -172, 0, -15, 1.05F, -168, 0, -14,
                    1.15F, -48, 0, -8, 1.25F, -38, 0, -7, 1.6F, -40, 0, -6, 2.0F, 0, 0, 0))
            .addAnimation("arm2", rotation(LINEAR, 0, 0, 0, 0, 0.45F, -110, 0, 6, 0.9F, -168, 0, 14, 1.0F, -172, 0, 15, 1.05F, -168, 0, 14,
                    1.15F, -48, 0, 8, 1.25F, -38, 0, 7, 1.6F, -40, 0, 6, 2.0F, 0, 0, 0))
            .addAnimation("body", rotation(LINEAR, 0, 0, 0, 0, 0.9F, -14, 0, 0, 1.05F, -15, 0, 0, 1.15F, 30, 0, 0, 1.3F, 26, 0, 0, 1.6F, 24, 0, 0, 2.0F, 0, 0, 0))
            .addAnimation("body", position(SMOOTH, 0, 0, 0, 0, 0.9F, 0, 1.5F, 0, 1.05F, 0, 1.5F, 0, 1.15F, 0, -4, 0, 1.3F, 0, -3, 0, 1.6F, 0, -3, 0, 2.0F, 0, 0, 0))
            .addAnimation("head", rotation(SMOOTH, 0, 0, 0, 0, 0.9F, -28, 0, 0, 1.05F, -30, 0, 0, 1.15F, 18, 0, 0, 1.6F, 10, 0, 0, 2.0F, 0, 0, 0))
            .addAnimation("leg1", rotation(SMOOTH, 0, 0, 0, 0, 0.9F, 6, 0, 0, 1.15F, -28, 0, 0, 1.6F, -24, 0, 0, 2.0F, 0, 0, 0))
            .addAnimation("leg2", rotation(SMOOTH, 0, 0, 0, 0, 0.9F, -4, 0, 0, 1.15F, 18, 0, 0, 1.6F, 16, 0, 0, 2.0F, 0, 0, 0))
            .build();
}
