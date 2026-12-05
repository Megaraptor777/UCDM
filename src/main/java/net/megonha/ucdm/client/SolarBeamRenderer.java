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
import net.megonha.ucdm.entity.ChromaticBeamGeometry;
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
    private static final Map<Integer, ArmAnchor> ARMS = new HashMap<>();
    private static final Map<Integer, GoldBeam> GOLD = new HashMap<>();
    private static final Map<Integer, GoldAnchor> GOLD_ARMS = new HashMap<>();
    private static final Map<Integer, NightmareBeam> NIGHTMARE = new HashMap<>();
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
        if (level == null) { HEADS.clear(); ARMS.clear(); GOLD_ARMS.clear(); }
    }

    public static void receive(ChromaticBeamPayload payload) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (CHROMATIC.size() >= 64 && !CHROMATIC.containsKey(payload.entityId())) CHROMATIC.remove(CHROMATIC.keySet().iterator().next());
        CHROMATIC.put(payload.entityId(), new ChromaticBeam(payload, level, level.getGameTime()));
    }
    public static void attachArms(MonochromaticEntity entity, Vec3 left, Vec3 right) {
        var level = Minecraft.getInstance().level;
        if (level != null) ARMS.put(entity.getId(), new ArmAnchor(left, right, level));
    }
    public static void receive(GoldBeamPayload payload) {
        var level = Minecraft.getInstance().level; if (level == null) return;
        if (GOLD.size() >= 64 && !GOLD.containsKey(payload.entityId())) GOLD.remove(GOLD.keySet().iterator().next());
        GOLD.put(payload.entityId(), new GoldBeam(payload, level, level.getGameTime()));
    }
    public static void receive(NightmareBeamPayload payload) {
        var level = Minecraft.getInstance().level; if (level == null) return;
        if (NIGHTMARE.size() >= 64 && !NIGHTMARE.containsKey(payload.entityId())) NIGHTMARE.remove(NIGHTMARE.keySet().iterator().next());
        NIGHTMARE.put(payload.entityId(), new NightmareBeam(payload, level, level.getGameTime()));
    }
    public static void attachGoldArms(PenasydEntity entity, List<Vec3> arms) {
        var level = Minecraft.getInstance().level; if (level != null) GOLD_ARMS.put(entity.getId(), new GoldAnchor(List.copyOf(arms), level));
    }

    /** vertexPosition already includes the actual entity translation, yaw, scale, and animated head transforms. */
    public static void attachHead(MaterNaturaGaiaEntity gaia, Vec3 vertexPosition) {
        var level = Minecraft.getInstance().level;
        if (level != null) HEADS.put(gaia.getId(), new HeadAnchor(vertexPosition, level));
    }

    public static void render(RenderLevelStageEvent event) {
        // Never reuse a vertex-space point from a previous camera frame.
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) { HEADS.clear(); ARMS.clear(); GOLD_ARMS.clear(); return; }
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
                    startWorld = gaia.getHeadEmitterPosition(partialTick);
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
            // A tube has real thickness from every angle, including the first-person player it is aimed at.
            tube(vertices, startVertex, endVertex, 0.35, 255, 210, 30, (int) (65 * fade));
            tube(vertices, startVertex, endVertex, 0.11, 255, 250, 130, (int) (255 * fade));
        }
        int rgb = Mth.hsvToRgb((minecraft.level.getGameTime() + partialTick) % 40 / 40F, 0.95F, 1);
        int red = rgb >> 16 & 255, green = rgb >> 8 & 255, blue = rgb & 255;
        for (ChromaticBeam beam : CHROMATIC.values()) {
            if (beam.level != minecraft.level) continue;
            var anchor = ARMS.get(beam.payload.entityId());
            var caster = minecraft.level.getEntity(beam.payload.entityId());
            var target = minecraft.level.getEntity(beam.payload.targetId());
            for (int arm = 0; arm < 2; arm++) {
                Vec3 startWorld = arm == 0 ? beam.payload.left() : beam.payload.right(), startVertex;
                if (anchor != null && anchor.level == minecraft.level) {
                    startVertex = arm == 0 ? anchor.left : anchor.right;
                    startWorld = transform(inverseWorldPose, startVertex).add(camera);
                } else {
                    if (caster instanceof MonochromaticEntity mono) startWorld = mono.armEmitter(arm == 1, partialTick);
                    startVertex = transform(worldPose, startWorld.subtract(camera));
                }
                Vec3 endWorld = arm == 0 ? beam.payload.leftEnd() : beam.payload.rightEnd();
                if (target instanceof LivingEntity living && living.isAlive()) endWorld = ChromaticBeamGeometry.visualEnd(minecraft.level, startWorld, living.getEyePosition(partialTick));
                Vec3 endVertex = transform(worldPose, endWorld.subtract(camera));
                if (startVertex.distanceToSqr(endVertex) < 0.000001) continue;
                float fade = Math.max(0, Math.min(1, (6 - (minecraft.level.getGameTime() - beam.started + partialTick)) / 3));
                tube(vertices, startVertex, endVertex, 1.25, red, green, blue, (int) (70 * fade));
                tube(vertices, startVertex, endVertex, 0.55, red, green, blue, (int) (255 * fade));
            }
        }
        for (GoldBeam beam : GOLD.values()) {
            if (beam.level != minecraft.level) continue;
            var anchor = GOLD_ARMS.get(beam.payload.entityId()); var caster = minecraft.level.getEntity(beam.payload.entityId());
            var target = minecraft.level.getEntity(beam.payload.targetId());
            for (int arm = 0; arm < 4; arm++) {
                Vec3 startWorld = beam.payload.origins().get(arm), startVertex;
                if (anchor != null && anchor.level == minecraft.level) { startVertex = anchor.points.get(arm); startWorld = transform(inverseWorldPose, startVertex).add(camera); }
                else { if (caster instanceof PenasydEntity penasyd) startWorld = penasyd.armEmitter(arm, partialTick); startVertex = transform(worldPose, startWorld.subtract(camera)); }
                Vec3 endWorld = beam.payload.ends().get(arm);
                if (target instanceof LivingEntity living && living.isAlive()) endWorld = SolarBeamGeometry.visualEnd(minecraft.level, startWorld, living.getEyePosition(partialTick));
                Vec3 endVertex = transform(worldPose, endWorld.subtract(camera)); if (startVertex.distanceToSqr(endVertex) < 0.000001) continue;
                float fade = Math.max(0, Math.min(1, (6 - (minecraft.level.getGameTime() - beam.started + partialTick)) / 3));
                tube(vertices, startVertex, endVertex, 0.3, 255, 180, 25, (int) (70 * fade));
                tube(vertices, startVertex, endVertex, 0.09, 255, 235, 115, (int) (255 * fade));
            }
        }
        // Kakareko's eye laser: a wide, faint crimson haze around a narrow dark-red core.
        for (NightmareBeam beam : NIGHTMARE.values()) {
            if (beam.level != minecraft.level) continue;
            var caster = minecraft.level.getEntity(beam.payload.entityId()); var target = minecraft.level.getEntity(beam.payload.targetId());
            Vec3 startWorld = caster instanceof KakarekoEntity kakareko ? kakareko.eyeEmitter(partialTick) : beam.payload.origin();
            Vec3 endWorld = target instanceof LivingEntity living && living.isAlive()
                    ? SolarBeamGeometry.visualEnd(minecraft.level, startWorld, living.getEyePosition(partialTick)) : beam.payload.end();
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
    private record ChromaticBeam(ChromaticBeamPayload payload, ClientLevel level, long started) { }
    private record ArmAnchor(Vec3 left, Vec3 right, ClientLevel level) { }
    private record GoldBeam(GoldBeamPayload payload, ClientLevel level, long started) { }
    private record GoldAnchor(List<Vec3> points, ClientLevel level) { }
    private record NightmareBeam(NightmareBeamPayload payload, ClientLevel level, long started) { }
}
