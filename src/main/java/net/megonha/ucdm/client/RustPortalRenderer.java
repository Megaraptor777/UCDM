package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.RustPortalPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Zasworder's portals: a pit torn in the ground, ringed by a rusted saw blade that spins open and shut. Nothing is dug: the pit is
 * drawn on the ground, each ring of its walls where someone looking down a real well would see it.
 */
public final class RustPortalRenderer {
    private static final int SIDES = 64, RINGS = 22, TEETH = 24, OPEN = 7, SHUT = 8;
    private static final double DEEP = 13, LIFT = 0.06;
    /** From the shine on an edge to its shadow: rust, then the steel under it. */
    private static final int[] RUST = {0xD8823C, 0xB4602A, 0x8C441F, 0x5C2A16}, STEEL = {0xA39C96, 0x7C7673, 0x5A5554, 0x3A3636};
    private static final List<Portal> PORTALS = new ArrayList<>();
    private record Portal(RustPortalPayload payload, ClientLevel level, long started) { }
    private RustPortalRenderer() { }

    public static void receive(RustPortalPayload payload) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (PORTALS.size() >= 32) PORTALS.remove(0);
        PORTALS.add(new Portal(payload, level, level.getGameTime()));
    }
    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        PORTALS.removeIf(portal -> portal.level != level || level.getGameTime() - portal.started >= portal.payload.ticks());
        if (Minecraft.getInstance().isPaused()) return;
        for (Portal portal : PORTALS) {   // sparks off the teeth, embers and flakes of rust out of the pit
            var random = level.random; Vec3 at = portal.payload.center(); double r = portal.payload.radius() * open(portal, 0);
            for (int i = 0; i < 3; i++) {
                double a = random.nextDouble() * Math.PI * 2, x = Math.cos(a), z = Math.sin(a);
                level.addParticle(ParticleTypes.SMALL_FLAME, at.x + x * r * 1.05, at.y + 0.15, at.z + z * r * 1.05, -z * 0.12, 0.05 + random.nextDouble() * 0.08, x * 0.12);
            }
            double a = random.nextDouble() * Math.PI * 2, d = Math.sqrt(random.nextDouble()) * r;
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, UCDM.RUSTED_METAL.get().defaultBlockState()), at.x + Math.cos(a) * d, at.y + 0.1, at.z + Math.sin(a) * d, 0, 0.35, 0);
        }
    }
    /** How open it is, going a little past and back. */
    private static double open(Portal portal, float partial) {
        double age = portal.level.getGameTime() - portal.started + partial, in = Mth.clamp(age / OPEN, 0, 1), out = Mth.clamp((portal.payload.ticks() - age) / SHUT, 0, 1), back = in - 1;
        return (1 + 2.4 * back * back * back + 1.4 * back * back) * out * out * (3 - 2 * out);
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || PORTALS.isEmpty()) return;
        var minecraft = Minecraft.getInstance(); if (minecraft.level == null) return;
        Vec3 camera = event.getCamera().getPosition();
        var buffers = minecraft.renderBuffers().bufferSource(); VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (Portal portal : PORTALS) if (portal.level == minecraft.level) draw(portal, vertices, new Matrix4f(event.getPoseStack().last().pose()), camera, partial);
        buffers.endBatch(SlashRenderType.BLADE);
    }
    private static void draw(Portal portal, VertexConsumer vertices, Matrix4f pose, Vec3 camera, float partial) {
        double open = open(portal, partial), radius = portal.payload.radius() * open, age = portal.level.getGameTime() - portal.started + partial;
        if (radius < 0.05) return;
        Vec3 center = portal.payload.center().add(0, LIFT, 0).subtract(camera);
        pose.translate((float) center.x, (float) center.y, (float) center.z);
        double cx = -center.x, cy = -center.y, cz = -center.z;   // the eye, seen from the middle of the pit
        // warm light on the ground around it
        for (int i = 0; i < SIDES; i++) {
            double a = angle(i), b = angle(i + 1), far = radius * 1.75;
            quad(vertices, pose, 0xFF7A20, 0, 0, 110, 110, Math.cos(a) * far, -LIFT / 2, Math.sin(a) * far, Math.cos(b) * far, -LIFT / 2, Math.sin(b) * far, Math.cos(b) * radius, -LIFT / 2, Math.sin(b) * radius, Math.cos(a) * radius, -LIFT / 2, Math.sin(a) * radius);
        }
        // the dark at the bottom
        for (int i = 0; i < SIDES; i++) quad(vertices, pose, 0x050202, 255, 255, 255, 255, 0, 0, 0, Math.cos(angle(i)) * radius, 0, Math.sin(angle(i)) * radius, Math.cos(angle(i + 1)) * radius, 0, Math.sin(angle(i + 1)) * radius, 0, 0, 0);
        // the walls, from the deepest ring to the mouth: glowing rust winding down into the dark
        if (cy > 0.05) for (int ring = RINGS - 1; ring >= 0; ring--) {
            double top = depth(ring), bottom = depth(ring + 1), fade = Math.exp(-top / 3.6);
            for (int i = 0; i < SIDES; i++) {
                double arm = (i * 7.0 / SIDES + Math.sqrt(top) * 0.75 + age * 0.05) % 1;   // it winds tighter near the mouth and drains downwards
                int color = arm < 0.09 ? 0xF58A2C : arm < 0.22 ? 0xB04A1A : arm < 0.42 ? 0x66290F : 0x32150B;
                double[] a = wall(angle(i), top, radius, cx, cy, cz), b = wall(angle(i + 1), top, radius, cx, cy, cz), c = wall(angle(i + 1), bottom, radius, cx, cy, cz), d = wall(angle(i), bottom, radius, cx, cy, cz);
                quad(vertices, pose, shade(color, fade), 255, 255, 255, 255, a[0], 0, a[1], b[0], 0, b[1], c[0], 0, c[1], d[0], 0, d[1]);
            }
        }
        // the saw blade round its mouth: riveted plates, and teeth that rise from them
        double light = light(portal), spin = age * 0.045 + (1 - Mth.clamp(open, 0, 1)) * 3, band = 0.16 + portal.payload.radius() * 0.05;
        double inner = radius - 0.03, outer = radius + band * open;
        for (int i = 0; i < TEETH; i++) {
            double a = spin + i * Math.PI * 2 / TEETH, step = Math.PI * 2 / TEETH; int[] metal = i % 3 == 1 ? STEEL : RUST;
            for (int half = 0; half < 2; half++) {
                double from = a + step * half / 2, to = a + step * (half + 1) / 2;
                quad(vertices, pose, shade(metal[half == 0 ? 1 : 2], light), 255, 255, 255, 255, Math.cos(from) * inner, 0.02, Math.sin(from) * inner, Math.cos(to) * inner, 0.02, Math.sin(to) * inner, Math.cos(to) * outer, 0.1, Math.sin(to) * outer, Math.cos(from) * outer, 0.1, Math.sin(from) * outer);
            }
            double seam = a + step * 0.07;   // the shadow between one plate and the next
            quad(vertices, pose, shade(RUST[3], light), 255, 255, 255, 255, Math.cos(a) * inner, 0.03, Math.sin(a) * inner, Math.cos(seam) * inner, 0.03, Math.sin(seam) * inner, Math.cos(seam) * outer, 0.11, Math.sin(seam) * outer, Math.cos(a) * outer, 0.11, Math.sin(a) * outer);
            double root = a + step * 0.12, back = a + step * 0.98, tip = a + step * 1.02, reach = outer + (i % 2 == 0 ? 0.62 : 0.46) * open, up = 0.34 * open;
            quad(vertices, pose, shade(metal[2], light), 255, 255, 255, 255, Math.cos(root) * outer, 0.1, Math.sin(root) * outer, Math.cos(back) * outer, 0.1, Math.sin(back) * outer, Math.cos(tip) * reach, up, Math.sin(tip) * reach, Math.cos(tip) * reach, up, Math.sin(tip) * reach);
            quad(vertices, pose, shade(metal[0], light), 255, 255, 255, 255, Math.cos(root) * outer, 0.11, Math.sin(root) * outer, Math.cos(root + step * 0.2) * outer, 0.11, Math.sin(root + step * 0.2) * outer, Math.cos(tip) * reach, up + 0.01, Math.sin(tip) * reach, Math.cos(tip) * reach, up + 0.01, Math.sin(tip) * reach);
            quad(vertices, pose, shade(metal[3], light), 255, 255, 255, 255, Math.cos(root) * outer, 0.1, Math.sin(root) * outer, Math.cos(back) * outer, 0.1, Math.sin(back) * outer, Math.cos(back) * outer, -LIFT, Math.sin(back) * outer, Math.cos(root) * outer, -LIFT, Math.sin(root) * outer);
        }
        // its edge, still red-hot
        for (int i = 0; i < SIDES; i++) {
            double a = angle(i), b = angle(i + 1), in = radius * 0.955, beat = 0.86 + 0.14 * Math.sin(age * 0.5 + i * 0.8);
            quad(vertices, pose, shade(0xFFB858, beat), 40, 40, 255, 255, Math.cos(a) * in, 0.02, Math.sin(a) * in, Math.cos(b) * in, 0.02, Math.sin(b) * in, Math.cos(b) * inner, 0.03, Math.sin(b) * inner, Math.cos(a) * inner, 0.03, Math.sin(a) * inner);
        }
    }
    private static double angle(int i) { return i * Math.PI * 2 / SIDES; }
    private static double depth(int ring) { double u = ring / (double) RINGS; return DEEP * u * u * 0.8 + DEEP * u * 0.2; }
    /** Where the eye sees, on the ground, a point of the wall {@code depth} blocks down; behind the near edge it hides under it. */
    private static double[] wall(double angle, double depth, double radius, double cx, double cy, double cz) {
        double k = cy / (cy + depth), x = cx + (Math.cos(angle) * radius - cx) * k, z = cz + (Math.sin(angle) * radius - cz) * k, far = Math.sqrt(x * x + z * z);
        return far > radius ? new double[]{x * radius / far, z * radius / far} : new double[]{x, z};
    }
    private static double light(Portal portal) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.hasEffect(MobEffects.NIGHT_VISION)) return 1;
        return 0.4 + 0.6 * portal.level.getMaxLocalRawBrightness(BlockPos.containing(portal.payload.center().add(0, 1, 0))) / 15.0;
    }
    private static int shade(int color, double by) { return (int) ((color >> 16 & 255) * by) << 16 | (int) ((color >> 8 & 255) * by) << 8 | (int) ((color & 255) * by); }
    /** Four corners, each with its own alpha. */
    private static void quad(VertexConsumer vertices, Matrix4f pose, int color, int a0, int a1, int a2, int a3, double... p) {
        int[] alpha = {a0, a1, a2, a3};
        for (int i = 0; i < 4; i++) vertices.addVertex(pose, (float) p[i * 3], (float) p[i * 3 + 1], (float) p[i * 3 + 2]).setColor(color >> 16 & 255, color >> 8 & 255, color & 255, alpha[i]);
    }
}
