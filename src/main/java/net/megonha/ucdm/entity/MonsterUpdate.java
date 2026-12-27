package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Shared rules of the Monster Update creatures: who counts as prey, life stealing, pack attacks and where they may
 * spawn.
 */
public final class MonsterUpdate {
    private MonsterUpdate() { }

    /** Animals worth hunting: never the vegetable folk (nothing to drink there) nor Harkers, which hunt too. */
    public static boolean isPrey(LivingEntity entity) {
        return entity instanceof Animal && !(entity instanceof RepolhisoEntity) && !(entity instanceof AbacaxitosEntity) && !(entity instanceof HarkerEntity)
                && !(entity instanceof AppleniteEntity) && !(entity instanceof BeterabixEntity) && !(entity instanceof MorangoceratopsEntity) && !(entity instanceof AnkerEntity) && !(entity instanceof StonestakeEntity)
                && !(entity instanceof StegasEntity) && !(entity instanceof UlliemurusEntity);
    }

    /** Machines, plants, stone, ice and bare bones: nothing in them for a Chupacabra to drink. */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> BLOODLESS = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "bloodless"));
    public static boolean hasBlood(LivingEntity entity) { return !entity.getType().is(BLOODLESS); }

    public static final double PACK_RANGE = 24;
    /** The hostile Monster Update creatures, which hunt in packs. */
    public static boolean hunter(LivingEntity entity) {
        return entity instanceof ChupacabraEntity || entity instanceof GrimLurkerEntity || entity instanceof BogarasEntity || entity instanceof JumpyLurkerEntity
                || entity instanceof PancakeEntity || entity instanceof SukitoEntity || entity instanceof ArkarnisEntity || entity instanceof MmEntity
                || entity instanceof TerrasharkEntity || entity instanceof FlighterEntity || entity instanceof KillerKazuoEntity || entity instanceof GigaLurkerEntity
                || entity instanceof SpeedonEntity || entity instanceof SnakarrotEntity || entity instanceof PipimentoxEntity
                || entity instanceof BerinkongEntity || entity instanceof BoongalongEntity || entity instanceof ElementalLurkerEntity
                || entity instanceof MegaloraptorEntity || entity instanceof MoggerEntity
                || entity instanceof SauronyxEntity || entity instanceof ShogallaEntity || entity instanceof TerrachioEntity;
    }
    /** Provoking one hostile creature brings every one of its kind within 24 blocks down on the attacker. */
    public static void pack(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!hunter(victim) || !victim.isAlive() || !(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker == victim
                || attacker.getType() == victim.getType() || !attacker.isAlive()) return;
        if (attacker instanceof net.minecraft.world.entity.player.Player player && (player.isCreative() || player.isSpectator())) return;
        alertPack((net.minecraft.world.entity.Mob) victim, attacker);
    }
    public static void alertPack(net.minecraft.world.entity.Mob provoked, LivingEntity attacker) {
        for (net.minecraft.world.entity.Mob member : provoked.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, provoked.getBoundingBox().inflate(PACK_RANGE),
                m -> m != provoked && (m.getType() == provoked.getType() || m instanceof MegaloraptorEntity && provoked instanceof MegaloraptorEntity) && m.isAlive() && m.getTarget() != attacker))
            member.setTarget(attacker);
    }

    /** The Chupacabra's bite (on whoever has blood) and the Chupacabra Dagger give back half of the damage they actually dealt as health. */
    public static void lifesteal(LivingDamageEvent.Post event) {
        float dealt = event.getNewDamage();
        if (dealt <= 0) return;
        var source = event.getSource();
        if (source.getEntity() instanceof ChupacabraEntity chupacabra && source.getDirectEntity() == chupacabra) {
            chupacabra.drink(event.getEntity(), dealt);
        } else if (source.getEntity() instanceof FlighterEntity flighter && source.getDirectEntity() == flighter) {
            flighter.drink(event.getEntity(), dealt);   // the Chupacabra's winged cousin: a fifth of the damage
        } else if (source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker
                && attacker.getMainHandItem().is(UCDM.CHUPACABRA_DAGGER.get()) && attacker != event.getEntity()) {
            net.megonha.ucdm.item.ChupacabraDaggerItem.drink(attacker, event.getEntity(), dealt);
        }
    }

    public static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        var or = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        event.register(UCDM.REPOLHISO.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, or);
        event.register(UCDM.ABACAXITOS.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Animal::checkAnimalSpawnRules, or);
        event.register(UCDM.CHUPACABRA.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ChupacabraEntity::canSpawn, or);
        event.register(UCDM.HARKER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, HarkerEntity::canSpawn, or);
        event.register(UCDM.GRIM_LURKER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, GrimLurkerEntity::canSpawn, or);
        event.register(UCDM.BOGARAS.get(), SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BogarasEntity::canSpawn, or);
        event.register(UCDM.KOKO_SEKO.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, KokoSekoEntity::canSpawn, or);
        event.register(UCDM.JUMPY_LURKER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, JumpyLurkerEntity::canSpawn, or);
        event.register(UCDM.PANCAKE_MONSTER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, PancakeEntity::canSpawn, or);
        event.register(UCDM.SUKITO.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, SukitoEntity::canSpawn, or);
    }
}
