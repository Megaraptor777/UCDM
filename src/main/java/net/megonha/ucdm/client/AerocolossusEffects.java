package net.megonha.ucdm.client;

import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.entity.AerocolossusEntity;
import net.megonha.ucdm.entity.SolarBeamGeometry;
import net.megonha.ucdm.network.AerocolossusEffectPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * What Aerocolossus's skills draw on the world, in pearl, violet and gold: the blades of air, the column that crushes and the circle that warns of it, the emptied sphere, the cone of its scream,
 * the cracks it comes out of, and the giant eye that opens in the clouds for whoever flies the Storm Kite.
 */
public final class AerocolossusEffects {
    private AerocolossusEffects() { }
    private static final int SIDES = 48;
    /** {@code ground}: how high the ground is all round a circle, so that it lies on it. */
    private record Shown(AerocolossusEffectPayload payload, ClientLevel level, long started, double[] ground) { }
    private static final List<Shown> SHOWN = new ArrayList<>();

    public static void receive(AerocolossusEffectPayload payload) {
        ClientLevel level = Minecraft.getInstance().level; if (level == null) return;
        double[] ground = null;
        if (payload.kind() == AerocolossusEffectPayload.DOWNBURST_MARK) {
            ground = new double[SIDES];
            for (int i = 0; i < SIDES; i++) { Vec3 way = spoke(i); ground[i] = groundAt(level, payload.from().add(way.scale(payload.size() - 0.3))); }
        }
        SHOWN.add(new Shown(payload, level, level.getGameTime(), ground));
    }
    private static double groundAt(ClientLevel level, Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 3, at.z).mutable();
        for (int i = 0; i < 9; i++, pos.move(0, -1, 0)) {
            var shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!shape.isEmpty()) return pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
        }
        return at.y;
    }
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        SHOWN.removeIf(shown -> shown.level != level || level.getGameTime() - shown.started >= shown.payload.ticks() + 4);
        if (level == null || Minecraft.getInstance().isPaused()) return;
        for (Shown shown : SHOWN) {
            var payload = shown.payload; RandomSource random = level.random; float age = level.getGameTime() - shown.started;
            if (payload.kind() == AerocolossusEffectPayload.VACUUM && age > 8) for (int i = 0; i < 14; i++) {   // everything loose is drawn to it
                Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian()).normalize(), at = centre(shown, 1).add(way.scale(payload.size() * (0.4 + 0.6 * random.nextDouble())));
                level.addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, -way.x * 0.9, -way.y * 0.9, -way.z * 0.9);
            }
            if (payload.kind() == AerocolossusEffectPayload.DOWNBURST_MARK) for (int i = 0; i < 5; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * payload.size();
                level.addParticle(ParticleTypes.CLOUD, payload.from().x + Math.cos(a) * r, payload.from().y + 8 + random.nextDouble() * 10, payload.from().z + Math.sin(a) * r, 0, -0.9, 0);
            }
        }
    }
    /** The sphere of the Vacuum stays round its body. */
    private static Vec3 centre(Shown shown, float partial) {
        Entity caster = shown.level.getEntity(shown.payload.caster());
        return caster instanceof AerocolossusEntity ? caster.getPosition(partial).add(0, AerocolossusEntity.CENTER, 0) : shown.payload.from();
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || SHOWN.isEmpty()) return;
        var minecraft = Minecraft.getInstance(); ClientLevel level = minecraft.level; if (level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), time = level.getGameTime() % 24000 + partial;
        var pen = new PyrotitanEffects.Pen(minecraft.renderBuffers().bufferSource().getBuffer(SlashRenderType.BLADE), new Matrix4f(event.getPoseStack().last().pose()), event.getCamera().getPosition());
        for (Shown shown : SHOWN) if (shown.level == level) {
            float age = level.getGameTime() - shown.started + partial; var payload = shown.payload;
            switch (payload.kind()) {
                case AerocolossusEffectPayload.RING -> ring(pen, payload.from(), payload.to(), payload.size(), age / payload.ticks(), 235, 238, 255, 200);
                case AerocolossusEffectPayload.BLADE_LEVEL, AerocolossusEffectPayload.BLADE_UPRIGHT -> blade(pen, payload, age, time);
                case AerocolossusEffectPayload.DOWNBURST_MARK -> mark(pen, shown, age, time);
                case AerocolossusEffectPayload.DOWNBURST -> column(pen, payload, age, time);
                case AerocolossusEffectPayload.CRACKS -> cracks(pen, payload, age, time);
                case AerocolossusEffectPayload.SCREAM -> scream(pen, payload, age);
                case AerocolossusEffectPayload.VACUUM -> vacuum(pen, payload, centre(shown, partial), age, time);
                case AerocolossusEffectPayload.VACUUM_BOOM -> boom(pen, payload, age);
                case AerocolossusEffectPayload.CLOUD_EYE -> eye(pen, shown, age, partial, time);
                default -> { }
            }
        }
        minecraft.renderBuffers().bufferSource().endBatch(SlashRenderType.BLADE);
    }
    private static float in(float x) { return Mth.clamp(x, 0, 1); }
    private static Vec3 spoke(int i) { double a = i * Math.PI * 2 / SIDES; return new Vec3(Math.cos(a), 0, Math.sin(a)); }
    private static Vec3[] across(Vec3 way) { Vec3 side = SolarBeamGeometry.widthAxis(way); return new Vec3[]{side, way.cross(side).normalize()}; }

    /** A ring of air opening: thick at first, thin as it goes. */
    private static void ring(PyrotitanEffects.Pen pen, Vec3 at, Vec3 facing, double size, float t, int r, int g, int b, int alpha) {
        if (t >= 1) return;
        Vec3[] axes = across(facing.normalize()); double out = size * (1 - Math.pow(1 - t, 2.4)), thick = size * 0.16 * (1 - t) + 0.05; int a = (int) (alpha * (1 - t));
        for (int i = 0; i < SIDES; i++) {
            Vec3 p = turn(axes, i), q = turn(axes, i + 1);
            pen.quad(at.add(p.scale(out - thick)), at.add(p.scale(out)), at.add(q.scale(out)), at.add(q.scale(out - thick)), r, g, b, a);
            pen.fade(at.add(p.scale(out - thick)), at.add(q.scale(out - thick)), p.add(q).scale(-0.5 * thick * 2.2), r, g, b, a / 2);
        }
    }
    private static Vec3 turn(Vec3[] axes, int i) { double a = i * Math.PI * 2 / SIDES; return axes[0].scale(Math.cos(a)).add(axes[1].scale(Math.sin(a))); }

    /** A crescent of air, its edge white and its back fading to violet. */
    private static void blade(PyrotitanEffects.Pen pen, AerocolossusEffectPayload payload, float age, float time) {
        if (age > payload.ticks()) return;
        Vec3 path = payload.to().subtract(payload.from()), way = path.normalize(), at = payload.from().add(path.scale(age / payload.ticks()));
        Vec3 side = new Vec3(-way.z, 0, way.x); side = side.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 edge = payload.kind() == AerocolossusEffectPayload.BLADE_UPRIGHT ? side.cross(way).normalize() : side;
        float grown = in(age / 3), fade = in((payload.ticks() - age) / 5); double half = payload.size() * (0.4 + 0.6 * grown); int parts = 22;
        for (int layer = 0; layer < 3; layer++) {
            double deep = new double[]{1.9, 0.85, 0.3}[layer]; int[] c = {150, 120, 235, 205, 205, 255, 255, 255, 255}; int alpha = (int) (new int[]{90, 170, 250}[layer] * fade);
            for (int i = 0; i < parts; i++) {
                double a = i * 2.0 / parts - 1, b = (i + 1) * 2.0 / parts - 1;
                Vec3 p = at.add(edge.scale(a * half)).subtract(way.scale(a * a * 1.9)), q = at.add(edge.scale(b * half)).subtract(way.scale(b * b * 1.9));
                pen.quad(p, q, q.subtract(way.scale(deep * (1 - b * b))), p.subtract(way.scale(deep * (1 - a * a))), c[layer * 3], c[layer * 3 + 1], c[layer * 3 + 2], alpha);
            }
        }
        for (int i = 0; i < 9; i++) {   // the air it leaves torn behind
            double a = (i - 4) / 4.5, long_ = 3 + 2 * Math.sin(i * 2.1 + time * 0.6);
            Vec3 p = at.add(edge.scale(a * half)).subtract(way.scale(a * a * 1.9 + 0.6)); pen.fade(p.add(edge.scale(0.09)), p.subtract(edge.scale(0.09)), way.scale(-long_), 230, 230, 255, (int) (120 * fade));
        }
    }
    /** The circle the air will come down on: a ring on the ground with another closing on its middle, and streaks falling inside. */
    private static void mark(PyrotitanEffects.Pen pen, Shown shown, float age, float time) {
        var payload = shown.payload; Vec3 at = payload.from(); double radius = payload.size();
        float near = in(age / payload.ticks()), fade = in(age / 4) * in((payload.ticks() + 4 - age) / 4); double closing = radius * (1 - near);
        for (int i = 0; i < SIDES; i++) {
            Vec3 a = spoke(i), b = spoke(i + 1); double ya = shown.ground[i] + 0.07, yb = shown.ground[(i + 1) % SIDES] + 0.07;
            if (Math.abs(ya - yb) > 4) continue;
            pen.quad(lie(at, a, radius - 0.45, ya), lie(at, a, radius, ya), lie(at, b, radius, yb), lie(at, b, radius - 0.45, yb), 245, 240, 255, (int) (235 * fade));
            pen.fade(lie(at, a, radius, ya), lie(at, b, radius, yb), new Vec3(0, 1.2 + 2.4 * near, 0), 178, 140, 255, (int) (140 * fade));
            pen.quad(lie(at, a, 0, at.y + 0.06), lie(at, a, radius - 0.45, ya), lie(at, b, radius - 0.45, yb), lie(at, b, 0, at.y + 0.06), 160, 120, 255, (int) ((24 + 70 * near) * fade));
            double t = closing / radius, in = Math.max(0, closing - 0.35);
            pen.quad(lie(at, a, in, Mth.lerp(t, at.y, ya) + 0.09), lie(at, a, closing, Mth.lerp(t, at.y, ya) + 0.09), lie(at, b, closing, Mth.lerp(t, at.y, yb) + 0.09), lie(at, b, in, Mth.lerp(t, at.y, yb) + 0.09), 255, 214, 120, (int) (230 * fade));
        }
        for (int i = 0; i < 16; i++) {   // the air already falling
            double a = i * 2.39996, r = radius * Math.sqrt((i + 0.5) / 16), fall = 1 - (time * 0.055 + i * 0.37) % 1; Vec3 p = at.add(Math.cos(a) * r, fall * 26, Math.sin(a) * r);
            Vec3 w = new Vec3(-Math.sin(a) * 0.08, 0, Math.cos(a) * 0.08); pen.fade(p.add(w), p.subtract(w), new Vec3(0, 5 + 4 * near, 0), 225, 220, 255, (int) (150 * fade * (0.4 + 0.6 * near)));
        }
    }
    private static Vec3 lie(Vec3 centre, Vec3 spoke, double radius, double y) { return new Vec3(centre.x + spoke.x * radius, y, centre.z + spoke.z * radius); }
    /** All that air at once: a column that slams down in three ticks and spreads over the ground. */
    private static void column(PyrotitanEffects.Pen pen, AerocolossusEffectPayload payload, float age, float time) {
        double full = payload.to().y - payload.from().y, bottom = full * Math.pow(1 - in(age / 3), 2); float fade = in((payload.ticks() - age) / 12);
        for (int layer = 0; layer < 3; layer++) {
            double r = payload.size() * (1 - layer * 0.27) * (0.75 + 0.25 * fade); int alpha = (int) (new int[]{60, 85, 130}[layer] * fade);
            for (int i = 0; i < SIDES; i++) {
                double wave = 1 + 0.05 * Math.sin(i * 1.7 + time * 0.8 + layer); Vec3 a = spoke(i).scale(r * wave), b = spoke(i + 1).scale(r * (1 + 0.05 * Math.sin((i + 1) % SIDES * 1.7 + time * 0.8 + layer)));
                Vec3 low = payload.from().add(0, bottom, 0);
                pen.fade(low.add(a), low.add(b), new Vec3(0, Math.max(4, full * 0.55), 0), 215 + layer * 15, 205 + layer * 20, 255, alpha);
            }
        }
        ring(pen, payload.from().add(0, 0.5, 0), new Vec3(0, 1, 0), payload.size() * 1.9, age / payload.ticks(), 255, 255, 255, 170);
    }
    /** The ground splitting over it: cracks run out from the middle, and violet light rises through them. */
    private static void cracks(PyrotitanEffects.Pen pen, AerocolossusEffectPayload payload, float age, float time) {
        if (age > payload.ticks()) return;
        float near = in(age / payload.ticks()); double radius = payload.size(); RandomSource random = RandomSource.create(BlockPos.containing(payload.from()).asLong());
        for (int i = 0; i < 10; i++) {
            double angle = i * Math.PI / 5 + random.nextDouble() * 0.35, bend = random.nextBoolean() ? 0.3 : -0.3; Vec3 last = payload.from().add(0, 0.06, 0);
            for (int k = 1; k <= 6; k++) {
                double to = k / 6.0, a = angle + (k % 2 == 0 ? bend : -bend) * (0.5 + 0.5 * random.nextDouble()) * (1 - to * 0.5); Vec3 next = payload.from().add(Math.cos(a) * radius * to, 0.06, Math.sin(a) * radius * to);
                float lit = in((near * 1.6F - (k - 1) / 6F) * 3); if (lit > 0) {
                    double width = (0.08 + 0.2 * near) * (1.2 - to);
                    pen.strip(last, next, width * 2.4, 120, 60, 230, (int) (130 * lit)); pen.strip(last.add(0, 0.01, 0), next.add(0, 0.01, 0), width, 240, 220, 255, (int) (245 * lit));
                    pen.fade(last, next, new Vec3(0, 0.4 + 4.5 * near * near * (1.1 - to), 0), 176, 120, 255, (int) ((50 + 110 * near) * lit));
                }
                last = next;
            }
        }
    }
    /** The rings of its scream, one after the other down the cone. */
    private static void scream(PyrotitanEffects.Pen pen, AerocolossusEffectPayload payload, float age) {
        Vec3 path = payload.to().subtract(payload.from()); double length = path.length(); Vec3 way = path.scale(1 / length); Vec3[] axes = across(way);
        for (int k = 0; k < 7; k++) {
            double t = (age - k * 1.8) / 14; if (t <= 0 || t >= 1) continue;
            Vec3 at = payload.from().add(path.scale(t)); double out = 0.6 + payload.size() * t, thick = 0.35 + 1.5 * t; int alpha = (int) (170 * (1 - t));
            for (int i = 0; i < SIDES; i++) {
                double wave = 1 + 0.03 * Math.sin(i * 1.31 + age), next = 1 + 0.03 * Math.sin((i + 1) % SIDES * 1.31 + age); Vec3 p = turn(axes, i).scale(out * wave), q = turn(axes, i + 1).scale(out * next);
                pen.quad(at.add(p), at.add(q), at.add(q).add(way.scale(thick)), at.add(p).add(way.scale(thick)), k % 2 == 0 ? 245 : 190, k % 2 == 0 ? 240 : 150, 255, alpha);
            }
        }
    }
    /** The sphere it empties: its skin trembling, and threads of air running into it, faster and faster. */
    private static void vacuum(PyrotitanEffects.Pen pen, AerocolossusEffectPayload payload, Vec3 at, float age, float time) {
        if (age > payload.ticks()) return;
        float near = in(age / payload.ticks()), show = in(age / 10); double radius = payload.size();
        ElectroniteEffects.sphere(pen.vertices(), pen.to(at), pen.pose(), radius * (1 - 0.01 * Math.sin(time * 1.9)), 150, 130, 230, (int) (26 * show));
        for (int i = 0; i < 46; i++) {
            double up = 1 - (i + 0.5) / 23, a = i * 2.39996 + time * 0.012, flat = Math.sqrt(Math.max(0, 1 - up * up)), run = (time * (0.02 + 0.03 * near) + i * 0.618) % 1, far = radius * (1 - run * 0.86);
            Vec3 way = new Vec3(Math.cos(a) * flat, up * 0.8, Math.sin(a) * flat), side = way.cross(new Vec3(0.3, 1, 0.2)).normalize().scale(0.07);
            Vec3 p = at.add(way.scale(far)); pen.fade(p.add(side), p.subtract(side), way.scale(2.5 + 4 * near), 235, 232, 255, (int) (190 * show * Math.sin(Math.PI * run)));
        }
        ElectroniteEffects.sphere(pen.vertices(), pen.to(at), pen.pose(), 0.6 + 3.2 * near, 120, 60, 220, (int) (70 * near)); ElectroniteEffects.sphere(pen.vertices(), pen.to(at), pen.pose(), 0.3 + 1.6 * near, 245, 235, 255, (int) (150 * near));
    }
    private static void boom(PyrotitanEffects.Pen pen, AerocolossusEffectPayload payload, float age) {
        float t = age / payload.ticks(); if (t >= 1) return;
        double out = payload.size() * (1 - Math.pow(1 - t, 3));
        ElectroniteEffects.sphere(pen.vertices(), pen.to(payload.from()), pen.pose(), out, 225, 220, 255, (int) (120 * (1 - t))); ElectroniteEffects.sphere(pen.vertices(), pen.to(payload.from()), pen.pose(), out * 0.86, 170, 120, 255, (int) (80 * (1 - t)));
        ring(pen, payload.from(), new Vec3(0, 1, 0), payload.size() * 1.1, t, 255, 255, 255, 230);
    }

    /**
     * The giant eye in the clouds: thunderheads gather, part in the shape of an eye, and it opens, violet, with a pupil like a slit,
     * turned to whoever holds the kite. It blinks once. Then it shuts, because its owner is on its way.
     */
    private static void eye(PyrotitanEffects.Pen pen, Shown shown, float age, float partial, float time) {
        var payload = shown.payload; if (age > payload.ticks()) return;
        Entity seen = shown.level.getEntity(payload.caster()); Vec3 at = payload.from(), to = seen != null ? seen.getEyePosition(partial) : payload.to();
        Vec3 way = to.subtract(at).normalize(), side = way.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(way).normalize(); double size = payload.size();
        float gather = in(age / 14) * in((payload.ticks() - age) / 5), open = Mth.sin(in((age - 12) / 16) * Mth.HALF_PI) * in((payload.ticks() - age) / 7);
        float blink = Math.abs(age - payload.ticks() * 0.55F) / 5; open *= blink < 1 ? 0.06F + 0.94F * blink * blink : 1;
        RandomSource random = RandomSource.create(shown.started);
        for (int i = 0; i < 44; i++) {   // the thunderheads round it
            double a = i * 2.39996 + time * 0.0016, r = size * (0.78 + 0.75 * random.nextDouble()), big = size * (0.24 + 0.22 * random.nextDouble()), deep = size * (0.1 + 0.4 * random.nextDouble()); int shade = 34 + random.nextInt(30);
            Vec3 p = at.add(side.scale(Math.cos(a) * r * 1.35)).add(up.scale(Math.sin(a) * r * 0.72)).subtract(way.scale(deep));
            for (int layer = 0; layer < 4; layer++) ElectroniteEffects.sphere(pen.vertices(), pen.to(p), pen.pose(), big * (1.1 - layer * 0.17), shade, (int) (shade * 0.88), (int) (shade * 1.35), (int) (46 * gather));
        }
        ElectroniteEffects.sphere(pen.vertices(), pen.to(at.subtract(way.scale(size * 0.5))), pen.pose(), size * 0.9, 24, 16, 44, (int) (90 * gather));
        if (open <= 0.01F) return;
        int parts = 40; double pulse = 1 + 0.03 * Math.sin(time * 0.35), iris = 0.47 * pulse, slit = 0.085 + 0.035 * Math.sin(time * 0.11);
        for (int i = 0; i < parts; i++) {
            double a = i * 2.0 / parts - 1, b = (i + 1) * 2.0 / parts - 1, ha = lid(a) * open, hb = lid(b) * open;
            slice(pen, at, side, up, size, a, b, ha, hb, 60, 24, 110, 235);
            slice(pen, at.add(way.scale(0.05)), side, up, size, a, b, ha * 0.86, hb * 0.86, 104, 48, 178, 200);
            for (int s = -1; s <= 1; s += 2) {   // the lids, burning gold, and light spilling over them
                Vec3 p = at.add(side.scale(a * size)).add(up.scale(s * ha * size)), q = at.add(side.scale(b * size)).add(up.scale(s * hb * size));
                pen.quad(p, q, q.add(up.scale(s * 0.028 * size)), p.add(up.scale(s * 0.028 * size)), 255, 206, 104, (int) (240 * open));
                pen.fade(p, q, up.scale(s * 0.3 * size), 178, 96, 255, (int) (130 * open));
            }
            circle(pen, at.add(way.scale(0.1)), side, up, size, a, b, ha, hb, iris, 142, 62, 246, 255); circle(pen, at.add(way.scale(0.15)), side, up, size, a, b, ha, hb, iris * 0.8, 178, 104, 255, 255);
            circle(pen, at.add(way.scale(0.2)), side, up, size, a, b, ha, hb, iris * 0.52, 226, 178, 255, 255);
            double pa = Math.abs(a) < slit ? Math.min(ha, iris * 0.94 * Math.sqrt(1 - a * a / (slit * slit))) : 0, pb = Math.abs(b) < slit ? Math.min(hb, iris * 0.94 * Math.sqrt(1 - b * b / (slit * slit))) : 0;
            if (pa > 0 || pb > 0) slice(pen, at.add(way.scale(0.25)), side, up, size, a, b, pa, pb, 14, 4, 30, 255);
        }
        if (open * lid(0.17) > 0.2) ElectroniteEffects.sphere(pen.vertices(), pen.to(at.add(way.scale(0.3)).add(side.scale(-0.17 * size)).add(up.scale(0.17 * size))), pen.pose(), size * 0.035, 255, 250, 255, 200);
        if (((int) time & 7) < 3) {   // lightning in the clouds
            random = RandomSource.create((long) time >> 3); double a = random.nextDouble() * Math.PI * 2; Vec3 last = at.add(side.scale(Math.cos(a) * size * 1.1)).add(up.scale(Math.sin(a) * size * 0.65));
            for (int k = 0; k < 6; k++) { Vec3 next = last.add(side.scale((random.nextDouble() - 0.5 + Math.cos(a) * 0.5) * size * 0.3)).add(up.scale((random.nextDouble() - 0.5 + Math.sin(a) * 0.4) * size * 0.3)); ElectroniteEffects.tube(pen.vertices(), pen.to(last), pen.to(next), 0.2, 238, 226, 255, 235); last = next; }
        }
    }
    /** How far each lid is from the middle, across the eye. */
    private static double lid(double x) { return 0.56 * Math.pow(Math.max(0, 1 - x * x), 0.8); }
    private static void slice(PyrotitanEffects.Pen pen, Vec3 at, Vec3 side, Vec3 up, double size, double a, double b, double ha, double hb, int red, int green, int blue, int alpha) {
        Vec3 p = at.add(side.scale(a * size)), q = at.add(side.scale(b * size)); pen.quad(p.add(up.scale(ha * size)), q.add(up.scale(hb * size)), q.subtract(up.scale(hb * size)), p.subtract(up.scale(ha * size)), red, green, blue, alpha);
    }
    private static void circle(PyrotitanEffects.Pen pen, Vec3 at, Vec3 side, Vec3 up, double size, double a, double b, double ha, double hb, double radius, int red, int green, int blue, int alpha) {
        a = Mth.clamp(a, -radius, radius); b = Mth.clamp(b, -radius, radius); if (b - a < 1.0E-5) return;
        slice(pen, at, side, up, size, a, b, Math.min(ha, Math.sqrt(radius * radius - a * a)), Math.min(hb, Math.sqrt(radius * radius - b * b)), red, green, blue, alpha);
    }
}
