package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.AnkerEntity;
import net.megonha.ucdm.entity.GrappleHookEntity;
import net.megonha.ucdm.entity.MonsterUpdate6;
import net.megonha.ucdm.entity.StonestakeEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Renderers of Monster Update VI: the Anker at 2.5 times its model (its young at half; its green eyes glow), the
 * Stonestake at 2.2 times (its grown horn glows white), and the grappling hook with its rope.
 */
public final class Monster6Renderers {
    private Monster6Renderers() { }
    private static ResourceLocation texture(String name) { return ResourceLocation.fromNamespaceAndPath("ucdm", "textures/entity/" + name + ".png"); }

    public static class Anker extends MobRenderer<AnkerEntity, BbEntityModel<AnkerEntity>> {
        private static final ResourceLocation TEXTURE = texture("anker");
        private static final RenderType EYES = RenderType.eyes(texture("anker_glow"));
        public Anker(EntityRendererProvider.Context context) {
            super(context, new BbEntityModel<>(ResourceLocation.fromNamespaceAndPath("ucdm", "bbmodel/anker.json"), Anker::animate), 2.4F);
            addLayer(new EyesLayer<>(this) { @Override public RenderType renderType() { return EYES; } });
        }
        private static final float RUN = 0.55F;
        static void animate(AnkerEntity entity, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
            float partial = age - entity.tickCount, jump = (age - entity.jumpStarted) / 20F, graze = entity.grazing(partial);
            int attack = entity.attack();
            String name = switch (attack) {
                case AnkerEntity.HEADBUTT -> "attack_headbutt";
                case AnkerEntity.CLAW -> entity.side() > 0 ? "attack_claw" : "attack_claw_m";
                case AnkerEntity.SWIPE -> entity.side() > 0 ? "attack_tail_swipe" : "attack_tail_swipe_m";
                case AnkerEntity.SMASH -> "attack_tail_smash";
                case AnkerEntity.SPIN -> entity.side() > 0 ? "attack_tail_spin" : "attack_tail_spin_m";
                default -> null;
            };
            float move = Mth.clamp(amount * 2.5F, 0, 1), run = Mth.clamp((amount - RUN + 0.15F) / 0.3F, 0, 1);
            float hit = HurtReaction.blow(entity, partial, 0), late = HurtReaction.blow(entity, partial, 1.5F), twist = HurtReaction.twist(entity);
            if (hit > 0 || late > 0) {   // too heavy to be thrown: the armour takes it, the head and the hammer swing
                pose.rotate(model.bone("carapace"), -0.05F * hit, 0, 0.06F * twist * hit);
                pose.rotate(model.bone("neck"), -0.14F * hit, 0.18F * twist * hit, 0); pose.rotate(model.bone("head"), -0.16F * late, 0.2F * twist * late, 0.14F * twist * late); pose.rotate(model.bone("jaw"), 0.35F * hit, 0, 0);
                for (int i = 1; i <= 3; i++) pose.rotate(model.bone("tail_" + i), 0.05F * late, -0.13F * twist * late, 0);
            }
            if (name != null) {   // the attacks move the whole body
                model.apply(pose, name, (age - entity.attackStarted) / 20F, 1);
                return;
            }
            boolean jumping = jump < model.length("jump");
            if (jumping) { model.apply(pose, "jump", jump, 1); move *= 0.2F; }
            model.apply(pose, "idle", age / 20F, jumping ? 0 : 1 - move * 0.8F);
            model.apply(pose, "walk", swing * 0.275F, move * (1 - run));
            model.apply(pose, "run", swing * 0.075F, move * run);
            if (graze > 0) {   // it lowers its head to the grass and chews
                float chew = Mth.sin(age * 0.9F) * 0.12F + 0.12F;
                pose.rotate(model.bone("neck"), 0.6F * graze, 0, 0);
                pose.rotate(model.bone("head"), 0.3F * graze, 0, 0);
                pose.rotate(model.bone("jaw"), chew * graze, 0, 0);
            }
            float yaw = Mth.clamp(headYaw, -50, 50) * Mth.DEG_TO_RAD * (1 - graze) / 2, pitch = Mth.clamp(headPitch, -25, 25) * Mth.DEG_TO_RAD * (1 - graze) / 2;
            pose.rotate(model.bone("neck"), pitch, yaw, 0);
            pose.rotate(model.bone("head"), pitch, yaw, 0);
        }
        @Override protected void scale(AnkerEntity entity, PoseStack pose, float partialTick) {
            float s = MonsterUpdate6.ANKER_SCALE * (entity.isBaby() ? 0.5F : 1); pose.scale(s, s, s);
        }
        @Override public ResourceLocation getTextureLocation(AnkerEntity entity) { return TEXTURE; }
        /** The tail reaches far past the hitbox. */
        @Override public boolean shouldRender(AnkerEntity entity, Frustum frustum, double x, double y, double z) {
            return frustum.isVisible(entity.getBoundingBox().inflate(7, 1, 7)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }

    public static class Stonestake extends MobRenderer<StonestakeEntity, StonestakeModel> {
        private static final ResourceLocation TEXTURE = texture("stonestake");
        private static final RenderType HORN_GLOW = RenderType.eyes(texture("stonestake_glow"));
        public Stonestake(EntityRendererProvider.Context context) {
            super(context, new StonestakeModel(context.bakeLayer(StonestakeModel.LAYER_LOCATION)), 1.6F);
            // Once grown, the horn is white and glowing.
            addLayer(new RenderLayer<>(this) {
                @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, StonestakeEntity entity, float swing, float amount, float partial, float age, float yaw, float pitch) {
                    float grown = Mth.clamp(entity.hornScale(partial) - 1, 0, 1);
                    if (grown <= 0.02F) return;
                    int alpha = (int) (255 * grown);
                    getParentModel().renderToBuffer(pose, buffers.getBuffer(HORN_GLOW), 15728640, OverlayTexture.NO_OVERLAY, alpha << 24 | 0xFFFFFF);
                }
            });
        }
        @Override protected void scale(StonestakeEntity entity, PoseStack pose, float partialTick) {
            float s = MonsterUpdate6.STONESTAKE_SCALE * (entity.isBaby() ? 0.5F : 1); pose.scale(s, s, s);
        }
        @Override public ResourceLocation getTextureLocation(StonestakeEntity entity) { return TEXTURE; }
        @Override public boolean shouldRender(StonestakeEntity entity, Frustum frustum, double x, double y, double z) {
            return frustum.isVisible(entity.getBoundingBox().inflate(4 + entity.horn() * 2, 3, 4 + entity.horn() * 2)) || super.shouldRender(entity, frustum, x, y, z);
        }
    }

    /** The hook (a shard of Stonestake horn, spinning while it flies) and a rope from it to the launcher of whoever fired it. */
    public static class GrappleHook extends EntityRenderer<GrappleHookEntity> {
        private final ItemRenderer items;
        public GrappleHook(EntityRendererProvider.Context context) { super(context); items = context.getItemRenderer(); }
        @Override public void render(GrappleHookEntity hook, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            if (hook.isReinforced()) pose.scale(1.4F, 1.4F, 1.4F);
            if (!hook.isStuck() && hook.caught() == null) pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees((hook.tickCount + partial) * 40));
            if (hook.tickCount > 1 || entityRenderDispatcher.camera.getPosition().distanceToSqr(hook.position()) > 12)   // not right in the face of whoever throws it
                items.renderStatic(new ItemStack(MonsterUpdate6.HORN_SHARD.get()), ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, pose, buffers, hook.level(), hook.getId());
            pose.popPose();
            if (hook.getOwner() instanceof Player owner) rope(hook, owner, partial, pose, buffers);
            super.render(hook, yaw, partial, pose, buffers, light);
        }
        private void rope(GrappleHookEntity hook, Player owner, float partial, PoseStack pose, MultiBufferSource buffers) {
            Vec3 here = hook.getPosition(partial);
            float bodyYaw = Mth.lerp(partial, owner.yBodyRotO, owner.yBodyRot) * Mth.DEG_TO_RAD;
            int side = owner.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
            Vec3 hand = owner.getPosition(partial).add(-Mth.cos(bodyYaw) * 0.35 * side, owner.getBbHeight() * 0.55, -Mth.sin(bodyYaw) * 0.35 * side);
            if (owner == net.minecraft.client.Minecraft.getInstance().getCameraEntity() && entityRenderDispatcher.options.getCameraType().isFirstPerson()) {   // from the launcher's muzzle, as its owner sees it
                Vec3 look = owner.getViewVector(partial), across = look.cross(new Vec3(0, 1, 0)); across = across.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, owner.getYRot() + 90) : across.normalize();
                if (owner.getOffhandItem().getItem() instanceof net.megonha.ucdm.entity.GrapplingHookItem && !(owner.getMainHandItem().getItem() instanceof net.megonha.ucdm.entity.GrapplingHookItem)) side = -side;
                hand = owner.getEyePosition(partial).add(look.scale(1.1)).add(across.scale(0.42 * side)).add(across.cross(look).scale(-0.3));
            }
            boolean chain = hook.isReinforced();
            Vec3 to = hand.subtract(here), camera = entityRenderDispatcher.camera.getPosition().subtract(here);
            VertexConsumer vertices = buffers.getBuffer(SlashRenderType.BLADE);
            Matrix4f matrix = pose.last().pose();
            int segments = chain ? Mth.clamp((int) (to.length() * 7), 12, 400) : 12;
            for (int i = 0; i < segments; i++) {
                Vec3 a = to.scale((double) i / segments), b = to.scale((double) (i + 1) / segments);
                Vec3 side2 = b.subtract(a).cross(camera.subtract(a)).normalize().scale(chain ? i % 2 == 0 ? 0.034 : 0.014 : 0.035);   // a chain's links are seen flat, then edge on
                int shade = i % 2 == 0 ? 92 : 74;   // a twisted rope: alternating darker and lighter strands
                int green = shade - 18, blue = shade - 40;
                if (chain) { shade = i % 8 == 0 ? 150 : i % 2 == 0 ? 96 : 66; green = i % 8 == 0 ? 60 : shade + 3; blue = i % 8 == 0 ? 62 : shade + 12; }   // steel, bound with red tendon now and then
                vertex(vertices, matrix, a.add(side2), shade, green, blue);
                vertex(vertices, matrix, b.add(side2), shade, green, blue);
                vertex(vertices, matrix, b.subtract(side2), shade, green, blue);
                vertex(vertices, matrix, a.subtract(side2), shade, green, blue);
            }
        }
        private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vec3 p, int r, int g, int b) {
            vertices.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, 255);
        }
        @Override public boolean shouldRender(GrappleHookEntity hook, Frustum frustum, double x, double y, double z) { return true; }
        @SuppressWarnings("deprecation")
        @Override public ResourceLocation getTextureLocation(GrappleHookEntity hook) { return TextureAtlas.LOCATION_BLOCKS; }
    }
}
