package net.megonha.ucdm.block;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.NexusDrakeEntity;
import net.megonha.ucdm.network.SupercomputerScreenPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The mind in the Vortex supercomputer. It stores forge energy, needs {@link #BOOT_ENERGY} to boot and burns
 * {@link #UPKEEP} every tick while it is on, shutting down when it runs dry (its progress is kept). Once on it asks the
 * four {@link SupercomputerPuzzles}; a wrong answer costs {@link #WRONG_ANSWER_COST}. When the last one is solved it
 * reveals the trick (it was a prison, and the player was the key), and after {@link #TRANSFORM_TICKS} it becomes
 * Nexus Drake, tearing its room apart and hunting the nearest player.
 */
public class SupercomputerBlockEntity extends BlockEntity {
    public static final int CAPACITY = 1_000_000, MAX_RECEIVE = 50_000, BOOT_ENERGY = 500_000, UPKEEP = 40;
    public static final int REDSTONE_ENERGY = 25_000, WRONG_ANSWER_COST = 20_000, TRANSFORM_TICKS = 140, REVEAL_LINES = 5;
    /** How far the transformation tears the lab apart around the computer, horizontally and upwards. */
    public static final int RUIN_RADIUS = 10, RUIN_HEIGHT = 14;
    private final Battery energy = new Battery();
    private boolean on;
    private int stage, transform = -1;
    private long seed;

    public SupercomputerBlockEntity(BlockPos pos, BlockState state) { super(UCDM.SUPERCOMPUTER_ENTITY.get(), pos, state); }

    /** Energy storage that accepts power from cables and generators but gives none back. */
    public final class Battery extends EnergyStorage {
        Battery() { super(CAPACITY, MAX_RECEIVE, 0); }
        @Override public int receiveEnergy(int amount, boolean simulate) {
            if (transforming()) return 0;
            int received = super.receiveEnergy(amount, simulate);
            if (received > 0 && !simulate) setChanged();
            return received;
        }
        void set(int value) { energy = Math.max(0, Math.min(capacity, value)); setChanged(); }
    }

    public Battery energy() { return energy; }
    public boolean isOn() { return on; }
    public int stage() { return stage; }
    public boolean transforming() { return transform >= 0; }
    public SupercomputerPuzzles.Puzzle puzzle() { return SupercomputerPuzzles.make(stage, seed); }

    /** Charges the computer with up to {@code count} redstone blocks and returns how many it took. */
    public int feedRedstone(int count) {
        int room = (CAPACITY - energy.getEnergyStored()) / REDSTONE_ENERGY, used = Math.max(0, Math.min(count, room));
        energy.set(energy.getEnergyStored() + used * REDSTONE_ENERGY);
        return used;
    }

    public Component energyMessage() {
        return SupercomputerBlock.energyLine(energy.getEnergyStored()).copy().withStyle(on ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY);
    }

    /** A click with an empty hand: boots the computer if it can, or opens its terminal. */
    public void use(ServerPlayer player) {
        if (transforming()) { sendScreen(player, Component.empty()); return; }
        if (!on) {
            if (energy.getEnergyStored() < BOOT_ENERGY) {
                player.displayClientMessage(Component.translatable("supercomputer.ucdm.no_power",
                        String.format("%,d", energy.getEnergyStored()), String.format("%,d", BOOT_ENERGY)).withStyle(ChatFormatting.RED), true);
                return;
            }
            if (seed == 0) seed = level.getRandom().nextLong() | 1;
            energy.set(energy.getEnergyStored() - UPKEEP);
            setOn(true);
            level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 0.6F);
            player.displayClientMessage(Component.translatable("supercomputer.ucdm.booted").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
        sendScreen(player, Component.empty());
    }

    /** An answer typed on the terminal by {@code player}. */
    public void answer(ServerPlayer player, String answer) {
        if (!on || transforming() || player.distanceToSqr(worldPosition.getCenter()) > 64) return;
        if (puzzle().accepts(answer)) {
            if (stage + 1 >= SupercomputerPuzzles.STAGES && !net.megonha.ucdm.entity.BossProgression.mayCall(player, UCDM.NEXUS_DRAKE.get())) return;   // the last lock holds
            stage++;
            setChanged();
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5F, 1.2F);
            if (stage >= SupercomputerPuzzles.STAGES) startTransformation();
            sendScreen(player, Component.translatable("supercomputer.ucdm.granted"));
        } else {
            energy.set(energy.getEnergyStored() - WRONG_ANSWER_COST);
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.5F, 0.5F);
            sendScreen(player, Component.translatable("supercomputer.ucdm.denied", String.format("%,d", WRONG_ANSWER_COST)));
        }
    }

    void sendScreen(ServerPlayer player, Component feedback) {
        boolean reveal = transforming();
        Component prompt = reveal || !on ? Component.empty() : puzzle().prompt();
        PacketDistributor.sendToPlayer(player, new SupercomputerScreenPayload(worldPosition, stage, prompt, feedback, reveal, energy.getEnergyStored()));
    }

    void startTransformation() {
        transform = TRANSFORM_TICKS;
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2.0F, 0.6F);
    }

    void setOn(boolean value) {
        on = value;
        setChanged();
        BlockState state = getBlockState();
        if (state.getValue(SupercomputerBlock.POWERED) != value) level.setBlock(worldPosition, state.setValue(SupercomputerBlock.POWERED, value), Block.UPDATE_ALL);
        BlockState upper = level.getBlockState(worldPosition.above());
        if (upper.is(state.getBlock()) && upper.getValue(SupercomputerBlock.POWERED) != value)
            level.setBlock(worldPosition.above(), upper.setValue(SupercomputerBlock.POWERED, value), Block.UPDATE_ALL);
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel server)) return;
        if (transforming()) { transformationTick(server); return; }
        if (!on) return;
        if (energy.getEnergyStored() < UPKEEP) {
            energy.set(0);
            setOn(false);
            level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 0.6F);
            for (ServerPlayer player : server.getPlayers(p -> p.distanceToSqr(worldPosition.getCenter()) < 32 * 32))
                player.displayClientMessage(Component.translatable("supercomputer.ucdm.shutdown").withStyle(ChatFormatting.RED), true);
            return;
        }
        energy.set(energy.getEnergyStored() - UPKEEP);
    }

    /** The reveal, line by line in the chat of everyone around, while the machine shakes itself loose; then the drake. */
    private void transformationTick(ServerLevel server) {
        int elapsed = TRANSFORM_TICKS - transform, every = TRANSFORM_TICKS / (REVEAL_LINES + 1);
        if (elapsed % every == 0 && elapsed / every < REVEAL_LINES) {
            Component line = Component.translatable("supercomputer.ucdm.reveal." + elapsed / every).withStyle(ChatFormatting.LIGHT_PURPLE);
            for (ServerPlayer player : server.getPlayers(p -> p.distanceToSqr(worldPosition.getCenter()) < 48 * 48))
                player.sendSystemMessage(Component.literal("<NEXUS> ").withStyle(ChatFormatting.DARK_PURPLE).append(line));
        }
        if (elapsed % 10 == 0) {
            var center = worldPosition.getCenter();
            server.sendParticles(ParticleTypes.REVERSE_PORTAL, center.x, center.y + 1, center.z, 40, 0.6, 1.0, 0.6, 0.15);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y + 1, center.z, 20, 0.8, 1.0, 0.8, 0.3);
            level.playSound(null, worldPosition, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1.0F, 0.5F + elapsed / (float) TRANSFORM_TICKS);
        }
        if (--transform <= 0) transform(server);
        else setChanged();
    }

    /** Destroys the room around the computer (never bedrock, never the floor beneath it) and lets Nexus Drake out. */
    public void transform(ServerLevel server) {
        BlockPos origin = worldPosition;
        server.playSound(null, origin, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.0F, 0.7F);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -RUIN_RADIUS; dx <= RUIN_RADIUS; dx++) for (int dz = -RUIN_RADIUS; dz <= RUIN_RADIUS; dz++) for (int dy = 0; dy <= RUIN_HEIGHT; dy++) {
            cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
            BlockState state = server.getBlockState(cursor);
            if (state.isAir() || state.is(Blocks.BEDROCK) || state.getDestroySpeed(server, cursor) < 0 && !state.is(UCDM.SUPERCOMPUTER.get())) continue;
            if (!cursor.equals(origin) && !cursor.equals(origin.above())) server.removeBlockEntity(cursor);   // no chest spills its loot
            server.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int i = 0; i < 8; i++) {
            double x = origin.getX() + 0.5 + (server.random.nextDouble() - 0.5) * RUIN_RADIUS * 1.6, z = origin.getZ() + 0.5 + (server.random.nextDouble() - 0.5) * RUIN_RADIUS * 1.6;
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, origin.getY() + 2 + server.random.nextInt(8), z, 1, 0, 0, 0, 0);
        }
        NexusDrakeEntity drake = UCDM.NEXUS_DRAKE.get().create(server);
        if (drake == null) return;
        drake.moveTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, server.random.nextFloat() * 360, 0);
        net.neoforged.neoforge.event.EventHooks.finalizeMobSpawn(drake, server, server.getCurrentDifficultyAt(origin), MobSpawnType.EVENT, null);
        drake.setPersistenceRequired();
        ServerPlayer nearest = (ServerPlayer) server.getNearestPlayer(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, 64, p -> p instanceof ServerPlayer sp && !sp.isSpectator() && !sp.isCreative());
        if (nearest != null) drake.setTarget(nearest);
        server.addFreshEntity(drake);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putBoolean("On", on);
        tag.putInt("Stage", stage);
        tag.putInt("Transform", transform);
        tag.putLong("Seed", seed);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        energy.set(tag.getInt("Energy"));
        on = tag.getBoolean("On");
        stage = tag.getInt("Stage");
        transform = tag.contains("Transform") ? tag.getInt("Transform") : -1;
        seed = tag.getLong("Seed");
    }
}
