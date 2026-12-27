package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbEntityModel;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.TattletoadEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Tattletoad, with the animations of its own model (Recursos/tattletoad): how it moves and what it does with itself, its
 * legs going on walking under what its arms do. Eyes, eyelids, throat and cape move on their own. It wears the clothes of its
 * trade, carries its weapon in its hand or across its back, holds out its wares, fishes with rod and line and catches fish
 * with its tongue.
 */
public class TattletoadRenderer extends MobRenderer<TattletoadEntity, BbEntityModel<TattletoadEntity>> {
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("ucdm", path); }
    private static final ResourceLocation TEXTURE = id("textures/entity/tattletoad.png");
    private static final RenderType BOBBER = RenderType.entityCutout(ResourceLocation.withDefaultNamespace("textures/entity/fishing_hook.png"));
    /** The rod with its line out: the game only shows it so in a player's hands. */
    public static final ModelResourceLocation ROD = ModelResourceLocation.standalone(ResourceLocation.withDefaultNamespace("item/fishing_rod_cast"));
    /** 2.4 blocks tall. */
    public static final float SCALE = net.megonha.ucdm.entity.MonsterUpdate11.TATTLETOAD_SCALE;
    /** What it holds, against how big a player would hold it. */
    private static final float ITEM = 1.15F / SCALE, FLAT = 0.85F * ITEM;
    private static final String[][] CLOTHES = {{}, {"chapeu", "colete", "colete_b"}, {"manto", "capa1", "bolsa", "alca", "alca_p"}, {"casco", "ombreira_d", "ombreira_e"}};
    /** How far behind its chest the weapon on its back hangs, over the clothes of each trade. */
    private static final float[] BACK = {6.2F, 6.9F, 7.4F, 6.3F};
    /** Where its hand grips, on the model at rest. */
    private static final float GRIP_X = 10.2F, GRIP_Y = 10.1F, GRIP_Z = -1;
    /** How far its tongue reaches, in blocks: ahead and up; and when it gets there and comes back, in seconds. */
    private static final float REACH = 1.47F, TONGUE_OUT = 0.28F, TONGUE_BACK = 0.47F;

    public TattletoadRenderer(EntityRendererProvider.Context context) {
        super(context, new BbEntityModel<>(id("bbmodel/tattletoad.json"), TattletoadRenderer::animate), 0.55F);
        ItemInHandRenderer items = context.getItemInHandRenderer();
        addLayer(new RenderLayer<>(this) {
            @Override public void render(PoseStack stack, MultiBufferSource buffers, int light, TattletoadEntity toad, float swing, float amount, float partial, float age, float yaw, float pitch) {
                BbModel model = getParentModel().model(); BbModel.Pose now = getParentModel().pose();
                ItemStack weapon = toad.getMainHandItem(); int hand = model.bone("mao_d");
                if (!weapon.isEmpty() && toad.armed()) {
                    stack.pushPose();
                    model.transformTo(stack, now, hand, GRIP_X, GRIP_Y, GRIP_Z);
                    stack.mulPose(Axis.XP.rotationDegrees(-90)); stack.mulPose(Axis.YP.rotationDegrees(180)); stack.scale(ITEM, ITEM, ITEM); stack.translate(0, 0.125F, 0);
                    items.renderItem(toad, weapon, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, stack, buffers, light);
                    stack.popPose();
                } else if (!weapon.isEmpty()) {
                    // across its back: the grip by its right shoulder, the blade down to its left hip; a bow by its middle
                    boolean bow = weapon.getItem() instanceof BowItem;
                    stack.pushPose();
                    model.transformTo(stack, now, model.bone("peito"), bow ? 0.5F : 8.4F, bow ? 28 : 38.6F, BACK[toad.outfit()]);
                    stack.mulPose(Axis.ZP.rotationDegrees(bow ? 0 : 6)); stack.scale(FLAT, FLAT, FLAT); if (!bow) stack.translate(0.36F, 0.36F, 0);
                    items.renderItem(toad, weapon, ItemDisplayContext.NONE, false, stack, buffers, light);
                    stack.popPose();
                }
                if (toad.loop() == TattletoadEntity.FISHING) {
                    stack.pushPose();
                    rod(model, now, stack); stack.translate(0.36F, 0.36F, 0);
                    Minecraft minecraft = Minecraft.getInstance();
                    minecraft.getItemRenderer().render(new ItemStack(Items.FISHING_ROD), ItemDisplayContext.NONE, false, stack, buffers, light, OverlayTexture.NO_OVERLAY, minecraft.getModelManager().getModel(ROD));
                    stack.popPose();
                }
                ItemStack ware = toad.shownItem();
                if (!ware.isEmpty() && toad.loop() == TattletoadEntity.OFFER && !"eat".equals(toad.shown())) {
                    // upright over its open palm, whichever way that is turned
                    PoseStack palm = new PoseStack(); model.transformTo(palm, now, hand, GRIP_X, GRIP_Y, GRIP_Z);
                    Vector3f at = palm.last().pose().transformPosition(new Vector3f());
                    stack.pushPose();
                    stack.translate(at.x, at.y - 0.12F, at.z); stack.mulPose(Axis.ZP.rotationDegrees(180)); stack.mulPose(Axis.YP.rotationDegrees(Mth.sin(age * 0.06F) * 35)); stack.scale(ITEM, ITEM, ITEM);
                    items.renderItem(toad, ware, ItemDisplayContext.GROUND, false, stack, buffers, light);
                    stack.popPose();
                }
            }
        });
    }
    /** Moves to the grip of the rod in its hand: from there on the rod runs along the diagonal of its picture, its line side down. */
    private static void rod(BbModel model, BbModel.Pose now, PoseStack stack) {
        model.transformTo(stack, now, model.bone("mao_d"), GRIP_X, GRIP_Y, GRIP_Z);
        stack.mulPose(Axis.YP.rotationDegrees(90)); stack.mulPose(Axis.XP.rotationDegrees(180)); stack.mulPose(Axis.ZP.rotationDegrees(-45)); stack.scale(FLAT, FLAT, FLAT);
    }

    static void animate(TattletoadEntity toad, BbModel model, BbModel.Pose pose, float swing, float amount, float age, float headYaw, float headPitch) {
        float partial = age - toad.tickCount;
        for (int outfit = 1; outfit < CLOTHES.length; outfit++) for (String cloth : CLOTHES[outfit]) pose.hide(model.bone(cloth), outfit != toad.outfit());
        if (toad.isDeadOrDying()) { model.apply(pose, "death", Math.min((toad.deathTime + partial) / 20, model.length("death")), 1); face(toad, model, pose, 1, 0, partial); return; }
        float pace = smooth(toad.pace(partial)), gait = smooth(toad.gait(partial)), swim = smooth(toad.swimming(partial)), air = smooth(toad.airborne(partial)), fade = smooth(toad.fade(partial));
        // what it does with its body, over how it stands and moves; while it walks, only from the waist up
        float busy = action(toad, model, pose, toad.shown(), toad.clipTime(partial), fade, pace) + action(toad, model, pose, toad.fading(), toad.fadingTime(partial), 1 - fade, pace);
        float left = 1 - Math.min(1, busy), stride = Mth.positiveModulo(toad.stride(partial), 1);
        blend(model, pose, "leap", Math.min(0.88F, 0.42F + Math.max(0, toad.fallDistance) * 0.12F), left * air, 0, air, pace); left *= 1 - air;
        float legs = (1 - air) * (1 - legsBusy(toad.shown()) * fade - legsBusy(toad.fading()) * (1 - fade));
        blend(model, pose, "swim", age / 20 % model.length("swim"), left * swim * pace, 1, legs * swim * pace, pace);
        blend(model, pose, "tread", age / 20 % model.length("tread"), left * swim * (1 - pace), 1, legs * swim * (1 - pace), pace);
        left *= 1 - swim; legs *= 1 - swim;
        String loop = toad.loopClip(); float held = loop == null ? 0 : smooth(toad.loopWeight(partial)), still = 1 - pace, stand = (1 - busy) * (1 - air) * (1 - swim);
        if (loop != null) model.apply(pose, loop, toad.loopTime(partial) % model.length(loop), Math.max(0, stand) * still * held);
        model.apply(pose, toad.isAggressive() && toad.armed() ? "ready" : "idle", age / 20 % model.length(toad.isAggressive() && toad.armed() ? "ready" : "idle"), Math.max(0, stand) * still * (1 - held));
        blend(model, pose, "walk", stride * model.length("walk"), left * pace * (1 - gait), 1, legs * pace * (1 - gait), pace);
        blend(model, pose, "run", stride * model.length("run"), left * pace * gait, 1, legs * pace * gait, pace);
        // and over all of it: croaks and flinches, its head, its face and its cape
        float croak = toad.croakTime(partial), hurt = toad.hurtTime > 0 ? (10 - toad.hurtTime + partial) / 20 : 9;
        if (croak >= 0 && croak < model.length("croak")) model.apply(pose, "croak", croak, 1 - Math.min(1, busy));
        if (hurt < model.length("flinch")) model.apply(pose, "flinch", hurt, 1);
        float free = (1 - 0.6F * Math.min(1, busy)) * (1 - 0.6F * swim) * Mth.DEG_TO_RAD, yaw = Mth.clamp(headYaw, -70, 70) * free, pitch = Mth.clamp(headPitch, -40, 40) * free;
        pose.rotate(model.bone("pescoco"), pitch * 0.35F, yaw * 0.35F, 0); pose.rotate(model.bone("cabeca"), pitch * 0.65F, yaw * 0.65F, 0);
        float gulp = "eat".equals(toad.shown()) ? Mth.sin(Mth.clamp((toad.clipTime(partial) - 0.52F) / 0.5F, 0, 1) * Mth.PI) * 0.45F : 0;
        float swell = croak < 0 || croak > 1.2F ? 0 : Mth.sin(Mth.clamp(croak / 1.2F, 0, 1) * Mth.PI) * (0.82F + 0.18F * Mth.sin(croak * 22));
        face(toad, model, pose, toad.lids(partial), Math.max(gulp, swell), partial);
        float flow = pace * (0.12F + 0.5F * gait) * (toad.armed() || toad.getMainHandItem().isEmpty() ? 1 : 0.35F) + air * 0.5F + 0.02F * Mth.sin(age * 0.07F);
        pose.rotate(model.bone("capa1"), flow * 0.6F, 0, 0); pose.rotate(model.bone("capa2"), flow * 0.7F + pace * 0.05F * Mth.sin(age * 0.5F), 0, 0);
    }
    /** Actions that take its legs as well, walking or not. */
    private static boolean whole(String clip) { return clip.equals("leap") || clip.equals("land") || clip.equals("hop_back") || clip.equals("cast") || clip.equals("reel"); }
    private static float legsBusy(@Nullable String clip) { return clip != null && whole(clip) ? 1 : 0; }
    private static float action(TattletoadEntity toad, BbModel model, BbModel.Pose pose, @Nullable String clip, float t, float weight, float pace) {
        if (clip == null || weight <= 0) return 0;
        t = Math.min(t, model.length(clip));
        if (whole(clip)) model.apply(pose, clip, t, weight); else blend(model, pose, clip, t, weight, 0, 0, pace);
        return weight;
    }
    /** A clip with a weight for its body and another for its legs: with {@code gait}, that one is {@code legs}; without, its legs do it only as far as it stands still. */
    private static void blend(BbModel model, BbModel.Pose pose, String clip, float t, float weight, int gait, float legs, float pace) {
        float below = gait == 1 ? legs : legs > 0 ? weight : weight * (1 - pace);
        if (weight <= 0 && below <= 0) return;
        float[] weights = model.limb("quadril", weight, below); weights[model.bone("quadril")] = below;
        float[] right = model.limb("coxa_d", 1, 0), left = model.limb("coxa_e", 1, 0);
        for (int i = 0; i < weights.length; i++) if (right[i] + left[i] > 0) weights[i] = below;
        model.apply(pose, clip, t, weights);
    }
    private static void face(TattletoadEntity toad, BbModel model, BbModel.Pose pose, float lids, float swell, float partial) {
        for (int side = 0; side < 2; side++) {
            String s = side == 0 ? "_d" : "_e"; int out = side == 0 ? -1 : 1, lid = model.bone("palpebra" + s);
            float across = toad.eye(side, 0, partial), up = toad.eye(side, 1, partial);
            pose.move(model.bone("pupila" + s), out * across * (across > 0 ? 0.7F : 1.6F), -up * 0.8F, 0);
            pose.hide(lid, lids < 0.05F); pose.scale(lid, 1, 0.6F + 5.55F * lids, 1);
        }
        int throat = model.bone("papo"); pose.hide(throat, swell < 0.02F); pose.scale(throat, 1 + 0.08F * swell, 1 + 2.6F * swell, 1);
    }
    private static float smooth(float x) { x = Mth.clamp(x, 0, 1); return x * x * (3 - 2 * x); }

    @Override public void render(TattletoadEntity toad, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        super.render(toad, yaw, partial, stack, buffers, light);
        if (toad.isInvisible() || toad.isDeadOrDying()) return;
        BbModel model = getModel().model(); BbModel.Pose now = getModel().pose();
        float body = Mth.rotLerp(partial, toad.yBodyRotO, toad.yBodyRot), t = toad.clipTime(partial); ItemStack shown = toad.shownItem();
        PoseStack own = new PoseStack();
        own.mulPose(Axis.YP.rotationDegrees(180 - body)); own.scale(-SCALE, -SCALE, SCALE); own.translate(0, -1.501F, 0);
        if ("eat".equals(toad.shown())) {
            if (shown.isEmpty() || t >= TONGUE_BACK) return;
            Vector3f at = new Vector3f(-Mth.sin(body * Mth.DEG_TO_RAD) * REACH, REACH, Mth.cos(body * Mth.DEG_TO_RAD) * REACH);
            if (t >= TONGUE_OUT) { model.transformTo(own, now, model.bone("lingua5"), 0, 38.7F, -6.8F); at = own.last().pose().transformPosition(new Vector3f()); }
            item(toad, shown, at, stack, buffers, light, body);
            return;
        }
        BlockPos hook = toad.hook().orElse(null);
        if (hook == null || toad.loop() != TattletoadEntity.FISHING) return;
        rod(model, now, own);
        Vector3f tip = own.last().pose().transformPosition(new Vector3f(0.82F, 0.82F, 0));
        Vec3 origin = toad.getPosition(partial); float age = toad.tickCount + partial;
        Vector3f end = new Vector3f((float) (hook.getX() + 0.5 - origin.x), (float) (hook.getY() + 0.92 + 0.04 * Mth.sin(age * 0.12F) - origin.y), (float) (hook.getZ() + 0.5 - origin.z));
        boolean reeling = "reel".equals(toad.shown());
        if (reeling) {
            // the catch comes flying out of the water to where its tongue will take it
            float in = smooth((t - 0.2F) / 0.6F); Vector3f to = new Vector3f(-Mth.sin(body * Mth.DEG_TO_RAD) * REACH, REACH, Mth.cos(body * Mth.DEG_TO_RAD) * REACH);
            end.lerp(to, in).add(0, Mth.sin(in * Mth.PI) * 0.8F, 0);
        }
        line(tip, end, stack, buffers);
        if (reeling && !shown.isEmpty()) item(toad, shown, end, stack, buffers, light, body); else if (!reeling || t < 0.2F) bobber(end, stack, buffers, light);
    }
    private void item(TattletoadEntity toad, ItemStack item, Vector3f at, PoseStack stack, MultiBufferSource buffers, int light, float body) {
        stack.pushPose(); stack.translate(at.x, at.y - 0.2F, at.z); stack.mulPose(Axis.YP.rotationDegrees(90 - body));
        Minecraft.getInstance().getItemRenderer().renderStatic(item, ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, stack, buffers, toad.level(), toad.getId());
        stack.popPose();
    }
    private static void line(Vector3f from, Vector3f to, PoseStack stack, MultiBufferSource buffers) {
        VertexConsumer vertices = buffers.getBuffer(RenderType.lineStrip()); PoseStack.Pose pose = stack.last(); Vector3f along = new Vector3f(to).sub(from), side = new Vector3f(along).normalize();
        for (int i = 0; i <= 16; i++) { float f = i / 16F; vertices.addVertex(pose, from.x + along.x * f, from.y + along.y * f - Mth.sin(f * Mth.PI) * 0.18F, from.z + along.z * f).setColor(0xFF000000).setNormal(pose, side.x, side.y, side.z); }
    }
    private void bobber(Vector3f at, PoseStack stack, MultiBufferSource buffers, int light) {
        stack.pushPose(); stack.translate(at.x, at.y, at.z); stack.scale(0.5F, 0.5F, 0.5F); stack.mulPose(entityRenderDispatcher.cameraOrientation());
        VertexConsumer vertices = buffers.getBuffer(BOBBER); PoseStack.Pose pose = stack.last();
        for (int[] corner : new int[][]{{0, 0}, {1, 0}, {1, 1}, {0, 1}}) vertices.addVertex(pose, corner[0] - 0.5F, corner[1] - 0.5F, 0).setColor(-1).setUv(corner[0], 1 - corner[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        stack.popPose();
    }

    /** It falls on its back with its own animation, not with the vanilla flip. */
    @Override protected float getFlipDegrees(TattletoadEntity toad) { return 0; }
    @Override protected void scale(TattletoadEntity toad, PoseStack stack, float partial) { stack.scale(SCALE, SCALE, SCALE); }
    /** Its arms, its weapon and its line reach past the hitbox. */
    @Override public boolean shouldRender(TattletoadEntity toad, Frustum frustum, double x, double y, double z) {
        AABB box = toad.getBoundingBox().inflate(1.2, 0.6, 1.2);
        return frustum.isVisible(toad.hook().map(hook -> box.minmax(new AABB(hook))).orElse(box)) || super.shouldRender(toad, frustum, x, y, z);
    }
    @Override public ResourceLocation getTextureLocation(TattletoadEntity toad) { return TEXTURE; }
}
