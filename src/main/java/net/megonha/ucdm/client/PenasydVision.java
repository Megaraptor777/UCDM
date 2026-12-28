package net.megonha.ucdm.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.entity.Gilding;
import net.megonha.ucdm.entity.PenasydEntity;
import net.megonha.ucdm.entity.StormEyeEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.Input;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;

/**
 * What Penasyd does to those around it: the voice that walks their legs, the gold on their skin, the sand in their eyes outside the
 * eye of the storm; and what hangs in the air around it: its voice, its breath and its burning runes.
 */
public final class PenasydVision {
    private static final double SEEN = 64; private static final float THROUGH_SAND = 7;
    private static float sand, sandO, gold, goldO;
    private PenasydVision() { }

    /** The legs go to it by themselves: walking away with all one's strength only just stands still. */
    public static void input(MovementInputUpdateEvent event) {
        var player = event.getEntity(); if (player.isCreative() || player.isSpectator() || player.isPassenger()) return;
        for (PenasydEntity penasyd : player.level().getEntitiesOfClass(PenasydEntity.class, player.getBoundingBox().inflate(16), penasyd -> penasyd.charms(player))) {
            Vec3 to = penasyd.position().subtract(player.position()).multiply(1, 0, 1); if (to.length() < 2.2) continue;
            to = to.normalize(); Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot()); Input input = event.getInput();
            input.forwardImpulse = Mth.clamp(input.forwardImpulse + (float) to.dot(ahead) * 0.95F, -1, 1);
            input.leftImpulse = Mth.clamp(input.leftImpulse + (float) to.dot(new Vec3(ahead.z, 0, -ahead.x)) * 0.95F, -1, 1);
            input.shiftKeyDown = false; return;
        }
    }
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance(); var player = minecraft.player; sandO = sand; goldO = gold;
        if (minecraft.level == null || player == null) { sand = sandO = gold = goldO = 0; return; }
        if (minecraft.isPaused()) return;
        boolean out = !player.isSpectator() && !minecraft.level.getEntitiesOfClass(StormEyeEntity.class, player.getBoundingBox().inflate(StormEyeEntity.FELT), storm -> storm.tickCount < StormEyeEntity.GATHER + StormEyeEntity.BLOWS && storm.outside(player, 0)).isEmpty();
        sand = Mth.approach(sand, out ? 1 : 0, out ? 0.14F : 0.1F); gold = Mth.approach(gold, Gilding.holds(player) ? 1 : 0, 0.2F);
    }
    private static float sand(float partial) { return Mth.lerp(partial, sandO, sand); }
    public static void fog(ViewportEvent.RenderFog event) {
        float k = sand((float) event.getPartialTick()); if (k <= 0) return;
        event.setNearPlaneDistance(Mth.lerp(k, event.getNearPlaneDistance(), 0.5F));
        event.setFarPlaneDistance((float) Math.exp(Mth.lerp(k, Math.log(Math.max(12, event.getFarPlaneDistance())), Math.log(THROUGH_SAND))));
        event.setFogShape(FogShape.SPHERE); event.setCanceled(true);
    }
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        float k = sand((float) event.getPartialTick()); if (k <= 0) return;
        float day = Mth.clamp((event.getRed() + event.getGreen() + event.getBlue()) / 2.1F, 0.25F, 1);
        event.setRed(Mth.lerp(k, event.getRed(), 0.80F * day)); event.setGreen(Mth.lerp(k, event.getGreen(), 0.67F * day)); event.setBlue(Mth.lerp(k, event.getBlue(), 0.42F * day));
    }
    /** Gold creeping in from the edges of the sight of whoever has been turned to it. */
    public static void overlay(GuiGraphics graphics, DeltaTracker delta) {
        float k = Mth.lerp(delta.getGameTimeDeltaPartialTick(false), goldO, gold); if (k <= 0) return;
        int w = graphics.guiWidth(), h = graphics.guiHeight(), edge = Math.round(h * 0.26F), full = (int) (190 * k) << 24 | 0xF2B21E, none = 0xF2B21E;
        graphics.fill(0, 0, w, h, (int) (38 * k) << 24 | 0xFFC93A);
        graphics.fillGradient(0, 0, w, edge, full, none); graphics.fillGradient(0, h - edge, w, h, none, full);
        for (int i = 0; i < 24; i++) { int x = i * edge / 24, next = (i + 1) * edge / 24, colour = (int) (190 * k * (1 - i / 24F)) << 24 | 0xF2B21E; graphics.fill(x, 0, next, h, colour); graphics.fill(w - next, 0, w - x, h, colour); }
    }
    /** Whoever is a statue is seen as one. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void gild(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity entity = event.getEntity(); if (!Gilding.holds(entity) || !(event.getRenderer() instanceof LivingEntityRenderer renderer)) return;
        EntityModel model = renderer.getModel(); PoseStack pose = event.getPoseStack(); float scale = entity.getScale() * (entity instanceof net.minecraft.world.entity.player.Player ? 0.9375F : 1);
        pose.pushPose(); pose.scale(scale, scale, scale); pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(event.getPartialTick(), entity.yBodyRotO, entity.yBodyRot))); pose.scale(-1, -1, 1); pose.translate(0, -1.501, 0);
        model.renderToBuffer(pose, event.getMultiBufferSource().getBuffer(SlashRenderType.gilded(renderer.getTextureLocation(entity))), event.getPackedLight(), OverlayTexture.NO_OVERLAY, 0xE6FFBE1E);
        pose.popPose();
    }

    public static void render(RenderLevelStageEvent event) {
        var minecraft = Minecraft.getInstance(); if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || minecraft.level == null || minecraft.player == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false); Vec3 camera = event.getCamera().getPosition(); Matrix4f matrix = new Matrix4f(event.getPoseStack().last().pose());
        var source = minecraft.renderBuffers().bufferSource(); VertexConsumer pen = null;
        for (PenasydEntity penasyd : minecraft.level.getEntitiesOfClass(PenasydEntity.class, minecraft.player.getBoundingBox().inflate(SEEN), LivingEntity::isAlive)) {
            int cast = penasyd.cast(); if (cast != PenasydEntity.VOICE && cast != PenasydEntity.BREATH && cast != PenasydEntity.RUNES) continue;
            if (pen == null) pen = source.getBuffer(SlashRenderType.BLADE);
            float age = penasyd.castAge(partial);
            if (cast == PenasydEntity.RUNES) runes(pen, matrix, penasyd.getPosition(partial).subtract(camera), age);
            else {
                Vec3 mouth = penasyd.mouth(partial).subtract(camera), ahead = Vec3.directionFromRotation(cast == PenasydEntity.BREATH ? penasyd.getViewXRot(partial) : 20, Mth.rotLerp(partial, penasyd.yBodyRotO, penasyd.yBodyRot));
                if (cast == PenasydEntity.VOICE) voice(pen, matrix, mouth, ahead, age); else breath(pen, matrix, mouth, ahead, age);
            }
        }
        if (pen != null) source.endBatch(SlashRenderType.BLADE);
    }
    private static void ring(VertexConsumer pen, Matrix4f matrix, Vec3 middle, Vec3 axis, double radius, double thick, double wobble, float time, int g, int b, int alpha) {
        if (alpha <= 0) return;
        Vec3 right = axis.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(axis), previous = null;
        for (int i = 0; i <= 32; i++) {
            double a = i % 32 * Math.PI / 16, r = radius * (1 + wobble * Math.sin(a * 6 + time)); Vec3 at = ElectroniteEffects.transform(matrix, middle.add(right.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r)));
            if (previous != null) ElectroniteEffects.tube(pen, previous, at, thick, 255, g, b, alpha); previous = at;
        }
    }
    /** Rings that run inwards: it does not call, it drags. */
    private static void voice(VertexConsumer pen, Matrix4f matrix, Vec3 mouth, Vec3 ahead, float age) {
        float on = Math.min(PenasydSpellRenderers.ease((age - PenasydEntity.VOICE_START) / 8), 1 - PenasydSpellRenderers.ease((age - PenasydEntity.VOICE_END + 6) / 6)); if (on <= 0) return;
        for (int i = 0; i < 6; i++) { double u = 1 - (age / 30 + i / 6.0) % 1; ring(pen, matrix, mouth.add(ahead.scale(0.4 + u * 9)), ahead, 0.25 + u * 2.1, 0.022 + 0.03 * u, 0.05, age * 0.5F + i, 206, 84, (int) (200 * on * Math.sin(u * Math.PI))); }
    }
    /** A widening gust of golden dust, in streaks that coil around its way. */
    private static void breath(VertexConsumer pen, Matrix4f matrix, Vec3 mouth, Vec3 ahead, float age) {
        Vec3 right = ahead.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(ahead);
        if (age < PenasydEntity.BREATH_START && age > 4) {   // drawn in first
            float in = Mth.clamp((age - 4) / 14, 0, 1); for (int i = 0; i < 10; i++) {
                double u = 1 - (age * 0.09 + i * 0.1) % 1, a = i * 2.4 + age * 0.1; Vec3 way = right.scale(Math.cos(a) * 0.7).add(up.scale(Math.sin(a) * 0.7)).add(ahead).normalize();
                ElectroniteEffects.tube(pen, ElectroniteEffects.transform(matrix, mouth.add(way.scale(u * 2.4))), ElectroniteEffects.transform(matrix, mouth.add(way.scale(u * 2.4 + 0.35))), 0.02, 255, 214, 96, (int) (190 * in * (1 - u)));
            }
            return;
        }
        float t = age - PenasydEntity.BREATH_START, over = t - (PenasydEntity.BREATH_STOP - PenasydEntity.BREATH_START); if (t < 0 || over > 6) return;
        double reach = PenasydEntity.BREATH_REACH * Math.min(1, t / 5), wide = Math.tan(Math.toRadians(PenasydEntity.BREATH_CONE)), fade = over > 0 ? 1 - over / 6 : 1;
        for (int i = 0; i < 26; i++) {
            Vec3 previous = null; double share = Math.sqrt((i + 0.5) / 26), from = over > 0 ? over / 6 * 0.7 : 0;
            for (int k = 0; k <= 9; k++) {
                double u = from + (1 - from) * k / 9, far = u * reach, a = i * 2.4 + age * 0.35 - u * 2.2, r = 0.12 + far * wide * share * 0.8;
                Vec3 at = ElectroniteEffects.transform(matrix, mouth.add(ahead.scale(far)).add(right.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r * 0.75)));
                if (previous != null) ElectroniteEffects.tube(pen, previous, at, 0.03 + 0.075 * u, 255, i % 3 == 0 ? 240 : 196, i % 3 == 0 ? 160 : 46, (int) ((i % 3 == 0 ? 210 : 130) * (1 - u * u) * fade));
                previous = at;
            }
        }
    }
    /** Six signs of its own, as strokes on a field of four by six. */
    private static final int[][][] SIGNS = {{{0, 0, 0, 6}, {0, 6, 4, 4}, {4, 4, 0, 3}, {0, 3, 4, 0}}, {{2, 0, 2, 6}, {0, 4, 2, 6}, {2, 6, 4, 4}, {0, 1, 4, 1}}, {{0, 0, 2, 3}, {2, 3, 0, 6}, {4, 0, 2, 3}, {2, 3, 4, 6}},
            {{0, 6, 4, 6}, {4, 6, 0, 2}, {0, 2, 4, 2}, {2, 2, 2, 0}}, {{0, 0, 0, 5}, {0, 5, 4, 5}, {4, 5, 4, 0}, {0, 2, 4, 3}}, {{2, 0, 0, 3}, {0, 3, 2, 6}, {2, 6, 4, 3}, {4, 3, 2, 0}, {2, 2, 2, 4}}};
    /** Three belts of signs around it: dim while they are being called, and blazing for as long as they give blows back. */
    private static void runes(VertexConsumer pen, Matrix4f matrix, Vec3 feet, float age) {
        float come = PenasydSpellRenderers.ease(age / PenasydEntity.RUNES_START), gone = PenasydSpellRenderers.ease((age - PenasydEntity.RUNES_STOP) / 6), lit = age >= PenasydEntity.RUNES_START && age < PenasydEntity.RUNES_STOP ? 1 : 0.35F; if (gone >= 1) return;
        double beat = 0.85 + 0.15 * Math.sin(age * 0.5);
        for (int belt = 0; belt < 3; belt++) {
            double y = 1.3 + belt * 1.75, radius = (belt == 1 ? 2.5 : 2.15) * (1 + (1 - come) * 0.7), spin = age * (belt == 1 ? -0.05 : 0.04); int count = belt == 1 ? 11 : 9;
            for (int i = 0; i < count; i++) {
                double a = i * Math.PI * 2 / count + spin; Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)), side = new Vec3(-out.z, 0, out.x), corner = feet.add(out.scale(radius)).add(side.scale(-0.2)).add(0, y - 0.3 + 0.07 * Math.sin(age * 0.12 + i), 0);
                for (int[] stroke : SIGNS[(i + belt * 2) % SIGNS.length]) {
                    Vec3 from = ElectroniteEffects.transform(matrix, corner.add(side.scale(stroke[0] * 0.1)).add(0, stroke[1] * 0.1, 0)), to = ElectroniteEffects.transform(matrix, corner.add(side.scale(stroke[2] * 0.1)).add(0, stroke[3] * 0.1, 0));
                    int alpha = (int) (come * (1 - gone) * lit * beat * 255);
                    ElectroniteEffects.tube(pen, from, to, 0.06, 255, 140, 20, alpha / 4); ElectroniteEffects.tube(pen, from, to, 0.024, 255, 224, 110, alpha);
                }
            }
        }
    }
}
