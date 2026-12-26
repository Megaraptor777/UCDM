package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.ElementalLurkerEntity;
import net.megonha.ucdm.entity.FireLurkerEntity;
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
 * The Fire Lurker, with the animations of its own model (Recursos/fire_lurker): what its legs do, and over it what each of its heads
 * does. Its eyes always glow; the throat of a head that is about to breathe lights up from the chest to the mouth. The fire comes out
 * of that mouth. On a wall the whole of it is turned, its belly to the stone.
 */
public class FireLurkerRenderer extends MobRenderer<FireLurkerEntity, BbEntityModel<FireLurkerEntity>> {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/fire_lurker.png");
    private static final RenderType GLOW = RenderType.eyes(id("textures/entity/fire_lurker_glow.png"));
    private static final String[] SIDE = {"_e", "_d"};
    private static final String[][] NECK = {{"pescoco1_e", "pescoco2_e", "cabeca_e"}, {"pescoco1_d", "pescoco2_d", "cabeca_d"}}, THROAT = {{"pescoco1_e", "pescoco2_e", "mandibula_e", "lingua_e"}, {"pescoco1_d", "pescoco2_d", "mandibula_d", "lingua_d"}};
    private static final MouthAim[] MOUTH = {mouth(0, -1), mouth(1, 1)};
    private static MouthAim mouth(int head, float side) { return new MouthAim(NECK[head], new float[]{20, 24, 46}, new Vector3f(8.9F * side, 44.75F, -34.9F), new Vector3f(10 * side, 40.05F, -41.8F)); }
    private static final SauronBreath.Fire FIRE = new SauronBreath.Fire(FireLurkerEntity.FLAME_SPEED, ElementalLurkerEntity.BREATH_RANGE, 0.3, FireLurkerEntity::flameRadius,
            new int[]{170, 20, 6, 246, 72, 12, 255, 148, 30, 255, 232, 150}, new int[]{255, 190, 80}, new int[]{255, 140, 34, 206, 36, 10}, new int[]{255, 150, 36, 222, 34, 6}, true);

    public FireLurkerRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/fire_lurker.json"), FireLurkerRenderer::animate), 1.6F);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, FireLurkerEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (beast.isInvisible()) return;
                BbModel.Pose now = getParentModel().pose(); BbModel model = getParentModel().model();
                for (int head = 0; head < 2; head++) {
                    glow(pose, buffers, model, now, "cabeca" + SIDE[head], 1);   // (its eyelids cover them)
                    for (int i = 0; i < THROAT[head].length; i++) glow(pose, buffers, model, now, THROAT[head][i], throat(beast, partial, age, head, Math.min(i, 2)));
                }
            }
        });
    }
    private static void glow(PoseStack pose, MultiBufferSource buffers, BbModel model, BbModel.Pose now, String bone, float level) {
        if (level <= 0.02F) return;
        int v = (int) (255 * Math.min(1, level));
        model.renderOnly(pose, buffers.getBuffer(GLOW), now, model.bone(bone), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | v << 16 | v << 8 | v);
    }
    /** How lit a stretch of that throat is, from the chest (0) to the mouth (2): each catches the light a moment after the one below it. */
    private static float throat(FireLurkerEntity beast, float partial, float age, int head, int stretch) {
        if (beast.isDeadOrDying() || !FireLurkerEntity.kindled(beast.action(), head)) return 0;
        float t = beast.ticks() + partial, end = FireLurkerEntity.BREATH_WINDUP + ElementalLurkerEntity.BREATH_TICKS;
        return Mth.clamp((t - stretch * 4) / 4, 0, 1) * (1 - Mth.clamp((t - end) / 7, 0, 1)) * (0.86F + 0.14F * Mth.sin(age * 1.5F - stretch * 1.1F));
    }

    static void animate(FireLurkerEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        for (int head = 0; head < 2; head++) if (beast.blinks(head)) pose.scale(model.bone("palpebra" + SIDE[head]), 1.09F, 1, 1);
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        // what its legs do
        float wall = smooth(beast.wall(partial)), swim = (1 - wall) * smooth(beast.swim(partial)), ground = 1 - wall - swim, pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = Mth.positiveModulo(beast.stride(partial), 1);
        model.apply(pose, "idle", age / 20 % model.length("idle"), ground * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), ground * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), ground * pace * gait);
        model.apply(pose, "climb", Mth.positiveModulo(beast.grip(partial), 1) * model.length("climb"), wall);
        model.apply(pose, "swim", age / 20 % model.length("swim"), swim);
        // and, over it, its heads and its claws
        int doing = beast.shown(); float t = (age - beast.actionStarted) / 20; float[] busy = new float[2];
        if (doing != FireLurkerEntity.NONE && t * 20 < FireLurkerEntity.length(doing)) {
            float held = Math.min(1, Math.min(t * 5, (FireLurkerEntity.length(doing) / 20F - t) * 4));
            if (doing == FireLurkerEntity.CLAW) { model.apply(pose, "claw", t, 1); busy[0] = busy[1] = held * 0.7F; }
            else if (doing < FireLurkerEntity.CLAW) {
                int head = doing - FireLurkerEntity.BITE; String side = SIDE[head]; float far = beast.far(partial), high = beast.high(partial);
                model.apply(pose, "bite_near" + side, t, (1 - high) * (1 - far)); model.apply(pose, "bite_far" + side, t, (1 - high) * far); model.apply(pose, "bite_up" + side, t, high);
                busy[head] = held;
            } else for (int head = 0; head < 2; head++) if (FireLurkerEntity.kindled(doing, head)) { model.apply(pose, "breath" + SIDE[head], t, 1); busy[head] = held * 0.5F; }
        }
        float snap = (age - beast.snapStarted) / 20, hurt = (age - beast.hurtStarted) / 20, quarrel = 0;
        if (snap < model.length("snap") && doing(beast)) { quarrel = Math.min(1, Math.min(snap * 4, (model.length("snap") - snap) * 3)); model.apply(pose, "snap", snap, 1); }
        if (hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, 1);
        for (int head = 0; head < 2; head++) {
            float free = (1 - busy[head]) * (1 - quarrel) * (1 - 0.6F * wall) * Mth.DEG_TO_RAD, yaw = beast.lookYaw(head, partial) * free * 0.85F, pitch = beast.lookPitch(head, partial) * free * 0.7F;
            for (int i = 0; i < 3; i++) pose.rotate(model.bone(NECK[head][i]), pitch * SHARE[i], yaw * SHARE[i], 0);
            Vec3 aim = beast.ray[head].at(partial);
            if (aim != null) MOUTH[head].point(beast, 1, model, pose, beast.ray[head], aim, partial);
        }
    }
    /** How much of a glance each bone of the neck does, from the chest to the head. */
    private static final float[] SHARE = {0.22F, 0.28F, 0.5F};
    private static boolean doing(FireLurkerEntity beast) { return beast.action() == FireLurkerEntity.NONE; }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override protected void setupRotations(FireLurkerEntity beast, PoseStack pose, float bob, float yaw, float partial, float scale) {
        super.setupRotations(beast, pose, bob, yaw, partial, scale);
        float wall = beast.wall(partial);
        if (wall <= 0) return;
        pose.translate(0, FireLurkerEntity.WALL_UP * wall, -FireLurkerEntity.WALL_AHEAD * wall);
        pose.mulPose(Axis.XP.rotationDegrees(90 * wall));
    }
    @Override public void render(FireLurkerEntity beast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(beast, yaw, partial, pose, buffers, light);
        for (int head = 0; head < 2; head++) {
            if (beast.sent.get(head).isEmpty()) continue;
            Vec3 mouth = beast.ray[head].throat != null ? beast.ray[head].throat : beast.worldMouth(head);
            SauronBreath.draw(buffers.getBuffer(SlashRenderType.BLADE), new Matrix4f(), mouth.subtract(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()), new ArrayList<>(beast.sent.get(head)), beast.sinceFire(head, partial), beast.level().getGameTime() % 24000 + partial + head * 7, FIRE);
        }
    }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(FireLurkerEntity beast) { return 0; }
    @Override public ResourceLocation getTextureLocation(FireLurkerEntity beast) { return TEXTURE; }
    /** Its necks, its abdomen and its fire reach far past its body. */
    @Override public boolean shouldRender(FireLurkerEntity beast, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(beast.getBoundingBox().inflate(beast.sent.get(0).isEmpty() && beast.sent.get(1).isEmpty() ? 3 : 10)) || super.shouldRender(beast, frustum, x, y, z);
    }
}
