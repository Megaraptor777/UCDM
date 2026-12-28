package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.ArvorisEntity;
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
 * The Arvoris, with the animations of its own model (Recursos/arvoris): what its legs do, or all of it as it leaps, kicks, charges or is a
 * bush, and over it its bite and whatever else its head is at. Its leaves bristle as it hides and come off as it dies; its eyes glow, but
 * not from inside a bush.
 */
public class ArvorisRenderer extends MobRenderer<ArvorisEntity, BbEntityModel<ArvorisEntity>> {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/arvoris.png");
    private static final RenderType EYES = RenderType.eyes(id("textures/entity/arvoris_olhos.png"));
    /** The model is drawn in units of 0.0382 blocks (ESCALA in modelo.py). */
    private static final float SCALE = 16 * 0.0382F;
    private static final String[] NECK = {"pescoco1", "pescoco2", "cabeca"};
    /** How much of a glance each bone of the neck does, from the chest to the head. */
    private static final float[] SHARE = {0.25F, 0.3F, 0.45F};
    /** Its leaves; those of the last row stay as they are as the others bristle. */
    private static final String[] LEAVES = {"folha_crista", "folha_barba", "folha_juba_d", "folha_juba_e", "folha_nuca1", "folha_nuca2", "folha_dorso1", "folha_dorso2_d", "folha_dorso2_e",
            "folha_dorso3", "folha_dorso4_d", "folha_dorso4_e", "folha_rabo_d", "folha_rabo_e", "folha_braco_d", "folha_braco_e"},
            STILL = {"folha_antebraco_d", "folha_antebraco_e", "folha_leque"};

    public ArvorisRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/arvoris.json"), ArvorisRenderer::animate), 0.5F);
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, ArvorisEntity beast, float swing, float amount, float partial, float age, float yaw, float pitch) {
                float level = (1 - beast.hidden(partial)) * (beast.isDeadOrDying() ? 1 - Mth.clamp((beast.deathTime + partial - 20) / 14, 0, 1) : 1);
                if (beast.isInvisible() || level <= 0.02F) return;
                int v = (int) (255 * level);
                getParentModel().renderToBuffer(pose, buffers.getBuffer(EYES), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | v << 16 | v << 8 | v);
            }
        });
    }

    static void animate(ArvorisEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount, bush = smooth(beast.hidden(partial)), leaves = beast.leaves(partial);
        if (beast.isBaby()) {   // big-headed, with only buds of antlers and small leaves
            pose.scale(model.bone("cabeca"), 1.4F, 1.4F, 1.4F); for (String side : new String[]{"galhada_d", "galhada_e"}) pose.scale(model.bone(side), 0.45F, 0.45F, 0.45F);
            leaves *= 0.75F;
        }
        for (String leaf : LEAVES) { float full = leaves * (1 + (leaf.startsWith("folha_dorso") || leaf.startsWith("folha_rabo") ? 1.5F : 0.7F) * bush); pose.scale(model.bone(leaf), full, full, full); }
        for (String leaf : STILL) pose.scale(model.bone(leaf), leaves, leaves, leaves);
        if (beast.blinks()) pose.scale(model.bone("palpebra"), 1.18F, 1, 1); else if (bush > 0.5F) pose.scale(model.bone("palpebra"), 1.18F, 0.7F, 1);
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        // what its legs do, or all of it
        float all = smooth(beast.whole(partial)), hid = (1 - all) * bush, sat = (1 - all - hid) * smooth(beast.sit(partial)), up = 1 - all - hid - sat;
        float pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), fear = smooth(beast.fear(partial)), stride = Mth.positiveModulo(beast.stride(partial), 1);
        model.apply(pose, "idle", age / 20 % model.length("idle"), up * (1 - pace));
        model.apply(pose, "walk", stride * model.length("walk"), up * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), up * pace * gait * (1 - fear));
        model.apply(pose, "flee", stride * model.length("flee"), up * pace * gait * fear);
        model.apply(pose, "sit", age / 20 % model.length("sit"), sat);
        if (hid > 0) {   // down it goes, and then it waits
            float since = (age - beast.hidSince) / 20, down = model.length("bush");
            if (since < down) model.apply(pose, "bush", Math.max(0, since), hid); else model.apply(pose, "hidden", (since - down) % model.length("hidden"), hid);
        }
        if (all > 0) {
            String clip = ArvorisEntity.clip(beast.body()); float t = (age - beast.bodyStarted()) / 20;
            boolean loops = beast.body() == ArvorisEntity.LEAP || beast.body() == ArvorisEntity.DASH;
            if (clip != null) model.apply(pose, clip, loops ? Math.max(t, 0) % model.length(clip) : Mth.clamp(t, 0, model.length(clip)), all);
        }
        // and, over it, its head
        int doing = beast.shown(); float t = (age - beast.actionStarted) / 20, busy = Math.max(all, hid), length = ArvorisEntity.length(doing) / 20F;
        if (!ArvorisEntity.whole(doing) && doing != ArvorisEntity.NONE && t < length) {
            busy = Mth.clamp(Math.min(t * 6, (length - t) * 5), busy, 1);
            if (doing == ArvorisEntity.BITE) {
                float aim = beast.aim(partial), high = Mth.clamp(aim - 1, 0, 1), near = Mth.clamp(1 - aim, 0, 1);
                model.apply(pose, "bite_near", t, near); model.apply(pose, "bite_far", t, 1 - near - high); model.apply(pose, "bite_up", t, high);
            } else model.apply(pose, ArvorisEntity.clip(doing), t, 1);
        }
        float hurt = (age - beast.hurtStarted) / 20;
        if (hurt >= 0 && hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, 1);
        float free = (1 - busy) * Mth.DEG_TO_RAD, yaw = Mth.clamp(headYaw, -65, 65) * free * 0.85F, pitch = Mth.clamp(headPitch, -40, 40) * free * 0.6F;
        for (int i = 0; i < 3; i++) pose.rotate(model.bone(NECK[i]), pitch * SHARE[i], yaw * SHARE[i], 0);
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override protected void scale(ArvorisEntity beast, PoseStack pose, float partial) { float scale = SCALE * beast.getAgeScale(); pose.scale(scale, scale, scale); }
    @Override protected float getShadowRadius(ArvorisEntity beast) { return super.getShadowRadius(beast) * beast.getAgeScale(); }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(ArvorisEntity beast) { return 0; }
    @Override public ResourceLocation getTextureLocation(ArvorisEntity beast) { return TEXTURE; }
    /** Its head and its tail reach far past its body. */
    @Override public boolean shouldRender(ArvorisEntity beast, Frustum frustum, double x, double y, double z) { return frustum.isVisible(beast.getBoundingBoxForCulling()) || super.shouldRender(beast, frustum, x, y, z); }
}
