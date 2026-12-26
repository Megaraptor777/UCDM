package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.SnakarrotEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** The Snakarrot: what rears up is animated by its own model (Recursos/snakarrot); what lies on the ground follows its trail (see SerpentBody). */
public class SnakarrotRenderer extends MobRenderer<SnakarrotEntity, BbEntityModel<SnakarrotEntity>> {
    /** Of a model unit, in sixteenths of a block (see modelo.py). */
    private static final float SCALE = 1.6F, UNIT = 10;
    private static final ResourceLocation TEXTURE = texture("snakarrot");
    private static final RenderType EYES = RenderType.eyes(texture("snakarrot_glow"));
    private static final Vec3[] PICTURE = new net.megonha.ucdm.entity.SerpentBody(SnakarrotEntity.FRONT, SnakarrotEntity.SEGMENTS).picture();
    /** Half of how tall each segment is, in blocks (GOMOS in modelo.py), and its tip. */
    private static final float[] HALF = {0.39F, 0.37F, 0.35F, 0.325F, 0.3F, 0.275F, 0.25F, 0.22F, 0.185F, 0.13F, 0.08F, 0.08F};
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }

    public SnakarrotRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/snakarrot.json"), SnakarrotRenderer::animate), 1);
        addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return EYES; } });
    }

    static void animate(SnakarrotEntity snake, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - snake.tickCount; boolean dies = snake.isDeadOrDying();
        float dying = dies ? (snake.deathTime + partial) / 20 : 0, coiling = dies ? smooth(Mth.clamp((dying - 0.35F) / 1.3F, 0, 1)) : 0;
        float turned = lay(snake, model, pose, partial, 1 - coiling);
        pose.hide(model.bone("veneno"), !snake.drips());
        boolean picture = !snake.isAddedToLevel(); float frill = picture ? 1 : snake.frill(partial);   // in books and screens, as it looks when it hunts
        if (dies) {   // its frill springs open one last time as it stiffens
            model.apply(pose, "juba", Mth.lerp(Mth.clamp(dying / 0.2F, 0, 1), frill, 1), 1);
            model.apply(pose, "death", Math.min(dying, model.length("death")), 1);
        } else {
            float acts = smooth(snake.acts(partial)), rest = 1 - acts, pace = smooth(snake.pace(partial)), hunt = picture ? 1 : smooth(snake.hunt(partial)), wave = snake.body.waves();
            model.apply(pose, "idle", age / 20, rest * (1 - pace));
            model.apply(pose, "slither", wave, rest * pace * (1 - hunt));
            model.apply(pose, "chase", wave, rest * pace * hunt);
            model.apply(pose, "calma", 0, rest * (1 - hunt));
            if (acts > 0) snake.strikes((strike, weight) -> model.apply(pose, strike, Math.min(snake.actsFor(partial) / 20, model.length(strike) - 0.001F), weight * acts));
            float hissing = (age - snake.hissStarted) / 20; if (hissing >= 0 && hissing < 1.3F) model.apply(pose, "hiss", hissing, rest);
            model.apply(pose, "juba", frill, 1);
            float shake = hissing >= 0 && hissing < 1.3F ? Mth.clamp((1.3F - hissing) * 2, 0.2F, 1) : 0.2F + 0.8F * Mth.clamp(acts * (12 - snake.actsFor(partial)) / 4, 0, 1);
            model.apply(pose, "treme", age / 20, shake * hunt);
            if (snake.hurtTime > 0) model.apply(pose, "flinch", (10 - snake.hurtTime + partial) / 20, 1);
            float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * (1 - acts), pitch = Mth.clamp(headPitch, -35, 35) * Mth.DEG_TO_RAD * (1 - acts);
            pose.rotate(model.bone("pescoco1"), 0, yaw * 0.2F, 0); pose.rotate(model.bone("pescoco2"), pitch * 0.3F, yaw * 0.3F, 0); pose.rotate(model.bone("cabeca"), pitch * 0.7F, yaw * 0.5F, 0);
        }
        // the elbow points where the body on the ground goes; from there up, it faces its way again
        int column = model.bone("coluna");
        model.orient(pose, new int[]{column}, new Quaternionf[]{new Quaternionf().rotationY(-turned).mul(model.turned(pose, column))});
    }
    /** Sets each segment on the ground along the trail; {@code winds} is how much of its bends it keeps. Returns how far the elbow is turned. */
    private static float lay(SnakarrotEntity snake, BbModel model, BbModel.Pose pose, float partial, float winds) {
        Vec3[] joints = snake.body.joints(partial); float[] x = new float[SnakarrotEntity.SEGMENTS.length + 1], y = new float[x.length], z = new float[x.length];
        double px = Mth.lerp(partial, snake.xOld, snake.getX()), py = Mth.lerp(partial, snake.yOld, snake.getY()), pz = Mth.lerp(partial, snake.zOld, snake.getZ());
        float yaw = Mth.rotLerp(partial, snake.yBodyRotO, snake.yBodyRot) * Mth.DEG_TO_RAD, sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        for (int i = 0; i < x.length; i++) {   // into the model's space: x to its left, y down, z back
            if (joints == null) { x[i] = (float) -PICTURE[i].x; y[i] = (float) -PICTURE[i].y; z[i] = (float) -PICTURE[i].z; }
            else { double dx = joints[i].x - px, dz = joints[i].z - pz; x[i] = (float) (dx * cos + dz * sin); y[i] = (float) (py - joints[i].y); z[i] = (float) (dx * sin - dz * cos); }
            y[i] -= HALF[i];
        }
        float first = (float) Mth.atan2(x[0], z[0]);
        pose.rotate(model.bone("giro"), 0, first, 0); pose.move(model.bone("corpo1"), 0, Mth.clamp(y[0] + HALF[0], -0.3F, 0.3F) * UNIT, 0);
        int[] chain = new int[x.length - 1]; Quaternionf[] ends = new Quaternionf[chain.length]; float before = 0, along = 0;
        for (int i = 0; i < chain.length; i++) {
            chain[i] = model.bone("corpo" + (i + 1));
            float dx = x[i + 1] - x[i], dy = y[i + 1] - y[i], dz = z[i + 1] - z[i], flat = Mth.sqrt(dx * dx + dz * dz), heading = (float) Mth.atan2(dx, dz);
            along = i == 0 ? heading : along + wrap(heading - before) * winds; before = heading;
            float slope = (float) (Mth.atan2(-dy, flat) - Mth.atan2(HALF[i + 1] - HALF[i], SnakarrotEntity.SEGMENTS[i]));
            ends[i] = new Quaternionf().rotationYXZ(along, slope, 0);
        }
        model.orient(pose, chain, ends);
        return first;
    }
    private static float wrap(float angle) { return Mth.wrapDegrees(angle * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD; }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    /** It dies with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(SnakarrotEntity snake) { return 0; }
    @Override protected void scale(SnakarrotEntity snake, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    /** Its body lies far behind its hitbox. */
    @Override public boolean shouldRender(SnakarrotEntity snake, Frustum frustum, double x, double y, double z) { return frustum.isVisible(snake.getBoundingBox().inflate(8, 2, 8)) || super.shouldRender(snake, frustum, x, y, z); }
    @Override public ResourceLocation getTextureLocation(SnakarrotEntity snake) { return TEXTURE; }
}
