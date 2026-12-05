package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.ScathraxEntity;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

/**
 * Scathrax's animations, hand-authored in Minecraft model space for its generated skeleton: scathrax (root) > body >
 * cape1 > cape2 / cape_l / cape_r, > head, > arm1 > arm1_fore > arm1_hand (arm1 is the right arm, model -x), > leg1 >
 * leg1_shin. Negative xRot swings a limb forward (arms up), for arm1 a positive zRot opens the arm outward (arm2
 * mirrors it), positive body xRot leans forward and positive cape xRot lifts the cape backward, as if the wind caught it.
 * Every channel is smooth and the cape always lags a beat behind the body. Skill timings match the server (noted).
 */
public final class ScathraxAnimation {
    private ScathraxAnimation() { }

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
    /** The cape billowing: cape1 lifts by {@code lift} degrees (keys: time, lift), cape2 follows bigger and later, the flaps flutter outward. */
    private static AnimationDefinition.Builder cape(AnimationDefinition.Builder builder, float length, float... keys) {
        float[] c1 = new float[keys.length * 2], c2 = new float[keys.length * 2], l = new float[keys.length * 2], r = new float[keys.length * 2];
        for (int i = 0, k = 0; i < keys.length; i += 2, k += 4) {
            float t = keys[i], lift = keys[i + 1];
            c1[k] = t; c1[k + 1] = lift;
            c2[k] = Math.min(length, t + 0.12F); c2[k + 1] = lift * 1.4F;
            l[k] = Math.min(length, t + 0.06F); l[k + 3] = lift * 0.6F;
            r[k] = Math.min(length, t + 0.06F); r[k + 3] = -lift * 0.6F;
        }
        return builder.addAnimation("cape1", rot(c1)).addAnimation("cape2", rot(c2)).addAnimation("cape_l", rot(l)).addAnimation("cape_r", rot(r));
    }

    /** Idle: a slow, predatory sway, claws flexing, the cape breathing in an unfelt wind. */
    public static final AnimationDefinition IDLE = cape(AnimationDefinition.Builder.withLength(3.0F).looping()
            .addAnimation("body", rot(0, 0, 0, 0, 1.5F, 2, 0, 1, 3, 0, 0, 0))
            .addAnimation("scathrax", pos(0, 0, 0, 0, 1.5F, 0, 0.6F, 0, 3, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.8F, 4, 10, -4, 1.6F, 2, 0, 0, 2.4F, 4, -10, 4, 3, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 1.5F, -6, 0, 6, 3, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 1.5F, -6, 0, -6, 3, 0, 0, 0))
            .addAnimation("arm1_hand", rot(0, 0, 0, 0, 1.0F, 20, 0, 0, 2.0F, -10, 0, 0, 3, 0, 0, 0))
            .addAnimation("arm2_hand", rot(0, 0, 0, 0, 1.2F, 20, 0, 0, 2.2F, -10, 0, 0, 3, 0, 0, 0)),
            3.0F, 0, 4, 1.5F, 10, 3, 4).build();

    /** Walk: long, gliding strides, the knees folding on the back swing, the cape trailing. */
    public static final AnimationDefinition WALK = cape(AnimationDefinition.Builder.withLength(1.4F).looping()
            .addAnimation("leg1", rot(0, -24, 0, 0, 0.7F, 22, 0, 0, 1.4F, -24, 0, 0))
            .addAnimation("leg1_shin", rot(0, 4, 0, 0, 0.35F, 0, 0, 0, 0.7F, 26, 0, 0, 1.05F, 10, 0, 0, 1.4F, 4, 0, 0))
            .addAnimation("leg2", rot(0, 22, 0, 0, 0.7F, -24, 0, 0, 1.4F, 22, 0, 0))
            .addAnimation("leg2_shin", rot(0, 26, 0, 0, 0.35F, 10, 0, 0, 0.7F, 4, 0, 0, 1.05F, 0, 0, 0, 1.4F, 26, 0, 0))
            .addAnimation("arm1", rot(0, 14, 0, 0, 0.7F, -14, 0, 0, 1.4F, 14, 0, 0))
            .addAnimation("arm2", rot(0, -14, 0, 0, 0.7F, 14, 0, 0, 1.4F, -14, 0, 0))
            .addAnimation("body", rot(0, 4, 4, 0, 0.7F, 4, -4, 0, 1.4F, 4, 4, 0))
            .addAnimation("scathrax", pos(0, 0, 0, 0, 0.35F, 0, -0.6F, 0, 0.7F, 0, 0, 0, 1.05F, 0, -0.6F, 0, 1.4F, 0, 0, 0)),
            1.4F, 0, 14, 0.7F, 20, 1.4F, 14).build();

    /** Run: bent low and forward, claws trailing behind, the cape streaming back like wings. */
    public static final AnimationDefinition RUN = cape(AnimationDefinition.Builder.withLength(0.7F).looping()
            .addAnimation("leg1", rot(0, -42, 0, 0, 0.35F, 38, 0, 0, 0.7F, -42, 0, 0))
            .addAnimation("leg1_shin", rot(0, 10, 0, 0, 0.35F, 45, 0, 0, 0.7F, 10, 0, 0))
            .addAnimation("leg2", rot(0, 38, 0, 0, 0.35F, -42, 0, 0, 0.7F, 38, 0, 0))
            .addAnimation("leg2_shin", rot(0, 45, 0, 0, 0.35F, 10, 0, 0, 0.7F, 45, 0, 0))
            .addAnimation("body", rot(0, 20, 0, 0, 0.35F, 22, 0, 0, 0.7F, 20, 0, 0))
            .addAnimation("head", rot(0, -18, 0, 0, 0.7F, -18, 0, 0))
            .addAnimation("arm1", rot(0, 50, 0, 25, 0.35F, 40, 0, 30, 0.7F, 50, 0, 25))
            .addAnimation("arm2", rot(0, 40, 0, -30, 0.35F, 50, 0, -25, 0.7F, 40, 0, -30)),
            0.7F, 0, 48, 0.35F, 58, 0.7F, 48).build();

    /** Melee: the right claw rises high and rakes down across the body. */
    public static final AnimationDefinition ATTACK = cape(AnimationDefinition.Builder.withLength(0.8F)
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.25F, -150, 0, 35, 0.4F, 30, 0, -35, 0.8F, 0, 0, 0))
            .addAnimation("arm1_hand", rot(0, 0, 0, 0, 0.25F, -30, 0, 0, 0.4F, 30, 0, 0, 0.8F, 0, 0, 0))
            .addAnimation("body", rot(0, 0, 0, 0, 0.25F, -6, 18, 0, 0.4F, 12, -20, 0, 0.8F, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.25F, -10, 0, 0, 0.4F, 10, 0, 0, 0.8F, 0, 0, 0)),
            0.8F, 0, 4, 0.4F, 22, 0.8F, 4).build();

    /** Black Blood Spikes (spikes at 0.75 s): both arms rise, gathering blood, then slam the palms toward the ground. */
    static final AnimationDefinition SPIKES = cape(AnimationDefinition.Builder.withLength(2.0F)
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.65F, -165, 0, 25, 0.8F, 15, 0, 15, 1.4F, 10, 0, 15, 2, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.65F, -165, 0, -25, 0.8F, 15, 0, -15, 1.4F, 10, 0, -15, 2, 0, 0, 0))
            .addAnimation("arm1_hand", rot(0, 0, 0, 0, 0.65F, -20, 0, 0, 0.8F, -60, 0, 0, 1.4F, -50, 0, 0, 2, 0, 0, 0))
            .addAnimation("arm2_hand", rot(0, 0, 0, 0, 0.65F, -20, 0, 0, 0.8F, -60, 0, 0, 1.4F, -50, 0, 0, 2, 0, 0, 0))
            .addAnimation("body", rot(0, 0, 0, 0, 0.65F, -10, 0, 0, 0.8F, 24, 0, 0, 1.4F, 20, 0, 0, 2, 0, 0, 0))
            .addAnimation("scathrax", pos(0, 0, 0, 0, 0.65F, 0, 1, 0, 0.8F, 0, -1.5F, 0, 2, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.65F, -22, 0, 0, 0.8F, 18, 0, 0, 2, 0, 0, 0)),
            2.0F, 0, 4, 0.65F, 12, 0.8F, 40, 1.4F, 30, 2, 4).build();

    /** Black Blood Jet (jets from 0.75 s to 3.25 s): palms thrust forward, braced against the pressure, trembling. */
    static final AnimationDefinition JET = cape(AnimationDefinition.Builder.withLength(3.5F)
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.7F, -88, 0, 4, 1.0F, -90, -3, 6, 1.5F, -87, 3, 3, 2.0F, -91, -2, 6, 2.5F, -87, 2, 4, 3.25F, -89, 0, 5, 3.5F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.7F, -88, 0, -4, 1.0F, -87, 3, -6, 1.5F, -91, -3, -3, 2.0F, -87, 2, -6, 2.5F, -90, -2, -4, 3.25F, -89, 0, -5, 3.5F, 0, 0, 0))
            .addAnimation("arm1_hand", rot(0, 0, 0, 0, 0.7F, -70, 0, 0, 3.25F, -70, 0, 0, 3.5F, 0, 0, 0))
            .addAnimation("arm2_hand", rot(0, 0, 0, 0, 0.7F, -70, 0, 0, 3.25F, -70, 0, 0, 3.5F, 0, 0, 0))
            .addAnimation("arm1_fore", rot(0, 0, 0, 0, 0.7F, 10, 0, 0, 3.25F, 10, 0, 0, 3.5F, 0, 0, 0))
            .addAnimation("arm2_fore", rot(0, 0, 0, 0, 0.7F, 10, 0, 0, 3.25F, 10, 0, 0, 3.5F, 0, 0, 0))
            .addAnimation("body", rot(0, 0, 0, 0, 0.7F, -8, 0, 0, 3.25F, -8, 0, 0, 3.5F, 0, 0, 0))
            .addAnimation("leg1", rot(0, 0, 0, 0, 0.7F, -14, 0, 4, 3.25F, -14, 0, 4, 3.5F, 0, 0, 0))
            .addAnimation("leg2", rot(0, 0, 0, 0, 0.7F, 14, 0, -4, 3.25F, 14, 0, -4, 3.5F, 0, 0, 0)),
            3.5F, 0, 4, 0.7F, 30, 1.2F, 40, 1.7F, 32, 2.2F, 42, 2.7F, 32, 3.25F, 38, 3.5F, 4).build();

    /** Black Blood Portal: wraps itself in the cape and sinks (until 0.75 s), then bursts out arms flung wide (0.8 s - 1.5 s). */
    static final AnimationDefinition PORTAL = cape(AnimationDefinition.Builder.withLength(1.6F)
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.5F, -70, 0, -45, 0.75F, -70, 0, -45, 1.05F, -120, 0, 70, 1.6F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.5F, -70, 0, 45, 0.75F, -70, 0, 45, 1.05F, -120, 0, -70, 1.6F, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.5F, 25, 0, 0, 0.75F, 25, 0, 0, 1.05F, -30, 0, 0, 1.6F, 0, 0, 0))
            .addAnimation("body", rot(0, 0, 0, 0, 0.5F, 12, 0, 0, 1.05F, -12, 0, 0, 1.6F, 0, 0, 0))
            .addAnimation("cape_l", rot(0, 0, 0, 0, 0.5F, 0, 0, -45, 0.75F, 0, 0, -45, 1.05F, 0, 0, 40, 1.6F, 0, 0, 0))
            .addAnimation("cape_r", rot(0, 0, 0, 0, 0.5F, 0, 0, 45, 0.75F, 0, 0, 45, 1.05F, 0, 0, -40, 1.6F, 0, 0, 0)),
            1.6F, 0, 4, 0.5F, -10, 0.75F, -10, 1.05F, 55, 1.6F, 4).build();

    /** Black Blood Slashes (cuts at 0.4 s, 0.8 s and 1.2 s): right claw, left claw, then both crossing. */
    static final AnimationDefinition SLASH = cape(AnimationDefinition.Builder.withLength(1.6F)
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.3F, -120, -40, 50, 0.42F, -80, 50, -40, 0.7F, -30, 0, 10, 1.1F, -140, 0, 40, 1.22F, -60, 0, -40, 1.6F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.4F, -20, 0, 0, 0.7F, -120, 40, -50, 0.82F, -80, -50, 40, 1.1F, -140, 0, -40, 1.22F, -60, 0, 40, 1.6F, 0, 0, 0))
            .addAnimation("body", rot(0, 0, 0, 0, 0.3F, 0, 25, 0, 0.42F, 6, -25, 0, 0.7F, 0, -25, 0, 0.82F, 6, 25, 0, 1.1F, -8, 0, 0, 1.22F, 14, 0, 0, 1.6F, 0, 0, 0)),
            1.6F, 0, 4, 0.42F, 24, 0.82F, 24, 1.22F, 30, 1.6F, 4).build();

    /** Black Blood Spears (manifest at 0.25 s, thrown from 1.5 s): arms raised, conjuring the spears around it, then hurling them. */
    static final AnimationDefinition SPEARS = cape(AnimationDefinition.Builder.withLength(3.0F)
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.4F, -165, 0, 30, 1.3F, -170, 0, 35, 1.5F, -185, 0, 20, 1.65F, -40, 0, 10, 1.8F, -175, 0, 25, 1.95F, -40, 0, 10, 2.1F, -175, 0, 25, 2.3F, -40, 0, 10, 3, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.4F, -165, 0, -30, 1.3F, -170, 0, -35, 3, 0, 0, 0))
            .addAnimation("arm1_hand", rot(0, 0, 0, 0, 0.4F, 0, 0, -20, 3, 0, 0, 0))
            .addAnimation("arm2_hand", rot(0, 0, 0, 0, 0.4F, 0, 0, 20, 3, 0, 0, 0))
            .addAnimation("body", rot(0, 0, 0, 0, 0.4F, -10, 0, 0, 1.5F, -12, 0, 0, 1.65F, 12, -10, 0, 2.3F, 10, -10, 0, 3, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.4F, -25, 0, 0, 1.5F, -20, 0, 0, 1.65F, 10, 0, 0, 3, 0, 0, 0)),
            3.0F, 0, 4, 0.4F, 18, 1.4F, 24, 1.65F, 34, 3, 4).build();

    /** Black Blood Tentacles (tentacles at 0.5 s): arms spread low and wide, claws clutching upward, body arched back. */
    static final AnimationDefinition TENTACLES = cape(AnimationDefinition.Builder.withLength(2.0F)
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.45F, -35, 0, 75, 0.6F, -45, 0, 70, 1.6F, -40, 0, 72, 2, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.45F, -35, 0, -75, 0.6F, -45, 0, -70, 1.6F, -40, 0, -72, 2, 0, 0, 0))
            .addAnimation("arm1_hand", rot(0, 0, 0, 0, 0.45F, -50, 0, 0, 0.6F, 30, 0, 0, 0.8F, -40, 0, 0, 1.0F, 30, 0, 0, 1.6F, 0, 0, 0))
            .addAnimation("arm2_hand", rot(0, 0, 0, 0, 0.45F, -50, 0, 0, 0.6F, 30, 0, 0, 0.8F, -40, 0, 0, 1.0F, 30, 0, 0, 1.6F, 0, 0, 0))
            .addAnimation("body", rot(0, 0, 0, 0, 0.45F, -14, 0, 0, 1.6F, -12, 0, 0, 2, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.45F, -20, 0, 0, 1.6F, -18, 0, 0, 2, 0, 0, 0)),
            2.0F, 0, 4, 0.45F, 34, 1.0F, 26, 1.6F, 30, 2, 4).build();

    /** Skill animations indexed by ScathraxEntity's ability ids. */
    public static final AnimationDefinition[] CAST = new AnimationDefinition[ScathraxEntity.ABILITY_COUNT];
    static {
        CAST[ScathraxEntity.SPIKES] = SPIKES; CAST[ScathraxEntity.JET] = JET; CAST[ScathraxEntity.PORTAL] = PORTAL;
        CAST[ScathraxEntity.SLASH] = SLASH; CAST[ScathraxEntity.SPEARS] = SPEARS; CAST[ScathraxEntity.TENTACLES] = TENTACLES;
    }
}
