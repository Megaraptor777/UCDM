package net.megonha.ucdm.client.bb;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/** An EntityModel drawing a {@link BbModel}; each frame {@link Animator} poses it from the entity's state. */
public class BbEntityModel<T extends Entity> extends EntityModel<T> {
    @FunctionalInterface
    public interface Animator<T> {
        void animate(T entity, BbModel model, BbModel.Pose pose, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch);
    }

    private final ResourceLocation id;
    private final Animator<T> animator;
    private BbModel model;
    private BbModel.Pose pose;
    private String hidden;

    public BbEntityModel(ResourceLocation id, Animator<T> animator) { this.id = id; this.animator = animator; }

    public BbModel model() {
        if (model == null) { model = BbModel.get(id); pose = model.newPose(); }
        return model;
    }
    public BbModel.Pose pose() { model(); return pose; }
    /** Leaves out that bone and what hangs from it until told otherwise (null). */
    public void hide(String bone) { hidden = bone; }

    @Override public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        BbModel model = model();
        pose.reset();
        animator.animate(entity, model, pose, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        if (hidden != null) pose.scale(model.bone(hidden), 0, 0, 0);
    }
    @Override public void renderToBuffer(PoseStack stack, VertexConsumer vertices, int light, int overlay, int color) {
        model().render(stack, vertices, pose, light, overlay, color);
    }
}
