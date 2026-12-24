package net.megonha.ucdm.client;

import java.util.ArrayList;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.megonha.ucdm.network.SlashVisualPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

public final class SlashVisualRenderer {
    // TRAVEL: ticks the blade takes to reach its end; CLOSE: ticks the rift takes to seal at the end of its life.
    private static final int LIFETIME = 26, TRAVEL = 4, CLOSE = 10, MAX_EFFECTS = 160;
    private static final ArrayList<Visual> EFFECTS = new ArrayList<>();
    private SlashVisualRenderer() { }

    public static void receive(SlashVisualPayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        if (EFFECTS.size() >= MAX_EFFECTS) EFFECTS.removeFirst();
        EFFECTS.add(new Visual(payload, level, level.getGameTime()));
    }

    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        EFFECTS.removeIf(visual -> visual.level != level || level.getGameTime() - visual.started >= visual.life());
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || EFFECTS.isEmpty()) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        Vec3 camera = event.getCamera().getPosition();
        // At AFTER_PARTICLES the render system's model-view already carries the camera rotation; using
        // getModelViewMatrix() here rotated everything twice, displacing the cuts and tilting the ring.
        Matrix4f matrix = new Matrix4f(event.getPoseStack().last().pose());
        var buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (Visual visual : EFFECTS) {
            if (visual.level != minecraft.level) continue;
            float age = minecraft.level.getGameTime() - visual.started + partialTick;
            if (age < 0 || age >= visual.life()) continue;
            // 1 while the rift is open, shrinking to 0 as it seals.
            float open = Math.min(1, (visual.life() - age) / CLOSE);
            if (visual.payload.circular()) circle(vertices, matrix, visual.payload, camera, age, open);
            else blade(vertices, matrix, visual.payload, camera, age, open);
        }
        buffers.endBatch(SlashRenderType.BLADE);
    }

    private static void blade(VertexConsumer vertices, Matrix4f matrix, SlashVisualPayload payload, Vec3 camera, float age, float open) {
        Vec3 forward = payload.direction().normalize();
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        side = side.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = forward.cross(side).normalize();
        Vec3 bladeAxis = payload.vertical() ? up : side;
        if (payload.roll() != 0) bladeAxis = side.scale(Math.cos(payload.roll())).add(up.scale(Math.sin(payload.roll())));
        double travel = payload.reach() * Math.min(1, age / TRAVEL);
        double halfWidth = payload.halfWidth();

        // The cut left in space: a black tear outlined in white, so it reads against both bright and dark backgrounds.
        Vec3 origin = payload.origin();
        if (payload.style() == SlashVisualPayload.INVISIBLE) {   // nothing to see but a hairline seam where space was cut, and a shiver across it
            if (travel > 0.3) {
                Vec3[] path = new Vec3[17];
                for (int i = 0; i < path.length; i++) path[i] = origin.add(forward.scale(travel * i / (path.length - 1)));
                rift(vertices, matrix, camera, path, 0.025 * open, Math.min(1, open * 1.5F) * 0.5F, true, payload.style());
            }
            float shiver = Math.max(0, 1 - Math.abs(age - TRAVEL * 0.5F) / (TRAVEL * 0.6F));
            if (shiver > 0) {
                Vec3 at = origin.add(forward.scale(travel));
                Vec3[] seam = new Vec3[9];
                for (int i = 0; i < seam.length; i++) seam[i] = at.add(bladeAxis.scale(halfWidth * (-1 + 2.0 * i / (seam.length - 1))));
                rift(vertices, matrix, camera, seam, 0.03, shiver * 0.35F, true, payload.style());
            }
            return;
        }
        if (travel > 0.3) {
            Vec3[] path = new Vec3[17];
            for (int i = 0; i < path.length; i++) path[i] = origin.add(forward.scale(travel * i / (path.length - 1)));
            rift(vertices, matrix, camera, path, 0.07 * open, Math.min(1, open * 1.5F), true, payload.style());
        }

        // The travelling crescent: solid while moving, then it lingers briefly where it stopped and dissolves.
        float bladeAlpha = Math.max(0, Math.min(1, 1 - (age - TRAVEL - 4) / 6F));
        if (bladeAlpha <= 0) return;
        Vec3 center = origin.add(forward.scale(travel));
        for (int ghost = 2; ghost >= 0; ghost--) {
            Vec3[] arc = crescent(center.subtract(forward.scale(ghost * 0.8)), forward, bladeAxis, halfWidth * (1 - ghost * 0.1));
            if (ghost == 0) rift(vertices, matrix, camera, arc, 0.16, bladeAlpha, true, payload.style());
            else strip(vertices, matrix, camera, arc, 0.2, true, rim(payload.style(), 0), bladeAlpha * 0.25F / ghost);
        }
    }

    private static Vec3[] crescent(Vec3 center, Vec3 forward, Vec3 bladeAxis, double halfWidth) {
        Vec3[] points = new Vec3[25];
        for (int i = 0; i < points.length; i++) {
            double a = -1 + 2.0 * i / (points.length - 1);
            points[i] = center.add(bladeAxis.scale(a * halfWidth)).add(forward.scale((1 - a * a) * 0.9));
        }
        return points;
    }

    private static void circle(VertexConsumer vertices, Matrix4f matrix, SlashVisualPayload payload, Vec3 camera, float age, float open) {
        double radius = payload.reach() * Math.min(1, age / (payload.wide() ? SlashVisualPayload.WIDE_RING_TICKS : TRAVEL * 2F));
        if (radius < 0.1) return;
        Vec3[] ring = new Vec3[145];
        for (int i = 0; i < ring.length; i++) {
            double angle = i * Math.PI * 2 / (ring.length - 1);
            ring[i] = payload.origin().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
        }
        rift(vertices, matrix, camera, ring, 0.16 * open, Math.min(1, open * 1.5F), false, payload.style());
    }

    /** Rim colours (0xRRGGBB) for the outer glow (layer 0), the inner rim (1) and the core (2) of each palette. */
    private static int rim(int style, int layer) {
        if (style == SlashVisualPayload.BLOOD) return layer == 0 ? 0xC0101E : layer == 1 ? 0x780410 : 0x0A0003;
        if (style == SlashVisualPayload.DEMON) return layer == 0 ? 0xFFD21E : layer == 1 ? 0xE09A00 : 0x050403;
        if (style == SlashVisualPayload.INVISIBLE) return layer == 0 ? 0xE6DCFF : layer == 1 ? 0x6A4A8A : 0x000000;
        return layer == 0 ? 0xFFFFFF : layer == 1 ? 0xFAFAFA : 0x000000;
    }
    /** A dimensional tear (or a gash of black blood): wide rim underneath, sharp dark core on top. */
    private static void rift(VertexConsumer vertices, Matrix4f matrix, Vec3 camera, Vec3[] points, double halfWidth, float alpha, boolean taper, int style) {
        if (halfWidth <= 0.002 || alpha <= 0) return;
        strip(vertices, matrix, camera, points, halfWidth * 2.4, taper, rim(style, 0), alpha * 0.35F);
        strip(vertices, matrix, camera, points, halfWidth * 1.5, taper, rim(style, 1), alpha * 0.95F);
        strip(vertices, matrix, camera, points, halfWidth, taper, rim(style, 2), alpha);
    }

    /** Camera-facing ribbon through the points; with taper, it narrows to a point at both ends. */
    private static void strip(VertexConsumer vertices, Matrix4f matrix, Vec3 camera, Vec3[] points, double halfWidth, boolean taper, int color, float alpha) {
        Vec3[] widths = new Vec3[points.length];
        for (int i = 0; i < points.length; i++) {
            Vec3 tangent = points[Math.min(points.length - 1, i + 1)].subtract(points[Math.max(0, i - 1)]);
            Vec3 axis = tangent.cross(camera.subtract(points[i])).normalize();
            double profile = taper ? Math.sqrt(Math.sin(Math.PI * i / (points.length - 1))) : 1;
            widths[i] = axis.scale(halfWidth * profile);
        }
        for (int i = 0; i < points.length - 1; i++)
            quad(vertices, matrix, camera, points[i].add(widths[i]), points[i + 1].add(widths[i + 1]),
                    points[i + 1].subtract(widths[i + 1]), points[i].subtract(widths[i]), color, alpha);
    }

    private static void quad(VertexConsumer vertices, Matrix4f matrix, Vec3 camera, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, float alpha) {
        int opacity = Math.max(0, Math.min(255, (int) (alpha * 255)));
        for (Vec3 point : new Vec3[]{a, b, c, d})
            vertices.addVertex(matrix, (float) (point.x - camera.x), (float) (point.y - camera.y), (float) (point.z - camera.z)).setColor(color >> 16 & 255, color >> 8 & 255, color & 255, opacity);
    }

    private record Visual(SlashVisualPayload payload, ClientLevel level, long started) {
        int life() { return payload.wide() ? SlashVisualPayload.WIDE_RING_TICKS + CLOSE : LIFETIME; }
    }
}
