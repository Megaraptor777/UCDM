package net.megonha.ucdm.entity;

import net.minecraft.world.entity.Entity;

/** Boss families. Bosses of the same family never pick each other as targets unless one provoked the other. */
public enum BossCategory {
    SENTINEL_DEFENDERS, ELEMENTAL_GUARDIANS, ANOMALIES, ELDERS, PRIMORDIAL_DEMONS, PENTAGON_DEMONS, COMMON_BOSSES;

    public static BossCategory of(Entity entity) {
        if (entity instanceof MaterNaturaGaiaEntity || entity instanceof MonochromaticEntity || entity instanceof ElectroniteEntity
                || entity instanceof PyrotitanEntity || entity instanceof AerocolossusEntity) return ELEMENTAL_GUARDIANS;
        if (entity instanceof MadeInSauronEntity || entity instanceof NexusDrakeEntity || entity instanceof SaurophaganaxEntity || entity instanceof SagekiEntity) return ANOMALIES;
        if (entity instanceof ZasworderEntity) return PRIMORDIAL_DEMONS;
        if (entity instanceof MothokEntity || entity instanceof LushfiendEntity || entity instanceof KingLurkerEntity
                || entity instanceof XalthurionEntity || entity instanceof LordGolemEntity) return ELDERS;
        if (entity instanceof KakarekoEntity || entity instanceof PenasydEntity || entity instanceof VankyuEntity || entity instanceof ScathraxEntity
                || entity instanceof DryoskelEntity) return PENTAGON_DEMONS;
        if (entity instanceof RocketTyrantEntity) return COMMON_BOSSES;
        return null;
    }

    public static boolean sameFamily(Entity first, Entity second) {
        BossCategory category = of(first); return category != null && category == of(second);
    }
}
