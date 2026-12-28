package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.megonha.ucdm.entity.SolarBeamGeometry;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.megonha.ucdm.network.ForceFieldPayload;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Electronite's energy visuals: jagged lightning from the hands, turret tracers, the red crown laser, the taser bolt,
 * harpoon ropes and the lilac Electromagnetic Pulse, plus Nexus Drake's violet chest laser, drone beams and tracers. Lines start at anchors recorded on the animated model this frame
 * (so they leave exactly from the hands, chest, crown, turrets or mechanical arms) and end on the live target.
 * Also King Lurker's violet Gamma Ray from the forehead and the orange force fields around him and his servants, and
 * Royal Saurophaganax's jet of fire and the red blurs of Mayfly, and Made In Sauron's sweeping flamethrower.
 */
public final class ElectroniteEffects {
    private static final List<Arc> ARCS = new ArrayList<>();
    private static final List<Pulse> PULSES = new ArrayList<>();
    private static final List<Field> FIELDS = new ArrayList<>();
    /** Vertex-space anchor points per entity and anchor id, valid for the current frame only. */
    private static final Map<Long, Vec3> ANCHORS = new HashMap<>();
    /** Made In Sauron's breath: where it was sent on each of the last ticks (as far as it could go), newest first, per caster. */
    private static final Map<Integer, java.util.ArrayDeque<Vec3>> JETS = new HashMap<>();
    /** Where each of Scathrax's jets ended a tick ago, so it sweeps after its prey instead of jumping. */
    private static final Map<Long, Vec3> SWEEPS = new HashMap<>();
    private ElectroniteEffects() { }

    public static void receive(ElectroniteArcPayload payload) {
        var level = Minecraft.getInstance().level; if (level == null) return;
        if (ARCS.size() > 256) ARCS.remove(0);
        if (sweeps(payload.kind())) {
            long key = ((long) payload.casterId() << 8) | payload.anchor(); SWEEPS.remove(key);
            for (Arc arc : ARCS) if (arc.payload.kind() == payload.kind() && arc.payload.casterId() == payload.casterId() && arc.payload.anchor() == payload.anchor()) SWEEPS.put(key, arc.payload.end());
        }
        // A laser segment is refreshed every tick: keep only the newest per caster.
        if (payload.kind() == ElectroniteArcPayload.LASER || payload.kind() == ElectroniteArcPayload.BLOOD_JET
                || payload.kind() == ElectroniteArcPayload.POISON_JET || payload.kind() == ElectroniteArcPayload.VINE_ROPE
                || payload.kind() == ElectroniteArcPayload.VIOLET_LASER || payload.kind() == ElectroniteArcPayload.VIOLET_BEAM
                || payload.kind() == ElectroniteArcPayload.GAMMA_RAY || payload.kind() == ElectroniteArcPayload.DEATH_RAY
                || payload.kind() == ElectroniteArcPayload.TELEKINESIS || payload.kind() == ElectroniteArcPayload.GOLEM_LASER
                || payload.kind() == ElectroniteArcPayload.GOLEM_LASER_BIG || payload.kind() == ElectroniteArcPayload.FLAME_JET
                || payload.kind() == ElectroniteArcPayload.ABSORB_BEAM || payload.kind() == ElectroniteArcPayload.AERO_BEAM || payload.kind() == ElectroniteArcPayload.SAURON_JET
                || payload.kind() == ElectroniteArcPayload.GOLD_RAY)
            ARCS.removeIf(arc -> arc.payload.casterId() == payload.casterId() && arc.payload.kind() == payload.kind() && arc.payload.anchor() == payload.anchor());
        if (payload.kind() == ElectroniteArcPayload.SAURON_JET) {
            var sent = JETS.computeIfAbsent(payload.casterId(), id -> new java.util.ArrayDeque<>());
            sent.addFirst(payload.end().subtract(payload.start()));
            while (sent.size() > 10) sent.removeLast();
        }
        ARCS.add(new Arc(payload, level, level.getGameTime(), level.random.nextLong()));
    }
    /** The beams whose end glides from where it was a tick ago to where it is. */
    private static boolean sweeps(int kind) { return kind == ElectroniteArcPayload.BLOOD_JET || kind == ElectroniteArcPayload.DEATH_RAY || kind == ElectroniteArcPayload.GOLD_RAY || kind == ElectroniteArcPayload.ABSORB_BEAM; }
    public static void receive(EnergySpherePayload payload) {
        var level = Minecraft.getInstance().level; if (level != null) PULSES.add(new Pulse(payload, level, level.getGameTime()));
    }
    public static void receive(ForceFieldPayload payload) {
        var level = Minecraft.getInstance().level; if (level == null) return;
        FIELDS.removeIf(field -> field.payload.entityId() == payload.entityId());
        FIELDS.add(new Field(payload, level, level.getGameTime()));
    }
    /** Where that anchor is this frame, in the renderer's space, or null if its model was not drawn. */
    static Vec3 anchorAt(int entityId, int anchor) { return ANCHORS.get(((long) entityId << 8) | anchor); }
    /** Where the beam of that anchor ends this frame, in the world, or null if there is none. */
    static Vec3 beamEnd(int entityId, int anchor, float partial) {
        for (Arc arc : ARCS) if (arc.payload.casterId() == entityId && arc.payload.anchor() == anchor)
            return arc.payload.targetId() >= 0 && arc.level.getEntity(arc.payload.targetId()) instanceof LivingEntity target && target.isAlive() ? target.getPosition(partial).add(0, target.getBbHeight() * 0.6, 0) : arc.payload.end();
        return null;
    }
    public static void anchor(int entityId, int anchor, Vec3 vertexPosition) { ANCHORS.put(((long) entityId << 8) | anchor, vertexPosition); }

    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        ARCS.removeIf(arc -> arc.level != level || level.getGameTime() - arc.started >= arc.payload.ticks());
        JETS.keySet().removeIf(id -> ARCS.stream().noneMatch(arc -> arc.payload.kind() == ElectroniteArcPayload.SAURON_JET && arc.payload.casterId() == id));
        if (ARCS.isEmpty()) SWEEPS.clear();
        PULSES.removeIf(pulse -> pulse.level != level || level.getGameTime() - pulse.started >= pulse.payload.ticks());
        FIELDS.removeIf(field -> field.level != level || level.getGameTime() - field.started >= field.payload.ticks()
                || !(level.getEntity(field.payload.entityId()) instanceof LivingEntity entity) || !entity.isAlive());
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) { ANCHORS.clear(); return; }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || ARCS.isEmpty() && PULSES.isEmpty() && FIELDS.isEmpty()) return;
        var minecraft = Minecraft.getInstance(); if (minecraft.level == null) return;
        Vec3 camera = event.getCamera().getPosition();
        Matrix4f pose = new Matrix4f(event.getPoseStack().last().pose());
        VertexConsumer vertices = minecraft.renderBuffers().bufferSource().getBuffer(SlashRenderType.BLADE);
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        long time = minecraft.level.getGameTime();
        for (Arc arc : ARCS) {
            if (arc.level != minecraft.level) continue;
            var payload = arc.payload;
            Vec3 start = ANCHORS.get(((long) payload.casterId() << 8) | payload.anchor());
            if (start == null) start = transform(pose, payload.start().subtract(camera));
            Vec3 endWorld = payload.end();
            if (payload.targetId() >= 0 && minecraft.level.getEntity(payload.targetId()) instanceof LivingEntity target && target.isAlive())
                endWorld = target.getPosition(partial).add(0, target.getBbHeight() * 0.6, 0);
            if (sweeps(payload.kind()) && SWEEPS.get(((long) payload.casterId() << 8) | payload.anchor()) instanceof Vec3 before && before.distanceToSqr(endWorld) < 64)
                endWorld = before.lerp(endWorld, Math.min(1, time - arc.started + partial));
            Vec3 end = transform(pose, endWorld.subtract(camera));
            if (start.distanceToSqr(end) < 0.0001) continue;
            float age = time - arc.started + partial, fade = Math.max(0, Math.min(1, (payload.ticks() - age) / Math.max(1, payload.ticks() * 0.5F)));
            switch (payload.kind()) {
                case ElectroniteArcPayload.LIGHTNING_BLUE -> lightning(vertices, start, end, arc.seed + time, 0.22, 40, 70, 255, 205, 215, 255, fade, 2);
                case ElectroniteArcPayload.LIGHTNING_YELLOW -> lightning(vertices, start, end, arc.seed + time, 0.22, 255, 210, 30, 255, 250, 200, fade, 2);
                case ElectroniteArcPayload.TASER -> lightning(vertices, start, end, arc.seed + time, 0.12, 120, 230, 255, 235, 255, 255, fade, 0);
                case ElectroniteArcPayload.TRACER -> { tube(vertices, start, end, 0.05, 255, 220, 120, (int) (230 * fade)); tube(vertices, start, end, 0.13, 255, 160, 40, (int) (60 * fade)); }
                case ElectroniteArcPayload.LASER -> {
                    float flicker = 0.85F + 0.15F * (float) Math.sin(age * 2.7);
                    tube(vertices, start, end, 0.38 * flicker, 255, 20, 20, 70); tube(vertices, start, end, 0.16, 255, 60, 60, 200); tube(vertices, start, end, 0.06, 255, 225, 225, 255);
                }
                case ElectroniteArcPayload.HARPOON -> rope(vertices, start, end);
                case ElectroniteArcPayload.VIOLET_LASER -> {
                    float flicker = 0.85F + 0.15F * (float) Math.sin(age * 3.1);
                    tube(vertices, start, end, 0.5 * flicker, 150, 60, 255, 60); tube(vertices, start, end, 0.22, 180, 110, 255, 190); tube(vertices, start, end, 0.08, 245, 230, 255, 255);
                }
                case ElectroniteArcPayload.VIOLET_BEAM -> {
                    float flicker = 0.8F + 0.2F * (float) Math.sin(age * 4.3);
                    tube(vertices, start, end, 0.17 * flicker, 150, 60, 255, 70); tube(vertices, start, end, 0.05, 235, 215, 255, 240);
                }
                case ElectroniteArcPayload.VIOLET_TRACER -> { tube(vertices, start, end, 0.05, 230, 205, 255, (int) (230 * fade)); tube(vertices, start, end, 0.13, 150, 80, 255, (int) (60 * fade)); }
                case ElectroniteArcPayload.BLOOD_JET -> bloodJet(vertices, start, end, age);
                case ElectroniteArcPayload.POISON_JET -> poisonJet(vertices, start, end, age);
                case ElectroniteArcPayload.VINE_ROPE -> vineRope(vertices, start, end, age);
                case ElectroniteArcPayload.GAMMA_RAY -> gammaRay(vertices, start, end, age);
                case ElectroniteArcPayload.DEATH_RAY -> deathRay(vertices, start, end, age);
                case ElectroniteArcPayload.GOLD_THREAD -> { double out = Math.min(1, age / 4); Vec3 tip = start.lerp(end, out); tube(vertices, start, tip, 0.12, 255, 190, 30, 60); tube(vertices, start, tip, 0.03, 255, 232, 130, 235); }
                case ElectroniteArcPayload.GOLD_RAY -> {
                    float flicker = 0.88F + 0.12F * (float) Math.sin(age * 3.3);
                    tube(vertices, start, end, 0.6 * flicker, 255, 170, 20, 70); tube(vertices, start, end, 0.3, 255, 205, 60, 190); tube(vertices, start, end, 0.12, 255, 248, 205, 255); sphere(vertices, end, pose, 0.8 * flicker, 255, 200, 50, 110);
                }
                case ElectroniteArcPayload.GOLEM_LASER -> golemLaser(vertices, pose, start, end, age, 1);
                case ElectroniteArcPayload.GOLEM_LASER_BIG -> golemLaser(vertices, pose, start, end, age, 2.6);
                case ElectroniteArcPayload.TELEKINESIS -> telekinesis(vertices, pose, start, end, age, payload.anchor());
                case ElectroniteArcPayload.FLAME_JET -> flameJet(vertices, pose, start, end, age);
                case ElectroniteArcPayload.SAURON_JET -> { var sent = JETS.get(payload.casterId()); if (sent != null) SauronBreath.draw(vertices, pose, start, new ArrayList<>(sent), age, time % 24000 + partial, SauronBreath.SAURON); }
                case ElectroniteArcPayload.MAYFLY_STREAK -> mayflyStreak(vertices, start, end, age, payload.ticks(), arc.seed);
                case ElectroniteArcPayload.ABSORB_BEAM -> absorbBeam(vertices, pose, start, end, age);
                case ElectroniteArcPayload.AERO_BEAM -> aeroBeam(vertices, pose, start, end, age);
                default -> { }
            }
        }
        for (Pulse pulse : PULSES) {
            if (pulse.level != minecraft.level) continue;
            int life = pulse.payload.ticks(), color = pulse.payload.color();
            float age = time - pulse.started + partial, grow = Math.min(1, age / (life * 0.55F));
            double radius = pulse.payload.radius() * (1 - Math.pow(1 - grow, 3));
            int alpha = (int) (110 * Math.max(0, Math.min(1, (life - age) / (life * 0.45F))));
            int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
            Vec3 center = transform(pose, pulse.payload.center().subtract(camera));
            sphere(vertices, center, pose, radius, r, g, b, alpha);
            // A paler inner shell and a bright band at the shock front.
            sphere(vertices, center, pose, radius * 0.97, (r + 255) / 2, (g + 255) / 2, (b + 255) / 2, alpha / 3);
            sphere(vertices, center, pose, radius * 1.02, (r + 255) / 2, (g + 255) / 2, (b + 255) / 2, alpha / 4);
        }
        for (Field field : FIELDS) {
            if (field.level != minecraft.level || !(minecraft.level.getEntity(field.payload.entityId()) instanceof LivingEntity entity)) continue;
            forceField(vertices, pose, camera, entity, field, time - field.started + partial, partial);
        }
        minecraft.renderBuffers().bufferSource().endBatch(SlashRenderType.BLADE);   // draw with the world's matrices, not the GUI's
    }
    /**
     * A force field: an orange shell that snaps shut around the body, shimmering with bright bands that sweep over it
     * and flickering just before it fails.
     */
    private static void forceField(VertexConsumer vertices, Matrix4f pose, Vec3 camera, Entity entity, Field field, float age, float partial) {
        int life = field.payload.ticks(), color = field.payload.color();
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        float open = Math.min(1, age / 5F), left = life - age;
        float flicker = left < 20 ? (0.55F + 0.45F * (float) Math.abs(Math.sin(age * 1.7))) : 1;
        double radius = Math.max(entity.getBbWidth(), entity.getBbHeight()) * 0.62 + 0.4;
        Vec3 middle = entity.getPosition(partial).add(0, entity.getBbHeight() * 0.5, 0).subtract(camera);
        if (entity instanceof net.megonha.ucdm.entity.KingLurkerEntity king) {   // the king is much longer than wide: so is his field
            Vec3 size = net.megonha.ucdm.entity.KingLurkerEntity.FIELD_SIZE; radius = size.z;
            middle = king.getPosition(partial).add(0, net.megonha.ucdm.entity.KingLurkerEntity.FIELD_HEIGHT, 0).subtract(camera);
            pose = new Matrix4f(pose).translate((float) middle.x, (float) middle.y, (float) middle.z).rotateY(-net.minecraft.util.Mth.rotLerp(partial, king.yBodyRotO, king.yBodyRot) * net.minecraft.util.Mth.DEG_TO_RAD).scale((float) (size.x / size.z), (float) (size.y / size.z), 1);
            middle = Vec3.ZERO;
        }
        radius *= 0.7 + 0.3 * open + 0.015 * Math.sin(age * 0.6);
        Vec3 center = transform(pose, middle);
        int alpha = (int) (70 * flicker * open);
        sphere(vertices, center, pose, radius, r, g, b, alpha);
        sphere(vertices, center, pose, radius * 0.96, (r + 255) / 2, (g + 255) / 2, (b + 255) / 2, alpha / 3);
        // Bright bands sliding over the shell: rings tilted on three axes, turning slowly.
        Vec3 x = transformDirection(pose, new Vec3(1, 0, 0)), y = transformDirection(pose, new Vec3(0, 1, 0)), z = transformDirection(pose, new Vec3(0, 0, 1));
        for (int ring = 0; ring < 3; ring++) {
            double tilt = ring * Math.PI / 3 + age * 0.03, spin = age * (0.05 + ring * 0.02);
            Vec3 axisA = x.scale(Math.cos(tilt)).add(z.scale(Math.sin(tilt))), axisB = y;
            Vec3 previous = null;
            for (int i = 0; i <= 28; i++) {
                double a = spin + i * Math.PI * 2 / 28;
                Vec3 point = center.add(axisA.scale(Math.cos(a) * radius * 1.01)).add(axisB.scale(Math.sin(a) * radius * 1.01));
                if (previous != null) tube(vertices, previous, point, 0.035 * radius, 255, (g + 255) / 2, b / 2, (int) (150 * flicker * open));
                previous = point;
            }
        }
    }
    /** Lord Golem's eye laser: a wide red beam with a white-hot core, wavering heat around it and a glowing scorch at the end. */
    private static void golemLaser(VertexConsumer vertices, Matrix4f pose, Vec3 start, Vec3 end, float age, double width) {
        float flicker = 0.85F + 0.15F * (float) Math.sin(age * 3.9);
        tube(vertices, start, end, 0.95 * width * flicker, 255, 30, 10, 45);
        tube(vertices, start, end, 0.55 * width, 255, 50, 20, 120);
        tube(vertices, start, end, 0.28 * width, 255, 120, 80, 220);
        tube(vertices, start, end, 0.1 * width, 255, 240, 220, 255);
        sphere(vertices, end, pose, 0.7 * width * flicker, 255, 90, 30, 90);
        sphere(vertices, start, pose, 0.35 * width, 255, 60, 30, 120);
    }
    /**
     * Aerocolossus's Ocular Energy Ray: wider than Lord Golem's Concentrated Ray, violet from a lilac haze to a white
     * core, with rings of light running down it from the eye and a blossom of light where it bores into the world.
     */
    private static void aeroBeam(VertexConsumer vertices, Matrix4f pose, Vec3 start, Vec3 end, float age) {
        float flicker = 0.88F + 0.12F * (float) Math.sin(age * 3.3);
        double width = 3.2;
        tube(vertices, start, end, 1.0 * width * flicker, 150, 60, 255, 40);
        tube(vertices, start, end, 0.62 * width, 170, 90, 255, 110);
        tube(vertices, start, end, 0.32 * width, 210, 160, 255, 200);
        tube(vertices, start, end, 0.12 * width, 250, 240, 255, 255);
        Vec3 axis = end.subtract(start); double length = axis.length();
        if (length > 1) for (int k = 0; k < 6; k++) {   // rings racing from the eye to the target
            double t = ((age * 0.08 + k / 6.0) % 1.0), at = t * length;
            Vec3 a = start.add(axis.scale(Math.max(0, at - 0.6) / length)), b = start.add(axis.scale(Math.min(length, at + 0.6) / length));
            tube(vertices, a, b, 1.15 * width, 230, 200, 255, (int) (90 * (1 - t)));
        }
        sphere(vertices, end, pose, 0.9 * width * flicker, 190, 120, 255, 100);
        sphere(vertices, start, pose, 0.45 * width, 220, 170, 255, 150);
    }
    /**
     * Royal Saurophaganax's flamethrower: a cone of fire widening from the jaws, layered from a white-yellow core to
     * ragged red edges, its rings rolling outward and wavering so it never looks like a solid tube.
     */
    private static void flameJet(VertexConsumer vertices, Matrix4f pose, Vec3 start, Vec3 end, float age) {
        flameJet(vertices, pose, start, end, age, PYRO_FIRES[0], 4, 0.09);
    }
    /**
     * Pyrotitan's four fires, each a palette of four layers from the ragged edge to the core: common (red to white-yellow),
     * blue (deep blue to white), green (dark green to pale green) and black (violet-black with a red rim to lilac).
     */
    static final int[][] PYRO_FIRES = {
            {220, 50, 15, 255, 110, 25, 255, 180, 50, 255, 245, 190},
            {30, 70, 220, 60, 140, 255, 130, 200, 255, 230, 245, 255},
            {20, 150, 40, 60, 220, 80, 140, 255, 140, 225, 255, 215},
            {150, 20, 30, 70, 20, 110, 120, 50, 190, 215, 180, 255}};
    private static void flameJet(VertexConsumer vertices, Matrix4f pose, Vec3 start, Vec3 end, float age, int[] c, double widest, double widening) {
        Vec3 axis = end.subtract(start); double length = axis.length();
        Vec3 direction = axis.normalize(), side = SolarBeamGeometry.widthAxis(direction), up = direction.cross(side).normalize();
        int segments = Math.max(6, (int) (length * 1.5));
        Vec3 previous = start;
        for (int i = 1; i <= segments; i++) {
            double t = i / (double) segments, along = t * length, roll = Math.sin(along * 0.9 - age * 1.9);
            double radius = Math.min(widest, 0.5 + along * widening) * (0.85 + 0.15 * roll);
            Vec3 point = start.add(axis.scale(t)).add(side.scale(Math.sin(along * 0.5 - age * 1.3) * radius * 0.12)).add(up.scale(Math.cos(along * 0.4 - age) * radius * 0.1));
            int fade = (int) (255 * Math.min(1, (1 - t) * 4 + 0.15));
            tube(vertices, previous, point, radius, c[0], c[1], c[2], fade * 30 / 255);
            tube(vertices, previous, point, radius * 0.72, c[3], c[4], c[5], fade * 70 / 255);
            tube(vertices, previous, point, radius * 0.45, c[6], c[7], c[8], fade * 120 / 255);
            tube(vertices, previous, point, radius * 0.2, c[9], c[10], c[11], fade * 200 / 255);
            previous = point;
        }
        sphere(vertices, start, pose, 0.6 + 0.1 * Math.sin(age * 2.1), c[6], c[7], c[8], 140);
        sphere(vertices, end, pose, Math.min(widest, 0.5 + length * widening) * 0.8, c[3], c[4], c[5], 60);
    }
    /**
     * A Mayfly dash: a red, spiky blur streaking across the arena, a bright core with jagged spikes thrown off on both
     * sides, snapping in from the start and fading from the tail.
     */
    private static void mayflyStreak(VertexConsumer vertices, Vec3 start, Vec3 end, float age, int life, long seed) {
        RandomSource random = RandomSource.create(seed);
        Vec3 axis = end.subtract(start); double length = axis.length();
        Vec3 direction = axis.normalize(), side = SolarBeamGeometry.widthAxis(direction), up = direction.cross(side).normalize();
        double head = Math.min(1, age / 2.5), tail = Math.max(0, (age - 2) / Math.max(1, life - 2));
        if (head <= tail) return;
        Vec3 a = start.add(axis.scale(tail)), b = start.add(axis.scale(head));
        int alpha = (int) (255 * Math.max(0, 1 - age / life));
        tube(vertices, a, b, 1.8, 255, 20, 20, alpha / 5);
        tube(vertices, a, b, 0.9, 255, 40, 30, alpha / 2);
        tube(vertices, a, b, 0.25, 255, 210, 200, alpha);
        int spikes = (int) (length * 2.2);
        for (int i = 0; i < spikes; i++) {
            double t = random.nextDouble(), angle = random.nextDouble() * Math.PI * 2, reach = 1.2 + random.nextDouble() * 3.0;
            if (t < tail || t > head) continue;
            Vec3 root = start.add(axis.scale(t)), out = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
            Vec3 tip = root.add(out.scale(reach)).subtract(direction.scale(reach * 1.4));   // swept back, like speed lines
            tube(vertices, root, tip, 0.1, 255, 30, 30, alpha * 3 / 4);
        }
    }
    /**
     * Rocket Tyrant's Absorption Ray: a black core inside a wavering purple sheath, with a white thread spiralling back
     * along it toward his hand (the life it drains), and a dark knot where it bites.
     */
    private static void absorbBeam(VertexConsumer vertices, Matrix4f pose, Vec3 start, Vec3 end, float age) {
        Vec3 axis = end.subtract(start); double length = axis.length();
        Vec3 direction = axis.normalize(), side = SolarBeamGeometry.widthAxis(direction), up = direction.cross(side).normalize();
        float flicker = 0.85F + 0.15F * (float) Math.sin(age * 3.7);
        tube(vertices, start, end, 0.34 * flicker, 150, 50, 230, 70);
        tube(vertices, start, end, 0.2, 110, 30, 190, 150);
        tube(vertices, start, end, 0.1, 8, 4, 14, 245);
        int segments = Math.max(6, (int) (length * 3));
        Vec3 previous = end;
        for (int i = 1; i <= segments; i++) {
            double t = i / (double) segments, a = t * length * 2.6 + age * 1.4;   // running from the prey back to his hand
            Vec3 point = end.subtract(axis.scale(t)).add(side.scale(Math.cos(a) * 0.16)).add(up.scale(Math.sin(a) * 0.16));
            tube(vertices, previous, point, 0.035, 245, 235, 255, 230);
            previous = point;
        }
        sphere(vertices, end, pose, 0.45 * flicker, 40, 10, 70, 160);
        sphere(vertices, start, pose, 0.25, 180, 120, 255, 150);
    }
    /** Xal'thurion's Death Ray: a black beam rimmed in gold, flickering, with a thin gold thread twisting along its core. */
    static void deathRay(VertexConsumer vertices, Vec3 start, Vec3 end, float age) {
        Vec3 axis = end.subtract(start); double length = axis.length();
        Vec3 direction = axis.normalize(), side = SolarBeamGeometry.widthAxis(direction), up = direction.cross(side).normalize();
        float flicker = 0.85F + 0.15F * (float) Math.sin(age * 4.1);
        tube(vertices, start, end, 0.32 * flicker, 255, 200, 30, 90);
        tube(vertices, start, end, 0.2, 12, 8, 4, 235);
        int segments = Math.max(6, (int) (length * 2.5));
        Vec3 previous = start;
        for (int i = 1; i <= segments; i++) {
            double t = i / (double) segments, a = t * length * 3 - age * 1.2;
            Vec3 point = start.add(axis.scale(t)).add(side.scale(Math.cos(a) * 0.12)).add(up.scale(Math.sin(a) * 0.12));
            tube(vertices, previous, point, 0.04, 255, 220, 60, 230);
            previous = point;
        }
    }
    /**
     * Xal'thurion's Telekinesis: translucent black and gold spheres streaming from a horn to the held victim, which
     * floats inside a pulsing shell of the same colours.
     */
    private static void telekinesis(VertexConsumer vertices, Matrix4f pose, Vec3 start, Vec3 end, float age, int anchor) {
        Vec3 axis = end.subtract(start);
        for (int k = 0; k < 6; k++) {
            double t = ((age * 0.06 + k / 6.0 + anchor * 0.13) % 1.0);
            Vec3 center = start.add(axis.scale(t));
            boolean gold = k % 2 == 0;
            sphere(vertices, center, pose, 0.22 + 0.1 * Math.sin(age * 0.5 + k), gold ? 255 : 14, gold ? 200 : 10, gold ? 30 : 6, gold ? 110 : 150);
        }
        double shell = 1.1 + 0.08 * Math.sin(age * 0.7);
        sphere(vertices, end, pose, shell, 255, 205, 40, 45);
        sphere(vertices, end, pose, shell * 0.9, 10, 8, 4, 60);
    }
    /** King Lurker's Gamma Ray: a thick violet beam with a white-hot core, and a spiral of light wound around it. */
    private static void gammaRay(VertexConsumer vertices, Vec3 start, Vec3 end, float age) { mouthRay(vertices, start, end, age, 1, 1.7, GAMMA); }
    /** The colours of a ray out of a mouth: the haze around it, its body, its core and the strands that wind round it. */
    record RayColors(int haze, int body, int core, int... strands) { }
    private static final RayColors GAMMA = new RayColors(0x8C32FF, 0xAF64FF, 0xF5E6FF, 0xD7AAFF);
    /** From deep in a throat to what it strikes; {@code open} is how thick it is, {@code lips} how far from the throat the jaws let it go. */
    static void mouthRay(VertexConsumer vertices, Vec3 start, Vec3 end, float age, double open, double lips, RayColors colors) {
        Vec3 axis = end.subtract(start); double length = axis.length();
        if (length < 0.05 || open <= 0.01) return;
        Vec3 direction = axis.normalize(), side = SolarBeamGeometry.widthAxis(direction), up = direction.cross(side).normalize();
        double flicker = (0.85 + 0.15 * Math.sin(age * 3.7)) * open;
        lips = Math.min(lips, length * 0.4);   // it widens on its way out between the jaws, so it never cuts through them
        for (int i = 0; i < 6; i++) {
            Vec3 a = start.add(direction.scale(lips * i / 6)), b = start.add(direction.scale(lips * (i + 1) / 6)); double w = (i + 1) / 7.0;
            tube(vertices, a, b, (0.12 + 0.43 * w * w) * flicker, colors.haze, 55); tube(vertices, a, b, (0.12 + 0.16 * w) * open, colors.body, 170);
        }
        Vec3 out = start.add(direction.scale(lips));
        tube(vertices, out, end, 0.55 * flicker, colors.haze, 55);
        tube(vertices, out, end, 0.28 * open, colors.body, 170);
        tube(vertices, start, end, 0.1 * open, colors.core, 255);
        int segments = Math.max(8, (int) (length * 3));
        for (int strand = 0; strand < colors.strands.length; strand++) {
            Vec3 previous = start;
            for (int i = 1; i <= segments; i++) {
                double t = i / (double) segments, a = t * length * 2.2 - age * 0.9 + strand * Math.PI * 2 / colors.strands.length, wind = 0.42 * open * Math.min(1, Math.pow(t * length / lips, 2) * 0.9 + 0.1);
                Vec3 point = start.add(axis.scale(t)).add(side.scale(Math.cos(a) * wind)).add(up.scale(Math.sin(a) * wind));
                tube(vertices, previous, point, 0.05 * open, colors.strands[strand], 200);
                previous = point;
            }
        }
    }
    private static void tube(VertexConsumer vertices, Vec3 start, Vec3 end, double radius, int color, int alpha) { tube(vertices, start, end, radius, color >> 16 & 255, color >> 8 & 255, color & 255, alpha); }

    /** A jagged bolt re-drawn every tick: a coloured glow around a bright core, with a few forks. */
    private static void lightning(VertexConsumer vertices, Vec3 start, Vec3 end, long seed, double glow, int r, int g, int b, int cr, int cg, int cb, float fade, int forks) {
        RandomSource random = RandomSource.create(seed);
        Vec3 axis = end.subtract(start); double length = axis.length();
        Vec3 direction = axis.normalize(), side = SolarBeamGeometry.widthAxis(direction), up = direction.cross(side).normalize();
        int segments = Math.max(4, (int) (length * 1.6));
        Vec3[] points = new Vec3[segments + 1];
        for (int i = 0; i <= segments; i++) {
            double t = i / (double) segments, jitter = (i == 0 || i == segments) ? 0 : Math.min(0.9, length * 0.05);
            points[i] = start.add(axis.scale(t)).add(side.scale(random.nextGaussian() * jitter)).add(up.scale(random.nextGaussian() * jitter));
        }
        for (int i = 0; i < segments; i++) {
            tube(vertices, points[i], points[i + 1], glow, r, g, b, (int) (90 * fade));
            tube(vertices, points[i], points[i + 1], glow * 0.3, cr, cg, cb, (int) (255 * fade));
        }
        for (int f = 0; f < forks; f++) {
            int from = 1 + random.nextInt(Math.max(1, segments - 1));
            Vec3 point = points[from], tip = point.add(direction.scale(length * 0.12)).add(side.scale(random.nextGaussian() * length * 0.1)).add(up.scale(random.nextGaussian() * length * 0.1));
            tube(vertices, point, tip, glow * 0.6, r, g, b, (int) (70 * fade));
            tube(vertices, point, tip, glow * 0.2, cr, cg, cb, (int) (200 * fade));
        }
    }
    /** Scathrax's jet of black blood: a thick, writhing stream with a crimson sheen, swelling toward the victim. */
    private static void bloodJet(VertexConsumer vertices, Vec3 start, Vec3 end, float age) {
        Vec3 axis = end.subtract(start); double length = axis.length();
        Vec3 direction = axis.normalize(), side = SolarBeamGeometry.widthAxis(direction), up = direction.cross(side).normalize();
        int segments = Math.max(6, (int) (length * 2));
        Vec3 previous = start;
        for (int i = 1; i <= segments; i++) {
            double t = i / (double) segments, wave = Math.sin(t * 9 - age * 1.6) * 0.12 * Math.sin(Math.PI * t);
            Vec3 point = start.add(axis.scale(t)).add(side.scale(wave)).add(up.scale(Math.cos(t * 7 - age * 1.3) * 0.08 * Math.sin(Math.PI * t)));
            double width = (0.12 + 0.18 * t) * Math.max(0.12, Math.min(1, (Math.min(point.length(), previous.length()) - 0.3) / 3.5));   // thin beside the eye: whoever is in it must see the way out
            tube(vertices, previous, point, width * 1.8, 150, 10, 24, 90);
            tube(vertices, previous, point, width, 26, 2, 6, 235);
            tube(vertices, previous, point, width * 0.35, 200, 30, 40, 200);
            previous = point;
        }
    }
    /** Dryoskel's venom: a wavering, widening green stream with a bright toxic core and a soft glowing halo. */
    private static void poisonJet(VertexConsumer vertices, Vec3 start, Vec3 end, float age) {
        Vec3 axis = end.subtract(start); double length = axis.length();
        Vec3 direction = axis.normalize(), side = SolarBeamGeometry.widthAxis(direction), up = direction.cross(side).normalize();
        int segments = Math.max(6, (int) (length * 2));
        Vec3 previous = start;
        for (int i = 1; i <= segments; i++) {
            double t = i / (double) segments, wave = Math.sin(t * 8 - age * 1.8) * 0.14 * Math.sin(Math.PI * t);
            Vec3 point = start.add(axis.scale(t)).add(side.scale(wave)).add(up.scale(Math.cos(t * 6 - age * 1.5) * 0.1 * Math.sin(Math.PI * t)));
            double width = 0.1 + 0.2 * t;
            tube(vertices, previous, point, width * 2, 80, 210, 40, 70);
            tube(vertices, previous, point, width, 60, 150, 20, 230);
            tube(vertices, previous, point, width * 0.35, 200, 255, 120, 220);
            previous = point;
        }
    }
    /** The thick vine Dryoskel swings on: a sagging, twisting cord from its claw to the anchor, with knots of leaves. */
    private static void vineRope(VertexConsumer vertices, Vec3 start, Vec3 end, float age) {
        double length = start.distanceTo(end);
        Vec3 previous = start;
        for (int i = 1; i <= 14; i++) {
            double t = i / 14.0;
            Vec3 point = start.lerp(end, t).add(0, -Math.sin(Math.PI * t) * length * 0.05, 0);
            tube(vertices, previous, point, 0.13, 70, 50, 26, 255);
            tube(vertices, previous, point, 0.15, 60, 110, 30, i % 3 == 0 ? 220 : 0);
            previous = point;
        }
    }
    /** A sagging steel cable from the harpoon gun to the victim. */
    private static void rope(VertexConsumer vertices, Vec3 start, Vec3 end) {
        double length = start.distanceTo(end);
        Vec3 previous = start;
        for (int i = 1; i <= 12; i++) {
            double t = i / 12.0;
            Vec3 point = start.lerp(end, t).add(0, -Math.sin(Math.PI * t) * length * 0.04, 0);
            tube(vertices, previous, point, 0.06, 70, 72, 82, 255);
            previous = point;
        }
    }
    static void sphere(VertexConsumer vertices, Vec3 center, Matrix4f pose, double radius, int r, int g, int b, int alpha) {
        if (alpha <= 0 || radius <= 0.05) return;
        // Axes of the world, expressed in vertex space, so the sphere stays round under the camera rotation.
        Vec3 x = transformDirection(pose, new Vec3(1, 0, 0)), y = transformDirection(pose, new Vec3(0, 1, 0)), z = transformDirection(pose, new Vec3(0, 0, 1));
        int stacks = 12, slices = 20;
        for (int i = 0; i < stacks; i++) {
            double a0 = Math.PI * i / stacks - Math.PI / 2, a1 = Math.PI * (i + 1) / stacks - Math.PI / 2;
            for (int j = 0; j < slices; j++) {
                double b0 = 2 * Math.PI * j / slices, b1 = 2 * Math.PI * (j + 1) / slices;
                quad(vertices, point(center, x, y, z, radius, a0, b0), point(center, x, y, z, radius, a1, b0), point(center, x, y, z, radius, a1, b1), point(center, x, y, z, radius, a0, b1), r, g, b, alpha);
            }
        }
    }
    private static Vec3 point(Vec3 center, Vec3 x, Vec3 y, Vec3 z, double radius, double latitude, double longitude) {
        return center.add(x.scale(Math.cos(latitude) * Math.cos(longitude) * radius)).add(y.scale(Math.sin(latitude) * radius)).add(z.scale(Math.cos(latitude) * Math.sin(longitude) * radius));
    }
    static Vec3 transform(Matrix4f pose, Vec3 point) {
        Vector3f value = new Vector3f((float) point.x, (float) point.y, (float) point.z); pose.transformPosition(value); return new Vec3(value.x, value.y, value.z);
    }
    static Vec3 transformDirection(Matrix4f pose, Vec3 direction) {
        Vector3f value = new Vector3f((float) direction.x, (float) direction.y, (float) direction.z); pose.transformDirection(value); return new Vec3(value.x, value.y, value.z);
    }
    static void tube(VertexConsumer vertices, Vec3 start, Vec3 end, double radius, int r, int g, int b, int alpha) {
        if (alpha <= 0) return;
        Vec3 direction = end.subtract(start).normalize();
        Vec3 side = SolarBeamGeometry.widthAxis(direction).scale(radius), up = direction.cross(side).normalize().scale(radius);
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3, next = (i + 1) * Math.PI / 3;
            Vec3 first = side.scale(Math.cos(a)).add(up.scale(Math.sin(a))), second = side.scale(Math.cos(next)).add(up.scale(Math.sin(next)));
            quad(vertices, start.add(first), end.add(first), end.add(second), start.add(second), r, g, b, alpha);
        }
    }
    static void quad(VertexConsumer vertices, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int r, int g, int bColor, int alpha) {
        for (Vec3 point : new Vec3[]{a, b, c, d}) vertices.addVertex((float) point.x, (float) point.y, (float) point.z).setColor(r, g, bColor, alpha);
    }

    private record Arc(ElectroniteArcPayload payload, ClientLevel level, long started, long seed) { }
    private record Pulse(EnergySpherePayload payload, ClientLevel level, long started) { }
    private record Field(ForceFieldPayload payload, ClientLevel level, long started) { }
}
