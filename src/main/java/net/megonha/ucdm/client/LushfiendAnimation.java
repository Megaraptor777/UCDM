package net.megonha.ucdm.client;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

/**
 * Lushfiend's animations. IDLE, WALK and ATTACK are converted from the animations stored in Recursos/Lushfiend.bbmodel
 * with the same axis mirroring as the geometry (rotation (-x, -y, z), position (-x, y, z)). RUN, HOLD, THROW and CAST
 * are hand-authored in Minecraft model space: negative xRot swings a limb forward (and up, for the arms); positive
 * body xRot leans the torso forward.
 */
public final class LushfiendAnimation {
    private LushfiendAnimation() { }

    private static final AnimationChannel.Interpolation SMOOTH = AnimationChannel.Interpolations.CATMULLROM;
    private static AnimationChannel rotation(float... timeXyz) {
        Keyframe[] frames = new Keyframe[timeXyz.length / 4];
        for (int i = 0; i < frames.length; i++)
            frames[i] = new Keyframe(timeXyz[i * 4], KeyframeAnimations.degreeVec(timeXyz[i * 4 + 1], timeXyz[i * 4 + 2], timeXyz[i * 4 + 3]), SMOOTH);
        return new AnimationChannel(AnimationChannel.Targets.ROTATION, frames);
    }
    private static AnimationChannel position(float... timeXyz) {
        Keyframe[] frames = new Keyframe[timeXyz.length / 4];
        for (int i = 0; i < frames.length; i++)
            frames[i] = new Keyframe(timeXyz[i * 4], KeyframeAnimations.posVec(timeXyz[i * 4 + 1], timeXyz[i * 4 + 2], timeXyz[i * 4 + 3]), SMOOTH);
        return new AnimationChannel(AnimationChannel.Targets.POSITION, frames);
    }

    /** From the .bbmodel: idle breathing. */
    public static final AnimationDefinition IDLE = AnimationDefinition.Builder.withLength(2.0F).looping()
			.addAnimation("head", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(5.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(2.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("head", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(1.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(2.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("body", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(1.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(2.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("arm1", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(2.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("arm1", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(1.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(2.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("arm2", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(2.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("arm2", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(1.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(2.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("leg2", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(2.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.build();

    /** From the .bbmodel: an unhurried walk. */
    public static final AnimationDefinition WALK = AnimationDefinition.Builder.withLength(1.0F).looping()
			.addAnimation("head", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(5.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("head", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, -1.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(1.0F, KeyframeAnimations.posVec(0.0F, 0.0F, -1.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("body", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("arm1", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(90.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(-20.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(90.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("arm2", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(-20.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(90.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(-20.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("leg1", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(-45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(-45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("leg2", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(-45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.build();

    /** From the .bbmodel: the melee strike. */
    public static final AnimationDefinition ATTACK = AnimationDefinition.Builder.withLength(0.75F)
			.addAnimation("head", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(-27.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.25F, KeyframeAnimations.degreeVec(-5.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(15.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("head", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 6.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.0417F, KeyframeAnimations.posVec(0.0F, 0.33F, -0.5F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.0833F, KeyframeAnimations.posVec(0.0F, -1.14F, -6.4F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.125F, KeyframeAnimations.posVec(0.0F, -4.35F, -10.55F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.1667F, KeyframeAnimations.posVec(0.0F, -9.23F, -14.03F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.2083F, KeyframeAnimations.posVec(0.0F, -15.62F, -15.51F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.25F, KeyframeAnimations.posVec(0.0F, -22.0F, -15.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.2917F, KeyframeAnimations.posVec(0.0F, -17.33F, -15.5F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.3333F, KeyframeAnimations.posVec(0.0F, -11.86F, -14.4F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.375F, KeyframeAnimations.posVec(0.0F, -7.89F, -11.8F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.4167F, KeyframeAnimations.posVec(0.0F, -4.26F, -8.87F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("body", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(-22.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.25F, KeyframeAnimations.degreeVec(95.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("body", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.25F, KeyframeAnimations.posVec(0.0F, 0.0F, 1.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("arm1", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(-175.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.25F, KeyframeAnimations.degreeVec(-20.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("arm1", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 3.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.0417F, KeyframeAnimations.posVec(0.0F, -1.83F, -0.17F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.0833F, KeyframeAnimations.posVec(0.0F, -0.66F, -2.14F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.125F, KeyframeAnimations.posVec(0.0F, -2.24F, -5.11F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.1667F, KeyframeAnimations.posVec(0.0F, -4.16F, -7.74F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.2083F, KeyframeAnimations.posVec(0.0F, -7.58F, -9.87F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.25F, KeyframeAnimations.posVec(0.0F, -11.0F, -10.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.2917F, KeyframeAnimations.posVec(0.0F, -8.17F, -9.33F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.3333F, KeyframeAnimations.posVec(0.0F, -5.54F, -8.46F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.375F, KeyframeAnimations.posVec(0.0F, -3.15F, -7.35F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.4167F, KeyframeAnimations.posVec(0.0F, -1.1F, -5.9F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("arm2", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(-175.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.25F, KeyframeAnimations.degreeVec(-20.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.addAnimation("arm2", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 3.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.0417F, KeyframeAnimations.posVec(0.0F, -1.83F, -0.17F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.0833F, KeyframeAnimations.posVec(0.0F, -0.66F, -2.14F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.125F, KeyframeAnimations.posVec(0.0F, -2.24F, -5.11F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.1667F, KeyframeAnimations.posVec(0.0F, -4.16F, -7.74F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.2083F, KeyframeAnimations.posVec(0.0F, -7.58F, -9.87F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.25F, KeyframeAnimations.posVec(0.0F, -11.0F, -10.0F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.2917F, KeyframeAnimations.posVec(0.0F, -8.17F, -9.33F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.3333F, KeyframeAnimations.posVec(0.0F, -5.54F, -8.46F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.375F, KeyframeAnimations.posVec(0.0F, -3.15F, -7.35F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.4167F, KeyframeAnimations.posVec(0.0F, -1.1F, -5.9F), AnimationChannel.Interpolations.LINEAR),
				new Keyframe(0.5F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.LINEAR)))
			.build();

    /** Aggressive run: long strides, arms pumping, torso pitched forward and the head held level, eyes on the prey. */
    public static final AnimationDefinition RUN = AnimationDefinition.Builder.withLength(0.5F).looping()
            .addAnimation("leg1", rotation(0, 45, 0, 0, 0.25F, -45, 0, 0, 0.5F, 45, 0, 0))
            .addAnimation("leg2", rotation(0, -45, 0, 0, 0.25F, 45, 0, 0, 0.5F, -45, 0, 0))
            .addAnimation("arm1", rotation(0, -40, 0, 6, 0.25F, 35, 0, 6, 0.5F, -40, 0, 6))
            .addAnimation("arm2", rotation(0, 35, 0, -6, 0.25F, -40, 0, -6, 0.5F, 35, 0, -6))
            .addAnimation("body", rotation(0, 14, 4, 0, 0.25F, 14, -4, 0, 0.5F, 14, 4, 0))
            .addAnimation("body", position(0, 0, 0, 0, 0.125F, 0, 0.8F, 0, 0.25F, 0, 0, 0, 0.375F, 0, 0.8F, 0, 0.5F, 0, 0, 0))
            .addAnimation("head", rotation(0, -12, 0, 0, 0.5F, -12, 0, 0))
            .build();

    /** Holding boulders overhead before a throw: both arms straight up, the body bracing under the weight. */
    public static final AnimationDefinition HOLD = AnimationDefinition.Builder.withLength(1.0F).looping()
            .addAnimation("arm1", rotation(0, -170, 0, -12, 0.5F, -166, 0, -14, 1, -170, 0, -12))
            .addAnimation("arm2", rotation(0, -170, 0, 12, 0.5F, -166, 0, 14, 1, -170, 0, 12))
            .addAnimation("body", rotation(0, -6, 0, 0, 0.5F, -8, 0, 0, 1, -6, 0, 0))
            .addAnimation("body", position(0, 0, -0.5F, 0, 0.5F, 0, -0.8F, 0, 1, 0, -0.5F, 0))
            .addAnimation("head", rotation(0, -15, 0, 0, 1, -15, 0, 0))
            .addAnimation("leg1", rotation(0, -12, 0, -4, 1, -12, 0, -4))
            .addAnimation("leg2", rotation(0, 12, 0, 4, 1, 12, 0, 4))
            .build();

    /** Throw: arms cocked back overhead, then hurled forward as the torso snaps down after the rock. */
    public static final AnimationDefinition THROW = AnimationDefinition.Builder.withLength(0.8F)
            .addAnimation("arm1", rotation(0, -170, 0, -12, 0.15F, -195, 0, -10, 0.35F, -45, 0, -6, 0.8F, 0, 0, 0))
            .addAnimation("arm2", rotation(0, -170, 0, 12, 0.15F, -195, 0, 10, 0.35F, -45, 0, 6, 0.8F, 0, 0, 0))
            .addAnimation("body", rotation(0, -6, 0, 0, 0.15F, -16, 0, 0, 0.35F, 22, 0, 0, 0.8F, 0, 0, 0))
            .addAnimation("head", rotation(0, -15, 0, 0, 0.15F, -20, 0, 0, 0.35F, 8, 0, 0, 0.8F, 0, 0, 0))
            .addAnimation("leg1", rotation(0, -12, 0, 0, 0.35F, -25, 0, 0, 0.8F, 0, 0, 0))
            .addAnimation("leg2", rotation(0, 12, 0, 0, 0.35F, 20, 0, 0, 0.8F, 0, 0, 0))
            .build();

    /**
     * Vine swing: the right arm (arm1) reaches straight up gripping the vine while the body swings beneath it like a
     * pendulum, the free arm thrown out for balance and both legs dangling and kicking through the arc.
     */
    public static final AnimationDefinition SWING = AnimationDefinition.Builder.withLength(0.75F).looping()
            .addAnimation("arm1", rotation(0, -175, 0, -6, 0.375F, -170, 0, -10, 0.75F, -175, 0, -6))
            .addAnimation("arm2", rotation(0, -55, 0, -25, 0.375F, -20, 0, -35, 0.75F, -55, 0, -25))
            .addAnimation("body", rotation(0, -10, 0, 6, 0.375F, 12, 0, 6, 0.75F, -10, 0, 6))
            .addAnimation("leg1", rotation(0, 25, 0, 0, 0.375F, -30, 0, 4, 0.75F, 25, 0, 0))
            .addAnimation("leg2", rotation(0, 35, 0, 0, 0.375F, -20, 0, -4, 0.75F, 35, 0, 0))
            .addAnimation("head", rotation(0, 8, 0, 0, 0.375F, -12, 0, 0, 0.75F, 8, 0, 0))
            .build();

    /** Skill channel: arms spread wide and raised, head thrown back, calling on the cave around it. */
    public static final AnimationDefinition CAST = AnimationDefinition.Builder.withLength(1.2F).looping()
            .addAnimation("arm1", rotation(0, -110, 0, 35, 0.3F, -116, 4, 40, 0.6F, -110, 0, 36, 0.9F, -118, -4, 42, 1.2F, -110, 0, 35))
            .addAnimation("arm2", rotation(0, -110, 0, -35, 0.3F, -116, -4, -40, 0.6F, -110, 0, -36, 0.9F, -118, 4, -42, 1.2F, -110, 0, -35))
            .addAnimation("head", rotation(0, -25, 0, 0, 0.6F, -30, 0, 0, 1.2F, -25, 0, 0))
            .addAnimation("body", rotation(0, -8, 0, 0, 0.6F, -10, 0, 0, 1.2F, -8, 0, 0))
            .build();
}
