package net.megonha.ucdm.entity;

import java.util.Comparator;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;

/** Short-lived, non-persistent activity tickets keep a pursuing boss from freezing outside player simulation distance. */
public final class BossPursuitActivity {
    private static final TicketType<UUID> TICKET = TicketType.create("ucdm_boss_pursuit", Comparator.comparing(UUID::toString), 40);
    private ServerLevel world;
    private ChunkPos center;
    private UUID owner;
    private long refreshed;

    public void update(Mob boss, LivingEntity target) {
        if (!(boss.level() instanceof ServerLevel level) || !boss.isAlive() || boss.isNoAi()
                || !(target instanceof ServerPlayer) || !BossTargeting.keepsTracking(boss, target)) { clear(); return; }
        ChunkPos next = boss.chunkPosition();
        if (world != level || !next.equals(center) || !boss.getUUID().equals(owner)) {
            clear(); world = level; center = next; owner = boss.getUUID(); refreshed = Long.MIN_VALUE;
        }
        if (refreshed == Long.MIN_VALUE || level.getGameTime() - refreshed >= 10) {
            level.getChunkSource().addRegionTicket(TICKET, center, 2, owner, true);
            refreshed = level.getGameTime();
        }
    }
    public void clear() {
        if (world != null && center != null) world.getChunkSource().removeRegionTicket(TICKET, center, 2, owner, true);
        world = null; center = null; owner = null;
    }
    public boolean isActive() { return center != null; }
    public ChunkPos activeChunk() { return center; }
}
