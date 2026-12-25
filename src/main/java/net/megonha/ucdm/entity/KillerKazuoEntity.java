package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Killer Kazuo: a hulking red ape that comes out of the jungle at night and hunts animals, villagers and players, as every
 * {@link ApeEntity} does; its stun also makes the head spin. Almost four blocks wide, it opens its way through the jungle
 * with its own body: leaves, bamboo and vines give way, never logs nor anything built (leaves placed by hand included).
 * Drops leather, bananas, raw beef and its tendons, of which the strongest gear against giants is made.
 */
public class KillerKazuoEntity extends ApeEntity {
    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "killer_kazuo_biomes"));
    public static final int DIZZY_TICKS = 100;
    private static final ModelPaths PATHS = new ModelPaths("killer_kazuo");

    public KillerKazuoEntity(EntityType<? extends Monster> type, Level level) { super(type, level); xpReward = 25; setPathfindingMalus(PathType.LEAVES, 1); }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.ATTACK_DAMAGE, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.35).add(Attributes.STEP_HEIGHT, 1).add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.5).add(Attributes.ATTACK_KNOCKBACK, 1.2);
    }
    @Override ModelPaths paths() { return PATHS; }
    /** 4.5 blocks tall on its knuckles; bulkier than the Berinkong, its body from end to end is 5% smaller. */
    @Override public float drawnScale() { return 2.333F; }
    /** The victim is slow for a while and, if a player, sees everything turn. */
    @Override void daze(LivingEntity victim) {
        if (victim instanceof Player) victim.addEffect(new MobEffectInstance(MobEffects.CONFUSION, DIZZY_TICKS, 0), this);
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DIZZY_TICKS, 1), this);
    }

    // --- Through the jungle ---
    static boolean undergrowth(BlockState state) {
        if (state.is(BlockTags.LEAVES)) return !state.hasProperty(LeavesBlock.PERSISTENT) || !state.getValue(LeavesBlock.PERSISTENT);
        return state.is(Blocks.BAMBOO) || state.is(Blocks.BAMBOO_SAPLING) || state.is(Blocks.VINE);
    }
    @Override boolean tears(BlockState state) { return undergrowth(state); }
    @Override protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override protected PathFinder createPathFinder(int nodes) {
                nodeEvaluator = new WalkNodeEvaluator() {   // what it can tear apart is not a wall to it; leaves somebody placed are
                    @Override public PathType getPathType(PathfindingContext context, int x, int y, int z) {
                        BlockState state = context.getBlockState(new BlockPos(x, y, z));
                        return undergrowth(state) ? PathType.LEAVES : state.is(BlockTags.LEAVES) ? PathType.BLOCKED : super.getPathType(context, x, y, z);
                    }
                };
                nodeEvaluator.setCanPassDoors(true);
                return new PathFinder(nodeEvaluator, nodes);
            }
        };
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 4 != 0 || !(level() instanceof ServerLevel server) || getTarget() == null && !horizontalCollision && getNavigation().isDone()) return;
        if (action() == ROAR || !EventHooks.canEntityGrief(server, this)) return;
        Vec3 way = getDeltaMovement().multiply(1, 0, 1);
        if (way.lengthSqr() < 0.003) { var next = getNavigation().isDone() ? null : getNavigation().getPath().getNextEntityPos(this); way = next != null ? next.subtract(position()).multiply(1, 0, 1) : getTarget() != null ? getTarget().position().subtract(position()).multiply(1, 0, 1) : getLookAngle().multiply(1, 0, 1); }
        if (way.lengthSqr() < 1e-4) return;
        AABB cut = getBoundingBox().inflate(0.3, 0, 0.3).expandTowards(way.normalize().scale(1.6));
        int broken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(cut.minX, cut.minY + 0.01, cut.minZ), BlockPos.containing(cut.maxX, cut.maxY - 0.01, cut.maxZ))) {
            if (broken >= 48) break;
            if (server.hasChunkAt(pos) && undergrowth(server.getBlockState(pos)) && server.destroyBlock(pos, false, this)) broken++;
        }
        if (broken > 0) playSound(SoundEvents.AZALEA_LEAVES_BREAK, 1.6F, 0.6F);
    }

    /** Jungles at night, under the open sky. */
    public static boolean canSpawn(EntityType<KillerKazuoEntity> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random)
                && (MobSpawnType.isSpawner(reason) || level.canSeeSky(pos) && level.getBiome(pos).is(BIOMES));
    }
    @Override SoundEvent roarSound() { return SoundEvents.POLAR_BEAR_WARNING; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.POLAR_BEAR_AMBIENT; }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.65F; }
    @Override protected float getSoundVolume() { return 1.5F; }
}
