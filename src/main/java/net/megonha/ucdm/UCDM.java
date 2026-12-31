package net.megonha.ucdm;

import net.megonha.ucdm.entity.MadeInSauronEntity;
import net.megonha.ucdm.entity.MeteorEntity;
import net.megonha.ucdm.entity.ZasworderEntity;
import net.megonha.ucdm.entity.DreadController;
import net.megonha.ucdm.entity.MaterNaturaGaiaEntity;
import net.megonha.ucdm.entity.FloralBombEntity;
import net.megonha.ucdm.entity.GaiaSongController;
import net.megonha.ucdm.entity.MonochromaticEntity;
import net.megonha.ucdm.entity.StellarMeteorEntity;
import net.megonha.ucdm.entity.MonochromaticSupremacy;
import net.megonha.ucdm.entity.PenasydEntity;
import net.megonha.ucdm.entity.GoldSpearEntity;
import net.megonha.ucdm.entity.SandWaveEntity;
import net.megonha.ucdm.entity.GreedWebEntity;
import net.megonha.ucdm.entity.PenasydGold;
import net.megonha.ucdm.entity.KakarekoEntity;
import net.megonha.ucdm.entity.TerrorTornadoEntity;
import net.megonha.ucdm.entity.NightmareRealm;
import net.megonha.ucdm.entity.VankyuEntity;
import net.megonha.ucdm.entity.VankyuAura;
import net.megonha.ucdm.network.NightmareBeamPayload;
import net.megonha.ucdm.item.RustedSwordItem;
import net.megonha.ucdm.ritual.RustRitual;
import net.megonha.ucdm.network.DreadLookPayload;
import net.megonha.ucdm.network.SlashVisualPayload;
import net.megonha.ucdm.network.SolarBeamPayload;
import net.megonha.ucdm.network.ChromaticBeamPayload;
import net.megonha.ucdm.network.GoldBeamPayload;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;

@Mod(UCDM.MODID)
public class UCDM {
    public static final String MODID = "ucdm";
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, MODID);
    public static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, MODID);
    public static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> SLEEP_Z =
            PARTICLES.register("sleep_z", () -> new net.minecraft.core.particles.SimpleParticleType(false));
    public static final DeferredRegister<net.minecraft.world.effect.MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MODID);
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.RegenerativeBondEffect> REGENERATIVE_BOND = MOB_EFFECTS.register("regenerative_bond", net.megonha.ucdm.entity.RegenerativeBondEffect::new);
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.DryoskelControlEffect> DRYOSKEL_CONTROL = MOB_EFFECTS.register("dryoskel_control", net.megonha.ucdm.entity.DryoskelControlEffect::new);
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.PlantedSeedEffect> PLANTED_SEED = MOB_EFFECTS.register("planted_seed", net.megonha.ucdm.entity.PlantedSeedEffect::new);
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.KingLurkerControlEffect> KING_LURKER_CONTROL = MOB_EFFECTS.register("king_lurker_control", net.megonha.ucdm.entity.KingLurkerControlEffect::new);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);
    public static final DeferredRegister<net.minecraft.world.item.ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, MODID);
    public static final DeferredHolder<net.minecraft.world.item.ArmorMaterial, net.minecraft.world.item.ArmorMaterial> SAURON_ARMOR_MATERIAL = ARMOR_MATERIALS.register("sauron", () -> {
        var netherite = net.minecraft.world.item.ArmorMaterials.NETHERITE.value();
        var defense = new java.util.EnumMap<net.minecraft.world.item.ArmorItem.Type, Integer>(net.minecraft.world.item.ArmorItem.Type.class);
        for (var type : net.minecraft.world.item.ArmorItem.Type.values()) defense.put(type, netherite.getDefense(type) * 3);
        return new net.minecraft.world.item.ArmorMaterial(defense, netherite.enchantmentValue(), netherite.equipSound(),
                () -> net.minecraft.world.item.crafting.Ingredient.of(UCDM.SAURON_INGOT.get()),
                java.util.List.of(new net.minecraft.world.item.ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(MODID, "sauron"))),
                netherite.toughness() * 3, 0.25F);
    });
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURON_AMBIENT = SOUNDS.register("made_in_sauron_ambient",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "made_in_sauron_ambient")));
    public static final DeferredHolder<SoundEvent, SoundEvent> ZASWORDER_AMBIENT = SOUNDS.register("zasworder_ambient",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "zasworder_ambient")));
    public static final DeferredHolder<SoundEvent, SoundEvent> ZASWORDER_BLADE_DRAW = SOUNDS.register("zasworder_blade_draw",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "zasworder_blade_draw")));
    public static final DeferredHolder<SoundEvent, SoundEvent> ZASWORDER_SLASH = SOUNDS.register("zasworder_slash",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "zasworder_slash")));
    public static final DeferredHolder<SoundEvent, SoundEvent> ZASWORDER_SLASH_WHOOSH = SOUNDS.register("zasworder_slash_whoosh",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "zasworder_slash_whoosh")));
    public static final DeferredHolder<SoundEvent, SoundEvent> ZASWORDER_BLADE_RING = SOUNDS.register("zasworder_blade_ring",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "zasworder_blade_ring")));
    public static final DeferredHolder<SoundEvent, SoundEvent> BOSS_BEAM = SOUNDS.register("boss_beam",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "boss_beam")));
    public static final DeferredHolder<SoundEvent, SoundEvent> KAKAREKO_LAUGH = SOUNDS.register("kakareko_laugh",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "kakareko_laugh")));
    public static final DeferredHolder<SoundEvent, SoundEvent> KAKAREKO_HURT = SOUNDS.register("kakareko_hurt",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "kakareko_hurt")));
    public static final DeferredHolder<SoundEvent, SoundEvent> VANKYU_AMBIENT = SOUNDS.register("vankyu_ambient",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "vankyu_ambient")));
    public static final DeferredHolder<SoundEvent, SoundEvent> VANKYU_HURT = SOUNDS.register("vankyu_hurt",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "vankyu_hurt")));
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTHOK_AMBIENT = SOUNDS.register("mothok_ambient",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "mothok_ambient")));
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTHOK_HURT = SOUNDS.register("mothok_hurt",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "mothok_hurt")));
    public static final DeferredHolder<SoundEvent, SoundEvent> LUSHFIEND_AMBIENT = SOUNDS.register("lushfiend_ambient",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "lushfiend_ambient")));
    public static final DeferredHolder<SoundEvent, SoundEvent> LUSHFIEND_HURT = SOUNDS.register("lushfiend_hurt",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "lushfiend_hurt")));
    public static final DeferredHolder<SoundEvent, SoundEvent> LUSHFIEND_WHIP = SOUNDS.register("lushfiend_whip",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "lushfiend_whip")));
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTHOK_SNORE = SOUNDS.register("mothok_snore",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "mothok_snore")));
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_AMBIENT = SOUNDS.register("electronite_ambient",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "electronite_ambient")));
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_HURT = SOUNDS.register("electronite_hurt",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "electronite_hurt")));
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_SUMMON = SOUNDS.register("electronite_summon",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "electronite_summon")));
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_ZAP = electroniteSound("electronite_zap");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_GUN = electroniteSound("electronite_gun");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_LASER = electroniteSound("electronite_laser");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_SERVO = electroniteSound("electronite_servo");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_SAW = electroniteSound("electronite_saw");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_MISSILE = electroniteSound("electronite_missile");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_EMP_CHARGE = electroniteSound("electronite_emp_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_EMP = electroniteSound("electronite_emp");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_CHARGE = electroniteSound("electronite_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_OVERLOAD = electroniteSound("electronite_overload");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_ENGINE = electroniteSound("electronite_engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_TASER = electroniteSound("electronite_taser");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_SHOCK = electroniteSound("electronite_shock");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_THROW = electroniteSound("electronite_throw");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_STEP = electroniteSound("electronite_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_LEAP = electroniteSound("electronite_leap");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_LAND = electroniteSound("electronite_land");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURON_DEATH = electroniteSound("made_in_sauron_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZASWORDER_DEATH = electroniteSound("zasworder_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> GAIA_DEATH = electroniteSound("gaia_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MONOCHROMATIC_DEATH = electroniteSound("monochromatic_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> PENASYD_DEATH = electroniteSound("penasyd_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> KAKAREKO_DEATH = electroniteSound("kakareko_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> VANKYU_DEATH = electroniteSound("vankyu_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MOTHOK_DEATH = electroniteSound("mothok_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> LUSHFIEND_DEATH = electroniteSound("lushfiend_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> ELECTRONITE_DEATH = electroniteSound("electronite_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCATHRAX_DEATH = electroniteSound("scathrax_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEXUS_DRAKE_DEATH = electroniteSound("nexus_drake_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEXUS_DRAKE_AMBIENT = electroniteSound("nexus_drake_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> NEXUS_DRAKE_HURT = electroniteSound("nexus_drake_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCATHRAX_AMBIENT = electroniteSound("scathrax_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIM_LURKER_AMBIENT = electroniteSound("grim_lurker_ambient");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIM_LURKER_HURT = electroniteSound("grim_lurker_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIM_LURKER_DEATH = electroniteSound("grim_lurker_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIM_LURKER_OPEN = electroniteSound("grim_lurker_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIM_LURKER_BITE = electroniteSound("grim_lurker_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIM_LURKER_CLAW = electroniteSound("grim_lurker_claw");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIM_LURKER_GORGE = electroniteSound("grim_lurker_gorge");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIM_LURKER_SPIT = electroniteSound("grim_lurker_spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIM_LURKER_STEP = electroniteSound("grim_lurker_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> GRIM_LURKER_FALL = electroniteSound("grim_lurker_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHTER_GROWL = electroniteSound("flighter_growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHTER_HURT = electroniteSound("flighter_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHTER_DEATH = electroniteSound("flighter_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHTER_OPEN = electroniteSound("flighter_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHTER_FLAP = electroniteSound("flighter_flap");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHTER_DIVE = electroniteSound("flighter_dive");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHTER_BITE = electroniteSound("flighter_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHTER_DRINK = electroniteSound("flighter_drink");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHTER_SLAM = electroniteSound("flighter_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHTER_STEP = electroniteSound("flighter_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHTER_FALL = electroniteSound("flighter_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLIGHTER_SNORE = electroniteSound("flighter_snore");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOGARAS_GROWL = electroniteSound("bogaras_growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOGARAS_ROAR = electroniteSound("bogaras_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGALORAPTOR_GROWL = electroniteSound("megaloraptor_growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGALORAPTOR_CALL = electroniteSound("megaloraptor_call");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGALORAPTOR_BITE = electroniteSound("megaloraptor_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGALORAPTOR_CLAW = electroniteSound("megaloraptor_claw");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGALORAPTOR_CHARGE = electroniteSound("megaloraptor_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGALORAPTOR_DASH = electroniteSound("megaloraptor_dash");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGALORAPTOR_BURST = electroniteSound("megaloraptor_burst");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGALORAPTOR_SKID = electroniteSound("megaloraptor_skid");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGALORAPTOR_HURT = electroniteSound("megaloraptor_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGALORAPTOR_DEATH = electroniteSound("megaloraptor_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEGALORAPTOR_STEP = electroniteSound("megaloraptor_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> ULTRAVENATOR_ROAR = electroniteSound("ultravenator_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> ULTRAVENATOR_OVERLOAD = electroniteSound("ultravenator_overload");
    public static final DeferredHolder<SoundEvent, SoundEvent> ULTRAVENATOR_TRAIL = electroniteSound("ultravenator_trail");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANANOSAURUS_GROWL = electroniteSound("bananosaurus_growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANANOSAURUS_ROAR = electroniteSound("bananosaurus_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANANOSAURUS_BITE = electroniteSound("bananosaurus_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANANOSAURUS_YAWN = electroniteSound("bananosaurus_yawn");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANANOSAURUS_SNORE = electroniteSound("bananosaurus_snore");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANANOSAURUS_HURT = electroniteSound("bananosaurus_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANANOSAURUS_DEATH = electroniteSound("bananosaurus_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> BANANOSAURUS_STEP = electroniteSound("bananosaurus_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERRASHARK_GROWL = electroniteSound("terrashark_growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERRASHARK_ROAR = electroniteSound("terrashark_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERRASHARK_BITE = electroniteSound("terrashark_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERRASHARK_HURT = electroniteSound("terrashark_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERRASHARK_DEATH = electroniteSound("terrashark_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERRASHARK_STEP = electroniteSound("terrashark_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> TERRASHARK_SWIM = electroniteSound("terrashark_swim");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEEDON_IDLE = electroniteSound("speedon_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEEDON_CALL = electroniteSound("speedon_call");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEEDON_CHARGE = electroniteSound("speedon_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEEDON_BITE = electroniteSound("speedon_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEEDON_BOLT = electroniteSound("speedon_bolt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEEDON_HURT = electroniteSound("speedon_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEEDON_DEATH = electroniteSound("speedon_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEEDON_STEP = electroniteSound("speedon_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEEDON_WATER_STEP = electroniteSound("speedon_water_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> SPEEDON_VANISH = electroniteSound("speedon_vanish");
    /** The Shogalla, its jaws, its fire and its fall (sounds.json). */
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_IDLE = electroniteSound("shogalla_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_HURT = electroniteSound("shogalla_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_DEATH = electroniteSound("shogalla_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_STEP = electroniteSound("shogalla_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_ROAR = electroniteSound("shogalla_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_CHARGE = electroniteSound("shogalla_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_OPEN = electroniteSound("shogalla_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_BITE = electroniteSound("shogalla_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_INHALE = electroniteSound("shogalla_inhale");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_KINDLE = electroniteSound("shogalla_kindle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_FLAME = electroniteSound("shogalla_flame");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_SPIT = electroniteSound("shogalla_spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_FALL = electroniteSound("shogalla_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> SHOGALLA_SNORE = electroniteSound("shogalla_snore");
    /** The Fire Lurker: its two throats, its jaws, its claws, its fire and its fall (sounds.json). */
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_IDLE = electroniteSound("harker_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_GROWL = electroniteSound("harker_growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_BARK = electroniteSound("harker_bark");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_HOWL = electroniteSound("harker_howl");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_WHINE = electroniteSound("harker_whine");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_PANT = electroniteSound("harker_pant");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_HURT = electroniteSound("harker_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_DEATH = electroniteSound("harker_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_STEP = electroniteSound("harker_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_BITE = electroniteSound("harker_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_CROAK = electroniteSound("tattletoad_croak");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_CHORUS = electroniteSound("tattletoad_chorus");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_HAPPY = electroniteSound("tattletoad_happy");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_ANGRY = electroniteSound("tattletoad_angry");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_GOSSIP = electroniteSound("tattletoad_gossip");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_HURT = electroniteSound("tattletoad_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_DEATH = electroniteSound("tattletoad_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_STEP = electroniteSound("tattletoad_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_LEAP = electroniteSound("tattletoad_leap");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_LAND = electroniteSound("tattletoad_land");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_SWING = electroniteSound("tattletoad_swing");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_DRAW = electroniteSound("tattletoad_draw");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_TONGUE = electroniteSound("tattletoad_tongue");
    public static final DeferredHolder<SoundEvent, SoundEvent> TATTLETOAD_GULP = electroniteSound("tattletoad_gulp");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_SLASH = electroniteSound("harker_slash");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_POUNCE = electroniteSound("harker_pounce");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_EAT = electroniteSound("harker_eat");
    public static final DeferredHolder<SoundEvent, SoundEvent> HARKER_SNIFF = electroniteSound("harker_sniff");
    public static final DeferredHolder<SoundEvent, SoundEvent> ALPHA_WHISTLE_CALL = electroniteSound("alpha_whistle_call");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_IDLE = electroniteSound("fire_lurker_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_HURT = electroniteSound("fire_lurker_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_DEATH = electroniteSound("fire_lurker_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_LAST = electroniteSound("fire_lurker_last");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_STEP = electroniteSound("fire_lurker_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_OPEN = electroniteSound("fire_lurker_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_BITE = electroniteSound("fire_lurker_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_CLAW = electroniteSound("fire_lurker_claw");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_KINDLE = electroniteSound("fire_lurker_kindle");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_SPIT = electroniteSound("fire_lurker_spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_FLAME = electroniteSound("fire_lurker_flame");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_SNAP = electroniteSound("fire_lurker_snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> FIRE_LURKER_FALL = electroniteSound("fire_lurker_fall");
    /** The Turcrab, its pincers and its jet (sounds.json). */
    public static final DeferredHolder<SoundEvent, SoundEvent> TURCRAB_IDLE = electroniteSound("turcrab_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURCRAB_HURT = electroniteSound("turcrab_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURCRAB_DEATH = electroniteSound("turcrab_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURCRAB_STEP = electroniteSound("turcrab_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURCRAB_SWIM = electroniteSound("turcrab_swim");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURCRAB_OPEN = electroniteSound("turcrab_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURCRAB_SNAP = electroniteSound("turcrab_snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURCRAB_STEAL = electroniteSound("turcrab_steal");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURCRAB_JET_CHARGE = electroniteSound("turcrab_jet_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURCRAB_JET = electroniteSound("turcrab_jet");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNAKARROT_HISS = electroniteSound("snakarrot_hiss");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNAKARROT_FRILL = electroniteSound("snakarrot_frill");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNAKARROT_STRIKE = electroniteSound("snakarrot_strike");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNAKARROT_BITE = electroniteSound("snakarrot_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNAKARROT_HURT = electroniteSound("snakarrot_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNAKARROT_DEATH = electroniteSound("snakarrot_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SNAKARROT_SLITHER = electroniteSound("snakarrot_slither");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMPY_LURKER_BOING = electroniteSound("jumpy_lurker_boing");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMPY_LURKER_GROWL = electroniteSound("jumpy_lurker_growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMPY_LURKER_HURT = electroniteSound("jumpy_lurker_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMPY_LURKER_DEATH = electroniteSound("jumpy_lurker_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMPY_LURKER_OPEN = electroniteSound("jumpy_lurker_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMPY_LURKER_BITE = electroniteSound("jumpy_lurker_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMPY_LURKER_GORGE = electroniteSound("jumpy_lurker_gorge");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMPY_LURKER_SPIT = electroniteSound("jumpy_lurker_spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMPY_LURKER_STEP = electroniteSound("jumpy_lurker_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMPY_LURKER_FALL = electroniteSound("jumpy_lurker_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_IDLE = electroniteSound("boongalong_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_HURT = electroniteSound("boongalong_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_DEATH = electroniteSound("boongalong_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_ROAR = electroniteSound("boongalong_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_OPEN = electroniteSound("boongalong_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_BITE = electroniteSound("boongalong_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_KINDLE = electroniteSound("boongalong_kindle");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_SPIT = electroniteSound("boongalong_spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_FLAME = electroniteSound("boongalong_flame");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_BRACE = electroniteSound("boongalong_brace");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_GALLOP = electroniteSound("boongalong_gallop");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_TOSS = electroniteSound("boongalong_toss");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_LEAP = electroniteSound("boongalong_leap");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_STEP = electroniteSound("boongalong_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOONGALONG_FALL = electroniteSound("boongalong_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_IDLE = electroniteSound("sauronyx_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_HURT = electroniteSound("sauronyx_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_DEATH = electroniteSound("sauronyx_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_ROAR = electroniteSound("sauronyx_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_OPEN = electroniteSound("sauronyx_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_BITE = electroniteSound("sauronyx_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_CLAW = electroniteSound("sauronyx_claw");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_GULP = electroniteSound("sauronyx_gulp");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_SPIT = electroniteSound("sauronyx_spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_SPLASH = electroniteSound("sauronyx_splash");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_BRACE = electroniteSound("sauronyx_brace");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_RAM = electroniteSound("sauronyx_ram");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_CRASH = electroniteSound("sauronyx_crash");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_TAIL = electroniteSound("sauronyx_tail");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_STEP = electroniteSound("sauronyx_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> SAURONYX_FALL = electroniteSound("sauronyx_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_IDLE = electroniteSound("arkarnis_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_HURT = electroniteSound("arkarnis_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_DEATH = electroniteSound("arkarnis_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_ROAR = electroniteSound("arkarnis_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_OPEN = electroniteSound("arkarnis_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_BITE = electroniteSound("arkarnis_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_CLAW = electroniteSound("arkarnis_claw");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_TAIL = electroniteSound("arkarnis_tail");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_CHARGE = electroniteSound("arkarnis_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_DASH = electroniteSound("arkarnis_dash");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_CRASH = electroniteSound("arkarnis_crash");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_STEP = electroniteSound("arkarnis_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_FALL = electroniteSound("arkarnis_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARKARNIS_UNVEIL = electroniteSound("arkarnis_unveil");
    // Ice Lurker, and the bomb made of its scales (0.94.0)
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_IDLE = electroniteSound("ice_lurker_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_HURT = electroniteSound("ice_lurker_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_DEATH = electroniteSound("ice_lurker_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_STEP = electroniteSound("ice_lurker_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_OPEN = electroniteSound("ice_lurker_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_BITE = electroniteSound("ice_lurker_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_CLAW = electroniteSound("ice_lurker_claw");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_INHALE = electroniteSound("ice_lurker_inhale");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_BREATH = electroniteSound("ice_lurker_breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_FROST = electroniteSound("ice_lurker_frost");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_FALL = electroniteSound("ice_lurker_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_FREEZE = electroniteSound("ice_lurker_freeze");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_LURKER_SHATTER = electroniteSound("ice_lurker_shatter");
    // Stegas: its voice, its tail, its plates, its spikes and the stakes made of them
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_IDLE = electroniteSound("stegas_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_HURT = electroniteSound("stegas_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_DEATH = electroniteSound("stegas_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_STEP = electroniteSound("stegas_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_FALL = electroniteSound("stegas_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_WARN = electroniteSound("stegas_warn");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_RATTLE = electroniteSound("stegas_rattle");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_BRACE = electroniteSound("stegas_brace");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_WHIP = electroniteSound("stegas_whip");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_WHOOSH = electroniteSound("stegas_whoosh");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_SMACK = electroniteSound("stegas_smack");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_GLANCE = electroniteSound("stegas_glance");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_SPIKE_HIT = electroniteSound("stegas_spike_hit");
    public static final DeferredHolder<SoundEvent, SoundEvent> STEGAS_STAKES_PRICK = electroniteSound("stegas_stakes_prick");
    // Giga Lurker: its voice and its blows, the horn made of its own, and its venom
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_IDLE = electroniteSound("giga_lurker_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_HURT = electroniteSound("giga_lurker_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_DEATH = electroniteSound("giga_lurker_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_STEP = electroniteSound("giga_lurker_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_FALL = electroniteSound("giga_lurker_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_OPEN = electroniteSound("giga_lurker_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_BITE = electroniteSound("giga_lurker_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_CLAW = electroniteSound("giga_lurker_claw");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_GULP = electroniteSound("giga_lurker_gulp");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_GORGE = electroniteSound("giga_lurker_gorge");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_SPIT = electroniteSound("giga_lurker_spit");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_ROAR = electroniteSound("giga_lurker_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIGA_LURKER_TRUMPET = electroniteSound("giga_lurker_trumpet");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENOM_BURST = electroniteSound("venom_burst");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENOM_FLASK_BREAK = electroniteSound("venom_flask_break");
    public static final DeferredHolder<SoundEvent, SoundEvent> ICE_BOMB_BURST = electroniteSound("ice_bomb_burst");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_IDLE = electroniteSound("arvoris_idle");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_HURT = electroniteSound("arvoris_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_DEATH = electroniteSound("arvoris_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_RUSTLE = electroniteSound("arvoris_rustle");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_OPEN = electroniteSound("arvoris_open");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_BITE = electroniteSound("arvoris_bite");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_KICK = electroniteSound("arvoris_kick");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_LEAP = electroniteSound("arvoris_leap");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_CHARGE = electroniteSound("arvoris_charge");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_DASH = electroniteSound("arvoris_dash");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_FEAR = electroniteSound("arvoris_fear");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_FALL = electroniteSound("arvoris_fall");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARVORIS_STEP = electroniteSound("arvoris_step");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCATHRAX_SUMMON = electroniteSound("scathrax_summon");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCATHRAX_HURT = electroniteSound("scathrax_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCATHRAX_SPIKE = electroniteSound("scathrax_spike");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCATHRAX_JET = electroniteSound("scathrax_jet");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCATHRAX_PORTAL = electroniteSound("scathrax_portal");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCATHRAX_SPEAR = electroniteSound("scathrax_spear");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCATHRAX_TENTACLE = electroniteSound("scathrax_tentacle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCATHRAX_SLASH = electroniteSound("scathrax_slash");
    public static final DeferredHolder<SoundEvent, SoundEvent> SCATHRAX_SPLASH = electroniteSound("scathrax_splash");
    public static final DeferredHolder<SoundEvent, SoundEvent> GAIA_SONG = SOUNDS.register("gaia_song",
            () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, "gaia_song")));
    public static final DeferredItem<RustedSwordItem> RUSTED_SWORD = ITEMS.register("rusted_sword",
            () -> new RustedSwordItem(new Item.Properties().durability(5).attributes(SwordItem.createAttributes(Tiers.IRON, 1, -2.4F))));
    public static final DeferredItem<Item> RUST = ITEMS.registerSimpleItem("rust");
    public static final DeferredItem<Item> SAURON_EYE = ITEMS.register("made_in_sauron_eye", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties()));
    public static final DeferredItem<Item> GAIA_GEM = ITEMS.register("gaia_gem", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties()));
    public static final DeferredItem<Item> RUST_GEM = ITEMS.register("rust_gem", () -> new net.megonha.ucdm.item.RustGemItem(new Item.Properties()));
    public static final DeferredItem<Item> PENASYD_TOTEM = ITEMS.register("penasyd_totem", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant()));
    public static final DeferredItem<Item> CHROMATIC_SPIKE = ITEMS.register("chromatic_spike", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties()));
    public static final DeferredItem<Item> SAURON_SCALE = ITEMS.register("made_in_sauron_scale", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties(), net.minecraft.ChatFormatting.LIGHT_PURPLE));
    public static final DeferredItem<Item> SAURON_INGOT = ITEMS.register("sauron_ingot", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant()));
    public static final DeferredItem<net.megonha.ucdm.item.SauronArmorItem> SAURON_HELMET = ITEMS.register("sauron_helmet",
            () -> new net.megonha.ucdm.item.SauronArmorItem(SAURON_ARMOR_MATERIAL, net.minecraft.world.item.ArmorItem.Type.HELMET));
    public static final DeferredItem<net.megonha.ucdm.item.SauronArmorItem> SAURON_CHESTPLATE = ITEMS.register("sauron_chestplate",
            () -> new net.megonha.ucdm.item.SauronArmorItem(SAURON_ARMOR_MATERIAL, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE));
    public static final DeferredItem<net.megonha.ucdm.item.SauronArmorItem> SAURON_LEGGINGS = ITEMS.register("sauron_leggings",
            () -> new net.megonha.ucdm.item.SauronArmorItem(SAURON_ARMOR_MATERIAL, net.minecraft.world.item.ArmorItem.Type.LEGGINGS));
    public static final DeferredItem<net.megonha.ucdm.item.SauronArmorItem> SAURON_BOOTS = ITEMS.register("sauron_boots",
            () -> new net.megonha.ucdm.item.SauronArmorItem(SAURON_ARMOR_MATERIAL, net.minecraft.world.item.ArmorItem.Type.BOOTS));
    public static final DeferredItem<net.megonha.ucdm.item.ExtinctionBladeItem> EXTINCTION_BLADE = ITEMS.register("extinction_blade", net.megonha.ucdm.item.ExtinctionBladeItem::new);
    public static final DeferredBlock<Block> RUSTED_METAL = BLOCKS.registerSimpleBlock("rusted_metal_block", BlockBehaviour.Properties.of().strength(3, 6).sound(net.minecraft.world.level.block.SoundType.COPPER));
    public static final DeferredItem<BlockItem> RUSTED_METAL_ITEM = ITEMS.registerSimpleBlockItem(RUSTED_METAL);
    public static final DeferredBlock<net.megonha.ucdm.block.ColdMagmaBlock> COLD_MAGMA = BLOCKS.register("cold_magma",
            () -> new net.megonha.ucdm.block.ColdMagmaBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                    .mapColor(net.minecraft.world.level.material.MapColor.ICE)));
    public static final DeferredItem<BlockItem> COLD_MAGMA_ITEM = ITEMS.registerSimpleBlockItem(COLD_MAGMA);
    public static final DeferredItem<Item> COLD_FIRE_TOTEM = ITEMS.register("cold_fire_totem", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant()));
    public static final DeferredItem<Item> KAKAREKO_TOTEM = ITEMS.register("kakareko_totem", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant()));
    // --- Mothok's blocks ---
    public static final DeferredBlock<Block> MOTHOK_BRICKS = BLOCKS.register("mothok_bricks", () -> new Block(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS).mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_GRAY)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> MOTHOK_BRICK_SLAB = BLOCKS.register("mothok_brick_slab", () -> new net.minecraft.world.level.block.SlabBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS).mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_GRAY)));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> MOTHOK_BRICK_STAIRS = BLOCKS.register("mothok_brick_stairs", () -> new net.minecraft.world.level.block.StairBlock(MOTHOK_BRICKS.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS).mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_GRAY)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> MOTHOK_BRICK_WALL = BLOCKS.register("mothok_brick_wall", () -> new net.minecraft.world.level.block.WallBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS).mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_GRAY).forceSolidOn()));
    public static final DeferredBlock<Block> CHISELED_MOTHOK_BRICKS = BLOCKS.register("chiseled_mothok_bricks", () -> new Block(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS).mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_GRAY)));
    public static final DeferredBlock<Block> MOTHOK_STONE = BLOCKS.register("mothok_stone", () -> new Block(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS).mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_GRAY)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> MOTHOK_STONE_SLAB = BLOCKS.register("mothok_stone_slab", () -> new net.minecraft.world.level.block.SlabBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS).mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_GRAY)));
    public static final DeferredBlock<net.minecraft.world.level.block.StairBlock> MOTHOK_STONE_STAIRS = BLOCKS.register("mothok_stone_stairs", () -> new net.minecraft.world.level.block.StairBlock(MOTHOK_STONE.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS).mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_GRAY)));
    public static final DeferredBlock<net.minecraft.world.level.block.WallBlock> MOTHOK_STONE_WALL = BLOCKS.register("mothok_stone_wall", () -> new net.minecraft.world.level.block.WallBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS).mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_GRAY).forceSolidOn()));
    public static final DeferredBlock<net.minecraft.world.level.block.ColoredFallingBlock> MOTHOK_SAND = BLOCKS.register("mothok_sand",
            () -> new net.minecraft.world.level.block.ColoredFallingBlock(new net.minecraft.util.ColorRGBA(0x4F4343),
                    BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.SAND).mapColor(net.minecraft.world.level.material.MapColor.TERRACOTTA_BROWN)));
    public static final java.util.List<DeferredItem<BlockItem>> MOTHOK_BLOCK_ITEMS = java.util.stream.Stream.of(MOTHOK_BRICKS, MOTHOK_BRICK_SLAB, MOTHOK_BRICK_STAIRS,
            MOTHOK_BRICK_WALL, CHISELED_MOTHOK_BRICKS, MOTHOK_STONE, MOTHOK_STONE_SLAB, MOTHOK_STONE_STAIRS, MOTHOK_STONE_WALL, MOTHOK_SAND)
            .map(block -> ITEMS.registerSimpleBlockItem(block)).toList();
    public static final DeferredItem<Item> MOTHOK_HEART = ITEMS.register("mothok_heart", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties()));
    public static final DeferredHolder<net.minecraft.world.level.levelgen.feature.Feature<?>, net.megonha.ucdm.entity.MothokCaveFeature> MOTHOK_CAVE = FEATURES.register("mothok_cave", net.megonha.ucdm.entity.MothokCaveFeature::new);
    public static final DeferredHolder<net.minecraft.world.level.levelgen.feature.Feature<?>, net.megonha.ucdm.entity.IceCaveFeature> ICE_CAVE = FEATURES.register("ice_cave", net.megonha.ucdm.entity.IceCaveFeature::new);
    public static final DeferredHolder<EntityType<?>, EntityType<MadeInSauronEntity>> SAURON = ENTITIES.register("made_in_sauron",
            () -> EntityType.Builder.of(MadeInSauronEntity::new, MobCategory.MONSTER)
                    .sized(4.2F, 6F).eyeHeight(5.7F).fireImmune().clientTrackingRange(32).updateInterval(1).build("ucdm:made_in_sauron"));
    public static final DeferredHolder<EntityType<?>, EntityType<MeteorEntity>> METEOR = ENTITIES.register("sauron_meteor",
            () -> EntityType.Builder.<MeteorEntity>of(MeteorEntity::new, MobCategory.MISC)
                    .sized(2.5F, 2.5F).fireImmune().clientTrackingRange(16).updateInterval(1).build("ucdm:sauron_meteor"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.SauronFireballEntity>> SAURON_FIREBALL = ENTITIES.register("made_in_sauron_fireball",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.SauronFireballEntity>of(net.megonha.ucdm.entity.SauronFireballEntity::new, MobCategory.MISC).sized(1.25F, 1.25F).fireImmune()
                    .clientTrackingRange(12).updateInterval(1).build("ucdm:made_in_sauron_fireball"));
    public static final DeferredHolder<EntityType<?>, EntityType<ZasworderEntity>> ZASWORDER = ENTITIES.register("zasworder",
            () -> EntityType.Builder.of(ZasworderEntity::new, MobCategory.MONSTER)
                    .sized(3.6F, 5.375F).fireImmune().clientTrackingRange(32).updateInterval(1).build("ucdm:zasworder"));
    public static final DeferredItem<DeferredSpawnEggItem> ZASWORDER_EGG = ITEMS.register("zasworder_spawn_egg",
            () -> new DeferredSpawnEggItem(ZASWORDER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> SAURON_SPAWN_EGG = ITEMS.register("made_in_sauron_spawn_egg",
            () -> new DeferredSpawnEggItem(SAURON, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<MaterNaturaGaiaEntity>> GAIA = ENTITIES.register("mater_natura_gaia",
            () -> EntityType.Builder.of(MaterNaturaGaiaEntity::new, MobCategory.MONSTER)
                    .sized(3.6F, 12.6F).clientTrackingRange(32).updateInterval(1).build("ucdm:mater_natura_gaia"));
    public static final DeferredHolder<EntityType<?>, EntityType<FloralBombEntity>> FLORAL_BOMB = ENTITIES.register("floral_bomb",
            () -> EntityType.Builder.<FloralBombEntity>of(FloralBombEntity::new, MobCategory.MISC)
                    .sized(2.5F, 2.5F).fireImmune().clientTrackingRange(16).updateInterval(1).build("ucdm:floral_bomb"));
    public static final DeferredItem<DeferredSpawnEggItem> GAIA_EGG = ITEMS.register("gaia_spawn_egg",
            () -> new DeferredSpawnEggItem(GAIA, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<MonochromaticEntity>> MONOCHROMATIC = ENTITIES.register("monochromatic",
            () -> EntityType.Builder.of(MonochromaticEntity::new, MobCategory.MONSTER).sized(4F, 7F).eyeHeight(10.4F)   // the chest; the neck, head and body have hitboxes of their own
                    .fireImmune().clientTrackingRange(32).updateInterval(1).build("ucdm:monochromatic"));
    public static final DeferredHolder<EntityType<?>, EntityType<StellarMeteorEntity>> STAR_METEOR = ENTITIES.register("stellar_meteor",
            () -> EntityType.Builder.<StellarMeteorEntity>of(StellarMeteorEntity::new, MobCategory.MISC).sized(12, 12)
                    .fireImmune().clientTrackingRange(32).updateInterval(1).build("ucdm:stellar_meteor"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.LightMirrorEntity>> LIGHT_MIRROR = ENTITIES.register("light_mirror",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.LightMirrorEntity>of(net.megonha.ucdm.entity.LightMirrorEntity::new, MobCategory.MISC).sized(2.6F, 4)
                    .fireImmune().noSummon().clientTrackingRange(12).updateInterval(2).build("ucdm:light_mirror"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.LightEchoEntity>> LIGHT_ECHO = ENTITIES.register("light_echo",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.LightEchoEntity>of(net.megonha.ucdm.entity.LightEchoEntity::new, MobCategory.MISC).sized(4, 10)
                    .fireImmune().noSummon().clientTrackingRange(12).updateInterval(1).build("ucdm:light_echo"));
    public static final DeferredItem<DeferredSpawnEggItem> MONOCHROMATIC_EGG = ITEMS.register("monochromatic_spawn_egg",
            () -> new DeferredSpawnEggItem(MONOCHROMATIC, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<PenasydEntity>> PENASYD = ENTITIES.register("penasyd",
            () -> EntityType.Builder.of(PenasydEntity::new, MobCategory.MONSTER).sized(2.2F, 5.7F).fireImmune()   // he rises out of molten gold
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:penasyd"));
    public static final DeferredHolder<EntityType<?>, EntityType<GoldSpearEntity>> GOLD_SPEAR = ENTITIES.register("gold_spear",
            () -> EntityType.Builder.<GoldSpearEntity>of(GoldSpearEntity::new, MobCategory.MISC).sized(0.5F, 0.5F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:gold_spear"));
    public static final DeferredHolder<EntityType<?>, EntityType<SandWaveEntity>> SAND_WAVE = ENTITIES.register("sand_wave",
            () -> EntityType.Builder.<SandWaveEntity>of(SandWaveEntity::new, MobCategory.MISC).sized(SandWaveEntity.WIDE, SandWaveEntity.HIGH)
                    .clientTrackingRange(16).updateInterval(1).fireImmune().noSave().noSummon().build("ucdm:sand_wave"));
    public static final DeferredHolder<EntityType<?>, EntityType<GreedWebEntity>> GREED_WEB = ENTITIES.register("greed_web",
            () -> EntityType.Builder.<GreedWebEntity>of(GreedWebEntity::new, MobCategory.MISC).sized(16, 0.5F)
                    .clientTrackingRange(16).updateInterval(1).fireImmune().noSave().noSummon().build("ucdm:greed_web"));
    /** What else Penasyd's skills leave in the world for a while; none of it is ever saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.SandMoundEntity>> SAND_MOUND = greed("sand_mound", net.megonha.ucdm.entity.SandMoundEntity::new, 5, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.SandFunnelEntity>> SAND_FUNNEL = greed("sand_funnel", net.megonha.ucdm.entity.SandFunnelEntity::new, 12, 0.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.FoolsGoldEntity>> FOOLS_GOLD = greed("fools_gold", net.megonha.ucdm.entity.FoolsGoldEntity::new, 1.1F, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.GoldRainEntity>> GOLD_RAIN = greed("gold_rain", net.megonha.ucdm.entity.GoldRainEntity::new, 3, 0.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.StormEyeEntity>> STORM_EYE = greed("storm_eye", net.megonha.ucdm.entity.StormEyeEntity::new, 1, 1);
    /** And Scathrax's: the map of veins, the tide and its columns, the bats he falls apart into and the thread he drinks through. */
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.BloodMapEntity>> BLOOD_MAP = greed("blood_map", net.megonha.ucdm.entity.BloodMapEntity::new, 1, 0.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.BloodTideEntity>> BLOOD_TIDE = greed("blood_tide", net.megonha.ucdm.entity.BloodTideEntity::new, 1, 0.4F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.BloodColumnEntity>> BLOOD_COLUMN = greed("blood_column", net.megonha.ucdm.entity.BloodColumnEntity::new, 2.5F, 1);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.BloodBatEntity>> BLOOD_BAT = greed("blood_bat", net.megonha.ucdm.entity.BloodBatEntity::new, 1.1F, 0.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.BloodThreadEntity>> BLOOD_THREAD = greed("blood_thread", net.megonha.ucdm.entity.BloodThreadEntity::new, 0.5F, 0.5F);
    private static <T extends net.megonha.ucdm.entity.BossSpellEntity<?>> DeferredHolder<EntityType<?>, EntityType<T>> greed(String name, EntityType.EntityFactory<T> factory, float width, float height) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height).clientTrackingRange(10).updateInterval(1).fireImmune().noSave().noSummon().build("ucdm:" + name));
    }
    public static final DeferredItem<DeferredSpawnEggItem> PENASYD_EGG = ITEMS.register("penasyd_spawn_egg",
            () -> new DeferredSpawnEggItem(PENASYD, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<KakarekoEntity>> KAKAREKO = ENTITIES.register("kakareko",
            () -> EntityType.Builder.of(KakarekoEntity::new, MobCategory.MONSTER).sized(2.4F, 6F)
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:kakareko"));
    public static final DeferredHolder<EntityType<?>, EntityType<TerrorTornadoEntity>> TERROR_TORNADO = ENTITIES.register("terror_tornado",
            () -> EntityType.Builder.<TerrorTornadoEntity>of(TerrorTornadoEntity::new, MobCategory.MISC).sized(5, 10)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:terror_tornado"));
    /** What Kakareko's skills leave in the world for a while; none of it is ever saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.NightmareHoleEntity>> NIGHTMARE_HOLE = nightmare("nightmare_hole", net.megonha.ucdm.entity.NightmareHoleEntity::new, 4, 0.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.TarPoolEntity>> TAR_POOL = nightmare("tar_pool", net.megonha.ucdm.entity.TarPoolEntity::new, 7, 0.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.NightmareEyeEntity>> NIGHTMARE_EYE = nightmare("nightmare_eye", net.megonha.ucdm.entity.NightmareEyeEntity::new, 0.9F, 0.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.CurvedDaggerEntity>> CURVED_DAGGER = nightmare("curved_dagger", net.megonha.ucdm.entity.CurvedDaggerEntity::new, 1, 1);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DreamFragmentEntity>> DREAM_FRAGMENT = nightmare("dream_fragment", net.megonha.ucdm.entity.DreamFragmentEntity::new, 0.8F, 0.9F);
    private static <T extends net.megonha.ucdm.entity.KakarekoSpellEntity> DeferredHolder<EntityType<?>, EntityType<T>> nightmare(String name, EntityType.EntityFactory<T> factory, float width, float height) {
        return ENTITIES.register(name, () -> EntityType.Builder.of(factory, MobCategory.MISC).sized(width, height).clientTrackingRange(10).updateInterval(1).fireImmune().noSave().noSummon().build("ucdm:" + name));
    }
    public static final DeferredItem<DeferredSpawnEggItem> KAKAREKO_EGG = ITEMS.register("kakareko_spawn_egg",
            () -> new DeferredSpawnEggItem(KAKAREKO, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<net.megonha.ucdm.item.BossGuideItem> BOSS_GUIDE = ITEMS.register("boss_guide",
            () -> new net.megonha.ucdm.item.BossGuideItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<net.megonha.ucdm.item.NightmareCatcherItem> NIGHTMARE_CATCHER = ITEMS.register("nightmare_catcher",
            () -> new net.megonha.ucdm.item.NightmareCatcherItem(new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<EntityType<?>, EntityType<VankyuEntity>> VANKYU = ENTITIES.register("vankyu",
            () -> EntityType.Builder.of(VankyuEntity::new, MobCategory.MONSTER).sized(3.0F, 6.6F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:vankyu"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.FrozenShurikenEntity>> FROZEN_SHURIKEN = ENTITIES.register("frozen_shuriken",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.FrozenShurikenEntity>of(net.megonha.ucdm.entity.FrozenShurikenEntity::new, MobCategory.MISC).sized(1.6F, 0.5F)
                    .fireImmune().clientTrackingRange(16).updateInterval(1).build("ucdm:frozen_shuriken"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.MothokEntity>> MOTHOK = ENTITIES.register("mothok",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.MothokEntity::new, MobCategory.MONSTER).sized(4.5F, 5.0F)
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:mothok"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.MothokSpikeEntity>> MOTHOK_SPIKE = ENTITIES.register("mothok_spike",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.MothokSpikeEntity>of(net.megonha.ucdm.entity.MothokSpikeEntity::new, MobCategory.MISC).sized(1.2F, 3.5F)
                    .clientTrackingRange(10).updateInterval(20).build("ucdm:mothok_spike"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.MothokThornEntity>> MOTHOK_THORN = ENTITIES.register("mothok_thorn",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.MothokThornEntity>of(net.megonha.ucdm.entity.MothokThornEntity::new, MobCategory.MISC).sized(0.5F, 0.5F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:mothok_thorn"));
    public static final DeferredItem<DeferredSpawnEggItem> MOTHOK_EGG = ITEMS.register("mothok_spawn_egg",
            () -> new DeferredSpawnEggItem(MOTHOK, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.LushfiendEntity>> LUSHFIEND = ENTITIES.register("lushfiend",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.LushfiendEntity::new, MobCategory.MONSTER).sized(2.8F, 6.4F)
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:lushfiend"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.LushHandEntity>> LUSH_HAND = ENTITIES.register("lush_hand",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.LushHandEntity>of(net.megonha.ucdm.entity.LushHandEntity::new, MobCategory.MISC).sized(2.0F, 5.0F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:lush_hand"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.LushVineEntity>> LUSH_VINE = ENTITIES.register("lush_vine",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.LushVineEntity>of(net.megonha.ucdm.entity.LushVineEntity::new, MobCategory.MISC).sized(0.5F, 0.5F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:lush_vine"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.LushRockEntity>> LUSH_ROCK = ENTITIES.register("lush_rock",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.LushRockEntity>of(net.megonha.ucdm.entity.LushRockEntity::new, MobCategory.MISC).sized(2.0F, 2.0F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:lush_rock"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.LushGrowthEntity>> LUSH_GROWTH = ENTITIES.register("lush_growth",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.LushGrowthEntity>of(net.megonha.ucdm.entity.LushGrowthEntity::new, MobCategory.MISC).sized(1.3F, 2.3F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:lush_growth"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.LushSporesEntity>> LUSH_SPORES = ENTITIES.register("lush_spores",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.LushSporesEntity>of(net.megonha.ucdm.entity.LushSporesEntity::new, MobCategory.MISC).sized(1.0F, 1.0F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:lush_spores"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.LushWaveEntity>> LUSH_WAVE = ENTITIES.register("lush_wave",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.LushWaveEntity>of(net.megonha.ucdm.entity.LushWaveEntity::new, MobCategory.MISC).sized(1.0F, 1.0F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:lush_wave"));
    /** The Dormant Bloom: Lushfiend's mane, asleep on the floor of a lush cave (worldgen/placed_feature/dormant_bloom). */
    public static final DeferredBlock<net.megonha.ucdm.block.DormantBloomBlock> DORMANT_BLOOM = BLOCKS.register("dormant_bloom", () -> new net.megonha.ucdm.block.DormantBloomBlock(
            BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.COLOR_PINK).strength(-1, 3600000).noCollission().noOcclusion().noLootTable().lightLevel(state -> 6)
                    .sound(net.minecraft.world.level.block.SoundType.PINK_PETALS).pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> DORMANT_BLOOM_ITEM = ITEMS.registerSimpleBlockItem(DORMANT_BLOOM);
    public static final DeferredItem<DeferredSpawnEggItem> LUSHFIEND_EGG = ITEMS.register("lushfiend_spawn_egg",
            () -> new DeferredSpawnEggItem(LUSHFIEND, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<Item> LUSHFIEND_FLOWER = ITEMS.register("lushfiend_flower", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.ElectroniteEntity>> ELECTRONITE = ENTITIES.register("electronite",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.ElectroniteEntity::new, MobCategory.MONSTER).sized(6.4F, 20.5F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:electronite"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.ElectroniteOrdnanceEntity>> ELECTRONITE_ORDNANCE = ENTITIES.register("electronite_ordnance",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.ElectroniteOrdnanceEntity>of(net.megonha.ucdm.entity.ElectroniteOrdnanceEntity::new, MobCategory.MISC).sized(0.6F, 0.6F).fireImmune()
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:electronite_ordnance"));
    public static final DeferredItem<DeferredSpawnEggItem> ELECTRONITE_EGG = ITEMS.register("electronite_spawn_egg",
            () -> new DeferredSpawnEggItem(ELECTRONITE, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    /** Electronite's trophy is also the strongest processor a UCDM computer can run on (Tech Update II). */
    public static final DeferredItem<Item> ELECTRONITE_CPU = ITEMS.register("electronite_cpu",
            () -> net.megonha.ucdm.tech.ProcessorItem.create(net.megonha.ucdm.tech.ProcessorTier.ELECTRONITE, new Item.Properties().fireResistant()));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.ScathraxEntity>> SCATHRAX = ENTITIES.register("scathrax",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.ScathraxEntity::new, MobCategory.MONSTER).sized(2.6F, 6.0F).eyeHeight(5.3F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:scathrax"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.BloodHuskEntity>> BLOOD_HUSK = ENTITIES.register("blood_husk",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.BloodHuskEntity::new, MobCategory.MONSTER).sized(0.6F, 1.8F).fireImmune().noSummon()
                    .clientTrackingRange(10).updateInterval(2).build("ucdm:blood_husk"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.BloodPoolEntity>> BLOOD_POOL = ENTITIES.register("blood_pool",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.BloodPoolEntity>of(net.megonha.ucdm.entity.BloodPoolEntity::new, MobCategory.MISC).sized(1.0F, 0.1F).fireImmune()
                    .clientTrackingRange(16).updateInterval(2).build("ucdm:blood_pool"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.BloodSpikeEntity>> BLOOD_SPIKE = ENTITIES.register("blood_spike",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.BloodSpikeEntity>of(net.megonha.ucdm.entity.BloodSpikeEntity::new, MobCategory.MISC).sized(0.8F, 0.8F).fireImmune()
                    .clientTrackingRange(16).updateInterval(20).build("ucdm:blood_spike"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.BloodSpearEntity>> BLOOD_SPEAR = ENTITIES.register("blood_spear",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.BloodSpearEntity>of(net.megonha.ucdm.entity.BloodSpearEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune()
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:blood_spear"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.BloodTentacleEntity>> BLOOD_TENTACLE = ENTITIES.register("blood_tentacle",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.BloodTentacleEntity>of(net.megonha.ucdm.entity.BloodTentacleEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune()
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:blood_tentacle"));
    public static final DeferredItem<Item> SCATHRAX_TOTEM = ITEMS.register("scathrax_totem", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant()));
    public static final DeferredItem<DeferredSpawnEggItem> SCATHRAX_EGG = ITEMS.register("scathrax_spawn_egg",
            () -> new DeferredSpawnEggItem(SCATHRAX, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelEntity>> DRYOSKEL = ENTITIES.register("dryoskel",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.DryoskelEntity::new, MobCategory.MONSTER).sized(2.6F, 6.2F)
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:dryoskel"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelVineEntity>> DRYOSKEL_VINE = ENTITIES.register("dryoskel_vine",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.DryoskelVineEntity>of(net.megonha.ucdm.entity.DryoskelVineEntity::new, MobCategory.MISC).sized(1.0F, 2.6F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:dryoskel_vine"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelGrowthEntity>> DRYOSKEL_GROWTH = ENTITIES.register("dryoskel_growth",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.DryoskelGrowthEntity>of(net.megonha.ucdm.entity.DryoskelGrowthEntity::new, MobCategory.MISC).sized(1.4F, 2.1F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:dryoskel_growth"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelSwarmEntity>> DRYOSKEL_SWARM = ENTITIES.register("dryoskel_swarm",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.DryoskelSwarmEntity>of(net.megonha.ucdm.entity.DryoskelSwarmEntity::new, MobCategory.MISC).sized(0.8F, 0.8F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:dryoskel_swarm"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelSporesEntity>> DRYOSKEL_SPORES = ENTITIES.register("dryoskel_spores",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.DryoskelSporesEntity>of(net.megonha.ucdm.entity.DryoskelSporesEntity::new, MobCategory.MISC).sized(1.0F, 1.0F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:dryoskel_spores"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelTrunkEntity>> DRYOSKEL_TRUNK = ENTITIES.register("dryoskel_trunk",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.DryoskelTrunkEntity>of(net.megonha.ucdm.entity.DryoskelTrunkEntity::new, MobCategory.MISC).sized(1.2F, 1.2F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:dryoskel_trunk"));
    /** What else his skills leave in the world for a while; none of it is ever saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelMarkEntity>> DRYOSKEL_MARK = greed("dryoskel_mark", net.megonha.ucdm.entity.DryoskelMarkEntity::new, 1, 0.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelMawEntity>> DRYOSKEL_MAW = greed("dryoskel_maw", net.megonha.ucdm.entity.DryoskelMawEntity::new, 3.4F, 2.7F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelRootsEntity>> DRYOSKEL_ROOTS = greed("dryoskel_roots", net.megonha.ucdm.entity.DryoskelRootsEntity::new, 1, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelNooseEntity>> DRYOSKEL_NOOSE = greed("dryoskel_noose", net.megonha.ucdm.entity.DryoskelNooseEntity::new, 1.2F, 5.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelGrassEntity>> DRYOSKEL_GRASS = greed("dryoskel_grass", net.megonha.ucdm.entity.DryoskelGrassEntity::new, 1, 1);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelBeastEntity>> DRYOSKEL_BEAST = greed("dryoskel_beast", net.megonha.ucdm.entity.DryoskelBeastEntity::new, 1.2F, 1.2F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelDecoyEntity>> DRYOSKEL_DECOY = greed("dryoskel_decoy", net.megonha.ucdm.entity.DryoskelDecoyEntity::new, 2.6F, 6.2F);
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelThornsEntity>> DRYOSKEL_THORNS = greed("dryoskel_thorns", net.megonha.ucdm.entity.DryoskelThornsEntity::new, 5, 3);
    public static final DeferredItem<DeferredSpawnEggItem> DRYOSKEL_EGG = ITEMS.register("dryoskel_spawn_egg",
            () -> new DeferredSpawnEggItem(DRYOSKEL, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<Item> DRYOSKEL_TOTEM = ITEMS.register("dryoskel_totem", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant()));
    // ---- King Lurker, the Elder of the lurkers, and his Megahorn soldiers ----
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.KingLurkerEntity>> KING_LURKER = ENTITIES.register("king_lurker",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.KingLurkerEntity::new, MobCategory.MONSTER).sized(4.4F, 6.6F).eyeHeight(5.8F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:king_lurker"));
    /** His eggs, acid and his heir's crown; and the walls of his Primordial Barrier. */
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.KingWorkEntity>> KING_WORK = ENTITIES.register("king_work",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.KingWorkEntity>of(net.megonha.ucdm.entity.KingWorkEntity::new, MobCategory.MISC).sized(0.95F, 1.15F).fireImmune().noSummon().clientTrackingRange(10).updateInterval(10).build("ucdm:king_work"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.KingBarrierEntity>> KING_BARRIER = ENTITIES.register("king_barrier",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.KingBarrierEntity>of(net.megonha.ucdm.entity.KingBarrierEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().noSummon().clientTrackingRange(10).updateInterval(20).build("ucdm:king_barrier"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.MegahornEntity>> MEGAHORN = ENTITIES.register("megahorn",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.MegahornEntity::new, MobCategory.MONSTER).sized(1.2F, 2.75F).eyeHeight(2.45F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:megahorn"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.MegahornMissileEntity>> MEGAHORN_MISSILE = ENTITIES.register("megahorn_missile",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.MegahornMissileEntity>of(net.megonha.ucdm.entity.MegahornMissileEntity::new, MobCategory.MISC).sized(0.4F, 0.4F)
                    .clientTrackingRange(10).updateInterval(1).build("ucdm:megahorn_missile"));
    public static final DeferredItem<DeferredSpawnEggItem> KING_LURKER_EGG = ITEMS.register("king_lurker_spawn_egg",
            () -> new DeferredSpawnEggItem(KING_LURKER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> MEGAHORN_EGG = ITEMS.register("megahorn_spawn_egg",
            () -> new DeferredSpawnEggItem(MEGAHORN, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<Item> KING_LURKER_CROWN = ITEMS.register("king_lurker_crown",
            () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant(), net.minecraft.ChatFormatting.GOLD));
    /** A copper copy of his crown: worn at night, monsters bow to it, and he comes to take it back. */
    public static final DeferredItem<Item> USURPER_CROWN = ITEMS.register("usurper_crown", () -> new net.megonha.ucdm.item.UsurperCrownItem(new Item.Properties().stacksTo(1)));
    // ---- Lord Golem, the Ideal Elder ----
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.LordGolemEntity>> LORD_GOLEM = ENTITIES.register("lord_golem",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.LordGolemEntity::new, MobCategory.MONSTER).sized(6.75F, 12.75F).eyeHeight(11.4F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:lord_golem"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.IdealSpikeEntity>> IDEAL_SPIKE = ENTITIES.register("ideal_spike",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.IdealSpikeEntity>of(net.megonha.ucdm.entity.IdealSpikeEntity::new, MobCategory.MISC).sized(1.5F, 5F)
                    .clientTrackingRange(10).updateInterval(2).build("ucdm:ideal_spike"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.GolemBoulderEntity>> GOLEM_BOULDER = ENTITIES.register("golem_boulder",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.GolemBoulderEntity>of(net.megonha.ucdm.entity.GolemBoulderEntity::new, MobCategory.MISC).sized(4.0F, 4.0F)
                    .clientTrackingRange(12).updateInterval(1).build("ucdm:golem_boulder"));
    public static final DeferredItem<DeferredSpawnEggItem> LORD_GOLEM_EGG = ITEMS.register("lord_golem_spawn_egg",
            () -> new DeferredSpawnEggItem(LORD_GOLEM, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<Item> IDEAL_CORE = ITEMS.register("ideal_core",
            () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant(), net.minecraft.ChatFormatting.AQUA));
    public static final DeferredHolder<SoundEvent, SoundEvent> LORD_GOLEM_AMBIENT = electroniteSound("lord_golem_ambient"), LORD_GOLEM_HURT = electroniteSound("lord_golem_hurt"),
            LORD_GOLEM_DEATH = electroniteSound("lord_golem_death"), LORD_GOLEM_LASER = electroniteSound("lord_golem_laser"), LORD_GOLEM_LASER_BIG = electroniteSound("lord_golem_laser_big"),
            LORD_GOLEM_TRANSFORM = electroniteSound("lord_golem_transform"), LORD_GOLEM_ROLL = electroniteSound("lord_golem_roll"), LORD_GOLEM_BLAST = electroniteSound("lord_golem_blast"),
            LORD_GOLEM_SPIKES = electroniteSound("lord_golem_spikes"), LORD_GOLEM_RIP = electroniteSound("lord_golem_rip"), LORD_GOLEM_THROW = electroniteSound("lord_golem_throw");
    // ---- Royal Saurophaganax, an Anomaly ----
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.SaurophaganaxEntity>> SAUROPHAGANAX = ENTITIES.register("saurophaganax",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.SaurophaganaxEntity::new, MobCategory.MONSTER).sized(4.0F, 5.7F).eyeHeight(5.4F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:saurophaganax"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.SaurophaganaxFireballEntity>> SAUROPHAGANAX_FIREBALL = ENTITIES.register("saurophaganax_fireball",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.SaurophaganaxFireballEntity>of(net.megonha.ucdm.entity.SaurophaganaxFireballEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).fireImmune()
                    .clientTrackingRange(12).updateInterval(1).build("ucdm:saurophaganax_fireball"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.ScorchingSunEntity>> SCORCHING_SUN = ENTITIES.register("scorching_sun",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.ScorchingSunEntity>of(net.megonha.ucdm.entity.ScorchingSunEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).fireImmune()
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:scorching_sun"));
    public static final DeferredItem<DeferredSpawnEggItem> SAUROPHAGANAX_EGG = ITEMS.register("saurophaganax_spawn_egg",
            () -> new DeferredSpawnEggItem(SAUROPHAGANAX, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<Item> SCORCHING_HEART = ITEMS.register("scorching_heart",
            () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant(), net.minecraft.ChatFormatting.RED));
    // ---- Pyrotitan, the Elemental Guardian of Fire ----
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.PyrotitanEntity>> PYROTITAN = ENTITIES.register("pyrotitan",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.PyrotitanEntity::new, MobCategory.MONSTER).sized(5.2F, 15.4F).eyeHeight(13.9F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:pyrotitan"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.PyrotitanProjectileEntity>> PYROTITAN_PROJECTILE = ENTITIES.register("pyrotitan_projectile",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.PyrotitanProjectileEntity>of(net.megonha.ucdm.entity.PyrotitanProjectileEntity::new, MobCategory.MISC).sized(1.2F, 1.2F).fireImmune()
                    .clientTrackingRange(12).updateInterval(1).build("ucdm:pyrotitan_projectile"));
    public static final DeferredItem<DeferredSpawnEggItem> PYROTITAN_EGG = ITEMS.register("pyrotitan_spawn_egg",
            () -> new DeferredSpawnEggItem(PYROTITAN, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    /** Pyrotitan's trophy: a red orb like a pearl, swirling with fire (no use yet). */
    public static final DeferredItem<Item> CHAOTIC_ORB = ITEMS.register("chaotic_orb",
            () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC), net.minecraft.ChatFormatting.RED));
    /** The Ender Dragon's growls, cries, death and wingbeats, played much slower and deeper (sounds.json). */
    public static final DeferredHolder<SoundEvent, SoundEvent> PYROTITAN_AMBIENT = electroniteSound("pyrotitan_ambient"),
            PYROTITAN_HURT = electroniteSound("pyrotitan_hurt"),
            PYROTITAN_DEATH = electroniteSound("pyrotitan_death"),
            PYROTITAN_ROAR = electroniteSound("pyrotitan_roar"),
            PYROTITAN_WINGS = electroniteSound("pyrotitan_wings"),
            PYROTITAN_SUMMON = electroniteSound("pyrotitan_summon");
    // ---- Aerocolossus, the Elemental Guardian of the Air ----
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.AerocolossusEntity>> AEROCOLOSSUS = ENTITIES.register("aerocolossus",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.AerocolossusEntity::new, MobCategory.MONSTER).sized(4.5F, 5.6F).eyeHeight(5.3F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:aerocolossus"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.AerocolossusTornadoEntity>> AEROCOLOSSUS_TORNADO = ENTITIES.register("aerocolossus_tornado",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.AerocolossusTornadoEntity>of(net.megonha.ucdm.entity.AerocolossusTornadoEntity::new, MobCategory.MISC).sized(2.0F, 4.0F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:aerocolossus_tornado"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.GoldenFeatherEntity>> GOLDEN_FEATHER = ENTITIES.register("golden_feather",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.GoldenFeatherEntity>of(net.megonha.ucdm.entity.GoldenFeatherEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().noSummon()
                    .clientTrackingRange(10).updateInterval(1).build("ucdm:golden_feather"));
    /** The Storm Kite in the air, and the item that flies it: how Aerocolossus is called. */
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.KiteEntity>> KITE = ENTITIES.register("storm_kite",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.KiteEntity>of(net.megonha.ucdm.entity.KiteEntity::new, MobCategory.MISC).sized(1.2F, 1.2F).fireImmune().noSummon()
                    .clientTrackingRange(10).updateInterval(1).build("ucdm:storm_kite"));
    public static final DeferredItem<Item> STORM_KITE = ITEMS.register("storm_kite",
            () -> new net.megonha.ucdm.item.StormKiteItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredItem<DeferredSpawnEggItem> AEROCOLOSSUS_EGG = ITEMS.register("aerocolossus_spawn_egg",
            () -> new DeferredSpawnEggItem(AEROCOLOSSUS, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    /** Aerocolossus's trophy: the feather at the end of its tail, keen as steel (no use yet). */
    public static final DeferredItem<Item> STEEL_FEATHER = ITEMS.register("steel_feather",
            () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC), net.minecraft.ChatFormatting.LIGHT_PURPLE));
    /** Vanilla sounds (the Ender Dragon, the Phantom, the Warden, the trident, the breeze), pitched and layered in sounds.json. */
    public static final DeferredHolder<SoundEvent, SoundEvent> AEROCOLOSSUS_AMBIENT = electroniteSound("aerocolossus_ambient"),
            AEROCOLOSSUS_HURT = electroniteSound("aerocolossus_hurt"),
            AEROCOLOSSUS_DEATH = electroniteSound("aerocolossus_death"),
            AEROCOLOSSUS_ROAR = electroniteSound("aerocolossus_roar"),
            AEROCOLOSSUS_WINGS = electroniteSound("aerocolossus_wings"),
            AEROCOLOSSUS_BITE = electroniteSound("aerocolossus_bite"),
            AEROCOLOSSUS_BOOM = electroniteSound("aerocolossus_boom"),
            AEROCOLOSSUS_BLADES = electroniteSound("aerocolossus_blades"),
            AEROCOLOSSUS_DRILL = electroniteSound("aerocolossus_drill"),
            AEROCOLOSSUS_SCREAM = electroniteSound("aerocolossus_scream"),
            AEROCOLOSSUS_TORNADO_SOUND = electroniteSound("aerocolossus_tornado"),
            AEROCOLOSSUS_SOUL_TORNADO = electroniteSound("aerocolossus_soul_tornado"),
            AEROCOLOSSUS_SUMMON = electroniteSound("aerocolossus_summon");
    // ---- Sageki Kyiozaki, an Anomaly, and his Bizarre Amalgam ----
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.SagekiEntity>> SAGEKI = ENTITIES.register("sageki_kyiozaki",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.SagekiEntity::new, MobCategory.MONSTER).sized(4.0F, 5.0F).eyeHeight(4.4F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:sageki_kyiozaki"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.AmalgamEntity>> AMALGAM = ENTITIES.register("amalgam",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.AmalgamEntity::new, MobCategory.MONSTER).sized(3.2F, 3.6F).eyeHeight(3.0F)
                    .clientTrackingRange(16).build("ucdm:amalgam"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.RottenTentacleEntity>> ROTTEN_TENTACLE = ENTITIES.register("rotten_tentacle",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.RottenTentacleEntity>of(net.megonha.ucdm.entity.RottenTentacleEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune()
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:rotten_tentacle"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.BoneSpikeEntity>> BONE_SPIKE = ENTITIES.register("bone_spike",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.BoneSpikeEntity>of(net.megonha.ucdm.entity.BoneSpikeEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).fireImmune()
                    .clientTrackingRange(16).updateInterval(20).build("ucdm:bone_spike"));
    public static final DeferredItem<DeferredSpawnEggItem> SAGEKI_EGG = ITEMS.register("sageki_kyiozaki_spawn_egg",
            () -> new DeferredSpawnEggItem(SAGEKI, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> AMALGAM_EGG = ITEMS.register("amalgam_spawn_egg",
            () -> new DeferredSpawnEggItem(AMALGAM, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    /** The shell of Sageki's Ideal Form: unbreakable, and gone as soon as no domain holds it. */
    public static final DeferredBlock<net.megonha.ucdm.entity.BloodboneBlock> BLOODBONE = BLOCKS.register("bloodbone",
            () -> new net.megonha.ucdm.entity.BloodboneBlock(BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.COLOR_RED)
                    .strength(-1.0F, 3600000.0F).noLootTable().sound(net.minecraft.world.level.block.SoundType.BONE_BLOCK).lightLevel(state -> 3)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).isValidSpawn((state, level, pos, type) -> false)));
    /** Vanilla sounds (the Warden, the Ravager, the Zoglin, slimes, bone blocks, the Ender Dragon's wings), pitched and layered in sounds.json. */
    public static final DeferredHolder<SoundEvent, SoundEvent> SAGEKI_AMBIENT = electroniteSound("sageki_ambient"),
            SAGEKI_HURT = electroniteSound("sageki_hurt"),
            SAGEKI_DEATH = electroniteSound("sageki_death"),
            SAGEKI_ROAR = electroniteSound("sageki_roar"),
            SAGEKI_BITE = electroniteSound("sageki_bite"),
            SAGEKI_SLASH = electroniteSound("sageki_slash"),
            SAGEKI_BONES = electroniteSound("sageki_bones"),
            SAGEKI_SPIKES = electroniteSound("sageki_spikes"),
            SAGEKI_PUDDLE = electroniteSound("sageki_puddle"),
            SAGEKI_WINGS = electroniteSound("sageki_wings"),
            SAGEKI_DOMAIN = electroniteSound("sageki_domain"),
            AMALGAM_AMBIENT = electroniteSound("amalgam_ambient"),
            AMALGAM_HURT = electroniteSound("amalgam_hurt"),
            AMALGAM_DEATH = electroniteSound("amalgam_death"),
            AMALGAM_LAUNCH = electroniteSound("amalgam_launch"),
            AMALGAM_SQUELCH = electroniteSound("amalgam_squelch");
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.CarbonizedEffect> CARBONIZED = MOB_EFFECTS.register("carbonized",
            net.megonha.ucdm.entity.CarbonizedEffect::new);
    public static final DeferredHolder<SoundEvent, SoundEvent> SAUROPHAGANAX_AMBIENT = electroniteSound("saurophaganax_ambient"),
            SAUROPHAGANAX_HURT = electroniteSound("saurophaganax_hurt"),
            SAUROPHAGANAX_DEATH = electroniteSound("saurophaganax_death"),
            SAUROPHAGANAX_ROAR = electroniteSound("saurophaganax_roar"),
            SAUROPHAGANAX_FLAMETHROWER = electroniteSound("saurophaganax_flamethrower"),
            SAUROPHAGANAX_SPIT = electroniteSound("saurophaganax_fireball"),
            SAUROPHAGANAX_MAGMA_IMPACT = electroniteSound("saurophaganax_magma_impact"),
            SAUROPHAGANAX_MAGMA_FALL = electroniteSound("saurophaganax_magma_fall"),
            SAUROPHAGANAX_SCORCHING_FIRE = electroniteSound("saurophaganax_scorching_fire"),
            SAUROPHAGANAX_SUN = electroniteSound("saurophaganax_sun"),
            SAUROPHAGANAX_WIND = electroniteSound("saurophaganax_wind"),
            SAUROPHAGANAX_VANISH = electroniteSound("saurophaganax_vanish"),
            SAUROPHAGANAX_DASH = electroniteSound("saurophaganax_dash");
    // ---- Xal'thurion, the Elder of Humanity ----
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.XalthurionEntity>> XALTHURION = ENTITIES.register("xalthurion",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.XalthurionEntity::new, MobCategory.MONSTER).sized(4.4F, 11.8F).eyeHeight(10.4F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:xalthurion"));
    /** What his skills leave, and his human faces. */
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.XalWorkEntity>> XAL_WORK = ENTITIES.register("xal_work",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.XalWorkEntity>of(net.megonha.ucdm.entity.XalWorkEntity::new, MobCategory.MISC).sized(1, 1).fireImmune().noSummon().clientTrackingRange(10).updateInterval(1).build("ucdm:xal_work"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.XalAvatarEntity>> XAL_AVATAR = ENTITIES.register("xal_avatar",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.XalAvatarEntity>of(net.megonha.ucdm.entity.XalAvatarEntity::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.62F).fireImmune().noSummon().clientTrackingRange(10).updateInterval(2).build("ucdm:xal_avatar"));
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.minecraft.world.effect.MobEffect> MIND_CONTROL = MOB_EFFECTS.register("mind_control", net.megonha.ucdm.entity.XalthurionEffect::control),
            TERROR = MOB_EFFECTS.register("terror", net.megonha.ucdm.entity.XalthurionEffect::terror), CRUSHED = MOB_EFFECTS.register("crushed", net.megonha.ucdm.entity.XalthurionEffect::crushed);
    public static final DeferredItem<DeferredSpawnEggItem> XALTHURION_EGG = ITEMS.register("xalthurion_spawn_egg",
            () -> new DeferredSpawnEggItem(XALTHURION, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<Item> XALTHURION_HORN = ITEMS.register("xalthurion_horn",
            () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant(), net.minecraft.ChatFormatting.GOLD));
    public static final DeferredHolder<SoundEvent, SoundEvent> XALTHURION_LAUGH = electroniteSound("xalthurion_laugh"), XALTHURION_HURT = electroniteSound("xalthurion_hurt"),
            XALTHURION_DEATH_RAY = electroniteSound("xalthurion_death_ray"), XALTHURION_BLAST = electroniteSound("xalthurion_blast"),
            XALTHURION_TELEKINESIS = electroniteSound("xalthurion_telekinesis"), XALTHURION_PENTAGON = electroniteSound("xalthurion_pentagon"),
            XALTHURION_LEAP = electroniteSound("xalthurion_leap"), XALTHURION_SLASH = electroniteSound("xalthurion_slash"),
            XALTHURION_ROAR = electroniteSound("xalthurion_roar"), XALTHURION_PALMS = electroniteSound("xalthurion_palms"), XALTHURION_CONTROL = electroniteSound("xalthurion_control"),
            XALTHURION_VANISH = electroniteSound("xalthurion_vanish"), XALTHURION_CHAINS = electroniteSound("xalthurion_chains"), XALTHURION_REWIND = electroniteSound("xalthurion_rewind");
    public static final DeferredHolder<SoundEvent, SoundEvent> KING_LURKER_AMBIENT = electroniteSound("king_lurker_ambient"), KING_LURKER_HURT = electroniteSound("king_lurker_hurt"),
            KING_LURKER_ROAR = electroniteSound("king_lurker_roar"), KING_LURKER_FIELD = electroniteSound("king_lurker_field"), KING_LURKER_GAMMA = electroniteSound("king_lurker_gamma"),
            KING_LURKER_LEAP = electroniteSound("king_lurker_leap"), KING_LURKER_BLAST = electroniteSound("king_lurker_blast"),
            MEGAHORN_AMBIENT = electroniteSound("megahorn_ambient"), MEGAHORN_HURT = electroniteSound("megahorn_hurt"), MEGAHORN_BUZZ = electroniteSound("megahorn_buzz"),
            MEGAHORN_MISSILE_LAUNCH = electroniteSound("megahorn_missile"), MEGAHORN_SPRAY = electroniteSound("megahorn_spray"), MEGAHORN_STEP = electroniteSound("megahorn_step"), MEGAHORN_PUNCH = electroniteSound("megahorn_punch"),
            MEGAHORN_SLASH = electroniteSound("megahorn_slash"), MEGAHORN_CLANG = electroniteSound("megahorn_clang"), MEGAHORN_TAKEOFF = electroniteSound("megahorn_takeoff"), MEGAHORN_LAND = electroniteSound("megahorn_land"),
            MEGAHORN_CRACK = electroniteSound("megahorn_crack"), MEGAHORN_DEATH = electroniteSound("megahorn_death");
    public static final DeferredItem<DeferredSpawnEggItem> VANKYU_EGG = ITEMS.register("vankyu_spawn_egg",
            () -> new DeferredSpawnEggItem(VANKYU, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.NexusDrakeEntity>> NEXUS_DRAKE = ENTITIES.register("nexus_drake",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.NexusDrakeEntity::new, MobCategory.MONSTER).sized(3.0F, 9.4F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:nexus_drake"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.NexusDroneEntity>> NEXUS_DRONE = ENTITIES.register("nexus_drone",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.NexusDroneEntity::new, MobCategory.MONSTER).sized(0.9F, 0.6F).fireImmune()
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:nexus_drone"));
    // --- Vortex Labs ---
    public static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredBlock<net.megonha.ucdm.block.VortexComputerBlock> VORTEX_COMPUTER = BLOCKS.register("vortex_computer",
            () -> new net.megonha.ucdm.block.VortexComputerBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK)
                    .strength(3.5F, 6).noOcclusion().lightLevel(state -> 7).mapColor(net.minecraft.world.level.material.MapColor.SNOW)));
    public static final DeferredItem<BlockItem> VORTEX_COMPUTER_ITEM = ITEMS.registerSimpleBlockItem(VORTEX_COMPUTER);
    public static final DeferredBlock<net.megonha.ucdm.block.ServerRackBlock> VORTEX_SERVER_RACK = BLOCKS.register("vortex_server_rack",
            () -> new net.megonha.ucdm.block.ServerRackBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK)
                    .strength(3.5F, 6).lightLevel(state -> 4).mapColor(net.minecraft.world.level.material.MapColor.COLOR_PURPLE)));
    public static final DeferredItem<BlockItem> VORTEX_SERVER_RACK_ITEM = ITEMS.registerSimpleBlockItem(VORTEX_SERVER_RACK);
    public static final DeferredBlock<net.megonha.ucdm.block.SupercomputerBlock> SUPERCOMPUTER = BLOCKS.register("supercomputer",
            () -> new net.megonha.ucdm.block.SupercomputerBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK)
                    .strength(-1, 3600000).noLootTable().noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(net.megonha.ucdm.block.SupercomputerBlock.POWERED) ? 12 : 3).mapColor(net.minecraft.world.level.material.MapColor.SNOW)));
    public static final DeferredItem<net.minecraft.world.item.DoubleHighBlockItem> SUPERCOMPUTER_ITEM = ITEMS.register("supercomputer",
            () -> new net.minecraft.world.item.DoubleHighBlockItem(SUPERCOMPUTER.get(), new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<net.megonha.ucdm.block.SupercomputerBlockEntity>> SUPERCOMPUTER_ENTITY =
            BLOCK_ENTITIES.register("supercomputer", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(net.megonha.ucdm.block.SupercomputerBlockEntity::new, SUPERCOMPUTER.get()).build(null));
    public static final DeferredHolder<net.minecraft.world.level.levelgen.feature.Feature<?>, net.megonha.ucdm.entity.VortexLabFeature> VORTEX_LAB = FEATURES.register("vortex_lab", net.megonha.ucdm.entity.VortexLabFeature::new);
    public static final DeferredItem<DeferredSpawnEggItem> NEXUS_DRAKE_EGG = ITEMS.register("nexus_drake_spawn_egg",
            () -> new DeferredSpawnEggItem(NEXUS_DRAKE, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    // --- Monster Update ---
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.RepolhisoEntity>> REPOLHISO = ENTITIES.register("repolhiso",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.RepolhisoEntity::new, MobCategory.CREATURE).sized(0.65F, 0.9F).eyeHeight(0.55F)
                    .clientTrackingRange(16).build("ucdm:repolhiso"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.AbacaxitosEntity>> ABACAXITOS = ENTITIES.register("abacaxitos",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.AbacaxitosEntity::new, MobCategory.CREATURE).sized(1.0F, 2.25F).eyeHeight(1.6F)
                    .clientTrackingRange(16).build("ucdm:abacaxitos"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.ChupacabraEntity>> CHUPACABRA = ENTITIES.register("chupacabra",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.ChupacabraEntity::new, MobCategory.MONSTER).sized(1.3F, 1.9F).eyeHeight(1.45F)
                    .clientTrackingRange(16).build("ucdm:chupacabra"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.HarkerEntity>> HARKER = ENTITIES.register("harker",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.HarkerEntity::new, MobCategory.MONSTER).sized(1.3F, 1.65F).eyeHeight(1.33F)
                    .clientTrackingRange(16).build("ucdm:harker"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.GrimLurkerEntity>> GRIM_LURKER = ENTITIES.register("grim_lurker",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.GrimLurkerEntity::new, MobCategory.MONSTER).sized(2.4F, 2.6F).eyeHeight(2.5F)
                    .clientTrackingRange(16).build("ucdm:grim_lurker"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.PoisonSpitEntity>> POISON_SPIT = ENTITIES.register("poison_spit",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.PoisonSpitEntity>of(net.megonha.ucdm.entity.PoisonSpitEntity::new, MobCategory.MISC).sized(0.4F, 0.4F)
                    .clientTrackingRange(8).updateInterval(1).build("ucdm:poison_spit"));
    // ---- Monster Update II ----
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.BogarasEntity>> BOGARAS = ENTITIES.register("bogaras",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.BogarasEntity::new, MobCategory.MONSTER).sized(2.4F, 3.4F).eyeHeight(3.1F)
                    .clientTrackingRange(16).build("ucdm:bogaras"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.KokoSekoEntity>> KOKO_SEKO = ENTITIES.register("koko_seko",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.KokoSekoEntity::new, MobCategory.CREATURE).sized(0.8F, 1.3F).eyeHeight(1.1F)
                    .clientTrackingRange(10).build("ucdm:koko_seko"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.JumpyLurkerEntity>> JUMPY_LURKER = ENTITIES.register("jumpy_lurker",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.JumpyLurkerEntity::new, MobCategory.MONSTER).sized(1.2F, 1.4F).eyeHeight(1.25F)
                    .clientTrackingRange(16).build("ucdm:jumpy_lurker"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.PancakeEntity>> PANCAKE_MONSTER = ENTITIES.register("pancake",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.PancakeEntity::new, MobCategory.MONSTER).sized(2.2F, 4.2F).eyeHeight(3.6F)
                    .clientTrackingRange(16).build("ucdm:pancake"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.SukitoEntity>> SUKITO = ENTITIES.register("sukito",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.SukitoEntity::new, MobCategory.MONSTER).sized(0.8F, 1.9F).eyeHeight(1.5F)
                    .clientTrackingRange(16).build("ucdm:sukito"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.IceCubeEntity>> ICE_CUBE = ENTITIES.register("ice_cube",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.IceCubeEntity>of(net.megonha.ucdm.entity.IceCubeEntity::new, MobCategory.MISC).sized(0.4F, 0.4F)
                    .clientTrackingRange(8).updateInterval(1).build("ucdm:ice_cube"));
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.ParalysisEffect> PARALYSIS = MOB_EFFECTS.register("paralysis",
            net.megonha.ucdm.entity.ParalysisEffect::new);
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.AntidoteEffect> ANTIDOTE = MOB_EFFECTS.register("antidote",
            net.megonha.ucdm.entity.AntidoteEffect::new);
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.BananaVigorEffect> BANANA_VIGOR = MOB_EFFECTS.register("banana_vigor",
            net.megonha.ucdm.entity.BananaVigorEffect::new);
    // Chemical U Update: Upscale (from four scales and fragments) + Potion of Strength II in a brewing stand = Chemical U
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.CosmicTranscendenceEffect> COSMIC_TRANSCENDENCE = MOB_EFFECTS.register("cosmic_transcendence",
            net.megonha.ucdm.entity.CosmicTranscendenceEffect::new);
    public static final DeferredItem<Item> UPSCALE = ITEMS.registerSimpleItem("upscale", new Item.Properties().rarity(net.minecraft.world.item.Rarity.RARE));
    public static final DeferredItem<net.megonha.ucdm.item.ChemicalUItem> CHEMICAL_U = ITEMS.register("chemical_u",
            () -> new net.megonha.ucdm.item.ChemicalUItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
    /** The spring of its legs: it brews leaping, as a rabbit's foot does. */
    public static final DeferredItem<Item> JUMPY_LURKER_TENDON = ITEMS.registerSimpleItem("jumpy_lurker_tendon");
    public static final DeferredRegister<net.minecraft.world.item.alchemy.Potion> POTIONS = DeferredRegister.create(Registries.POTION, MODID);
    public static final DeferredHolder<net.minecraft.world.item.alchemy.Potion, net.minecraft.world.item.alchemy.Potion> PARALYSIS_POTION = POTIONS.register("paralysis",
            () -> new net.minecraft.world.item.alchemy.Potion("paralysis", new net.minecraft.world.effect.MobEffectInstance(PARALYSIS, 200)));
    public static final DeferredHolder<net.minecraft.world.item.alchemy.Potion, net.minecraft.world.item.alchemy.Potion> LONG_PARALYSIS_POTION = POTIONS.register("long_paralysis",
            () -> new net.minecraft.world.item.alchemy.Potion("paralysis", new net.minecraft.world.effect.MobEffectInstance(PARALYSIS, 400)));
    public static final DeferredHolder<net.minecraft.world.item.alchemy.Potion, net.minecraft.world.item.alchemy.Potion> TOXIC_PARALYSIS_POTION = POTIONS.register("toxic_paralysis",
            () -> new net.minecraft.world.item.alchemy.Potion("toxic_paralysis", new net.minecraft.world.effect.MobEffectInstance(PARALYSIS, 160),
                    new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 300, 1)));
    public static final DeferredItem<Item> BOGARAS_SCALE = ITEMS.registerSimpleItem("bogaras_scale");
    public static final DeferredItem<net.megonha.ucdm.item.FertilizerItem> FERTILIZER = ITEMS.register("fertilizer", () -> new net.megonha.ucdm.item.FertilizerItem(new Item.Properties()));
    /** From inside a Megahorn's forearm, now and then: with paper and gunpowder it makes the violet rockets. */
    public static final DeferredItem<Item> PROPULSION_GLAND = ITEMS.registerSimpleItem("propulsion_gland", new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON));
    public static final DeferredItem<net.megonha.ucdm.item.VioletRocketItem> VIOLET_ROCKET = ITEMS.register("violet_rocket", () -> new net.megonha.ucdm.item.VioletRocketItem(new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)
            .component(net.minecraft.core.component.DataComponents.FIREWORKS, new net.minecraft.world.item.component.Fireworks(net.megonha.ucdm.item.VioletRocketItem.FLIGHT, java.util.List.of()))));
    /** From the sail of a Bananosaurus, now and then: with a banana and milk it makes the shake. */
    public static final DeferredItem<Item> SAIL_SPINE = ITEMS.registerSimpleItem("sail_spine", new Item.Properties());
    public static final DeferredItem<net.megonha.ucdm.item.BananaShakeItem> BANANA_SHAKE = ITEMS.register("banana_shake", () -> new net.megonha.ucdm.item.BananaShakeItem(new Item.Properties()
            .stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON).food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(6).saturationModifier(0.6F).alwaysEdible()
                    .usingConvertsTo(net.minecraft.world.item.Items.GLASS_BOTTLE).effect(() -> new net.minecraft.world.effect.MobEffectInstance(BANANA_VIGOR, net.megonha.ucdm.item.BananaShakeItem.VIGOR_TICKS), 1).build())));
    public static final DeferredItem<net.megonha.ucdm.item.OrangeJuiceItem> ORANGE_JUICE = ITEMS.register("orange_juice", () -> new net.megonha.ucdm.item.OrangeJuiceItem(new Item.Properties()
            .stacksTo(16).food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(4).saturationModifier(0.6F).alwaysEdible()
                    .usingConvertsTo(net.minecraft.world.item.Items.GLASS_BOTTLE).build())));
    public static final DeferredItem<Item> PANCAKE = ITEMS.register("pancake", () -> new Item(new Item.Properties()
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(6).saturationModifier(0.8F).build())));
    public static final DeferredItem<net.megonha.ucdm.item.PancakeAxeItem> PANCAKE_AXE = ITEMS.register("pancake_axe", () -> new net.megonha.ucdm.item.PancakeAxeItem(new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> BOGARAS_EGG = ITEMS.register("bogaras_spawn_egg", () -> new DeferredSpawnEggItem(BOGARAS, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> KOKO_SEKO_EGG = ITEMS.register("koko_seko_spawn_egg", () -> new DeferredSpawnEggItem(KOKO_SEKO, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> JUMPY_LURKER_EGG = ITEMS.register("jumpy_lurker_spawn_egg", () -> new DeferredSpawnEggItem(JUMPY_LURKER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> PANCAKE_EGG = ITEMS.register("pancake_spawn_egg", () -> new DeferredSpawnEggItem(PANCAKE_MONSTER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> SUKITO_EGG = ITEMS.register("sukito_spawn_egg", () -> new DeferredSpawnEggItem(SUKITO, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    // Both are planted like carrots: cabbages grow in rows, pineapples on a bromeliad that keeps fruiting.
    public static final DeferredBlock<net.megonha.ucdm.block.CabbageCropBlock> CABBAGE_CROP = BLOCKS.register("cabbages",
            () -> new net.megonha.ucdm.block.CabbageCropBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.CARROTS)));
    public static final DeferredBlock<net.megonha.ucdm.block.PineappleBromeliadBlock> PINEAPPLE_BROMELIAD = BLOCKS.register("pineapple_bromeliad",
            () -> new net.megonha.ucdm.block.PineappleBromeliadBlock(BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.CARROTS)));
    public static final DeferredItem<Item> CABBAGE = ITEMS.register("cabbage", () -> new net.minecraft.world.item.ItemNameBlockItem(CABBAGE_CROP.get(), new Item.Properties()
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(3).saturationModifier(0.6F).build())));
    public static final DeferredItem<Item> ORANGE = ITEMS.registerSimpleItem("orange", new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(4).saturationModifier(0.3F).build()));
    /** From the belly of a Terrashark: four make a diamond. */
    public static final DeferredItem<Item> DIAMOND_FRAGMENT = ITEMS.registerSimpleItem("diamond_fragment", new Item.Properties());
    /** A plume of a Speedon, and the storm it puts in a bottle. */
    public static final DeferredItem<Item> SPEEDON_PLUME = ITEMS.registerSimpleItem("speedon_plume", new Item.Properties());
    public static final DeferredItem<net.megonha.ucdm.item.StormBottleItem> STORM_BOTTLE = ITEMS.register("storm_bottle", () -> new net.megonha.ucdm.item.StormBottleItem(new Item.Properties()
            .stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    /** The fang of the alpha of a pack of Harkers, and the whistle that calls the tame ones. */
    public static final DeferredItem<Item> ALPHA_FANG = ITEMS.registerSimpleItem("alpha_fang", new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON));
    public static final DeferredItem<net.megonha.ucdm.item.AlphaWhistleItem> ALPHA_WHISTLE = ITEMS.register("alpha_whistle", () -> new net.megonha.ucdm.item.AlphaWhistleItem(new Item.Properties()
            .stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    /** The leaves of a Snakarrot, and the broth they make with a carrot. */
    public static final DeferredItem<Item> SNAKARROT_GREENS = ITEMS.registerSimpleItem("snakarrot_greens", new Item.Properties());
    public static final DeferredItem<net.megonha.ucdm.item.GreensBrothItem> GREENS_BROTH = ITEMS.register("greens_broth", () -> new net.megonha.ucdm.item.GreensBrothItem(new Item.Properties()
            .stacksTo(1).food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(6).saturationModifier(0.6F).alwaysEdible().usingConvertsTo(net.minecraft.world.item.Items.BOWL)
                    .effect(() -> new net.minecraft.world.effect.MobEffectInstance(ANTIDOTE, net.megonha.ucdm.item.GreensBrothItem.WARD_TICKS), 1).build())));
    public static final DeferredItem<Item> PINEAPPLE = ITEMS.register("pineapple", () -> new net.minecraft.world.item.ItemNameBlockItem(PINEAPPLE_BROMELIAD.get(), new Item.Properties()
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build())));
    public static final DeferredItem<Item> CHUPACABRA_FANG = ITEMS.registerSimpleItem("chupacabra_fang");
    public static final DeferredItem<net.megonha.ucdm.item.ChupacabraDaggerItem> CHUPACABRA_DAGGER = ITEMS.register("chupacabra_dagger", net.megonha.ucdm.item.ChupacabraDaggerItem::new);
    public static final DeferredItem<net.megonha.ucdm.item.FieldGuideItem> FIELD_GUIDE = ITEMS.register("field_guide",
            () -> new net.megonha.ucdm.item.FieldGuideItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<DeferredSpawnEggItem> REPOLHISO_EGG = ITEMS.register("repolhiso_spawn_egg", () -> new DeferredSpawnEggItem(REPOLHISO, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> ABACAXITOS_EGG = ITEMS.register("abacaxitos_spawn_egg", () -> new DeferredSpawnEggItem(ABACAXITOS, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> CHUPACABRA_EGG = ITEMS.register("chupacabra_spawn_egg", () -> new DeferredSpawnEggItem(CHUPACABRA, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> HARKER_EGG = ITEMS.register("harker_spawn_egg", () -> new DeferredSpawnEggItem(HARKER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> GRIM_LURKER_EGG = ITEMS.register("grim_lurker_spawn_egg", () -> new DeferredSpawnEggItem(GRIM_LURKER, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));

    /**
     * Spawn eggs from the creature with the least health to the one with the most (base health, as configured for the
     * bosses), the one with less damage first when two have the same health.
     */
    public static <T extends java.util.function.Supplier<? extends DeferredSpawnEggItem>> java.util.List<T> byHealth(java.util.List<T> eggs) {
        java.util.function.ToDoubleFunction<T> health = egg -> stat(egg, Attributes.MAX_HEALTH), damage = egg -> stat(egg, Attributes.ATTACK_DAMAGE);
        return eggs.stream().sorted(java.util.Comparator.comparingDouble(health).thenComparingDouble(damage)).toList();
    }
    @SuppressWarnings("unchecked")
    private static double stat(java.util.function.Supplier<? extends DeferredSpawnEggItem> egg, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        var type = (EntityType<? extends net.minecraft.world.entity.LivingEntity>) egg.get().getType(egg.get().getDefaultInstance());
        if (!net.minecraft.world.entity.ai.attributes.DefaultAttributes.hasSupplier(type)) return 0;
        var supplier = net.minecraft.world.entity.ai.attributes.DefaultAttributes.getSupplier(type);
        return supplier.hasAttribute(attribute) ? supplier.getBaseValue(attribute) : 0;
    }
    private static DeferredHolder<SoundEvent, SoundEvent> electroniteSound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MODID, name)));
    }

    public UCDM(IEventBus bus, net.neoforged.fml.ModContainer container) {
        bus.addListener(Config::upgrade);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, Config.SPEC, "ucdm-bosses.toml");
        BLOCKS.register(bus);
        ITEMS.register(bus);
        // 0.32.0: the Pentagon demons' trophies became totems and the electric fin became the Bogaras scale; the old
        // items already in worlds turn into the new ones. 0.42.0: the Arkarnis fang became its claw.
        for (String[] alias : new String[][] {{"kakareko_eye", "kakareko_totem"}, {"gold_coin", "penasyd_totem"}, {"black_blood_flask", "scathrax_totem"},
                {"dryoskel_seed", "dryoskel_totem"}, {"electric_fin", "bogaras_scale"}, {"arkarnis_fang", "arkarnis_claw"}})
            ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(MODID, alias[0]), ResourceLocation.fromNamespaceAndPath(MODID, alias[1]));
        BLOCK_ENTITIES.register(bus);
        net.megonha.ucdm.block.KakarekoPlush.register(bus);
        net.megonha.ucdm.trap.CageTraps.register(bus);
        net.megonha.ucdm.block.MoltenGold.register(bus);
        net.megonha.ucdm.ritual.BloodPentagram.register(bus);
        ENTITIES.register(bus);
        UCDMTabs.register(bus);
        SOUNDS.register(bus);
        MOB_EFFECTS.register(bus);
        POTIONS.register(bus);
        FEATURES.register(bus);
        PARTICLES.register(bus);
        net.megonha.ucdm.item.FlippersItem.init();
        net.megonha.ucdm.item.LurkerBootsItem.init();
        net.megonha.ucdm.item.FlighterWingsItem.init();
        ARMOR_MATERIALS.register(bus);
        net.megonha.ucdm.tech.TechContent.register(bus);
        net.megonha.ucdm.material.Materials.register(bus);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.material.WornGear::tick);
        net.megonha.ucdm.entity.MonsterUpdate3.register(bus);
        net.megonha.ucdm.entity.MonsterUpdate4.register(bus);
        net.megonha.ucdm.entity.MonsterUpdate5.register(bus);
        net.megonha.ucdm.entity.MonsterUpdate6.register(bus);
        net.megonha.ucdm.entity.MonsterUpdate7.register(bus);
        net.megonha.ucdm.entity.MonsterUpdate8.register(bus);
        net.megonha.ucdm.entity.MonsterUpdate11.register(bus);
        net.megonha.ucdm.entity.BossUpdate.register(bus);
        net.megonha.ucdm.ritual.Summons.register(bus);
        net.megonha.ucdm.lab.MaximusLab.register(bus);
        net.megonha.ucdm.arsenal.Arsenal.register(bus);
        net.megonha.ucdm.structure.ChupacabraDenStructure.register(bus);
        net.megonha.ucdm.structure.LurkerNestStructure.register(bus);
        net.megonha.ucdm.structure.SurfaceSiteStructure.register(bus);
        net.megonha.ucdm.structure.CaveSiteStructure.register(bus);
        net.megonha.ucdm.structure.CandyBlocks.register(bus);
        net.megonha.ucdm.structure.NestBlocks.register(bus);
        net.megonha.ucdm.structure.LairBlocks.register(bus);
        net.megonha.ucdm.structure.WorksBlocks.register(bus);
        net.megonha.ucdm.fluid.Liquids.register(bus);
        net.megonha.ucdm.structure.MonsterEgg.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(this::setup);
        bus.addListener(this::payloads);
        bus.addListener(this::capabilities);
        if (net.neoforged.neoforge.gametest.GameTestHooks.isGametestEnabled()) NeoForge.EVENT_BUS.addListener(GameTestPlayers::tick);
        net.megonha.ucdm.entity.MegahornRules.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(RustRitual::entityTick);
        NeoForge.EVENT_BUS.addListener(RustRitual::golemStruck);
        NeoForge.EVENT_BUS.addListener(RustRitual::startTracking);
        NeoForge.EVENT_BUS.addListener(DreadController::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.WallBreaking::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.Hatchling::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.Hatchling::damage);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.Hatchling::drops);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.Hatchling::experience);
        NeoForge.EVENT_BUS.addListener(GaiaSongController::tick);
        NeoForge.EVENT_BUS.addListener(MonochromaticSupremacy::beforeMobTick);
        NeoForge.EVENT_BUS.addListener(MonochromaticSupremacy::afterMobTick);
        NeoForge.EVENT_BUS.addListener(MonochromaticSupremacy::forbidMobDamage);
        NeoForge.EVENT_BUS.addListener(MonochromaticSupremacy::rejectTargetChange);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PenasydGold::onDeath);
        NeoForge.EVENT_BUS.addListener(PenasydGold::onDrops);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.PenasydTheft::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, net.megonha.ucdm.entity.PenasydTheft::died);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.Gilding::strike);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, KakarekoEntity::onDeath);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, KakarekoEntity::onDrops);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, KakarekoEntity::onExperience);
        NeoForge.EVENT_BUS.addListener(KakarekoEntity::strikeInParalysis);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.NightmareFear::wounded);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.NightmareFear::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.NightmareFear::left);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, NightmareRealm::diedDreaming);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, NightmareRealm::keepsDrops);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, NightmareRealm::keepsExperience);
        NeoForge.EVENT_BUS.addListener(NightmareRealm::wakesWithEverything);
        NeoForge.EVENT_BUS.addListener(NightmareRealm::wakeUp);
        NeoForge.EVENT_BUS.addListener(NightmareRealm::playerTick);
        NeoForge.EVENT_BUS.addListener(VankyuAura::rejectTargetChange);
        NeoForge.EVENT_BUS.addListener(VankyuAura::afterMobTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.MothokEntity::onDamageDealt);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.LushfiendCall::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.LushfiendCall::friendlyFire);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.megonha.ucdm.entity.MothokEntity::onKill);
        // Mater Natura Gaia comes only through the Altar do Bosque (ritual/GroveAltar).
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.ritual.GroveAltar::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.ritual.GroveAltar::login);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.ritual.GroveAltar::clone);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.ritual.GoldRitual::ignite);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.ritual.GoldRitual::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.ritual.GoldRitual::forget);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.item.SauronEquipment::invulnerability);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.item.SauronEquipment::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.ElectroniteCall::tridentThrown);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.ElectroniteCall::playerTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.PyrotitanCall::iceTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.PyrotitanCall::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.Paralysis::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.Paralysis::blockMelee);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.Paralysis::shorten);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.ElectroniteEntity::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.RegenerativeBondEffect::onHeal);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.megonha.ucdm.entity.ScathraxEntity::onDeath);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.megonha.ucdm.entity.SagekiRules::onDeath);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, net.megonha.ucdm.entity.BossProgression::guard);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.BossProgression::remember);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.megonha.ucdm.entity.BossProgression::credit);   // only deaths nobody cancelled
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, net.megonha.ucdm.entity.BossProgression::eggs);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.BossProgression::login);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.BossProgression::earned);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.SagekiRules::protectCourt);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.megonha.ucdm.ritual.BloodPentagram::sacrifice);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.ritual.BloodPentagram::tick);
        NeoForge.EVENT_BUS.addListener(Config::joined);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.item.FieldGuideItem::playerJoined);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.FieldGuideDiscovery::playerJoined);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.FieldGuideDiscovery::playerTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.megonha.ucdm.entity.FieldGuideDiscovery::onDeath);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.MonsterUpdate::lifesteal);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.CaveLocator::register);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.DryoskelRules::minionTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.DryoskelRegrowth::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.PlantedSeedEffect::expired);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.item.RustGemItem::tick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) -> net.megonha.ucdm.item.RustGemItem.clear());
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.DryoskelRules::targetChange);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.DryoskelRules::friendlyFire);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.DryoskelRules::projectileImpact);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.KingLurkerRules::targetChange);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.KingLurkerRules::afterMobTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.KingLurkerRules::minionTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.KingLurkerRules::usurperTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, net.megonha.ucdm.entity.KingLurkerRules::fieldBlock);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.KingLurkerRules::minionHurt);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.KingLurkerRules::projectileImpact);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.tech.ComputerGps::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.tech.ComputerGps::login);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.XalthurionRules::targetChange);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.XalthurionRules::afterMobTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.XalthurionRules::servantTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.XalthurionRules::fearfulBlow);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, net.megonha.ucdm.entity.XalthurionRules::servantDeath);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, net.megonha.ucdm.entity.Onslaught::pierce);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, net.megonha.ucdm.entity.PrimordialEnergy::resist);   // after what armour let through, before the caps
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, net.megonha.ucdm.entity.PrimordialEnergy::begins);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.megonha.ucdm.entity.PrimordialEnergy::ends);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, net.megonha.ucdm.entity.UniversalRules::percentDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.megonha.ucdm.entity.UniversalRules::damageCap);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.megonha.ucdm.entity.UniversalRules::finiteDamage);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.UniversalRules::endTheBroken);
        bus.addListener(net.megonha.ucdm.entity.MonsterUpdate::spawnPlacements);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.MonsterUpdate::pack);
        NeoForge.EVENT_BUS.addListener(this::brewing);
    }

    /** Electric fins brew paralysis (and poison from thick potions); spider eyes make it toxic, redstone makes it last. */
    private void brewing(net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent event) {
        var builder = event.getBuilder();
        builder.addMix(net.minecraft.world.item.alchemy.Potions.AWKWARD, BOGARAS_SCALE.get(), PARALYSIS_POTION);
        builder.addRecipe(new net.megonha.ucdm.item.ChemicalUBrewing());
        builder.addMix(net.minecraft.world.item.alchemy.Potions.AWKWARD, JUMPY_LURKER_TENDON.get(), net.minecraft.world.item.alchemy.Potions.LEAPING);   // in place of the rabbit's foot
        builder.addMix(net.minecraft.world.item.alchemy.Potions.THICK, BOGARAS_SCALE.get(), net.minecraft.world.item.alchemy.Potions.POISON);
        builder.addMix(PARALYSIS_POTION, net.minecraft.world.item.Items.REDSTONE, LONG_PARALYSIS_POTION);
        builder.addMix(PARALYSIS_POTION, net.minecraft.world.item.Items.SPIDER_EYE, TOXIC_PARALYSIS_POTION);
    }

    private void payloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("25");
        registrar.playToClient(net.megonha.ucdm.network.GoldChallengePromptPayload.TYPE, net.megonha.ucdm.network.GoldChallengePromptPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.ZasworderClientPayloads.openGoldChallenge()));
        registrar.playToServer(net.megonha.ucdm.network.GoldChallengeAnswerPayload.TYPE, net.megonha.ucdm.network.GoldChallengeAnswerPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) net.megonha.ucdm.ritual.GoldRitual.answer(player, payload.accepted());
                }));
        registrar.playToClient(net.megonha.ucdm.network.RustedGolemPayload.TYPE, net.megonha.ucdm.network.RustedGolemPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.RustedGolemLayer.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.BossBarStylePayload.TYPE, net.megonha.ucdm.network.BossBarStylePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.BossBarStyles.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.BossBarAdaptationPayload.TYPE, net.megonha.ucdm.network.BossBarAdaptationPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.BossBarStyles.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.ElectroniteArcPayload.TYPE, net.megonha.ucdm.network.ElectroniteArcPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.ElectroniteEffects.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.EnergySpherePayload.TYPE, net.megonha.ucdm.network.EnergySpherePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.ElectroniteEffects.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.NecromancyMarkPayload.TYPE, net.megonha.ucdm.network.NecromancyMarkPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.NecromancyRender.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.PyrotitanEffectPayload.TYPE, net.megonha.ucdm.network.PyrotitanEffectPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.PyrotitanEffects.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.AerocolossusEffectPayload.TYPE, net.megonha.ucdm.network.AerocolossusEffectPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.AerocolossusEffects.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.PyrotitanShakePayload.TYPE, net.megonha.ucdm.network.PyrotitanShakePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.CameraShake.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.TerrorPayload.TYPE, net.megonha.ucdm.network.TerrorPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.TerrorShiver.receive(payload)));
        registrar.playToServer(net.megonha.ucdm.network.ComputerActionPayload.TYPE, net.megonha.ucdm.network.ComputerActionPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player && player.blockPosition().closerThan(payload.pos(), 8)
                            && player.level().getBlockEntity(payload.pos()) instanceof net.megonha.ucdm.tech.ComputerBlockEntity computer)
                        computer.act(player, payload.kind(), payload.args() == null ? new net.minecraft.nbt.CompoundTag() : payload.args());
                }));
        registrar.playToClient(net.megonha.ucdm.network.ComputerStatePayload.TYPE, net.megonha.ucdm.network.ComputerStatePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.computer.ComputerClient.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.ComputerMapPayload.TYPE, net.megonha.ucdm.network.ComputerMapPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.computer.ComputerClient.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.GpsTargetPayload.TYPE, net.megonha.ucdm.network.GpsTargetPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.computer.GpsHud.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.ForceFieldPayload.TYPE, net.megonha.ucdm.network.ForceFieldPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.ElectroniteEffects.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.GaiaChallengePromptPayload.TYPE, net.megonha.ucdm.network.GaiaChallengePromptPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.ZasworderClientPayloads.openGaiaChallenge()));
        registrar.playToServer(net.megonha.ucdm.network.GaiaChallengeAnswerPayload.TYPE, net.megonha.ucdm.network.GaiaChallengeAnswerPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) net.megonha.ucdm.ritual.GroveAltar.answer(player, payload.accepted());
                }));
        registrar.playToClient(net.megonha.ucdm.network.ScathraxChallengePromptPayload.TYPE, net.megonha.ucdm.network.ScathraxChallengePromptPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.ZasworderClientPayloads.openScathraxChallenge()));
        registrar.playToServer(net.megonha.ucdm.network.ScathraxChallengeAnswerPayload.TYPE, net.megonha.ucdm.network.ScathraxChallengeAnswerPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) net.megonha.ucdm.ritual.BloodPentagram.answer(player, payload.accepted());
                }));
        registrar.playToClient(net.megonha.ucdm.network.DryoskelChallengePromptPayload.TYPE, net.megonha.ucdm.network.DryoskelChallengePromptPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.ZasworderClientPayloads.openDryoskelChallenge()));
        registrar.playToServer(net.megonha.ucdm.network.DryoskelChallengeAnswerPayload.TYPE, net.megonha.ucdm.network.DryoskelChallengeAnswerPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) net.megonha.ucdm.ritual.DryoskelCall.answer(player, payload.accepted());
                }));
        registrar.playToClient(DreadLookPayload.TYPE, DreadLookPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.ZasworderClientPayloads.dread(payload)));
        registrar.playToClient(SlashVisualPayload.TYPE, SlashVisualPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.SlashVisualRenderer.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.RustPortalPayload.TYPE, net.megonha.ucdm.network.RustPortalPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.RustPortalRenderer.receive(payload)));
        registrar.playToClient(SolarBeamPayload.TYPE, SolarBeamPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.SolarBeamRenderer.receive(payload)));
        registrar.playToClient(ChromaticBeamPayload.TYPE, ChromaticBeamPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.SolarBeamRenderer.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.PrismBeamPayload.TYPE, net.megonha.ucdm.network.PrismBeamPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.LightEffects.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.LightMarkPayload.TYPE, net.megonha.ucdm.network.LightMarkPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.LightEffects.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.MonochromeWorldPayload.TYPE, net.megonha.ucdm.network.MonochromeWorldPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.MonochromeWorldEffect.receive(payload)));
        registrar.playToClient(GoldBeamPayload.TYPE, GoldBeamPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.SolarBeamRenderer.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.FearPayload.TYPE, net.megonha.ucdm.network.FearPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.NightmareVision.receive(payload)));
        registrar.playToClient(NightmareBeamPayload.TYPE, NightmareBeamPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.SolarBeamRenderer.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.BossProgressPayload.TYPE, net.megonha.ucdm.network.BossProgressPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.BossProgressClient.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.FieldGuideDiscoveryPayload.TYPE, net.megonha.ucdm.network.FieldGuideDiscoveryPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.FieldGuideToast.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.SupercomputerScreenPayload.TYPE, net.megonha.ucdm.network.SupercomputerScreenPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.SupercomputerScreen.receive(payload)));
        registrar.playToServer(net.megonha.ucdm.network.SupercomputerAnswerPayload.TYPE, net.megonha.ucdm.network.SupercomputerAnswerPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player
                            && player.level().getBlockEntity(payload.pos()) instanceof net.megonha.ucdm.block.SupercomputerBlockEntity computer) computer.answer(player, payload.answer());
                }));
    }

    private void capabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        // Either half of the supercomputer takes power: cables reach the lower half's battery through the upper one too.
        event.registerBlock(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, (level, pos, state, entity, side) ->
                level.getBlockEntity(net.megonha.ucdm.block.SupercomputerBlock.base(state, pos)) instanceof net.megonha.ucdm.block.SupercomputerBlockEntity computer
                        ? computer.energy() : null, SUPERCOMPUTER.get());
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            RangedAttribute health = (RangedAttribute) Attributes.MAX_HEALTH.value();
            RangedAttribute armor = (RangedAttribute) Attributes.ARMOR.value();
            health.maxValue = Math.max(health.maxValue, 1000000);
            armor.maxValue = Math.max(armor.maxValue, 1000);
            RangedAttribute toughness = (RangedAttribute) Attributes.ARMOR_TOUGHNESS.value();
            toughness.maxValue = Math.max(toughness.maxValue, 1000);   // room for the materials that come above niobium
        });
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(SAURON.get(), MadeInSauronEntity.createAttributes().build());
        event.put(ZASWORDER.get(), ZasworderEntity.createAttributes().build());
        event.put(GAIA.get(), MaterNaturaGaiaEntity.createAttributes().build());
        event.put(MONOCHROMATIC.get(), MonochromaticEntity.createAttributes().build());
        event.put(PENASYD.get(), PenasydEntity.createAttributes().build());
        event.put(KAKAREKO.get(), KakarekoEntity.createAttributes().build());
        event.put(VANKYU.get(), VankyuEntity.createAttributes().build());
        event.put(MOTHOK.get(), net.megonha.ucdm.entity.MothokEntity.createAttributes().build());
        event.put(LUSHFIEND.get(), net.megonha.ucdm.entity.LushfiendEntity.createAttributes().build());
        event.put(ELECTRONITE.get(), net.megonha.ucdm.entity.ElectroniteEntity.createAttributes().build());
        event.put(SCATHRAX.get(), net.megonha.ucdm.entity.ScathraxEntity.createAttributes().build());
        event.put(BLOOD_HUSK.get(), net.megonha.ucdm.entity.BloodHuskEntity.createAttributes().build());
        event.put(NEXUS_DRAKE.get(), net.megonha.ucdm.entity.NexusDrakeEntity.createAttributes().build());
        event.put(NEXUS_DRONE.get(), net.megonha.ucdm.entity.NexusDroneEntity.createAttributes().build());
        event.put(DRYOSKEL.get(), net.megonha.ucdm.entity.DryoskelEntity.createAttributes().build());
        event.put(KING_LURKER.get(), net.megonha.ucdm.entity.KingLurkerEntity.createAttributes().build());
        event.put(MEGAHORN.get(), net.megonha.ucdm.entity.MegahornEntity.createAttributes().build());
        event.put(XALTHURION.get(), net.megonha.ucdm.entity.XalthurionEntity.createAttributes().build());
        event.put(XAL_AVATAR.get(), net.megonha.ucdm.entity.XalAvatarEntity.createAttributes().build());
        event.put(LORD_GOLEM.get(), net.megonha.ucdm.entity.LordGolemEntity.createAttributes().build());
        event.put(SAUROPHAGANAX.get(), net.megonha.ucdm.entity.SaurophaganaxEntity.createAttributes().build());
        event.put(PYROTITAN.get(), net.megonha.ucdm.entity.PyrotitanEntity.createAttributes().build());
        event.put(AEROCOLOSSUS.get(), net.megonha.ucdm.entity.AerocolossusEntity.createAttributes().build());
        event.put(SAGEKI.get(), net.megonha.ucdm.entity.SagekiEntity.createAttributes().build());
        event.put(AMALGAM.get(), net.megonha.ucdm.entity.AmalgamEntity.createAttributes().build());
        event.put(REPOLHISO.get(), net.megonha.ucdm.entity.RepolhisoEntity.createAttributes().build());
        event.put(ABACAXITOS.get(), net.megonha.ucdm.entity.AbacaxitosEntity.createAttributes().build());
        event.put(CHUPACABRA.get(), net.megonha.ucdm.entity.ChupacabraEntity.createAttributes().build());
        event.put(HARKER.get(), net.megonha.ucdm.entity.HarkerEntity.createAttributes().build());
        event.put(GRIM_LURKER.get(), net.megonha.ucdm.entity.GrimLurkerEntity.createAttributes().build());
        event.put(BOGARAS.get(), net.megonha.ucdm.entity.BogarasEntity.createAttributes().build());
        event.put(KOKO_SEKO.get(), net.megonha.ucdm.entity.KokoSekoEntity.createAttributes().build());
        event.put(JUMPY_LURKER.get(), net.megonha.ucdm.entity.JumpyLurkerEntity.createAttributes().build());
        event.put(PANCAKE_MONSTER.get(), net.megonha.ucdm.entity.PancakeEntity.createAttributes().build());
        event.put(SUKITO.get(), net.megonha.ucdm.entity.SukitoEntity.createAttributes().build());
    }
}
