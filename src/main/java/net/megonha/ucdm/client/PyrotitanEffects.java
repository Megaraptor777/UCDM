package net.megonha.ucdm.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.megonha.ucdm.entity.PyrotitanEntity;
import net.megonha.ucdm.entity.SolarBeamGeometry;
import net.megonha.ucdm.network.PyrotitanEffectPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

/**
 * What Pyrotitan's skills draw on the world, each in the colours of the fire he burns: the jets from his palms, the chains of
 * magma, the volcanic columns and their marks, the mark of the Nuclear Dive, the cloud of the Gale of Ashes (a fog that hides
 * everything but his eyes) and the cracks that open in the lava frozen to call him.
 */
public final class PyrotitanEffects {
    private PyrotitanEffects() { }
    /** ElectroniteEffects anchors of his own, next to ElectroniteArcPayload's. */
    static final int RIGHT_EYE = 40, LEFT_EYE = 41;
    private static final int SIDES = 40, LINGER = 5;

    private static final SauronBreath.Fire[] FIRES = new SauronBreath.Fire[4];
    static {
        for (int i = 0; i < 4; i++) {
            int[] c = ElectroniteEffects.PYRO_FIRES[i];
            FIRES[i] = new SauronBreath.Fire(PyrotitanEntity.FLAME_SPEED, PyrotitanEntity.FLAME_RANGE, 1.25, PyrotitanEntity::flameRadius, c,
                    new int[]{(c[6] + c[9]) / 2, (c[7] + c[10]) / 2, (c[8] + c[11]) / 2}, new int[]{c[6], c[7], c[8], c[0], c[1], c[2]}, new int[]{c[6], c[7], c[8], c[0], c[1], c[2]}, true);
        }
    }

    private static final class Jet {
        final ArrayDeque<Vec3> sent = new ArrayDeque<>(); PyrotitanEffectPayload last; long at; ClientLevel level;
    }
    /** {@code born}: when the first of its kind for that caster and target came (a chain is resent every tick). */
    private record Shown(PyrotitanEffectPayload payload, ClientLevel level, long started, long born, double[] ground, Vec3 before) { }
    private static final Map<Long, Jet> JETS = new HashMap<>();
    private static final List<Shown> SHOWN = new ArrayList<>();

    public static void receive(PyrotitanEffectPayload payload) {
        var level = Minecraft.getInstance().level; if (level == null) return;
        long now = level.getGameTime();
        if (payload.kind() == PyrotitanEffectPayload.JET) {
            Jet jet = JETS.computeIfAbsent((long) payload.caster() << 8 | payload.anchor(), key -> new Jet());
            if (jet.level != level || now - jet.at > 4) jet.sent.clear();
            jet.sent.addFirst(payload.to().subtract(payload.from()));
            while (jet.sent.size() > PyrotitanEntity.FLAME_RANGE / PyrotitanEntity.FLAME_SPEED + 2) jet.sent.removeLast();
            jet.last = payload; jet.at = now; jet.level = level;
            return;
        }
        if (SHOWN.size() > 96) SHOWN.remove(0);
        long born = now; Vec3 before = payload.from();
        if (payload.kind() == PyrotitanEffectPayload.CHAIN || payload.kind() == PyrotitanEffectPayload.DIVE_MARK) for (var it = SHOWN.iterator(); it.hasNext(); ) {
            Shown old = it.next();
            if (old.level != level || old.payload.kind() != payload.kind() || old.payload.caster() != payload.caster() || old.payload.target() != payload.target()) continue;
            born = old.born; before = old.payload.from(); it.remove();
        }
        double[] ground = null;
        if (payload.kind() == PyrotitanEffectPayload.DIVE_MARK || payload.kind() == PyrotitanEffectPayload.GEYSER_MARK) {   // it lies on the terrain, whatever its shape
            ground = new double[SIDES];
            for (int i = 0; i < SIDES; i++) ground[i] = floor(level, payload.from().add(spoke(i).scale(payload.size())), payload.size() > 4 ? 7 : 2);
        }
        SHOWN.add(new Shown(payload, level, now, born, ground, before));
    }
    private static double floor(ClientLevel level, Vec3 at, int reach) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = reach; y >= -reach; y--) {
            pos.set(at.x, at.y + y - 0.01, at.z);
            var shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!shape.isEmpty()) return y == reach ? at.y : pos.getY() + shape.max(Direction.Axis.Y);
        }
        return at.y;
    }

    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance(); var level = minecraft.level;
        JETS.values().removeIf(jet -> jet.level != level || level.getGameTime() - jet.at > PyrotitanEntity.FLAME_RANGE / PyrotitanEntity.FLAME_SPEED);
        SHOWN.removeIf(shown -> shown.level != level || level.getGameTime() - shown.started >= shown.payload.ticks() + LINGER);
        if (level == null || minecraft.isPaused()) return;
        for (Shown shown : SHOWN) if (shown.payload.kind() == PyrotitanEffectPayload.ASH) ash(shown, level, minecraft.gameRenderer.getMainCamera().getPosition());
    }
    /** Ash falling and smoke drifting: around the camera inside the cloud, over its whole face from outside. */
    private static void ash(Shown shown, ClientLevel level, Vec3 camera) {
        RandomSource random = level.random; var payload = shown.payload; Vec3 c = payload.from();
        float thick = thickness(shown, level.getGameTime());
        if (thick <= 0.05F) return;
        boolean inside = camera.distanceTo(c) < payload.size();
        for (int i = 0; i < 26 * thick; i++) {
            Vec3 at = inside ? camera.add(random.nextGaussian() * 6, random.nextGaussian() * 4, random.nextGaussian() * 6)
                    : c.add(new Vec3(random.nextGaussian(), Math.abs(random.nextGaussian()) * 0.6, random.nextGaussian()).normalize().scale(payload.size() * (0.5 + 0.5 * random.nextDouble())));
            level.addParticle(i % 3 == 0 ? ParticleTypes.LARGE_SMOKE : i % 3 == 1 ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH, true, at.x, at.y, at.z, random.nextGaussian() * 0.03, 0.01, random.nextGaussian() * 0.03);
        }
    }
    private static float thickness(Shown shown, float time) {
        float age = time - shown.started;
        return Mth.clamp(age / 8, 0, 1) * Mth.clamp((shown.payload.ticks() - age) / 40, 0, 1);
    }
    /** How deep in ash that point is: 0 (clear) to 1. */
    private static float ashAt(Vec3 at, float time) {
        float deepest = 0;
        for (Shown shown : SHOWN) if (shown.payload.kind() == PyrotitanEffectPayload.ASH)
            deepest = Math.max(deepest, thickness(shown, time) * (float) Mth.clamp((shown.payload.size() - at.distanceTo(shown.payload.from())) / 5, 0, 1));
        return deepest;
    }
    private static float now(double partial) { var level = Minecraft.getInstance().level; return level == null ? 0 : (float) (level.getGameTime() + partial); }

    // --- The fog of the ash ---
    public static void fog(ViewportEvent.RenderFog event) {
        float k = SHOWN.isEmpty() ? 0 : ashAt(event.getCamera().getPosition(), now(event.getPartialTick()));
        if (k <= 0) return;
        event.setNearPlaneDistance(Mth.lerp(k, event.getNearPlaneDistance(), 0.5F));
        event.setFarPlaneDistance((float) Math.exp(Mth.lerp(k, Math.log(Math.max(12, event.getFarPlaneDistance())), Math.log(9))));
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
    }
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        float k = SHOWN.isEmpty() ? 0 : ashAt(event.getCamera().getPosition(), now(event.getPartialTick()));
        if (k <= 0) return;
        event.setRed(Mth.lerp(k, event.getRed(), 0.17F)); event.setGreen(Mth.lerp(k, event.getGreen(), 0.15F)); event.setBlue(Mth.lerp(k, event.getBlue(), 0.15F));
    }

    // --- Drawing ---
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY && !SHOWN.isEmpty()) sky(event);
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || JETS.isEmpty() && SHOWN.isEmpty()) return;
        var minecraft = Minecraft.getInstance(); var level = minecraft.level; if (level == null) return;
        Vec3 camera = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), time = level.getGameTime() % 24000 + partial;
        var pen = new Pen(minecraft.renderBuffers().bufferSource().getBuffer(SlashRenderType.BLADE), new Matrix4f(event.getPoseStack().last().pose()), camera);
        for (Jet jet : JETS.values()) if (jet.level == level) {
            Vec3 palm = ElectroniteEffects.anchorAt(jet.last.caster(), jet.last.anchor());
            SauronBreath.draw(pen.vertices, pen.pose, palm != null ? palm : pen.to(jet.last.from()), new ArrayList<>(jet.sent), level.getGameTime() - jet.at + partial, time, FIRES[jet.last.fire() & 3]);
        }
        for (Shown shown : SHOWN) if (shown.level == level) {
            float age = level.getGameTime() - shown.started + partial, since = level.getGameTime() - shown.born + partial;
            int[] fire = ElectroniteEffects.PYRO_FIRES[shown.payload.fire() & 3];
            switch (shown.payload.kind()) {
                case PyrotitanEffectPayload.CHAIN -> chain(pen, shown.payload, level, partial, age, since, time, fire);
                case PyrotitanEffectPayload.GEYSER_MARK -> mark(pen, shown, shown.payload.from(), age, shown.payload.ticks(), time, fire);
                case PyrotitanEffectPayload.DIVE_MARK -> mark(pen, shown, shown.before.lerp(shown.payload.from(), Mth.clamp(age / 2, 0, 1)), since, shown.payload.ticks() + (int) (shown.started - shown.born), time, fire);
                case PyrotitanEffectPayload.GEYSER -> geyser(pen, shown.payload, age, time, fire);
                case PyrotitanEffectPayload.CRACKS -> cracks(pen, shown.payload, age, time);
                case PyrotitanEffectPayload.ASH -> cloud(pen, shown, level.getGameTime() + partial, camera);
                default -> { }
            }
        }
        float deep = ashAt(camera, level.getGameTime() + partial);
        if (deep > 0.1F) for (PyrotitanEntity titan : level.getEntitiesOfClass(PyrotitanEntity.class, new AABB(camera, camera).inflate(64))) eyes(pen, titan, deep, time);
        minecraft.renderBuffers().bufferSource().endBatch(SlashRenderType.BLADE);
    }
    /** Inside the ash there is no sky either (its sunsets, sun and moon take no fog). */
    private static void sky(RenderLevelStageEvent event) {
        float k = ashAt(event.getCamera().getPosition(), now(event.getPartialTick().getGameTimeDeltaPartialTick(false)));
        if (k <= 0) return;
        var source = Minecraft.getInstance().renderBuffers().bufferSource();
        ElectroniteEffects.sphere(source.getBuffer(SlashRenderType.BLADE), Vec3.ZERO, new Matrix4f(event.getPoseStack().last().pose()), 30, 43, 38, 38, (int) (255 * k));
        source.endBatch(SlashRenderType.BLADE);
    }
    /** Two embers in the ash: his eyes, all there is to see of him. */
    private static void eyes(Pen pen, PyrotitanEntity titan, float deep, float time) {
        int rgb = PyrotitanRenderers.GLOW[titan.flame()], r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        double flicker = 1 + 0.12 * Math.sin(time * 0.7);
        for (int eye : new int[]{RIGHT_EYE, LEFT_EYE}) {
            Vec3 at = ElectroniteEffects.anchorAt(titan.getId(), eye);
            if (at == null) continue;
            ElectroniteEffects.sphere(pen.vertices, at, pen.pose, 0.72 * flicker, r, g, b, (int) (16 * deep));
            ElectroniteEffects.sphere(pen.vertices, at, pen.pose, 0.56 * flicker, r, g, b, (int) (30 * deep));
            ElectroniteEffects.sphere(pen.vertices, at, pen.pose, 0.42 * flicker, r, g, b, (int) (80 * deep));
            ElectroniteEffects.sphere(pen.vertices, at, pen.pose, 0.26, 255, 246, 214, (int) (235 * deep));
        }
    }
    /** From outside, the cloud is a heap of dark billows turning slowly; it opens as one comes into it. */
    private static void cloud(Pen pen, Shown shown, float time, Vec3 camera) {
        double size = shown.payload.size(), out = Mth.clamp((camera.distanceTo(shown.payload.from()) - size + 3) / 8, 0, 1);
        float thick = thickness(shown, time) * (float) out;
        if (thick <= 0.02F) return;
        RandomSource random = RandomSource.create(shown.born);
        for (int i = 0; i < 30; i++) {
            double a = i * 2.39996 + (time % 24000) * 0.004, up = random.nextDouble(), ring = Math.sqrt(1 - up * up) * (0.15 + 0.7 * random.nextDouble()), big = size * (0.26 + 0.14 * random.nextDouble()), shade = 24 + 22 * random.nextDouble();
            Vec3 at = shown.payload.from().add(Math.cos(a) * ring * size, up * size * 0.62, Math.sin(a) * ring * size);
            for (int layer = 0; layer < 5; layer++)   // soft at the edge, dense in the middle
                ElectroniteEffects.sphere(pen.vertices, pen.to(at), pen.pose, big * (1.1 - layer * 0.13), (int) (shade * 1.12), (int) shade, (int) shade, (int) (30 * thick));
        }
    }

    /** The ring where something of his will strike: molten, with a second one closing on the middle, and cracks spreading in it. */
    private static void mark(Pen pen, Shown shown, Vec3 at, float age, int ticks, float time, int[] c) {
        double radius = shown.payload.size(), width = Math.min(0.7, radius * 0.12);
        float near = Mth.clamp(age / ticks, 0, 1), fade = Mth.clamp(age / 4, 0, 1) * Mth.clamp((ticks + LINGER - age) / LINGER, 0, 1);
        double closing = radius * (1 - near);
        for (int i = 0; i < SIDES; i++) {
            Vec3 a = spoke(i), b = spoke(i + 1);
            double ya = shown.ground[i] + 0.06, yb = shown.ground[(i + 1) % SIDES] + 0.06;
            if (Math.abs(ya - yb) > 4) continue;
            pen.quad(lie(at, a, radius - width, ya), lie(at, a, radius, ya), lie(at, b, radius, yb), lie(at, b, radius - width, yb), c[3], c[4], c[5], (int) (230 * fade));
            pen.fade(lie(at, a, radius, ya), lie(at, b, radius, yb), new Vec3(0, (0.8 + 1.4 * near) * Math.min(2.5, radius / 3), 0), c[3], c[4], c[5], (int) (120 * fade));
            pen.quad(lie(at, a, 0, at.y + 0.05), lie(at, a, radius - width, ya), lie(at, b, radius - width, yb), lie(at, b, 0, at.y + 0.05), c[0], c[1], c[2], (int) ((26 + 60 * near) * fade));
            if (near < 1) {
                double in = Math.max(0, closing - width), t = closing / radius;
                pen.quad(lie(at, a, in, Mth.lerp(t, at.y, ya) + 0.06), lie(at, a, closing, Mth.lerp(t, at.y, ya) + 0.06), lie(at, b, closing, Mth.lerp(t, at.y, yb) + 0.06), lie(at, b, in, Mth.lerp(t, at.y, yb) + 0.06), c[9], c[10], c[11], (int) (210 * fade));
            }
            if (i % 5 == 0) {   // a crack from the middle toward the rim
                Vec3 last = at.add(0, 0.09, 0);
                for (int k = 1; k <= 5 * near + 0.5; k++) {
                    double angle = i * Math.PI * 2 / SIDES + ((i / 5 + k) % 2 == 0 ? 0.16 : -0.16), far = radius * k / 5.6;
                    Vec3 next = new Vec3(at.x + Math.cos(angle) * far, Mth.lerp(far / radius, at.y, ya) + 0.09, at.z + Math.sin(angle) * far);
                    pen.strip(last, next, 0.03 + radius * 0.012, c[6], c[7], c[8], (int) (220 * fade)); last = next;
                }
            }
        }
    }
    private static Vec3 spoke(int i) { double a = i * Math.PI * 2 / SIDES; return new Vec3(Math.cos(a), 0, Math.sin(a)); }
    private static Vec3 lie(Vec3 centre, Vec3 spoke, double radius, double y) { return new Vec3(centre.x + spoke.x * radius, y, centre.z + spoke.z * radius); }

    /** A chain of magma: dark links, one flat and one on edge, glowing at the seams, from his fist to the shackle round his prey. */
    private static void chain(Pen pen, PyrotitanEffectPayload payload, ClientLevel level, float partial, float age, float since, float time, int[] c) {
        Vec3 start = ElectroniteEffects.anchorAt(payload.caster(), payload.anchor());
        if (start == null) start = pen.to(payload.from());
        Vec3 end = payload.to(); double girth = 0.6, tall = 1;
        if (level.getEntity(payload.target()) instanceof LivingEntity victim) { end = victim.getPosition(partial).add(0, victim.getBbHeight() * 0.55, 0); girth = victim.getBbWidth() * 0.75 + 0.15; tall = victim.getBbHeight(); }
        Vec3 to = pen.to(end);
        double fade = Mth.clamp((payload.ticks() + 2 - age) / 2, 0, 1), grown = Mth.clamp(since / 3, 0, 1);
        Vec3 tip = start.lerp(to, grown), way = tip.subtract(start);
        double length = way.length(); if (length < 0.2) return;
        way = way.scale(1 / length);
        Vec3 side = SolarBeamGeometry.widthAxis(way), up = way.cross(side).normalize(), down = ElectroniteEffects.transformDirection(pen.pose, new Vec3(0, -1, 0));
        double link = 1.6, sag = payload.size() > 0 ? 0.01 : 0.05;
        int links = Math.max(1, (int) Math.ceil(length / link));
        for (int i = 0; i < links; i++) {
            double t = (i + 0.5) / links, heat = 0.6 + 0.4 * Math.sin(i * 0.9 - time * 0.9);
            Vec3 at = start.lerp(tip, t).add(down.scale(Math.sin(Math.PI * t) * length * sag)), across = (i & 1) == 0 ? side : up, half = way.scale(length / links * 0.64), wide = across.scale(0.42);
            Vec3 a = at.subtract(half).subtract(wide), b = at.add(half).subtract(wide), d = at.add(half).add(wide), e = at.subtract(half).add(wide);
            Vec3[] loop = {a, b, d, e};
            for (int k = 0; k < 4; k++) {
                ElectroniteEffects.tube(pen.vertices, loop[k], loop[(k + 1) % 4], 0.29, c[3], c[4], c[5], (int) (70 * heat * fade));
                ElectroniteEffects.tube(pen.vertices, loop[k], loop[(k + 1) % 4], 0.17, 44, 22, 20, (int) (255 * fade));
                ElectroniteEffects.tube(pen.vertices, loop[k], loop[(k + 1) % 4], 0.08, c[6], c[7], c[8], (int) (235 * heat * fade));
            }
        }
        if (grown < 1) { ElectroniteEffects.sphere(pen.vertices, tip, pen.pose, 0.6, c[6], c[7], c[8], 160); return; }
        for (int hoop = 0; hoop < 2; hoop++) {   // the shackle
            Vec3 last = null; double y = (hoop == 0 ? -0.09 : 0.09) * tall;
            for (int i = 0; i <= 12; i++) {
                double a = i * Math.PI / 6; Vec3 p = pen.to(end.add(Math.cos(a) * girth, y, Math.sin(a) * girth));
                if (last != null) { ElectroniteEffects.tube(pen.vertices, last, p, 0.17, 44, 22, 20, (int) (255 * fade)); ElectroniteEffects.tube(pen.vertices, last, p, 0.23, c[3], c[4], c[5], (int) (110 * fade)); }
                last = p;
            }
        }
    }

    /** A column of magma: it shoots up in four ticks, wide at the mouth, boiling, opens at the top like a fountain, falls back, and sinks again. */
    private static void geyser(Pen pen, PyrotitanEffectPayload payload, float age, float time, int[] c) {
        double full = payload.to().y - payload.from().y, up = 1 - Math.pow(1 - Mth.clamp(age / 4, 0, 1), 2), sink = Mth.clamp((payload.ticks() - age) / 8, 0, 1), height = full * up * (0.35 + 0.65 * sink), radius = payload.size() * (0.45 + 0.55 * sink);
        if (height < 0.3 || sink <= 0) return;
        Vec3 x = ElectroniteEffects.transformDirection(pen.pose, new Vec3(1, 0, 0)), z = ElectroniteEffects.transformDirection(pen.pose, new Vec3(0, 0, 1));
        double[] wide = {1, 0.76, 0.5, 0.24}, crown = {1, 0.72, 0.42, 0};
        int[] alpha = {95, 150, 190, 235};
        for (int layer = 0; layer < 4; layer++) {
            int stem = 14, cap = layer == 3 ? 0 : 8;
            SauronBreath.Slice last = null;
            for (int i = 0; i <= stem + cap; i++) {
                double y, r;
                if (i <= stem) {   // up
                    double t = i / (double) stem;
                    y = height * t; r = radius * (0.6 + 0.8 * Math.pow(1 - t, 4) + 0.12 * Math.pow(t, 3)) * (0.95 + 0.05 * Math.sin(i * 1.3 - time * 1.7)) * wide[layer];
                } else {   // over, and down again all round
                    double t = (i - stem) / (double) cap, bend = t * Math.PI * 0.8, fall = height * 0.16 * crown[layer];
                    y = height + fall * 0.6 * Math.sin(bend) - fall * 1.5 * t * t; r = radius * (0.72 * wide[layer] + 1.55 * t * crown[layer]);
                }
                var slice = new SauronBreath.Slice(pen.to(payload.from().add(0, y, 0)), x, z, r, y * 0.5 + layer);
                double thin = i <= stem ? 1 : 1 - 0.85 * (i - stem) / cap;
                if (last != null) SauronBreath.shell(pen.vertices, last, slice, 1, c[layer * 3], c[layer * 3 + 1], c[layer * 3 + 2], (int) (alpha[layer] * thin * (0.5 + 0.5 * sink)), time);
                last = slice;
            }
        }
        int[] tongue = {c[6], c[7], c[8], c[0], c[1], c[2]};
        for (int j = 0; j < 14; j++) {
            double a = j * Math.PI / 7 + 0.3 * Math.sin(j * 5.0), life = (time * 0.07 + j * 0.37) % 1;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)), across = new Vec3(-out.z, 0, out.x).scale(0.45);
            // Gouts of magma flying off the crown, dark crust round a molten heart.
            Vec3 gout = payload.from().add(out.scale(radius * (0.8 + 2.3 * life))).add(0, height * (1.02 + 0.35 * life - 0.95 * life * life), 0);
            double size = (0.34 + 0.2 * ((j * 7) % 5) / 5) * (1 - 0.5 * life);
            ElectroniteEffects.sphere(pen.vertices, pen.to(gout), pen.pose, size * 1.5, c[3], c[4], c[5], (int) (80 * sink * (1 - life)));
            ElectroniteEffects.sphere(pen.vertices, pen.to(gout), pen.pose, size, c[6], c[7], c[8], (int) (230 * sink * (1 - life * 0.6)));
            Vec3 mouth = payload.from().add(out.scale(radius * 1.25));
            SauronBreath.tongue(pen.vertices, pen.to(mouth.add(across.scale(1.4))), pen.to(mouth.subtract(across.scale(1.4))), pen.to(mouth.add(out.scale(0.9 + life)).add(0, 1.6 + 1.8 * life, 0)), tongue, (int) (220 * (1 - life) * sink));
        }
    }

    /**
     * The frozen lava splitting: jagged cracks run from the middle to the rim, first in common fire; then, beat by beat, the blue, the
     * green and the black fire run out along them, and light pours up through them, higher and higher, until it bursts.
     */
    private static void cracks(Pen pen, PyrotitanEffectPayload payload, float age, float time) {
        float whole = payload.ticks(), beat = whole / 4;
        if (age >= whole) return;
        double radius = payload.size(); RandomSource random = RandomSource.create(BlockPos.containing(payload.from()).asLong());
        for (int i = 0; i < 11; i++) {
            double angle = i * Math.PI * 2 / 11 + random.nextDouble() * 0.3, bend = random.nextDouble() < 0.5 ? 0.3 : -0.3;
            Vec3 last = payload.from(), way = last;
            for (int k = 1; k <= 7; k++) {
                double from = (k - 1) / 7.0, to = k / 7.0, a = angle + (k % 2 == 0 ? bend : -bend) * (0.5 + 0.5 * random.nextDouble()) * (1 - to * 0.5);
                Vec3 next = payload.from().add(Math.cos(a) * radius * to, 0, Math.sin(a) * radius * to);
                crack(pen, last, next, from, radius, age, beat, whole, time, 1);
                if (k % 2 == 1 && k > 1) { double b = a + (k % 4 == 1 ? 0.7 : -0.7); crack(pen, next, next.add(Math.cos(b) * radius * 0.2, 0, Math.sin(b) * radius * 0.2), to, radius, age, beat, whole, time, 0.6); }
                last = next;
            }
        }
        float near = age / whole; int[] c = ElectroniteEffects.PYRO_FIRES[Math.min(3, (int) (age / beat))];
        ElectroniteEffects.sphere(pen.vertices, pen.to(payload.from()), pen.pose, radius * 0.16 * near * (1 + 0.15 * Math.sin(time * 1.3)), c[9], c[10], c[11], (int) (200 * near));
        ElectroniteEffects.sphere(pen.vertices, pen.to(payload.from()), pen.pose, radius * 0.34 * near, c[3], c[4], c[5], (int) (90 * near));
    }
    private static void crack(Pen pen, Vec3 a, Vec3 b, double far, double radius, float age, float beat, float whole, float time, double wide) {
        int fire = -1; double lit = 0;
        for (int i = 0; i < 4; i++) { double t = (age - i * beat) / (beat * 0.6) - far; if (t > 0) { fire = i; lit = Math.min(1, t * 3); } }
        if (fire < 0) return;
        int[] c = ElectroniteEffects.PYRO_FIRES[fire]; double near = age / whole, width = wide * (0.07 + 0.16 * near) * (0.85 + 0.15 * Math.sin(time * 0.8 + far * 9));
        Vec3 lift = new Vec3(0, 0.05, 0), rise = new Vec3(0, wide * (0.5 + 5 * near * near) * (1.1 - 0.6 * far), 0);
        pen.strip(a.add(lift), b.add(lift), width * 2.6, c[3], c[4], c[5], (int) (120 * lit));
        pen.strip(a.add(lift).add(0, 0.01, 0), b.add(lift).add(0, 0.01, 0), width, c[9], c[10], c[11], (int) (250 * lit));
        pen.fade(a.add(lift), b.add(lift), rise, c[6], c[7], c[8], (int) ((60 + 110 * near) * lit));
    }

    /** Draws in world coordinates into the buffer of the frame. */
    private record Pen(VertexConsumer vertices, Matrix4f pose, Vec3 camera) {
        Vec3 to(Vec3 world) { return ElectroniteEffects.transform(pose, world.subtract(camera)); }
        void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int red, int green, int blue, int alpha) { if (alpha > 0) ElectroniteEffects.quad(vertices, to(a), to(b), to(c), to(d), red, green, blue, alpha); }
        /** A strip lying flat on the ground. */
        void strip(Vec3 a, Vec3 b, double half, int red, int green, int blue, int alpha) {
            Vec3 way = b.subtract(a).multiply(1, 0, 1); if (way.lengthSqr() < 1e-6) return;
            Vec3 side = new Vec3(-way.z, 0, way.x).normalize().scale(half);
            quad(a.add(side), b.add(side), b.subtract(side), a.subtract(side), red, green, blue, alpha);
        }
        /** A curtain that vanishes along {@code rise}. */
        void fade(Vec3 a, Vec3 b, Vec3 rise, int red, int green, int blue, int alpha) {
            Vec3[] at = {to(a), to(b), to(b.add(rise)), to(a.add(rise))};
            if (alpha > 0) for (int i = 0; i < 4; i++) vertices.addVertex((float) at[i].x, (float) at[i].y, (float) at[i].z).setColor(red, green, blue, i < 2 ? alpha : 0);
        }
    }
}
