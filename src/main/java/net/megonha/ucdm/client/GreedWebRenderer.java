package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.GreedWebEntity;
import net.megonha.ucdm.entity.GreedWebGeometry;
import net.megonha.ucdm.entity.SolarBeamGeometry;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public class GreedWebRenderer extends EntityRenderer<GreedWebEntity> {
    public GreedWebRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(GreedWebEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var vertices = buffers.getBuffer(SlashRenderType.BLADE); var matrix = pose.last().pose();
        for (GreedWebGeometry.Strand strand : GreedWebGeometry.STRANDS) {
            // Structural silk (frame and radials) is thicker and deeper gold than the fine capture spiral.
            double thickness; int red, green, blue, alpha;
            switch (strand.kind()) {
                case FRAME -> { thickness = 0.07; red = 230; green = 160; blue = 20; alpha = 240; }
                case RADIAL -> { thickness = 0.05; red = 245; green = 180; blue = 30; alpha = 235; }
                case HUB -> { thickness = 0.04; red = 255; green = 200; blue = 60; alpha = 230; }
                default -> { thickness = 0.025; red = 255; green = 225; blue = 110; alpha = 215; }
            }
            Vec3 direction = strand.end().subtract(strand.start()).normalize(); Vec3 side = SolarBeamGeometry.widthAxis(direction).scale(thickness);
            Vec3 up = direction.cross(side).normalize().scale(thickness);
            for (Vec3 width : new Vec3[]{side, up}) for (Vec3 point : new Vec3[]{strand.start().add(width), strand.end().add(width), strand.end().subtract(width), strand.start().subtract(width)})
                vertices.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z).setColor(red, green, blue, alpha);
        }
        super.render(entity, yaw, partial, pose, buffers, light);
    }
    @Override public ResourceLocation getTextureLocation(GreedWebEntity entity) { return ResourceLocation.withDefaultNamespace("textures/block/gold_block.png"); }
}
