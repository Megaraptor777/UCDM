package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.megonha.ucdm.ritual.RainbowEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The rainbows of Monochromatic's summoning ({@link RainbowEntity}), drawn in the sky: a huge translucent arc of the
 * seven colours, red outside and violet inside, standing upright with one foot on the ground where the pedestal waits.
 * It fades in over five seconds, and out over the last ten of its ten minutes. Drawn in the entity pass, so it goes
 * through the same buffers as every other entity (and works with Sodium and friends).
 */
public class RainbowRenderer extends EntityRenderer<RainbowEntity> {
    private static final int[] COLOURS = {0xFF3A3A, 0xFF9A2A, 0xFFF04A, 0x5AE05A, 0x4AA8FF, 0x5A4AE8, 0xB45AFF};
    private static final double RADIUS = 110, BAND = 3;
    private static final int SEGMENTS = 96;

    public RainbowRenderer(EntityRendererProvider.Context context) { super(context); shadowRadius = 0; }

    @Override public boolean shouldRender(RainbowEntity entity, Frustum frustum, double x, double y, double z) { return true; }

    @Override public void render(RainbowEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var level = entity.level();
        double left = entity.until() - level.getGameTime() - partial, age = entity.life() - left;
        double fade = Math.min(1, Math.min(age / 100.0, left / 200.0));
        if (fade <= 0) return;
        double footX = entity.footX(), footZ = entity.footZ();
        // The ground as the server measured it: the client's chunks do not carry that heightmap (it reads the bottom
        // of the world, which buried the whole arc under the terrain).
        double ground = entity.footY();
        Vec3 here = entity.getPosition(partial);
        double angle = Math.toRadians(entity.arcYaw());
        Vec3 along = new Vec3(Math.cos(angle), 0, Math.sin(angle));
        // The outer (red) band's foot is the rainbow's foot; the arc's centre sits one radius along it.
        Vec3 centre = new Vec3(footX, ground, footZ).add(along.scale(RADIUS)).subtract(here);
        VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
        Matrix4f matrix = pose.last().pose();
        int alpha = (int) (140 * fade);
        for (int band = 0; band < COLOURS.length; band++) {
            double outer = RADIUS - band * BAND, inner = outer - BAND;
            int colour = COLOURS[band], r = colour >> 16 & 255, g = colour >> 8 & 255, b = colour & 255;
            for (int i = 0; i < SEGMENTS; i++) {
                double a0 = Math.PI * i / SEGMENTS, a1 = Math.PI * (i + 1) / SEGMENTS;
                vertex(vertices, matrix, point(centre, along, outer, a0), r, g, b, alpha);
                vertex(vertices, matrix, point(centre, along, outer, a1), r, g, b, alpha);
                vertex(vertices, matrix, point(centre, along, inner, a1), r, g, b, alpha);
                vertex(vertices, matrix, point(centre, along, inner, a0), r, g, b, alpha);
            }
        }
    }
    /** A point of the arc: {@code angle} 0 is the foot at the rainbow's spot, PI the far foot. */
    private static Vec3 point(Vec3 centre, Vec3 along, double radius, double angle) {
        return centre.add(along.scale(-radius * Math.cos(angle))).add(0, radius * Math.sin(angle), 0);
    }
    private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 p, int r, int g, int b, int a) {
        vertices.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, a);
    }

    /**
     * Each client tick every rainbow is moved onto the local player: it then always stands in the section the camera is
     * in, which every renderer draws. Its arc does not depend on where the entity stands.
     */
    public static void follow(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;
        var player = minecraft.player;
        for (Entity entity : minecraft.level.entitiesForRendering())
            if (entity instanceof RainbowEntity rainbow) { rainbow.setPos(player.getX(), player.getEyeY(), player.getZ()); rainbow.setOldPosAndRot(); }
    }

    @SuppressWarnings("deprecation")
    @Override public ResourceLocation getTextureLocation(RainbowEntity entity) { return TextureAtlas.LOCATION_BLOCKS; }
}
