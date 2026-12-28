package net.megonha.ucdm.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.KakarekoEntity;
import net.megonha.ucdm.entity.NightmareFear;
import net.megonha.ucdm.network.FearPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

/**
 * What Kakareko does to the eyes of his prey: the darkness of Lights Out, in which only his eye is seen; the spiral of the
 * Hypnotic Gaze; and Madness, the hooves and the Kakarekos that are only in the head of whoever fears him too much.
 */
public final class NightmareVision {
    private static final ResourceLocation VIGNETTE = ResourceLocation.withDefaultNamespace("textures/misc/vignette.png");
    /** From how far away his darkness reaches, and how far one still sees in it. */
    private static final double DARK_RANGE = 48; private static final float SEEN = 6.5F;
    private static float dark, darkO, gaze, gazeO, held, heldO, dread, dreadO;
    private static int fear, next = 100, steps, ghostId = -2_000_000;
    private static Vec3 stepFrom = Vec3.ZERO;
    private static ClientLevel world;
    private static final List<Ghost> GHOSTS = new ArrayList<>();
    private static final class Ghost { KakarekoEntity body; Vec3 way; int age, seen; }
    private NightmareVision() { }

    public static void receive(FearPayload payload) { fear = payload.fear(); }
    private static float dark(float partial) { return Mth.lerp(partial, darkO, dark); }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance(); LocalPlayer player = minecraft.player; ClientLevel level = minecraft.level;
        if (level != world) { world = level; GHOSTS.clear(); steps = 0; dark = darkO = gaze = gazeO = held = heldO = 0; if (level == null) { fear = 0; dread = dreadO = 0; } }
        if (level == null || player == null || minecraft.isPaused()) return;
        darkO = dark; gazeO = gaze; heldO = held; dreadO = dread;
        boolean out = false, looking = false;
        for (KakarekoEntity kakareko : level.getEntitiesOfClass(KakarekoEntity.class, player.getBoundingBox().inflate(DARK_RANGE), kakareko -> !kakareko.isPhantom() && kakareko.isAlive())) {
            out |= kakareko.cast() == KakarekoEntity.DARK;
            looking |= kakareko.cast() == KakarekoEntity.HYPNOSIS && kakareko.castAge(0) < 31 && facing(player, kakareko.eyeEmitter(1)) > 0.82;
        }
        dark = Mth.approach(dark, out ? 1 : 0, out ? 0.08F : 0.05F);
        gaze = Mth.approach(gaze, looking ? 1 : 0, looking ? 0.05F : 0.12F);
        held = Mth.approach(held, KakarekoEntity.holds(player) ? 1 : 0, 0.15F);
        dread = Mth.approach(dread, Math.max(0, fear - 25) / 75F, 0.02F);
        madness(level, player);
    }
    private static double facing(LocalPlayer player, Vec3 at) { return player.getViewVector(1).dot(at.subtract(player.getEyePosition()).normalize()); }

    // --- Madness: only in their head, and it never hurts ---
    private static void madness(ClientLevel level, LocalPlayer player) {
        var random = level.random;
        GHOSTS.removeIf(ghost -> !haunt(level, player, ghost));
        if (steps > 0 && player.tickCount % 5 == 0) {   // hooves coming up behind them
            steps--; Vec3 at = stepFrom.lerp(player.position(), 0.75 - steps * 0.11);
            level.playLocalSound(at.x, at.y, at.z, SoundEvents.HORSE_STEP, SoundSource.HOSTILE, 1.1F, 0.5F + random.nextFloat() * 0.08F, false);
        }
        if (fear < NightmareFear.MAD || !player.isAlive() || player.isSpectator()) { next = 60; return; }
        if (--next > 0) return;
        next = Math.round(Mth.lerp((fear - NightmareFear.MAD) / 40F, 170, 80)) + random.nextInt(50);
        float roll = random.nextFloat();
        if (roll < 0.5F && GHOSTS.size() < 2 && summon(level, player)) return;
        Vec3 behind = Vec3.directionFromRotation(0, player.getYRot() + 180 + (random.nextFloat() - 0.5F) * 80);
        if (roll < 0.88F) { stepFrom = player.position().add(behind.scale(12)); steps = 7; }
        else { Vec3 at = player.position().add(behind.scale(7)); level.playLocalSound(at.x, at.y + 4, at.z, UCDM.KAKAREKO_LAUGH.get(), SoundSource.HOSTILE, 0.7F, 1.3F, false); }
    }
    /** One of them, at the edge of what they see, standing there or galloping across. */
    private static boolean summon(ClientLevel level, LocalPlayer player) {
        var random = level.random; float side = random.nextBoolean() ? 1 : -1;
        Vec3 at = player.position().add(Vec3.directionFromRotation(0, player.getYRot() + side * (38 + random.nextFloat() * 25)).scale(12 + random.nextFloat() * 6)).add(0, 2, 0);
        var floor = level.clip(new ClipContext(at, at.subtract(0, 8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (floor.getType() == HitResult.Type.MISS || floor.isInside()) return false;
        at = floor.getLocation();
        Ghost ghost = new Ghost(); ghost.body = UCDM.KAKAREKO.get().create(level); if (ghost.body == null) return false;
        ghost.way = random.nextFloat() < 0.6F ? Vec3.directionFromRotation(0, player.getYRot() - side * 90).scale(0.42) : Vec3.ZERO;
        Vec3 to = ghost.way == Vec3.ZERO ? player.position().subtract(at) : ghost.way; float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        ghost.body.makePhantom(ghostId -= 4); ghost.body.moveTo(at.x, at.y, at.z, yaw, 0);
        ghost.body.setYBodyRot(yaw); ghost.body.yBodyRotO = yaw; ghost.body.setYHeadRot(yaw); ghost.body.yHeadRotO = yaw;
        level.addEntity(ghost.body); GHOSTS.add(ghost);
        return true;
    }
    /** Whether that ghost is still there: it is gone as soon as they really look at it, or come near. */
    private static boolean haunt(ClientLevel level, LocalPlayer player, Ghost ghost) {
        KakarekoEntity body = ghost.body; if (body.isRemoved()) return false;
        if (facing(player, body.getBoundingBox().getCenter()) > 0.97) ghost.seen++;
        if (++ghost.age > 70 || ghost.seen > 12 || body.distanceTo(player) < 5 || fear < NightmareFear.MAD - 15) {
            for (int i = 0; i < 40; i++) level.addParticle(i % 3 == 0 ? ParticleTypes.SQUID_INK : ParticleTypes.LARGE_SMOKE, body.getRandomX(0.7), body.getRandomY(), body.getRandomZ(0.7), 0, 0.03, 0);
            level.removeEntity(body.getId(), Entity.RemovalReason.DISCARDED); return false;
        }
        if (ghost.way != Vec3.ZERO) {
            Vec3 to = body.position().add(ghost.way); var ground = level.clip(new ClipContext(to.add(0, 1.6, 0), to.subtract(0, 1.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
            if (ground.getType() == HitResult.Type.MISS || ground.isInside()) ghost.age = 100;
            else body.lerpTo(to.x, ground.getLocation().y, to.z, body.getYRot(), 0, 1);
        }
        return true;
    }

    // --- Lights Out ---
    public static void fog(ViewportEvent.RenderFog event) {
        float k = dark((float) event.getPartialTick()); if (k <= 0) return;
        event.setNearPlaneDistance(Mth.lerp(k, event.getNearPlaneDistance(), 0.2F));
        event.setFarPlaneDistance((float) Math.exp(Mth.lerp(k, Math.log(Math.max(12, event.getFarPlaneDistance())), Math.log(SEEN))));
        event.setFogShape(FogShape.SPHERE); event.setCanceled(true);
    }
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        float k = dark((float) event.getPartialTick()); if (k <= 0) return;
        event.setRed(event.getRed() * (1 - k)); event.setGreen(event.getGreen() * (1 - k)); event.setBlue(event.getBlue() * (1 - k));
    }
    /** The eye draws them in. */
    public static void fov(ViewportEvent.ComputeFov event) {
        float k = Mth.lerp((float) event.getPartialTick(), gazeO, gaze); if (k > 0 && event.usedConfiguredFov()) event.setFOV(event.getFOV() * (1 - 0.22F * k * k));
    }

    public static void render(RenderLevelStageEvent event) {
        var minecraft = Minecraft.getInstance(); if (minecraft.level == null || minecraft.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), k = dark(partial);
        var source = minecraft.renderBuffers().bufferSource();
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            if (k <= 0) return;
            ElectroniteEffects.sphere(source.getBuffer(SlashRenderType.BLADE), Vec3.ZERO, new Matrix4f(event.getPoseStack().last().pose()), 30, 0, 0, 0, (int) (255 * k));
            source.endBatch(SlashRenderType.BLADE); return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Vec3 camera = event.getCamera().getPosition(); Matrix4f matrix = new Matrix4f(event.getPoseStack().last().pose()); VertexConsumer pen = null;
        for (KakarekoEntity kakareko : minecraft.level.getEntitiesOfClass(KakarekoEntity.class, minecraft.player.getBoundingBox().inflate(DARK_RANGE), kakareko -> !kakareko.isPhantom() && kakareko.isAlive())) {
            if (pen == null) pen = source.getBuffer(SlashRenderType.BLADE);
            Vec3 eye = kakareko.eyeEmitter(partial).subtract(camera);
            if (kakareko.cast() == KakarekoEntity.DARK && kakareko.phase() > 0 && k > 0.2F) {   // nothing of him but this
                Vec3 at = ElectroniteEffects.transform(matrix, eye.subtract(eye.normalize().scale(0.25))); double beat = 1 + 0.1 * Math.sin((kakareko.tickCount + partial) * 0.5);
                ElectroniteEffects.sphere(pen, at, matrix, 0.8 * beat, 200, 8, 12, (int) (26 * k)); ElectroniteEffects.sphere(pen, at, matrix, 0.52, 220, 14, 16, (int) (70 * k));
                ElectroniteEffects.sphere(pen, at, matrix, 0.33, 255, 46, 38, (int) (255 * k));
            }
            if (kakareko.cast() == KakarekoEntity.HYPNOSIS) spiral(pen, matrix, eye, kakareko.castAge(partial));
        }
        if (pen != null) source.endBatch(SlashRenderType.BLADE);
    }
    /** Rings and arms wheeling around the eye, wider and wider until it blinks. */
    private static void spiral(VertexConsumer pen, Matrix4f matrix, Vec3 eye, float age) {
        float grow = Mth.clamp((age - 3) / 25, 0, 1), gone = Mth.clamp((age - 30) / 6, 0, 1); double radius = (0.5 + 2.3 * grow) * (1 - gone); if (radius < 0.55 || age < 3) return;
        Vec3 toward = eye.normalize(), right = toward.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(toward), middle = eye.subtract(toward.scale(0.4));
        for (int arm = 0; arm < 4; arm++) {
            Vec3 previous = null; boolean black = arm % 2 == 1;
            for (int i = 0; i <= 44; i++) {
                double u = i / 44.0, r = 0.42 + (radius - 0.42) * u, a = arm * Math.PI / 2 - age * 0.19 + u * 6.4;
                Vec3 at = ElectroniteEffects.transform(matrix, middle.add(right.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r)));
                if (previous != null) ElectroniteEffects.tube(pen, previous, at, (black ? 0.075 : 0.05) * (0.5 + u), black ? 10 : 205, black ? 0 : 18, black ? 4 : 24, (int) ((black ? 210 : 230) * (1 - u * u) * (0.35 + 0.65 * grow)));
                previous = at;
            }
        }
    }

    /** The edges of the screen: they close in while the eye has them, in sleep paralysis, and as they lose their mind. */
    public static void overlay(GuiGraphics graphics, DeltaTracker delta) {
        var minecraft = Minecraft.getInstance(); if (minecraft.player == null) return;
        float partial = delta.getGameTimeDeltaPartialTick(false), stare = Mth.lerp(partial, gazeO, gaze), stuck = Mth.lerp(partial, heldO, held), afraid = Mth.lerp(partial, dreadO, dread);
        if (stare <= 0 && stuck <= 0 && afraid <= 0) return;
        float beat = 0.82F + 0.18F * Mth.sin((minecraft.player.tickCount + partial) * (0.16F + 0.2F * afraid));
        if (afraid > 0) vignette(graphics, 0.35F * afraid * beat, 0.85F * afraid * beat);
        if (stare > 0) vignette(graphics, 0.35F * stare, stare);
        if (stuck > 0) { vignette(graphics, stuck, stuck); vignette(graphics, stuck * 0.8F, stuck * 0.8F); }
    }
    /** How much of the red, and of the rest, the edges lose. */
    private static void vignette(GuiGraphics graphics, float red, float rest) {
        RenderSystem.disableDepthTest(); RenderSystem.depthMask(false); RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        graphics.setColor(Mth.clamp(red, 0, 1), Mth.clamp(rest, 0, 1), Mth.clamp(rest, 0, 1), 1);
        graphics.blit(VIGNETTE, 0, 0, -90, 0, 0, graphics.guiWidth(), graphics.guiHeight(), graphics.guiWidth(), graphics.guiHeight());
        graphics.setColor(1, 1, 1, 1); RenderSystem.depthMask(true); RenderSystem.enableDepthTest(); RenderSystem.defaultBlendFunc();
    }
}
