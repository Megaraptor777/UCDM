package net.megonha.ucdm.ritual;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.BloodPoolEntity;
import net.megonha.ucdm.entity.ScathraxEntity;
import net.megonha.ucdm.network.ScathraxChallengePromptPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Scathrax's summoning (0.35.0), the Blood Pentagram. The Ritual Dagger cuts its wielder (sneak + use on a floor) and
 * leaves a pool of blood; using it again on the pool draws a pentagram in it. Nine pentagrams in a 3x3 join into one
 * great pentagram. With a lit black candle two blocks north, south, east and west of its middle, an animal or a player
 * killed on it is a sacrifice: whoever killed it is asked, and "yes" turns the pentagram black, melts it into a pool of
 * black blood that climbs the candles and lights them again and, a few seconds later, Scathrax rises out of it wrapped in
 * his wings, opens them and blows the candles out.
 */
public final class BloodPentagram {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    /** 0 a pool of blood, 1 a pentagram drawn in it, 2..10 the nine pieces of the great pentagram (west to east, north to south). */
    public static final IntegerProperty SIGIL = IntegerProperty.create("sigil", 0, 10);
    public static final BooleanProperty BLACK = BooleanProperty.create("black");
    public static final ResourceKey<DamageType> CUT = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "ritual_cut"));
    public static final float CUT_DAMAGE = 4;
    static final String PENDING = "UcdmScathraxChallengeUntil", DIMENSION = "UcdmScathraxChallengeDimension", ALTAR = "UcdmScathraxChallengeAltar";
    /** Ticks from "yes" until the black pentagram melts, and until Scathrax starts rising out of the pool. */
    public static final int BLACKEN_TICKS = 40, RISE_TICKS = 80, POOL_TICKS = RISE_TICKS + 60 + 80;
    /** The blood runs to the candles, climbs them until it lights them again, and burns there until Scathrax opens his wings. */
    private static final int RUN_TICKS = 12, CLIMB_TICKS = 44, LIGHT_TICKS = 68, WINGS_TICKS = RISE_TICKS + 72;
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.6F, 0.02F, 0.05F), 1.2F);
    private static final DustParticleOptions BLACK_BLOOD = new DustParticleOptions(new Vector3f(0.1F, 0.0F, 0.02F), 1.6F);

    public static final DeferredBlock<SigilBlock> SIGIL_BLOCK = BLOCKS.register("blood_sigil", () -> new SigilBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_RED).noCollission().instabreak().noLootTable().sound(SoundType.HONEY_BLOCK).pushReaction(PushReaction.DESTROY)));
    public static final DeferredItem<DaggerItem> DAGGER = ITEMS.register("ritual_dagger", () -> new DaggerItem(new Item.Properties()
            .attributes(SwordItem.createAttributes(Tiers.IRON, 1, -1.8F))));

    private BloodPentagram() { }

    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); }

    // ---------------------------------------------------------------------------------------------- the pentagram

    public static BlockState sigil(int sigil) { return SIGIL_BLOCK.get().defaultBlockState().setValue(SIGIL, sigil); }
    private static int piece(int dx, int dz) { return 2 + (dx + 1) + (dz + 1) * 3; }

    /** The nine pieces of the great pentagram centred on center, still red. */
    public static boolean great(Level level, BlockPos center) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockState state = level.getBlockState(center.offset(dx, 0, dz));
            if (!state.is(SIGIL_BLOCK.get()) || state.getValue(SIGIL) != piece(dx, dz) || state.getValue(BLACK)) return false;
        }
        return true;
    }
    private static final int[][] CANDLES = {{0, -2}, {0, 2}, {2, 0}, {-2, 0}};
    /** A lit black candle two blocks north, south, east and west of the middle. */
    public static boolean candles(Level level, BlockPos center) {
        for (int[] c : CANDLES) {
            BlockState state = level.getBlockState(center.offset(c[0], 0, c[1]));
            if (!state.is(Blocks.BLACK_CANDLE) || !state.getValue(CandleBlock.LIT)) return false;
        }
        return true;
    }
    private static void snuffCandles(ServerLevel level, BlockPos center) {
        for (int[] c : CANDLES) {
            BlockPos pos = center.offset(c[0], 0, c[1]); BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.BLACK_CANDLE) && state.getValue(CandleBlock.LIT)) {
                level.setBlock(pos, state.setValue(CandleBlock.LIT, false), 3);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 4, 0.05, 0.05, 0.05, 0.01);
                level.playSound(null, pos, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 1, 0.8F);
            }
        }
    }

    /** A pentagram just drawn at pos: when it closes a 3x3 of pentagrams, they join into the great one. */
    static boolean join(ServerLevel level, BlockPos pos) {
        for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 1; cz++) {
            BlockPos center = pos.offset(cx, 0, cz); boolean all = true;
            for (int dx = -1; dx <= 1 && all; dx++) for (int dz = -1; dz <= 1 && all; dz++) {
                BlockState state = level.getBlockState(center.offset(dx, 0, dz));
                all = state.is(SIGIL_BLOCK.get()) && state.getValue(SIGIL) == 1;
            }
            if (!all) continue;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) level.setBlock(center.offset(dx, 0, dz), sigil(piece(dx, dz)), 3);
            Vec3 c = Vec3.atBottomCenterOf(center);
            level.sendParticles(BLOOD, c.x, c.y + 0.2, c.z, 80, 1.3, 0.1, 1.3, 0);
            level.sendParticles(ParticleTypes.CRIMSON_SPORE, c.x, c.y + 0.5, c.z, 40, 1.4, 0.4, 1.4, 0);
            level.playSound(null, center, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.BLOCKS, 2, 0.6F);
            level.playSound(null, center, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.2F, 0.5F);
            return true;
        }
        return false;
    }

    public static class SigilBlock extends Block {
        private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 0.5, 16);
        public SigilBlock(Properties properties) {
            super(properties);
            registerDefaultState(stateDefinition.any().setValue(SIGIL, 0).setValue(BLACK, false));
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(SIGIL, BLACK); }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
        @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
        }
        @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
            return direction == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, direction, neighbor, level, pos, neighborPos);
        }
        /** A black pentagram left behind (the server stopped mid-ritual) dries away by itself. */
        @Override protected boolean isRandomlyTicking(BlockState state) { return state.getValue(BLACK); }
        @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) { level.removeBlock(pos, false); }
        @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            int sigil = state.getValue(SIGIL);
            if (sigil < 2) return;
            double x = pos.getX() + random.nextDouble(), z = pos.getZ() + random.nextDouble();
            if (state.getValue(BLACK)) {
                level.addParticle(BLACK_BLOOD, x, pos.getY() + 0.1, z, 0, 0.02, 0);
                if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.SMOKE, x, pos.getY() + 0.1, z, 0, 0.03, 0);
            } else if (random.nextInt(sigil == 6 ? 2 : 5) == 0) level.addParticle(BLOOD, x, pos.getY() + 0.1, z, 0, 0.02, 0);
        }
    }

    public static class DaggerItem extends SwordItem {
        public DaggerItem(Properties properties) { super(Tiers.IRON, properties); }

        @Override public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel(); BlockPos pos = context.getClickedPos(); Player player = context.getPlayer();
            BlockState state = level.getBlockState(pos);
            if (state.is(SIGIL_BLOCK.get())) {
                if (state.getValue(SIGIL) != 0) return InteractionResult.PASS;
                // Draw the pentagram in the pool.
                if (level instanceof ServerLevel server) {
                    server.setBlock(pos, state.setValue(SIGIL, 1), 3);
                    server.sendParticles(BLOOD, pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, 20, 0.3, 0.02, 0.3, 0);
                    server.playSound(null, pos, SoundEvents.BRUSH_SAND, SoundSource.PLAYERS, 1, 0.6F);
                    server.playSound(null, pos, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1, 0.7F);
                    join(server, pos);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (player == null || !player.isSecondaryUseActive() || context.getClickedFace() != Direction.UP) return InteractionResult.PASS;
            BlockPos above = pos.above();
            if (!level.getBlockState(above).canBeReplaced() || !level.getFluidState(above).isEmpty()
                    || !level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP) || player.getCooldowns().isOnCooldown(this)) return InteractionResult.PASS;
            // Cut the hand: the blood pools on the floor.
            if (level instanceof ServerLevel server) {
                server.setBlock(above, sigil(0), 3);
                player.hurt(new DamageSource(server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(CUT)), CUT_DAMAGE);
                player.getCooldowns().addCooldown(this, 20);
                context.getItemInHand().hurtAndBreak(1, player, context.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                server.sendParticles(BLOOD, above.getX() + 0.5, above.getY() + 0.6, above.getZ() + 0.5, 25, 0.2, 0.3, 0.2, 0);
                server.sendParticles(ParticleTypes.DAMAGE_INDICATOR, player.getX(), player.getY(0.6), player.getZ(), 3, 0.2, 0.1, 0.2, 0);
                server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8F, 1.4F);
                server.playSound(null, above, SoundEvents.HONEY_BLOCK_PLACE, SoundSource.PLAYERS, 1, 0.6F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    // ---------------------------------------------------------------------------------------------- the sacrifice

    /** An animal or a player dies on the great pentagram while the four candles burn. */
    public static void sacrifice(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (event.isCanceled() || !(victim.level() instanceof ServerLevel level) || !(victim instanceof Animal || victim instanceof Player)) return;
        BlockPos feet = victim.blockPosition(); BlockState state = level.getBlockState(feet);
        if (!state.is(SIGIL_BLOCK.get()) || state.getValue(SIGIL) < 2) return;
        int part = state.getValue(SIGIL) - 2;
        BlockPos center = feet.offset(1 - part % 3, 0, 1 - part / 3);
        if (!great(level, center) || !candles(level, center)) return;
        ServerPlayer player = event.getSource().getEntity() instanceof ServerPlayer killer && killer != victim ? killer : null;
        if (player == null) {
            double best = 16 * 16;
            for (ServerPlayer candidate : level.players()) {
                double distance = candidate.distanceToSqr(Vec3.atCenterOf(center));
                if (candidate != victim && !candidate.isSpectator() && distance < best) { best = distance; player = candidate; }
            }
        }
        if (player == null || !net.megonha.ucdm.entity.BossProgression.mayCall(player, UCDM.SCATHRAX.get())) return;
        Vec3 c = Vec3.atBottomCenterOf(center);
        level.sendParticles(BLOOD, c.x, c.y + 0.3, c.z, 60, 1.2, 0.2, 1.2, 0);
        for (int[] o : CANDLES) level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.getX() + o[0] + 0.5, center.getY() + 0.7, center.getZ() + o[1] + 0.5, 8, 0.05, 0.2, 0.05, 0.01);
        level.playSound(null, center, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 3, 0.6F);
        openChallenge(player, center);
    }

    public static void openChallenge(ServerPlayer player, BlockPos center) {
        var data = player.getPersistentData();
        data.putLong(PENDING, player.serverLevel().getGameTime() + 6000);
        data.putString(DIMENSION, player.level().dimension().location().toString());
        data.putLong(ALTAR, center.asLong());
        PacketDistributor.sendToPlayer(player, new ScathraxChallengePromptPayload());
    }

    private record Rising(ResourceKey<Level> dimension, BlockPos center, UUID player, int[] ticks, BloodPoolEntity[] pool) { }
    private static final List<Rising> RISING = new ArrayList<>();

    /** Yes turns the pentagram black and starts the rising; no puts the candles out. Returns true when Scathrax is coming. */
    public static boolean answer(ServerPlayer player, boolean accepted) {
        var data = player.getPersistentData();
        if (!data.contains(PENDING)) return false;
        long until = data.getLong(PENDING); String dimension = data.getString(DIMENSION); BlockPos center = BlockPos.of(data.getLong(ALTAR));
        data.remove(PENDING); data.remove(DIMENSION); data.remove(ALTAR);
        ServerLevel level = player.serverLevel();
        if (level.getGameTime() > until || !level.dimension().location().toString().equals(dimension)) return false;
        if (!accepted) { snuffCandles(level, center); return false; }
        if (!net.megonha.ucdm.entity.BossProgression.mayCall(player, UCDM.SCATHRAX.get())) return false;
        if (!great(level, center)) { player.displayClientMessage(Component.translatable("message.ucdm.blood_pentagram.broken").withStyle(ChatFormatting.DARK_RED), true); return false; }
        if (!level.getEntitiesOfClass(ScathraxEntity.class, new AABB(center).inflate(128)).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.ucdm.blood_pentagram.already").withStyle(ChatFormatting.DARK_RED), true); return false;
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos pos = center.offset(dx, 0, dz);
            level.setBlock(pos, level.getBlockState(pos).setValue(BLACK, true), 3);
        }
        snuffCandles(level, center);
        level.playSound(null, center, UCDM.SCATHRAX_PORTAL.get(), SoundSource.HOSTILE, 3, 0.5F);
        level.playSound(null, center, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 3, 0.5F);
        RISING.add(new Rising(level.dimension(), center, player.getUUID(), new int[1], new BloodPoolEntity[1]));
        return true;
    }

    private static void feedCandles(ServerLevel level, BlockPos center, int t) {
        if (t < RUN_TICKS || t > WINGS_TICKS) return;
        boolean lit = false;
        for (int[] o : CANDLES) {
            BlockPos pos = center.offset(o[0], 0, o[1]); BlockState state = level.getBlockState(pos);
            if (!state.is(Blocks.BLACK_CANDLE)) continue;
            double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
            if (t < CLIMB_TICKS) {   // a thread of blood runs along the ground to its foot
                double u = (t - RUN_TICKS) / (double) (CLIMB_TICKS - RUN_TICKS);
                for (int i = 0; i < 3; i++) { double k = 0.5 + 0.5 * Math.max(0, u - i * 0.06); level.sendParticles(BLOOD, center.getX() + 0.5 + o[0] * k, y + 0.06, center.getZ() + 0.5 + o[1] * k, 1, 0.03, 0, 0.03, 0); }
            } else if (t < LIGHT_TICKS) {   // and winds its way up
                double u = (t - CLIMB_TICKS) / (double) (LIGHT_TICKS - CLIMB_TICKS);
                for (int i = 0; i < 4; i++) { double a = t * 0.7 + i * Math.PI / 2; level.sendParticles(BLOOD, x + Math.cos(a) * 0.14, y + 0.45 * u, z + Math.sin(a) * 0.14, 1, 0, 0, 0, 0); }
            } else if (t == LIGHT_TICKS) { level.setBlock(pos, state.setValue(CandleBlock.LIT, true), 3); lit = true; level.sendParticles(BLOOD, x, y + 0.7, z, 14, 0.06, 0.15, 0.06, 0); }
            else if (t < WINGS_TICKS && t % 2 == 0) {   // it burns red, and what burns is drawn into the pool
                Vec3 in = Vec3.atBottomCenterOf(center).subtract(x, y, z).scale(0.07);
                level.sendParticles(BLOOD, x, y + 0.75, z, 1, 0.03, 0.08, 0.03, 0); level.sendParticles(BLACK_BLOOD, x, y + 0.8, z, 0, in.x, 0.05, in.z, 1);
            }
        }
        if (lit) { level.playSound(null, center, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.5F, 0.5F); level.playSound(null, center, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 3, 0.7F); }
        if (t == WINGS_TICKS) {   // the wings blow them all out at once
            snuffCandles(level, center); Vec3 c = Vec3.atBottomCenterOf(center);
            for (int i = 0; i < 24; i++) { double a = Math.PI * i / 12; level.sendParticles(ParticleTypes.CLOUD, c.x + Math.cos(a), c.y + 0.4, c.z + Math.sin(a), 0, Math.cos(a), 0.05, Math.sin(a), 0.6); }
        }
    }

    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || RISING.isEmpty()) return;
        RISING.removeIf(rising -> {
            if (rising.dimension() != level.dimension()) return false;
            int t = ++rising.ticks()[0]; BlockPos center = rising.center(); Vec3 c = Vec3.atBottomCenterOf(center);
            feedCandles(level, center, t);
            if (t < BLACKEN_TICKS) {
                level.sendParticles(BLACK_BLOOD, c.x, c.y + 0.15, c.z, 6, 1.3, 0.05, 1.3, 0);
                if (t % 10 == 0) level.playSound(null, center, SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2, 0.5F);
            } else if (t == BLACKEN_TICKS) {
                // The black pentagram melts back into a pool, now of black blood.
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                    if (level.getBlockState(center.offset(dx, 0, dz)).is(SIGIL_BLOCK.get())) level.removeBlock(center.offset(dx, 0, dz), false);
                var pool = UCDM.BLOOD_POOL.get().create(level);
                if (pool != null) {
                    pool.setup(Direction.UP, 3.2F, POOL_TICKS + 200, false, null); pool.moveTo(c.x, c.y + 0.05, c.z); level.addFreshEntity(pool);
                    rising.pool()[0] = pool;
                }
                level.sendParticles(BLACK_BLOOD, c.x, c.y + 0.3, c.z, 120, 1.6, 0.2, 1.6, 0.02);
                level.playSound(null, center, UCDM.SCATHRAX_PORTAL.get(), SoundSource.HOSTILE, 4, 0.6F);
                level.playSound(null, center, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.HOSTILE, 3, 0.5F);
            } else if (t < RISE_TICKS) {
                level.sendParticles(BLACK_BLOOD, c.x, c.y + 0.2, c.z, 4, 1.5, 0.1, 1.5, 0);
                if (t % 8 == 0) level.playSound(null, center, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 1.5F, 0.5F);
            } else if (t == RISE_TICKS) {
                rise(level, center, level.getServer().getPlayerList().getPlayer(rising.player()));
            } else if (t > POOL_TICKS - 60) {
                // The pool dries away once Scathrax is out.
                BloodPoolEntity pool = rising.pool()[0];
                if (pool == null || pool.isRemoved()) return true;
                pool.shrink(0.95F);
            }
            return t >= POOL_TICKS + 200;
        });
    }

    private static void rise(ServerLevel level, BlockPos center, ServerPlayer player) {
        var boss = UCDM.SCATHRAX.get().create(level); if (boss == null) return;
        Vec3 c = Vec3.atBottomCenterOf(center);
        float yaw = player == null ? 0 : (float) Math.toDegrees(Math.atan2(player.getZ() - c.z, player.getX() - c.x)) - 90;
        boss.moveTo(c.x, c.y, c.z, yaw, 0);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(center), net.minecraft.world.entity.MobSpawnType.EVENT, null);
        LivingEntity target = player != null && player.isAlive() ? player : level.getNearestPlayer(c.x, c.y, c.z, 64, false);
        if (target != null) boss.beginEmergence(target);   // already under the pool when the first player sees him
        level.addFreshEntity(boss);
        level.playSound(null, center, UCDM.SCATHRAX_SUMMON.get(), SoundSource.HOSTILE, 3, 1);
        level.playSound(null, center, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 4, 0.6F);
        for (ServerPlayer near : level.getPlayers(p -> p.distanceToSqr(c) < 64 * 64)) {
            near.connection.send(new ClientboundSetTitlesAnimationPacket(10, 90, 30));
            near.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.scathrax.subtitle").withStyle(ChatFormatting.RED)));
            near.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.scathrax.title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
            near.sendSystemMessage(Component.translatable("message.ucdm.scathrax.chat").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
        }
    }
}
