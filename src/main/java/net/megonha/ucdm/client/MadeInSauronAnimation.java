package net.megonha.ucdm.client;

import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

/**
 * Made In Sauron's animations, hand-authored in Minecraft model space for the regrouped skeleton (body > neck > head,
 * body > tail1 > tail2 > tail3 > tail4, body > front legs "arm1"/"arm2"; hind legs on the root). It walks on all fours.
 * Positive body/neck xRot pitches forward and down (negative rears the front up), negative head xRot raises the snout
 * and negative leg xRot swings a leg forward. Every channel is smooth
 * (Catmull-Rom) and the tail always follows a beat behind, so movement ripples down its length. Each skill has its
 * own animation, timed to the server: the firing frame of each is noted in its comment.
 */
public final class MadeInSauronAnimation {
    private MadeInSauronAnimation() { }

    private static final AnimationChannel.Interpolation SMOOTH = AnimationChannel.Interpolations.CATMULLROM;
    private static AnimationChannel rot(float... timeXyz) {
        Keyframe[] frames = new Keyframe[timeXyz.length / 4];
        for (int i = 0; i < frames.length; i++)
            frames[i] = new Keyframe(timeXyz[i * 4], KeyframeAnimations.degreeVec(timeXyz[i * 4 + 1], timeXyz[i * 4 + 2], timeXyz[i * 4 + 3]), SMOOTH);
        return new AnimationChannel(AnimationChannel.Targets.ROTATION, frames);
    }
    private static AnimationChannel pos(float... timeXyz) {
        Keyframe[] frames = new Keyframe[timeXyz.length / 4];
        for (int i = 0; i < frames.length; i++)
            frames[i] = new Keyframe(timeXyz[i * 4], KeyframeAnimations.posVec(timeXyz[i * 4 + 1], timeXyz[i * 4 + 2], timeXyz[i * 4 + 3]), SMOOTH);
        return new AnimationChannel(AnimationChannel.Targets.POSITION, frames);
    }
    /** A tail wave: each segment repeats {@code keys} (time, x, y, z per key) scaled up toward the tip and delayed. */
    private static AnimationDefinition.Builder tail(AnimationDefinition.Builder builder, float length, float lag, float... keys) {
        for (int s = 0; s < 4; s++) {
            float gain = 1 + s * 0.35F, delay = lag * s;
            float[] k = new float[keys.length];
            for (int i = 0; i < keys.length; i += 4) {
                k[i] = Math.min(length, keys[i] + delay); k[i + 1] = keys[i + 1] * gain; k[i + 2] = keys[i + 2] * gain; k[i + 3] = keys[i + 3] * gain;
            }
            builder.addAnimation("tail" + (s + 1), rot(k));
        }
        return builder;
    }

    // Made In Sauron is a QUADRUPED: arm1/arm2 are its front legs (right/left), hanging from the chest down to the
    // ground, and leg1/leg2 its hind legs (right/left). Walking moves diagonal pairs together (right front + left
    // hind), the run is a gallop, and the big skills rear the front half up onto the hind legs.

    /** Idle: slow breaths heaving the chest, weight shifting between the front paws, head scanning, tail swaying. */
    public static final AnimationDefinition IDLE = tail(AnimationDefinition.Builder.withLength(3.0F).looping()
            .addAnimation("body", rot(0, 0, 0, 0, 1.5F, -1.5F, 0, 1, 3, 0, 0, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 1.5F, 0, 0.3F, 0, 3, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 1.5F, 1.5F, 0, 0, 3, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 1.5F, 1.5F, 0, 0, 3, 0, 0, 0))
            .addAnimation("neck", rot(0, 0, 0, 0, 0.75F, 2, 6, 0, 1.5F, 3, 0, 0, 2.25F, 2, -6, 0, 3, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.75F, -3, 8, 0, 1.5F, -4, 0, 0, 2.25F, -3, -8, 0, 3, 0, 0, 0)),
            3.0F, 0.2F, 0, 0, 4, 0, 0.75F, 1, 0, 0, 1.5F, 0, -4, 0, 2.25F, 1, 0, 0, 3, 0, 4, 0).build();

    /** Walk: a heavy diagonal gait (right front with left hind), the body rolling and yawing over each step. */
    public static final AnimationDefinition WALK = tail(AnimationDefinition.Builder.withLength(1.2F).looping()
            .addAnimation("arm1", rot(0, -20, 0, 0, 0.3F, 0, 0, 0, 0.6F, 18, 0, 0, 0.9F, 2, 0, 0, 1.2F, -20, 0, 0))
            .addAnimation("leg2", rot(0, -20, 0, 0, 0.3F, 0, 0, 0, 0.6F, 18, 0, 0, 0.9F, 2, 0, 0, 1.2F, -20, 0, 0))
            .addAnimation("arm2", rot(0, 18, 0, 0, 0.3F, 2, 0, 0, 0.6F, -20, 0, 0, 0.9F, 0, 0, 0, 1.2F, 18, 0, 0))
            .addAnimation("leg1", rot(0, 18, 0, 0, 0.3F, 2, 0, 0, 0.6F, -20, 0, 0, 0.9F, 0, 0, 0, 1.2F, 18, 0, 0))
            .addAnimation("body", rot(0, 0, 3, 2, 0.6F, 0, -3, -2, 1.2F, 0, 3, 2))
            .addAnimation("body", pos(0, 0, 0, 0, 0.3F, 0, -0.5F, 0, 0.6F, 0, 0, 0, 0.9F, 0, -0.5F, 0, 1.2F, 0, 0, 0))
            .addAnimation("neck", rot(0, 0, -4, 0, 0.6F, 0, 4, 0, 1.2F, 0, -4, 0))
            .addAnimation("head", rot(0, 1, 0, 0, 0.3F, -2, 0, 0, 0.6F, 1, 0, 0, 0.9F, -2, 0, 0, 1.2F, 1, 0, 0)),
            1.2F, 0.1F, 0, 0, -6, 0, 0.6F, 0, 6, 0, 1.2F, 0, -6, 0).build();

    /** Run: a gallop, front legs together and hind legs together half a beat apart, the spine rocking between them. */
    public static final AnimationDefinition RUN = tail(AnimationDefinition.Builder.withLength(0.6F).looping()
            .addAnimation("arm1", rot(0, -38, 0, 0, 0.3F, 32, 0, 0, 0.6F, -38, 0, 0))
            .addAnimation("arm2", rot(0, -32, 0, 0, 0.05F, -38, 0, 0, 0.35F, 32, 0, 0, 0.6F, -32, 0, 0))
            .addAnimation("leg1", rot(0, 32, 0, 0, 0.3F, -38, 0, 0, 0.6F, 32, 0, 0))
            .addAnimation("leg2", rot(0, 28, 0, 0, 0.05F, 32, 0, 0, 0.35F, -38, 0, 0, 0.6F, 28, 0, 0))
            .addAnimation("body", rot(0, -5, 0, 0, 0.3F, 7, 0, 0, 0.6F, -5, 0, 0))
            .addAnimation("body", pos(0, 0, 0.6F, 0, 0.15F, 0, 1.2F, 0, 0.3F, 0, 0, 0, 0.45F, 0, 0.8F, 0, 0.6F, 0, 0.6F, 0))
            .addAnimation("neck", rot(0, -4, 0, 0, 0.3F, -12, 0, 0, 0.6F, -4, 0, 0))
            .addAnimation("head", rot(0, 2, 0, 0, 0.3F, -6, 0, 0, 0.6F, 2, 0, 0)),
            0.6F, 0.05F, 0, -6, -3, 0, 0.3F, 4, 3, 0, 0.6F, -6, -3, 0).build();

    /** Melee: rears a little, lifts the right forepaw and slams it down as the jaws lunge in. */
    public static final AnimationDefinition ATTACK = tail(AnimationDefinition.Builder.withLength(1.0F)
            .addAnimation("body", rot(0, 0, 0, 0, 0.2F, -10, 0, 0, 0.4F, 9, 0, 0, 0.6F, 5, 0, 0, 1, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.2F, -60, 0, 6, 0.4F, 18, 0, 0, 0.6F, 8, 0, 0, 1, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.2F, -22, 0, 0, 0.4F, 10, 0, 0, 1, 0, 0, 0))
            .addAnimation("neck", rot(0, 0, 0, 0, 0.2F, -18, 0, 0, 0.4F, 26, 0, 0, 0.6F, 15, 0, 0, 1, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.2F, -28, 0, 0, 0.4F, 18, 0, 0, 0.6F, 8, 0, 0, 1, 0, 0, 0)),
            1.0F, 0.06F, 0, 0, 0, 0, 0.2F, -10, 0, 0, 0.4F, 10, 0, 0, 1, 0, 0, 0).build();

    /** Flamethrower (fire from 1.0 s to 3.0 s): rears the chest and inhales, then braces wide and sweeps the fire. */
    static final AnimationDefinition FLAME = tail(AnimationDefinition.Builder.withLength(3.25F)
            .addAnimation("body", rot(0, 0, 0, 0, 0.8F, -12, 0, 0, 1.05F, 6, 0, 0, 2.95F, 6, 0, 0, 3.25F, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.8F, -14, 0, 0, 1.05F, -16, 0, 12, 2.95F, -16, 0, 12, 3.25F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.8F, -14, 0, 0, 1.05F, -16, 0, -12, 2.95F, -16, 0, -12, 3.25F, 0, 0, 0))
            .addAnimation("leg1", rot(0, 0, 0, 0, 1.05F, 8, 0, 6, 2.95F, 8, 0, 6, 3.25F, 0, 0, 0))
            .addAnimation("leg2", rot(0, 0, 0, 0, 1.05F, 8, 0, -6, 2.95F, 8, 0, -6, 3.25F, 0, 0, 0))
            .addAnimation("neck", rot(0, 0, 0, 0, 0.8F, -26, 0, 0, 1.05F, 16, 0, 0, 1.5F, 14, 12, 0, 2, 16, -12, 0, 2.5F, 14, 12, 0, 2.95F, 16, 0, 0, 3.25F, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.8F, -32, 0, 0, 1.05F, 4, 0, 0, 1.5F, 3, 10, 0, 2, 4, -10, 0, 2.5F, 3, 10, 0, 2.95F, 4, 0, 0, 3.25F, 0, 0, 0)),
            3.25F, 0.08F, 0, 0, 0, 0, 0.8F, -12, 0, 0, 1.05F, 8, 0, 0, 1.75F, 6, 8, 0, 2.5F, 6, -8, 0, 3.25F, 0, 0, 0).build();

    /** Fireball salvo (fired at 1.25 s): coils the neck back and up, forepaws braced, then snaps forward to spit. */
    static final AnimationDefinition FIREBALLS = tail(AnimationDefinition.Builder.withLength(2.0F)
            .addAnimation("body", rot(0, 0, 0, 0, 1.0F, -8, 0, 0, 1.25F, 9, 0, 0, 1.5F, 5, 0, 0, 2, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 1.0F, -14, 0, 4, 1.25F, 14, 0, 4, 2, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 1.0F, -14, 0, -4, 1.25F, 14, 0, -4, 2, 0, 0, 0))
            .addAnimation("neck", rot(0, 0, 0, 0, 1.0F, -30, 0, 0, 1.15F, -32, 0, 0, 1.25F, 30, 0, 0, 1.5F, 18, 0, 0, 2, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 1.0F, -38, 0, 0, 1.25F, 14, 0, 0, 1.5F, 6, 0, 0, 2, 0, 0, 0)),
            2.0F, 0.07F, 0, 0, 0, 0, 1.0F, -14, 0, 0, 1.25F, 12, 0, 0, 2, 0, 0, 0).build();

    /** Quake (stomp at 2.0 s): rears up onto the hind legs pawing the air, then crashes both forepaws into the ground. */
    static final AnimationDefinition QUAKE = tail(AnimationDefinition.Builder.withLength(2.5F)
            .addAnimation("body", rot(0, 0, 0, 0, 1.6F, -38, 0, 0, 1.85F, -41, 0, 0, 2.0F, 12, 0, 0, 2.25F, 9, 0, 0, 2.5F, 0, 0, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 2.0F, 0, -1, 0, 2.5F, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.9F, -60, 0, 10, 1.3F, -40, 0, 10, 1.6F, -75, 0, 10, 1.85F, -80, 0, 10, 2.0F, 12, 0, 6, 2.5F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.9F, -40, 0, -10, 1.3F, -65, 0, -10, 1.6F, -70, 0, -10, 1.85F, -80, 0, -10, 2.0F, 12, 0, -6, 2.5F, 0, 0, 0))
            .addAnimation("leg1", rot(0, 0, 0, 0, 1.6F, -10, 0, 4, 2.0F, 6, 0, 0, 2.5F, 0, 0, 0))
            .addAnimation("leg2", rot(0, 0, 0, 0, 1.6F, -10, 0, -4, 2.0F, 6, 0, 0, 2.5F, 0, 0, 0))
            .addAnimation("neck", rot(0, 0, 0, 0, 1.6F, -14, 0, 0, 2.0F, 20, 0, 0, 2.5F, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 1.6F, -26, 0, 0, 2.0F, 16, 0, 0, 2.5F, 0, 0, 0)),
            2.5F, 0.06F, 0, 0, 0, 0, 1.6F, 20, 0, 0, 2.0F, -12, 0, 0, 2.5F, 0, 0, 0).build();

    /** Gravity Pull (at 1.0 s): digs the forepaws in and leans back, then wrenches its whole body backward. */
    static final AnimationDefinition PULL = tail(AnimationDefinition.Builder.withLength(2.0F)
            .addAnimation("body", rot(0, 0, 0, 0, 0.9F, -8, 0, 0, 1.1F, -18, 0, 0, 1.4F, -15, 0, 0, 2, 0, 0, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 0.9F, 0, 0, 1, 1.1F, 0, 0, 2, 1.4F, 0, 0, 1.5F, 2, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.9F, -32, 0, 8, 1.1F, -22, 0, 8, 2, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.9F, -32, 0, -8, 1.1F, -22, 0, -8, 2, 0, 0, 0))
            .addAnimation("leg1", rot(0, 0, 0, 0, 0.9F, -16, 0, 0, 1.1F, -22, 0, 0, 2, 0, 0, 0))
            .addAnimation("leg2", rot(0, 0, 0, 0, 0.9F, -16, 0, 0, 1.1F, -22, 0, 0, 2, 0, 0, 0))
            .addAnimation("neck", rot(0, 0, 0, 0, 0.9F, -16, 0, 0, 1.1F, -32, 0, 0, 1.4F, -26, 0, 0, 2, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.9F, -14, 0, 0, 1.1F, -26, 0, 0, 1.4F, -20, 0, 0, 2, 0, 0, 0)),
            2.0F, 0.07F, 0, 0, 0, 0, 0.9F, 6, 0, 0, 1.1F, -12, 0, 0, 2, 0, 0, 0).build();

    /** Gravity Push (at 1.0 s): crouches low with legs coiled, then lunges forward with forepaws thrust and a roar. */
    static final AnimationDefinition PUSH = tail(AnimationDefinition.Builder.withLength(2.0F)
            .addAnimation("body", rot(0, 0, 0, 0, 0.9F, 12, 0, 0, 1.05F, -6, 0, 0, 1.35F, -4, 0, 0, 2, 0, 0, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 0.9F, 0, -1, 1, 1.05F, 0, 0.3F, -1.5F, 1.35F, 0, 0, -1, 2, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.9F, 22, 0, 4, 1.05F, -38, 0, 4, 1.35F, -30, 0, 4, 2, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.9F, 22, 0, -4, 1.05F, -38, 0, -4, 1.35F, -30, 0, -4, 2, 0, 0, 0))
            .addAnimation("leg1", rot(0, 0, 0, 0, 0.9F, -18, 0, 0, 1.05F, 24, 0, 0, 2, 0, 0, 0))
            .addAnimation("leg2", rot(0, 0, 0, 0, 0.9F, -18, 0, 0, 1.05F, 24, 0, 0, 2, 0, 0, 0))
            .addAnimation("neck", rot(0, 0, 0, 0, 0.9F, 16, 0, 0, 1.05F, -8, 0, 0, 1.35F, -4, 0, 0, 2, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.9F, 10, 0, 0, 1.05F, -26, 0, 0, 1.35F, -20, 0, 0, 2, 0, 0, 0)),
            2.0F, 0.07F, 0, 0, 0, 0, 0.9F, 10, 0, 0, 1.05F, -8, 0, 0, 2, 0, 0, 0).build();

    /** Thunder (strikes at 1.5 s): rears up roaring at the sky, forepaws raised, and convulses as the bolts fall. */
    static final AnimationDefinition THUNDER = tail(AnimationDefinition.Builder.withLength(2.0F)
            .addAnimation("body", rot(0, 0, 0, 0, 1.3F, -28, 0, 0, 1.5F, -20, 0, 0, 1.6F, -26, 2, 0, 1.7F, -21, -2, 0, 2, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 1.3F, -55, 0, 14, 1.5F, -40, 0, 10, 1.6F, -50, 0, 14, 2, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 1.3F, -55, 0, -14, 1.5F, -40, 0, -10, 1.6F, -50, 0, -14, 2, 0, 0, 0))
            .addAnimation("neck", rot(0, 0, 0, 0, 1.3F, -34, 0, 0, 1.5F, -26, 0, 0, 2, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 1.3F, -40, 0, 0, 1.5F, -28, 4, 0, 1.6F, -36, -4, 0, 1.7F, -28, 3, 0, 2, 0, 0, 0)),
            2.0F, 0.06F, 0, 0, 0, 0, 1.3F, -14, 0, 0, 1.5F, 6, 6, 0, 1.65F, 4, -6, 0, 2, 0, 0, 0).build();

    /** Meteor Impact (a meteor every 0.5 s from 1.5 s to 5.5 s): reared up calling the sky, forepaws pawing the air. */
    static final AnimationDefinition METEORS;
    static {
        float[] times = {0, 1.2F, 1.5F, 2, 2.5F, 3, 3.5F, 4, 4.5F, 5, 5.5F, 6};
        float[] arm1 = new float[4 * times.length], arm2 = new float[4 * times.length], headKeys = new float[4 * times.length];
        for (int i = 0; i < times.length; i++) {
            float t = times[i]; boolean rest = t == 0 || t == 6, pump = t >= 1.5F && t <= 5.5F, beat = Math.round(t * 2) % 2 == 0;
            arm1[i * 4] = arm2[i * 4] = headKeys[i * 4] = t;
            arm1[i * 4 + 1] = rest ? 0 : pump ? (beat ? -70 : -38) : -55; arm1[i * 4 + 3] = rest ? 0 : 10;
            arm2[i * 4 + 1] = rest ? 0 : pump ? (beat ? -38 : -70) : -55; arm2[i * 4 + 3] = rest ? 0 : -10;
            headKeys[i * 4 + 1] = rest ? 0 : -34 + (pump && beat ? 8 : 0);
        }
        METEORS = tail(AnimationDefinition.Builder.withLength(6.0F)
                .addAnimation("body", rot(0, 0, 0, 0, 1.2F, -28, 0, 0, 5.5F, -28, 0, 0, 6, 0, 0, 0))
                .addAnimation("neck", rot(0, 0, 0, 0, 1.2F, -28, 0, 0, 5.5F, -28, 0, 0, 6, 0, 0, 0))
                .addAnimation("leg1", rot(0, 0, 0, 0, 1.2F, -8, 0, 4, 5.5F, -8, 0, 4, 6, 0, 0, 0))
                .addAnimation("leg2", rot(0, 0, 0, 0, 1.2F, -8, 0, -4, 5.5F, -8, 0, -4, 6, 0, 0, 0))
                .addAnimation("head", rot(headKeys)).addAnimation("arm1", rot(arm1)).addAnimation("arm2", rot(arm2)),
                6.0F, 0.1F, 0, 0, 0, 0, 1.2F, -10, 0, 0, 2.5F, -8, 6, 0, 4, -8, -6, 0, 5.5F, -10, 0, 0, 6, 0, 0, 0).build();
    }

    /** Devastating Leap: crouches on all fours (until 1.0 s), springs at 1.0 s and flies forelegs-first until landing. */
    static final AnimationDefinition LEAP = tail(AnimationDefinition.Builder.withLength(4.0F)
            .addAnimation("body", rot(0, 0, 0, 0, 0.9F, 8, 0, 0, 1.0F, 9, 0, 0, 1.2F, -14, 0, 0, 2.2F, -4, 0, 0, 3.2F, 10, 0, 0, 4, 10, 0, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 0.9F, 0, -1.2F, 0, 1.0F, 0, -1.4F, 0, 1.2F, 0, 0.5F, 0, 4, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.9F, 24, 0, 0, 1.0F, 26, 0, 0, 1.2F, -60, 0, 6, 1.6F, -52, 0, 6, 4, -52, 0, 6))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.9F, 24, 0, 0, 1.0F, 26, 0, 0, 1.2F, -60, 0, -6, 1.6F, -52, 0, -6, 4, -52, 0, -6))
            .addAnimation("leg1", rot(0, 0, 0, 0, 0.9F, -24, 0, 0, 1.0F, -26, 0, 0, 1.2F, 48, 0, 0, 1.6F, 36, 0, 0, 4, 36, 0, 0))
            .addAnimation("leg2", rot(0, 0, 0, 0, 0.9F, -24, 0, 0, 1.0F, -26, 0, 0, 1.2F, 48, 0, 0, 1.6F, 32, 0, 0, 4, 32, 0, 0))
            .addAnimation("neck", rot(0, 0, 0, 0, 0.9F, 10, 0, 0, 1.2F, -12, 0, 0, 3.2F, 12, 0, 0, 4, 12, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.9F, -8, 0, 0, 1.2F, -18, 0, 0, 3.2F, 4, 0, 0, 4, 4, 0, 0)),
            4.0F, 0.05F, 0, 0, 0, 0, 0.9F, 10, 0, 0, 1.2F, -14, 0, 0, 2.2F, -6, 0, 0, 3.2F, 4, 0, 0, 4, 4, 0, 0).build();

    /** Leap landing: all four legs buckle under the impact, jaws dipping to the ground, then it straightens up. */
    public static final AnimationDefinition LAND = tail(AnimationDefinition.Builder.withLength(0.9F)
            .addAnimation("body", rot(0, 10, 0, 0, 0.12F, 14, 0, 0, 0.45F, 6, 0, 0, 0.9F, 0, 0, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 0.12F, 0, -1.5F, 0, 0.45F, 0, -0.6F, 0, 0.9F, 0, 0, 0))
            .addAnimation("arm1", rot(0, -52, 0, 6, 0.12F, 22, 0, 8, 0.5F, 8, 0, 4, 0.9F, 0, 0, 0))
            .addAnimation("arm2", rot(0, -52, 0, -6, 0.12F, 22, 0, -8, 0.5F, 8, 0, -4, 0.9F, 0, 0, 0))
            .addAnimation("leg1", rot(0, 36, 0, 0, 0.12F, -18, 0, 0, 0.9F, 0, 0, 0))
            .addAnimation("leg2", rot(0, 32, 0, 0, 0.12F, -18, 0, 0, 0.9F, 0, 0, 0))
            .addAnimation("neck", rot(0, 12, 0, 0, 0.12F, 22, 0, 0, 0.9F, 0, 0, 0))
            .addAnimation("head", rot(0, 4, 0, 0, 0.12F, 12, 0, 0, 0.5F, -12, 0, 0, 0.9F, 0, 0, 0)),
            0.9F, 0.05F, 0, 4, 0, 0, 0.12F, 14, 0, 0, 0.45F, -6, 0, 0, 0.9F, 0, 0, 0).build();

    /** Skill animations indexed by MadeInSauronEntity's ability ids. */
    public static final AnimationDefinition[] CAST = {null, FLAME, FIREBALLS, QUAKE, PULL, PUSH, THUNDER, METEORS, LEAP};
}
