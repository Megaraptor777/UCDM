package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.PenasydEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;

/**
 * Hand-made animations for Penasyd, layered on its Blockbench idle/walk: an attack with a real wind-up and
 * follow-through, one animation per skill timed to the server's cast ticks, and secondary motion (tail and head)
 * so it never stands stiff. Model space: a negative xRot swings a hanging limb forward; arm1/arm3 hang on the -x
 * side (+zRot spreads them outward), arm2/arm4 on the +x side (-zRot spreads them). The root pivot is at the feet.
 */
public final class PenasydSkillAnimation {
    private PenasydSkillAnimation() { }

    /** The model's parts, in the order the Blockbench export declares them. */
    public record Rig(ModelPart root, ModelPart head, ModelPart body, ModelPart tail, ModelPart arm1, ModelPart arm2, ModelPart arm3, ModelPart arm4,
                      ModelPart leg1, ModelPart leg2) {
        ModelPart[] arms() { return new ModelPart[]{arm1, arm2, arm3, arm4}; }
        /** +1 for the arms on the -x side, -1 for the others: multiply an outward zRot by it. */
        static float side(int arm) { return arm % 2 == 0 ? 1 : -1; }
        /** Leans the whole figure from the feet, keeping the legs planted. */
        void lean(float angle) { root.xRot += angle; leg1.xRot -= angle; leg2.xRot -= angle; }
    }

    private static float seg(float t, float from, float to) { return Mth.clamp((t - from) / (to - from), 0, 1); }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }
    private static float out(float x) { return 1 - (1 - x) * (1 - x); }
    private static float seconds(AnimationState state, float age) { state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F; }

    /** Tail sway and a breathing head, stronger while walking: applied every frame on top of the base animations. */
    public static void secondary(Rig rig, float age, float amount) {
        rig.tail.yRot += Mth.sin(age * 0.09F) * (0.18F + 0.25F * amount);
        rig.tail.xRot += Mth.sin(age * 0.13F + 1) * 0.06F;
        rig.head.zRot += Mth.sin(age * 0.05F) * 0.04F;
    }

    /** Claw strike: rises and rears back with the upper arms overhead, crashes down at 0.42 s, then settles. */
    public static void attack(PenasydEntity entity, Rig rig, float age) {
        if (!entity.attackAnimation.isStarted()) return;
        float t = seconds(entity.attackAnimation, age);
        if (t >= 1) return;
        float windup = smooth(seg(t, 0, 0.3F)), strike = seg(t, 0.3F, 0.42F), recover = smooth(seg(t, 0.42F, 1));
        float upper = t < 0.3F ? -2.6F * windup : t < 0.42F ? Mth.lerp(strike * strike, -2.6F, -0.35F) : Mth.lerp(recover, -0.35F, 0);
        float lower = t < 0.3F ? 0.5F * windup : t < 0.42F ? Mth.lerp(strike, 0.5F, -1.1F) : Mth.lerp(recover, -1.1F, 0);
        float spread = t < 0.3F ? 0.35F * windup : t < 0.42F ? Mth.lerp(strike, 0.35F, -0.15F) : Mth.lerp(recover, -0.15F, 0);
        float lean = t < 0.3F ? -0.18F * windup : t < 0.42F ? Mth.lerp(strike, -0.18F, 0.22F) : Mth.lerp(recover, 0.22F, 0);
        rig.arm1.xRot += upper; rig.arm2.xRot += upper; rig.arm3.xRot += lower; rig.arm4.xRot += lower;
        rig.arm1.zRot += spread; rig.arm2.zRot -= spread;
        rig.lean(lean);
        rig.head.xRot += lean * 1.4F;
        rig.tail.xRot += t < 0.3F ? 0.5F * windup : t < 0.42F ? Mth.lerp(strike, 0.5F, -0.4F) : Mth.lerp(recover, -0.4F, 0);
        rig.root.y += t < 0.3F ? -1.5F * windup : t < 0.42F ? Mth.lerp(strike, -1.5F, 2) : Mth.lerp(recover, 2, 0);   // up, then crouch on impact
    }

    /** Plays the animation of the skill being cast, timed against the server's cast ticks (20 per second). */
    public static void skill(PenasydEntity entity, Rig rig, float age) {
        int cast = entity.cast();
        if (cast == 0 || !entity.skillAnimation.isStarted()) return;
        float t = seconds(entity.skillAnimation, age);
        switch (cast) {
            case PenasydEntity.SANDSTORM -> sandstorm(rig, t, age);
            case PenasydEntity.SPEARS -> spears(rig, t, age);
            case PenasydEntity.GOLD_BEAM -> goldBeam(rig, t, age);
            case PenasydEntity.SAND_WORM -> sandWorm(rig, t);
            case PenasydEntity.GREED_WEB -> greedWeb(rig, t);
            case PenasydEntity.GREED -> greed(rig, t, age);
            default -> { }
        }
    }

    /** Sandstorm (released at 1 s): gathers the wind to one side, twisting, then sweeps all four arms across. */
    private static void sandstorm(Rig rig, float t, float age) {
        float gather = smooth(seg(t, 0, 0.85F)), sweep = out(seg(t, 0.85F, 1.1F)), recover = smooth(seg(t, 1.3F, 2));
        float twist = Mth.lerp(sweep, 0.7F * gather, -0.8F) * (1 - recover);
        rig.root.yRot += twist;
        for (int i = 0; i < 4; i++) {
            ModelPart arm = rig.arms()[i];
            arm.xRot += -1.45F * Math.max(gather, sweep) * (1 - recover);
            arm.zRot += Rig.side(i) * 0.25F * gather * (1 - recover);
            arm.yRot += Mth.lerp(sweep, 0.6F, -0.7F) * Math.max(gather, sweep) * (1 - recover);
        }
        rig.lean((Mth.lerp(sweep, -0.12F * gather, 0.2F)) * (1 - recover));
        if (t < 0.85F) rig.root.x += Mth.sin(age * 2.2F) * 0.3F * gather;   // trembling with the gathered force
    }

    /**
     * Golden spears: summons them (0.5 s) with the upper arms raised in a V beside the head and the lower arms spread
     * wide, never across the face, then throws one arm forward per spear (every 0.4 s), below the head.
     */
    private static void spears(Rig rig, float t, float age) {
        float raise = smooth(seg(t, 0, 0.5F));
        for (int i = 0; i < 4; i++) {
            ModelPart arm = rig.arms()[i];
            arm.xRot += (i < 2 ? -3.0F : -2.0F) * raise;
            arm.zRot += Rig.side(i) * (i < 2 ? 0.55F : 1.0F) * raise;
        }
        rig.head.xRot -= 0.1F * raise;
        if (t < 1.25F) { rig.root.y -= 1.5F * raise + Mth.sin(age * 0.6F) * 0.3F * raise; return; }
        // A throw every 0.4 s, cycling through the arms: the throwing arm snaps forward and down, then rises again.
        float phase = (t - 1.25F) / 0.4F;
        int arm = (int) phase % 4;
        float f = phase - (int) phase, thrust = f < 0.3F ? out(f / 0.3F) : 1 - smooth((f - 0.3F) / 0.7F);
        rig.arms()[arm].xRot += (arm < 2 ? 1.6F : 1.4F) * thrust;
        rig.lean(0.12F * thrust);
        rig.root.yRot += (arm % 2 == 0 ? 0.15F : -0.15F) * thrust;
    }

    /**
     * Golden beam: charges for 1 s with the arms spread wide and trembling, then holds all four straight forward
     * (exactly the pose PenasydArmGeometry places the beam emitters on).
     */
    private static void goldBeam(Rig rig, float t, float age) {
        if (t < 1) {
            float charge = smooth(seg(t, 0, 0.7F)), snap = out(seg(t, 0.8F, 1));
            for (int i = 0; i < 4; i++) {
                ModelPart arm = rig.arms()[i];
                arm.zRot += Rig.side(i) * 1.1F * charge * (1 - snap);
                arm.xRot += Mth.lerp(snap, -0.6F * charge, -Mth.HALF_PI) + Mth.sin(age * 2.5F + i) * 0.05F * charge;
            }
            rig.lean(-0.12F * charge * (1 - snap));
            rig.head.xRot -= 0.25F * charge * (1 - snap);
            return;
        }
        // While firing, the pose must match the emitters exactly, so only the head trembles with the effort.
        for (ModelPart arm : rig.arms()) { arm.resetPose(); arm.xRot -= Mth.HALF_PI; }
        rig.head.zRot += Mth.sin(age * 3) * 0.04F;
    }

    /** Sand worm (the body sinks from 0.5 s and rises again at 1.25 s): dives arms first, bursts out arms spread. */
    private static void sandWorm(Rig rig, float t) {
        float crouch = smooth(seg(t, 0, 0.5F)), dive = smooth(seg(t, 0.3F, 0.6F)), burst = out(seg(t, 1.25F, 1.7F)), settle = smooth(seg(t, 1.7F, 2));
        for (int i = 0; i < 4; i++) {
            ModelPart arm = rig.arms()[i];
            arm.xRot += Mth.lerp(burst, -3.0F * dive, -2.2F) * (1 - settle);
            arm.zRot += Rig.side(i) * Mth.lerp(burst, -0.25F * dive, 1.0F) * (1 - settle);
        }
        rig.root.y += 3 * crouch * (1 - dive);
        rig.lean(0.3F * dive * (1 - burst));
        rig.head.xRot += 0.4F * dive * (1 - burst) - 0.35F * burst * (1 - settle);
    }

    /** Greed web (cast at 1 s): spins round once with the arms rising, then flings them wide open. */
    private static void greedWeb(Rig rig, float t) {
        float spin = smooth(seg(t, 0, 0.9F)), fling = out(seg(t, 0.9F, 1.1F)), recover = smooth(seg(t, 1.3F, 2));
        rig.root.yRot += Mth.TWO_PI * spin;
        for (int i = 0; i < 4; i++) {
            ModelPart arm = rig.arms()[i];
            arm.zRot += Rig.side(i) * Mth.lerp(fling, 0.6F * spin, 1.5F) * (1 - recover);
            arm.xRot += Mth.lerp(fling, -1.2F * spin, -0.3F) * (1 - recover);
        }
        rig.head.xRot -= 0.35F * fling * (1 - recover);
        rig.root.y += Mth.lerp(fling, -2 * spin, 1.5F) * (1 - recover);
    }

    /** Greed (devouring gold, a coin every 0.5 s): arms raised palms up, head thrown back, a shiver of delight per coin. */
    private static void greed(Rig rig, float t, float age) {
        float open = smooth(seg(t, 0, 0.6F));
        float gulp = Mth.sin((t % 0.5F) / 0.5F * Mth.PI);
        for (int i = 0; i < 4; i++) {
            ModelPart arm = rig.arms()[i];
            arm.xRot += (i < 2 ? -2.4F : -1.2F) * open;
            arm.zRot += Rig.side(i) * (0.7F + 0.1F * gulp) * open;
        }
        rig.head.xRot -= (0.45F + 0.1F * gulp) * open;
        rig.lean(-0.1F * open);
        rig.root.y -= (1 + gulp) * open;
        rig.root.zRot += Mth.sin(age * 1.8F) * 0.03F * open;
    }
}
