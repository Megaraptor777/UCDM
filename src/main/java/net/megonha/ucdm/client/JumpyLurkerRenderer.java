package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.JumpyLurkerEntity;
import net.megonha.ucdm.entity.Hatchling;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The Jumpy Lurker, with the animations of its own model (Recursos/jumpy_lurker): what its legs do, or all of it as it leaps and hops
 * away, and over it what its head does. Its eyes always glow; before it spits, the venom lights up its throat from the chest to the
 * mouth. On a wall the whole of it is turned, its belly to the stone.
 */
public class JumpyLurkerRenderer extends MobRenderer<JumpyLurkerEntity, BbEntityModel<JumpyLurkerEntity>> {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/jumpy_lurker.png");
    private static final RenderType GLOW = RenderType.eyes(id("textures/entity/jumpy_lurker_glow.png"));
    /** The model is drawn in units of 0.0335 blocks (ESCALA in modelo.py). */
    private static final float SCALE = 16 * 0.0335F;
    private static final String[] NECK = {"pescoco1", "pescoco2", "cabeca"}, THROAT = {"papo1", "papo2", "mandibula", "lingua"};
    /** How much of a glance each bone of the neck does, from the chest to the head. */
    private static final float[] SHARE = {0.22F, 0.28F, 0.5F};
    /** Deep in its mouth and between its lips; hanging from a wall it bends its neck much farther back. */
    private static final Vector3f DEEP = new Vector3f(0, 41.5F, -33.83F), LIPS = new Vector3f(0, 39.2F, -41.4F);
    private static final MouthAim MOUTH = new MouthAim(NECK, new float[]{18, 22, 42}, DEEP, LIPS), FROM_WALL = new MouthAim(NECK, new float[]{42, 48, 70}, DEEP, LIPS);

    public JumpyLurkerRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/jumpy_lurker.json"), JumpyLurkerRenderer::animate), 0.8F);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, JumpyLurkerEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (beast.isInvisible()) return;
                BbModel.Pose now = getParentModel().pose(); BbModel model = getParentModel().model();
                glow(pose, buffers, model, now, "cabeca", 1);   // (its eyelids cover them)
                for (int i = 0; i < THROAT.length; i++) glow(pose, buffers, model, now, THROAT[i], throat(beast, partial, age, Math.min(i, 2)));
            }
        });
    }
    private static void glow(PoseStack pose, MultiBufferSource buffers, BbModel model, BbModel.Pose now, String bone, float level) {
        if (level <= 0.02F) return;
        int v = (int) (255 * Math.min(1, level));
        model.renderOnly(pose, buffers.getBuffer(GLOW), now, model.bone(bone), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | v << 16 | v << 8 | v);
    }
    /** How lit a stretch of its throat is, from the chest (0) to the mouth (2): the venom rises through it, and goes with the spit. */
    private static float throat(JumpyLurkerEntity beast, float partial, float age, int stretch) {
        if (beast.isDeadOrDying() || beast.action() != JumpyLurkerEntity.SPIT) return 0;
        float t = beast.ticks() + partial;
        return Mth.clamp((t - 1 - stretch * 3) / 4, 0, 1) * (1 - Mth.clamp((t - JumpyLurkerEntity.SPIT_WINDUP - stretch * 2) / 4, 0, 1)) * (0.88F + 0.12F * Mth.sin(age * 1.4F - stretch));
    }

    static void animate(JumpyLurkerEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        float young = Mth.clamp((1 - beast.getScale()) / (1 - (float) Hatchling.SIZE), 0, 1);
        if (young > 0) {   // big-headed, short-necked, with hardly any abdomen yet
            float head = 1 + 0.5F * young, belly = 1 - 0.24F * young, foot = 1 + 0.25F * young;
            pose.scale(model.bone("cabeca"), head, head, head); pose.scale(model.bone("pescoco1"), 1, 1 - 0.14F * young, 1); pose.scale(model.bone("abdomen1"), belly, belly, belly);
            for (String side : new String[]{"_e", "_d"}) { pose.scale(model.bone("mao" + side), foot, foot, foot); pose.scale(model.bone("pe_m" + side), foot, foot, foot); pose.scale(model.bone("pe_t" + side), foot, foot, foot); }
        }
        if (beast.blinks()) pose.scale(model.bone("palpebra"), 1.09F, 1, 1);
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        // what its legs do
        float leap = smooth(beast.leap(partial)), wall = smooth(beast.wall(partial)) * (1 - leap), swim = (1 - leap - wall) * smooth(beast.swim(partial)), air = (1 - leap - wall - swim) * smooth(beast.air(partial)), ground = 1 - leap - wall - swim - air;
        float pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = Mth.positiveModulo(beast.stride(partial), 1);
        model.apply(pose, "idle", age / 20 % model.length("idle"), ground * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), ground * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), ground * pace * gait);
        model.apply(pose, "climb", Mth.positiveModulo(beast.grip(partial), 1) * model.length("climb"), wall);
        model.apply(pose, "swim", age / 20 % model.length("swim"), swim);
        model.apply(pose, "fall", age / 20 % model.length("fall"), air);
        float landed = (age - beast.landed) / 20;
        if (landed >= 0 && landed < model.length("land")) model.apply(pose, "land", landed, ground * (1 - 0.5F * pace));
        if (leap > 0) {
            float since = age - beast.jumpStarted();
            if (beast.jump() == JumpyLurkerEntity.BACK) model.apply(pose, "back", Math.min(since / 20, model.length("back")), leap);
            else model.apply(pose, "leap", Math.min(JumpyLurkerEntity.leapTime(beast.jump(), beast.jump() == JumpyLurkerEntity.COIL ? since : since - JumpyLurkerEntity.LAG, beast.flight()), model.length("leap")), leap);
        }
        // and, over it, its head
        int doing = beast.shown(); float t = (age - beast.actionStarted) / 20, busy = leap, length = JumpyLurkerEntity.length(doing) / 20F;
        if ((doing == JumpyLurkerEntity.BITE || doing == JumpyLurkerEntity.SPIT) && t < length) {
            busy = Mth.clamp(Math.min(t * 6, (length - t) * 5), leap, 1);
            if (doing == JumpyLurkerEntity.BITE) {
                float far = beast.far(partial), high = beast.high(partial);
                model.apply(pose, "bite_near", t, (1 - high) * (1 - far)); model.apply(pose, "bite_far", t, (1 - high) * far); model.apply(pose, "bite_up", t, high);
            } else model.apply(pose, "spit", t, 1);
        }
        float hurt = (age - beast.hurtStarted) / 20, call = (age - beast.callStarted) / 20;
        if (call >= 0 && call < model.length("call") && busy == 0) model.apply(pose, "call", call, 1 - 0.4F * pace);
        if (hurt >= 0 && hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, 1);
        float free = (1 - busy) * (1 - 0.6F * wall) * Mth.DEG_TO_RAD, yaw = Mth.clamp(headYaw, -65, 65) * free * 0.85F, pitch = Mth.clamp(headPitch, -45, 45) * free * 0.7F;
        for (int i = 0; i < 3; i++) pose.rotate(model.bone(NECK[i]), pitch * SHARE[i], yaw * SHARE[i], 0);
        Vec3 aim = beast.ray.at(partial);
        if (aim == null) return;
        (wall > 0.5F ? FROM_WALL : MOUTH).point(beast, SCALE, model, pose, beast.ray, beast.upright(aim), partial);
        if (beast.ray.lips != null) { beast.ray.lips = beast.onWall(beast.ray.lips); beast.ray.throat = beast.onWall(beast.ray.throat); }
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override protected void setupRotations(JumpyLurkerEntity beast, PoseStack pose, float bob, float yaw, float partial, float scale) {
        super.setupRotations(beast, pose, bob, yaw, partial, scale);
        float wall = beast.wall(partial);
        if (wall <= 0) return;
        pose.translate(0, JumpyLurkerEntity.WALL_UP * wall, -JumpyLurkerEntity.WALL_AHEAD * wall);
        pose.mulPose(Axis.XP.rotationDegrees(90 * wall));
    }
    @Override protected void scale(JumpyLurkerEntity beast, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(JumpyLurkerEntity beast) { return 0; }
    @Override public ResourceLocation getTextureLocation(JumpyLurkerEntity beast) { return TEXTURE; }
    /** Its neck and its abdomen reach far past its body. */
    @Override public boolean shouldRender(JumpyLurkerEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBox().inflate(1.6)) || super.shouldRender(beast, frustum, x, y, z); }
}
