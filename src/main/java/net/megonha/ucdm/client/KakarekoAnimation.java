package net.megonha.ucdm.client;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

/**
 * Hand-authored keyframes for KakarekoModel, in Minecraft model space: negative xRot swings a hanging limb forward,
 * positive zRot spreads arm1 (model -x) outward and negative zRot spreads arm2. posVec takes +y as up.
 * Legs move in diagonal pairs when walking (leg1+leg4, leg2+leg3) and in front/back pairs when galloping.
 */
public final class KakarekoAnimation {
    private KakarekoAnimation() { }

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

    /** Slow breathing: the torso rises and falls, the head sways and the arms drift outward. */
    public static final AnimationDefinition IDLE = AnimationDefinition.Builder.withLength(2.0F).looping()
            .addAnimation("body", rotation(SMOOTH, 0, 0, 0, 0, 1, 2, 0, 0, 2, 0, 0, 0))
            .addAnimation("body", position(SMOOTH, 0, 0, 0, 0, 1, 0, -0.5F, 0, 2, 0, 0, 0))
            .addAnimation("head", rotation(SMOOTH, 0, 0, 0, 0, 0.5F, -3, 6, 0, 1, -4, 0, 0, 1.5F, -3, -6, 0, 2, 0, 0, 0))
            .addAnimation("arm1", rotation(SMOOTH, 0, 0, 0, 3, 1, -6, 0, 6, 2, 0, 0, 3))
            .addAnimation("arm2", rotation(SMOOTH, 0, 0, 0, -3, 1, -6, 0, -6, 2, 0, 0, -3))
            .build();

    /** Diagonal walking gait with a light bob on each step. */
    public static final AnimationDefinition WALK = AnimationDefinition.Builder.withLength(1.0F).looping()
            .addAnimation("leg1", rotation(SMOOTH, 0, 25, 0, 0, 0.5F, -25, 0, 0, 1, 25, 0, 0))
            .addAnimation("leg4", rotation(SMOOTH, 0, 25, 0, 0, 0.5F, -25, 0, 0, 1, 25, 0, 0))
            .addAnimation("leg2", rotation(SMOOTH, 0, -25, 0, 0, 0.5F, 25, 0, 0, 1, -25, 0, 0))
            .addAnimation("leg3", rotation(SMOOTH, 0, -25, 0, 0, 0.5F, 25, 0, 0, 1, -25, 0, 0))
            .addAnimation("arm1", rotation(SMOOTH, 0, -15, 0, 4, 0.5F, 15, 0, 4, 1, -15, 0, 4))
            .addAnimation("arm2", rotation(SMOOTH, 0, 15, 0, -4, 0.5F, -15, 0, -4, 1, 15, 0, -4))
            .addAnimation("body", position(SMOOTH, 0, 0, 0, 0, 0.25F, 0, -0.6F, 0, 0.5F, 0, 0, 0, 0.75F, 0, -0.6F, 0, 1, 0, 0, 0))
            .addAnimation("head", rotation(SMOOTH, 0, 0, 0, 0, 0.25F, 3, 0, 0, 0.5F, 0, 0, 0, 0.75F, 3, 0, 0, 1, 0, 0, 0))
            .build();

    /** Gallop: front and back leg pairs alternate, the torso rocks and the arms pump. */
    public static final AnimationDefinition RUN = AnimationDefinition.Builder.withLength(0.5F).looping()
            .addAnimation("leg1", rotation(SMOOTH, 0, 40, 0, 0, 0.25F, -40, 0, 0, 0.5F, 40, 0, 0))
            .addAnimation("leg2", rotation(SMOOTH, 0, 40, 0, 0, 0.25F, -40, 0, 0, 0.5F, 40, 0, 0))
            .addAnimation("leg3", rotation(SMOOTH, 0, -40, 0, 0, 0.25F, 40, 0, 0, 0.5F, -40, 0, 0))
            .addAnimation("leg4", rotation(SMOOTH, 0, -40, 0, 0, 0.25F, 40, 0, 0, 0.5F, -40, 0, 0))
            .addAnimation("body", rotation(SMOOTH, 0, -6, 0, 0, 0.25F, 6, 0, 0, 0.5F, -6, 0, 0))
            .addAnimation("body", position(SMOOTH, 0, 0, 0, 0, 0.125F, 0, 1, 0, 0.25F, 0, 0, 0, 0.375F, 0, 1, 0, 0.5F, 0, 0, 0))
            .addAnimation("arm1", rotation(SMOOTH, 0, -40, 0, 8, 0.25F, 10, 0, 8, 0.5F, -40, 0, 8))
            .addAnimation("arm2", rotation(SMOOTH, 0, -40, 0, -8, 0.25F, 10, 0, -8, 0.5F, -40, 0, -8))
            .addAnimation("head", rotation(SMOOTH, 0, 6, 0, 0, 0.25F, -4, 0, 0, 0.5F, 6, 0, 0))
            .build();

    /** Rears back raising both arms, then lunges and slams them down. */
    public static final AnimationDefinition ATTACK = AnimationDefinition.Builder.withLength(0.8F)
            .addAnimation("arm1", rotation(LINEAR, 0, 0, 0, 0, 0.25F, -130, 0, 15, 0.4F, 30, 0, 5, 0.8F, 0, 0, 0))
            .addAnimation("arm2", rotation(LINEAR, 0, 0, 0, 0, 0.25F, -130, 0, -15, 0.4F, 30, 0, -5, 0.8F, 0, 0, 0))
            .addAnimation("body", rotation(LINEAR, 0, 0, 0, 0, 0.25F, -10, 0, 0, 0.4F, 15, 0, 0, 0.8F, 0, 0, 0))
            .addAnimation("body", position(LINEAR, 0, 0, 0, 0, 0.25F, 0, 0, 2, 0.4F, 0, 0, -3, 0.8F, 0, 0, 0))
            .addAnimation("head", rotation(LINEAR, 0, 0, 0, 0, 0.25F, -15, 0, 0, 0.4F, 20, 0, 0, 0.8F, 0, 0, 0))
            .addAnimation("leg1", rotation(LINEAR, 0, 0, 0, 0, 0.25F, -20, 0, 0, 0.4F, 10, 0, 0, 0.8F, 0, 0, 0))
            .addAnimation("leg2", rotation(LINEAR, 0, 0, 0, 0, 0.25F, -20, 0, 0, 0.4F, 10, 0, 0, 0.8F, 0, 0, 0))
            .build();

    /** Skill channel: arms spread high, torso leans back, head tilted up, all trembling. */
    public static final AnimationDefinition CAST = AnimationDefinition.Builder.withLength(1.5F).looping()
            .addAnimation("arm1", rotation(SMOOTH, 0, -70, 0, 35, 0.375F, -78, 4, 42, 0.75F, -72, 0, 38, 1.125F, -80, -4, 45, 1.5F, -70, 0, 35))
            .addAnimation("arm2", rotation(SMOOTH, 0, -70, 0, -35, 0.375F, -78, -4, -42, 0.75F, -72, 0, -38, 1.125F, -80, 4, -45, 1.5F, -70, 0, -35))
            .addAnimation("body", rotation(SMOOTH, 0, -8, 0, 0, 0.75F, -11, 0, 0, 1.5F, -8, 0, 0))
            .addAnimation("body", position(SMOOTH, 0, 0, 1, 0, 0.75F, 0, 1.5F, 0, 1.5F, 0, 1, 0))
            .addAnimation("head", rotation(SMOOTH, 0, -18, 0, 0, 0.375F, -22, 3, 0, 0.75F, -18, 0, 0, 1.125F, -22, -3, 0, 1.5F, -18, 0, 0))
            .build();
}
