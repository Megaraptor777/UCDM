package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.network.FieldGuideDiscoveryPayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * How far each player has studied each Field Guide species, in three steps that each unlock part of its page:
 * <ol>
 * <li><b>met</b>: within {@link #RANGE} blocks of one, with a clear view (name, drawing, behaviour and habitat);</li>
 * <li><b>photographed</b>: in the frame of a field camera shot (numbers);</li>
 * <li><b>killed</b>: one slain by the player (diet, abilities, drops and the tip).</li>
 * </ol>
 * Each step shows a toast. The lists live in the persisted player data, so they survive deaths. Meeting a species
 * grants its own advancement ({@code ucdm:field_guide/<species>}); meeting every species grants
 * {@code ucdm:field_guide_complete}, and all three steps for every species grant {@code ucdm:field_guide_studied}.
 */
public final class FieldGuideDiscovery {
    public static final double RANGE = 16;
    public static final ResourceLocation ADVANCEMENT = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "field_guide_complete");
    public static final ResourceLocation STUDIED_ADVANCEMENT = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "field_guide_studied");
    private static final String KEY = "UcdmFieldGuideSeen", PHOTO_KEY = "UcdmFieldGuidePhotographed", KILL_KEY = "UcdmFieldGuideKilled";
    /** The step just reached, sent with the toast. */
    public enum Stage { NONE, MET, PHOTOGRAPHED, KILLED }
    record Species(String id, Supplier<? extends EntityType<? extends LivingEntity>> type) { }
    /** Same order and ids as the Field Guide pages. */
    static final List<Species> SPECIES = List.of(new Species("repolhiso", UCDM.REPOLHISO), new Species("koko_seko", UCDM.KOKO_SEKO),
            new Species("applenite", MonsterUpdate4.APPLENITE), new Species("beterabix", MonsterUpdate4.BETERABIX),
            new Species("abacaxitos", UCDM.ABACAXITOS), new Species("sukito", UCDM.SUKITO), new Species("jumpy_lurker", UCDM.JUMPY_LURKER),
            new Species("chupacabra", UCDM.CHUPACABRA), new Species("arvoris", MonsterUpdate3.ARVORIS), new Species("mm", MonsterUpdate3.MM),
            new Species("pancake", UCDM.PANCAKE_MONSTER), new Species("terrashark", MonsterUpdate3.TERRASHARK), new Species("speedon", MonsterUpdate4.SPEEDON), new Species("harker", UCDM.HARKER),
            new Species("flighter", MonsterUpdate3.FLIGHTER), new Species("snakarrot", MonsterUpdate5.SNAKARROT), new Species("bananosaurus", MonsterUpdate3.BANANOSAURUS),
            new Species("morangoceratops", MonsterUpdate5.MORANGOCERATOPS), new Species("killer_kazuo", MonsterUpdate4.KILLER_KAZUO), new Species("pipimentox", MonsterUpdate5.PIPIMENTOX), new Species("anker", MonsterUpdate6.ANKER), new Species("stonestake", MonsterUpdate6.STONESTAKE), new Species("bogaras", UCDM.BOGARAS), new Species("arkarnis", MonsterUpdate3.ARKARNIS), new Species("grim_lurker", UCDM.GRIM_LURKER),
            new Species("mogger", MonsterUpdate7.MOGGER), new Species("megaloraptor", MonsterUpdate7.MEGALORAPTOR), new Species("ultravenator", MonsterUpdate7.ULTRAVENATOR), new Species("boongalong", MonsterUpdate7.BOONGALONG), new Species("berinkong", MonsterUpdate7.BERINKONG), new Species("fire_lurker", MonsterUpdate7.FIRE_LURKER), new Species("ice_lurker", MonsterUpdate7.ICE_LURKER),
            new Species("stegas", MonsterUpdate8.STEGAS), new Species("sauronyx", MonsterUpdate8.SAURONYX), new Species("rusted", MonsterUpdate8.RUSTED), new Species("shogalla", MonsterUpdate8.SHOGALLA), new Species("ulliemurus", MonsterUpdate8.ULLIEMURUS),
            new Species("lushzard", MonsterUpdate11.LUSHZARD), new Species("gigahorn", MonsterUpdate11.GIGAHORN), new Species("tattletoad", MonsterUpdate11.TATTLETOAD), new Species("turcrab", MonsterUpdate11.TURCRAB), new Species("terrachio", MonsterUpdate11.TERRACHIO),
            new Species("giga_lurker", MonsterUpdate4.GIGA_LURKER));
    public static ResourceLocation advancement(String species) { return ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "field_guide/" + species); }
    private FieldGuideDiscovery() { }

    public static List<String> discovered(Player player) { return list(player, KEY); }
    public static List<String> photographed(Player player) { return list(player, PHOTO_KEY); }
    public static List<String> killed(Player player) { return list(player, KILL_KEY); }
    /** All three steps done. */
    public static boolean studied(Player player, String id) {
        return discovered(player).contains(id) && photographed(player).contains(id) && killed(player).contains(id);
    }
    private static boolean isSpecies(String id) { return SPECIES.stream().anyMatch(species -> species.id().equals(id)); }

    private static List<String> list(Player player, String key) {
        List<String> ids = new ArrayList<>();
        ListTag list = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getList(key, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) ids.add(list.getString(i));
        return ids;
    }
    /** Writes the id into one of the lists; returns false if it was there already. */
    private static boolean add(ServerPlayer player, String key, String id) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        ListTag list = persisted.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) if (list.getString(i).equals(id)) return false;
        list.add(StringTag.valueOf(id));
        persisted.put(key, list);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        return true;
    }

    /** Records the species; returns false if the player had already met it. */
    public static boolean discover(ServerPlayer player, String id) {
        if (!add(player, KEY, id)) return false;
        sync(player, id, Stage.MET);
        award(player, id);
        checkComplete(player);
        return true;
    }

    /** A field camera shot of the species (meeting it too); returns false for species outside the guide or already shot. */
    public static boolean photograph(ServerPlayer player, String id) { return advance(player, id, PHOTO_KEY, Stage.PHOTOGRAPHED); }
    /** One slain by the player (meeting it too); returns false for species outside the guide or already slain. */
    public static boolean kill(ServerPlayer player, String id) { return advance(player, id, KILL_KEY, Stage.KILLED); }

    private static boolean advance(ServerPlayer player, String id, String key, Stage stage) {
        if (!isSpecies(id)) return false;
        boolean met = add(player, KEY, id);
        if (met) award(player, id);
        boolean added = add(player, key, id);
        if (added || met) sync(player, id, added ? stage : Stage.MET);
        checkComplete(player);
        return added;
    }

    /** Kills by the player, their arrows or their tamed beasts count; kills by anything else do not. */
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide) return;
        Entity killer = event.getSource().getEntity();
        if (killer instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwner() instanceof ServerPlayer owner) killer = owner;
        if (!(killer instanceof ServerPlayer player)) return;
        for (Species species : SPECIES) if (event.getEntity().getType() == species.type().get()) kill(player, species.id());
    }

    /** Looks around the player for species not yet in their guide. */
    public static void scan(ServerPlayer player) {
        if (player.isSpectator()) return;
        List<String> known = discovered(player);
        if (known.size() >= SPECIES.size()) return;
        for (Species species : SPECIES) {
            if (known.contains(species.id())) continue;
            EntityType<?> type = species.type().get();
            boolean seen = !player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE),
                    e -> e.getType() == type && e.isAlive() && player.distanceToSqr(e) <= RANGE * RANGE && player.hasLineOfSight(e)).isEmpty();
            if (seen) discover(player, species.id());
        }
    }

    /** Players without the UCDM channel (test mock players, vanilla clients) simply get no toast. */
    private static void sync(ServerPlayer player, String id, Stage stage) {
        if (player.connection != null && player.connection.hasChannel(FieldGuideDiscoveryPayload.TYPE))
            PacketDistributor.sendToPlayer(player, new FieldGuideDiscoveryPayload(discovered(player), photographed(player), killed(player), id, stage.ordinal()));
    }

    private static void award(ServerPlayer player, String id) {
        var advancement = player.server.getAdvancements().get(advancement(id));
        if (advancement != null) player.getAdvancements().award(advancement, "met");
    }

    private static void checkComplete(ServerPlayer player) {
        List<String> all = SPECIES.stream().map(Species::id).toList();
        if (!discovered(player).containsAll(all)) return;
        var advancement = player.server.getAdvancements().get(ADVANCEMENT);
        if (advancement != null) player.getAdvancements().award(advancement, "discovered_all");
        if (!photographed(player).containsAll(all) || !killed(player).containsAll(all)) return;
        var studied = player.server.getAdvancements().get(STUDIED_ADVANCEMENT);
        if (studied != null) player.getAdvancements().award(studied, "studied_all");
    }

    public static void playerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 10 == 0) scan(player);
    }

    /** Sends the list on join (nothing new to announce), and catches up the advancement for guides filled earlier. */
    public static void playerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        sync(player, "", Stage.NONE);
        for (String id : discovered(player)) award(player, id);   // species met before their advancements existed
        checkComplete(player);
    }
}
