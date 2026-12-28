package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.entity.GreedWebEntity;
import net.megonha.ucdm.entity.GreedWebGeometry;
import net.megonha.ucdm.entity.SolarBeamGeometry;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The web creeps outwards, faint and slack; it flashes as it draws tight, and what is left of it lies there until it comes undone. */
public class GreedWebRenderer extends EntityRenderer<GreedWebEntity> {
    public GreedWebRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(GreedWebEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var vertices = buffers.getBuffer(SlashRenderType.BLADE); var matrix = pose.last().pose();
        float age = entity.tickCount + partial, tight = age - GreedWebEntity.WARNING, flash = tight < 0 ? 0 : Math.max(0, 1 - tight / 8), gone = 1 - entity.fading(partial, GreedWebEntity.FADE);
        double reach = GreedWebEntity.RADIUS * PenasydSpellRenderers.ease(age / 24) + 0.01, beat = tight < 0 ? 0.42 + 0.14 * Math.sin(age * 0.7) : 0.72 + 0.28 * flash;
        for (GreedWebGeometry.Strand strand : GreedWebGeometry.STRANDS) {
            double near = strand.start().horizontalDistance(), far = strand.end().horizontalDistance(); if (Math.min(near, far) > reach) continue;
            // Structural silk (frame and radials) is thicker and deeper gold than the fine capture spiral.
            double thickness; int red, green, blue, alpha;
            switch (strand.kind()) {
                case FRAME -> { thickness = 0.05; red = 230; green = 160; blue = 20; alpha = 240; }
                case RADIAL -> { thickness = 0.038; red = 245; green = 180; blue = 30; alpha = 235; }
                case HUB -> { thickness = 0.03; red = 255; green = 200; blue = 60; alpha = 230; }
                default -> { thickness = 0.04; red = 255; green = 225; blue = 110; alpha = 215; }
            }
            Vec3 from = lie(entity, strand.start()), to = lie(entity, far > reach ? strand.start().lerp(strand.end(), (reach - near) / Math.max(0.01, far - near)) : strand.end());
            if (from.distanceToSqr(to) < 0.0001) continue;
            thickness *= tight < 0 ? 0.8 : 1 + flash * 1.2; green = (int) Mth.lerp(flash, green, 250); blue = (int) Mth.lerp(flash, blue, 210); alpha = (int) (alpha * beat * gone);
            Vec3 direction = to.subtract(from).normalize(), side = SolarBeamGeometry.widthAxis(direction).scale(thickness), up = direction.cross(side).normalize().scale(thickness);
            for (Vec3 width : new Vec3[]{side, up}) for (Vec3 point : new Vec3[]{from.add(width), to.add(width), to.subtract(width), from.subtract(width)})
                vertices.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z).setColor(red, green, blue, alpha);
        }
        super.render(entity, yaw, partial, pose, buffers, light);
    }
    /** On whatever ground there is under it. */
    private static Vec3 lie(GreedWebEntity web, Vec3 point) { return point.add(0, web.floor(point.x, point.z), 0); }
    @Override public ResourceLocation getTextureLocation(GreedWebEntity entity) { return ResourceLocation.withDefaultNamespace("textures/block/gold_block.png"); }
}
