package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.ElementalLurkerEntity;
import net.megonha.ucdm.entity.Hatchling;
import net.megonha.ucdm.entity.IceLurkerEntity;
import net.minecraft.client.Minecraft;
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
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The Ice Lurker, with the animations of its own model (Recursos/ice_lurker): what its legs do, and over it what its head and its hands
 * do. Its eyes always glow; its throat and its crests only as it breathes, from the chest to the head. The ice comes out of its mouth.
 * On a wall the whole of it is turned, its belly to the stone; dead, frost covers it before it shatters.
 */
public class IceLurkerRenderer extends MobRenderer<IceLurkerEntity, BbEntityModel<IceLurkerEntity>> {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/ice_lurker.png");
    private static final RenderType EYES = RenderType.eyes(id("textures/entity/ice_lurker_olhos.png")), COLD = RenderType.eyes(id("textures/entity/ice_lurker_frio.png")), RIME = RenderType.entityTranslucent(id("textures/entity/ice_lurker_geada.png"));
    private static final String[] NECK = {"pescoco1", "pescoco2", "pescoco3", "cabeca"};
    /** What lights up as it breathes, and how far up from its chest each of them is. */
    private static final String[] LIT = {"corpo", "peito", "pescoco1", "pescoco2", "pescoco3", "cabeca", "mandibula", "lingua"};
    private static final int[] UP = {0, 0, 1, 2, 3, 4, 4, 4};
    /** How much of a glance each bone of the neck does, from the chest to the head. */
    private static final float[] SHARE = {0.16F, 0.18F, 0.22F, 0.44F};
    /** Deep in its mouth and between its lips; hanging from a wall it bends its neck much farther back. */
    private static final Vector3f DEEP = new Vector3f(0, 40.63F, -38.63F), LIPS = new Vector3f(0, 37.82F, -47.01F);
    private static final MouthAim MOUTH = new MouthAim(NECK, new float[]{14, 16, 18, 42}, DEEP, LIPS), FROM_WALL = new MouthAim(NECK, new float[]{34, 38, 42, 70}, DEEP, LIPS);
    private static final SauronBreath.Fire ICE = new SauronBreath.Fire(IceLurkerEntity.FROST_SPEED, ElementalLurkerEntity.BREATH_RANGE, 0.3, IceLurkerEntity::frostRadius,
            new int[]{60, 130, 210, 110, 190, 240, 180, 230, 255, 245, 253, 255}, new int[]{215, 245, 255}, new int[]{200, 235, 255, 120, 185, 235}, new int[]{210, 242, 255, 110, 180, 240}, true);

    public IceLurkerRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/ice_lurker.json"), IceLurkerRenderer::animate), 1.6F);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, IceLurkerEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (beast.isInvisible()) return;
                BbModel.Pose now = getParentModel().pose(); BbModel model = getParentModel().model();
                float frosted = beast.frosted(partial);
                glow(pose, buffers.getBuffer(EYES), model, now, "cabeca", 1 - frosted);   // (its eyelids cover them)
                for (int i = 0; i < LIT.length; i++) glow(pose, buffers.getBuffer(COLD), model, now, LIT[i], lit(beast, partial, age, UP[i]));
                if (frosted > 0) model.render(pose, buffers.getBuffer(RIME), now, light, OverlayTexture.NO_OVERLAY, (int) (255 * frosted) << 24 | 0xFFFFFF);
            }
        });
    }
    private static void glow(PoseStack pose, VertexConsumer light, BbModel model, BbModel.Pose now, String bone, float level) {
        if (level <= 0.02F) return;
        int v = (int) (255 * Math.min(1, level));
        model.renderOnly(pose, light, now, model.bone(bone), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | v << 16 | v << 8 | v);
    }
    /** How lit a stretch of it is, from the chest (0) to the head (4): each catches the light a moment after the one below it. */
    private static float lit(IceLurkerEntity beast, float partial, float age, int stretch) {
        if (beast.isDeadOrDying() || beast.shown() != IceLurkerEntity.BREATH) return 0;
        float t = age - beast.actionStarted, end = IceLurkerEntity.BREATH_WINDUP + ElementalLurkerEntity.BREATH_TICKS;
        return beast.kept(partial) * Mth.clamp((t - stretch * 2.2F) / 4, 0, 1) * (1 - Mth.clamp((t - end) / 7, 0, 1)) * (0.86F + 0.14F * Mth.sin(age * 1.2F - stretch * 0.9F));
    }

    static void animate(IceLurkerEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        float young = Mth.clamp((1 - beast.getScale()) / (1 - (float) Hatchling.SIZE), 0, 1);
        if (young > 0) {   // big-headed, short-necked, with hardly any abdomen yet
            float head = 1 + 0.5F * young, belly = 1 - 0.24F * young, foot = 1 + 0.25F * young;
            pose.scale(model.bone("cabeca"), head, head, head); pose.scale(model.bone("pescoco1"), 1, 1 - 0.14F * young, 1); pose.scale(model.bone("abdomen1"), belly, belly, belly);
            for (String side : new String[]{"_e", "_d"}) { pose.scale(model.bone("mao" + side), foot, foot, foot); }
        }
        if (beast.blinks()) pose.scale(model.bone("palpebra"), 1.09F, 1, 1);
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        // what its legs do
        float wall = smooth(beast.wall(partial)), swim = (1 - wall) * smooth(beast.swim(partial)), air = (1 - wall - swim) * smooth(beast.air(partial)), ground = 1 - wall - swim - air;
        float pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = Mth.positiveModulo(beast.stride(partial), 1);
        model.apply(pose, "idle", age / 20 % model.length("idle"), ground * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), ground * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), ground * pace * gait);
        model.apply(pose, "climb", Mth.positiveModulo(beast.grip(partial), 1) * model.length("climb"), wall);
        model.apply(pose, "swim", age / 20 % model.length("swim"), swim);
        model.apply(pose, "fall", age / 20 % model.length("fall"), air);
        float landed = (age - beast.landed) / 20;
        if (landed >= 0 && landed < model.length("land")) model.apply(pose, "land", landed, ground * (1 - 0.5F * pace));
        // and, over it, its head and its hands
        int doing = beast.shown(); float t = (age - beast.actionStarted) / 20, busy = 0, length = IceLurkerEntity.length(doing) / 20F;
        if (doing != IceLurkerEntity.NONE && t < length) {
            busy = Mth.clamp(Math.min(t * 5, (length - t) * 4), 0, 1);
            if (doing == IceLurkerEntity.BITE) {
                float far = beast.far(partial), high = beast.high(partial);
                model.apply(pose, "bite_near", t, (1 - high) * (1 - far)); model.apply(pose, "bite_far", t, (1 - high) * far); model.apply(pose, "bite_up", t, high);
            } else if (doing == IceLurkerEntity.BREATH) { float kept = beast.kept(partial); model.apply(pose, "breath", t, kept * (1 - 0.8F * wall)); busy *= kept; }
            else {
                busy *= 0.7F; float second = t - IceLurkerEntity.CLAW_NEXT / 20F;
                if (t < model.length("claw_d")) model.apply(pose, "claw" + IceLurkerEntity.hand(doing, false), t, 1);
                if (second > 0) model.apply(pose, "claw" + IceLurkerEntity.hand(doing, true), second, 1);
            }
        }
        float hurt = (age - beast.hurtStarted) / 20, call = (age - beast.callStarted) / 20;
        if (call >= 0 && call < model.length("call") && busy == 0) model.apply(pose, "call", call, 1 - 0.4F * pace);
        if (hurt >= 0 && hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, 1);
        float free = (1 - busy) * (1 - 0.6F * wall) * Mth.DEG_TO_RAD, yaw = Mth.clamp(headYaw, -65, 65) * free * 0.85F, pitch = Mth.clamp(headPitch, -45, 45) * free * 0.7F;
        for (int i = 0; i < NECK.length; i++) pose.rotate(model.bone(NECK[i]), pitch * SHARE[i], yaw * SHARE[i], 0);
        Vec3 aim = beast.ray.at(partial);
        if (aim == null) return;
        (wall > 0.5F ? FROM_WALL : MOUTH).point(beast, 1, model, pose, beast.ray, beast.upright(aim), partial);
        if (beast.ray.lips != null) { beast.ray.lips = beast.onWall(beast.ray.lips); beast.ray.throat = beast.onWall(beast.ray.throat); }
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override protected void setupRotations(IceLurkerEntity beast, PoseStack pose, float bob, float yaw, float partial, float scale) {
        super.setupRotations(beast, pose, bob, yaw, partial, scale);
        float wall = beast.wall(partial);
        if (wall <= 0) return;
        pose.translate(0, IceLurkerEntity.WALL_UP * wall, -IceLurkerEntity.WALL_AHEAD * wall);
        pose.mulPose(Axis.XP.rotationDegrees(90 * wall));
    }
    @Override public void render(IceLurkerEntity beast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(beast, yaw, partial, pose, buffers, light);
        if (beast.sent.isEmpty()) return;
        SauronBreath.draw(buffers.getBuffer(SlashRenderType.BLADE), new Matrix4f(), beast.mouth().subtract(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()), new ArrayList<>(beast.sent), beast.sinceBreath(partial), beast.level().getGameTime() % 24000 + partial, ICE);
    }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(IceLurkerEntity beast) { return 0; }
    @Override public ResourceLocation getTextureLocation(IceLurkerEntity beast) { return TEXTURE; }
    /** Its neck, its abdomen and its breath reach far past its body. */
    @Override public boolean shouldRender(IceLurkerEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBox().inflate(beast.sent.isEmpty() ? 3 : 10)) || super.shouldRender(beast, frustum, x, y, z); }
}
