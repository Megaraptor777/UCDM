package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.megonha.ucdm.entity.MonochromaticEntity;
import net.megonha.ucdm.entity.SolarBeamGeometry;
import net.megonha.ucdm.network.LightMarkPayload;
import net.megonha.ucdm.network.PrismBeamPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Monochromatic's light on the world: the marks that show where each blow will fall (meteor, spears, echoes, light-speed
 * charges), the spears themselves, the seven-coloured ray of the Living Prism and the sun on his lit crown.
 */
public final class LightEffects {
    private LightEffects() { }
    /** How long a spear stays in the ground, and a mark fades, after its time. */
    private static final int LINGER = 8, SIDES = 48;
    private record Mark(LightMarkPayload payload, ClientLevel level, long started, double[] ground) { }
    private record Prism(List<Vec3> before, List<Vec3> now, ClientLevel level, long started) { }
    private static final List<Mark> MARKS = new ArrayList<>();
    private static final Map<Integer, Prism> PRISMS = new HashMap<>();

    public static void receive(LightMarkPayload payload) {
        var level = Minecraft.getInstance().level; if (level == null) return;
        if (MARKS.size() > 128) MARKS.remove(0);
        double[] ground = null;
        if (payload.kind() != LightMarkPayload.DASH) {   // the ring lies on the terrain, whatever its shape
            ground = new double[SIDES];
            for (int i = 0; i < SIDES; i++) { double a = i * Math.PI * 2 / SIDES; ground[i] = floor(level, payload.from().add(Math.cos(a) * payload.radius(), 0, Math.sin(a) * payload.radius()), payload.radius() > 4 ? 6 : 2); }
        }
        MARKS.add(new Mark(payload, level, level.getGameTime(), ground));
    }
    public static void receive(PrismBeamPayload payload) {
        var level = Minecraft.getInstance().level; if (level == null || payload.points().size() < 2) return;
        Prism old = PRISMS.get(payload.entityId());
        PRISMS.put(payload.entityId(), new Prism(old != null && old.level == level && old.now.size() == payload.points().size() ? old.now : payload.points(), payload.points(), level, level.getGameTime()));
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
        var level = Minecraft.getInstance().level;
        MARKS.removeIf(mark -> mark.level != level || level.getGameTime() - mark.started >= mark.payload.ticks() + LINGER);
        PRISMS.values().removeIf(prism -> prism.level != level || level.getGameTime() - prism.started >= 4);
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var minecraft = Minecraft.getInstance(); var level = minecraft.level; if (level == null) return;
        List<MonochromaticEntity> suns = new ArrayList<>();
        for (Entity entity : level.entitiesForRendering()) if (entity instanceof MonochromaticEntity mono && mono.crown() == MonochromaticEntity.CROWN_LIT && !mono.isDeadOrDying()) suns.add(mono);
        if (MARKS.isEmpty() && PRISMS.isEmpty() && suns.isEmpty()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), time = level.getGameTime() % 24000 + partial;
        var buffers = minecraft.renderBuffers().bufferSource();
        Brush brush = new Brush(buffers.getBuffer(SlashRenderType.BLADE), new Matrix4f(event.getPoseStack().last().pose()), event.getCamera().getPosition());
        for (Mark mark : MARKS) if (mark.level == level) {
            float age = level.getGameTime() - mark.started + partial;
            switch (mark.payload.kind()) {
                case LightMarkPayload.DASH -> dash(brush, mark.payload, age, time);
                case LightMarkPayload.SPEAR -> spear(brush, mark, age);
                case LightMarkPayload.METEOR -> meteor(brush, mark, age, time);
                case LightMarkPayload.EMBER -> ring(brush, mark, age, 255, 72, 16);
                default -> ring(brush, mark, age, 255, 214, 90);
            }
        }
        for (var entry : PRISMS.entrySet()) if (entry.getValue().level == level) prism(brush, entry.getKey(), entry.getValue(), level, partial, time);
        Vector3f left = event.getCamera().getLeftVector(), up = event.getCamera().getUpVector();
        for (MonochromaticEntity sun : suns) sun(brush, sun.crownPosition(partial), new Vec3(left), new Vec3(up), time);
        buffers.endBatch(SlashRenderType.BLADE);
    }

    /** The rim fills with light and a second ring closes on the middle: when it gets there, the blow lands. */
    private static void ring(Brush brush, Mark mark, float age, int r, int g, int b) {
        var payload = mark.payload; Vec3 at = payload.from(); double radius = payload.radius();
        float left = Mth.clamp(1 - age / payload.ticks(), 0, 1), fade = Mth.clamp(age / 4, 0, 1) * Mth.clamp((payload.ticks() + LINGER - age) / LINGER, 0, 1);
        double width = Math.min(0.5, radius * 0.12), closing = radius * left;
        for (int i = 0; i < SIDES; i++) {
            int next = (i + 1) % SIDES; Vec3 a = spoke(i), c = spoke(i + 1);
            double ya = mark.ground[i] + 0.05, yc = mark.ground[next] + 0.05;
            if (Math.abs(ya - yc) > 3) continue;
            brush.quad(lie(at, a, radius - width, ya), lie(at, a, radius, ya), lie(at, c, radius, yc), lie(at, c, radius - width, yc), r, g, b, (int) (220 * fade));
            brush.fade(lie(at, a, radius, ya), lie(at, c, radius, yc), new Vec3(0, 1 + (1 - left), 0), r, g, b, (int) (110 * fade));
            brush.quad(lie(at, a, 0, at.y + 0.04), lie(at, a, radius - width, ya), lie(at, c, radius - width, yc), lie(at, c, 0, at.y + 0.04), r, g, b, (int) ((30 + 50 * (1 - left)) * fade));
            if (left > 0) {
                double in = Math.max(0, closing - width), t = closing / radius;
                brush.quad(lie(at, a, in, Mth.lerp(t, at.y, ya) + 0.05), lie(at, a, closing, Mth.lerp(t, at.y, ya) + 0.05), lie(at, c, closing, Mth.lerp(t, at.y, yc) + 0.05), lie(at, c, in, Mth.lerp(t, at.y, yc) + 0.05), 255, 250, 220, (int) (200 * fade));
            }
        }
    }
    private static Vec3 spoke(int i) { double a = i * Math.PI * 2 / SIDES; return new Vec3(Math.cos(a), 0, Math.sin(a)); }
    private static Vec3 lie(Vec3 centre, Vec3 spoke, double radius, double y) { return new Vec3(centre.x + spoke.x * radius, y, centre.z + spoke.z * radius); }

    private static void meteor(Brush brush, Mark mark, float age, float time) {
        ring(brush, mark, age, 255, 96, 24);
        float fade = Mth.clamp(age / 10, 0, 1) * Mth.clamp((mark.payload.ticks() - age) / 4, 0, 1);
        Vec3 at = mark.payload.from();   // and a pillar of light from the sky, on the middle, where it hurts the most
        brush.tube(at, at.add(0, 64, 0), 0.5 + 0.1 * Math.sin(time * 0.6), 255, 150, 50, (int) (60 * fade));
        brush.tube(at, at.add(0, 64, 0), 0.14, 255, 235, 190, (int) (200 * fade));
    }

    private static void spear(Brush brush, Mark mark, float age) {
        var payload = mark.payload; Vec3 at = payload.from(); float ticks = payload.ticks(), near = Mth.clamp(age / ticks, 0, 1), fade = Mth.clamp((ticks + LINGER - age) / LINGER, 0, 1);
        for (int i = 0; i < SIDES; i += 2) {   // its shadow darkens as it comes
            int next = (i + 2) % SIDES; Vec3 a = spoke(i), c = spoke(i + 2);
            double radius = payload.radius() * (0.35 + 0.65 * near), ya = mark.ground[i] + 0.05, yc = mark.ground[next] + 0.05;
            if (Math.abs(ya - at.y) > 1.5) ya = at.y + 0.05; if (Math.abs(yc - at.y) > 1.5) yc = at.y + 0.05;
            brush.quad(lie(at, a, 0, at.y + 0.05), lie(at, a, radius, ya), lie(at, c, radius, yc), lie(at, c, 0, at.y + 0.05), 12, 8, 30, (int) ((60 + 110 * near) * fade));
            brush.quad(lie(at, a, payload.radius() - 0.14, ya + 0.01), lie(at, a, payload.radius(), ya + 0.01), lie(at, c, payload.radius(), yc + 0.01), lie(at, c, payload.radius() - 0.14, yc + 0.01), 255, 214, 90, (int) (200 * near * fade));
        }
        if (age < ticks - 9) return;
        Vec3 tip = at.add(0, Math.max(-0.4, (ticks - age) * 4), 0);
        brush.cone(tip, tip.add(0, 1.3, 0), 0.3, 255, 244, 190, (int) (255 * fade));
        brush.tube(tip.add(0, 1.3, 0), tip.add(0, 6, 0), 0.09, 255, 224, 110, (int) (255 * fade));
        brush.tube(tip.add(0, 1.3, 0), tip.add(0, age < ticks ? 14 : 6, 0), 0.24, 255, 200, 70, (int) (80 * fade));
    }

    private static void dash(Brush brush, LightMarkPayload payload, float age, float time) {
        float fade = Mth.clamp((payload.ticks() + 4 - age) / 4, 0, 1); if (fade <= 0) return;
        Vec3 to = payload.from().lerp(payload.to(), Mth.clamp(age / 4, 0, 1));   // it draws itself, ahead of him
        rainbow(brush, payload.from(), to, 0.07, 1, time, (int) (255 * fade)); rainbow(brush, payload.from(), to, 0.28, 1, time, (int) (80 * fade));
        Vec3 way = payload.to().subtract(payload.from()).multiply(1, 0, 1).normalize(), side = new Vec3(-way.z, 0, way.x).scale(payload.radius());
        for (int s = -1; s <= 1; s += 2) brush.tube(payload.from().add(side.scale(s)), to.add(side.scale(s)), 0.04, 255, 250, 225, (int) (150 * fade));   // how wide he is
    }

    private static void prism(Brush brush, int id, Prism prism, ClientLevel level, float partial, float time) {
        float age = level.getGameTime() - prism.started + partial, fade = Mth.clamp((4 - age) / 2, 0, 1);
        Vec3 from = level.getEntity(id) instanceof MonochromaticEntity mono ? mono.armEmitter(false, partial).lerp(mono.armEmitter(true, partial), 0.5) : prism.now.getFirst();
        for (int i = 1; i < prism.now.size(); i++) {
            Vec3 to = prism.before.get(i).lerp(prism.now.get(i), Math.min(1, age));
            rainbow(brush, from, to, 0.16, 3, time * 2 + i * 9, (int) (255 * fade)); rainbow(brush, from, to, 0.5, 3, time * 2 + i * 9, (int) (95 * fade));
            brush.tube(from, to, 0.07, 255, 255, 255, (int) (255 * fade));
            from = to;
        }
    }
    /** A beam whose seven colours run along it. */
    private static void rainbow(Brush brush, Vec3 from, Vec3 to, double radius, double length, float time, int alpha) {
        double whole = from.distanceTo(to); int pieces = Mth.clamp((int) Math.ceil(whole / length), 1, 40);
        for (int i = 0; i < pieces; i++) {
            int a = hue(whole * i / pieces * 0.045F - time * 0.03F), b = hue(whole * (i + 1) / pieces * 0.045F - time * 0.03F);
            brush.tube(from.lerp(to, i / (double) pieces), from.lerp(to, (i + 1) / (double) pieces), radius, a, b, alpha);
        }
    }
    private static int hue(double hue) { return Mth.hsvToRgb((float) (hue - Math.floor(hue)), 0.85F, 1); }

    /** The sun of the Crown of Noon: a white heart, golden haze and two wheels of rays turning against each other. */
    private static void sun(Brush brush, Vec3 at, Vec3 left, Vec3 up, float time) {
        float beat = 1 + 0.06F * Mth.sin(time * 0.35F);
        for (int wheel = 0; wheel < 2; wheel++) for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6 + time * (wheel == 0 ? 0.012 : -0.009), wide = wheel == 0 ? 0.07 : 0.11, far = (i % 2 == 0 ? 6.5 : 4.5) * beat * (wheel == 0 ? 1 : 0.75);
            brush.ray(at, turn(left, up, a - wide).scale(1.2), turn(left, up, a + wide).scale(1.2), turn(left, up, a).scale(far), 255, wheel == 0 ? 226 : 190, wheel == 0 ? 120 : 60, 130);
        }
        brush.sphere(at, 2.4 * beat, 255, 190, 60, 34); brush.sphere(at, 1.9 * beat, 255, 220, 110, 44);
    }
    private static Vec3 turn(Vec3 left, Vec3 up, double angle) { return left.scale(Math.cos(angle)).add(up.scale(Math.sin(angle))); }

    /** Draws in world coordinates into the buffer of the frame. */
    private record Brush(VertexConsumer vertices, Matrix4f pose, Vec3 camera) {
        private void point(Vec3 at, int r, int g, int b, int alpha) { vertices.addVertex(pose, (float) (at.x - camera.x), (float) (at.y - camera.y), (float) (at.z - camera.z)).setColor(r, g, b, alpha); }
        void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int red, int green, int blue, int alpha) { point(a, red, green, blue, alpha); point(b, red, green, blue, alpha); point(c, red, green, blue, alpha); point(d, red, green, blue, alpha); }
        /** A strip that vanishes along {@code rise}. */
        void fade(Vec3 a, Vec3 b, Vec3 rise, int red, int green, int blue, int alpha) { point(a, red, green, blue, alpha); point(b, red, green, blue, alpha); point(b.add(rise), red, green, blue, 0); point(a.add(rise), red, green, blue, 0); }
        void ray(Vec3 at, Vec3 a, Vec3 b, Vec3 tip, int red, int green, int blue, int alpha) { point(at.add(a), red, green, blue, alpha); point(at.add(b), red, green, blue, alpha); point(at.add(tip), red, green, blue, 0); point(at.add(tip), red, green, blue, 0); }
        void tube(Vec3 from, Vec3 to, double radius, int r, int g, int b, int alpha) { int rgb = r << 16 | g << 8 | b; tube(from, to, radius, rgb, rgb, alpha); }
        void tube(Vec3 from, Vec3 to, double radius, int first, int last, int alpha) {
            if (from.distanceToSqr(to) < 1e-6) return;
            Vec3 way = to.subtract(from).normalize(), side = SolarBeamGeometry.widthAxis(way).scale(radius), up = way.cross(side).normalize().scale(radius);
            for (int i = 0; i < 8; i++) {
                Vec3 a = turn(side, up, i * Math.PI / 4), b = turn(side, up, (i + 1) * Math.PI / 4);
                point(from.add(a), first >> 16 & 255, first >> 8 & 255, first & 255, alpha); point(to.add(a), last >> 16 & 255, last >> 8 & 255, last & 255, alpha);
                point(to.add(b), last >> 16 & 255, last >> 8 & 255, last & 255, alpha); point(from.add(b), first >> 16 & 255, first >> 8 & 255, first & 255, alpha);
            }
        }
        void cone(Vec3 tip, Vec3 base, double radius, int r, int g, int b, int alpha) {
            Vec3 way = base.subtract(tip).normalize(), side = SolarBeamGeometry.widthAxis(way).scale(radius), up = way.cross(side).normalize().scale(radius);
            for (int i = 0; i < 4; i++) { Vec3 a = turn(side, up, i * Math.PI / 2), c = turn(side, up, (i + 1) * Math.PI / 2); quad(tip, tip, base.add(a), base.add(c), r, g, b, alpha); quad(base, base, base.add(a), base.add(c), r, g, b, alpha); }
        }
        void sphere(Vec3 at, double radius, int r, int g, int b, int alpha) {
            Vec3 centre = new Vec3(pose.transformPosition(new Vector3f((float) (at.x - camera.x), (float) (at.y - camera.y), (float) (at.z - camera.z))));
            ElectroniteEffects.sphere(vertices, centre, pose, radius, r, g, b, alpha);
        }
    }
}
