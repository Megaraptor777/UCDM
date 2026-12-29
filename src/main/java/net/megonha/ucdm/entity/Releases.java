package net.megonha.ucdm.entity;

import static net.megonha.ucdm.entity.Release.*;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/** Which {@link Release} each skill of each creature is made of. What is not here is physical, and only armour helps against it. */
public final class Releases {
    private Releases() { }
    /** A boss that says which skill it is using; 0 is none, and then it only strikes. */
    interface Caster { int cast(); }

    // --- The skills of the bosses, by the number of what they are casting ---
    private static final Map<Class<? extends Caster>, IntFunction<Release>> CASTS = new HashMap<>();
    private static final Map<String, Set<Release>> USERS = new HashMap<>();
    private static void boss(String id, Class<? extends Caster> boss, IntFunction<Release> skills, Release... others) {
        CASTS.put(boss, skills); Set<Release> all = EnumSet.noneOf(Release.class); all.addAll(List.of(others));
        for (int cast = 1; cast < 40; cast++) { Release release = skills.apply(cast); if (release != null) all.add(release); }
        USERS.put(id, all);
    }
    private static void mob(String id, Release... releases) { USERS.put(id, EnumSet.copyOf(List.of(releases))); }
    static {
        boss("rocket_tyrant", RocketTyrantEntity.class, cast -> switch (cast) { case RocketTyrantEntity.BLOWS, RocketTyrantEntity.SNATCH, RocketTyrantEntity.EMERGE -> null; default -> SHADOW; });
        boss("kakareko", KakarekoEntity.class, cast -> switch (cast) { case KakarekoEntity.CHARGE, KakarekoEntity.AMBUSH -> null; default -> SHADOW; });
        boss("penasyd", PenasydEntity.class, cast -> switch (cast) {
            case PenasydEntity.SANDSTORM, PenasydEntity.SAND_WORM, PenasydEntity.FUNNEL, PenasydEntity.STORM -> EARTH;
            case PenasydEntity.SPEARS, PenasydEntity.GOLD_BEAM, PenasydEntity.GREED_WEB, PenasydEntity.LANCE, PenasydEntity.BREATH, PenasydEntity.FOOL, PenasydEntity.RAIN, PenasydEntity.RUNES -> METAL;
            case PenasydEntity.VOICE -> SOUND;
            default -> null;
        });
        boss("vankyu", VankyuEntity.class, cast -> ICE);
        boss("scathrax", ScathraxEntity.class, cast -> cast == ScathraxEntity.GLIDE ? null : BLOOD);
        boss("dryoskel", DryoskelEntity.class, cast -> switch (cast) {
            case DryoskelEntity.JET -> POISON;
            case DryoskelEntity.SWING, DryoskelEntity.SWING_FLY, DryoskelEntity.SWING_KICK, DryoskelEntity.TREE_PULL, DryoskelEntity.TREE_CLUB, DryoskelEntity.TREE_AGAIN, DryoskelEntity.TREE_THROW, DryoskelEntity.AMBUSH -> null;
            default -> PLANT;
        });
        boss("zasworder", ZasworderEntity.class, cast -> METAL);
        boss("mothok", MothokEntity.class, cast -> switch (cast) { case MothokEntity.SPIKES, MothokEntity.THORNS -> EARTH; case MothokEntity.BLOOD -> BLOOD; default -> null; });
        boss("lushfiend", LushfiendEntity.class, cast -> switch (cast) {
            case LushfiendEntity.SWING -> null;
            case LushfiendEntity.VINES, LushfiendEntity.CARPET, LushfiendEntity.ROOTS, LushfiendEntity.GARDEN, LushfiendEntity.BLOOM -> PLANT;
            case LushfiendEntity.SPORES -> POISON;
            default -> EARTH;
        });
        boss("king_lurker", KingLurkerEntity.class, cast -> switch (cast) {
            case KingLurkerEntity.GAMMA -> THUNDER; case KingLurkerEntity.STING -> POISON; case KingLurkerEntity.LEAP -> null; default -> MEGALO;
        });
        boss("xalthurion", XalthurionEntity.class, cast -> switch (cast) {
            case XalthurionEntity.TELEKINESIS, XalthurionEntity.WEIGHT -> GRAVITY; case XalthurionEntity.DISSECT -> null; default -> SHADOW;
        }, POISON, ICE);
        boss("lord_golem", LordGolemEntity.class, cast -> switch (cast) { case LordGolemEntity.LASER -> LIGHT; case LordGolemEntity.ROLL -> null; default -> EARTH; });
        boss("made_in_sauron", MadeInSauronEntity.class, cast -> switch (cast) {
            case MadeInSauronEntity.FLAME, MadeInSauronEntity.FIREBALLS, MadeInSauronEntity.METEORS -> FIRE; case MadeInSauronEntity.THUNDER -> Release.THUNDER;
            case MadeInSauronEntity.PULL, MadeInSauronEntity.PUSH -> GRAVITY; case MadeInSauronEntity.QUAKE -> EARTH; default -> null;
        });
        // Machines: only what they shoot is energy, never their steel nor their explosives.
        boss("nexus_drake", NexusDrakeEntity.class, cast -> cast == NexusDrakeEntity.LASER ? THUNDER : null);
        boss("electronite", ElectroniteEntity.class, cast -> switch (cast) { case ElectroniteEntity.DISCHARGE, ElectroniteEntity.LASER, ElectroniteEntity.TASER -> THUNDER; default -> null; });
        boss("gaia", MaterNaturaGaiaEntity.class, cast -> switch (cast) { case MaterNaturaGaiaEntity.SOLAR -> LIGHT; case MaterNaturaGaiaEntity.FLORAL -> PLANT; default -> null; });
        boss("monochromatic", MonochromaticEntity.class, cast -> switch (cast) { case MonochromaticEntity.BITE, MonochromaticEntity.CROWN, MonochromaticEntity.WHIP -> null; default -> LIGHT; });
        boss("pyrotitan", PyrotitanEntity.class, cast -> switch (cast) { case PyrotitanEntity.PISTON, PyrotitanEntity.CHARGE -> null; case PyrotitanEntity.SEISMIC -> EARTH; default -> FIRE; });
        boss("saurophaganax", SaurophaganaxEntity.class, cast -> cast == SaurophaganaxEntity.MAYFLY ? null : FIRE);
        boss("aerocolossus", AerocolossusEntity.class, cast -> switch (cast) {
            case AerocolossusEntity.STEEL_WINGS, AerocolossusEntity.EYE_BEAM -> LIGHT; case AerocolossusEntity.SCREAM -> SOUND; case AerocolossusEntity.FEATHERS -> METAL;
            case AerocolossusEntity.DRILL, AerocolossusEntity.SNATCH -> null; default -> WIND;
        });
        boss("sageki_kyiozaki", SagekiEntity.class, cast -> switch (cast) { case SagekiEntity.RUSH, SagekiEntity.LEAP -> null; case SagekiEntity.SLASH -> SHADOW; default -> BLOOD; });

        // --- Those that say it themselves, blow by blow, or whose spit is known by itself ---
        mob("nexus_drone", THUNDER); mob("amalgam", BLOOD); mob("megaloraptor", MEGALO); mob("ultravenator", MEGALO);
        mob("fire_lurker", FIRE); mob("boongalong", FIRE); mob("shogalla", FIRE); mob("pipimentox", FIRE);
        mob("ice_lurker", ICE); mob("mogger", ICE); mob("sukito", ICE); mob("turcrab", WATER); mob("speedon", THUNDER); mob("bogaras", THUNDER);
        mob("terrachio", EARTH); mob("ulliemurus", EARTH); mob("arkarnis", SOUND);
        for (String venomous : new String[]{"grim_lurker", "jumpy_lurker", "giga_lurker", "snakarrot", "gigahorn", "megahorn", "sauronyx", "rusted"}) mob(venomous, POISON);
    }
    /** All that creature may use, in order; none if it only bites. */
    public static List<Release> of(EntityType<?> type) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath(); if (id.equals("mater_natura_gaia")) id = "gaia";
        return new ArrayList<>(USERS.getOrDefault(id, Set.of()));
    }

    // --- One blow ---
    /** What a spell or a shot is made of: null if it is not one, empty if there is no energy in it. */
    @Nullable private static java.util.Optional<Release> spell(@Nullable Entity entity) {
        Release release = switch (entity) {
            case null -> null;
            case RocketSpellEntity e -> SHADOW;
            case KakarekoSpellEntity e -> SHADOW;
            case TerrorTornadoEntity e -> SHADOW;
            case GoldSpearEntity e -> METAL;
            case GreedWebEntity e -> METAL;
            case FoolsGoldEntity e -> METAL;
            case GoldRainEntity e -> METAL;
            case GoldenFeatherEntity e -> METAL;
            case SandWaveEntity e -> EARTH;
            case PenasydSpellEntity e -> EARTH;   // what is left of its spells: the mound, the funnel and the storm
            case FrozenShurikenEntity e -> ICE;
            case BloodSpearEntity e -> BLOOD;
            case BloodSpikeEntity e -> BLOOD;
            case BloodPoolEntity e -> BLOOD;
            case BloodTentacleEntity e -> BLOOD;
            case RottenTentacleEntity e -> BLOOD;
            case BoneSpikeEntity e -> BLOOD;
            case ScathraxSpellEntity e -> BLOOD;
            case DryoskelSporesEntity e -> POISON;
            case DryoskelVineEntity e -> PLANT;
            case DryoskelGrowthEntity e -> PLANT;
            case DryoskelSwarmEntity e -> PLANT;
            case DryoskelSpellEntity e -> PLANT;
            case MothokSpikeEntity e -> EARTH;
            case MothokThornEntity e -> EARTH;
            case LushHandEntity e -> EARTH;
            case LushRockEntity e -> EARTH;
            case LushVineEntity e -> PLANT;
            case LushWaveEntity e -> PLANT;
            case LushSporesEntity e -> POISON;
            case LushGrowthEntity e -> e.kind() == LushGrowthEntity.PLATE || e.kind() == LushGrowthEntity.SPIKE ? EARTH : PLANT;
            case KingWorkEntity e -> POISON;
            case XalWorkEntity e -> switch (e.kind()) { case XalWorkEntity.CLOUD -> POISON; case XalWorkEntity.ICE -> ICE; case XalWorkEntity.ROCK, XalWorkEntity.TREE, XalWorkEntity.WEIGHT -> GRAVITY; default -> SHADOW; };
            case GolemBoulderEntity e -> EARTH;
            case IdealSpikeEntity e -> EARTH;
            case MeteorEntity e -> FIRE;
            case SauronFireballEntity e -> FIRE;
            case SaurophaganaxFireballEntity e -> FIRE;
            case ScorchingSunEntity e -> FIRE;
            case PyrotitanProjectileEntity e -> FIRE;
            case ShogallaFireballEntity e -> FIRE;
            case FloralBombEntity e -> PLANT;
            case StellarMeteorEntity e -> LIGHT;
            case LightEchoEntity e -> LIGHT;
            case LightMirrorEntity e -> LIGHT;
            case AerocolossusTornadoEntity e -> WIND;
            case IceCubeEntity e -> ICE;
            case IceBombEntity e -> ICE;
            case MoggerEntity.FrostSnowball e -> ICE;
            case MoggerEntity.IceChunk e -> ICE;
            case MudBallEntity e -> EARTH;
            case PoisonSpitEntity e -> POISON;
            case VenomBallEntity e -> POISON;
            case VenomPoolEntity e -> POISON;
            case NeonSpitEntity e -> POISON;
            default -> null;
        };
        if (release != null) return java.util.Optional.of(release);
        return entity instanceof DryoskelTrunkEntity || entity instanceof ElectroniteOrdnanceEntity || entity instanceof MegahornMissileEntity || entity instanceof StegasSpikeEntity ? java.util.Optional.empty() : null;
    }
    /** What that blow is made of; {@code turn} is the entity whose turn it was when it landed. */
    @Nullable static Release of(DamageSource source, @Nullable Entity turn) {
        if (source.is(net.neoforged.neoforge.common.NeoForgeMod.POISON_DAMAGE)) return POISON;
        Entity striker = source.getEntity(), direct = source.getDirectEntity();
        var made = direct == striker ? null : spell(direct);
        if (made == null && striker != null && turn != striker) made = spell(turn);   // many strike in the name of who cast them
        if (made != null) return made.orElse(null);
        if (striker instanceof Caster caster) { int cast = caster.cast(); if (cast != 0) { Release release = CASTS.get(caster.getClass()) == null ? null : CASTS.get(caster.getClass()).apply(cast); if (release != null) return release; } }
        return EnergyBeams.isBeam(source) && striker != null && BuiltInRegistries.ENTITY_TYPE.getKey(striker.getType()).getNamespace().equals(net.megonha.ucdm.UCDM.MODID) ? THUNDER : null;
    }
}
