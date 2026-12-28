package net.megonha.ucdm.client;

import java.util.HashMap;
import java.util.Map;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.megonha.ucdm.network.SolarBeamPayload;
import net.megonha.ucdm.network.ChromaticBeamPayload;
import net.megonha.ucdm.network.GoldBeamPayload;
import net.megonha.ucdm.network.NightmareBeamPayload;
import net.megonha.ucdm.entity.KakarekoEntity;
import net.megonha.ucdm.entity.PenasydEntity;
import java.util.List;
import net.megonha.ucdm.entity.MaterNaturaGaiaEntity;
import net.megonha.ucdm.entity.MonochromaticEntity;
import net.minecraft.util.Mth;
import net.megonha.ucdm.entity.SolarBeamGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class SolarBeamRenderer {
    private static final Map<Integer, Beam> BEAMS = new HashMap<>();
    private static final Map<Integer, HeadAnchor> HEADS = new HashMap<>();
    private static final Map<Integer, ChromaticBeam> CHROMATIC = new HashMap<>();
    private static final Map<Integer, GoldBeam> GOLD = new HashMap<>();
    private static final Map<Integer, NightmareBeam> NIGHTMARE = new HashMap<>();
    private static final ElectroniteEffects.RayColors SUNLIGHT = new ElectroniteEffects.RayColors(0xFFA814, 0xFFD43C, 0xFFFCE0, 0xFFF4A0, 0xFF8C28);
    private SolarBeamRenderer() { }
    public static void receive(SolarBeamPayload payload) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (BEAMS.size() >= 64 && !BEAMS.containsKey(payload.entityId())) BEAMS.remove(BEAMS.keySet().iterator().next());
        BEAMS.put(payload.entityId(), new Beam(payload, level, level.getGameTime()));
    }
    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        BEAMS.values().removeIf(beam -> beam.level != level || level.getGameTime() - beam.started >= 6);
        CHROMATIC.values().removeIf(beam -> beam.level != level || level.getGameTime() - beam.started >= 6);
        GOLD.values().removeIf(beam -> beam.level != level || level.getGameTime() - beam.started >= 6);
        NIGHTMARE.values().removeIf(beam -> beam.level != level || level.getGameTime() - beam.started >= 6);
        if (level == null) HEADS.clear();
    }

    public static void receive(ChromaticBeamPayload payload) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (CHROMATIC.size() >= 64 && !CHROMATIC.containsKey(payload.entityId())) CHROMATIC.remove(CHROMATIC.keySet().iterator().next());
        ChromaticBeam old = CHROMATIC.get(payload.entityId());
        CHROMATIC.put(payload.entityId(), new ChromaticBeam(old != null && old.level == level ? old.payload : payload, payload, level, level.getGameTime()));
    }
    public static void receive(GoldBeamPayload payload) {
        var level = Minecraft.getInstance().level; if (level == null) return;
        if (GOLD.size() >= 64 && !GOLD.containsKey(payload.entityId())) GOLD.remove(GOLD.keySet().iterator().next());
        GoldBeam old = GOLD.get(payload.entityId());
        GOLD.put(payload.entityId(), new GoldBeam(old != null && old.level == level ? old.payload : payload, payload, level, level.getGameTime()));
    }
    public static void receive(NightmareBeamPayload payload) {
        var level = Minecraft.getInstance().level; if (level == null) return;
        if (NIGHTMARE.size() >= 64 && !NIGHTMARE.containsKey(payload.entityId())) NIGHTMARE.remove(NIGHTMARE.keySet().iterator().next());
        NightmareBeam old = NIGHTMARE.get(payload.entityId());
        NIGHTMARE.put(payload.entityId(), new NightmareBeam(payload, old != null && old.level == level ? old.payload.end() : payload.end(), level, level.getGameTime()));
    }

    /** vertexPosition already includes the actual entity translation, yaw, scale, and animated head transforms. */
    public static void attachHead(MaterNaturaGaiaEntity gaia, Vec3 vertexPosition) {
        var level = Minecraft.getInstance().level;
        if (level != null) HEADS.put(gaia.getId(), new HeadAnchor(vertexPosition, level));
    }

    public static void render(RenderLevelStageEvent event) {
        // Never reuse a vertex-space point from a previous camera frame.
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) { HEADS.clear(); return; }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || BEAMS.isEmpty() && CHROMATIC.isEmpty() && GOLD.isEmpty() && NIGHTMARE.isEmpty()) return;
        var minecraft = Minecraft.getInstance(); if (minecraft.level == null) return;
        Vec3 camera = event.getCamera().getPosition();
        Matrix4f worldPose = new Matrix4f(event.getPoseStack().last().pose());
        Matrix4f inverseWorldPose = new Matrix4f(worldPose).invert();
        var buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (Beam beam : BEAMS.values()) {
            if (beam.level != minecraft.level) continue;
            Vec3 startWorld = beam.payload.start();
            Vec3 startVertex;
            var head = HEADS.get(beam.payload.entityId());
            if (head != null && head.level == minecraft.level) {
                startVertex = head.vertexPosition;
                startWorld = transform(inverseWorldPose, startVertex).add(camera);
            } else {
                if (minecraft.level.getEntity(beam.payload.entityId()) instanceof MaterNaturaGaiaEntity gaia)
                    startWorld = gaia.ray.throat != null ? gaia.ray.throat : gaia.getHeadEmitterPosition(partialTick);
                startVertex = transform(worldPose, startWorld.subtract(camera));
            }

            Vec3 endWorld = beam.payload.end();
            if (minecraft.level.getEntity(beam.payload.targetId()) instanceof LivingEntity target && target.isAlive())
                endWorld = SolarBeamGeometry.visualEnd(minecraft.level, startWorld, target.getEyePosition(partialTick));
            else endWorld = SolarBeamGeometry.limitEnd(startWorld, endWorld);
            Vec3 endVertex = transform(worldPose, endWorld.subtract(camera));
            if (startVertex.distanceToSqr(endVertex) < 0.000001) continue;
            float age = minecraft.level.getGameTime() - beam.started + partialTick;
            float fade = Math.max(0, Math.min(1, (6 - age) / 3));
            // up her throat and out between her teeth, with real thickness from every angle, including the first-person player it is aimed at
            float time = (minecraft.level.getGameTime() % 24000) + partialTick, beat = fade * (0.93F + 0.07F * Mth.sin(time * 1.9F));
            ElectroniteEffects.mouthRay(vertices, startVertex, endVertex, time, fade, 2.1, SUNLIGHT);
            ElectroniteEffects.sphere(vertices, endVertex, worldPose, 0.8 * beat, 255, 190, 40, 100); ElectroniteEffects.sphere(vertices, endVertex, worldPose, 0.4 * beat, 255, 250, 205, 190);
        }
        int rgb = Mth.hsvToRgb((minecraft.level.getGameTime() + partialTick) % 40 / 40F, 0.95F, 1);
        int red = rgb >> 16 & 255, green = rgb >> 8 & 255, blue = rgb & 255;
        for (ChromaticBeam beam : CHROMATIC.values()) {
            if (beam.level != minecraft.level) continue;
            var caster = minecraft.level.getEntity(beam.payload.entityId());
            float moved = Math.min(1, minecraft.level.getGameTime() - beam.started + partialTick);
            for (int arm = 0; arm < 2; arm++) {
                Vec3 startWorld = caster instanceof MonochromaticEntity mono ? mono.armEmitter(arm == 1, partialTick) : arm == 0 ? beam.payload.left() : beam.payload.right();
                Vec3 startVertex = transform(worldPose, startWorld.subtract(camera));
                // where the server's ray really ends: it trails behind his prey, it is not on it
                Vec3 endWorld = arm == 0 ? beam.before.leftEnd().lerp(beam.payload.leftEnd(), moved) : beam.before.rightEnd().lerp(beam.payload.rightEnd(), moved);
                Vec3 endVertex = transform(worldPose, endWorld.subtract(camera));
                if (startVertex.distanceToSqr(endVertex) < 0.000001) continue;
                float fade = Math.max(0, Math.min(1, (6 - (minecraft.level.getGameTime() - beam.started + partialTick)) / 3));
                tube(vertices, startVertex, endVertex, 1.25, red, green, blue, (int) (70 * fade));
                tube(vertices, startVertex, endVertex, 0.55, red, green, blue, (int) (255 * fade));
            }
        }
        for (GoldBeam beam : GOLD.values()) {
            if (beam.level != minecraft.level) continue;
            var caster = minecraft.level.getEntity(beam.payload.entityId());
            // where the server has them: four that meet on the way and go on as one, slower than whoever runs from them
            float since = minecraft.level.getGameTime() - beam.started + partialTick, moved = Math.min(1, since), fade = Math.max(0, Math.min(1, (6 - since) / 3)), beat = 1 + 0.12F * Mth.sin((minecraft.level.getGameTime() % 24000 + partialTick) * 1.7F);
            Vec3 meet = transform(worldPose, beam.before.meet().lerp(beam.payload.meet(), moved).subtract(camera)), last = transform(worldPose, beam.before.end().lerp(beam.payload.end(), moved).subtract(camera));
            if (meet.distanceToSqr(last) > 0.01) { tube(vertices, meet, last, 0.42 * beat, 255, 180, 25, (int) (70 * fade)); tube(vertices, meet, last, 0.17 * beat, 255, 235, 115, (int) (255 * fade)); }
            ElectroniteEffects.sphere(vertices, meet, worldPose, 0.5 * beat, 255, 200, 60, (int) (90 * fade)); ElectroniteEffects.sphere(vertices, last, worldPose, 0.55 * beat, 255, 200, 60, (int) (90 * fade)); ElectroniteEffects.sphere(vertices, last, worldPose, 0.28 * beat, 255, 245, 180, (int) (200 * fade));
            for (int arm = 0; arm < 4; arm++) {
                Vec3 startWorld = caster instanceof PenasydEntity penasyd ? penasyd.armEmitter(arm, partialTick) : beam.payload.origins().get(arm);
                Vec3 startVertex = transform(worldPose, startWorld.subtract(camera));
                if (startVertex.distanceToSqr(meet) < 0.000001) continue;
                tube(vertices, startVertex, meet, 0.26, 255, 180, 25, (int) (70 * fade));
                tube(vertices, startVertex, meet, 0.08, 255, 235, 115, (int) (255 * fade));
            }
        }
        // Kakareko's eye laser: a wide, faint crimson haze around a narrow dark-red core.
        for (NightmareBeam beam : NIGHTMARE.values()) {
            if (beam.level != minecraft.level) continue;
            // it ends where the server has it: it lags behind whoever runs from it, and stops at the walls
            Vec3 startWorld = minecraft.level.getEntity(beam.payload.entityId()) instanceof KakarekoEntity kakareko ? kakareko.eyeEmitter(partialTick) : beam.payload.origin();
            Vec3 endWorld = beam.before.lerp(beam.payload.end(), Math.min(1, minecraft.level.getGameTime() - beam.started + partialTick));
            Vec3 startVertex = transform(worldPose, startWorld.subtract(camera)), endVertex = transform(worldPose, endWorld.subtract(camera));
            if (startVertex.distanceToSqr(endVertex) < 0.000001) continue;
            float fade = Math.max(0, Math.min(1, (6 - (minecraft.level.getGameTime() - beam.started + partialTick)) / 3));
            tube(vertices, startVertex, endVertex, 0.42, 150, 0, 8, (int) (80 * fade));
            tube(vertices, startVertex, endVertex, 0.14, 190, 10, 14, (int) (255 * fade));
        }
        buffers.endBatch(SlashRenderType.BLADE);
    }

    private static Vec3 transform(Matrix4f pose, Vec3 point) {
        Vector3f value = new Vector3f((float) point.x, (float) point.y, (float) point.z);
        pose.transformPosition(value);
        return new Vec3(value.x, value.y, value.z);
    }

    private static void tube(VertexConsumer vertices, Vec3 start, Vec3 end, double radius, int r, int g, int b, int alpha) {
        Vec3 direction = end.subtract(start).normalize();
        Vec3 side = SolarBeamGeometry.widthAxis(direction).scale(radius);
        Vec3 up = direction.cross(side).normalize().scale(radius);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4, next = (i + 1) * Math.PI / 4;
            Vec3 first = side.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Vec3 second = side.scale(Math.cos(next)).add(up.scale(Math.sin(next)));
            quad(vertices, start.add(first), end.add(first), end.add(second), start.add(second), r, g, b, alpha);
            quad(vertices, start, start.add(first), start.add(second), start, r, g, b, alpha);
            quad(vertices, end, end.add(second), end.add(first), end, r, g, b, alpha);
        }
    }

    private static void quad(VertexConsumer vertices, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int r, int g, int bColor, int alpha) {
        for (Vec3 point : new Vec3[]{a, b, c, d})
            vertices.addVertex((float) point.x, (float) point.y, (float) point.z).setColor(r, g, bColor, alpha);
    }

    private record Beam(SolarBeamPayload payload, ClientLevel level, long started) { }
    private record HeadAnchor(Vec3 vertexPosition, ClientLevel level) { }
    private record ChromaticBeam(ChromaticBeamPayload before, ChromaticBeamPayload payload, ClientLevel level, long started) { }
    private record GoldBeam(GoldBeamPayload before, GoldBeamPayload payload, ClientLevel level, long started) { }
    private record NightmareBeam(NightmareBeamPayload payload, Vec3 before, ClientLevel level, long started) { }
}
