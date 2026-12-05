package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.DryoskelEntity;
import net.megonha.ucdm.entity.DryoskelVineEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Dryoskel with its glowing eyes, knots and heart; its thorny vines; and the sheen of controlled monsters: green for
 * Dryoskel's, golden for King Lurker's children.
 */
public final class DryoskelRenderers {
    private DryoskelRenderers() { }
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/dryoskel.png");
    private static final RenderType GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/dryoskel_glow.png"));

    public static class Boss extends MobRenderer<DryoskelEntity, DryoskelModel> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new DryoskelModel(context.bakeLayer(DryoskelModel.LAYER_LOCATION)), 1.6F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return GLOW; } });
            addLayer(new AnchorLayer(this));
        }
        @Override public ResourceLocation getTextureLocation(DryoskelEntity entity) { return TEXTURE; }
    }
    /** Records where the palms are this frame, so the poison jets leave exactly from the hands. */
    static class AnchorLayer extends RenderLayer<DryoskelEntity, DryoskelModel> {
        AnchorLayer(RenderLayerParent<DryoskelEntity, DryoskelModel> parent) { super(parent); }
        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, DryoskelEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
            for (boolean right : new boolean[]{true, false}) {
                pose.pushPose(); getParentModel().translateToPalm(pose, right);
                Vector3f point = new Vector3f(); pose.last().pose().transformPosition(point);
                ElectroniteEffects.anchor(entity.getId(), right ? ElectroniteArcPayload.RIGHT_HAND : ElectroniteArcPayload.LEFT_HAND, new Vec3(point.x, point.y, point.z));
                pose.popPose();
            }
        }
    }

    // --- Vine ---
    public static class Vine extends EntityRenderer<DryoskelVineEntity> {
        private static final int SEGMENTS = 20;
        public Vine(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(DryoskelVineEntity vine, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float t = vine.tickCount + partial, life = vine.lifetime();
            Vec3 here = vine.getPosition(partial);
            Entity target = vine.tipTarget();
            Vec3 reach = target == null ? new Vec3(Mth.sin(t * 0.2F) * 1.2, 3.5, Mth.cos(t * 0.17F) * 1.2)
                    : target.getPosition(partial).add(0, target.getBbHeight() * 0.5, 0).subtract(here);
            float grow = Math.min(Math.min(1, t / DryoskelVineEntity.REACH_TICKS), Math.max(0, (life - t) / 8));
            float snap = vine.lashPulse(t);
            Vec3 tip = reach.scale(grow);
            // Rises from the ground first, then arcs over to the victim; a lash whips the bend out further.
            Vec3 control = new Vec3(0, Math.max(2.5, tip.length() * 0.7) + snap * 2, 0).add(Mth.sin(t * 0.3F) * 0.5, 0, Mth.cos(t * 0.27F) * 0.5);
            Vec3[] path = new Vec3[SEGMENTS + 1];
            for (int s = 0; s <= SEGMENTS; s++) {
                float u = s / (float) SEGMENTS;
                Vec3 point = control.scale(2 * u * (1 - u)).add(tip.scale(u * u));
                double writhe = Math.sin(u * 9 - t * 0.45) * 0.18 * Math.sin(Math.PI * u);
                path[s] = point.add(writhe, Math.cos(u * 7 - t * 0.4) * 0.08 * Math.sin(Math.PI * u), -writhe * 0.6);
            }
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = pose.last().pose();
            float lit = 0.35F + 0.65F * Math.max(LightTexture.block(light), LightTexture.sky(light)) / 15F;
            Vec3 previous = null;
            for (int s = 0; s < path.length; s++) {
                double r = Mth.lerp(s / (double) SEGMENTS, 0.38, 0.1);
                if (previous != null) {
                    boolean leaf = s % 4 == 0;
                    band(vertices, matrix, previous, path[s], r, leaf ? (int) (70 * lit) : (int) (66 * lit), leaf ? (int) (120 * lit) : (int) (46 * lit), leaf ? (int) (36 * lit) : (int) (26 * lit));
                    if (s % 3 == 0) {   // a thorn sticking out of the vine
                        Vec3 dir = path[s].subtract(previous).normalize(), out = dir.cross(new Vec3(0, 1, 0));
                        if (out.lengthSqr() < 0.01) out = new Vec3(1, 0, 0);
                        out = out.normalize().yRot(s * 1.7F);
                        band(vertices, matrix, path[s], path[s].add(out.scale(r + 0.25)).add(dir.scale(0.1)), 0.05, (int) (40 * lit), (int) (28 * lit), (int) (14 * lit));
                    }
                }
                previous = path[s];
            }
        }
        @Override public ResourceLocation getTextureLocation(DryoskelVineEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(DryoskelVineEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) { return true; }
    }
    /** A six-sided segment of tube between two points. */
    private static void band(VertexConsumer vertices, Matrix4f matrix, Vec3 a, Vec3 b, double radius, int r, int g, int bl) {
        Vec3 dir = b.subtract(a); if (dir.lengthSqr() < 1e-6) return; dir = dir.normalize();
        Vec3 x = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize(), y = dir.cross(x).normalize();
        for (int i = 0; i < 6; i++) {
            double a0 = i * Math.PI / 3, a1 = (i + 1) * Math.PI / 3;
            Vec3 o0 = x.scale(Math.cos(a0) * radius).add(y.scale(Math.sin(a0) * radius)), o1 = x.scale(Math.cos(a1) * radius).add(y.scale(Math.sin(a1) * radius));
            int shade = i < 3 ? 255 : 200;
            vertex(vertices, matrix, a.add(o0), r * shade / 255, g * shade / 255, bl * shade / 255);
            vertex(vertices, matrix, b.add(o0), r * shade / 255, g * shade / 255, bl * shade / 255);
            vertex(vertices, matrix, b.add(o1), r * shade / 255, g * shade / 255, bl * shade / 255);
            vertex(vertices, matrix, a.add(o1), r * shade / 255, g * shade / 255, bl * shade / 255);
        }
    }
    private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 p, int r, int g, int b) {
        vertices.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, 255);
    }

    // --- Controlled monsters ---
    /**
     * Monsters fighting for Dryoskel get a translucent green coat, King Lurker's children a golden one: their own model,
     * already posed for this frame, drawn again over itself with their texture tinted (only the renderer's own extra
     * scale, e.g. slime size, is not reproduced).
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void tintMinions(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity entity = event.getEntity();
        boolean dryoskel = entity.hasEffect(UCDM.DRYOSKEL_CONTROL);
        if (!dryoskel && !entity.hasEffect(UCDM.KING_LURKER_CONTROL) || !(event.getRenderer() instanceof LivingEntityRenderer renderer)) return;
        EntityModel model = renderer.getModel();
        PoseStack pose = event.getPoseStack();
        float partial = event.getPartialTick();
        pose.pushPose();
        float scale = entity.getScale();
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot)));
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501, 0);
        int pulse = (int) (70 + 30 * Math.sin((entity.tickCount + partial) * 0.15));
        ResourceLocation texture = renderer.getTextureLocation(entity);
        model.renderToBuffer(pose, event.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(texture)), event.getPackedLight(),
                OverlayTexture.NO_OVERLAY, pulse << 24 | (dryoskel ? 0x45FF30 : 0xFFC21E));
        pose.popPose();
    }
}
