package net.megonha.ucdm.tech;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a photograph shows: one species id per creature that was in the frame (so two Harkers are listed twice),
 * nearest first, and the in-game day it was taken.
 */
public record Photo(List<String> subjects, int day) {
    public static final Codec<Photo> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.listOf().fieldOf("subjects").forGetter(Photo::subjects),
            Codec.INT.fieldOf("day").forGetter(Photo::day)).apply(instance, Photo::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Photo> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Photo::subjects, ByteBufCodecs.VAR_INT, Photo::day, Photo::new);

    public Photo { subjects = List.copyOf(subjects); }

    /** Species in the picture with how many of each, in the order they first appear. */
    public Map<String, Integer> counts() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String id : subjects) counts.merge(id, 1, Integer::sum);
        return counts;
    }
}
