package net.megonha.ucdm.tech;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.BossUpdate;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Every mob of the mod, as catalogued by the UCDM Foundation database: the ten creatures of the Field Guide, the
 * thirteen bosses (weakest to strongest) and Nexus Drake's drones. {@code related} are the pages each one links to
 * (similar monsters, rivals, family); {@code danger} goes from 0 (harmless) to 10.
 */
public final class Specimens {
    public enum Kind { CREATURE, BOSS, MINION }
    public record Specimen(String id, Supplier<? extends EntityType<? extends LivingEntity>> type, Kind kind, String family, int danger,
                           Supplier<? extends Item> icon, List<Supplier<? extends Item>> drops, List<String> related) {
        public EntityType<?> entityType() { return type.get(); }
        /** Position in the database, from 1. */
        public int number() { return ALL.indexOf(this) + 1; }
    }

    private static Specimen creature(String id, Supplier<? extends EntityType<? extends LivingEntity>> type, String disposition, int danger,
                                     Supplier<? extends Item> egg, List<Supplier<? extends Item>> drops, String... related) {
        return new Specimen(id, type, Kind.CREATURE, disposition, danger, egg, drops, List.of(related));
    }
    private static Specimen boss(String id, Supplier<? extends EntityType<? extends LivingEntity>> type, String family, int danger,
                                 Supplier<? extends Item> egg, List<Supplier<? extends Item>> drops, String... related) {
        return new Specimen(id, type, Kind.BOSS, family, danger, egg, drops, List.of(related));
    }

    public static final List<Specimen> ALL = List.of(
            creature("repolhiso", UCDM.REPOLHISO, "peaceful", 0, UCDM.REPOLHISO_EGG, List.of(UCDM.CABBAGE), "koko_seko", "abacaxitos"),
            creature("koko_seko", UCDM.KOKO_SEKO, "peaceful", 0, UCDM.KOKO_SEKO_EGG, List.of(UCDM.FERTILIZER), "repolhiso", "abacaxitos"),
            creature("applenite", net.megonha.ucdm.entity.MonsterUpdate4.APPLENITE, "peaceful", 0, net.megonha.ucdm.entity.MonsterUpdate4.APPLENITE_EGG, List.of(() -> Items.APPLE), "beterabix", "repolhiso", "abacaxitos"),
            creature("beterabix", net.megonha.ucdm.entity.MonsterUpdate4.BETERABIX, "neutral", 1, net.megonha.ucdm.entity.MonsterUpdate4.BETERABIX_EGG, List.of(() -> Items.BEETROOT), "applenite", "repolhiso", "abacaxitos"),
            creature("abacaxitos", UCDM.ABACAXITOS, "neutral", 2, UCDM.ABACAXITOS_EGG, List.of(UCDM.PINEAPPLE), "repolhiso", "koko_seko", "sukito"),
            creature("sukito", UCDM.SUKITO, "hostile", 2, UCDM.SUKITO_EGG, List.of(UCDM.ORANGE, UCDM.ORANGE_JUICE, () -> Items.SUGAR, () -> Items.ICE),
                    "abacaxitos", "pancake", "vankyu"),
            creature("jumpy_lurker", UCDM.JUMPY_LURKER, "hostile", 3, UCDM.JUMPY_LURKER_EGG, List.of(() -> Items.STRING, () -> Items.LEATHER, () -> Items.ROTTEN_FLESH, UCDM.JUMPY_LURKER_TENDON),
                    "grim_lurker", "harker"),
            creature("chupacabra", UCDM.CHUPACABRA, "hostile", 3, UCDM.CHUPACABRA_EGG, List.of(() -> Items.ROTTEN_FLESH, () -> Items.BONE, UCDM.CHUPACABRA_FANG),
                    "scathrax", "harker", "mothok"),
            creature("arvoris", net.megonha.ucdm.entity.MonsterUpdate3.ARVORIS, "hostile", 3, net.megonha.ucdm.entity.MonsterUpdate3.ARVORIS_EGG, List.of(() -> Items.ROTTEN_FLESH, () -> Items.BONE, () -> Items.OAK_SAPLING),
                    "arkarnis", "harker", "dryoskel"),
            creature("mm", net.megonha.ucdm.entity.MonsterUpdate3.MM, "hostile", 3, net.megonha.ucdm.entity.MonsterUpdate3.MM_EGG, List.of(() -> Items.SUGAR, net.megonha.ucdm.entity.MonsterUpdate3.CHEWING_GUM, () -> Items.HONEY_BOTTLE), "pancake", "sukito", "abacaxitos"),
            creature("pancake", UCDM.PANCAKE_MONSTER, "hostile", 3, UCDM.PANCAKE_EGG, List.of(UCDM.PANCAKE, () -> Items.SUGAR), "sukito", "abacaxitos"),
            creature("terrashark", net.megonha.ucdm.entity.MonsterUpdate3.TERRASHARK, "hostile", 3, net.megonha.ucdm.entity.MonsterUpdate3.TERRASHARK_EGG, List.of(UCDM.DIAMOND_FRAGMENT, () -> Items.COD, () -> Items.SALMON, () -> Items.DIAMOND),
                    "bogaras", "bananosaurus"),
            creature("speedon", net.megonha.ucdm.entity.MonsterUpdate4.SPEEDON, "hostile", 3, net.megonha.ucdm.entity.MonsterUpdate4.SPEEDON_EGG, List.of(UCDM.SPEEDON_PLUME, () -> Items.GLOWSTONE_DUST, () -> Items.BONE, net.megonha.ucdm.material.Materials.LIGHTNING_SHARD),
                    "bogaras", "electronite", "terrashark"),
            creature("harker", UCDM.HARKER, "hostile", 4, UCDM.HARKER_EGG, List.of(UCDM.ALPHA_FANG, () -> Items.BONE, () -> Items.LEATHER, () -> Items.ROTTEN_FLESH),
                    "chupacabra", "jumpy_lurker", "grim_lurker"),
            creature("flighter", net.megonha.ucdm.entity.MonsterUpdate3.FLIGHTER, "hostile", 4, net.megonha.ucdm.entity.MonsterUpdate3.FLIGHTER_EGG, List.of(() -> Items.ROTTEN_FLESH, () -> Items.BONE, net.megonha.ucdm.entity.MonsterUpdate3.WING_FRAGMENT),
                    "chupacabra", "nexus_drone"),
            creature("snakarrot", net.megonha.ucdm.entity.MonsterUpdate5.SNAKARROT, "hostile", 4, net.megonha.ucdm.entity.MonsterUpdate5.SNAKARROT_EGG, List.of(UCDM.SNAKARROT_GREENS, () -> Items.CARROT),
                    "pipimentox", "morangoceratops", "beterabix"),
            creature("bananosaurus", net.megonha.ucdm.entity.MonsterUpdate3.BANANOSAURUS, "neutral", 4, net.megonha.ucdm.entity.MonsterUpdate3.BANANOSAURUS_EGG, List.of(net.megonha.ucdm.entity.MonsterUpdate3.BANANA, net.megonha.ucdm.entity.MonsterUpdate3.BANANA_SAPLING_ITEM, UCDM.SAIL_SPINE),
                    "terrashark", "abacaxitos", "bogaras"),
            creature("killer_kazuo", net.megonha.ucdm.entity.MonsterUpdate4.KILLER_KAZUO, "hostile", 4, net.megonha.ucdm.entity.MonsterUpdate4.KILLER_KAZUO_EGG, List.of(() -> Items.LEATHER, net.megonha.ucdm.entity.MonsterUpdate3.BANANA, () -> Items.BEEF, net.megonha.ucdm.entity.MonsterUpdate4.KAZUO_TENDON),
                    "bananosaurus", "chupacabra", "mothok"),
            creature("morangoceratops", net.megonha.ucdm.entity.MonsterUpdate5.MORANGOCERATOPS, "neutral", 4, net.megonha.ucdm.entity.MonsterUpdate5.MORANGOCERATOPS_EGG, List.of(net.megonha.ucdm.entity.MonsterUpdate5.STRAWBERRY),
                    "bananosaurus", "pipimentox", "snakarrot"),
            creature("pipimentox", net.megonha.ucdm.entity.MonsterUpdate5.PIPIMENTOX, "hostile", 4, net.megonha.ucdm.entity.MonsterUpdate5.PIPIMENTOX_EGG, List.of(net.megonha.ucdm.entity.MonsterUpdate5.PEPPER),
                    "snakarrot", "morangoceratops", "killer_kazuo"),
            creature("anker", net.megonha.ucdm.entity.MonsterUpdate6.ANKER, "neutral", 5, net.megonha.ucdm.entity.MonsterUpdate6.ANKER_EGG, List.of(() -> Items.BEEF, () -> Items.BONE, net.megonha.ucdm.entity.MonsterUpdate6.CLUB_FRAGMENT),
                    "stonestake", "bananosaurus", "morangoceratops"),
            creature("stonestake", net.megonha.ucdm.entity.MonsterUpdate6.STONESTAKE, "hostile", 5, net.megonha.ucdm.entity.MonsterUpdate6.STONESTAKE_EGG, List.of(() -> Items.COBBLESTONE, () -> Items.BONE, net.megonha.ucdm.entity.MonsterUpdate6.HORN_SHARD),
                    "anker", "morangoceratops", "arkarnis"),
            creature("bogaras", UCDM.BOGARAS, "hostile", 5, UCDM.BOGARAS_EGG, List.of(() -> Items.COD, () -> Items.KELP, UCDM.BOGARAS_SCALE, net.megonha.ucdm.item.FlippersItem.MEMBRANE),
                    "electronite", "lushfiend", "sukito"),
            creature("arkarnis", net.megonha.ucdm.entity.MonsterUpdate3.ARKARNIS, "hostile", 5, net.megonha.ucdm.entity.MonsterUpdate3.ARKARNIS_EGG, List.of(() -> Items.ROTTEN_FLESH, () -> Items.BONE, net.megonha.ucdm.entity.MonsterUpdate3.ARKARNIS_HIDE),
                    "arvoris", "grim_lurker", "scathrax"),
            creature("grim_lurker", UCDM.GRIM_LURKER, "hostile", 5, UCDM.GRIM_LURKER_EGG, List.of(() -> Items.STRING, () -> Items.LEATHER, () -> Items.ROTTEN_FLESH, net.megonha.ucdm.entity.MonsterUpdate3.LURKER_HIDE),
                    "jumpy_lurker", "harker", "dryoskel"),
            creature("mogger", net.megonha.ucdm.entity.MonsterUpdate7.MOGGER, "hostile", 2, net.megonha.ucdm.entity.MonsterUpdate7.MOGGER_EGG, List.of(() -> Items.ICE, () -> Items.SNOWBALL, net.megonha.ucdm.entity.MonsterUpdate7.ICE_DUST),
                    "ice_lurker", "vankyu"),
            creature("megaloraptor", net.megonha.ucdm.entity.MonsterUpdate7.MEGALORAPTOR, "hostile", 3, net.megonha.ucdm.entity.MonsterUpdate7.MEGALORAPTOR_EGG, List.of(() -> Items.BEEF, () -> Items.BONE, net.megonha.ucdm.material.Materials.MEGANIUM),
                    "ultravenator", "speedon", "stonestake"),
            creature("ultravenator", net.megonha.ucdm.entity.MonsterUpdate7.ULTRAVENATOR, "hostile", 5, net.megonha.ucdm.entity.MonsterUpdate7.ULTRAVENATOR_EGG, List.of(() -> Items.BEEF, () -> Items.BONE, net.megonha.ucdm.material.Materials.MEGANIUM),
                    "megaloraptor", "speedon", "sauronyx"),
            creature("boongalong", net.megonha.ucdm.entity.MonsterUpdate7.BOONGALONG, "hostile", 3, net.megonha.ucdm.entity.MonsterUpdate7.BOONGALONG_EGG, List.of(() -> Items.FIRE_CHARGE, net.megonha.ucdm.entity.MonsterUpdate7.BOONGALONG_SCALE),
                    "fire_lurker", "pipimentox"),
            creature("berinkong", net.megonha.ucdm.entity.MonsterUpdate7.BERINKONG, "hostile", 4, net.megonha.ucdm.entity.MonsterUpdate7.BERINKONG_EGG, List.of(() -> Items.LEATHER, net.megonha.ucdm.entity.MonsterUpdate3.BANANA, () -> Items.BEEF, net.megonha.ucdm.entity.MonsterUpdate7.PURPLE_YEAST),
                    "killer_kazuo", "bananosaurus"),
            creature("fire_lurker", net.megonha.ucdm.entity.MonsterUpdate7.FIRE_LURKER, "hostile", 5, net.megonha.ucdm.entity.MonsterUpdate7.FIRE_LURKER_EGG, List.of(() -> Items.LEATHER, () -> Items.BLAZE_POWDER, () -> Items.COOKED_BEEF),
                    "grim_lurker", "ice_lurker", "boongalong"),
            creature("ice_lurker", net.megonha.ucdm.entity.MonsterUpdate7.ICE_LURKER, "hostile", 5, net.megonha.ucdm.entity.MonsterUpdate7.ICE_LURKER_EGG, List.of(() -> Items.ICE, () -> Items.SNOWBALL, net.megonha.ucdm.entity.MonsterUpdate7.FROZEN_SCALE),
                    "grim_lurker", "fire_lurker", "mogger"),
            creature("stegas", net.megonha.ucdm.entity.MonsterUpdate8.STEGAS, "neutral", 5, net.megonha.ucdm.entity.MonsterUpdate8.STEGAS_EGG, List.of(net.megonha.ucdm.entity.MonsterUpdate8.STEGAS_MEAT, () -> Items.BONE, net.megonha.ucdm.entity.MonsterUpdate8.STEGAS_PLATE_FRAGMENT),
                    "anker", "ulliemurus", "stonestake"),
            creature("sauronyx", net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX, "hostile", 5, net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX_EGG, List.of(net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX_SCALE_ITEM, net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX_TOOTH, () -> Items.BONE, () -> Items.BEEF),
                    "rusted", "megaloraptor", "made_in_sauron"),
            creature("rusted", net.megonha.ucdm.entity.MonsterUpdate8.RUSTED, "hostile", 5, net.megonha.ucdm.entity.MonsterUpdate8.RUSTED_EGG, List.of(net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX_SCALE_ITEM, net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX_TOOTH, () -> Items.BONE, () -> Items.BEEF),
                    "sauronyx", "arkarnis", "made_in_sauron"),
            creature("shogalla", net.megonha.ucdm.entity.MonsterUpdate8.SHOGALLA, "hostile", 6, net.megonha.ucdm.entity.MonsterUpdate8.SHOGALLA_EGG, List.of(net.megonha.ucdm.entity.MonsterUpdate8.SHOGALLA_SCALE_ITEM, net.megonha.ucdm.entity.MonsterUpdate8.FIRE_GLAND, net.megonha.ucdm.entity.MonsterUpdate8.SHOGALLA_STEAK, () -> Items.MAGMA_BLOCK, () -> Items.OBSIDIAN),
                    "giga_lurker", "saurophaganax", "pyrotitan"),
            creature("ulliemurus", net.megonha.ucdm.entity.MonsterUpdate8.ULLIEMURUS, "neutral", 6, net.megonha.ucdm.entity.MonsterUpdate8.ULLIEMURUS_EGG, List.of(net.megonha.ucdm.entity.MonsterUpdate8.ULLIEMURUS_SCALE_ITEM, net.megonha.ucdm.entity.MonsterUpdate8.ULLIEMURUS_MEAT, () -> Items.BONE),
                    "bananosaurus", "stegas", "shogalla"),
            creature("lushzard", net.megonha.ucdm.entity.MonsterUpdate11.LUSHZARD, "neutral", 1, net.megonha.ucdm.entity.MonsterUpdate11.LUSHZARD_EGG, List.of(() -> Items.MOSS_BLOCK, () -> Items.BEEF, () -> Items.COBBLED_DEEPSLATE),
                    "lushfiend", "tattletoad", "dryoskel"),
            creature("gigahorn", net.megonha.ucdm.entity.MonsterUpdate11.GIGAHORN, "neutral", 3, net.megonha.ucdm.entity.MonsterUpdate11.GIGAHORN_EGG, List.of(net.megonha.ucdm.entity.MonsterUpdate11.PURPLE_CHITIN, net.megonha.ucdm.entity.MonsterUpdate11.GIGAHORN_HORN, () -> Items.BONE),
                    "megahorn", "king_lurker", "turcrab"),
            creature("tattletoad", net.megonha.ucdm.entity.MonsterUpdate11.TATTLETOAD, "neutral", 3, net.megonha.ucdm.entity.MonsterUpdate11.TATTLETOAD_EGG, List.of(() -> Items.SUGAR_CANE, () -> Items.LILY_PAD, () -> Items.SLIME_BALL),
                    "turcrab", "lushzard", "terrachio"),
            creature("turcrab", net.megonha.ucdm.entity.MonsterUpdate11.TURCRAB, "neutral", 4, net.megonha.ucdm.entity.MonsterUpdate11.TURCRAB_EGG, List.of(net.megonha.ucdm.entity.MonsterUpdate11.TURCRAB_CARAPACE, net.megonha.ucdm.entity.MonsterUpdate11.TURCRAB_MEAT, () -> Items.SEAGRASS, () -> Items.SEA_PICKLE),
                    "tattletoad", "bogaras", "terrashark"),
            creature("terrachio", net.megonha.ucdm.entity.MonsterUpdate11.TERRACHIO, "hostile", 4, net.megonha.ucdm.entity.MonsterUpdate11.TERRACHIO_EGG, List.of(() -> Items.CLAY_BALL, () -> Items.DIRT, () -> Items.IRON_INGOT),
                    "lord_golem", "stonestake", "tattletoad"),
            creature("giga_lurker", net.megonha.ucdm.entity.MonsterUpdate4.GIGA_LURKER, "hostile", 6, net.megonha.ucdm.entity.MonsterUpdate4.GIGA_LURKER_EGG, List.of(net.megonha.ucdm.entity.MonsterUpdate3.LURKER_HIDE, net.megonha.ucdm.entity.MonsterUpdate4.VENOM_GLAND, net.megonha.ucdm.entity.MonsterUpdate4.GIGA_LURKER_HORN, () -> Items.STRING, () -> Items.LEATHER, () -> Items.ROTTEN_FLESH),
                    "grim_lurker", "king_lurker", "jumpy_lurker"),
            boss("kakareko", UCDM.KAKAREKO, "pentagon_demons", 6, UCDM.KAKAREKO_EGG, List.of(UCDM.KAKAREKO_TOTEM), "penasyd", "scathrax", "vankyu", "dryoskel"),
            boss("penasyd", UCDM.PENASYD, "pentagon_demons", 6, UCDM.PENASYD_EGG, List.of(UCDM.PENASYD_TOTEM), "kakareko", "zasworder", "scathrax", "vankyu"),
            boss("scathrax", UCDM.SCATHRAX, "pentagon_demons", 6, UCDM.SCATHRAX_EGG, List.of(UCDM.SCATHRAX_TOTEM), "chupacabra", "mothok", "kakareko", "dryoskel"),
            boss("dryoskel", UCDM.DRYOSKEL, "pentagon_demons", 6, UCDM.DRYOSKEL_EGG, List.of(UCDM.DRYOSKEL_TOTEM), "lushfiend", "gaia", "grim_lurker", "kakareko"),
            boss("vankyu", UCDM.VANKYU, "pentagon_demons", 7, UCDM.VANKYU_EGG, List.of(UCDM.COLD_FIRE_TOTEM), "made_in_sauron", "sukito", "penasyd", "kakareko"),
            boss("zasworder", UCDM.ZASWORDER, "primordial_demons", 7, UCDM.ZASWORDER_EGG, List.of(UCDM.RUST_GEM), "made_in_sauron", "penasyd", "mothok"),
            boss("mothok", UCDM.MOTHOK, "elders", 7, UCDM.MOTHOK_EGG, List.of(UCDM.MOTHOK_HEART), "lushfiend", "scathrax", "zasworder"),
            boss("lushfiend", UCDM.LUSHFIEND, "elders", 7, UCDM.LUSHFIEND_EGG, List.of(UCDM.LUSHFIEND_FLOWER), "mothok", "gaia", "dryoskel", "bogaras"),
            boss("lord_golem", UCDM.LORD_GOLEM, "elders", 9, UCDM.LORD_GOLEM_EGG, List.of(UCDM.IDEAL_CORE), "xalthurion", "king_lurker", "electronite", "bogaras"),
            boss("xalthurion", UCDM.XALTHURION, "elders", 8, UCDM.XALTHURION_EGG, List.of(UCDM.XALTHURION_HORN), "king_lurker", "kakareko", "zasworder", "scathrax"),
            boss("king_lurker", UCDM.KING_LURKER, "elders", 8, UCDM.KING_LURKER_EGG, List.of(UCDM.KING_LURKER_CROWN), "megahorn", "grim_lurker", "jumpy_lurker", "dryoskel"),
            boss("nexus_drake", UCDM.NEXUS_DRAKE, "anomalies", 8, UCDM.NEXUS_DRAKE_EGG,
                    List.of(TechContent.NEXUS_PROCESSOR, () -> Items.IRON_BLOCK, () -> Items.REDSTONE_BLOCK, () -> Items.AMETHYST_SHARD, () -> Items.NETHERITE_SCRAP),
                    "nexus_drone", "electronite", "made_in_sauron"),
            boss("saurophaganax", UCDM.SAUROPHAGANAX, "anomalies", 9, UCDM.SAUROPHAGANAX_EGG, List.of(UCDM.SCORCHING_HEART, () -> Items.MAGMA_BLOCK, () -> Items.BLAZE_ROD, () -> Items.BONE_BLOCK),
                    "made_in_sauron", "nexus_drake", "lord_golem"),
            boss("made_in_sauron", UCDM.SAURON, "anomalies", 8, UCDM.SAURON_SPAWN_EGG, List.of(UCDM.SAURON_EYE, UCDM.SAURON_SCALE),
                    "nexus_drake", "zasworder", "vankyu"),
            boss("sageki_kyiozaki", UCDM.SAGEKI, "anomalies", 10, UCDM.SAGEKI_EGG,
                    List.of(UCDM.CHUPACABRA_FANG, () -> Items.BONE_BLOCK, () -> Items.NETHERITE_SCRAP, () -> Items.ROTTEN_FLESH),
                    "chupacabra", "amalgam", "scathrax", "made_in_sauron"),
            boss("gaia", UCDM.GAIA, "elemental_guardians", 9, UCDM.GAIA_EGG, List.of(UCDM.GAIA_GEM), "monochromatic", "electronite", "lushfiend", "dryoskel"),
            boss("electronite", UCDM.ELECTRONITE, "elemental_guardians", 9, UCDM.ELECTRONITE_EGG, List.of(UCDM.ELECTRONITE_CPU),
                    "gaia", "monochromatic", "nexus_drake", "bogaras"),
            boss("rocket_tyrant", BossUpdate.ROCKET_TYRANT, "outsiders", 5, BossUpdate.ROCKET_TYRANT_EGG,
                    List.of(BossUpdate.SEAL_FRAGMENT, TechContent.ULTRACARBON_BLUEPRINT, net.megonha.ucdm.material.Materials.CARBON_DUST, () -> Items.OBSIDIAN),
                    "dryoskel", "king_lurker", "xalthurion"),
            boss("pyrotitan", UCDM.PYROTITAN, "elemental_guardians", 10, UCDM.PYROTITAN_EGG,
                    List.of(UCDM.CHAOTIC_ORB, () -> Items.MAGMA_BLOCK, () -> Items.BLAZE_ROD, () -> Items.NETHERITE_SCRAP),
                    "gaia", "electronite", "monochromatic", "saurophaganax"),
            boss("aerocolossus", UCDM.AEROCOLOSSUS, "elemental_guardians", 10, UCDM.AEROCOLOSSUS_EGG,
                    List.of(UCDM.STEEL_FEATHER, () -> Items.PHANTOM_MEMBRANE, () -> Items.FEATHER, () -> Items.IRON_BLOCK, () -> Items.AMETHYST_SHARD),
                    "pyrotitan", "monochromatic", "flighter", "gaia"),
            boss("monochromatic", UCDM.MONOCHROMATIC, "elemental_guardians", 10, UCDM.MONOCHROMATIC_EGG, List.of(UCDM.CHROMATIC_SPIKE), "gaia", "electronite"),
            new Specimen("nexus_drone", UCDM.NEXUS_DRONE, Kind.MINION, "anomalies", 3, () -> Items.REDSTONE,
                    List.of(() -> Items.IRON_INGOT, () -> Items.REDSTONE, () -> Items.GLOWSTONE_DUST), List.of("nexus_drake", "electronite")),
            new Specimen("amalgam", UCDM.AMALGAM, Kind.MINION, "anomalies", 6, UCDM.AMALGAM_EGG,
                    List.of(() -> Items.ROTTEN_FLESH, () -> Items.BONE, UCDM.CHUPACABRA_FANG), List.of("sageki_kyiozaki", "chupacabra")),
            new Specimen("megahorn", UCDM.MEGAHORN, Kind.MINION, "elders", 5, UCDM.MEGAHORN_EGG,
                    List.of(net.megonha.ucdm.entity.MonsterUpdate11.PURPLE_CHITIN, UCDM.PROPULSION_GLAND, () -> Items.SPIDER_EYE, () -> Items.GUNPOWDER, () -> Items.LEATHER), List.of("king_lurker", "grim_lurker", "jumpy_lurker")));

    private Specimens() { }

    public static Optional<Specimen> of(EntityType<?> type) {
        for (Specimen specimen : ALL) if (specimen.entityType() == type) return Optional.of(specimen);
        return Optional.empty();
    }
    public static Optional<Specimen> byId(String id) {
        for (Specimen specimen : ALL) if (specimen.id().equals(id)) return Optional.of(specimen);
        return Optional.empty();
    }
    /** The entity's translation key: Made In Sauron and Gaia are registered under longer names than their page ids. */
    public static String nameKey(Specimen specimen) {
        return specimen.entityType().getDescriptionId();
    }
}
