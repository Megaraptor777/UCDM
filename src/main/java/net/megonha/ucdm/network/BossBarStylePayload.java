package net.megonha.ucdm.network;

import java.util.UUID;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tells the client which themed frame to draw for a boss bar (see {@code client.BossBarStyles}). */
public record BossBarStylePayload(UUID id, String style) implements CustomPacketPayload {
    public static final Type<BossBarStylePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "boss_bar_style"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BossBarStylePayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, BossBarStylePayload::id, ByteBufCodecs.STRING_UTF8, BossBarStylePayload::style, BossBarStylePayload::new);
    @Override public Type<BossBarStylePayload> type() { return TYPE; }

    /** Shows the bar to the player and tags it with the boss's style; the style arrives first so the bar never flashes vanilla. */
    public static void show(ServerPlayer player, ServerBossEvent bar, String style) {
        PacketDistributor.sendToPlayer(player, new BossBarStylePayload(bar.getId(), style));
        bar.addPlayer(player);
    }
}
