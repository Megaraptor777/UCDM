package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BoongalongEntity;
import net.megonha.ucdm.entity.Hatchling;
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
 * The Boongalong, with the animations of its own model (Recursos/boongalong): what its legs do, or all of it as it leaps out of the lava,
 * and over it what its head and its sail do. Its eyes always glow; its sail only does when it is about to spit, storey by storey from its
 * back to its tips, and goes out from the tips down. The fire comes out from between its teeth.
 */
public class BoongalongRenderer extends MobRenderer<BoongalongEntity, BbEntityModel<BoongalongEntity>> {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static RenderType glow(String name) { return RenderType.eyes(id("textures/entity/boongalong_" + name + ".png")); }
    private static final ResourceLocation TEXTURE = id("textures/entity/boongalong.png");
    private static final RenderType EYES = glow("olho"), THROAT = glow("boca");
    /** From its back to its tips. */
    private static final RenderType[] SAIL = {glow("vela1"), glow("vela2"), glow("vela3"), glow("vela4")};
    /** The model is drawn in units of 0.056 blocks (ESCALA in modelo.py). */
    private static final float SCALE = 16 * 0.056F;
    private static final String[] NECK = {"pescoco1", "pescoco2", "cabeca"};
    /** How much of a glance each bone of the neck does, from the chest to the head. */
    private static final float[] SHARE = {0.22F, 0.28F, 0.5F};
    /** Deep in its mouth and between its lips, midway between its jaws as open as they are for the fire. */
    private static final MouthAim MOUTH = new MouthAim(NECK, new float[]{16, 18, 34}, new Vector3f(0, 18.38F, -22.55F), new Vector3f(0, 14.82F, -28.02F));
    private static final SauronBreath.Fire FIRE = new SauronBreath.Fire(BoongalongEntity.FLAME_SPEED, BoongalongEntity.FLAME_RANGE, 0.25, BoongalongEntity::flameRadius,
            new int[]{190, 18, 30, 250, 62, 22, 255, 140, 30, 255, 226, 150}, new int[]{255, 176, 80}, new int[]{255, 120, 40, 206, 24, 30}, new int[]{255, 130, 40, 226, 20, 40}, true);

    public BoongalongRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/boongalong.json"), BoongalongRenderer::animate), 0.8F);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, BoongalongEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (beast.isInvisible()) return;
                shine(pose, buffers, EYES, 1);   // (its eyelids cover them)
                shine(pose, buffers, THROAT, throat(beast, partial, age));
                for (int storey = 0; storey < SAIL.length; storey++) shine(pose, buffers, SAIL[storey], sail(beast, partial, age, storey));
            }
            private void shine(PoseStack pose, MultiBufferSource buffers, RenderType type, float level) {
                if (level <= 0.02F) return;
                int v = (int) (255 * Math.min(1, level));
                getParentModel().renderToBuffer(pose, buffers.getBuffer(type), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | v << 16 | v << 8 | v);
            }
        });
    }
    /** How lit its mouth is: a moment before the fire, and until it ends. */
    private static float throat(BoongalongEntity beast, float partial, float age) {
        if (beast.isDeadOrDying() || beast.action() != BoongalongEntity.SPIT) return 0;
        float t = beast.ticks() + partial;
        return Mth.clamp((t - 8) / 6, 0, 1) * (1 - Mth.clamp((t - BoongalongEntity.SPIT_WINDUP - BoongalongEntity.FLAME_TICKS) / 5, 0, 1)) * (0.88F + 0.12F * Mth.sin(age * 1.5F));
    }
    /** How lit a storey of its sail is, from its back (0) to its tips (3). As it dies, one last flicker. */
    private static float sail(BoongalongEntity beast, float partial, float age, int storey) {
        float flicker = 0.88F + 0.12F * Mth.sin(age * 1.3F - storey * 1.1F);
        if (beast.isDeadOrDying()) { float t = beast.deathTime + partial; return 0.75F * Mth.clamp(t / 4, 0, 1) * (1 - Mth.clamp((t - 6 - (3 - storey) * 7) / 9, 0, 1)) * (0.7F + 0.3F * Mth.sin(age * 1.9F - storey)); }
        if (beast.action() != BoongalongEntity.SPIT) return 0;
        float t = beast.ticks() + partial, end = BoongalongEntity.SPIT_WINDUP + BoongalongEntity.FLAME_TICKS - 6 + (3 - storey) * 3;
        return Mth.clamp((t - storey * 4) / 4, 0, 1) * (1 - Mth.clamp((t - end) / 5, 0, 1)) * flicker;
    }

    static void animate(BoongalongEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        float young = Mth.clamp((1 - beast.getScale()) / (1 - (float) Hatchling.SIZE), 0, 1);
        if (young > 0) {   // big-headed, with a small sail yet
            float head = 1 + 0.4F * young, sail = 1 - 0.4F * young;
            pose.scale(model.bone("cabeca"), head, head, head);
            for (int i = 1; i <= 6; i++) pose.scale(model.bone("vela" + i), 1, sail, 1);
        }
        if (beast.blinks()) pose.scale(model.bone("palpebra"), 1.09F, 1, 1);
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        // what its legs do
        float all = smooth(beast.whole(partial)), wet = (1 - all) * smooth(beast.swim(partial)), lurk = wet * smooth(beast.lurk(partial)), air = (1 - all - wet) * smooth(beast.air(partial)), ground = 1 - all - wet - air;
        float pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = Mth.positiveModulo(beast.stride(partial), 1);
        model.apply(pose, "idle", age / 20 % model.length("idle"), ground * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), ground * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), ground * pace * gait);
        model.apply(pose, "swim", age / 20 % model.length("swim"), wet - lurk);
        model.apply(pose, "lurk", age / 20 % model.length("lurk"), lurk);
        model.apply(pose, "fall", age / 20 % model.length("fall"), air);
        float landed = (age - beast.landed) / 20;
        if (landed >= 0 && landed < model.length("land")) model.apply(pose, "land", landed, ground * (1 - 0.5F * pace));
        if (all > 0) {
            float since = age - beast.bodyStarted(); int body = beast.body();
            if (body == BoongalongEntity.BRACE) model.apply(pose, "brace", Math.min(since / 20, model.length("brace")), all);
            else model.apply(pose, "leap", Math.min(BoongalongEntity.leapTime(body, body == BoongalongEntity.COIL ? since : since - BoongalongEntity.LAG, beast.flight()), model.length("leap")), all);
        }
        // and, over it, its head and its sail
        int doing = beast.shown(); float t = (age - beast.actionStarted) / 20, ram = smooth(beast.ram(partial)), busy = Math.max(all, ram), length = BoongalongEntity.length(doing) / 20F;
        if (ram > 0) model.apply(pose, "ram", age / 20 % model.length("ram"), ram);
        if (!BoongalongEntity.whole(doing) && t < length) {
            busy = Mth.clamp(Math.min(t * 6, (length - t) * 5), busy, 1);
            if (doing == BoongalongEntity.BITE) {
                float far = beast.far(partial), high = beast.high(partial);
                model.apply(pose, "bite_near", t, (1 - high) * (1 - far)); model.apply(pose, "bite_far", t, (1 - high) * far); model.apply(pose, "bite_up", t, high);
            } else model.apply(pose, doing == BoongalongEntity.SPIT ? "spit" : "toss", t, doing == BoongalongEntity.TOSS ? 1 - ram : 1);
        }
        float hurt = (age - beast.hurtStarted) / 20, call = (age - beast.callStarted) / 20;
        if (call >= 0 && call < model.length("call") && busy == 0) model.apply(pose, "call", call, 1);
        if (hurt >= 0 && hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, 1);
        float free = (1 - busy) * (1 - 0.5F * lurk) * Mth.DEG_TO_RAD, yaw = Mth.clamp(headYaw, -60, 60) * free * 0.85F, pitch = Mth.clamp(headPitch, -40, 40) * free * 0.7F;
        for (int i = 0; i < 3; i++) pose.rotate(model.bone(NECK[i]), pitch * SHARE[i], yaw * SHARE[i], 0);
        Vec3 aim = beast.ray.at(partial);
        if (aim != null) MOUTH.point(beast, SCALE, model, pose, beast.ray, aim, partial);
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override public void render(BoongalongEntity beast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(beast, yaw, partial, pose, buffers, light);
        if (beast.sent.isEmpty()) return;
        Vec3 mouth = beast.ray.throat != null ? beast.ray.throat : beast.mouth();
        SauronBreath.draw(buffers.getBuffer(SlashRenderType.BLADE), new Matrix4f(), mouth.subtract(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()), new ArrayList<>(beast.sent), beast.sinceFire(partial), beast.level().getGameTime() % 24000 + partial, FIRE);
    }
    @Override protected void scale(BoongalongEntity beast, PoseStack pose, float partial) { pose.scale(SCALE, SCALE, SCALE); }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(BoongalongEntity beast) { return 0; }
    @Override public ResourceLocation getTextureLocation(BoongalongEntity beast) { return TEXTURE; }
    /** Its neck, its tail, its sail and its fire reach far past its body. */
    @Override public boolean shouldRender(BoongalongEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBox().inflate(beast.sent.isEmpty() ? 2.2 : 7)) || super.shouldRender(beast, frustum, x, y, z); }
}
