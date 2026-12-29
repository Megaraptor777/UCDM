package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.GigaLurkerEntity;
import net.megonha.ucdm.entity.Hatchling;
import net.megonha.ucdm.network.PyrotitanShakePayload;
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
 * The Giga Lurker, with the animations of its own model (Recursos/giga_lurker): what its legs do, and over it what its head and its
 * hands do. Only its yellow eyes glow. The ground shakes under its feet, and everything does when it roars.
 */
public class GigaLurkerRenderer extends MobRenderer<GigaLurkerEntity, BbEntityModel<GigaLurkerEntity>> {
    /** A unit of its model is 0.17 of a block. */
    private static final float SCALE = 0.17F * 16;
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/giga_lurker.png");
    private static final RenderType GLOW = RenderType.eyes(id("textures/entity/giga_lurker_glow.png"));
    private static final String[] NECK = {"pescoco1", "pescoco2", "pescoco3", "pescoco4", "cabeca"};
    /** How much of a glance each bone of the neck does, from the chest to the head. */
    private static final float[] SHARE = {0.1F, 0.13F, 0.16F, 0.19F, 0.42F};
    /** Its mouth, from the throat to the lips, with the jaw open. */
    private static final MouthAim MOUTH = new MouthAim(NECK, new float[]{10, 12, 14, 16, 34}, new Vector3f(0, 44.09F, -37.79F), new Vector3f(0, 43.27F, -44.34F));

    public GigaLurkerRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/giga_lurker.json"), GigaLurkerRenderer::animate), 3.6F);
        GigaLurkerEntity.tremor = (at, force) -> CameraShake.receive(new PyrotitanShakePayload(at, 12 + force * 40, force, 9));
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, GigaLurkerEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (beast.isInvisible()) return;
                BbModel model = getParentModel().model();   // (its eyelids cover them)
                model.renderOnly(pose, buffers.getBuffer(GLOW), getParentModel().pose(), model.bone("cabeca"), 0xF00000, OverlayTexture.NO_OVERLAY, -1);
            }
        });
    }

    static void animate(GigaLurkerEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        float young = Mth.clamp((1 - beast.getScale()) / (1 - (float) Hatchling.SIZE), 0, 1);
        if (young > 0) {   // big-headed, short-necked, with hardly any abdomen yet
            float head = 1 + 0.55F * young, belly = 1 - 0.26F * young, hand = 1 + 0.25F * young;
            pose.scale(model.bone("cabeca"), head, head, head); pose.scale(model.bone("pescoco1"), 1, 1 - 0.22F * young, 1); pose.scale(model.bone("abdomen1"), belly, belly, belly);
            for (String side : new String[]{"_e", "_d"}) pose.scale(model.bone("mao" + side), hand, hand, hand);
        }
        if (beast.blinks()) pose.scale(model.bone("palpebra"), 1.09F, 1, 1);
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        // what its legs do
        float swim = smooth(beast.swim(partial)), air = (1 - swim) * smooth(beast.air(partial)), ground = 1 - swim - air;
        float pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = Mth.positiveModulo(beast.stride(partial), 1);
        model.apply(pose, "idle", age / 20 % model.length("idle"), ground * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), ground * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), ground * pace * gait);
        model.apply(pose, "swim", age / 20 % model.length("swim"), swim);
        model.apply(pose, "fall", age / 20 % model.length("fall"), air);
        float landed = (age - beast.landed) / 20;
        if (landed >= 0 && landed < model.length("land")) model.apply(pose, "land", landed, ground * (1 - 0.5F * pace));
        // and, over it, its head and its hands
        int doing = beast.shown(); float t = (age - beast.actionStarted) / 20, busy = 0, length = GigaLurkerEntity.length(doing) / 20F;
        if (doing != GigaLurkerEntity.NONE && t < length) {
            busy = Mth.clamp(Math.min(t * 4, (length - t) * 3), 0, 1);
            switch (doing) {
                case GigaLurkerEntity.BITE -> bite(beast, model, pose, t, 1, partial);
                case GigaLurkerEntity.SWALLOW -> {   // from the very pose its jaws shut in
                    float still = GigaLurkerEntity.fading(t * 20);
                    if (still > 0) bite(beast, model, pose, GigaLurkerEntity.BITE_HIT / 20F, still, partial);
                    model.apply(pose, "swallow", t, 1); busy = Math.max(busy, still);
                }
                case GigaLurkerEntity.SPIT -> model.apply(pose, "spit", t, 1);
                case GigaLurkerEntity.ROAR -> model.apply(pose, "roar", t, 1);
                default -> {
                    busy *= 0.7F; float second = t - GigaLurkerEntity.CLAW_NEXT / 20F;
                    if (t < model.length("claw_d")) model.apply(pose, "claw" + GigaLurkerEntity.hand(doing, false), t, 1);
                    if (second > 0 && second < model.length("claw_d")) model.apply(pose, "claw" + GigaLurkerEntity.hand(doing, true), second, 1);
                }
            }
        }
        float hurt = (age - beast.hurtStarted) / 20, call = (age - beast.callStarted) / 20;
        if (call >= 0 && call < model.length("call") && busy == 0) model.apply(pose, "call", call, 1 - 0.4F * pace);
        if (hurt >= 0 && hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, 1);
        float free = (1 - busy) * Mth.DEG_TO_RAD, yaw = Mth.clamp(headYaw, -65, 65) * free * 0.85F, pitch = Mth.clamp(headPitch, -45, 45) * free * 0.7F;
        for (int i = 0; i < NECK.length; i++) pose.rotate(model.bone(NECK[i]), pitch * SHARE[i], yaw * SHARE[i], 0);
        Vec3 aim = beast.ray.at(partial);
        if (aim != null) MOUTH.point(beast, SCALE, model, pose, beast.ray, aim, partial);
    }
    private static void bite(GigaLurkerEntity beast, BbModel model, BbModel.Pose pose, float t, float weight, float partial) {
        float far = beast.far(partial), high = beast.high(partial);
        model.apply(pose, "bite_near", t, weight * (1 - high) * (1 - far)); model.apply(pose, "bite_far", t, weight * (1 - high) * far); model.apply(pose, "bite_up", t, weight * high);
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override protected void scale(GigaLurkerEntity beast, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(GigaLurkerEntity beast) { return 0; }
    @Override public ResourceLocation getTextureLocation(GigaLurkerEntity beast) { return TEXTURE; }
    /** Its neck and its abdomen reach far past its body. */
    @Override public boolean shouldRender(GigaLurkerEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBoxForCulling()) || super.shouldRender(beast, frustum, x, y, z); }
}
