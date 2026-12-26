package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * What a struck creature does with its body for as long as the blow carries it: it leans away from whoever hit it, and
 * the models without a flinch of their own throw back the head, fling the arms, whip the tail and lose their footing.
 */
public final class HurtReaction {
    private static final int LASTS = 10;   // ticks, the same as the red flash
    private static final String[] TAILS = {"tail", "tail1", "tail2", "tail3", "tail4", "tail_tip"};
    private static final String[] ARMS = {"arm1", "arm2", "arm3", "arm4", "arm", "right_arm", "left_arm"};
    private static final String[] LEGS = {"leg1", "leg2", "leg3", "leg4", "leg", "right_leg", "left_leg", "front_right", "front_left", "back_left", "back_right"};
    private static final String[] WINGS = {"wing1", "wing2", "wing_left", "wing_right"};
    private HurtReaction() { }

    /** 0 to 1 and back over the whole push: thrown at once, recovered little by little; `late` ticks behind for what trails. */
    static float blow(LivingEntity entity, float partial, float late) {
        if (entity.hurtTime <= 0 || entity.isDeadOrDying()) return 0;
        float t = (LASTS - Math.min(entity.hurtTime, LASTS) + partial - late) / (LASTS - late);
        if (t <= 0 || t >= 1) return 0;
        if (t < 0.18F) return Mth.sin(t / 0.18F * Mth.HALF_PI);
        float k = (t - 0.18F) / 0.82F;
        return (1 - k) * (1 - k) * (1 + 2 * k);
    }
    /** How far it gives way: those that cannot be pushed barely do. */
    private static float gives(LivingEntity entity) { return Mth.sqrt(Mth.clamp(1 - (float) entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1)); }
    /** Where the blow came from, as the creature sees it: x 1 from its left, z 1 from ahead (also when nobody dealt it). */
    static Vec3 from(LivingEntity entity) {
        var source = entity.getLastDamageSource();
        Vec3 at = source == null ? null : source.getSourcePosition();
        Vec3 way = at == null ? Vec3.ZERO : at.subtract(entity.position()).multiply(1, 0, 1);
        if (way.lengthSqr() < 1.0E-4) return new Vec3(0, 0, 1);
        way = way.normalize();
        float yaw = entity.yBodyRot * Mth.DEG_TO_RAD, sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        return new Vec3(way.x * cos + way.z * sin, 0, way.z * cos - way.x * sin);
    }
    /** The way its head and tail are flung: away from a blow from the side, either way from one straight ahead. */
    static float twist(LivingEntity entity) {
        float side = (float) from(entity).x;
        return Math.abs(side) > 0.35F ? side : entity.getId() % 2 == 0 ? 0.6F : -0.6F;
    }

    /** The whole body tips away from the blow, whatever its model. */
    public static void stagger(LivingEntity entity, PoseStack pose, float partial) {
        if (entity.hurtTime <= 0 || !BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals("ucdm")) return;
        float lean = 0.24F * gives(entity) * blow(entity, partial, 0) / Math.max(1, entity.getBbWidth());
        if (lean <= 0) return;
        Vec3 from = from(entity);
        pose.translate(0, Mth.sin(lean) * entity.getBbWidth() * 0.4F, 0);   // onto the far edge of its feet, not through the ground
        pose.mulPose(Axis.XP.rotation(lean * (float) from.z));
        pose.mulPose(Axis.ZP.rotation(-lean * (float) from.x));
    }

    /** The flinch of the models animated by hand, on top of whatever they are doing. Only turns joints, so nothing comes apart. */
    public static void recoil(HierarchicalModel<?> model, LivingEntity entity, float age) {
        if (entity.hurtTime <= 0) return;
        float partial = Mth.frac(age), power = 0.4F + 0.6F * gives(entity), hit = power * blow(entity, partial, 0), late = power * blow(entity, partial, 1.5F), twist = twist(entity);
        if (hit <= 0 && late <= 0) return;
        ModelPart root = model.root(), head = part(root, "head"), jaw = part(root, "jaw"), neck = part(root, "neck"), bounce = part(root, "bounce");
        if (head != null) { head.xRot -= 0.36F * late; head.yRot += 0.3F * twist * late; head.zRot += 0.2F * twist * late; }
        if (neck != null) { neck.xRot -= 0.16F * hit; neck.yRot += 0.15F * twist * hit; }
        if (jaw != null) jaw.xRot += 0.4F * hit;
        int joint = 0;
        for (String name : TAILS) {
            ModelPart tail = part(root, name); if (tail == null) continue;
            float whip = power * blow(entity, partial, 0.8F * joint++);
            tail.xRot += 0.14F * whip; tail.yRot -= 0.32F * twist * whip;
        }
        for (int i = 0; i < ARMS.length; i++) {
            ModelPart arm = part(root, ARMS[i]); if (arm == null) continue;
            arm.zRot += out(arm, i) * 0.4F * hit; arm.xRot -= 0.35F * hit;
        }
        for (int i = 0; i < LEGS.length; i++) {
            ModelPart leg = part(root, LEGS[i]); if (leg == null) continue;
            leg.xRot += (i % 2 == 0 ? -0.38F : 0.26F) * hit;
        }
        for (int i = 0; i < WINGS.length; i++) {
            ModelPart wing = part(root, WINGS[i]); if (wing != null) wing.zRot += out(wing, i) * 0.45F * hit;
        }
        if (bounce != null) {   // the round little ones have nothing to fling: they are squashed instead
            float squash = (head == null ? 0.2F : 0.06F) * hit;
            bounce.yScale *= 1 - squash; bounce.xScale *= 1 + squash * 0.6F; bounce.zScale *= 1 + squash * 0.6F;
        }
    }
    private static float out(ModelPart limb, int index) { return Math.abs(limb.x) > 0.5F ? (limb.x < 0 ? 1 : -1) : index % 2 == 0 ? 1 : -1; }
    private static ModelPart part(ModelPart root, String name) {
        return root.getAllParts().filter(p -> p.hasChild(name)).findFirst().map(p -> p.getChild(name)).orElse(null);
    }
}
