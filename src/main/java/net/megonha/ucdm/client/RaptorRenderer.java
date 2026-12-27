package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.Hatchling;
import net.megonha.ucdm.entity.MegaloraptorEntity;
import net.megonha.ucdm.entity.UltravenatorEntity;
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
 * The Megaloraptor and the Ultravenator, one model with two skins and its own animations (Recursos/megaloraptor). The energy of their stripes,
 * quills and eyes is drawn over the skin, in which it is out, as bright as they are healthy; it flares up as they crouch for a dash, and it
 * goes out when they die. The Ultravenator's turns gold when it overloads. Just hatched, they have a big head, a short tail and stubs for quills.
 */
public class RaptorRenderer extends MobRenderer<MegaloraptorEntity, BbEntityModel<MegaloraptorEntity>> {
    /** Of a model unit, in sixteenths of a block (see modelo.py). */
    private static final float SCALE = 0.782F;
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static ResourceLocation skin(String name) { return id("textures/entity/" + name + ".png"); }
    private static final String[] NECK = {"pescoco1", "pescoco2", "cabeca"};
    private final ResourceLocation texture;

    public static RaptorRenderer green(EntityRendererProvider.Context context) { return new RaptorRenderer(context, "megaloraptor", 0.7F); }
    public static RaptorRenderer red(EntityRendererProvider.Context context) { return new RaptorRenderer(context, "ultravenator", 0.9F); }
    private RaptorRenderer(EntityRendererProvider.Context context, String name, float shadow) {
        super(context, new BbEntityModel<>(id("bbmodel/megaloraptor.json"), RaptorRenderer::animate), shadow);
        texture = skin(name);
        ResourceLocation glow = skin(name + "_glow"), golden = skin("ultravenator_overload");
        RenderType lit = RenderType.entityTranslucentEmissive(glow), litGold = RenderType.entityTranslucentEmissive(golden), flare = RenderType.eyes(glow), flareGold = RenderType.eyes(golden);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MegaloraptorEntity raptor, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (raptor.isInvisible()) return;
                float power = raptor.power(partial), gold = raptor.gold(partial), charge = raptor.charge(partial);
                draw(pose, buffers, lit, power * (1 - gold)); if (gold > 0) draw(pose, buffers, litGold, power * gold);
                float beat = power * power * (0.6F + 0.06F * Mth.sin(age * 0.12F)) + charge * (0.3F + 0.2F * Mth.sin(age * 1.7F)) + gold * power * (0.2F + 0.15F * Mth.sin(age * 0.7F));   // added to what is there: light of its own
                if (beat < 0.02F) return;
                int grey = (int) (255 * Math.min(1, beat));
                getParentModel().renderToBuffer(pose, buffers.getBuffer(gold > 0.5F ? flareGold : flare), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | grey << 16 | grey << 8 | grey);
            }
            private void draw(PoseStack pose, MultiBufferSource buffers, RenderType type, float alpha) {
                int a = (int) (255 * Mth.clamp(alpha, 0, 1)); if (a > 3) getParentModel().renderToBuffer(pose, buffers.getBuffer(type), 0xF00000, OverlayTexture.NO_OVERLAY, a << 24 | 0xFFFFFF);
            }
        });
    }

    static void animate(MegaloraptorEntity raptor, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - raptor.tickCount;
        pose.hide(model.bone("recheio"), !(raptor instanceof UltravenatorEntity));   // the gold between the two ridges of the crest
        float young = Mth.clamp((1 - raptor.getScale()) / (1 - (float) Hatchling.SIZE), 0, 1);
        if (young > 0.01F) {
            float head = 1 + 0.55F * young, tail = 1 - 0.32F * young, quill = 1 - 0.55F * young;
            pose.scale(model.bone("cabeca"), head, head, head); pose.scale(model.bone("rabo1"), 1, 1, tail); pose.scale(model.bone("pescoco1"), 1, 1 - 0.12F * young, 1);
            for (String bone : QUILLS) pose.scale(model.bone(bone), 1, quill, quill);
        }
        if (raptor.isDeadOrDying()) { String death = raptor.overloaded() ? "overload" : "death"; model.apply(pose, death, Math.min((raptor.deathTime + partial) / 20, model.length(death)), 1); return; }
        float pace = smooth(raptor.pace(partial)), gait = smooth(raptor.gait(partial)), stride = raptor.stride(partial), mix = smooth(raptor.mix(partial)), air = smooth(raptor.air(partial));
        // what it does takes over from what it was doing; the blows and the call go on top
        float left = Math.max(0, 1 - clip(model, pose, raptor.shown(), raptor.shownFor(partial), mix) - clip(model, pose, raptor.before(), raptor.beforeFor(partial), 1 - mix));
        float landed = raptor.landed(partial) / 20, land = landed < model.length("land") ? left * (1 - air) * (1 - 0.6F * pace) : 0, ground = left * (1 - air) - land;
        if (land > 0) model.apply(pose, "land", landed, land);
        model.apply(pose, "fall", age / 20, left * air);
        model.apply(pose, "idle", age / 20, ground * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), ground * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), ground * pace * gait);
        model.apply(pose, "bristle", age / 20, 0.6F * raptor.bristle(partial) * left); model.apply(pose, "flat", age / 20, 0.5F * (1 - raptor.power(partial)) * left);
        if (raptor.hurtTime > 0) model.apply(pose, "flinch", (10 - raptor.hurtTime + partial) / 20, raptor.shown() == MegaloraptorEntity.DASH ? 0.3F : 1);
        pose.rotate(model.bone("corpo"), -raptor.slope(partial) * Mth.DEG_TO_RAD, 0, 0);
        float yaw = Mth.clamp(headYaw, -70, 70) * Mth.DEG_TO_RAD * left, pitch = Mth.clamp(headPitch, -35, 35) * Mth.DEG_TO_RAD * left;
        for (String bone : NECK) pose.rotate(model.bone(bone), pitch / NECK.length, yaw / NECK.length, 0);
    }
    private static final String[] QUILLS = java.util.stream.Stream.of("testa", "nuca1", "nuca2", "nuca3", "nuca4", "dorso1", "dorso2", "dorso3", "dorso4", "dorso5", "dorso6").map(name -> "espinho_" + name).toArray(String[]::new);
    /** Shows that much of what it does, and how much of its whole body that takes. */
    private static float clip(BbModel model, BbModel.Pose pose, int action, float ticks, float weight) {
        if (action == MegaloraptorEntity.NONE || weight <= 0) return 0;
        String name = MegaloraptorEntity.clip(action); float length = model.length(name), t = ticks / 20; boolean loops = action == MegaloraptorEntity.PANT || action == MegaloraptorEntity.DASH;
        model.apply(pose, name, loops ? t : Math.min(t, length), weight);
        return MegaloraptorEntity.whole(action) ? weight : 0;
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    /** Overloaded and dying, it flashes white, faster and faster. */
    @Override protected float getWhiteOverlayProgress(MegaloraptorEntity raptor, float partial) {
        if (!raptor.isDeadOrDying() || !raptor.overloaded()) return 0;
        float t = (raptor.deathTime + partial) / UltravenatorEntity.OVERLOAD_DEATH; return Mth.clamp(0.75F * t * (0.5F + 0.5F * Mth.sin(t * t * 40)), 0, 0.75F);
    }
    /** It falls with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(MegaloraptorEntity raptor) { return 0; }
    @Override protected void scale(MegaloraptorEntity raptor, PoseStack pose, float partial) { float scale = SCALE * raptor.size(); pose.scale(scale, scale, scale); }
    /** The head and the tail reach far past the hitbox. */
    @Override public boolean shouldRender(MegaloraptorEntity raptor, Frustum frustum, double x, double y, double z) { return frustum.isVisible(raptor.getBoundingBox().inflate(3, 1, 3)) || super.shouldRender(raptor, frustum, x, y, z); }
    @Override public ResourceLocation getTextureLocation(MegaloraptorEntity raptor) { return texture; }
}
