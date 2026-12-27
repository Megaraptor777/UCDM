package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.FlighterEntity;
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

/**
 * The Flighter, with the animations of its own model (Recursos/flighter): hovering upright, flying with its body laid flat, gliding, diving,
 * on all fours on the wrists of its wings, or asleep upside down. In the air it leans into its turns and points where it goes. Its eyes glow.
 */
public class FlighterRenderer extends MobRenderer<FlighterEntity, BbEntityModel<FlighterEntity>> {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/flighter.png");
    private static final RenderType GLOW = RenderType.eyes(id("textures/entity/flighter_glow.png"));
    private static final String[] NECK = {"pescoco1", "pescoco2", "cabeca"};
    /** How much of a glance each bone of the neck does, from the chest to the head. */
    private static final float[] SHARE = {0.24F, 0.3F, 0.46F};

    public FlighterRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/flighter.json"), FlighterRenderer::animate), 0.9F);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, FlighterEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (beast.isInvisible() || beast.blinks()) return;
                BbModel model = getParentModel().model();
                model.renderOnly(pose, buffers.getBuffer(GLOW), getParentModel().pose(), model.bone("cabeca"), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            }
        });
    }

    static void animate(FlighterEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        float young = Mth.clamp((1 - beast.getScale()) / (1 - (float) Hatchling.SIZE), 0, 1);
        if (young > 0) {   // big-headed and big-eared, short-necked, its wings still short
            float head = 1 + 0.42F * young, ear = 1 + 0.2F * young, wing = 1 - 0.18F * young, foot = 1 + 0.25F * young;
            pose.scale(model.bone("cabeca"), head, head, head); pose.scale(model.bone("pescoco1"), 1, 1 - 0.16F * young, 1);
            for (String side : new String[]{"_e", "_d"}) { pose.scale(model.bone("orelha" + side), ear, ear, ear); pose.scale(model.bone("asa3" + side), wing, wing, 1); pose.scale(model.bone("pe" + side), foot, foot, foot); }
        }
        if (beast.blinks()) pose.scale(model.bone("palpebra"), 1.09F, 1, 1);
        if (beast.isDeadOrDying()) {
            float lying = beast.lying(partial), down = Mth.clamp(lying / 3, 0, 1);
            if (down < 1) model.apply(pose, "dying", age / 20 % model.length("dying"), (1 - down) * Mth.clamp((beast.deathTime + partial) / 4, 0.25F, 1));
            if (down > 0) model.apply(pose, "dead", Math.min(lying / 20, model.length("dead")), down);
            return;
        }
        float roost = smooth(beast.roost(partial)), foot = smooth(beast.foot(partial)), dive = smooth(beast.dive(partial)), aim = smooth(beast.aim(partial)), fast = smooth(beast.fast(partial)), glide = smooth(beast.glide(partial));
        // coming down on its feet, or leaping off them: each is a whole animation of its own
        float landed = age - beast.landedAt, left = age - beast.leftAt, land = once(landed, 20 * model.length("land"), 3), leap = once(left, 20 * model.length("takeoff"), 2);
        if (land > 0) { leap = 0; model.apply(pose, "land", landed / 20, land * (1 - roost)); }
        if (leap > 0) model.apply(pose, "takeoff", left / 20, leap * (1 - roost));
        float rest = (1 - Math.max(land, leap)) * (1 - roost), air = rest * (1 - foot), ground = rest * foot;
        // on its feet
        float struck = age - beast.strikeStarted, slam = beast.shownStrike == FlighterEntity.WING_SLAM ? once(struck, 20 * model.length("slam"), 3) * foot : 0;
        if (slam > 0) { model.apply(pose, "slam", struck / 20, slam); ground *= 1 - slam; air *= 1 - slam; }
        float pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = Mth.positiveModulo(beast.stride(partial), 1);
        model.apply(pose, "stand", age / 20 % model.length("stand"), ground * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), ground * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), ground * pace * gait);
        // in the air
        float beat = Mth.positiveModulo(beast.beat(partial), 1), still = air * (1 - dive) * (1 - aim);
        model.apply(pose, "hover", beat * model.length("hover"), still * (1 - fast));
        model.apply(pose, "fly", beat * model.length("fly"), still * fast * (1 - glide));
        model.apply(pose, "glide", age / 20 % model.length("glide"), still * fast * glide);
        model.apply(pose, "aim", Mth.clamp((age - beast.aimedAt) / 20, 0, model.length("aim")), air * (1 - dive) * aim);
        model.apply(pose, "dive", age / 20 % model.length("dive"), air * dive);
        model.apply(pose, "sleep", age / 20 % model.length("sleep"), roost);
        // and, over it, its neck and its ears
        float bite = struck / 20, snap = (age - beast.snapAt) / 20, call = (age - beast.callStarted) / 20, hurt = (age - beast.hurtStarted) / 20, busy = Math.max(slam, Math.max(dive, roost));
        if (beast.shownStrike == FlighterEntity.BITE && bite >= 0 && bite < model.length("bite_low")) {
            float high = beast.high(partial);
            model.apply(pose, "bite_low", bite, 1 - high); model.apply(pose, "bite_high", bite, high);
            busy = Math.max(busy, Mth.clamp(Math.min(bite * 5, (model.length("bite_low") - bite) * 4), 0, 1));
        }
        if (snap >= 0 && snap < model.length("snap")) model.apply(pose, "snap", snap, 1);
        if (call >= 0 && call < model.length("call")) model.apply(pose, "call", call, 1 - busy);
        if (hurt >= 0 && hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, 1);
        float ear = beast.ear(partial);
        pose.rotate(model.bone(ear > 0 ? "orelha_e" : "orelha_d"), -0.32F * Math.abs(ear), 0.45F * ear, 0);
        // a glance is about the vertical, however much its body leans
        float free = (1 - busy) * Mth.DEG_TO_RAD, yaw = Mth.clamp(headYaw, -70, 70) * free * 0.85F, pitch = Mth.clamp(headPitch, -45, 50) * free * 0.7F, lean = (27.5F + 50 * fast * air) * Mth.DEG_TO_RAD * (1 - 0.5F * foot);
        for (int i = 0; i < 3; i++) pose.rotate(model.bone(NECK[i]), pitch * SHARE[i], yaw * SHARE[i] * Mth.cos(lean), -yaw * SHARE[i] * Mth.sin(lean));
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }
    /** Of an animation that plays once: how much of it is seen that many ticks into it. */
    private static float once(float ticks, float length, float in) { return ticks < 0 || ticks >= length ? 0 : Mth.clamp(Math.min(ticks / in, (length - ticks) / 4), 0, 1); }

    @Override protected void setupRotations(FlighterEntity beast, PoseStack pose, float bob, float yaw, float partial, float scale) {
        super.setupRotations(beast, pose, bob, yaw, partial, scale);
        float axis = FlighterEntity.AXIS;
        if (beast.isDeadOrDying()) {   // it spins as it falls
            float lying = beast.lying(partial), falls = lying < 0 ? 1 : 1 - Mth.clamp(lying / 3, 0, 1), t = beast.deathTime + partial;
            pose.translate(0, -FlighterEntity.AIR_DROP * falls * Mth.clamp(t / 4, 0, 1), 0);
            if (lying < 0) { pose.translate(0, axis, 0); pose.mulPose(Axis.YP.rotationDegrees(t * Math.min(t, 14) * 1.1F)); pose.translate(0, -axis, 0); }
            return;
        }
        float foot = smooth(beast.foot(partial)), roost = smooth(beast.roost(partial)), dive = smooth(beast.dive(partial)), aim = smooth(beast.aim(partial)), fast = smooth(beast.fast(partial));
        float leap = once(bob - beast.leftAt, 16, 2), air = (1 - foot) * (1 - roost) * (1 - leap);
        if (air > 0) {
            float up = -beast.divePitch() * Math.max(dive, 0.35F * aim) + beast.climb(partial) * (0.2F + 0.55F * fast) * (1 - dive) * (1 - aim);
            pose.translate(0, axis, 0);
            pose.mulPose(Axis.XP.rotationDegrees(up * air)); pose.mulPose(Axis.ZP.rotationDegrees(-beast.bank(partial) * air * (0.6F + 0.4F * fast)));
            pose.translate(0, -axis - FlighterEntity.AIR_DROP * air, 0);
        }
        if (roost > 0) pose.translate(0, -FlighterEntity.ROOST_DROP * roost, 0);
    }
    /** It falls and lies with its own animations, not with the vanilla flip. */
    @Override protected float getFlipDegrees(FlighterEntity beast) { return 0; }
    @Override public ResourceLocation getTextureLocation(FlighterEntity beast) { return TEXTURE; }
    /** Its wings reach far past its body. */
    @Override public boolean shouldRender(FlighterEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBox().inflate(2.5)) || super.shouldRender(beast, frustum, x, y, z); }
}
