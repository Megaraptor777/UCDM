package net.megonha.ucdm.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.megonha.ucdm.entity.BossDeath;
import net.megonha.ucdm.entity.DoppelgangerEntity;
import net.megonha.ucdm.entity.RocketTyrantEntity;
import net.megonha.ucdm.entity.ShadowPortalEntity;
import net.megonha.ucdm.network.ElectroniteArcPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Rocket Tyrant (the player model, his own skin, red eyes glowing in the dark, and an animation for each of his moves:
 * the three blows, the ray, the dead pulled out of the ground, the rest, the portals, the rock and his death), the
 * doppelgangers (the player model with the skin of the player each one copies, slim or wide) and the shadow portals.
 */
public final class RocketTyrantRenderers {
    private RocketTyrantRenderers() { }
    static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/rocket_tyrant.png"),
            EYES = ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/rocket_tyrant_eyes.png");

    /**
     * The player model, posed by hand on top of the usual walk for each of his moves, and blended from one to the next so
     * that no limb ever jumps. Every joint goes back to rest before each frame: the game itself never straightens the
     * sideways tilt of a head, and what is only added to it would pile up for ever.
     */
    public static class Model extends PlayerModel<RocketTyrantEntity> {
        private static final float BLEND = 5;
        private final ModelPart[] joints;
        public Model(ModelPart root) { super(root, false); joints = new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg}; }
        @Override public void setupAnim(RocketTyrantEntity entity, float swing, float amount, float age, float yaw, float pitch) {
            for (ModelPart joint : joints) joint.resetPose();
            super.setupAnim(entity, swing, amount, age, yaw, pitch);
            float partial = Mth.frac(age);
            if (entity.isDeadOrDying()) dying(BossDeath.ticks(entity) + partial, age);
            else {
                float since = entity.sinceChange() + partial;
                if (since < BLEND) {   // from wherever the last move left him
                    float[] walk = read();
                    pose(entity, entity.formerCast(), entity.formerTicks(), age);
                    float[] before = read(); write(walk);
                    pose(entity, entity.cast(), entity.castTicks() + partial, age);
                    float[] now = read(); float k = ease(since / BLEND);
                    for (int i = 0; i < now.length; i++) now[i] = Mth.lerp(k, before[i], now[i]);
                    write(now);
                } else pose(entity, entity.cast(), entity.castTicks() + partial, age);
                float hit = HurtReaction.blow(entity, partial, 0), twist = HurtReaction.twist(entity);   // he barely gives way
                head.xRot -= 0.16F * hit; head.zRot += 0.12F * twist * hit; rightArm.zRot += 0.14F * hit; leftArm.zRot -= 0.14F * hit;
            }
            jacket.copyFrom(body); leftSleeve.copyFrom(leftArm); rightSleeve.copyFrom(rightArm); leftPants.copyFrom(leftLeg); rightPants.copyFrom(rightLeg); hat.copyFrom(head);
        }
        private float[] read() {
            float[] out = new float[joints.length * 6]; int i = 0;
            for (ModelPart p : joints) { out[i++] = p.xRot; out[i++] = p.yRot; out[i++] = p.zRot; out[i++] = p.x; out[i++] = p.y; out[i++] = p.z; }
            return out;
        }
        private void write(float[] in) {
            int i = 0;
            for (ModelPart p : joints) { p.xRot = in[i++]; p.yRot = in[i++]; p.zRot = in[i++]; p.x = in[i++]; p.y = in[i++]; p.z = in[i++]; }
        }
        private static float ease(float k) { k = Mth.clamp(k, 0, 1); return k * k * (3 - 2 * k); }
        /** A value going smoothly through (tick, value) pairs. */
        private static float key(float t, float... keys) {
            if (t <= keys[0]) return keys[1];
            for (int i = 2; i < keys.length; i += 2)
                if (t < keys[i]) return Mth.lerp(ease((t - keys[i - 2]) / (keys[i] - keys[i - 2])), keys[i - 1], keys[i + 1]);
            return keys[keys.length - 1];
        }
        private void arms(float rightX, float rightY, float rightZ, float leftX, float leftY, float leftZ) {
            rightArm.setRotation(rightX, rightY, rightZ); leftArm.setRotation(leftX, leftY, leftZ);
        }
        /** Turns the chest (positive: right shoulder back) and bends the back (0 upright, 1 crouching), shoulders and hips following. */
        private void torso(float twist, float bend) {
            body.yRot = twist; body.xRot = 0.5F * bend; body.y = 3.2F * bend;
            float side = Mth.cos(twist) * 5, depth = Mth.sin(twist) * 5;
            rightArm.x = -side; rightArm.z = depth; leftArm.x = side; leftArm.z = -depth;
            rightArm.y = leftArm.y = 2 + 3.2F * bend; head.y = 4.2F * bend;
            rightLeg.z = leftLeg.z = 4 * bend; rightLeg.y = leftLeg.y = 12 + 0.2F * bend;
        }
        private void legs(float right, float left, float apart) { rightLeg.setRotation(right, 0, apart); leftLeg.setRotation(left, 0, -apart); }

        private void pose(RocketTyrantEntity entity, int cast, float t, float age) {
            switch (cast) {
                case RocketTyrantEntity.BLOWS -> blows(entity, t);
                case RocketTyrantEntity.SNATCH -> blows(entity, entity.blow(2) + t - RocketTyrantEntity.SNATCH_AT);   // the heavy one alone
                case RocketTyrantEntity.RAY -> {   // the right hand drawn back to his hip while it gathers the dark, then thrust at his prey
                    float fire = entity.prep(RocketTyrantEntity.RAY_PREP), end = fire + RocketTyrantEntity.RAY_FIRE, over = end + RocketTyrantEntity.RAY_AFTER;
                    float firing = t > fire && t < end ? 1 : 0, shake = Mth.sin(age * 2.9F) * 0.025F * firing;
                    float aim = -Mth.HALF_PI + head.xRot;
                    torso(key(t, 0, 0, fire - 6, 0.6F, fire - 2, 0.65F, fire + 1, -0.4F, end, -0.3F, over, 0), key(t, 0, 0, fire - 5, 0.3F, fire + 1, 0.12F, end, 0.12F, over, 0));
                    arms(key(t, 0, 0, fire - 6, 0.55F, fire - 2, 0.6F, fire + 1, aim, end, aim, over, 0) + shake, key(t, 0, 0, fire - 2, 0, fire + 1, head.yRot, end, head.yRot, over, 0),
                            key(t, 0, 0, fire - 6, 0.25F, fire + 1, 0, over, 0) + shake,
                            key(t, 0, 0, fire - 6, -1.2F, fire + 1, -0.8F, end, -0.8F, over, 0), key(t, 0, 0, fire - 6, 0.3F, fire + 1, 0.55F, end, 0.55F, over, 0), 0);
                    legs(key(t, 0, 0, fire - 6, 0.35F, fire + 1, 0.3F, end, 0.3F, over, 0), key(t, 0, 0, fire - 6, -0.3F, fire + 1, -0.35F, end, -0.35F, over, 0), 0.04F);
                }
                case RocketTyrantEntity.NECROMANCY -> {   // he digs his hands towards the ground and drags them up, heavier and heavier, until they are over his head
                    float up = entity.prep(RocketTyrantEntity.NECRO_PREP), over = up + RocketTyrantEntity.NECRO_AFTER;
                    float shake = Mth.sin(age * 2.3F) * 0.07F * key(t, 6, 0, up, 1, up + 3, 0);
                    torso(0, key(t, 0, 0, 9, 1.05F, up * 0.55F, 0.6F, up - 4, 0, up, 0, up + 4, 0.35F, over, 0));
                    float x = key(t, 0, 0, 9, -0.75F, up * 0.55F, -1.35F, up - 2, -2.85F, up + 1, -2.9F, up + 5, -2.1F, over, 0), z = key(t, 0, 0, 9, 0.1F, up * 0.55F, 0.45F, up, 0.3F, up + 5, 0.5F, over, 0);
                    arms(x, 0, z + shake, x, 0, -z - shake);
                    head.xRot = key(t, 0, head.xRot, 9, 0.7F, up * 0.55F, 0.35F, up - 2, -0.55F, up + 3, -0.5F, over, 0); head.yRot *= 0.3F;
                    legs(0.12F, -0.12F, 0.1F);
                }
                case RocketTyrantEntity.PORTAL -> {   // arms spread low, palms down over the dark pool; out of the other one with them folded, opening as he rises
                    float rise = RocketTyrantEntity.PORTAL_RISE, over = RocketTyrantEntity.PORTAL_CAST;
                    float z = key(t, 0, 0, 7, 0.95F, 20, 1.35F, rise, 0.1F, rise + 8, 0.8F, over, 0), x = key(t, 0, 0, 7, -0.3F, 20, -0.5F, rise, -1.7F, rise + 8, -0.5F, over, 0);
                    torso(0, key(t, 0, 0, 7, 0.3F, rise, 0.6F, rise + 9, 0.1F, over, 0));
                    arms(x, 0, z, x, 0, -z);
                    head.xRot = key(t, 0, head.xRot, 7, 0.35F, rise, 0.5F, rise + 9, 0, over, head.xRot);
                    legs(0, 0, 0.05F);
                }
                case RocketTyrantEntity.REST -> {   // bent double, hands on his knees, his whole back heaving
                    float over = entity.restTicks(), down = key(t, 0, 0, 7, 1, over - 9, 1, over, 0), breath = Mth.sin(t * 0.42F) * down;
                    torso(0, down * 1.15F + breath * 0.12F);
                    arms(down * -0.62F - breath * 0.05F, 0, down * 0.12F, down * -0.62F - breath * 0.05F, 0, down * -0.12F);
                    head.xRot = Mth.lerp(down, head.xRot, 0.62F) - breath * 0.13F; head.yRot *= 1 - down * 0.8F;
                    legs(-0.12F * down, 0.05F * down, 0.12F * down);
                }
                case RocketTyrantEntity.BROKEN -> {   // the spell bursts in his hands and throws him back
                    float over = RocketTyrantEntity.BROKEN_CAST;
                    torso(key(t, 0, 0, 4, 0.35F, over, 0.1F), key(t, 0, 0, 5, 0, over, 0.8F));
                    arms(key(t, 0, -1.6F, 4, -0.9F, over, -0.3F), 0, key(t, 0, 0.6F, 4, 1.6F, over, 0.2F), key(t, 0, -1.6F, 4, -1.2F, over, -0.3F), 0, key(t, 0, -0.6F, 4, -1.4F, over, -0.2F));
                    head.xRot = key(t, 0, -0.2F, 4, -0.7F, over, 0.4F); head.yRot = 0;
                    legs(key(t, 0, 0, 4, -0.5F, over, 0), key(t, 0, 0, 4, 0.4F, over, 0), 0.06F);
                }
                case RocketTyrantEntity.EMERGE -> {   // he forces the rock open from within, steps down and straightens up
                    float walk = key(t, 12, 0, 16, 1, 26, 1, 30, 0), step = Mth.sin(t * 0.75F) * 0.55F * walk;
                    torso(0, key(t, 0, 0.8F, 12, 0.5F, 24, 0.35F, 34, 0));
                    float x = key(t, 0, -1.35F, 6, -1.6F, 14, -1.45F, 24, -0.6F, 36, 0), y = key(t, 4, 0.1F, 14, 1.05F, 24, 0.3F, 36, 0), z = key(t, 14, 0, 24, 0.35F, 36, 0);
                    arms(x, y, z, x, -y, -z);
                    head.xRot = key(t, 0, 0.6F, 14, 0.35F, 28, 0.1F, 38, 0); head.yRot = 0;
                    legs(step, -step, 0);
                }
                case RocketTyrantEntity.PULSE -> {   // curled up over what burns in his chest, shaking harder and harder, then thrown wide open
                    float go = entity.prep(RocketTyrantEntity.PULSE_PREP), over = go + RocketTyrantEntity.PULSE_AFTER;
                    float shake = Mth.sin(age * 3.1F) * 0.06F * key(t, 3, 0, go, 1, go + 1, 0);
                    torso(shake * 0.5F, key(t, 0, 0, go * 0.45F, 0.95F, go - 1, 1.1F, go + 2, -0.2F, go + 6, -0.12F, over, 0));
                    float x = key(t, 0, 0, go * 0.45F, -1.15F, go - 1, -1.25F, go + 2, -0.35F, go + 6, -0.3F, over, 0), y = key(t, 0, 0, go * 0.45F, -0.75F, go - 1, -0.85F, go + 2, 0, over, 0),
                            z = key(t, go - 1, 0, go + 2, 1.35F, go + 6, 1.2F, over, 0);
                    arms(x + shake, y, z, x - shake, -y, -z);
                    head.xRot = key(t, 0, head.xRot, go * 0.45F, 0.75F, go - 1, 0.85F, go + 2, -0.45F, go + 6, -0.3F, over, 0); head.yRot *= 0.3F;
                    legs(key(t, 0, 0, go + 2, 0.2F, over, 0), key(t, 0, 0, go + 2, -0.2F, over, 0), key(t, 0, 0, go - 1, 0.05F, go + 2, 0.16F, over, 0));
                }
                case RocketTyrantEntity.HANDS -> {   // he drives his right hand down as if into a grave, and wrenches it up closed
                    float go = RocketTyrantEntity.HANDS_PREP, over = go + RocketTyrantEntity.HANDS_AFTER;
                    float shake = Mth.sin(age * 2.7F) * 0.05F * key(t, 7, 0, go - 1, 1, go + 1, 0);
                    torso(key(t, 0, 0, 6, -0.45F, go - 2, -0.5F, go + 2, 0.3F, go + 9, 0.25F, over, 0), key(t, 0, 0, 6, 1.1F, go - 2, 1.15F, go + 2, 0, over, 0));
                    arms(key(t, 0, 0, 3, -1.6F, 6, -0.35F, go - 2, -0.3F, go + 2, -2.35F, go + 9, -2.25F, over, 0) + shake, 0, key(t, 0, 0, 6, -0.08F, go + 2, 0.12F, over, 0) + shake,
                            key(t, 0, 0, 6, 0.55F, go - 2, 0.6F, go + 2, -0.45F, go + 9, -0.4F, over, 0), key(t, 0, 0, go + 2, 0.5F, over, 0), key(t, 0, 0, 6, -0.5F, go - 2, -0.5F, go + 2, -0.1F, over, 0));
                    head.xRot = key(t, 0, head.xRot, 6, 0.45F, go - 2, 0.35F, go + 2, -0.15F, over, head.xRot); head.yRot *= 0.4F;
                    legs(key(t, 0, 0, 6, -0.45F, go - 2, -0.45F, go + 2, -0.1F, over, 0), key(t, 0, 0, 6, 0.4F, go - 2, 0.4F, go + 2, 0.15F, over, 0), 0.05F);
                }
                case RocketTyrantEntity.WALL -> {   // both palms dragged up from his hips, the wall following them
                    float go = RocketTyrantEntity.WALL_PREP, over = go + RocketTyrantEntity.WALL_AFTER;
                    torso(0, key(t, 0, 0, go - 4, 0.7F, go + 1, -0.05F, over, 0));
                    float x = key(t, 0, 0, go - 4, 0.25F, go + 2, -1.75F, go + 5, -1.6F, over, 0), y = key(t, go - 4, 0, go + 2, 0.45F, go + 5, 0.4F, over, 0), z = key(t, 0, 0, go - 4, 0.3F, go + 2, 0.1F, over, 0);
                    arms(x, y, z, x, -y, -z);
                    head.xRot += key(t, 0, 0, go - 4, 0.35F, go + 2, -0.1F, over, 0);
                    legs(key(t, 0, 0, go + 1, -0.35F, over, 0), key(t, 0, 0, go + 1, 0.35F, over, 0), 0.04F);
                }
                case RocketTyrantEntity.OFFERING -> {   // the left hand held out to the one that pays, pulling; the right one taking it in at his chest
                    float draw = RocketTyrantEntity.OFFERING_DRAW, over = draw + RocketTyrantEntity.OFFERING_AFTER, pull = Mth.sin(t * 0.45F) * 0.13F * key(t, 6, 0, 10, 1, draw - 4, 1, draw, 0);
                    torso(key(t, 0, 0, 8, 0.45F, draw - 3, 0.5F, draw + 2, -0.1F, over, 0), key(t, 0, 0, 8, 0.1F, draw - 3, 0.2F, draw + 2, -0.15F, over, 0));
                    arms(key(t, 0, 0, 8, -1.05F, draw - 3, -1.15F, draw + 2, -1.35F, over, 0) - pull * 0.5F, key(t, 0, 0, 8, -0.7F, draw, -0.75F, over, 0), 0,
                            key(t, 0, 0, 8, -1.55F, draw - 3, -1.6F, draw + 2, -1.2F, over, 0) + pull, key(t, 0, 0, 8, 0.15F, draw - 3, 0.1F, draw + 2, 0.85F, over, 0), 0);
                    head.xRot = key(t, 0, head.xRot, 8, 0.05F, draw - 3, 0.1F, draw + 2, -0.5F, over, 0);
                    legs(key(t, 0, 0, 8, 0.3F, draw, 0.3F, over, 0), key(t, 0, 0, 8, -0.3F, draw, -0.3F, over, 0), 0.04F);
                }
                case RocketTyrantEntity.ORB -> {   // both hands round it as it grows, drawn back at last, then pushed out
                    float go = RocketTyrantEntity.ORB_PREP, over = go + RocketTyrantEntity.ORB_AFTER, shake = Mth.sin(age * 2.4F) * 0.04F * key(t, 6, 0, go - 1, 1, go, 0);
                    torso(0, key(t, 0, 0, 7, 0.15F, go - 4, 0.05F, go + 1, 0.4F, go + 5, 0.35F, over, 0));
                    float x = key(t, 0, 0, 7, -1.15F, go - 4, -1.05F, go + 1, -1.65F, go + 5, -1.55F, over, 0), y = key(t, 0, 0, 7, 0.25F, go - 4, 0.32F, go + 1, -0.15F, over, 0);
                    arms(x + shake, y, shake, x - shake, -y, shake);
                    head.xRot += key(t, 0, 0, 7, 0.2F, go - 2, 0.1F, go + 1, -0.1F, over, 0);
                    legs(key(t, 0, 0, go - 4, 0.25F, go + 1, -0.4F, over, 0), key(t, 0, 0, go - 4, -0.25F, go + 1, 0.4F, over, 0), 0.04F);
                }
                default -> { }
            }
        }
        /** Right, left, and both hands from overhead; each one wound up well before it lands. */
        private void blows(RocketTyrantEntity entity, float t) {
            float a = entity.blow(0), b = entity.blow(1), c = entity.blow(2), over = c + RocketTyrantEntity.HEAVY_AFTER, wind = c - entity.windup(RocketTyrantEntity.HEAVY_PREP) * 0.45F;
            torso(key(t, 0, 0, a - 4, 0.6F, a - 3, 0.62F, a, -0.65F, a + 4, -0.55F, b - 4, -0.72F, b - 3, -0.74F, b, 0.65F, b + 4, 0.5F, wind, 0, over, 0),
                    key(t, 0, 0, a - 3, 0.1F, a, 0.35F, b - 3, 0.2F, b, 0.38F, wind, 0, c - 3, 0, c, 1, c + 5, 0.95F, over, 0));
            float right = key(t, 0, 0, a - 4, 0.75F, a - 3, 0.8F, a, -1.6F, a + 4, -1.45F, b - 3, -0.6F, b, 0.45F, b + 5, -0.5F, wind, -2.85F, c - 3, -3, c, -0.85F, c + 5, -0.75F, over, 0);
            float left = key(t, 0, 0, a - 3, -1.05F, a, 0.35F, b - 4, 0.8F, b - 3, 0.85F, b, -1.6F, b + 4, -1.45F, wind, -2.85F, c - 3, -3, c, -0.85F, c + 5, -0.75F, over, 0);
            float guard = key(t, 0, 0, a - 3, 0.35F, a, 0, over, 0), in = key(t, wind - 4, 0, wind, 0.18F, c, 0.25F, over, 0);
            arms(right, -in, 0, left, guard + in, 0);
            float step = key(t, 0, 0, a - 3, 0.35F, a, -0.45F, b - 3, -0.4F, b, 0.45F, wind, 0.1F, c - 3, 0.1F, c, -0.35F, over, 0);
            legs(step, -step, 0.03F);
            head.xRot += key(t, b + 4, 0, wind, -0.35F, c - 3, -0.4F, c, 0.25F, over, 0);
        }
        /** He clutches at his chest, falls to his knees, reaches up for someone to pull him out and is dragged down (see the renderer). */
        private void dying(float t, float age) {
            float pull = Mth.sin(age * 1.7F) * 0.12F * key(t, 28, 0, 36, 1);
            torso(key(t, 0, 0, 5, 0.25F, 14, 0), key(t, 0, 0, 5, 0.1F, 14, 0.7F, 24, 0.55F, 36, 0));
            float x = key(t, 0, 0, 5, -1, 24, -0.8F, 36, -2.75F), z = key(t, 24, 0, 36, 0.25F);
            arms(x + pull, key(t, 0, 0, 5, -0.65F, 24, -0.5F, 36, 0), z, x - pull, key(t, 0, 0, 5, 0.65F, 24, 0.5F, 36, 0), -z);
            head.yRot = 0; head.xRot = key(t, 0, 0, 5, -0.55F, 14, 0.6F, 24, 0.5F, 36, -0.75F); head.zRot = pull * 0.6F;
            float knees = key(t, 8, 0, 16, 1.45F); legs(knees, knees, 0.06F);
        }
    }

    public static class Boss extends HumanoidMobRenderer<RocketTyrantEntity, Model> {
        public Boss(EntityRendererProvider.Context context) {
            super(context, new Model(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
            addLayer(new RenderLayer<>(this) {   // his red eyes, glowing in the dark
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, RocketTyrantEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(EYES)), 0xF00000, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
                }
            });
            addLayer(new RenderLayer<>(this) {   // where his right hand is this frame, so the ray leaves exactly from it
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, RocketTyrantEntity entity, float swing, float amount,
                                             float partial, float age, float yaw, float pitch) {
                    pose.pushPose();
                    getParentModel().translateToHand(HumanoidArm.RIGHT, pose);
                    pose.translate(-1 / 16F, 10 / 16F, 0);
                    Vector3f point = new Vector3f(); pose.last().pose().transformPosition(point);
                    ElectroniteEffects.anchor(entity.getId(), ElectroniteArcPayload.ROCKET_HAND, new Vec3(point.x, point.y, point.z));
                    pose.popPose();
                }
            });
        }
        @Override public ResourceLocation getTextureLocation(RocketTyrantEntity entity) { return SKIN; }
        @Override protected float getShadowRadius(RocketTyrantEntity entity) { return entity.untouchable() ? 0 : super.getShadowRadius(entity); }
        @Override public void render(RocketTyrantEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float t = entity.castTicks() + partial;
            boolean portal = entity.cast() == RocketTyrantEntity.PORTAL;
            if (portal && RocketTyrantEntity.sunk(t) >= 1) return;   // under the ground, wherever that ground is
            pose.pushPose();
            if (entity.isDeadOrDying()) {   // down on his knees, then down into the pool
                float d = BossDeath.ticks(entity) + partial;
                pose.translate(0, -0.6F * Model.ease((d - 8) / 8) - 1.5F * Mth.square(Mth.clamp((d - 38) / 20, 0, 1)), 0);
            } else if (portal) pose.translate(0, -Model.ease(RocketTyrantEntity.sunk(t)) * (entity.getBbHeight() + 0.1F), 0);   // down into the pool, then up out of the other one
            else if (entity.cast() == RocketTyrantEntity.EMERGE) {   // out of the rock and down to the ground
                Vector3f rock = entity.rock();
                float out = 1 - Model.ease((t - 12) / 16), up = 1 - Model.ease((t - 16) / 13);
                pose.translate(rock.x * out, rock.y * up, rock.z * out);
            }
            super.render(entity, yaw, partial, pose, buffers, light);
            pose.popPose();
            if (entity.offeredSoul() != null && t < RocketTyrantEntity.OFFERING_DRAW) thread(entity, entity.offeredSoul(), t, partial, pose, buffers);
        }
        /** The soul drawn out of one of his dead: a pale thread between two dark ones, running to his hands. */
        private static void thread(RocketTyrantEntity entity, net.minecraft.world.entity.Entity soul, float t, float partial, PoseStack pose, MultiBufferSource buffers) {
            Matrix4f matrix = pose.last().pose(); VertexConsumer glow = buffers.getBuffer(SlashRenderType.BLADE);
            Vec3 ahead = Vec3.directionFromRotation(0, Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot));
            Vec3 to = new Vec3(0, 1.3, 0).add(ahead.scale(0.75)), from = soul.getPosition(partial).subtract(entity.getPosition(partial)).add(0, soul.getBbHeight() * 0.6, 0);
            Vec3 way = to.subtract(from), side = new Vec3(-way.z, 0, way.x).normalize();
            float show = Model.ease(t / 8);
            int pieces = Math.max(8, (int) (way.length() * 4));
            for (int strand = 0; strand < 3; strand++) {
                Vec3 previous = null;
                for (int i = 0; i <= pieces; i++) {
                    double k = i / (double) pieces, belly = Math.sin(Math.PI * k), wave = k * 9 - t * 0.55 + strand * Math.PI * 2 / 3;
                    Vec3 point = from.add(way.scale(k)).add(side.scale(Math.sin(wave) * 0.16 * belly)).add(0, Math.cos(wave) * 0.16 * belly, 0);
                    point = ElectroniteEffects.transform(matrix, point);
                    int run = (int) (show * (130 + 100 * Math.sin(k * 14 - t * 0.9)));
                    if (previous != null) { if (strand == 0) ElectroniteEffects.tube(glow, previous, point, 0.045, 225, 250, 255, Math.max(30, run)); else ElectroniteEffects.tube(glow, previous, point, 0.035, 96, 30, 170, (int) (200 * show)); }
                    previous = point;
                }
            }
        }
    }

    /** A doppelganger: the player model in the skin of the player it copies (slim or wide, as theirs). */
    public static class Doppelganger extends HumanoidMobRenderer<DoppelgangerEntity, PlayerModel<DoppelgangerEntity>> {
        private final PlayerModel<DoppelgangerEntity> wide, slim;
        public Doppelganger(EntityRendererProvider.Context context) {
            super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
            wide = getModel(); slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
            addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                    new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
        }
        static PlayerSkin skin(DoppelgangerEntity entity) {
            var id = entity.original();
            if (id == null) return DefaultPlayerSkin.get(java.util.UUID.nameUUIDFromBytes(new byte[0]));
            var connection = Minecraft.getInstance().getConnection();
            if (connection != null && connection.getPlayerInfo(id) != null) return connection.getPlayerInfo(id).getSkin();
            String name = entity.originalName().isEmpty() ? "doppelganger" : entity.originalName();
            return Minecraft.getInstance().getSkinManager().getInsecureSkin(new GameProfile(id, name));
        }
        @Override public void render(DoppelgangerEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            model = skin(entity).model() == PlayerSkin.Model.SLIM ? slim : wide;
            super.render(entity, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(DoppelgangerEntity entity) { return skin(entity).texture(); }
    }

    /** A shadow portal: a black pool on the ground with a turning rim of purple and white. */
    public static class Portal extends EntityRenderer<ShadowPortalEntity> {
        public Portal(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(ShadowPortalEntity portal, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            float open = portal.openness(partial), age = portal.tickCount + partial;
            if (open <= 0) return;
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            double radius = 1.25 * open;
            for (double r = 0.12; r < radius * 0.9; r += 0.13) ring(vertices, matrix, r, 0.08, 12, 4, 20, 220, 0);   // the dark pool
            ring(vertices, matrix, radius, 0.07, 150, 60, 230, 200, 0);
            for (int i = 0; i < 6; i++) {   // white dashes wheeling round the rim
                double a = age * 0.12 + i * Math.PI / 3;
                Vec3 from = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(a) * radius * 1.08, 0.04, Math.sin(a) * radius * 1.08));
                Vec3 to = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(a + 0.35) * radius * 1.08, 0.04, Math.sin(a + 0.35) * radius * 1.08));
                ElectroniteEffects.tube(vertices, from, to, 0.045, 240, 230, 255, 220);
            }
            super.render(portal, yaw, partial, pose, buffers, light);
        }
        private static void ring(VertexConsumer vertices, Matrix4f matrix, double radius, double width, int r, int g, int b, int alpha, double y) {
            int segments = Math.max(10, (int) (radius * 24));
            Vec3 previous = null;
            for (int i = 0; i <= segments; i++) {
                double a = i * Math.PI * 2 / segments;
                Vec3 point = ElectroniteEffects.transform(matrix, new Vec3(Math.cos(a) * radius, y + 0.03, Math.sin(a) * radius));
                if (previous != null) ElectroniteEffects.tube(vertices, previous, point, width, r, g, b, alpha);
                previous = point;
            }
        }
        @Override public ResourceLocation getTextureLocation(ShadowPortalEntity entity) { return SKIN; }
    }
}
