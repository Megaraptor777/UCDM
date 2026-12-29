package net.megonha.ucdm;

import java.util.LinkedHashMap;
import java.util.Map;
import net.megonha.ucdm.entity.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Server-authoritative boss settings, generated separately for each world. */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final BossSettings SAURON = boss("made_in_sauron", 4000, 400, 40, 2,
            new Object[]{"flamethrower", 20, "gravity_push", 10, "quake", 200, "devastating_leap", 500,
                    "electrokinesis", 35, "meteor_impact", 120, "fireball_hit", 100},
            "heat_absorption", "adaptation");
    public static final BossSettings ZASWORDER = boss("zasworder", 2000, 180, 16, 2,
            new Object[]{"rust_slash", 100, "jump_impact", 80, "jump_slash", 20, "primordial_slash", 400, "rising_cut", 100, "dread_cut", 150,
                    "rust_harvest", 120, "counter_slash", 200, "cleave_rush", 45}, "oxidation");
    public static final BossSettings GAIA = boss("mater_natura_gaia", 6000, 500, 50, 20,
            new Object[]{"solar_beam", 20, "floral_bomb", 400, "song_contact", 2}, "nature_aura", "fire_vulnerability");
    public static final BossSettings MONOCHROMATIC = boss("monochromatic", 13000, 1100, 80, 60,
            new Object[]{"chromatic_beam", 100, "solar_explosion", 1500, "stellar_meteor", 2000, "prism_beam", 60, "prism_ricochet", 650, "mirror_health", 60,
                    "colorless_flash", 600, "light_spear", 350, "crown_health", 800, "shield_reflect_percent", 25},
            "solar_regeneration", "beam_absorption", "supremacy");
    // armor_pierce: the part (%) of everything these bosses do that no armour nor enchantment stops, none unless asked for; punish_range: how near them nobody eats in peace. See Onslaught.
    /** Its claws are the base damage. The beam counts per tick and the spears one by one; in a desert everything is multiplied. */
    public static final BossSettings PENASYD = boss("penasyd", 1000, 80, 8, 2,
            new Object[]{"scissors", 80, "bite", 80, "tail", 80, "sandstorm", 50, "gold_spear", 30, "gold_beam", 8, "greed_web", 100, "sand_worm", 85, "kings_lance", 80,
                    "golden_breath", 35, "statue_seconds", 1.5, "sand_funnel", 55, "fools_gold", 50, "spear_rain", 50, "burning_runes", 30, "eye_of_the_storm", 15,
                    "theft_seconds", 15, "sand_bonus", 1.5, "armor_pierce", 0, "punish_range", 8}, "gold_absorption", "desert_bonus", "midas_touch");
    /** Its claws are the base damage. The laser counts per tick and the dagger per pass; inside the nightmare every skill is multiplied. */
    public static final BossSettings KAKAREKO = boss("kakareko", 950, 75, 6, 2,
            new Object[]{"bite", 75, "slam", 75, "eye_laser", 15, "terror_storm", 100, "clone_blow", 75, "charge", 100, "curved_dagger", 60, "hypnosis", 40,
                    "hypnosis_hold", 1.5, "endless_fall", 50, "lights_out", 75, "night_eye", 30, "tar_seconds", 5, "ambush", 110, "nightmare_multiplier", 5,
                    "armor_pierce", 0, "punish_range", 8}, "nightmare_fuel");
    public static final BossSettings VANKYU = boss("vankyu", 1350, 95, 12, 2,
            new Object[]{"cryo_blade", 100, "mystic_blizzard", 85, "weakness_crush", 60, "frozen_ninja", 75, "glacial_slam", 150}, "temperature_blessing", "temperature_absorption", "frost_walk");
    public static final BossSettings DRYOSKEL = boss("dryoskel", 1250, 90, 10, 4,
            new Object[]{"sweep", 72, "slam", 126, "ambush", 135, "wild_vine", 45, "vine_squeeze", 4, "poison_jet", 11, "absorption_heal", 3, "absorption_break", 60,
                    "swing_kick", 110, "scythe", 120, "spores", 5, "spore_blast", 50, "trap", 9, "swarm", 4, "planted_seed", 8, "tree_club", 120, "tree_throw", 100,
                    "dry_wood", 15, "maw", 18, "hungry_roots", 70, "false_tree", 45, "hunt", 80, "noose", 55, "thorns", 22, "spring_heal", 4, "armor_pierce", 0,
                    "punish_range", 8}, "poison_touch", "plant_absorption", "supernatural_sense", "monstrous_supremacy", "planted_seed", "disguise", "dry_bark");
    public static final BossSettings MOTHOK = boss("mothok", 2000, 200, 20, 4,
            new Object[]{"territorial_spikes", 150, "thorn_barrage", 50, "blood_valley", 20, "ferocious_leap", 300},
            "adaptation", "life_steal", "berserk", "carrion_scent");
    public static final BossSettings LUSHFIEND = boss("lushfiend", 2200, 240, 24, 4,
            new Object[]{"lush_hands", 250, "hand_crush", 20, "wild_vine", 120, "vine_squeeze", 8, "rock_throw", 300, "rock_shrapnel", 90, "palm", 350, "silence_hand", 200,
                    "spores", 20, "emerald_ray", 45, "stone_spikes", 180, "plates", 220, "vine_fence", 45, "living_carpet", 260, "root_drain", 35, "root_heal_percent", 200,
                    "garden_bite", 110, "burrow_uppercut", 320, "fin", 90, "swing_slam", 260},
            "solar_absorption", "moss_proliferation");
    public static final BossSettings ELECTRONITE = boss("electronite", 7800, 650, 75, 15,
            new Object[]{"brutal_discharge", 65, "turret", 9, "hammer", 500, "saw", 40, "scythe", 200, "harpoon", 13, "laser", 19,
                    "taser", 1, "shockwave_grenade", 1, "refrigerator", 600, "no_brakes", 750, "leap_impact", 450,
                    "grenade_power", 2.5, "tnt_power", 4, "bomb_power", 5, "missile_power", 6},
            "solar_panels", "beam_absorption", "overload");
    /** His claw is the base damage. The jet counts per tick, the drain per sip and the pool absorption per second for each pool. */
    public static final BossSettings SCATHRAX = boss("scathrax", 1100, 85, 10, 6,
            new Object[]{"peck", 98, "both_claws", 106, "wings", 51, "blood_spikes", 90, "blood_jet", 10, "blood_slash", 75, "blood_spear", 50, "great_spear", 250,
                    "tentacle_grab", 7, "pool_absorption", 30, "portal_dive", 100, "glide", 80, "drain", 12, "drain_break", 60, "cocoon_return", 200, "frenzy_heal", 15,
                    "tentacle_health", 20, "duel", 85, "astral_map", 70, "panic", 60, "open_wound", 40, "toast_heal", 80, "toast_blows", 3, "bat_bite", 25, "transfusion", 12,
                    "black_tide", 15, "armor_pierce", 0, "punish_range", 8}, "black_blood_absorption", "contamination", "husks", "blood_scent", "thirst_frenzy", "evasion");
    public static final BossSettings NEXUS_DRAKE = boss("nexus_drake", 3600, 360, 30, 25,
            new Object[]{"light_step", 60, "turret", 5, "hammer", 240, "saw", 15, "scythe", 80, "tail_slam", 300, "laser", 25,
                    "drone_gun", 2, "drone_beam", 4, "drone_self_destruct", 45, "reflect_fraction", 0.5},
            "beam_absorption", "reflector_shield");
    public static final BossSettings KING_LURKER = boss("king_lurker", 2400, 260, 16, 10,
            new Object[]{"gamma_ray", 22, "monstrous_explosion", 300, "force_field", 300, "royal_decree", 320, "royal_sting", 180, "acid_pool", 35, "barrier_health", 250},
            "supernatural_sense", "advanced_supremacy");
    public static final BossSettings XALTHURION = boss("xalthurion", 2600, 280, 20, 10,
            new Object[]{"death_ray", 25, "demonic_explosion", 360, "dissect", 180, "palm_rays", 70, "mind_weight", 40, "thrown", 220, "sign_tornado", 160, "sign_laser", 40, "sign_stakes", 140, "sign_poison", 30, "sign_ice", 170},
            "demonic_supremacy");
    public static final BossSettings LORD_GOLEM = boss("lord_golem", 3000, 300, 32, 14,
            new Object[]{"eye_laser", 32, "concentrated_laser", 64, "armadillo", 500, "ideal_explosion", 600, "ideal_spikes", 300, "municipal_boulder", 800});
    public static final BossSettings SAUROPHAGANAX = boss("saurophaganax", 3200, 380, 25, 20,
            new Object[]{"flamethrower", 18, "fireballs", 35, "magma_rain", 400, "scorching_fire", 150, "mayfly", 200}, "heat_absorption");
    public static final BossSettings PYROTITAN = boss("pyrotitan", 6500, 550, 60, 20,
            new Object[]{"flamethrower", 25, "fireballs", 75, "pyrodama", 500, "drag", 500, "drag_path", 240, "nuclear_dive", 800,
                    "piston_punch", 1100, "piston_block", 80, "seismic_hammer", 450, "mountain", 700, "mountain_fragment", 150,
                    "supernova", 3000, "supernova_interrupt", 650, "thermal_aura", 40,
                    "horn_charge", 650, "ash_gale", 150, "volcanic_column", 350, "magma_chains", 40, "chain_slam", 900},
            "heat_absorption", "thermal_aura", "incandescent_touch", "pyrokinesis");
    public static final BossSettings AEROCOLOSSUS = boss("aerocolossus", 5000, 430, 50, 20,
            new Object[]{"steel_wings", 300, "eye_beam", 125, "cyclones", 200, "drill", 40, "drill_burst", 380, "soul_tornado", 500, "soul_heal_percent", 40,
                    "snatch", 300, "hurricane", 70, "wind_blades", 220, "feathers", 90, "downburst", 350, "vacuum", 400});
    public static final ModConfigSpec.DoubleValue AEROCOLOSSUS_KITE_HEIGHT;
    public static final BossSettings SAGEKI = boss("sageki_kyiozaki", 4200, 400, 20, 20,
            new Object[]{"tentacle_whip", 300, "tentacle_grab", 12, "tentacle_push", 65, "blood_spear", 200, "invisible_slash", 500,
                    "bone_spikes", 500, "domain_spikes", 300, "amalgam_mortar", 60, "pool_absorption", 60, "hematophagy_percent", 10,
                    "domain_bonus_percent", 30, "puddle_speed", 1.65, "bone_max_health", 100, "transfigure_max_health", 50},
            "blood_absorption", "hematophagy", "supersonic_flight", "chupacabra_court", "perfect_defense");
    /** The Common Boss. The ray counts per tick; up to four more than raised_count rise; the rest are what his dead, his portal and his leash go by. */
    public static final BossSettings ROCKET_TYRANT = boss("rocket_tyrant", 500, 25, 6, 1,
            new Object[]{"heavy_blow", 35, "absorption_ray", 3, "absorption_heal_percent", 100, "raised_count", 4, "raised_health_percent", 50, "portal_distance", 14,
                    "leash", 128, "negative_pulse", 25, "grave_hands", 18, "grave_hands_hold", 1.5, "bone_wall_health", 12, "bone_wall_seconds", 6, "offering_heal", 50,
                    "negative_orb", 30, "orb_return", 25, "armor_pierce", 0, "punish_range", 8});
    public static final ModConfigSpec.DoubleValue ELECTRONITE_CHANNELING_THROWS, ELECTRONITE_OVERLOAD_CHANCE;
    public static final ModConfigSpec.DoubleValue FIREBALL_POWER;
    public static final ModConfigSpec.DoubleValue METEOR_POWER;
    /** Which revision of Made In Sauron's numbers the file has: 0 in one written before 0.58.0 (and in a new one, until it is read). */
    public static final ModConfigSpec.IntValue SAURON_REVISION, ROCKET_REVISION, KAKAREKO_REVISION, PENASYD_REVISION, SCATHRAX_REVISION;
    /** Universal rules: percentage damage per hierarchy tier (weakest first) and the cap on damage a boss takes per hit. */
    public static final ModConfigSpec.DoubleValue[] PERCENT_DAMAGE = new ModConfigSpec.DoubleValue[7];
    public static final ModConfigSpec.DoubleValue DAMAGE_CAP;
    public static final ModConfigSpec.BooleanValue PROGRESSION;
    public static final ModConfigSpec.BooleanValue UNIVERSAL_RULES;
    public static final ModConfigSpec SPEC;
    static {
        BUILDER.push("made_in_sauron").push("explosions");
        FIREBALL_POWER = BUILDER.comment("Poder da explosao das bolas de fogo; 0 desativa a explosao.").defineInRange("fireball_power", 3.0, 0.0, 16.0);
        METEOR_POWER = BUILDER.comment("Poder da explosao adicional do meteoro; separado do dano de impacto.").defineInRange("meteor_power", 4.0, 0.0, 16.0);
        BUILDER.pop();
        SAURON_REVISION = BUILDER.comment("Uso interno: revisao dos numeros padrao deste chefe. Nao altere.").defineInRange("revision", 0, 0, 1000);
        BUILDER.pop();
        BUILDER.push("electronite").push("summoning");
        ELECTRONITE_CHANNELING_THROWS = BUILDER.comment("Arremessos de tridente com Canalizacao durante chuva/tempestade para Electronite surgir no horizonte.")
                .defineInRange("channeling_throws", 10.0, 1.0, 1000.0);
        BUILDER.pop();
        ELECTRONITE_OVERLOAD_CHANCE = BUILDER.comment("Chance (0 a 1) de cada Recarga se estender demais e sobrecarregar Electronite.")
                .defineInRange("overload_chance", 0.12, 0.0, 1.0);
        BUILDER.pop();
        BUILDER.push("aerocolossus").push("summoning");
        AEROCOLOSSUS_KITE_HEIGHT = BUILDER.comment("Altura (Y) a partir da qual a Pipa da Tempestade, empinada durante uma tempestade de raios, chama Aerocolossus.")
                .defineInRange("kite_height", 110.0, -64.0, 319.0);
        BUILDER.pop(2);
        BUILDER.comment("Regras universais dos chefes. Hierarquia: Bosses Comuns -> Demonios do Pentagono -> Demonios Primordiais -> Ancioes -> Anomalias",
                "-> Guardioes Elementares -> Sentinelas Defensores. Um chefe nao aplica o dano percentual a um chefe de nivel acima",
                "do seu, e o teto de dano nao protege um chefe de golpes de um chefe de nivel acima do seu.").push("universal_rules");
        UNIVERSAL_RULES = BUILDER.comment("true ativa o dano percentual e o teto de dano.").define("enabled", true);
        String[] tiers = {"common_bosses", "pentagon_demons", "primordial_demons", "elders", "anomalies", "elemental_guardians", "sentinel_defenders"};
        double[] percents = {0.5, 1, 1.5, 2, 3, 4, 5};
        BUILDER.comment("Dano extra, em % da vida maxima do alvo, somado a cada acerto do chefe antes da armadura (a armadura ainda reduz).").push("percent_damage");
        for (int i = 0; i < tiers.length; i++) PERCENT_DAMAGE[i] = BUILDER.defineInRange(tiers[i], percents[i], 0.0, 100.0);
        BUILDER.pop();
        DAMAGE_CAP = BUILDER.comment("Teto de dano que um chefe recebe por golpe, em % da propria vida maxima, depois da armadura. Nao vale contra /kill.")
                .defineInRange("damage_cap_percent", 3.0, 0.1, 100.0);
        BUILDER.pop();
        BUILDER.comment("Hierarquia cosmica: Bosses Comuns -> Demonios do Pentagono -> Demonios Primordiais -> Anciaos -> Anomalias",
                "-> Guardioes Elementares -> Sentinelas Defensores. Para invocar ou ferir um chefe de um degrau e preciso ter derrotado",
                "pelo menos um chefe do degrau anterior (o Criativo e livre).").push("progression");
        PROGRESSION = BUILDER.comment("true ativa a progressao por degraus.").define("enabled", true);
        BUILDER.pop();
        ROCKET_REVISION = BUILDER.comment("Uso interno: revisao dos numeros padrao de Rocket Tyrant. Nao altere.").defineInRange("rocket_tyrant_revision", 0, 0, 1000);
        KAKAREKO_REVISION = BUILDER.comment("Uso interno: revisao dos numeros padrao de Kakareko. Nao altere.").defineInRange("kakareko_revision", 0, 0, 1000);
        PENASYD_REVISION = BUILDER.comment("Uso interno: revisao dos numeros padrao de Penasyd. Nao altere.").defineInRange("penasyd_revision", 0, 0, 1000);
        SCATHRAX_REVISION = BUILDER.comment("Uso interno: revisao dos numeros padrao de Scathrax. Nao altere.").defineInRange("scathrax_revision", 0, 0, 1000);
        SPEC = BUILDER.build();
    }
    private Config() { }
    private static BossSettings boss(String name, double health, double damage, double armor, double regeneration,
                                     Object[] skills, String... passives) {
        BUILDER.comment("Atributos e habilidades de " + name + ". Reinicie o mundo/servidor para aplicar todos os ajustes.").push(name);
        var settings = new BossSettings();
        settings.health = BUILDER.comment("Vida maxima. Atualizada tambem nos bosses salvos ao carregar, preservando a porcentagem de vida.")
                .defineInRange("health", health, 1.0, 1000000.0);
        settings.baseDamage = BUILDER.comment("Dano base corpo a corpo, antes de armadura e bonus.").defineInRange("base_damage", damage, 0.0, 2048.0);
        settings.armor = BUILDER.comment("Pontos de armadura.").defineInRange("armor", armor, 0.0, 1000.0);
        settings.regeneration = BUILDER.comment("Vida curada por segundo pela regeneracao passiva.").defineInRange("regeneration_per_second", regeneration, 0.0, 1000000.0);
        BUILDER.comment("Danos brutos por acerto/pulso. Dano de incendio e pocoes segue as regras normais dos efeitos aplicados.").push("skill_damage");
        for (int i = 0; i < skills.length; i += 2) settings.skills.put((String) skills[i],
                BUILDER.defineInRange((String) skills[i], ((Number) skills[i + 1]).doubleValue(), 0.0, 1000000.0));
        BUILDER.pop();
        BUILDER.comment("true ativa e false desativa. Imunidades abrangem fogo (quando originalmente imune), pocoes, queda, cactos e dano proprio; explosoes tambem para Monochromatic.").push("passives");
        settings.passives.put("regeneration", BUILDER.define("regeneration", true));
        settings.passives.put("immunities", BUILDER.define("immunities", true));
        for (String passive : passives) settings.passives.put(passive, BUILDER.define(passive, true));
        BUILDER.pop(2); return settings;
    }
    public static final class BossSettings {
        public ModConfigSpec.DoubleValue health, baseDamage, armor, regeneration;
        public final Map<String, ModConfigSpec.DoubleValue> skills = new LinkedHashMap<>();
        public final Map<String, ModConfigSpec.BooleanValue> passives = new LinkedHashMap<>();
        public float damage() { return number(baseDamage); }
        public float skill(String name) { return number(skills.get(name)); }
        public boolean passive(String name) {
            var value = passives.get(name); return SPEC.isLoaded() ? value.get() : value.getDefault();
        }
        public float regeneration() { return passive("regeneration") ? number(regeneration) : 0; }
    }
    public static float number(ModConfigSpec.DoubleValue value) { return (SPEC.isLoaded() ? value.get() : value.getDefault()).floatValue(); }
    public static BossSettings settings(LivingEntity entity) {
        if (entity instanceof MadeInSauronEntity) return SAURON;
        if (entity instanceof ZasworderEntity) return ZASWORDER;
        if (entity instanceof MaterNaturaGaiaEntity) return GAIA;
        if (entity instanceof MonochromaticEntity) return MONOCHROMATIC;
        if (entity instanceof PenasydEntity) return PENASYD;
        if (entity instanceof KakarekoEntity) return KAKAREKO;
        if (entity instanceof VankyuEntity) return VANKYU;
        if (entity instanceof DryoskelEntity) return DRYOSKEL;
        if (entity instanceof MothokEntity) return MOTHOK;
        if (entity instanceof LushfiendEntity) return LUSHFIEND;
        if (entity instanceof ElectroniteEntity) return ELECTRONITE;
        if (entity instanceof ScathraxEntity) return SCATHRAX;
        if (entity instanceof NexusDrakeEntity) return NEXUS_DRAKE;
        if (entity instanceof KingLurkerEntity) return KING_LURKER;
        if (entity instanceof XalthurionEntity) return XALTHURION;
        if (entity instanceof LordGolemEntity) return LORD_GOLEM;
        if (entity instanceof SaurophaganaxEntity) return SAUROPHAGANAX;
        if (entity instanceof PyrotitanEntity) return PYROTITAN;
        if (entity instanceof AerocolossusEntity) return AEROCOLOSSUS;
        if (entity instanceof net.megonha.ucdm.entity.SagekiEntity) return SAGEKI;
        if (entity instanceof RocketTyrantEntity) return ROCKET_TYRANT;
        return null;
    }
    public static void initialize(LivingEntity boss) { apply(boss, true); }
    private static void apply(LivingEntity boss, boolean fresh) {
        var settings = settings(boss); if (settings == null || boss.level().isClientSide) return;
        float percentage = fresh ? 1 : boss.getHealth() / boss.getMaxHealth();
        boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(number(settings.health));
        boss.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(number(settings.baseDamage));
        boss.getAttribute(Attributes.ARMOR).setBaseValue(number(settings.armor));
        boss.setHealth(boss.getMaxHealth() * percentage);
    }
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof LivingEntity boss) apply(boss, false);
    }
    /**
     * When the default numbers of a boss change, a file from before would keep the old ones for ever: those still at the old
     * default move to the new one, once. Numbers the user chose stay.
     */
    public static void upgrade(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() != SPEC || !SPEC.isLoaded()) return;
        // From 0.96.0 to 0.101.0 the numbers of these four had been lowered; UCDM is meant to be a challenge, and they are back.
        if (ROCKET_REVISION.get() < 2) {
            raise(ROCKET_TYRANT.baseDamage, 14);
            raiseAll(ROCKET_TYRANT, "heavy_blow", 18, "absorption_ray", 2, "absorption_heal_percent", 50, "portal_distance", 20, "leash", 48, "negative_pulse", 8,
                    "grave_hands", 6, "offering_heal", 25, "negative_orb", 10, "armor_pierce", 20);
            ROCKET_REVISION.set(2); SPEC.save();
        }
        if (KAKAREKO_REVISION.get() < 2) {
            raise(KAKAREKO.baseDamage, 22);
            raiseAll(KAKAREKO, "bite", 26, "slam", 30, "eye_laser", 4, "terror_storm", 30, "clone_blow", 11, "charge", 28, "curved_dagger", 16, "hypnosis", 10,
                    "endless_fall", 14, "lights_out", 20, "night_eye", 8, "ambush", 30, "nightmare_multiplier", 1.5, "armor_pierce", 25);
            KAKAREKO_REVISION.set(2); SPEC.save();
        }
        if (PENASYD_REVISION.get() < 2) {
            raise(PENASYD.baseDamage, 22);
            raiseAll(PENASYD, "scissors", 24, "bite", 26, "tail", 30, "sandstorm", 18, "gold_spear", 10, "gold_beam", 4, "greed_web", 15, "sand_worm", 24,
                    "kings_lance", 22, "golden_breath", 10, "sand_funnel", 16, "fools_gold", 14, "spear_rain", 14, "burning_runes", 8, "eye_of_the_storm", 4,
                    "sand_bonus", 1.2, "armor_pierce", 25);
            PENASYD_REVISION.set(2); SPEC.save();
        }
        if (SCATHRAX_REVISION.get() < 2) {
            raise(SCATHRAX.baseDamage, 22); raise(SCATHRAX.regeneration, 3);
            raiseAll(SCATHRAX, "peck", 26, "both_claws", 30, "wings", 16, "blood_spikes", 18, "blood_jet", 4, "blood_slash", 16, "blood_spear", 10, "great_spear", 30,
                    "tentacle_grab", 8, "pool_absorption", 20, "portal_dive", 26, "glide", 28, "drain", 4, "cocoon_return", 18, "frenzy_heal", 5, "duel", 22,
                    "astral_map", 18, "panic", 16, "open_wound", 10, "bat_bite", 6, "transfusion", 3, "black_tide", 4, "armor_pierce", 25);
            SCATHRAX_REVISION.set(2); SPEC.save();
        }
        if (SAURON_REVISION.get() >= 1) return;
        raise(SAURON.baseDamage, 300); raise(SAURON.skills.get("flamethrower"), 15); raise(SAURON.skills.get("fireball_hit"), 6);
        SAURON_REVISION.set(1);
        SPEC.save();
    }
    /** Every one of these skills still at the number given next to its name goes to its default. */
    static void raiseAll(BossSettings boss, Object... numbers) { for (int i = 0; i < numbers.length; i += 2) raise(boss.skills.get((String) numbers[i]), ((Number) numbers[i + 1]).doubleValue()); }
    public static void raise(ModConfigSpec.DoubleValue value, double old) { if (value.get() == old) value.set(value.getDefault()); }
}
