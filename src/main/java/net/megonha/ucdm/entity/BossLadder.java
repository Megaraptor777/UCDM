package net.megonha.ucdm.entity;

import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import net.megonha.ucdm.UCDM;
import net.minecraft.world.entity.EntityType;

/**
 * The cosmic hierarchy every boss climbs, shared by the server (who may fight whom) and the Crooked Bestiary (which
 * pages are open). A step opens once the player has defeated at least one boss of the step below it; the common bosses
 * are always open. Defeats are the boss advancements ({@code ucdm:bosses/<id>}), so worlds from before the ladder keep
 * their progress. Within each step the bosses go from the weakest to the strongest: health first, base damage second.
 */
public final class BossLadder {
    public enum Step {
        COMMON("common", 0x4E8F3A), PENTAGON("pentagon", 0xB03A2E), PRIMORDIAL("primordial", 0xC9781E), ELDERS("elders", 0x8C6A1E),
        ANOMALIES("anomalies", 0x7A1730), GUARDIANS("guardians", 0x2F7A4A), SENTINELS("sentinels", 0x2B4F7A);
        public final String key; public final int color;
        Step(String key, int color) { this.key = key; this.color = color; }
        public Step previous() { return ordinal() == 0 ? null : values()[ordinal() - 1]; }
    }

    /**
     * One boss of the ladder. {@code type} is null for the bosses that are not in the mod yet: they only get a page in
     * the Bestiary. {@code health} and {@code damage} are the defaults the order is based on.
     */
    public record Boss(String id, Step step, Supplier<? extends EntityType<?>> type, double health, double damage) {
        public boolean inMod() { return type != null; }
    }

    private static Boss boss(String id, Step step, Supplier<? extends EntityType<?>> type, double health, double damage) { return new Boss(id, step, type, health, damage); }
    private static Boss soon(String id, Step step) { return new Boss(id, step, null, Double.MAX_VALUE, Double.MAX_VALUE); }

    /** In ladder order: step by step, and inside a step from the weakest to the strongest (the ones not in the mod last). */
    public static final List<Boss> ALL = List.of(
            boss("rocket_tyrant", Step.COMMON, BossUpdate.ROCKET_TYRANT, 500, 25),
            boss("kakareko", Step.PENTAGON, UCDM.KAKAREKO, 950, 75),
            boss("penasyd", Step.PENTAGON, UCDM.PENASYD, 1000, 80),
            boss("scathrax", Step.PENTAGON, UCDM.SCATHRAX, 1100, 85),
            boss("dryoskel", Step.PENTAGON, UCDM.DRYOSKEL, 1250, 90),
            boss("vankyu", Step.PENTAGON, UCDM.VANKYU, 1350, 95),
            boss("zasworder", Step.PRIMORDIAL, UCDM.ZASWORDER, 2000, 180),
            boss("mothok", Step.ELDERS, UCDM.MOTHOK, 2000, 200),
            boss("lushfiend", Step.ELDERS, UCDM.LUSHFIEND, 2200, 240),
            boss("king_lurker", Step.ELDERS, UCDM.KING_LURKER, 2400, 260),
            boss("xalthurion", Step.ELDERS, UCDM.XALTHURION, 2600, 280),
            boss("lord_golem", Step.ELDERS, UCDM.LORD_GOLEM, 3000, 300),
            boss("saurophaganax", Step.ANOMALIES, UCDM.SAUROPHAGANAX, 3200, 380),
            boss("nexus_drake", Step.ANOMALIES, UCDM.NEXUS_DRAKE, 3600, 360),
            boss("made_in_sauron", Step.ANOMALIES, UCDM.SAURON, 4000, 300),
            boss("sageki_kyiozaki", Step.ANOMALIES, UCDM.SAGEKI, 4200, 400),
            soon("royal_nagatitan", Step.ANOMALIES),
            soon("sauron_z", Step.ANOMALIES),
            boss("aerocolossus", Step.GUARDIANS, UCDM.AEROCOLOSSUS, 5000, 430),
            boss("gaia", Step.GUARDIANS, UCDM.GAIA, 6000, 500),
            boss("pyrotitan", Step.GUARDIANS, UCDM.PYROTITAN, 6500, 550),
            boss("electronite", Step.GUARDIANS, UCDM.ELECTRONITE, 7800, 650),
            boss("monochromatic", Step.GUARDIANS, UCDM.MONOCHROMATIC, 13000, 1100),
            soon("geolichen", Step.GUARDIANS),
            soon("cryoloft", Step.GUARDIANS),
            soon("hydroterastios", Step.GUARDIANS),
            soon("umbranodon", Step.GUARDIANS),
            soon("clorus", Step.SENTINELS),
            soon("thermius_avunsus", Step.SENTINELS),
            soon("dunkler", Step.SENTINELS));

    private BossLadder() { }

    public static List<Boss> of(Step step) { return ALL.stream().filter(boss -> boss.step() == step).toList(); }
    /** The ladder entry of this entity type (a Kakareko clone or dream counts as Kakareko), or null. */
    public static Boss of(EntityType<?> type) {
        for (Boss boss : ALL) if (boss.inMod() && boss.type().get() == type) return boss;
        return null;
    }
    public static Boss byId(String id) {
        for (Boss boss : ALL) if (boss.id().equals(id)) return boss;
        return null;
    }
    /** Whether a player who defeated these bosses (ids) may face the bosses of this step. */
    public static boolean unlocked(Collection<String> defeated, Step step) {
        Step below = step.previous();
        if (below == null) return true;
        for (Boss boss : of(below)) if (defeated.contains(boss.id())) return true;
        return false;
    }
}
