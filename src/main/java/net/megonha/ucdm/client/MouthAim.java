package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.RayAim;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A mouth a ray comes out of: the neck bends, bone by bone, and then the head, until the middle of the open jaws, from the throat out
 * between the teeth, points right at what the ray strikes, however near it is.
 *
 * @param chain  the neck from its base to the head, each bone the parent of the next
 * @param most   how far each of them turns from where the animation has it, in degrees
 * @param throat deep in the mouth, and {@code lips} between the lips with the jaw as open as it is for the ray, as Blockbench has them in the head
 */
record MouthAim(String[] chain, float[] most, Vector3f throat, Vector3f lips) {
    private static final int LOOKS = 5;

    /** Turns the neck and the head as far as the ray has them aim, and leaves in {@code ray} where the mouth ended up. */
    void point(LivingEntity entity, float scale, BbModel model, BbModel.Pose pose, RayAim ray, Vec3 target, float partial) {
        float weight = ray.turn(partial), size = scale * entity.getScale(), turned = (Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot) - 180) * Mth.DEG_TO_RAD;
        if (weight <= 0) return;
        Vec3 feet = entity.getPosition(partial), away = target.subtract(feet);
        Vector3f aim = new Vector3f((float) away.x, (float) away.y, (float) away.z).rotateY(turned);
        aim.set(-aim.x / size, 1.501F - aim.y / size, aim.z / size);   // in the model's space
        int n = chain.length; int[] bones = new int[n];
        Quaternionf[] was = new Quaternionf[n], own = new Quaternionf[n], ends = new Quaternionf[n];
        for (int k = 0; k < n; k++) { bones[k] = model.bone(chain[k]); was[k] = model.own(pose, bones[k]); own[k] = new Quaternionf(was[k]); }
        Quaternionf root = model.turned(pose, bones[0]).mul(new Quaternionf(was[0]).conjugate());
        Vector3f middle = new Vector3f(throat.x - lips.x, throat.y - lips.y, lips.z - throat.z).normalize();
        for (int look = 0; look < LOOKS; look++) for (int k = 0; k < n; k++) {   // the mouth moves as the neck bends: a few more looks settle it
            follow(root, own, ends);
            model.orient(pose, bones, ends);
            Vector3f way = new Vector3f(aim).sub(at(model, pose, bones[n - 1], throat)), out = ends[n - 1].transform(new Vector3f(middle));
            if (way.lengthSquared() < 1e-6F) break;
            // each bone takes its share of what is left to turn, and the head the rest
            Quaternionf turn = new Quaternionf().slerp(new Quaternionf().rotationTo(out, way.normalize()), 1F / (n - k));
            Quaternionf parent = k == 0 ? root : ends[k - 1];
            own[k] = limit(was[k], new Quaternionf(parent).conjugate().mul(turn).mul(ends[k]).normalize(), most[k] * Mth.DEG_TO_RAD);
        }
        for (int k = 0; k < n; k++) own[k] = new Quaternionf(was[k]).slerp(own[k], weight);
        follow(root, own, ends);
        model.orient(pose, bones, ends);
        ray.throat = world(at(model, pose, bones[n - 1], throat), feet, size, turned);
        ray.lips = world(at(model, pose, bones[n - 1], lips), feet, size, turned);
    }
    /** Moves {@code stack}, in the model's space, to the throat. */
    void toThroat(PoseStack stack, BbModel model, BbModel.Pose pose) { model.transformTo(stack, pose, model.bone(chain[chain.length - 1]), throat.x, throat.y, throat.z); }

    private static void follow(Quaternionf root, Quaternionf[] own, Quaternionf[] ends) {
        for (int k = 0; k < own.length; k++) ends[k] = new Quaternionf(k == 0 ? root : ends[k - 1]).mul(own[k]);
    }
    private static Quaternionf limit(Quaternionf from, Quaternionf to, float most) {
        float turn = 2 * (float) Math.acos(Math.min(1, Math.abs(from.dot(to))));
        return turn <= most ? to : new Quaternionf(from).slerp(to, most / turn);
    }
    private static Vector3f at(BbModel model, BbModel.Pose pose, int head, Vector3f point) {
        PoseStack stack = new PoseStack(); model.transformTo(stack, pose, head, point.x, point.y, point.z);
        return stack.last().pose().transformPosition(new Vector3f());
    }
    private static Vec3 world(Vector3f at, Vec3 feet, float size, float turned) {
        Vector3f out = new Vector3f(-at.x * size, (1.501F - at.y) * size, at.z * size).rotateY(-turned);
        return feet.add(out.x, out.y, out.z);
    }
}
