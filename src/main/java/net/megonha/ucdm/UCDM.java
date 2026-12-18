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
import net.megonha.ucdm.network.ChallengeAnswerPayload;
import net.megonha.ucdm.network.ChallengePromptPayload;
import net.megonha.ucdm.network.DreadLookPayload;
import net.megonha.ucdm.network.SlashVisualPayload;
import net.megonha.ucdm.network.SolarBeamPayload;
import net.megonha.ucdm.network.ChromaticBeamPayload;
import net.megonha.ucdm.network.GoldBeamPayload;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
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
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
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
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, MODID);
    public static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, MODID);
    public static final DeferredHolder<net.minecraft.core.particles.ParticleType<?>, net.minecraft.core.particles.SimpleParticleType> SLEEP_Z =
            PARTICLES.register("sleep_z", () -> new net.minecraft.core.particles.SimpleParticleType(false));
    public static final DeferredRegister<net.minecraft.world.effect.MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MODID);
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.RegenerativeBondEffect> REGENERATIVE_BOND = MOB_EFFECTS.register("regenerative_bond", net.megonha.ucdm.entity.RegenerativeBondEffect::new);
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.DryoskelControlEffect> DRYOSKEL_CONTROL = MOB_EFFECTS.register("dryoskel_control", net.megonha.ucdm.entity.DryoskelControlEffect::new);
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
    public static final DeferredHolder<SoundEvent, SoundEvent> BOGARAS_GROWL = electroniteSound("bogaras_growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOGARAS_ROAR = electroniteSound("bogaras_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> JUMPY_LURKER_BOING = electroniteSound("jumpy_lurker_boing");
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
    public static final DeferredItem<Item> RUST_GEM = ITEMS.register("rust_gem", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties()));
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
    public static final DeferredBlock<Block> RUSTED_METAL = BLOCKS.registerSimpleBlock("rusted_metal_block", BlockBehaviour.Properties.of().strength(3, 6));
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
                    .sized(3.5F, 7.5F).fireImmune().clientTrackingRange(32).updateInterval(1).build("ucdm:made_in_sauron"));
    public static final DeferredHolder<EntityType<?>, EntityType<MeteorEntity>> METEOR = ENTITIES.register("sauron_meteor",
            () -> EntityType.Builder.<MeteorEntity>of(MeteorEntity::new, MobCategory.MISC)
                    .sized(2.5F, 2.5F).fireImmune().clientTrackingRange(16).updateInterval(1).build("ucdm:sauron_meteor"));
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
            () -> EntityType.Builder.of(MonochromaticEntity::new, MobCategory.MONSTER).sized(4.5F, 13.5F)
                    .fireImmune().clientTrackingRange(32).updateInterval(1).build("ucdm:monochromatic"));
    public static final DeferredHolder<EntityType<?>, EntityType<StellarMeteorEntity>> STAR_METEOR = ENTITIES.register("stellar_meteor",
            () -> EntityType.Builder.<StellarMeteorEntity>of(StellarMeteorEntity::new, MobCategory.MISC).sized(12, 12)
                    .fireImmune().clientTrackingRange(32).updateInterval(1).build("ucdm:stellar_meteor"));
    public static final DeferredItem<DeferredSpawnEggItem> MONOCHROMATIC_EGG = ITEMS.register("monochromatic_spawn_egg",
            () -> new DeferredSpawnEggItem(MONOCHROMATIC, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<PenasydEntity>> PENASYD = ENTITIES.register("penasyd",
            () -> EntityType.Builder.of(PenasydEntity::new, MobCategory.MONSTER).sized(2.1F, 5.8F).fireImmune()   // he rises out of molten gold
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:penasyd"));
    public static final DeferredHolder<EntityType<?>, EntityType<GoldSpearEntity>> GOLD_SPEAR = ENTITIES.register("gold_spear",
            () -> EntityType.Builder.<GoldSpearEntity>of(GoldSpearEntity::new, MobCategory.MISC).sized(0.5F, 0.5F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:gold_spear"));
    public static final DeferredHolder<EntityType<?>, EntityType<SandWaveEntity>> SAND_WAVE = ENTITIES.register("sand_wave",
            () -> EntityType.Builder.<SandWaveEntity>of(SandWaveEntity::new, MobCategory.MISC).sized(13, 9)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:sand_wave"));
    public static final DeferredHolder<EntityType<?>, EntityType<GreedWebEntity>> GREED_WEB = ENTITIES.register("greed_web",
            () -> EntityType.Builder.<GreedWebEntity>of(GreedWebEntity::new, MobCategory.MISC).sized(30, 5)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:greed_web"));
    public static final DeferredItem<DeferredSpawnEggItem> PENASYD_EGG = ITEMS.register("penasyd_spawn_egg",
            () -> new DeferredSpawnEggItem(PENASYD, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<KakarekoEntity>> KAKAREKO = ENTITIES.register("kakareko",
            () -> EntityType.Builder.of(KakarekoEntity::new, MobCategory.MONSTER).sized(2.4F, 5.75F)
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:kakareko"));
    public static final DeferredHolder<EntityType<?>, EntityType<TerrorTornadoEntity>> TERROR_TORNADO = ENTITIES.register("terror_tornado",
            () -> EntityType.Builder.<TerrorTornadoEntity>of(TerrorTornadoEntity::new, MobCategory.MISC).sized(5, 10)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:terror_tornado"));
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
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.LushfiendEntity::new, MobCategory.MONSTER).sized(1.8F, 3.6F)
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
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.ScathraxEntity::new, MobCategory.MONSTER).sized(2.6F, 6.0F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:scathrax"));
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
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.DryoskelEntity::new, MobCategory.MONSTER).sized(2.4F, 5.0F)
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:dryoskel"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.DryoskelVineEntity>> DRYOSKEL_VINE = ENTITIES.register("dryoskel_vine",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.DryoskelVineEntity>of(net.megonha.ucdm.entity.DryoskelVineEntity::new, MobCategory.MISC).sized(0.6F, 0.6F)
                    .clientTrackingRange(16).updateInterval(1).build("ucdm:dryoskel_vine"));
    public static final DeferredItem<DeferredSpawnEggItem> DRYOSKEL_EGG = ITEMS.register("dryoskel_spawn_egg",
            () -> new DeferredSpawnEggItem(DRYOSKEL, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<Item> DRYOSKEL_TOTEM = ITEMS.register("dryoskel_totem", () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant()));
    // ---- King Lurker, the Elder of the lurkers, and his Megahorn soldiers ----
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.KingLurkerEntity>> KING_LURKER = ENTITIES.register("king_lurker",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.KingLurkerEntity::new, MobCategory.MONSTER).sized(6.5F, 7.2F).eyeHeight(5.8F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:king_lurker"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.MegahornEntity>> MEGAHORN = ENTITIES.register("megahorn",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.MegahornEntity::new, MobCategory.MONSTER).sized(1.2F, 3.5F).eyeHeight(2.95F)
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
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.SaurophaganaxEntity::new, MobCategory.MONSTER).sized(6.4F, 7.6F).eyeHeight(6.0F).fireImmune()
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
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.PyrotitanEntity::new, MobCategory.MONSTER).sized(5.0F, 14.5F).eyeHeight(12.8F).fireImmune()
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
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.AerocolossusEntity::new, MobCategory.MONSTER).sized(6.0F, 6.5F).eyeHeight(6.0F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:aerocolossus"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.AerocolossusTornadoEntity>> AEROCOLOSSUS_TORNADO = ENTITIES.register("aerocolossus_tornado",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.AerocolossusTornadoEntity>of(net.megonha.ucdm.entity.AerocolossusTornadoEntity::new, MobCategory.MISC).sized(2.0F, 4.0F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:aerocolossus_tornado"));
    public static final DeferredItem<DeferredSpawnEggItem> AEROCOLOSSUS_EGG = ITEMS.register("aerocolossus_spawn_egg",
            () -> new DeferredSpawnEggItem(AEROCOLOSSUS, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    /** Aerocolossus's trophy: one of the steel feather-blades of its wings, still keen (no use yet). */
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
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.XalthurionEntity::new, MobCategory.MONSTER).sized(5.0F, 12.2F).eyeHeight(9.4F).fireImmune()
                    .clientTrackingRange(32).updateInterval(1).build("ucdm:xalthurion"));
    public static final DeferredItem<DeferredSpawnEggItem> XALTHURION_EGG = ITEMS.register("xalthurion_spawn_egg",
            () -> new DeferredSpawnEggItem(XALTHURION, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
    public static final DeferredItem<Item> XALTHURION_HORN = ITEMS.register("xalthurion_horn",
            () -> new net.megonha.ucdm.item.BossTrophyItem(new Item.Properties().fireResistant(), net.minecraft.ChatFormatting.GOLD));
    public static final DeferredHolder<SoundEvent, SoundEvent> XALTHURION_LAUGH = electroniteSound("xalthurion_laugh"), XALTHURION_HURT = electroniteSound("xalthurion_hurt"),
            XALTHURION_DEATH_RAY = electroniteSound("xalthurion_death_ray"), XALTHURION_BLAST = electroniteSound("xalthurion_blast"),
            XALTHURION_TELEKINESIS = electroniteSound("xalthurion_telekinesis"), XALTHURION_PENTAGON = electroniteSound("xalthurion_pentagon"),
            XALTHURION_LEAP = electroniteSound("xalthurion_leap"), XALTHURION_SLASH = electroniteSound("xalthurion_slash");
    public static final DeferredHolder<SoundEvent, SoundEvent> KING_LURKER_AMBIENT = electroniteSound("king_lurker_ambient"), KING_LURKER_HURT = electroniteSound("king_lurker_hurt"),
            KING_LURKER_ROAR = electroniteSound("king_lurker_roar"), KING_LURKER_FIELD = electroniteSound("king_lurker_field"), KING_LURKER_GAMMA = electroniteSound("king_lurker_gamma"),
            KING_LURKER_LEAP = electroniteSound("king_lurker_leap"), KING_LURKER_BLAST = electroniteSound("king_lurker_blast"),
            MEGAHORN_AMBIENT = electroniteSound("megahorn_ambient"), MEGAHORN_HURT = electroniteSound("megahorn_hurt"), MEGAHORN_BUZZ = electroniteSound("megahorn_buzz"),
            MEGAHORN_MISSILE_LAUNCH = electroniteSound("megahorn_missile"), MEGAHORN_SPRAY = electroniteSound("megahorn_spray");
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
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.ChupacabraEntity::new, MobCategory.MONSTER).sized(0.95F, 1.35F).eyeHeight(1.05F)
                    .clientTrackingRange(16).build("ucdm:chupacabra"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.HarkerEntity>> HARKER = ENTITIES.register("harker",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.HarkerEntity::new, MobCategory.MONSTER).sized(1.3F, 1.6F).eyeHeight(1.25F)
                    .clientTrackingRange(16).build("ucdm:harker"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.GrimLurkerEntity>> GRIM_LURKER = ENTITIES.register("grim_lurker",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.GrimLurkerEntity::new, MobCategory.MONSTER).sized(2.4F, 3.1F).eyeHeight(2.7F)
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
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.JumpyLurkerEntity::new, MobCategory.MONSTER).sized(1.2F, 1.55F).eyeHeight(1.35F)
                    .clientTrackingRange(16).build("ucdm:jumpy_lurker"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.PancakeEntity>> PANCAKE_MONSTER = ENTITIES.register("pancake",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.PancakeEntity::new, MobCategory.MONSTER).sized(2.2F, 4.2F).eyeHeight(3.6F)
                    .clientTrackingRange(16).build("ucdm:pancake"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.SukitoEntity>> SUKITO = ENTITIES.register("sukito",
            () -> EntityType.Builder.of(net.megonha.ucdm.entity.SukitoEntity::new, MobCategory.MONSTER).sized(0.8F, 2.0F).eyeHeight(1.6F)
                    .clientTrackingRange(16).build("ucdm:sukito"));
    public static final DeferredHolder<EntityType<?>, EntityType<net.megonha.ucdm.entity.IceCubeEntity>> ICE_CUBE = ENTITIES.register("ice_cube",
            () -> EntityType.Builder.<net.megonha.ucdm.entity.IceCubeEntity>of(net.megonha.ucdm.entity.IceCubeEntity::new, MobCategory.MISC).sized(0.4F, 0.4F)
                    .clientTrackingRange(8).updateInterval(1).build("ucdm:ice_cube"));
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.ParalysisEffect> PARALYSIS = MOB_EFFECTS.register("paralysis",
            net.megonha.ucdm.entity.ParalysisEffect::new);
    // Chemical U Update: Upscale (from four scales and fragments) + Potion of Strength II in a brewing stand = Chemical U
    public static final DeferredHolder<net.minecraft.world.effect.MobEffect, net.megonha.ucdm.entity.CosmicTranscendenceEffect> COSMIC_TRANSCENDENCE = MOB_EFFECTS.register("cosmic_transcendence",
            net.megonha.ucdm.entity.CosmicTranscendenceEffect::new);
    public static final DeferredItem<Item> UPSCALE = ITEMS.registerSimpleItem("upscale", new Item.Properties().rarity(net.minecraft.world.item.Rarity.RARE));
    public static final DeferredItem<net.megonha.ucdm.item.ChemicalUItem> CHEMICAL_U = ITEMS.register("chemical_u",
            () -> new net.megonha.ucdm.item.ChemicalUItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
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
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MONSTERS_TAB = TABS.register("monsters", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.ucdm.monsters"))
            .withTabsBefore(ResourceLocation.fromNamespaceAndPath(MODID, "bosses"))
            .icon(() -> FIELD_GUIDE.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                // The field guide first, then each creature's drops from the gentlest to the deadliest, then the eggs.
                output.accept(FIELD_GUIDE.get());
                output.accept(CABBAGE.get()); output.accept(PINEAPPLE.get());
                output.accept(CHUPACABRA_FANG.get()); output.accept(CHUPACABRA_DAGGER.get());
                output.accept(FERTILIZER.get()); output.accept(BOGARAS_SCALE.get()); output.accept(UPSCALE.get()); output.accept(CHEMICAL_U.get()); output.accept(PANCAKE.get()); output.accept(PANCAKE_AXE.get()); output.accept(ORANGE_JUICE.get());
                for (var potion : java.util.List.of(PARALYSIS_POTION, LONG_PARALYSIS_POTION, TOXIC_PARALYSIS_POTION))
                    for (var bottle : java.util.List.of(net.minecraft.world.item.Items.POTION, net.minecraft.world.item.Items.SPLASH_POTION, net.minecraft.world.item.Items.LINGERING_POTION))
                        output.accept(net.minecraft.world.item.alchemy.PotionContents.createItemStack(bottle, potion));
                net.megonha.ucdm.entity.MonsterUpdate3.tabItems(output);
                net.megonha.ucdm.entity.MonsterUpdate5.tabItems(output);
                net.megonha.ucdm.entity.MonsterUpdate6.tabItems(output);
                net.megonha.ucdm.entity.MonsterUpdate7.tabItems(output);
                net.megonha.ucdm.entity.MonsterUpdate8.tabItems(output);
                net.megonha.ucdm.entity.MonsterUpdate11.tabItems(output);
                net.megonha.ucdm.entity.BossUpdate.tabItems(output);
                for (var egg : byHealth(java.util.List.of(REPOLHISO_EGG, KOKO_SEKO_EGG, net.megonha.ucdm.entity.MonsterUpdate4.APPLENITE_EGG, net.megonha.ucdm.entity.MonsterUpdate4.BETERABIX_EGG, ABACAXITOS_EGG, SUKITO_EGG, JUMPY_LURKER_EGG, CHUPACABRA_EGG,
                        net.megonha.ucdm.entity.MonsterUpdate3.ARVORIS_EGG, net.megonha.ucdm.entity.MonsterUpdate3.MM_EGG, PANCAKE_EGG,
                        net.megonha.ucdm.entity.MonsterUpdate3.TERRASHARK_EGG, net.megonha.ucdm.entity.MonsterUpdate4.SPEEDON_EGG, HARKER_EGG, net.megonha.ucdm.entity.MonsterUpdate3.FLIGHTER_EGG, net.megonha.ucdm.entity.MonsterUpdate5.SNAKARROT_EGG,
                        net.megonha.ucdm.entity.MonsterUpdate3.BANANOSAURUS_EGG, net.megonha.ucdm.entity.MonsterUpdate5.MORANGOCERATOPS_EGG, net.megonha.ucdm.entity.MonsterUpdate4.KILLER_KAZUO_EGG, net.megonha.ucdm.entity.MonsterUpdate5.PIPIMENTOX_EGG, net.megonha.ucdm.entity.MonsterUpdate6.ANKER_EGG, net.megonha.ucdm.entity.MonsterUpdate6.STONESTAKE_EGG, net.megonha.ucdm.entity.MonsterUpdate7.MOGGER_EGG, net.megonha.ucdm.entity.MonsterUpdate7.MEGALORAPTOR_EGG, net.megonha.ucdm.entity.MonsterUpdate7.BOONGALONG_EGG, net.megonha.ucdm.entity.MonsterUpdate7.BERINKONG_EGG, net.megonha.ucdm.entity.MonsterUpdate7.FIRE_LURKER_EGG, net.megonha.ucdm.entity.MonsterUpdate7.ICE_LURKER_EGG, BOGARAS_EGG, net.megonha.ucdm.entity.MonsterUpdate3.ARKARNIS_EGG,
                        GRIM_LURKER_EGG, net.megonha.ucdm.entity.MonsterUpdate4.GIGA_LURKER_EGG,
                        net.megonha.ucdm.entity.MonsterUpdate8.SAURONYX_EGG, net.megonha.ucdm.entity.MonsterUpdate8.SHOGALLA_EGG, net.megonha.ucdm.entity.MonsterUpdate8.STEGAS_EGG, net.megonha.ucdm.entity.MonsterUpdate8.ULLIEMURUS_EGG,
                        net.megonha.ucdm.entity.MonsterUpdate11.GIGAHORN_EGG, net.megonha.ucdm.entity.MonsterUpdate11.LUSHZARD_EGG, net.megonha.ucdm.entity.MonsterUpdate11.TATTLETOAD_EGG, net.megonha.ucdm.entity.MonsterUpdate11.TERRACHIO_EGG, net.megonha.ucdm.entity.MonsterUpdate11.TURCRAB_EGG))) output.accept(egg.get());
            }).build());
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("bosses", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.ucdm"))
            .icon(() -> SAURON_EYE.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                // Bosses from the weakest to the strongest, each followed by what summons it and what it leaves behind;
                // every spawn egg comes last, in the same order.
                output.accept(BOSS_GUIDE.get());                                                                    // the guide comes first
                output.accept(NIGHTMARE_CATCHER.get()); output.accept(net.megonha.ucdm.block.KakarekoPlush.ITEM.get()); output.accept(KAKAREKO_TOTEM.get());                         // Kakareko
                output.accept(PENASYD_TOTEM.get());                                                                     // Penasyd
                output.accept(net.megonha.ucdm.ritual.BloodPentagram.DAGGER.get()); output.accept(SCATHRAX_TOTEM.get());                                                             // Scathrax
                output.accept(DRYOSKEL_TOTEM.get());                                                                 // Dryoskel
                output.accept(COLD_MAGMA_ITEM.get()); output.accept(COLD_FIRE_TOTEM.get());                         // Vankyu
                output.accept(RUSTED_SWORD.get()); output.accept(RUST.get()); output.accept(RUSTED_METAL_ITEM.get()); output.accept(RUST_GEM.get());   // Zasworder
                MOTHOK_BLOCK_ITEMS.forEach(item -> output.accept(item.get())); output.accept(MOTHOK_HEART.get());   // Mothok
                output.accept(LUSHFIEND_FLOWER.get());                                                              // Lushfiend
                output.accept(KING_LURKER_CROWN.get());                                                             // King Lurker
                output.accept(net.megonha.ucdm.ritual.Summons.FORBIDDEN_BOOK.get()); output.accept(XALTHURION_HORN.get());   // Xal'thurion
                output.accept(IDEAL_CORE.get());                                                                    // Lord Golem
                output.accept(SCORCHING_HEART.get());                                                               // Royal Saurophaganax
                output.accept(net.megonha.ucdm.lab.MaximusLab.COMPUTER_ITEM.get()); output.accept(net.megonha.ucdm.lab.MaximusLab.CRYO_GLASS_ITEM.get());   // Made In Sauron: its lab
                output.accept(SAURON_EYE.get()); output.accept(SAURON_SCALE.get());
                output.accept(SAURON_INGOT.get()); output.accept(SAURON_HELMET.get()); output.accept(SAURON_CHESTPLATE.get());
                output.accept(SAURON_LEGGINGS.get()); output.accept(SAURON_BOOTS.get());
                output.accept(net.megonha.ucdm.item.ExtinctionBladeItem.enchantedStack(parameters.holders()));
                output.accept(GAIA_GEM.get());                                                                      // Mater Natura Gaia
                output.accept(ELECTRONITE_CPU.get());                                                               // Electronite
                output.accept(SUPERCOMPUTER_ITEM.get()); output.accept(VORTEX_COMPUTER_ITEM.get()); output.accept(VORTEX_SERVER_RACK_ITEM.get());   // Nexus Drake
                output.accept(net.megonha.ucdm.tech.TechContent.NEXUS_PROCESSOR.get());
                output.accept(CHAOTIC_ORB.get());                                                                    // Pyrotitan
                output.accept(STEEL_FEATHER.get());                                                                  // Aerocolossus
                output.accept(net.megonha.ucdm.ritual.Summons.PRISMATIC_PEDESTAL_ITEM.get()); output.accept(CHROMATIC_SPIKE.get());                                                               // Monochromatic
                for (var egg : byHealth(java.util.List.of(KAKAREKO_EGG, PENASYD_EGG, SCATHRAX_EGG, DRYOSKEL_EGG, VANKYU_EGG, ZASWORDER_EGG, MOTHOK_EGG, LUSHFIEND_EGG,
                        KING_LURKER_EGG, MEGAHORN_EGG, XALTHURION_EGG, LORD_GOLEM_EGG, NEXUS_DRAKE_EGG, SAUROPHAGANAX_EGG, SAURON_SPAWN_EGG, GAIA_EGG, ELECTRONITE_EGG, PYROTITAN_EGG, AEROCOLOSSUS_EGG, MONOCHROMATIC_EGG, net.megonha.ucdm.entity.BossUpdate.ROCKET_TYRANT_EGG, SAGEKI_EGG, AMALGAM_EGG))) output.accept(egg.get());
            }).build());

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
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, Config.SPEC, "ucdm-bosses.toml");
        BLOCKS.register(bus);
        ITEMS.register(bus);
        // 0.32.0: the Pentagon demons' trophies became totems and the electric fin became the Bogaras scale; the old
        // items already in worlds turn into the new ones.
        for (String[] alias : new String[][] {{"kakareko_eye", "kakareko_totem"}, {"gold_coin", "penasyd_totem"}, {"black_blood_flask", "scathrax_totem"},
                {"dryoskel_seed", "dryoskel_totem"}, {"electric_fin", "bogaras_scale"}})
            ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(MODID, alias[0]), ResourceLocation.fromNamespaceAndPath(MODID, alias[1]));
        BLOCK_ENTITIES.register(bus);
        net.megonha.ucdm.block.KakarekoPlush.register(bus);
        net.megonha.ucdm.block.MoltenGold.register(bus);
        net.megonha.ucdm.ritual.BloodPentagram.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        SOUNDS.register(bus);
        MOB_EFFECTS.register(bus);
        POTIONS.register(bus);
        FEATURES.register(bus);
        PARTICLES.register(bus);
        ARMOR_MATERIALS.register(bus);
        net.megonha.ucdm.tech.TechContent.register(bus);
        net.megonha.ucdm.material.Materials.register(bus);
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
        bus.addListener(this::attributes);
        bus.addListener(this::setup);
        bus.addListener(this::payloads);
        bus.addListener(this::capabilities);
        NeoForge.EVENT_BUS.addListener(this::projectileImpact);
        NeoForge.EVENT_BUS.addListener(RustRitual::entityTick);
        NeoForge.EVENT_BUS.addListener(DreadController::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.WallBreaking::tick);
        NeoForge.EVENT_BUS.addListener(GaiaSongController::tick);
        NeoForge.EVENT_BUS.addListener(MonochromaticSupremacy::beforeMobTick);
        NeoForge.EVENT_BUS.addListener(MonochromaticSupremacy::afterMobTick);
        NeoForge.EVENT_BUS.addListener(MonochromaticSupremacy::forbidMobDamage);
        NeoForge.EVENT_BUS.addListener(MonochromaticSupremacy::rejectTargetChange);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PenasydGold::onDeath);
        NeoForge.EVENT_BUS.addListener(PenasydGold::onDrops);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, KakarekoEntity::onDeath);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, KakarekoEntity::onDrops);
        NeoForge.EVENT_BUS.addListener(NightmareRealm::wakeUp);
        NeoForge.EVENT_BUS.addListener(NightmareRealm::playerTick);
        NeoForge.EVENT_BUS.addListener(VankyuAura::rejectTargetChange);
        NeoForge.EVENT_BUS.addListener(VankyuAura::afterMobTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.MothokEntity::onDamageDealt);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.LushfiendCall::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.LushfiendCall::playerTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.megonha.ucdm.entity.LushfiendCall::axolotlKilled);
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
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.PyrotitanCall::playerTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.AerocolossusCall::playerTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.Paralysis::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.Paralysis::blockMelee);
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
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.DryoskelRules::targetChange);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.DryoskelRules::friendlyFire);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.DryoskelRules::projectileImpact);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.KingLurkerRules::targetChange);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.KingLurkerRules::afterMobTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.KingLurkerRules::minionTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, net.megonha.ucdm.entity.KingLurkerRules::fieldBlock);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.KingLurkerRules::minionHurt);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.KingLurkerRules::projectileImpact);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.tech.ComputerGps::tick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.tech.ComputerGps::login);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.XalthurionRules::targetChange);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.XalthurionRules::afterMobTick);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.XalthurionRules::servantTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, net.megonha.ucdm.entity.XalthurionRules::servantDeath);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, net.megonha.ucdm.entity.UniversalRules::percentDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.megonha.ucdm.entity.UniversalRules::damageCap);
        bus.addListener(net.megonha.ucdm.entity.MonsterUpdate::spawnPlacements);
        NeoForge.EVENT_BUS.addListener(Config::fireballDamage);
        NeoForge.EVENT_BUS.addListener(net.megonha.ucdm.entity.MonsterUpdate::pack);
        NeoForge.EVENT_BUS.addListener(this::brewing);
    }

    /** Electric fins brew paralysis (and poison from thick potions); spider eyes make it toxic, redstone makes it last. */
    private void brewing(net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent event) {
        var builder = event.getBuilder();
        builder.addMix(net.minecraft.world.item.alchemy.Potions.AWKWARD, BOGARAS_SCALE.get(), PARALYSIS_POTION);
        builder.addRecipe(new net.megonha.ucdm.item.ChemicalUBrewing());
        builder.addMix(net.minecraft.world.item.alchemy.Potions.THICK, BOGARAS_SCALE.get(), net.minecraft.world.item.alchemy.Potions.POISON);
        builder.addMix(PARALYSIS_POTION, net.minecraft.world.item.Items.REDSTONE, LONG_PARALYSIS_POTION);
        builder.addMix(PARALYSIS_POTION, net.minecraft.world.item.Items.SPIDER_EYE, TOXIC_PARALYSIS_POTION);
    }

    private void payloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("19");
        registrar.playToClient(net.megonha.ucdm.network.GoldChallengePromptPayload.TYPE, net.megonha.ucdm.network.GoldChallengePromptPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.ZasworderClientPayloads.openGoldChallenge()));
        registrar.playToServer(net.megonha.ucdm.network.GoldChallengeAnswerPayload.TYPE, net.megonha.ucdm.network.GoldChallengeAnswerPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) net.megonha.ucdm.ritual.GoldRitual.answer(player, payload.accepted());
                }));
        registrar.playToClient(ChallengePromptPayload.TYPE, ChallengePromptPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.ZasworderClientPayloads.openChallenge()));
        registrar.playToClient(net.megonha.ucdm.network.BossBarStylePayload.TYPE, net.megonha.ucdm.network.BossBarStylePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.BossBarStyles.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.ElectroniteArcPayload.TYPE, net.megonha.ucdm.network.ElectroniteArcPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.ElectroniteEffects.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.EnergySpherePayload.TYPE, net.megonha.ucdm.network.EnergySpherePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.ElectroniteEffects.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.NecromancyMarkPayload.TYPE, net.megonha.ucdm.network.NecromancyMarkPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.NecromancyRender.receive(payload)));
        registrar.playToClient(net.megonha.ucdm.network.PyrotitanShakePayload.TYPE, net.megonha.ucdm.network.PyrotitanShakePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.CameraShake.receive(payload)));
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
        registrar.playToClient(SolarBeamPayload.TYPE, SolarBeamPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.SolarBeamRenderer.receive(payload)));
        registrar.playToClient(ChromaticBeamPayload.TYPE, ChromaticBeamPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.SolarBeamRenderer.receive(payload)));
        registrar.playToClient(GoldBeamPayload.TYPE, GoldBeamPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> net.megonha.ucdm.client.SolarBeamRenderer.receive(payload)));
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
        registrar.playToServer(ChallengeAnswerPayload.TYPE, ChallengeAnswerPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) RustRitual.answer(player, payload.accepted());
                }));
    }

    private void capabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        // Either half of the supercomputer takes power: cables reach the lower half's battery through the upper one too.
        event.registerBlock(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, (level, pos, state, entity, side) ->
                level.getBlockEntity(net.megonha.ucdm.block.SupercomputerBlock.base(state, pos)) instanceof net.megonha.ucdm.block.SupercomputerBlockEntity computer
                        ? computer.energy() : null, SUPERCOMPUTER.get());
    }

    private void projectileImpact(ProjectileImpactEvent event) {
        // The salvo can converge near its target; its own projectiles must pass through each other.
        if (event.getProjectile().getPersistentData().getBoolean("SauronSkill")
                && event.getRayTraceResult() instanceof EntityHitResult hit
                && hit.getEntity().getPersistentData().getBoolean("SauronSkill")) event.setCanceled(true);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            RangedAttribute health = (RangedAttribute) Attributes.MAX_HEALTH.value();
            RangedAttribute armor = (RangedAttribute) Attributes.ARMOR.value();
            health.maxValue = Math.max(health.maxValue, 1000000);
            armor.maxValue = Math.max(armor.maxValue, 1000);
            RangedAttribute toughness = (RangedAttribute) Attributes.ARMOR_TOUGHNESS.value();
            toughness.maxValue = Math.max(toughness.maxValue, 1000);   // a full set of ultracarbon is 120 toughness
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
        event.put(NEXUS_DRAKE.get(), net.megonha.ucdm.entity.NexusDrakeEntity.createAttributes().build());
        event.put(NEXUS_DRONE.get(), net.megonha.ucdm.entity.NexusDroneEntity.createAttributes().build());
        event.put(DRYOSKEL.get(), net.megonha.ucdm.entity.DryoskelEntity.createAttributes().build());
        event.put(KING_LURKER.get(), net.megonha.ucdm.entity.KingLurkerEntity.createAttributes().build());
        event.put(MEGAHORN.get(), net.megonha.ucdm.entity.MegahornEntity.createAttributes().build());
        event.put(XALTHURION.get(), net.megonha.ucdm.entity.XalthurionEntity.createAttributes().build());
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
