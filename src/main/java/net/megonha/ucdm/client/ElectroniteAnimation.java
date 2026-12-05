package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.ElectroniteEntity;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

/**
 * Electronite's animations. IDLE, RUN and ATTACK are converted from Recursos/Electronite.bbmodel with the same axis
 * mirroring as the geometry (rotation (-x, -y, z), position (-x, y, z)). WALK and the skill poses are hand-authored in
 * Minecraft model space: negative xRot swings a limb forward (and up, for the arms); for arm1 (the right arm) a
 * positive zRot opens the arm outward and arm2 mirrors it. The arms and head are not children of the body, so whole-body
 * leans rotate the "electronite" root and vertical dips move the upper parts together.
 */
public final class ElectroniteAnimation {
    private ElectroniteAnimation() { }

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
    /** The same offset for the body, head and both arms, so the upper body dips or recoils as one piece. */
    private static AnimationDefinition.Builder upper(AnimationDefinition.Builder builder, float... timeXyz) {
        for (String part : new String[]{"body", "head", "arm1", "arm2"}) builder.addAnimation(part, position(timeXyz));
        return builder;
    }

    /** From the .bbmodel: idle breathing. */
    public static final AnimationDefinition IDLE = AnimationDefinition.Builder.withLength(2.0F).looping()
			.addAnimation("head", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(2.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("body", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(2.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("arm1", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, -2.5F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(2.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, -2.5F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("arm2", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 2.5F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(2.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 2.5F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("leg1", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(-2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(2.0F, KeyframeAnimations.degreeVec(-2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("leg1", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(2.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("leg2", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(2.0F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("leg2", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(2.0F, KeyframeAnimations.posVec(0.0F, -1.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.build();

    /** From the .bbmodel: the aggressive run, torso pitched forward and arms pumping. */
    public static final AnimationDefinition RUN = AnimationDefinition.Builder.withLength(1.0F).looping()
			.addAnimation("electronite", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(15.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(20.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(15.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("electronite", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 6.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("arm1", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(-45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("arm2", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(-45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(-45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("leg1", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(-45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(-45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("leg2", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(-45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(1.0F, KeyframeAnimations.degreeVec(45.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.build();

    /** From the .bbmodel: both fists hammering down. */
    public static final AnimationDefinition ATTACK = AnimationDefinition.Builder.withLength(0.75F)
			.addAnimation("electronite", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(10.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.25F, KeyframeAnimations.degreeVec(32.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("head", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.25F, KeyframeAnimations.degreeVec(22.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.75F, KeyframeAnimations.degreeVec(2.5F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("head", new AnimationChannel(AnimationChannel.Targets.POSITION,
				new Keyframe(0.0F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.25F, KeyframeAnimations.posVec(0.0F, -2.0F, -3.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.5F, KeyframeAnimations.posVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("body", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.25F, KeyframeAnimations.degreeVec(10.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.5F, KeyframeAnimations.degreeVec(0.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("arm1", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(-145.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.25F, KeyframeAnimations.degreeVec(30.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.addAnimation("arm2", new AnimationChannel(AnimationChannel.Targets.ROTATION,
				new Keyframe(0.0F, KeyframeAnimations.degreeVec(-145.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM),
				new Keyframe(0.25F, KeyframeAnimations.degreeVec(30.0F, 0.0F, 0.0F), AnimationChannel.Interpolations.CATMULLROM)))
			.build();

    /** Unhurried patrol: long, heavy steps with a gentle sway of the whole machine, much slower than the run. */
    public static final AnimationDefinition WALK = upper(AnimationDefinition.Builder.withLength(1.8F).looping()
            .addAnimation("leg1", rotation(0, 20, 0, 0, 0.45F, 0, 0, 0, 0.9F, -20, 0, 0, 1.35F, 0, 0, 0, 1.8F, 20, 0, 0))
            .addAnimation("leg2", rotation(0, -20, 0, 0, 0.45F, 0, 0, 0, 0.9F, 20, 0, 0, 1.35F, 0, 0, 0, 1.8F, -20, 0, 0))
            .addAnimation("arm1", rotation(0, -10, 0, 0, 0.9F, 10, 0, 0, 1.8F, -10, 0, 0))
            .addAnimation("arm2", rotation(0, 10, 0, 0, 0.9F, -10, 0, 0, 1.8F, 10, 0, 0))
            .addAnimation("electronite", rotation(0, 2, 3, 0, 0.9F, 2, -3, 0, 1.8F, 2, 3, 0))
            .addAnimation("head", rotation(0, 0, -2, 0, 0.9F, 0, 2, 0, 1.8F, 0, -2, 0)),
            0, 0, 0, 0, 0.45F, 0, -0.8F, 0, 0.9F, 0, 0, 0, 1.35F, 0, -0.8F, 0, 1.8F, 0, 0, 0).build();

    /** Brutal Discharge: both palms thrust at the target, the frame shuddering as lightning pours out of the hands. */
    static final AnimationDefinition DISCHARGE = upper(AnimationDefinition.Builder.withLength(0.5F).looping()
            .addAnimation("arm1", rotation(0, -85, -8, -12, 0.125F, -88, -6, -14, 0.25F, -84, -9, -11, 0.375F, -87, -7, -15, 0.5F, -85, -8, -12))
            .addAnimation("arm2", rotation(0, -85, 8, 12, 0.125F, -87, 6, 15, 0.25F, -84, 9, 11, 0.375F, -88, 7, 14, 0.5F, -85, 8, 12))
            .addAnimation("electronite", rotation(0, -4, 0, 0, 0.25F, -5, 0, 0, 0.5F, -4, 0, 0))
            .addAnimation("head", rotation(0, -6, 0, 0, 0.25F, -8, 0, 0, 0.5F, -6, 0, 0))
            .addAnimation("leg1", rotation(0, 0, 0, 5, 0.5F, 0, 0, 5))
            .addAnimation("leg2", rotation(0, 0, 0, -5, 0.5F, 0, 0, -5)),
            0, 0, 0, 0.6F, 0.125F, 0.15F, 0.1F, 0.7F, 0.25F, -0.1F, 0, 0.5F, 0.375F, 0.1F, -0.1F, 0.7F, 0.5F, 0, 0, 0.6F).build();

    /** Shoulder turrets firing: a braced stance, arms half raised, the upper body kicked back by the recoil. */
    static final AnimationDefinition TURRETS = upper(AnimationDefinition.Builder.withLength(0.3F).looping()
            .addAnimation("arm1", rotation(0, -25, 0, 15, 0.15F, -27, 0, 16, 0.3F, -25, 0, 15))
            .addAnimation("arm2", rotation(0, -25, 0, -15, 0.15F, -27, 0, -16, 0.3F, -25, 0, -15))
            .addAnimation("leg1", rotation(0, 0, 0, 6, 0.3F, 0, 0, 6))
            .addAnimation("leg2", rotation(0, 0, 0, -6, 0.3F, 0, 0, -6)),
            0, 0, 0, 0, 0.05F, 0, 0, 0.6F, 0.15F, 0, 0, 0.1F, 0.2F, 0, 0, 0.6F, 0.3F, 0, 0, 0).build();

    /** Armed arms: the real arms spread wide as if conducting the mechanical ones bursting out of the frame. */
    static final AnimationDefinition ARMS = AnimationDefinition.Builder.withLength(1.0F).looping()
            .addAnimation("arm1", rotation(0, -20, 0, 45, 0.5F, -24, 0, 50, 1, -20, 0, 45))
            .addAnimation("arm2", rotation(0, -20, 0, -45, 0.5F, -24, 0, -50, 1, -20, 0, -45))
            .addAnimation("electronite", rotation(0, 6, 0, 0, 0.5F, 7, 0, 0, 1, 6, 0, 0))
            .addAnimation("head", rotation(0, 8, 0, 0, 1, 8, 0, 0))
            .build();

    /** Ordnance: the left hand points the target out while the right one (THROW) pulls the charges off the back. */
    static final AnimationDefinition AIM = AnimationDefinition.Builder.withLength(1.0F).looping()
            .addAnimation("arm2", rotation(0, -70, 0, -10, 0.5F, -72, 0, -11, 1, -70, 0, -10))
            .addAnimation("electronite", rotation(0, -3, 8, 0, 1, -3, 8, 0))
            .build();

    /** One throw: the right arm reaches over the shoulder to the back, holds, and hurls forward (release at 0.42 s). */
    public static final AnimationDefinition THROW = AnimationDefinition.Builder.withLength(0.7F)
            .addAnimation("arm1", rotation(0, 0, 0, 0, 0.15F, -195, 0, -8, 0.3F, -205, 0, -8, 0.42F, -40, 0, 4, 0.7F, 0, 0, 0))
            .addAnimation("electronite", rotation(0, 0, 0, 0, 0.3F, -6, 0, 0, 0.42F, 8, 0, 0, 0.7F, 0, 0, 0))
            .build();

    /** Head laser: braced and steady so the crown turret holds its line, with a faint hum through the frame. */
    static final AnimationDefinition LASER = upper(AnimationDefinition.Builder.withLength(0.6F).looping()
            .addAnimation("arm1", rotation(0, -30, 0, 10, 0.3F, -32, 0, 11, 0.6F, -30, 0, 10))
            .addAnimation("arm2", rotation(0, -30, 0, -10, 0.3F, -32, 0, -11, 0.6F, -30, 0, -10))
            .addAnimation("leg1", rotation(0, 0, 0, 5, 0.6F, 0, 0, 5))
            .addAnimation("leg2", rotation(0, 0, 0, -5, 0.6F, 0, 0, -5)),
            0, 0, 0, 0, 0.15F, 0.08F, 0, 0, 0.3F, 0, 0.08F, 0, 0.45F, -0.08F, 0, 0, 0.6F, 0, 0, 0).build();

    /** Missiles: hunched forward to open the launchers on its back, arms swept back and head raised to the sky. */
    static final AnimationDefinition MISSILES = AnimationDefinition.Builder.withLength(0.6F).looping()
            .addAnimation("electronite", rotation(0, 12, 0, 0, 0.3F, 13, 0, 0, 0.6F, 12, 0, 0))
            .addAnimation("arm1", rotation(0, 25, 0, 20, 0.3F, 27, 0, 22, 0.6F, 25, 0, 20))
            .addAnimation("arm2", rotation(0, 25, 0, -20, 0.3F, 27, 0, -22, 0.6F, 25, 0, -20))
            .addAnimation("head", rotation(0, -22, 0, 0, 0.6F, -22, 0, 0))
            .build();

    /** Taser: arms thrown back and the chest pushed out toward the target, pulsing as the charge leaves it. */
    static final AnimationDefinition TASER = upper(AnimationDefinition.Builder.withLength(1.0F).looping()
            .addAnimation("arm1", rotation(0, 35, 0, 25, 0.5F, 40, 0, 30, 1, 35, 0, 25))
            .addAnimation("arm2", rotation(0, 35, 0, -25, 0.5F, 40, 0, -30, 1, 35, 0, -25))
            .addAnimation("electronite", rotation(0, -8, 0, 0, 0.5F, -10, 0, 0, 1, -8, 0, 0))
            .addAnimation("head", rotation(0, -10, 0, 0, 1, -10, 0, 0)),
            0, 0, 0, 0, 0.5F, 0, 0, -0.8F, 1, 0, 0, 0).build();

    /** Refrigerator held overhead in both hands, the frame straining under it. */
    static final AnimationDefinition FRIDGE_HOLD = upper(AnimationDefinition.Builder.withLength(1.0F).looping()
            .addAnimation("arm1", rotation(0, -170, 0, -5, 0.5F, -166, 0, -6, 1, -170, 0, -5))
            .addAnimation("arm2", rotation(0, -170, 0, 5, 0.5F, -166, 0, 6, 1, -170, 0, 5))
            .addAnimation("head", rotation(0, -15, 0, 0, 1, -15, 0, 0))
            .addAnimation("leg1", rotation(0, -8, 0, 5, 1, -8, 0, 5))
            .addAnimation("leg2", rotation(0, 8, 0, -5, 1, 8, 0, -5)),
            0, 0, -0.4F, 0, 0.5F, 0, -0.9F, 0, 1, 0, -0.4F, 0).build();

    /** The refrigerator throw: cocked back over the head, then hurled forward as the torso follows through. */
    public static final AnimationDefinition FRIDGE_THROW = AnimationDefinition.Builder.withLength(0.6F)
            .addAnimation("arm1", rotation(0, -170, 0, -5, 0.15F, -195, 0, -5, 0.33F, -40, 0, 3, 0.6F, 0, 0, 0))
            .addAnimation("arm2", rotation(0, -170, 0, 5, 0.15F, -195, 0, 5, 0.33F, -40, 0, -3, 0.6F, 0, 0, 0))
            .addAnimation("electronite", rotation(0, 0, 0, 0, 0.15F, -8, 0, 0, 0.33F, 14, 0, 0, 0.6F, 0, 0, 0))
            .build();

    /** Electromagnetic Pulse: arms cross over the chest gathering charge, then fling wide as the pulse bursts at 1.25 s. */
    static final AnimationDefinition EMP = upper(AnimationDefinition.Builder.withLength(1.5F)
            .addAnimation("arm1", rotation(0, 0, 0, 0, 0.6F, -70, 0, -40, 0.9F, -72, 0, -43, 1.15F, -70, 0, -41, 1.3F, -100, 0, 70, 1.5F, -96, 0, 66))
            .addAnimation("arm2", rotation(0, 0, 0, 0, 0.6F, -70, 0, 40, 0.9F, -72, 0, 43, 1.15F, -70, 0, 41, 1.3F, -100, 0, -70, 1.5F, -96, 0, -66))
            .addAnimation("head", rotation(0, 0, 0, 0, 0.6F, 15, 0, 0, 1.15F, 16, 0, 0, 1.3F, -20, 0, 0, 1.5F, -18, 0, 0)),
            0, 0, 0, 0, 0.6F, 0, -2, 0, 1.15F, 0, -2.2F, 0, 1.3F, 0, 1, 0, 1.5F, 0, 0.6F, 0).build();

    /** Recharging: arms lowered and open, palms to the ground, head thrown back, the whole frame buzzing. */
    static final AnimationDefinition CHARGE = upper(AnimationDefinition.Builder.withLength(1.0F).looping()
            .addAnimation("arm1", rotation(0, 5, 0, 25, 0.5F, 3, 0, 28, 1, 5, 0, 25))
            .addAnimation("arm2", rotation(0, 5, 0, -25, 0.5F, 3, 0, -28, 1, 5, 0, -25))
            .addAnimation("head", rotation(0, -25, 0, 0, 0.5F, -28, 0, 0, 1, -25, 0, 0))
            .addAnimation("electronite", rotation(0, -4, 0, 0, 1, -4, 0, 0)),
            0, 0, 0, 0, 0.1F, 0.25F, 0.15F, 0, 0.2F, -0.2F, 0, 0.15F, 0.3F, 0.2F, -0.15F, 0, 0.4F, -0.25F, 0.1F, -0.1F,
            0.5F, 0, 0.2F, 0, 0.6F, 0.25F, -0.1F, 0.1F, 0.7F, -0.2F, 0.15F, 0, 0.8F, 0.2F, 0, -0.15F, 0.9F, -0.25F, -0.1F, 0, 1, 0, 0, 0).build();

    /** Directed Leap, wind-up (0.6 s, then held): a deep crouch, arms swung back, torso pitched at the target. */
    static final AnimationDefinition LEAP_CROUCH = upper(AnimationDefinition.Builder.withLength(0.6F)
            .addAnimation("arm1", rotation(0, 0, 0, 0, 0.45F, 45, 0, 22, 0.6F, 48, 0, 24))
            .addAnimation("arm2", rotation(0, 0, 0, 0, 0.45F, 45, 0, -22, 0.6F, 48, 0, -24))
            .addAnimation("electronite", rotation(0, 0, 0, 0, 0.45F, 12, 0, 0, 0.6F, 14, 0, 0))
            .addAnimation("head", rotation(0, 0, 0, 0, 0.6F, 8, 0, 0))
            .addAnimation("leg1", rotation(0, 0, 0, 0, 0.45F, -18, 0, 6, 0.6F, -20, 0, 6))
            .addAnimation("leg2", rotation(0, 0, 0, 0, 0.45F, -18, 0, -6, 0.6F, -20, 0, -6)),
            0, 0, 0, 0, 0.45F, 0, -3, 0, 0.6F, 0, -3.4F, 0).build();

    /** Directed Leap, airborne: arms thrown forward and up, legs tucked, the frame leaning into the flight. */
    public static final AnimationDefinition LEAP_AIR = AnimationDefinition.Builder.withLength(0.6F).looping()
            .addAnimation("arm1", rotation(0, -140, 0, 25, 0.3F, -146, 0, 28, 0.6F, -140, 0, 25))
            .addAnimation("arm2", rotation(0, -140, 0, -25, 0.3F, -146, 0, -28, 0.6F, -140, 0, -25))
            .addAnimation("leg1", rotation(0, -35, 0, 4, 0.3F, -40, 0, 4, 0.6F, -35, 0, 4))
            .addAnimation("leg2", rotation(0, -30, 0, -4, 0.3F, -36, 0, -4, 0.6F, -30, 0, -4))
            .addAnimation("electronite", rotation(0, 15, 0, 0, 0.3F, 17, 0, 0, 0.6F, 15, 0, 0))
            .addAnimation("head", rotation(0, -10, 0, 0, 0.6F, -10, 0, 0))
            .build();

    /** Directed Leap, landing: both fists slam the ground as the body absorbs the impact, then it straightens up. */
    public static final AnimationDefinition LEAP_LAND = upper(AnimationDefinition.Builder.withLength(0.8F)
            .addAnimation("arm1", rotation(0, -150, 0, 20, 0.12F, 20, 0, 12, 0.4F, 15, 0, 10, 0.8F, 0, 0, 0))
            .addAnimation("arm2", rotation(0, -150, 0, -20, 0.12F, 20, 0, -12, 0.4F, 15, 0, -10, 0.8F, 0, 0, 0))
            .addAnimation("electronite", rotation(0, 15, 0, 0, 0.12F, 20, 0, 0, 0.4F, 10, 0, 0, 0.8F, 0, 0, 0))
            .addAnimation("head", rotation(0, -10, 0, 0, 0.12F, 12, 0, 0, 0.8F, 0, 0, 0)),
            0, 0, 0, 0, 0.12F, 0, -4, 0, 0.4F, 0, -2.5F, 0, 0.8F, 0, 0, 0).build();

    /** Skill poses indexed by ElectroniteEntity's ability ids (Sem Freio replays the run, faster). */
    public static final AnimationDefinition[] CAST = new AnimationDefinition[ElectroniteEntity.ABILITY_COUNT];
    static {
        CAST[ElectroniteEntity.DISCHARGE] = DISCHARGE; CAST[ElectroniteEntity.TURRETS] = TURRETS; CAST[ElectroniteEntity.ARMS] = ARMS;
        CAST[ElectroniteEntity.ORDNANCE] = AIM; CAST[ElectroniteEntity.LASER] = LASER; CAST[ElectroniteEntity.MISSILES] = MISSILES;
        CAST[ElectroniteEntity.TASER] = TASER; CAST[ElectroniteEntity.SHOCK] = AIM; CAST[ElectroniteEntity.FRIDGE] = FRIDGE_HOLD;
        CAST[ElectroniteEntity.NO_BRAKES] = RUN; CAST[ElectroniteEntity.EMP] = EMP; CAST[ElectroniteEntity.CHARGE] = CHARGE;
        CAST[ElectroniteEntity.LEAP] = LEAP_CROUCH;
    }
}
