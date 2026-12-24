package net.megonha.ucdm.ritual;

import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.BossProgression;
import net.megonha.ucdm.entity.MonochromaticEntity;
import net.megonha.ucdm.network.EnergySpherePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** The paint on a {@link ColorlessStatueBlock} and, once it is whole, the three seconds the stone takes to break. */
public class ColorlessStatueBlockEntity extends BlockEntity {
    public static final int CRACKING = 60;
    /** Where his feet are inside a statue facing north, from its middle (Recursos/monochromatic/estatua.py): he grows from exactly there. */
    private static final double FEET_X = 0.3443, FEET_Z = -0.3373;
    private int painted, cracks;
    private UUID painter;

    public ColorlessStatueBlockEntity(BlockPos pos, BlockState state) { super(Summons.COLORLESS_STATUE_ENTITY.get(), pos, state); }
    /** A bit for each of the seven colours. */
    public int painted() { return painted; }
    public boolean awakening() { return painted == ColorlessStatueBlock.ALL; }
    /** 0 to 1: how far the stone has broken. */
    public float cracking(float partial) { return awakening() ? Math.min(1, (cracks + partial) / CRACKING) : 0; }
    static int crackId(BlockPos pos) { return pos.hashCode() ^ 0x5EC0104; }

    void paint(int colour) { painted |= 1 << colour; sync(); }
    private void sync() { setChanged(); if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL); }

    /** Whether he may come out here for that player; if not, the player is told why. */
    boolean mayAwaken(ServerLevel level, ServerPlayer player) {
        if (!level.getEntitiesOfClass(MonochromaticEntity.class, new AABB(worldPosition).inflate(160)).isEmpty()) { ColorlessStatueBlock.tell(player, "message.ucdm.monochromatic.already", ChatFormatting.YELLOW); return false; }
        if (!BossProgression.mayCall(player, UCDM.MONOCHROMATIC.get())) return false;
        AABB body = UCDM.MONOCHROMATIC.get().getDimensions().makeBoundingBox(feet());
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY, body.minZ), BlockPos.containing(body.maxX, body.maxY, body.maxZ)))
            if (!at.equals(worldPosition) && !level.getBlockState(at).getCollisionShape(level, at).isEmpty()) { ColorlessStatueBlock.tell(player, "message.ucdm.monochromatic.no_room", ChatFormatting.YELLOW); return false; }
        return true;
    }
    private Direction facing() { return getBlockState().getValue(ColorlessStatueBlock.FACING); }
    private Vec3 feet() {
        double x = FEET_X, z = FEET_Z;
        for (int turn = 0; turn < (facing().get2DDataValue() + 2) % 4; turn++) { double old = x; x = -z; z = old; }
        return new Vec3(worldPosition.getX() + 0.5 + x, worldPosition.getY(), worldPosition.getZ() + 0.5 + z);
    }

    void awaken(ServerLevel level, ServerPlayer player) {
        painter = player.getUUID(); cracks = 0;
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(ColorlessStatueBlock.AWAKENING, true));
        level.playSound(null, worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 3, 0.6F);
        sync();
    }
    static void tick(Level level, BlockPos pos, BlockState state, ColorlessStatueBlockEntity statue) {
        if (!statue.awakening()) return;
        statue.cracks++;
        if (!(level instanceof ServerLevel server)) return;
        int stage = statue.cracks * 10 / CRACKING;
        if (statue.cracks % 6 == 0) {   // one more crack, and light through it
            server.destroyBlockProgress(crackId(pos), pos, Math.min(9, stage));
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 10 + stage * 2, 0.3, 0.25, 0.3, 0.05);
            server.sendParticles(ColorlessStatueBlock.dust(stage, 1.2F), pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 10, 0.4, 0.3, 0.4, 0);
            server.playSound(null, pos, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 1 + stage * 0.15F, 1.3F - stage * 0.07F);
            server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 2, 0.6F + stage * 0.08F);
        }
        if (statue.cracks >= CRACKING) statue.release(server);
    }
    /** The stone gives way: it is gone, and he is there, as small as it was and in its pose, growing. */
    MonochromaticEntity release(ServerLevel level) {
        MonochromaticEntity boss = UCDM.MONOCHROMATIC.get().create(level);
        Vec3 feet = feet(); float yaw = ColorlessStatueBlock.gaze(facing()); BlockPos pos = worldPosition;
        ServerPlayer player = painter != null && level.getPlayerByUUID(painter) instanceof ServerPlayer found ? found : null;
        level.levelEvent(2001, pos, Block.getId(Blocks.STONE.defaultBlockState()));
        level.removeBlock(pos, false);
        if (boss == null) return null;
        boss.moveTo(feet.x, feet.y, feet.z, yaw, 0); boss.setYBodyRot(yaw); boss.setYHeadRot(yaw);
        boss.emerge(); level.addFreshEntity(boss);
        if (player != null && player.isAlive()) boss.setTarget(player);
        for (int i = 0; i < ColorlessStatueBlock.DYES.size(); i++) level.sendParticles(ColorlessStatueBlock.dust(i, 1), pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 7, 0.6, 0.5, 0.6, 0.05);
        level.sendParticles(ParticleTypes.FLASH, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
        PacketDistributor.sendToPlayersNear(level, null, feet.x, feet.y, feet.z, 160, new EnergySpherePayload(Vec3.atCenterOf(pos), 7, 0xFFF6D8, 20));
        level.playSound(null, pos, SoundEvents.DECORATED_POT_SHATTER, SoundSource.HOSTILE, 4, 0.5F);
        level.playSound(null, pos, SoundEvents.TOTEM_USE, SoundSource.HOSTILE, 3, 0.7F);
        for (ServerPlayer near : level.players()) if (near.distanceToSqr(feet) < 96 * 96) {
            near.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 30));
            near.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.monochromatic.subtitle").withStyle(ChatFormatting.YELLOW)));
            near.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.monochromatic.title").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD)));
            near.sendSystemMessage(Component.translatable("message.ucdm.monochromatic.chat").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
        }
        return boss;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries); tag.putByte("Painted", (byte) painted); tag.putInt("Cracks", cracks); if (painter != null) tag.putUUID("Painter", painter);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries); int before = painted; painted = tag.getByte("Painted") & ColorlessStatueBlock.ALL; cracks = tag.getInt("Cracks"); painter = tag.hasUUID("Painter") ? tag.getUUID("Painter") : null;
        if (level != null && level.isClientSide && before != painted) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);   // the paint is a tint of the block's own mesh
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) { loadWithComponents(packet.getTag(), registries); }
}
