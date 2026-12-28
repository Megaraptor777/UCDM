package net.megonha.ucdm.fluid;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.BerinkongEntity;
import net.megonha.ucdm.entity.GigaLurkerEntity;
import net.megonha.ucdm.entity.MonsterUpdate8;
import net.megonha.ucdm.entity.PipimentoxEntity;
import net.megonha.ucdm.entity.SauronyxEntity;
import net.megonha.ucdm.entity.ShogallaEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.DispenseFluidContainer;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.joml.Vector3f;

/**
 * The mod's liquids, which run, are swum in and are carried in buckets like water and lava: the Giga Lurker's venom, the
 * neon of the Sauronyx (green, and orange the Rusted's), the glass a Shogalla melts, and the hot sauce and the wine of the great buildings. None of them
 * makes new sources. Each has a creature that is at home in it, which walks through it as if it were air.
 */
public final class Liquids {
    private Liquids() { }
    private static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, UCDM.MODID);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, UCDM.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);

    /** One liquid: everything the game needs of it, and how it looks from inside (its colour, and how many blocks one sees). */
    public record Liquid(String name, DeferredHolder<FluidType, FluidType> type, Supplier<FlowingFluid> source, Supplier<FlowingFluid> flowing,
                         DeferredBlock<Pool> block, DeferredItem<BucketItem> bucket, int fog, float sight, boolean translucent) {
        public ResourceLocation still() { return ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "block/" + name); }
        public ResourceLocation flow() { return ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "block/" + name + "_flow"); }
    }
    public static final List<Liquid> ALL = new ArrayList<>();

    public static final Liquid VENOM = liquid("venom", "venom_bucket", 0x57A315, 3, true, 10, 1, 7, MapColor.COLOR_LIGHT_GREEN, watery().viscosity(1800),
            GigaLurkerEntity.class::isInstance, PathType.DAMAGE_OTHER, properties -> new Pool(VENOM(), properties, ParticleTypes.ITEM_SLIME, true) {
                @Override protected void touch(Entity entity) { poison(entity, new MobEffectInstance(MobEffects.POISON, 100, 1)); }
            });
    public static final Liquid NEON = liquid("neon_pool", "neon_bucket", 0x00DB1E, 6, true, 5, 1, 7, MapColor.COLOR_LIGHT_GREEN, watery(),
            SauronyxEntity.class::isInstance, PathType.DAMAGE_OTHER, properties -> new Pool(NEON(), properties, new DustParticleOptions(new Vector3f(0.1F, 1, 0.2F), 1), false) {
                @Override protected void touch(Entity entity) { poison(entity, new MobEffectInstance(MonsterUpdate8.THERMOJURASSIC_VENOM, 50, 0)); }
            });
    /** The Rusted's, orange. */
    public static final Liquid RUSTED_NEON = liquid("rusted_neon", "rusted_neon_bucket", 0xFA6A08, 6, true, 5, 1, 7, MapColor.COLOR_ORANGE, watery(),
            SauronyxEntity.class::isInstance, PathType.DAMAGE_OTHER, properties -> new Pool(RUSTED_NEON(), properties, new DustParticleOptions(new Vector3f(1, 0.42F, 0.06F), 1), false) {
                @Override protected void touch(Entity entity) { poison(entity, new MobEffectInstance(MonsterUpdate8.THERMOJURASSIC_VENOM, 50, 0)); }
            });
    public static final Liquid MOLTEN_GLASS = liquid("molten_glass", "molten_glass_bucket", 0xF57A14, 1, false, 30, 2, 13, MapColor.COLOR_ORANGE,
            hot().density(2500).temperature(1700).viscosity(6000).canSwim(false).canDrown(false).supportsBoating(false),
            ShogallaEntity.class::isInstance, PathType.DAMAGE_FIRE, properties -> new Pool(MOLTEN_GLASS(), properties, ParticleTypes.LAVA, false) {
                @Override protected void touch(Entity entity) { entity.lavaHurt(); }
            });
    public static final Liquid PEPPER_SAUCE = liquid("pepper_sauce", "pepper_sauce_bucket", 0xBE1E0C, 1.5F, true, 15, 2, 0, MapColor.COLOR_RED, hot().viscosity(3000),
            PipimentoxEntity.class::isInstance, PathType.DAMAGE_FIRE, properties -> new Pool(PEPPER_SAUCE(), properties, new DustParticleOptions(new Vector3f(0.85F, 0.1F, 0.03F), 1), true) {
                @Override protected void touch(Entity entity) {
                    if (entity instanceof LivingEntity && !entity.fireImmune()) entity.igniteForSeconds(4);
                }
            });
    public static final Liquid WINE = liquid("wine", "wine_bucket", 0x561038, 4, true, 5, 1, 0, MapColor.COLOR_PURPLE, watery(),
            BerinkongEntity.class::isInstance, null, properties -> new Pool(WINE(), properties, new DustParticleOptions(new Vector3f(0.5F, 0.08F, 0.35F), 1), false) {
                @Override protected void touch(Entity entity) {
                    if (!(entity instanceof BerinkongEntity)) poison(entity, new MobEffectInstance(MobEffects.CONFUSION, 200, 0));
                }
            });
    // The blocks are made long after the constants above are set.
    private static FlowingFluid VENOM() { return VENOM.source.get(); }
    private static FlowingFluid NEON() { return NEON.source.get(); }
    private static FlowingFluid RUSTED_NEON() { return RUSTED_NEON.source.get(); }
    private static FlowingFluid MOLTEN_GLASS() { return MOLTEN_GLASS.source.get(); }
    private static FlowingFluid PEPPER_SAUCE() { return PEPPER_SAUCE.source.get(); }
    private static FlowingFluid WINE() { return WINE.source.get(); }

    private static FluidType.Properties watery() {
        return FluidType.Properties.create().fallDistanceModifier(0).canExtinguish(true).supportsBoating(true)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY);
    }
    private static FluidType.Properties hot() {
        return FluidType.Properties.create().fallDistanceModifier(0.5F).motionScale(0.007)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL_LAVA).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA);
    }

    /** {@code delay}: ticks between one step of its flow and the next (water 5, lava 30); {@code loss}: how much lower each block of it is (water 1, lava 2). */
    private static Liquid liquid(String name, String bucketName, int fog, float sight, boolean translucent, int delay, int loss, int light, MapColor color, FluidType.Properties properties,
                                 Predicate<Entity> natives, PathType path, Function<BlockBehaviour.Properties, Pool> pool) {
        DeferredHolder<FluidType, FluidType> type = TYPES.register(name, () -> new Type(properties.descriptionId("block.ucdm." + name).lightLevel(light).pathType(path == null ? PathType.WATER : path)
                .adjacentPathType(null), natives, name.equals("molten_glass")));
        // The game asks a block for its path without saying whose, so it is the creature at home in it that has to be told.
        if (path != null) NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent event) -> {
            if (!(event.getEntity() instanceof Mob mob) || !natives.test(mob)) return;
            mob.setPathfindingMalus(path, 0);
            mob.setPathfindingMalus(path == PathType.DAMAGE_FIRE ? PathType.DANGER_FIRE : PathType.DANGER_OTHER, 0);
        });
        DeferredBlock<Pool> block = BLOCKS.register(name, () -> pool.apply(BlockBehaviour.Properties.of().mapColor(color).replaceable().noCollission().strength(100)
                .pushReaction(PushReaction.DESTROY).noLootTable().liquid().sound(SoundType.EMPTY).lightLevel(state -> light)));
        var fluid = new BaseFlowingFluid.Properties[1];
        DeferredHolder<Fluid, FlowingFluid> source = FLUIDS.register(name, () -> new BaseFlowingFluid.Source(fluid[0]));
        DeferredHolder<Fluid, FlowingFluid> flowing = FLUIDS.register("flowing_" + name, () -> new BaseFlowingFluid.Flowing(fluid[0]));
        DeferredItem<BucketItem> bucket = ITEMS.register(bucketName, () -> new BucketItem(source.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
        fluid[0] = new BaseFlowingFluid.Properties(type, source, flowing).block(block).bucket(bucket).tickRate(delay).levelDecreasePerBlock(loss)
                .slopeFindDistance(loss > 1 ? 2 : 4).explosionResistance(100);
        // Until 0.50 they were blocks with an item of their own.
        ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, name), bucket.getId());
        var liquid = new Liquid(name, type, source::get, flowing::get, block, bucket, fog, sight, translucent);
        ALL.add(liquid);
        return liquid;
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus); FLUIDS.register(bus); BLOCKS.register(bus); ITEMS.register(bus);
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            for (Liquid liquid : ALL) DispenserBlock.registerBehavior(liquid.bucket.get(), DispenseFluidContainer.getInstance());
            // Water makes glass of it again.
            FluidInteractionRegistry.addInteraction(MOLTEN_GLASS.type.get(), new FluidInteractionRegistry.InteractionInformation(NeoForgeMod.WATER_TYPE.value(),
                    state -> (state.isSource() ? Blocks.ORANGE_STAINED_GLASS : Blocks.GLASS).defaultBlockState()));
        }));
    }

    /** Whoever is at home in it walks on its bottom, does not drown and is not carried away; to the others it is water, or lava. */
    private static final class Type extends FluidType {
        private final Predicate<Entity> natives;
        private final boolean thick;
        private Type(Properties properties, Predicate<Entity> natives, boolean thick) { super(properties); this.natives = natives; this.thick = thick; }
        @Override public boolean canSwim(Entity entity) { return !natives.test(entity) && super.canSwim(entity); }
        @Override public boolean canPushEntity(Entity entity) { return !natives.test(entity) && super.canPushEntity(entity); }
        @Override public boolean canDrownIn(LivingEntity entity) { return !natives.test(entity) && super.canDrownIn(entity); }
        @Override public boolean move(FluidState state, LivingEntity entity, Vec3 input, double gravity) {
            if (natives.test(entity)) {
                float ground = entity.onGround() ? entity.level().getBlockState(entity.getBlockPosBelowThatAffectsMyMovement()).getBlock().getFriction() : 1, drag = ground * 0.91F;
                Vec3 moved = entity.handleRelativeFrictionAndCalculateMovement(input, ground);
                entity.setDeltaMovement(moved.x * drag, (moved.y - gravity) * 0.98, moved.z * drag);
                return true;
            }
            if (!thick) return false;
            // As in lava.
            double y = entity.getY();
            entity.moveRelative(0.02F, input);
            entity.move(MoverType.SELF, entity.getDeltaMovement());
            entity.setDeltaMovement(entity.getDeltaMovement().scale(0.5).add(0, -gravity / 4, 0));
            Vec3 now = entity.getDeltaMovement();
            if (entity.horizontalCollision && entity.isFree(now.x, now.y + 0.6 - entity.getY() + y, now.z)) entity.setDeltaMovement(now.x, 0.3, now.z);
            return true;
        }
    }

    /** The liquid in the world. {@link #touch} is what it does to those in it, every tick. */
    public abstract static class Pool extends LiquidBlock {
        private final ParticleOptions drops;
        private final boolean bubbles;
        protected Pool(FlowingFluid fluid, Properties properties, ParticleOptions drops, boolean bubbles) { super(fluid, properties); this.drops = drops; this.bubbles = bubbles; }
        protected abstract void touch(Entity entity);
        /** Once a second, and at once on whoever does not have it yet. */
        protected static void poison(Entity entity, MobEffectInstance effect) {
            if (entity instanceof LivingEntity living && living.canBeAffected(effect) && (!living.hasEffect(effect.getEffect()) || living.tickCount % 20 == 0)) living.addEffect(effect);
        }
        @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            // Where it runs low, the block is touched before the liquid is.
            if (!level.isClientSide && entity.getBoundingBox().minY < pos.getY() + state.getFluidState().getHeight(level, pos)) touch(entity);
        }
        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (!level.getBlockState(pos.above()).isAir()) return;
            double x = pos.getX() + random.nextDouble(), z = pos.getZ() + random.nextDouble(), top = pos.getY() + state.getFluidState().getHeight(level, pos) + 0.02;
            if (random.nextInt(drops == ParticleTypes.LAVA ? 40 : 10) == 0) level.addParticle(drops, x, top, z, 0, 0.05, 0);
            if (light() > 7 || this == PEPPER_SAUCE.block.get()) {
                if (random.nextInt(14) == 0) level.addParticle(ParticleTypes.SMOKE, x, top, z, 0, 0.04, 0);
            }
            if (random.nextInt(300) == 0) {
                SoundEvent sound = light() > 7 ? SoundEvents.LAVA_POP : bubbles ? SoundEvents.BUBBLE_COLUMN_BUBBLE_POP : null;
                if (sound != null) level.playLocalSound(x, top, z, sound, SoundSource.BLOCKS, 0.6F, 0.6F + random.nextFloat() * 0.3F, false);
            }
        }
        private int light() { return fluid.getFluidType().getLightLevel(); }
    }
}
