package net.megonha.ucdm.tech;

/**
 * The five processors a UCDM computer can run on, weakest first. The first three are crafted; the Nexus Processor is
 * torn out of Nexus Drake and Electronite's CPU sits above it. Each tier boots faster and unlocks more of the system:
 * the basic one only runs the notepad, the calculator, the settings and the database; Advanced adds the messages, the
 * GPS and the map; Elite holds more files and points; from the Nexus Processor up, Nexus Drake himself answers as the
 * assistant (whether he likes it or not); Electronite's CPU reaches 50,000 blocks with the GPS and draws less power.
 */
public enum ProcessorTier {
    BASIC(1, "basic", 60, 5, 8, 0, 0),
    ADVANCED(2, "advanced", 40, 8, 16, 16, 10_000),
    ELITE(3, "elite", 20, 12, 24, 32, 10_000),
    NEXUS(4, "nexus", 10, 16, 32, 32, 10_000),
    ELECTRONITE(5, "electronite", 4, 10, 32, 48, 50_000);

    public final int level;
    public final String id;
    /** Ticks the boot screen lasts, the energy it draws (FE/t), how many files and GPS points it keeps, and the GPS reach. */
    public final int bootTicks, upkeep, maxNotes, maxPoints, gpsRange;

    ProcessorTier(int level, String id, int bootTicks, int upkeep, int maxNotes, int maxPoints, int gpsRange) {
        this.level = level; this.id = id; this.bootTicks = bootTicks; this.upkeep = upkeep; this.maxNotes = maxNotes; this.maxPoints = maxPoints; this.gpsRange = gpsRange;
    }
    /** Messages, GPS and map. */
    public boolean network() { return level >= 2; }
    /** Nexus Drake as the assistant. */
    public boolean assistant() { return level >= 4; }
    public static ProcessorTier byLevel(int level) {
        for (ProcessorTier tier : values()) if (tier.level == level) return tier;
        return null;
    }
}
