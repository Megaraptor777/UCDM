package net.megonha.ucdm.network;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The bosses this player has defeated (ladder ids): the Crooked Bestiary opens its steps from them. {@code free}: the ladder is off. */
public record BossProgressPayload(List<String> defeated, boolean free) implements CustomPacketPayload {
    public static final Type<BossProgressPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "boss_progress"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BossProgressPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), BossProgressPayload::defeated, ByteBufCodecs.BOOL, BossProgressPayload::free, BossProgressPayload::new);
    @Override public Type<BossProgressPayload> type() { return TYPE; }
}
