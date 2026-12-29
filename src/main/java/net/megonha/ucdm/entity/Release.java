package net.megonha.ucdm.entity;

import java.util.Arrays;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The releases of primordial energy: what the power of a creature becomes when it lets it out. A blow of claws, teeth or steel is none of
 * them. Ego, chaos and soul have no users yet, nor has candy.
 */
public enum Release {
    FIRE(Group.EXTREMES, 0xF2662E), ICE(Group.EXTREMES, 0x86DDF7), WATER(Group.EXTREMES, 0x3F8CF0),
    THUNDER(Group.SKY, 0xF5D93B), WIND(Group.SKY, 0xB5E8D5), SOUND(Group.SKY, 0xD78CF0),
    EARTH(Group.LIVING_EARTH, 0xB07A45), PLANT(Group.LIVING_EARTH, 0x58B846), POISON(Group.LIVING_EARTH, 0xA3D11F), METAL(Group.LIVING_EARTH, 0xD9A441),
    LIGHT(Group.ASTRAL, 0xFFF3B0), SHADOW(Group.ASTRAL, 0x8A63C9), GRAVITY(Group.ASTRAL, 0x6A6FE0),
    BLOOD(Group.BODY, 0xC9252B), MEGALO(Group.BODY, 0xFF8A3D), CANDY(Group.BODY, 0xFF8FC7),
    EGO(Group.ESSENCE, 0xE0E0E0), CHAOS(Group.ESSENCE, 0xE0356F), SOUL(Group.ESSENCE, 0x59E0D0);

    /** Families of them: an armour may guard against a whole one. */
    public enum Group {
        EXTREMES, SKY, LIVING_EARTH, ASTRAL, BODY, ESSENCE;
        public List<Release> releases() { return Arrays.stream(Release.values()).filter(release -> release.group == this).toList(); }
    }

    public final Group group;
    public final int color;
    Release(Group group, int color) { this.group = group; this.color = color; }
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    public MutableComponent title() { return Component.translatable("release.ucdm." + id()).withColor(color); }
}
