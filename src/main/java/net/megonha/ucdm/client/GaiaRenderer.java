package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.GaiaHeadGeometry;
import net.megonha.ucdm.entity.MaterNaturaGaiaEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Mater Natura Gaia: a dragon of bark, moss and leaves at 1.4x, with the animations of its own model (Recursos/gaia), its
 * ember eyes glowing in the dark and the Solar Ray coming out of its jaws.
 */
public class GaiaRenderer extends MobRenderer<MaterNaturaGaiaEntity, BbEntityModel<MaterNaturaGaiaEntity>> {
    private static final ResourceLocation TEXTURE = texture("mater_natura_gaia");
    private static final RenderType GLOW = RenderType.eyes(texture("mater_natura_gaia_glow"));
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }

    public GaiaRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/mater_natura_gaia.json"), GaiaRenderer::animate), 3F);
        addLayer(new GaiaSolarHeadLayer(this));
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return GLOW; }
            // Camouflaged, the glowing eyes would give it away.
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, MaterNaturaGaiaEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                if (!entity.isInvisible()) super.render(pose, buffers, light, entity, swing, amount, partial, age, yaw, pitch);
            }
        });
    }

    static void animate(MaterNaturaGaiaEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - entity.tickCount;
        if (entity.isDeadOrDying()) { model.apply(pose, "morte", BossDeath.progress(entity, partial) * model.length("morte"), 1); return; }
        // an attack or a skill fades in over whatever it was doing and, once over, back out of its last frame
        float acting = entity.acting(partial), calm = 1 - acting;
        String act = entity.lastAnimation();
        if (act != null) model.apply(pose, act, Math.min(entity.lastAnimationTicks(partial) / 20F, act.equals("disparada") ? Float.MAX_VALUE : model.length(act)), acting);
        float standing = entity.standing(partial), walking = entity.walking(partial), descending = entity.descending(partial) * (1 - standing), flying = entity.flying(partial) * (1 - standing) * (1 - descending);
        model.apply(pose, "parada", age / 20F, calm * standing * (1 - walking));
        model.apply(pose, "andar", entity.strideTicks(partial) / 20F, calm * standing * walking);   // her paws are where the ground she has covered puts them
        model.apply(pose, "descida", age / 20F, calm * descending);
        model.apply(pose, "voar", age / 20F, calm * flying);
        model.apply(pose, "pairar", age / 20F, calm * (1 - standing - descending - flying));

        if (entity.hurtTime > 0) {   // it flinches
            float flinch = Mth.sin((entity.hurtTime - partial) / 10F * Mth.PI) * 0.09F;
            pose.rotate(model.bone("pescoco_2"), -flinch, flinch * 0.6F, 0);
            pose.rotate(model.bone("cabeca"), -flinch, 0, flinch);
            pose.rotate(model.bone("mandibula"), flinch * 2.5F, 0, 0);
        }
        float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD * calm / 5, pitch = Mth.clamp(headPitch, -40, 40) * Mth.DEG_TO_RAD * calm / 6;
        for (int i = 1; i <= 4; i++) pose.rotate(model.bone("pescoco_" + i), pitch, yaw, 0);
        pose.rotate(model.bone("cabeca"), pitch * 2 + GaiaHeadGeometry.aim(entity, headPitch, partial) * Mth.DEG_TO_RAD, yaw, 0);
        Vec3 aim = entity.solarAim(partial);
        if (aim != null) GaiaSolarHeadLayer.MOUTH.point(entity, MaterNaturaGaiaEntity.SCALE, model, pose, entity.ray, aim, partial);
    }

    @Override protected void scale(MaterNaturaGaiaEntity entity, PoseStack pose, float partialTick) {
        pose.scale(MaterNaturaGaiaEntity.SCALE, MaterNaturaGaiaEntity.SCALE, MaterNaturaGaiaEntity.SCALE);
    }
    /** It collapses with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(MaterNaturaGaiaEntity entity) { return 0; }
    /** The neck, the wings and the tail reach far past the hitbox. */
    @Override public boolean shouldRender(MaterNaturaGaiaEntity entity, Frustum frustum, double x, double y, double z) {
        return frustum.isVisible(entity.getBoundingBox().inflate(12, 5, 12)) || super.shouldRender(entity, frustum, x, y, z);
    }
    @Override public ResourceLocation getTextureLocation(MaterNaturaGaiaEntity entity) { return TEXTURE; }
}
