package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.MonsterUpdate8;
import net.megonha.ucdm.entity.ShogallaEntity;
import net.megonha.ucdm.network.PyrotitanShakePayload;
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
 * The Shogalla, with the animations of its own model (Recursos/shogalla). Its eyes always glow; its spines light up one row after
 * another, from the tail to the head, before it breathes fire, and its throat before each fireball. The flame comes out of its open mouth.
 */
public class ShogallaRenderer extends MobRenderer<ShogallaEntity, BbEntityModel<ShogallaEntity>> {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/shogalla.png");
    private static final RenderType GLOW = RenderType.eyes(id("textures/entity/shogalla_glow.png"));
    private static final String[] NECK = {"pescoco1", "pescoco2", "pescoco3", "cabeca"}, THROAT = {"pescoco1", "pescoco2", "pescoco3", "lingua"};
    /** The spines from the tip of the tail to the top of the head. */
    private static final String[][] SPINES = {{"esp_cauda_e_d", "esp_cauda_e_e"}, {"esp_cauda_d_d", "esp_cauda_d_e"}, {"esp_cauda_c_d", "esp_cauda_c_e"}, {"esp_cauda_b_d", "esp_cauda_b_e"}, {"esp_cauda_a_d", "esp_cauda_a_e"},
            {"esp_costas_c_d", "esp_costas_c_e"}, {"esp_costas_b_d", "esp_costas_b_e"}, {"esp_costas_a_d", "esp_costas_a_e"}, {"esp_pescoco"}, {"esp_nuca_b"}, {"esp_nuca"}, {"esp_crista"}};
    private static final MouthAim MOUTH = new MouthAim(NECK, new float[]{14, 16, 18, 46}, new Vector3f(0, 63.4F, -15.5F), new Vector3f(0, 60.2F, -24.5F));
    private static final SauronBreath.Fire FIRE = new SauronBreath.Fire(ShogallaEntity.FLAME_SPEED, ShogallaEntity.FLAME_RANGE, 0.5, ShogallaEntity::flameRadius,
            new int[]{150, 22, 8, 236, 74, 14, 255, 150, 38, 255, 238, 176}, new int[]{255, 196, 92}, new int[]{255, 150, 40, 214, 44, 14}, new int[]{255, 156, 40, 226, 40, 8}, true);

    public ShogallaRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/shogalla.json"), ShogallaRenderer::animate), 4);
        ShogallaEntity.tremor = (at, force) -> CameraShake.receive(new PyrotitanShakePayload(at, 14 + force * 36, force, 9));
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, ShogallaEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (beast.isInvisible()) return;
                BbModel.Pose now = getParentModel().pose(); BbModel model = getParentModel().model();
                float dying = beast.isDeadOrDying() ? beast.deathTime + partial : 0;
                glow(pose, buffers, model, now, "cabeca", 1 - Mth.clamp((dying - 20) / 30, 0, 1));
                float throat = throat(beast, partial, dying);
                for (String bone : THROAT) glow(pose, buffers, model, now, bone, throat);
                for (int i = 0; i < SPINES.length; i++) { float lit = spine(beast, partial, age, i, dying); for (String bone : SPINES[i]) glow(pose, buffers, model, now, bone, lit); }
            }
        });
    }
    private static void glow(PoseStack pose, MultiBufferSource buffers, BbModel model, BbModel.Pose now, String bone, float level) {
        if (level <= 0.02F) return;
        int v = (int) (255 * Math.min(1, level));
        model.renderOnly(pose, buffers.getBuffer(GLOW), now, model.bone(bone), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | v << 16 | v << 8 | v);
    }
    /** How lit a row of spines is: each catches the light a moment after the one behind it, and they all die down with the fire. */
    private static float spine(ShogallaEntity beast, float partial, float age, int row, float dying) {
        if (dying > 0) return 0.75F * Mth.clamp(dying / 6, 0, 1) * (1 - Mth.clamp((dying - 24 - row) / 26, 0, 1)) * (0.8F + 0.2F * Mth.sin(dying * 1.7F));   // the last of its fire
        if (beast.action() != ShogallaEntity.FLAME) return 0;
        float t = beast.ticks() + partial, end = ShogallaEntity.FLAME_WINDUP + ShogallaEntity.FLAME_TICKS;
        return Mth.clamp((t - 1 - row * 1.25F) / 3, 0, 1) * (1 - Mth.clamp((t - end) / 9, 0, 1)) * (0.88F + 0.12F * Mth.sin(age * 1.4F - row * 0.8F));
    }
    /** How lit the inside of its throat is: more and more before the fire, and with each fireball. */
    private static float throat(ShogallaEntity beast, float partial, float dying) {
        if (dying > 0) return 0;
        float t = beast.ticks() + partial;
        if (beast.action() == ShogallaEntity.FLAME) return Mth.clamp((t - 11) / 8, 0, 1) * (1 - Mth.clamp((t - ShogallaEntity.FLAME_WINDUP - ShogallaEntity.FLAME_TICKS) / 7, 0, 1));
        if (!beast.spitting()) return 0;
        float shot = t - ShogallaEntity.SPIT_WINDUP; int count = beast.action() - ShogallaEntity.SPIT + 1;
        if (shot < 0) return Mth.clamp((t - 3) / (ShogallaEntity.SPIT_WINDUP - 3), 0, 1);
        if (shot >= count * ShogallaEntity.SPIT_GAP) return 0;
        float part = shot % ShogallaEntity.SPIT_GAP / ShogallaEntity.SPIT_GAP;   // spent as the ball leaves, and full again for the next
        return shot >= (count - 1) * ShogallaEntity.SPIT_GAP ? Math.max(0, 1 - part * 2) : part < 0.4F ? 1 - part * 2 : 0.2F + (part - 0.4F) * 1.33F;
    }

    static void animate(ShogallaEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        int doing = beast.shown(); float t = age - beast.actionStarted, busy = 0;
        if (doing == ShogallaEntity.SLEEP) { busy = beast.action() == doing ? 1 : 0; model.apply(pose, "sleep", age / 20, busy); }
        else if (doing != ShogallaEntity.NONE && t < ShogallaEntity.length(doing)) {
            float in = doing == ShogallaEntity.WAKE ? 1 : smooth(Math.min(1, t / 5)), out = doing == ShogallaEntity.LIE ? 1 : smooth(Mth.clamp((ShogallaEntity.length(doing) - t) / 6, 0, 1));
            busy = Math.min(in, out);
            if (doing == ShogallaEntity.BITE) {
                float far = beast.reach(partial), high = beast.high(partial);
                model.apply(pose, "bite_near", t / 20, busy * (1 - high) * (1 - far)); model.apply(pose, "bite_far", t / 20, busy * (1 - high) * far); model.apply(pose, "bite_up", t / 20, busy * high);
            } else model.apply(pose, ShogallaEntity.clip(doing), t / 20, busy);
        }
        float rest = 1 - busy, pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = Mth.positiveModulo(beast.stride(partial), 1);
        model.apply(pose, "idle", age / 20, rest * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), rest * pace * (1 - gait));
        model.apply(pose, "charge", stride * model.length("charge"), rest * pace * gait);
        float ram = (age - beast.ramStarted) / 20, hurt = (age - beast.hurtStarted) / 20;
        if (ram < model.length("ram")) model.apply(pose, "ram", ram, rest * (1 - gait) * 0.9F);
        if (hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, beast.resting() ? 0.25F : 0.4F + 0.6F * rest);
        boolean spits = doing >= ShogallaEntity.SPIT && doing < ShogallaEntity.ROAR;
        float look = rest * (1 - 0.8F * gait) + (spits ? busy * 0.8F : 0), yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * look * 0.8F, pitch = Mth.clamp(headPitch - (spits ? 22 * busy : 0), -45, 45) * Mth.DEG_TO_RAD * look * 0.7F;
        for (String bone : NECK) pose.rotate(model.bone(bone), pitch / NECK.length, yaw / NECK.length, 0);
        Vec3 aim = beast.ray.at(partial);
        if (aim != null) MOUTH.point(beast, MonsterUpdate8.SHOGALLA_SCALE, model, pose, beast.ray, aim, partial);
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override public void render(ShogallaEntity beast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(beast, yaw, partial, pose, buffers, light);
        if (beast.sent.isEmpty()) return;
        Vec3 mouth = beast.ray.throat != null ? beast.ray.throat : beast.mouth();
        SauronBreath.draw(buffers.getBuffer(SlashRenderType.BLADE), new Matrix4f(), mouth.subtract(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()), new ArrayList<>(beast.sent), beast.sinceFire(partial), beast.level().getGameTime() % 24000 + partial, FIRE);
    }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(ShogallaEntity beast) { return 0; }
    @Override protected void scale(ShogallaEntity beast, PoseStack pose, float partial) { pose.scale(MonsterUpdate8.SHOGALLA_SCALE, MonsterUpdate8.SHOGALLA_SCALE, MonsterUpdate8.SHOGALLA_SCALE); }
    @Override public ResourceLocation getTextureLocation(ShogallaEntity beast) { return TEXTURE; }
    /** Its neck, its tail and its fire reach far past its body. */
    @Override public boolean shouldRender(ShogallaEntity beast, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(beast.getBoundingBox().inflate(beast.sent.isEmpty() ? 9 : 26)) || super.shouldRender(beast, frustum, x, y, z);
    }
}
