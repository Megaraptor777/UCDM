package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.NexusDrakeEntity;
import net.minecraft.client.animation.AnimationChannel;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.Keyframe;
import net.minecraft.client.animation.KeyframeAnimations;

/**
 * Nexus Drake's animations, hand-authored in Minecraft model space (the .bbmodel has none). The head, arms and tail hang
 * from the body, which pivots at the hips, so a positive body xRot leans the whole upper frame forward. Negative xRot
 * swings a limb forward (and up, for the arms); arm1 is the right arm and opens outward with a positive zRot, arm2
 * mirrors it. The tail grows backward from the hips: a positive xRot lifts it, and past 90 degrees it arcs over the
 * back; the tail slam takes it all the way over the head and down in front.
 */
public final class NexusDrakeAnimation {
    private NexusDrakeAnimation() { }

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

    /** Hovering stillness: slow breathing of the frame, claws flexing, antlers swaying and the tail hammer swinging. */
    public static final AnimationDefinition IDLE = AnimationDefinition.Builder.withLength(4.0F).looping()
            .addAnimation("body", rot(0, 0, 0, 0, 2, 3, 0, 0, 4, 0, 0, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 2, 0, -0.6F, 0, 4, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 1, -3, 6, 0, 2.2F, -1, 0, 0, 3.2F, -3, -6, 0, 4, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 2, -4, 0, 4, 4, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 2, -4, 0, -4, 4, 0, 0, 0))
            .addAnimation("tail", rot(0, 0, 0, 0, 1, 4, 8, 0, 2, 2, 0, 0, 3, 4, -8, 0, 4, 0, 0, 0))
            .build();

    /** A heavy stride, arms swinging against the legs and the tail swaying for balance. */
    public static final AnimationDefinition WALK = AnimationDefinition.Builder.withLength(1.6F).looping()
            .addAnimation("leg1", rot(0, -24, 0, 0, 0.8F, 22, 0, 0, 1.6F, -24, 0, 0))
            .addAnimation("leg2", rot(0, 22, 0, 0, 0.8F, -24, 0, 0, 1.6F, 22, 0, 0))
            .addAnimation("arm1", rot(0, 14, 0, 2, 0.8F, -14, 0, 2, 1.6F, 14, 0, 2))
            .addAnimation("arm2", rot(0, -14, 0, -2, 0.8F, 14, 0, -2, 1.6F, -14, 0, -2))
            .addAnimation("body", rot(0, 4, 3, 0, 0.8F, 4, -3, 0, 1.6F, 4, 3, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 0.4F, 0, -1, 0, 0.8F, 0, 0, 0, 1.2F, 0, -1, 0, 1.6F, 0, 0, 0))
            .addAnimation("tail", rot(0, 6, -10, 0, 0.8F, 6, 10, 0, 1.6F, 6, -10, 0))
            .build();

    /** The hunt: leaning far forward, long strides, arms swept back and the tail held out straight behind. */
    public static final AnimationDefinition RUN = AnimationDefinition.Builder.withLength(0.9F).looping()
            .addAnimation("leg1", rot(0, -42, 0, 0, 0.45F, 36, 0, 0, 0.9F, -42, 0, 0))
            .addAnimation("leg2", rot(0, 36, 0, 0, 0.45F, -42, 0, 0, 0.9F, 36, 0, 0))
            .addAnimation("arm1", rot(0, 40, 0, 12, 0.45F, 20, 0, 12, 0.9F, 40, 0, 12))
            .addAnimation("arm2", rot(0, 20, 0, -12, 0.45F, 40, 0, -12, 0.9F, 20, 0, -12))
            .addAnimation("body", rot(0, 16, 4, 0, 0.45F, 16, -4, 0, 0.9F, 16, 4, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 0.22F, 0, -1.6F, 0, 0.45F, 0, 0, 0, 0.67F, 0, -1.6F, 0, 0.9F, 0, 0, 0))
            .addAnimation("head", rot(0, -14, 0, 0, 0.9F, -14, 0, 0))
            .addAnimation("tail", rot(0, 18, -5, 0, 0.45F, 18, 5, 0, 0.9F, 18, -5, 0))
            .build();

    /** Claw strike: the right arm rises across the body and rakes down, the frame twisting behind it. */
    public static final AnimationDefinition ATTACK = AnimationDefinition.Builder.withLength(0.75F)
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.25F, -150, 20, 30, 0.42F, -30, -10, -10, 0.75F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.3F, 15, 0, -15, 0.75F, 0, 0, 0))
            .addAnimation("body", rot(0, 0, 0, 0, 0.25F, -6, 18, 0, 0.42F, 14, -16, 0, 0.75F, 0, 0, 0))
            .addAnimation("tail", rot(0, 0, 0, 0, 0.3F, 10, -20, 0, 0.75F, 0, 0, 0))
            .build();

    /** Passo da Luz: it coils low (0.4 s), then the whole frame is flung forward like a launched bolt. */
    private static final AnimationDefinition LIGHT_STEP = AnimationDefinition.Builder.withLength(1.2F)
            .addAnimation("body", rot(0, 0, 0, 0, 0.35F, 28, 0, 0, 0.5F, 38, 0, 0, 1.0F, 30, 0, 0, 1.2F, 0, 0, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 0.35F, 0, -3, 0, 0.5F, 0, -2, 0, 1.2F, 0, 0, 0))
            .addAnimation("leg1", rot(0, 0, 0, 0, 0.35F, -40, 0, 0, 0.5F, 30, 0, 0, 1.2F, 0, 0, 0))
            .addAnimation("leg2", rot(0, 0, 0, 0, 0.35F, -40, 0, 0, 0.5F, 50, 0, 0, 1.2F, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.35F, 50, 0, 20, 0.5F, 70, 0, 25, 1.0F, 60, 0, 20, 1.2F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.35F, 50, 0, -20, 0.5F, 70, 0, -25, 1.0F, 60, 0, -20, 1.2F, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.35F, -30, 0, 0, 1.0F, -35, 0, 0, 1.2F, 0, 0, 0))
            .addAnimation("tail", rot(0, 0, 0, 0, 0.35F, 10, 0, 0, 0.5F, 30, 0, 0, 1.2F, 0, 0, 0))
            .build();

    /** Turret: the shoulder cannon unfolds; it braces, turns its right shoulder toward the target and keeps firing. */
    private static final AnimationDefinition TURRET = AnimationDefinition.Builder.withLength(4.0F)
            .addAnimation("body", rot(0, 0, 0, 0, 0.4F, -4, -16, 0, 3.6F, -4, -16, 0, 4, 0, 0, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 0.5F, 0, 0, 0, 0.6F, 0, 0, 0.6F, 0.7F, 0, 0, 0, 3.6F, 0, 0, 0, 4, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.4F, -20, 0, 35, 3.6F, -20, 0, 35, 4, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.4F, -55, 0, -10, 3.6F, -55, 0, -10, 4, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.4F, 0, 14, 0, 3.6F, 0, 14, 0, 4, 0, 0, 0))
            .addAnimation("leg1", rot(0, 0, 0, 0, 0.4F, -14, 0, 0, 3.6F, -14, 0, 0, 4, 0, 0, 0))
            .addAnimation("leg2", rot(0, 0, 0, 0, 0.4F, 12, 0, 0, 3.6F, 12, 0, 0, 4, 0, 0, 0))
            .addAnimation("tail", rot(0, 0, 0, 0, 0.4F, 6, 20, 0, 3.6F, 6, 20, 0, 4, 0, 0, 0))
            .build();

    /** Armed arms: the weapons form on the claws; both arms rise high (0.4-0.85 s) and smash down at 0.9 s. */
    private static final AnimationDefinition ARMS = AnimationDefinition.Builder.withLength(2.2F)
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.4F, -90, 0, 30, 0.85F, -170, 0, 10, 0.95F, -40, 0, 8, 1.8F, -40, 0, 8, 2.2F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.4F, -90, 0, -30, 0.85F, -170, 0, -10, 0.95F, -40, 0, -8, 1.8F, -40, 0, -8, 2.2F, 0, 0, 0))
            .addAnimation("body", rot(0, 0, 0, 0, 0.85F, -12, 0, 0, 0.95F, 22, 0, 0, 1.8F, 18, 0, 0, 2.2F, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.85F, -15, 0, 0, 0.95F, 10, 0, 0, 2.2F, 0, 0, 0))
            .addAnimation("leg1", rot(0, 0, 0, 0, 0.95F, -18, 0, 0, 1.8F, -18, 0, 0, 2.2F, 0, 0, 0))
            .addAnimation("leg2", rot(0, 0, 0, 0, 0.95F, 14, 0, 0, 1.8F, 14, 0, 0, 2.2F, 0, 0, 0))
            .build();

    /** Tail hammer: the tail coils up over the back (0-0.9 s), whips over the head and slams the ground in front at 1.0 s. */
    private static final AnimationDefinition TAIL = AnimationDefinition.Builder.withLength(2.0F)
            .addAnimation("tail", rot(0, 0, 0, 0, 0.5F, 70, 0, 0, 0.9F, 120, 0, 0, 1.0F, 195, 0, 0, 1.5F, 192, 0, 0, 2.0F, 0, 0, 0))
            .addAnimation("body", rot(0, 0, 0, 0, 0.9F, -14, 0, 0, 1.0F, 26, 0, 0, 1.5F, 22, 0, 0, 2.0F, 0, 0, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 0.9F, 0, 0, 0, 1.0F, 0, -2, 0, 1.5F, 0, -2, 0, 2.0F, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.9F, 10, 0, 45, 1.0F, -30, 0, 30, 1.5F, -30, 0, 30, 2.0F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.9F, 10, 0, -45, 1.0F, -30, 0, -30, 1.5F, -30, 0, -30, 2.0F, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.9F, -20, 0, 0, 1.0F, 15, 0, 0, 2.0F, 0, 0, 0))
            .addAnimation("leg1", rot(0, 0, 0, 0, 1.0F, -25, 0, 0, 1.5F, -25, 0, 0, 2.0F, 0, 0, 0))
            .addAnimation("leg2", rot(0, 0, 0, 0, 1.0F, 18, 0, 0, 1.5F, 18, 0, 0, 2.0F, 0, 0, 0))
            .build();

    /** Laser: the frame arches back and the arms open wide, baring the chest core while the violet beam pours out. */
    private static final AnimationDefinition LASER = AnimationDefinition.Builder.withLength(4.5F)
            .addAnimation("body", rot(0, 0, 0, 0, 0.5F, -12, 0, 0, 4.1F, -10, 0, 0, 4.5F, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.5F, -20, 0, 70, 2.3F, -24, 0, 66, 4.1F, -20, 0, 70, 4.5F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.5F, -20, 0, -70, 2.3F, -24, 0, -66, 4.1F, -20, 0, -70, 4.5F, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.5F, -20, 0, 0, 4.1F, -20, 0, 0, 4.5F, 0, 0, 0))
            .addAnimation("leg1", rot(0, 0, 0, 0, 0.5F, -10, 0, 0, 4.1F, -10, 0, 0, 4.5F, 0, 0, 0))
            .addAnimation("leg2", rot(0, 0, 0, 0, 0.5F, 10, 0, 0, 4.1F, 10, 0, 0, 4.5F, 0, 0, 0))
            .addAnimation("tail", rot(0, 0, 0, 0, 0.5F, -6, 0, 0, 4.1F, -6, 0, 0, 4.5F, 0, 0, 0))
            .build();

    /** Drones: arms raised high and open, the head thrown back as the drones are launched from its frame at 1.0 s. */
    private static final AnimationDefinition DRONES = AnimationDefinition.Builder.withLength(2.0F)
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.6F, -60, 0, 110, 1.0F, -40, 0, 140, 1.6F, -40, 0, 130, 2.0F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.6F, -60, 0, -110, 1.0F, -40, 0, -140, 1.6F, -40, 0, -130, 2.0F, 0, 0, 0))
            .addAnimation("body", rot(0, 0, 0, 0, 0.6F, -6, 0, 0, 1.0F, -14, 0, 0, 1.6F, -10, 0, 0, 2.0F, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.6F, -25, 0, 0, 1.0F, -40, 0, 0, 1.6F, -30, 0, 0, 2.0F, 0, 0, 0))
            .addAnimation("tail", rot(0, 0, 0, 0, 1.0F, 30, 0, 0, 2.0F, 0, 0, 0))
            .build();

    /** EMP: it curls in around its core, gathering charge (to 1.2 s), then bursts open at 1.25 s, limbs flung wide. */
    private static final AnimationDefinition EMP = AnimationDefinition.Builder.withLength(1.8F)
            .addAnimation("body", rot(0, 0, 0, 0, 1.2F, 24, 0, 0, 1.25F, -16, 0, 0, 1.55F, -12, 0, 0, 1.8F, 0, 0, 0))
            .addAnimation("body", pos(0, 0, 0, 0, 1.2F, 0, -3, 0, 1.25F, 0, 0, 0, 1.8F, 0, 0, 0))
            .addAnimation("arm1", rot(0, 0, 0, 0, 1.2F, -70, -40, -30, 1.25F, -30, 0, 90, 1.55F, -30, 0, 80, 1.8F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 1.2F, -70, 40, 30, 1.25F, -30, 0, -90, 1.55F, -30, 0, -80, 1.8F, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 1.2F, 25, 0, 0, 1.25F, -30, 0, 0, 1.8F, 0, 0, 0))
            .addAnimation("leg1", rot(0, 0, 0, 0, 1.2F, -30, 0, 0, 1.25F, -10, 0, -10, 1.8F, 0, 0, 0))
            .addAnimation("leg2", rot(0, 0, 0, 0, 1.2F, -30, 0, 0, 1.25F, -10, 0, 10, 1.8F, 0, 0, 0))
            .addAnimation("tail", rot(0, 0, 0, 0, 1.2F, -10, 0, 0, 1.25F, 40, 0, 0, 1.8F, 0, 0, 0))
            .build();

    /** Reflector Shield: the arms cross over the chest, then spread as the cyan shell snaps into place at 0.8 s. */
    private static final AnimationDefinition SHIELD = AnimationDefinition.Builder.withLength(1.5F)
            .addAnimation("arm1", rot(0, 0, 0, 0, 0.6F, -85, -45, -20, 0.8F, -50, 0, 60, 1.2F, -40, 0, 50, 1.5F, 0, 0, 0))
            .addAnimation("arm2", rot(0, 0, 0, 0, 0.6F, -85, 45, 20, 0.8F, -50, 0, -60, 1.2F, -40, 0, -50, 1.5F, 0, 0, 0))
            .addAnimation("body", rot(0, 0, 0, 0, 0.6F, 10, 0, 0, 0.8F, -8, 0, 0, 1.5F, 0, 0, 0))
            .addAnimation("head", rot(0, 0, 0, 0, 0.6F, 15, 0, 0, 0.8F, -15, 0, 0, 1.5F, 0, 0, 0))
            .build();

    /** Indexed by Nexus Drake's ability ids. */
    public static final AnimationDefinition[] CAST = new AnimationDefinition[NexusDrakeEntity.ABILITY_COUNT];
    static {
        CAST[NexusDrakeEntity.LIGHT_STEP] = LIGHT_STEP; CAST[NexusDrakeEntity.TURRET] = TURRET; CAST[NexusDrakeEntity.ARMS] = ARMS;
        CAST[NexusDrakeEntity.TAIL] = TAIL; CAST[NexusDrakeEntity.LASER] = LASER; CAST[NexusDrakeEntity.DRONES] = DRONES;
        CAST[NexusDrakeEntity.EMP] = EMP; CAST[NexusDrakeEntity.SHIELD] = SHIELD;
    }
}
