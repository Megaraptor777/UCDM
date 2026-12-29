package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.MonsterUpdate8;
import net.megonha.ucdm.entity.UlliemurusEntity;
import net.megonha.ucdm.network.PyrotitanShakePayload;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Ulliemurus, with the animations of its own models (Recursos/ulliemurus): the adult's, and the young one's, with a big head
 * and a short neck. Browsing, the neck is held between two poses, so that the mouth reaches the leaves it eats.
 */
public class UlliemurusRenderer extends MobRenderer<UlliemurusEntity, BbEntityModel<UlliemurusEntity>> {
    private static final String[] NECK = {"pescoco1", "pescoco2", "pescoco3", "pescoco4", "cabeca"};
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/ulliemurus.png");
    private final BbEntityModel<UlliemurusEntity> adult, young;

    public UlliemurusRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/ulliemurus.json"), UlliemurusRenderer::animate), 3.2F);
        adult = model; young = new BbEntityModel<>(id("bbmodel/ulliemurus_baby.json"), UlliemurusRenderer::animate);
        UlliemurusEntity.tremor = (at, force) -> CameraShake.receive(new PyrotitanShakePayload(at, 13 + force * 36, force, 9));
    }

    static void animate(UlliemurusEntity beast, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - beast.tickCount;
        if (beast.isDeadOrDying()) { model.apply(pose, "death", Math.min((beast.deathTime + partial) / 20, model.length("death")), 1); return; }
        float blow = 0, since = age - beast.actionStarted;
        if (beast.shown() != null) { blow = smooth(Mth.clamp(Math.min(since / 4, (model.length(beast.shown()) * 20 - since) / 5), 0, 1)); model.apply(pose, beast.shown(), since / 20, blow); }
        float browse = smooth(beast.browsing(partial)) * (1 - blow), neck = beast.neck(partial), bent = Math.abs(neck), rest = 1 - blow - browse;
        float pace = smooth(beast.pace(partial)), gait = smooth(beast.gait(partial)), stride = beast.stride(partial);
        model.apply(pose, "idle", age / 20, rest * (1 - pace) + browse * (1 - bent));
        model.apply(pose, "walk", stride * model.length("walk"), rest * pace * (1 - gait));
        model.apply(pose, "run", stride * model.length("run"), rest * pace * gait);
        if (browse > 0) {
            model.apply(pose, neck < 0 ? "low" : "high", age / 20, browse * bent);
            float chew = beast.chewing(partial);
            if (chew > 0) model.apply(pose, "eat", chew / 20, browse * smooth(Math.min(1, chew / 3)));
        }
        model.apply(pose, "call", (age - beast.callStarted) / 20, rest);
        if (beast.hurtTime > 0) model.apply(pose, "flinch", (10 - beast.hurtTime + partial) / 20 * 0.9F, 0.8F);
        float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * rest * 0.8F, pitch = Mth.clamp(headPitch, -30, 45) * Mth.DEG_TO_RAD * rest * 0.7F;
        for (String bone : NECK) pose.rotate(model.bone(bone), pitch / NECK.length, yaw / NECK.length, 0);
    }
    private static float smooth(float x) { return x * x * (3 - 2 * x); }

    @Override public void render(UlliemurusEntity beast, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        model = beast.isBaby() ? young : adult;
        super.render(beast, yaw, partial, pose, buffers, light);
    }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(UlliemurusEntity beast) { return 0; }
    @Override protected void scale(UlliemurusEntity beast, PoseStack pose, float partial) { float s = MonsterUpdate8.ULLIEMURUS_SCALE * beast.getAgeScale(); pose.scale(s, s, s); }
    @Override public ResourceLocation getTextureLocation(UlliemurusEntity beast) { return TEXTURE; }
}
