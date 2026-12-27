package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.HarkerEntity;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * The Harker, with the animations of its own model (Recursos/harker): how it moves, what its body does and, over both, its jaws, its
 * mood and its flinches. The alpha has a taller, darker mane. The eyes of the wild ones glow in the dark; those of the tame do not.
 */
public class HarkerRenderer extends MobRenderer<HarkerEntity, BbEntityModel<HarkerEntity>> {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/harker.png"), ALPHA = id("textures/entity/harker_alpha.png");
    private static final RenderType EYES = RenderType.eyes(id("textures/entity/harker_glow.png"));
    private static final String[] GAITS = {"walk", "trot", "run"}, MANE = {"juba1", "juba2", "juba3"};
    /** How much taller the mane of an alpha is. */
    private static final float ALPHA_MANE = 1.4F;
    /** Between its front teeth, where it holds the grip of a sword, on the model at rest; and how far its jaws stay open around it. */
    private static final float GRIP_Y = 15.55F, GRIP_Z = -17.5F, GRIP_JAW = -5 * Mth.DEG_TO_RAD;

    public HarkerRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/harker.json"), HarkerRenderer::animate), 0.8F);
        ItemInHandRenderer items = context.getItemInHandRenderer();
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, HarkerEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                BbModel model = getParentModel().model(); BbModel.Pose now = getParentModel().pose();
                if (!beast.isTame() && !beast.isInvisible()) model.renderOnly(pose, buffers.getBuffer(EYES), now, model.bone("cabeca"), 0xF00000, OverlayTexture.NO_OVERLAY, -1);   // (its eyelids cover them)
                ItemStack sword = beast.getMainHandItem();
                if (sword.isEmpty()) return;
                // lying flat across its jaws and held by its grip, a quarter up the diagonal of the picture, the blade out to its right
                pose.pushPose();
                model.transformTo(pose, now, model.bone("cabeca"), 0, GRIP_Y, GRIP_Z);
                pose.mulPose(Axis.XP.rotationDegrees(90)); pose.mulPose(Axis.ZP.rotationDegrees(-45)); pose.scale(2, 2, 2); pose.translate(0.125F, 0, 0);
                items.renderItem(beast, sword, ItemDisplayContext.GROUND, false, pose, buffers, light);
                pose.popPose();
            }
        });
    }

    static void animate(HarkerEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        if (beast.blinks()) { pose.scale(model.bone("palpebra_d"), 1, 1, 1.45F); pose.scale(model.bone("palpebra_e"), 1, 1, 1.45F); }
        if (beast.isAlpha()) for (String tuft : MANE) pose.scale(model.bone(tuft), 1, ALPHA_MANE, 1);
        if (beast.isBaby()) { pose.scale(model.bone("cabeca"), 1.3F, 1.3F, 1.3F); for (String tuft : MANE) pose.scale(model.bone(tuft), 0.9F, 0.5F, 0.9F); }
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); hold(beast, model, pose); return; }
        // what all of its body does takes over from how it sits, stands and moves
        float turned = smooth(beast.turned(partial)), sit = smooth(beast.sitting(partial)), air = smooth(beast.air(partial)), swim = smooth(beast.swim(partial)), left = 1 - air, busy = 0;
        String now = beast.shown(), before = beast.faded(); float t = (age - beast.actionStarted) / 20;
        if (whole(now) && t < model.length(now) + (now.equals("crouch") ? 1 : 0)) busy += clip(model, pose, now, t, turned * left, sit);
        if (whole(before) && turned < 1) busy += clip(model, pose, before, (beast.fadedTicks() + partial) / 20, (1 - turned) * left, sit);
        model.apply(pose, "leap", Math.min((beast.flying + partial) / 24, model.length("leap")), air);
        left *= 1 - Math.min(1, busy);
        model.apply(pose, "sit", age / 20 % model.length("sit"), left * sit); left *= 1 - sit;
        model.apply(pose, "swim", age / 20 % model.length("swim"), left * swim); left *= 1 - swim;
        float pace = smooth(beast.pace(partial)), gait = beast.gait(partial), stride = Mth.positiveModulo(beast.stride(partial), 1), landed = (age - beast.landStarted) / 20;
        if (landed >= 0 && landed < model.length("land")) { float w = (1 - pace * 0.7F) * left * Math.min(1, landed * 10); model.apply(pose, "land", landed, w); left -= w; }
        model.apply(pose, "idle", age / 20 % model.length("idle"), left * (1 - pace));
        for (int i = 0; i < 3; i++) model.apply(pose, GAITS[i], stride * model.length(GAITS[i]), left * pace * HarkerEntity.share(i, gait));
        // and over it
        float bite = (age - beast.strikeStarted) / 20, hurt = (age - beast.hurtStarted) / 20, held = 0;
        String struck = beast.struck();
        if (struck != null && bite < model.length(struck)) { model.apply(pose, struck, bite, 1); held = Math.min(1, Math.min(bite * 6, (model.length(struck) - bite) * 5)); }
        if (hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, 1);
        if (now != null && !whole(now) && t < model.length(now)) { model.apply(pose, now, t, 1); held = Math.max(held, Math.min(1, Math.min(t * 4, (model.length(now) - t) * 4))); }
        float still = 1 - Math.min(1, busy), sad = smooth(beast.sad(partial)) * still * (1 - air);
        model.apply(pose, "threat", age / 20 % model.length("threat"), beast.threat(partial) * still * (1 - air) * (1 - sit));
        model.apply(pose, "wag", age / 20 % model.length("wag"), smooth(beast.glad(partial)) * still * (1 - air) * (1 - 0.6F * pace));
        model.apply(pose, "sad", age / 20 % model.length("sad"), sad * (1 - 0.7F * sit));
        float free = (1 - held) * still * (1 - 0.8F * air) * Mth.DEG_TO_RAD, yaw = Mth.clamp(headYaw, -65, 65) * free, pitch = Mth.clamp(headPitch, -35, 40) * free;
        pose.rotate(model.bone("pescoco"), pitch * 0.35F, yaw * 0.4F, 0); pose.rotate(model.bone("cabeca"), pitch * 0.65F, yaw * 0.6F, 0);
        hold(beast, model, pose);
    }
    private static boolean whole(String clip) { return clip != null && !clip.equals("eat") && !clip.equals("sniff"); }
    /** Sitting down it only howls with its neck and its head, over the rest of it; how much of its body that takes. */
    private static float clip(BbModel model, BbModel.Pose pose, String clip, float t, float weight, float sit) {
        t = Math.min(t, model.length(clip));
        if (!clip.equals("howl") || sit < 0.01F) { model.apply(pose, clip, t, weight); return weight; }
        float up = weight * sit; t = Math.max(0, t);
        float raise = Mth.clamp(t * 1.4F - 0.4F, 0, 1) * Mth.clamp((3.2F - t) * 1.6F, 0, 1) * up * Mth.DEG_TO_RAD;
        pose.rotate(model.bone("pescoco"), -18 * raise, 0, 0); pose.rotate(model.bone("cabeca"), -24 * raise, 0, 0); pose.rotate(model.bone("mandibula"), 12 * raise, 0, 0);
        model.apply(pose, clip, t, weight * (1 - sit));
        return weight * (1 - sit);
    }
    /** Its jaws are shut on the grip of a sword whatever they would be doing. */
    private static void hold(HarkerEntity beast, BbModel model, BbModel.Pose pose) { if (beast.hasSword()) pose.turn(model.bone("mandibula"), GRIP_JAW, 0, 0); }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    /** It falls on its side with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(HarkerEntity beast) { return 0; }
    @Override protected void scale(HarkerEntity beast, PoseStack pose, float partial) { if (beast.isBaby()) pose.scale(0.5F, 0.5F, 0.5F); }
    /** The head and the tail reach past the hitbox. */
    @Override public boolean shouldRender(HarkerEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBox().inflate(1.8, 0.6, 1.8)) || super.shouldRender(beast, frustum, x, y, z); }
    @Override public ResourceLocation getTextureLocation(HarkerEntity beast) { return beast.isAlpha() ? ALPHA : TEXTURE; }
}
