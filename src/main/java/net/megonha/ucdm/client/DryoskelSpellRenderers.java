package net.megonha.ucdm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.megonha.ucdm.client.bb.BbModel;
import net.megonha.ucdm.entity.DryoskelBeastEntity;
import net.megonha.ucdm.entity.DryoskelDecoyEntity;
import net.megonha.ucdm.entity.DryoskelGrassEntity;
import net.megonha.ucdm.entity.DryoskelMarkEntity;
import net.megonha.ucdm.entity.DryoskelMawEntity;
import net.megonha.ucdm.entity.DryoskelNooseEntity;
import net.megonha.ucdm.entity.DryoskelRootsEntity;
import net.megonha.ucdm.entity.DryoskelSpellEntity;
import net.megonha.ucdm.entity.DryoskelThornsEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** What the skills Dryoskel learnt in 0.102.0 look like: the mouth, the hungry roots, the noose, the tall grass and what runs in it, the false trees and the maze of thorns. */
public final class DryoskelSpellRenderers {
    private DryoskelSpellRenderers() { }
    private static float ease(float k) { return PenasydSpellRenderers.ease(k); }
    private abstract static class Spell<T extends DryoskelSpellEntity> extends EntityRenderer<T> {
        Spell(EntityRendererProvider.Context context) { super(context); }
        @Override public ResourceLocation getTextureLocation(T entity) { return DryoskelRenderers.WORKS; }
        @Override public boolean shouldRender(T entity, Frustum frustum, double x, double y, double z) { return entity.shouldRender(x, y, z) && frustum.isVisible(entity.getBoundingBoxForCulling()); }
    }
    private static BbModel works() { return BbModel.get(DryoskelRenderers.model("dryoskel_works")); }
    /** The light a little above the ground there: what lies flat would be as dark as the block under it. */
    private static int light(Entity entity, double x, double y, double z) { return LevelRenderer.getLightColor(entity.level(), BlockPos.containing(entity.getX() + x, entity.getY() + y + 0.6, entity.getZ() + z)); }

    /** A root on the ground all round a circle, in short pieces that heave and sink, with sap running in it. */
    static void loop(VertexConsumer pen, Matrix4f matrix, java.util.function.ToDoubleBiFunction<Double, Double> ground, Vec3 middle, double radius, double thick, float age, float lit, float sap, float grown) {
        int parts = Math.max(18, (int) (radius * 14)); Vec3 before = null;
        for (int i = 0; i <= parts * grown; i++) {
            double a = i * Math.PI * 2 / parts, far = radius * (1 + 0.02 * Math.sin(a * 7)), x = middle.x + Math.cos(a) * far, z = middle.z + Math.sin(a) * far; Vec3 at = new Vec3(x, ground.applyAsDouble(x, z) + thick * 0.4 + 0.03 * Math.sin(a * 9 + age * 0.3), z);
            if (before != null) { float beat = sap * (0.5F + 0.5F * Mth.sin((float) (a * 5 - age * 0.45F))); DryoskelRenderers.band(pen, matrix, before, at, thick * (1 + 0.12 * Math.sin(i * 1.7)), (int) (Mth.lerp(beat, 74, 130) * lit), (int) (Mth.lerp(beat, 52, 205) * lit), (int) (Mth.lerp(beat, 30, 60) * lit)); }
            before = at;
        }
    }

    // --- Where he will come down from his vine ---
    public static class Mark extends Spell<DryoskelMarkEntity> {
        public Mark(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(DryoskelMarkEntity mark, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            float age = mark.tickCount + partial; loop(buffers.getBuffer(SlashRenderType.BLADE), stack.last().pose(), (x, z) -> mark.ground(mark.getX() + x, mark.getZ() + z), Vec3.ZERO, mark.radius(), 0.1, age, DryoskelRenderers.lit(light(mark, 0, 0, 0)), 1, ease(age / 6));
        }
    }

    // --- Mouth of the Jungle ---
    public static class Maw extends Spell<DryoskelMawEntity> {
        public Maw(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(DryoskelMawEntity maw, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            BbModel model = works(); float t = maw.tickCount + partial, out = ease(t / 16) * (1 - ease(maw.fading(partial, DryoskelMawEntity.WILT))), shut = maw.shutAt() < 0 ? 0 : ease((t - maw.shutAt()) / 3); if (out <= 0.01F) return;
            float struck = t - maw.struckAt, shake = struck < 7 ? Mth.sin(struck * 3) * (1 - struck / 7) * 6 : 0, tense = maw.shutAt() < 0 ? Mth.clamp((t - 14) / 16, 0, 1) : 0, chew = maw.full() ? Mth.sin(t * 0.63F) : 0, lit = maw.full() ? 1 : 0; int lights = light(maw, 0, 0.4, 0);
            stack.pushPose(); stack.mulPose(Axis.ZP.rotationDegrees(shake)); stack.translate(0, -0.35F * (1 - out), 0); stack.scale(out, 0.4F + 0.6F * out, out);
            DryoskelRenderers.draw(model, "fundo", null, stack, buffers, lights);
            for (int k = 0; k < 6; k++) {   // each petal trembles and rises on its own, and they all close at once
                float lift = 4 + tense * (13 + 3 * Mth.sin(t * 1.3F + k * 2)) + shut * (68 + 5 * chew * (k % 2 == 0 ? 1 : -1)), bend = -6 + tense * 8 + shut * (46 + 7 * lit * chew); BbModel.Pose posed = model.newPose();
                posed.rotate(model.bone("petala"), lift * Mth.DEG_TO_RAD, 0, 0); posed.rotate(model.bone("ponta"), bend * Mth.DEG_TO_RAD, 0, 0);
                stack.pushPose(); stack.mulPose(Axis.YP.rotationDegrees(k * 60)); stack.translate(0, k * 0.004F, 0); DryoskelRenderers.draw(model, "petala", posed, stack, buffers, lights); stack.popPose();
            }
            stack.popPose();
        }
    }

    // --- Hungry Roots ---
    public static class Roots extends Spell<DryoskelRootsEntity> {
        private static final double EVERY = 1.15;
        public Roots(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(DryoskelRootsEntity roots, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            float t = roots.tickCount + partial; double length = roots.length(); if (length <= 0) return;
            Vec3 way = roots.way(), side = new Vec3(-way.z, 0, way.x); VertexConsumer pen = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = stack.last().pose(); float gone = ease(roots.fading(partial, 10));
            double run = Math.min(length, ease(t / DryoskelRootsEntity.WAIT) * length); Vec3 before = null; float lit = DryoskelRenderers.lit(light);
            for (double u = 0; u <= run; u += 0.5) {   // the crack: a thin root heaving under the ground, all the way it will go
                Vec3 at = way.scale(u).add(side.scale(Math.sin(u * 2.3) * 0.16)); at = at.add(0, roots.ground(roots.getX() + at.x, roots.getZ() + at.z) + 0.02, 0);
                if (before != null && Math.abs(before.y - at.y) < 1.2) DryoskelRenderers.band(pen, matrix, before, at, 0.09 * (1 - gone), (int) (70 * lit), (int) (48 * lit), (int) (28 * lit)); before = at;
            }
            BbModel model = works(); double reach = roots.reach(t); int k = 0;
            for (double u = 0.8; u <= length; u += EVERY, k++) {
                float since = (float) ((reach - u) / DryoskelRootsEntity.SPEED); if (reach >= length) since = t - DryoskelRootsEntity.WAIT - (float) (u / DryoskelRootsEntity.SPEED); if (since < 0 || since > DryoskelRootsEntity.STAND) continue;
                float up = Math.min(ease(since / 3), 1 - ease((since - DryoskelRootsEntity.STAND + 5) / 5)), bite = since < 7 ? Mth.abs(Mth.sin(since * 0.9F)) : 0.2F; Vec3 at = way.scale(u).add(side.scale(k % 2 == 0 ? 0.32 : -0.32)); double floor = roots.ground(roots.getX() + at.x, roots.getZ() + at.z); BbModel.Pose posed = model.newPose(); posed.rotate(model.bone("queixo"), -0.6F * bite, 0, 0);
                stack.pushPose(); stack.translate(at.x, floor - 1.5 * (1 - up), at.z); stack.mulPose(Axis.YP.rotationDegrees(180 - roots.yaw() + (k % 3 - 1) * 16)); stack.mulPose(Axis.XP.rotationDegrees(-10 + 16 * bite)); float size = 0.95F + 0.12F * (k % 3); stack.scale(size, size, size);
                DryoskelRenderers.draw(model, "faminta", posed, stack, buffers, light(roots, at.x, floor + 0.5, at.z)); stack.popPose();
            }
        }
    }

    // --- Noose ---
    public static class Noose extends Spell<DryoskelNooseEntity> {
        public Noose(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(DryoskelNooseEntity noose, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            float t = noose.tickCount + partial, gone = ease(noose.fading(partial, DryoskelNooseEntity.FALL)), lit = DryoskelRenderers.lit(light(noose, 0, 0, 0)); VertexConsumer pen = buffers.getBuffer(SlashRenderType.BLADE); Matrix4f matrix = stack.last().pose(); int caught = noose.caughtAt();
            if (caught < 0) {
                double radius = DryoskelNooseEntity.RADIUS * (t < DryoskelNooseEntity.CLOSE ? 1 + 0.012 * Mth.sin(t * 1.9F) * (t / DryoskelNooseEntity.CLOSE) : Math.max(0.1, 1 - (t - DryoskelNooseEntity.CLOSE) / 4)); float thick = 0.13F * (1 - gone); if (thick < 0.01F) return;
                loop(pen, matrix, (x, z) -> noose.ground(noose.getX() + x, noose.getZ() + z), Vec3.ZERO, radius, thick, t, lit, Mth.clamp(t / DryoskelNooseEntity.CLOSE, 0.2F, 1), ease(t / 8));
                return;
            }
            LivingEntity prey = noose.prey(); float struck = t - noose.struckAt, jolt = struck < 6 ? Mth.sin(struck * 3) * (1 - struck / 6) * 0.25F : 0; double top = 9 - 4 * gone, feet = noose.lift(t) + (prey == null ? 0.4 : prey.getBbHeight()); Vec3 before = null;
            double sway = Mth.sin(t * 0.16F) * 0.12 + jolt;   // from the ankles up to the crown of nothing in particular: it hangs from the dark of the leaves
            for (int i = 0; i <= 14; i++) {
                double u = i / 14.0; Vec3 at = new Vec3(sway * (1 - u) + Math.sin(u * 6 + t * 0.1) * 0.07, Mth.lerp(u, feet - 0.1, top), Math.cos(u * 5) * 0.07);
                if (before != null) DryoskelRenderers.band(pen, matrix, before, at, Mth.lerp(u, 0.09, 0.15) * (1 - gone), (int) ((i % 4 == 0 ? 70 : 74) * lit), (int) ((i % 4 == 0 ? 122 : 52) * lit), (int) (32 * lit)); before = at;
            }
            if (prey != null) for (int coil = 0; coil < 3; coil++) { Vec3 last = null; for (int i = 0; i <= 10; i++) { double a = i * Math.PI / 5, r = prey.getBbWidth() * 0.34; Vec3 at = new Vec3(Math.cos(a) * r + sway * 0.5, feet - 0.14 - coil * 0.13 + 0.03 * Math.sin(a), Math.sin(a) * r); if (last != null) DryoskelRenderers.band(pen, matrix, last, at, 0.07, (int) (80 * lit), (int) (110 * lit), (int) (40 * lit)); last = at; } }
            BlockState leaf = Blocks.JUNGLE_LEAVES.defaultBlockState();   // a tuft of leaves it comes out of
            for (int i = 0; i < 5; i++) { double a = i * 1.257; float size = 0.9F * ease((t - caught) / 5) * (1 - gone); if (size > 0.05F) DryoskelRenderers.block(stack, buffers, light, leaf, (float) (Math.cos(a) * 0.55), (float) top - 0.6F + (i % 2) * 0.3F, (float) (Math.sin(a) * 0.55), size); }
        }
    }
    /** Whoever hangs in a noose is drawn head down, turning about the middle of the body. */
    public static void hang(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?> event) { turn(event.getEntity(), event.getPoseStack(), event.getPartialTick(), false); }
    public static void unhang(net.neoforged.neoforge.client.event.RenderLivingEvent.Post<?, ?> event) { turn(event.getEntity(), event.getPoseStack(), event.getPartialTick(), true); }
    private static float turned(LivingEntity entity, float partial) {
        for (DryoskelNooseEntity noose : entity.level().getEntitiesOfClass(DryoskelNooseEntity.class, entity.getBoundingBox().inflate(4, 7, 4))) if (noose.hung == entity) return ease(noose.turned(partial));
        return 0;
    }
    private static void turn(LivingEntity entity, PoseStack stack, float partial, boolean back) {
        if (!hasNooses(entity)) return;
        float k = turned(entity, partial); if (k <= 0) return;
        float half = entity.getBbHeight() / 2, way = k * 180 * (back ? -1 : 1); stack.translate(0, half, 0); stack.mulPose(Axis.ZP.rotationDegrees(way)); stack.translate(0, -half, 0);
    }
    /** So that not every creature of the world is asked about it: the last tick at which there was any noose to be seen. */
    private static long seen = -1000;
    private static boolean hasNooses(LivingEntity entity) { return Math.abs(entity.level().getGameTime() - seen) < 40; }
    public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance(); if (minecraft.level == null || minecraft.player == null || minecraft.level.getGameTime() % 5 != 0) return;
        if (!minecraft.level.getEntitiesOfClass(DryoskelNooseEntity.class, minecraft.player.getBoundingBox().inflate(80)).isEmpty()) seen = minecraft.level.getGameTime();
    }
    /** And sees the world that way. */
    public static void camera(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        if (!(event.getCamera().getEntity() instanceof LivingEntity viewer) || !hasNooses(viewer) || Minecraft.getInstance().options.getCameraType() != net.minecraft.client.CameraType.FIRST_PERSON) return;
        float k = turned(viewer, (float) event.getPartialTick()); if (k > 0) event.setRoll(event.getRoll() + 180 * k + 4 * k * Mth.sin((viewer.tickCount + (float) event.getPartialTick()) * 0.16F));
    }

    // --- The Hunt ---
    public static class Grass extends Spell<DryoskelGrassEntity> {
        private static final int R = DryoskelGrassEntity.RADIUS, W = 2 * R + 1;
        public Grass(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(DryoskelGrassEntity grass, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            float out = grass.grown(partial), t = grass.tickCount + partial; if (out <= 0.02F) return;
            if (grass.heights == null || grass.tickCount - grass.measured > 40) {
                grass.heights = new float[W * W]; grass.measured = grass.tickCount;
                for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
                    double wx = grass.getX() + x, wz = grass.getZ() + z, y = grass.ground(wx, wz); BlockPos in = BlockPos.containing(wx, grass.getY() + y + 0.4, wz);
                    grass.heights[(x + R) * W + z + R] = x * x + z * z > R * R + 6 || !grass.level().getBlockState(in).getCollisionShape(grass.level(), in).isEmpty() || grass.level().getBlockState(in.below()).getCollisionShape(grass.level(), in.below()).isEmpty() ? Float.NaN : (float) y;
                }
            }
            Minecraft mc = Minecraft.getInstance(); BlockState low = Blocks.TALL_GRASS.defaultBlockState(), high = low.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER); int tint = mc.getBlockColors().getColor(low, mc.level, grass.blockPosition(), 0); float r = (tint >> 16 & 255) / 255F, g = (tint >> 8 & 255) / 255F, b = (tint & 255) / 255F;
            var lower = mc.getBlockRenderer().getBlockModel(low); var upper = mc.getBlockRenderer().getBlockModel(high); VertexConsumer pen = buffers.getBuffer(ItemBlockRenderTypes.getRenderType(low, false)); var draw = mc.getBlockRenderer().getModelRenderer();
            var movers = grass.level().getEntities(grass, new AABB(grass.position(), grass.position()).inflate(R + 2, 5, R + 2), e -> e instanceof LivingEntity || e instanceof DryoskelBeastEntity); int shine = light(grass, 0, 0.5, 0);
            for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
                float y = grass.heights[(x + R) * W + z + R]; if (Float.isNaN(y)) continue;
                long seed = Mth.getSeed(x, 7, z); float ox = ((seed & 15) / 15F - 0.5F) * 0.5F, oz = ((seed >> 4 & 15) / 15F - 0.5F) * 0.5F, wind = Mth.sin(t * 0.09F + x * 0.7F + z * 0.5F) * 0.07F, bx = wind, bz = wind * 0.6F, tall = Mth.clamp(out * 1.5F - Mth.sqrt(x * x + z * z) / R * 0.5F, 0, 1) * (0.92F + (seed >> 8 & 7) * 0.03F); if (tall <= 0.02F) continue;
                double px = grass.getX() + x + ox, pz = grass.getZ() + z + oz;
                for (Entity mover : movers) {   // it parts before whatever goes through it
                    boolean beast = mover instanceof DryoskelBeastEntity; double dx = px - Mth.lerp(partial, mover.xo, mover.getX()), dz = pz - Mth.lerp(partial, mover.zo, mover.getZ()), far = Math.sqrt(dx * dx + dz * dz), wide = beast ? 2.4 : mover.getBbWidth() / 2 + 0.7;
                    if (far < wide && far > 0.01) { double k = (1 - far / wide) * (beast ? 0.95 : 0.55); bx += (float) (dx / far * k); bz += (float) (dz / far * k); }
                }
                stack.pushPose(); stack.translate(x + ox, y, z + oz); stack.mulPose(new Matrix4f().m10(bx).m12(bz)); stack.scale(1, tall, 1); stack.translate(-0.5F, 0, -0.5F);
                draw.renderModel(stack.last(), pen, low, lower, r, g, b, shine, OverlayTexture.NO_OVERLAY); stack.translate(0, 1, 0); draw.renderModel(stack.last(), pen, high, upper, r, g, b, shine, OverlayTexture.NO_OVERLAY); stack.popPose();
            }
        }
    }
    public static class Beast extends Spell<DryoskelBeastEntity> {
        public Beast(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(DryoskelBeastEntity beast, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            BbModel model = works(); BbModel.Pose posed = model.newPose(); float run = Mth.lerp(partial, beast.gallopO, beast.gallop) * Mth.TWO_PI * 0.5F, leap = beast.leaping(partial), out = ease((beast.tickCount + partial) / 8) * (1 - ease(beast.fading(partial, 10))), air = leap < 0 ? 0 : Mth.sin(leap * Mth.PI), jaws = leap < 0 ? 0.12F : Mth.clamp(leap * 3, 0, 1); if (out <= 0.02F) return;
            for (int i = 0; i < 4; i++) {   // hind and fore legs go in pairs, a little apart: a gallop
                boolean fore = i < 2; float phase = run + (fore ? 0 : 2.4F) + (i % 2) * 0.5F, swing = Mth.sin(phase) * 0.75F * (1 - air); posed.rotate(model.bone(new String[]{"f_pata_fe", "f_pata_fd", "f_pata_te", "f_pata_td"}[i]), swing + air * (fore ? 1.15F : -1.0F), 0, 0);
            }
            posed.rotate(model.bone("f_cabeca"), 0.12F * Mth.sin(run + 1) + 0.22F * air, 0, 0); posed.rotate(model.bone("f_queixo"), -0.65F * jaws, 0, 0); posed.rotate(model.bone("f_cauda"), 0.2F * Mth.sin(run) - 0.5F * air, 0.35F * Mth.sin(run * 0.5F), 0);
            float rise = leap < 0 ? 0.07F * Mth.sin(run) : (0.5F - leap) * 0.9F;
            stack.pushPose(); stack.translate(0, 0.06F * Mth.abs(Mth.sin(run)) - 0.9F * (1 - out), 0); stack.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, beast.yRotO, beast.getYRot()))); stack.mulPose(Axis.XP.rotation(rise)); stack.scale(1.35F, 1.35F, 1.35F);
            DryoskelRenderers.draw(model, "fera", posed, stack, buffers, light(beast, 0, 0.5, 0)); stack.popPose();
        }
    }

    // --- False Trees ---
    public static class Decoy extends Spell<DryoskelDecoyEntity> {
        public Decoy(EntityRendererProvider.Context context) { super(context); shadowRadius = 1.5F; }
        @Override public void render(DryoskelDecoyEntity tree, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            if (tree.likeness != null) entityRenderDispatcher.getRenderer(tree.likeness).render(tree.likeness, tree.getYRot(), partial, stack, buffers, light);
        }
    }

    // --- Maze of Thorns ---
    public static class Thorns extends Spell<DryoskelThornsEntity> {
        public Thorns(EntityRendererProvider.Context context) { super(context); }
        @Override public void render(DryoskelThornsEntity wall, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
            float out = wall.grown(partial), t = wall.tickCount + partial, struck = t - wall.struckAt, shake = struck < 7 ? Mth.sin(struck * 3) * (1 - struck / 7) * 5 : 0, burnt = wall.litAt() < 0 ? 0 : Mth.clamp((t - wall.litAt()) / DryoskelThornsEntity.BURN, 0, 1); if (out <= 0.01F) return;
            BbModel model = works(); int shine = burnt > 0 ? LightTexture.pack(15, 15) : light;
            for (int i = 0; i < 5; i++) {
                double along = i - 2, x = wall.east() ? along : 0, z = wall.east() ? 0 : along, y = wall.ground(wall.getX() + x, wall.getZ() + z); long seed = Mth.getSeed(wall.getId(), i, 3); float late = ease((t - (seed & 3)) / 9) * out * (1 - burnt * 0.85F);
                stack.pushPose(); stack.translate(x, y - 0.1 - 2.9 * (1 - late), z); if (!wall.east()) stack.mulPose(Axis.YP.rotationDegrees(90)); if ((seed >> 3 & 1) == 0) stack.mulPose(Axis.YP.rotationDegrees(180)); stack.mulPose(Axis.ZP.rotationDegrees(shake + ((seed >> 5 & 7) - 3.5F) * 1.3F)); stack.scale(1.12F, 0.94F + (seed >> 9 & 7) * 0.025F, 1.05F);
                DryoskelRenderers.draw(model, "espinheiro", null, stack, buffers, burnt > 0 ? shine : light(wall, x, y + 0.8, z)); stack.popPose();
            }
        }
    }
}
