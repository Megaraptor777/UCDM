package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.XalthurionEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Xal'thurion, twice the model's size, with six glowing eyes; it records where its eyes and horns are for the beams. */
public class XalthurionRenderer extends MobRenderer<XalthurionEntity, XalthurionModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/xalthurion.png"),
            GLOW = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/xalthurion_glow.png");

    public XalthurionRenderer(EntityRendererProvider.Context context) {
        super(context, new XalthurionModel(context.bakeLayer(XalthurionModel.LAYER_LOCATION)), 2.6F);
        addLayer(new RenderLayer<>(this) {
            /** The six eyes and the gold seams: they glow brighter while the Death Ray charges and fires. */
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, XalthurionEntity entity, float swing, float amount,
                                         float partial, float age, float yaw, float pitch) {
                float ray = entity.cast() == XalthurionEntity.DEATH_RAY ? 1 : 0;
                int level = (int) (255 * Mth.clamp(0.65F + 0.15F * Mth.sin(age * 0.15F) + 0.35F * ray, 0, 1));
                getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(GLOW)), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFF000000 | level << 16 | level << 8 | level);
            }
        });
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, XalthurionEntity entity, float swing, float amount,
                                         float partial, float age, float yaw, float pitch) {
                for (int i = 0; i < 6; i++) {
                    pose.pushPose(); getParentModel().translateToEye(pose, i);
                    ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.EYE + i, point(pose));
                    pose.popPose();
                }
                for (int i = 0; i < XalthurionEntity.TELE_TARGETS; i++) {   // the telekinesis lines leave from the horns, alternating sides
                    pose.pushPose(); getParentModel().translateToHorn(pose, i % 2);
                    ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.TELEKINESIS_ANCHOR + i, point(pose));
                    pose.popPose();
                }
            }
        });
    }
    private static Vec3 point(PoseStack pose) {
        Vector3f point = new Vector3f(); pose.last().pose().transformPosition(point); return new Vec3(point.x, point.y, point.z);
    }
    @Override protected void scale(XalthurionEntity entity, PoseStack pose, float partial) { pose.scale(2, 2, 2); }
    @Override public ResourceLocation getTextureLocation(XalthurionEntity entity) { return TEXTURE; }
}
