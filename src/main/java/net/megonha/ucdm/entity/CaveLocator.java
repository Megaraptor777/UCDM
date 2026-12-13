package net.megonha.ucdm.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Operator command to find the boss caves and labs: {@code /ucdm locate mothok_cave}, {@code /ucdm locate vankyu_cave}
 * {@code /ucdm locate vortex_lab}, {@code /ucdm locate maximus_lab}, {@code /ucdm locate black_fire_cave}, {@code /ucdm locate mogger_den}
 * and {@code /ucdm locate tattletoad_village} list the nearest ones with clickable coordinates. All of them are placed like vanilla structures (one candidate per
 * region, picked from the world seed), so the candidates are recomputed and filtered with the very same rules the
 * world generation uses, without loading or generating any chunk.
 */
public final class CaveLocator {
    private CaveLocator() { }
    /** How far to look, in regions around the player's (about 15 000 blocks for either cave). */
    static final int MOTHOK_RADIUS = 20, ICE_RADIUS = 24, LAB_RADIUS = 12, SHOWN = 3;

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ucdm").requires(source -> source.hasPermission(2))
                .then(Commands.literal("locate")
                        .then(Commands.literal("mothok_cave").executes(context -> locate(context.getSource(), "mothok_cave")))
                        .then(Commands.literal("vankyu_cave").executes(context -> locate(context.getSource(), "vankyu_cave")))
                        .then(Commands.literal("vortex_lab").executes(context -> locate(context.getSource(), "vortex_lab")))
                        .then(Commands.literal("maximus_lab").executes(context -> locate(context.getSource(), "maximus_lab")))
                        .then(Commands.literal("black_fire_cave").executes(context -> locate(context.getSource(), "black_fire_cave")))
                        .then(Commands.literal("mogger_den").executes(context -> locate(context.getSource(), "mogger_den")))
                        .then(Commands.literal("tattletoad_village").executes(context -> locate(context.getSource(), "tattletoad_village")))));
    }

    private static int locate(CommandSourceStack source, String kind) {
        ServerLevel level = source.getLevel();
        if (level.dimension() != Level.OVERWORLD) { source.sendFailure(Component.translatable("commands.ucdm.locate.overworld")); return 0; }
        BlockPos from = BlockPos.containing(source.getPosition());
        List<BlockPos> caves = switch (kind) {
            case "mothok_cave" -> mothokCaves(level, from, SHOWN);
            case "vankyu_cave" -> iceCaves(level, from, SHOWN);
            case "maximus_lab" -> maximusLabs(level, from, SHOWN);
            case "black_fire_cave" -> blackFireCaves(level, from, SHOWN);
            case "mogger_den" -> nearest(RegionSites.around(level, from, RegionSites.MOGGER_DEN), from, SHOWN);
            case "tattletoad_village" -> nearest(RegionSites.around(level, from, RegionSites.TATTLETOAD_VILLAGE), from, SHOWN);
            default -> vortexLabs(level, from, SHOWN);
        };
        if (caves.isEmpty()) { source.sendFailure(Component.translatable("commands.ucdm.locate.failed")); return 0; }
        BlockPos nearest = caves.get(0);
        source.sendSuccess(() -> Component.translatable("commands.ucdm.locate." + kind + ".success", coordinates(nearest), distance(from, nearest)), false);
        if (caves.size() > 1) {
            MutableComponent others = Component.empty();
            for (int i = 1; i < caves.size(); i++) {
                if (i > 1) others.append(", ");
                others.append(coordinates(caves.get(i))).append(Component.literal(" (" + distance(from, caves.get(i)) + ")").withStyle(ChatFormatting.GRAY));
            }
            source.sendSuccess(() -> Component.translatable("commands.ucdm.locate.more", others), false);
        }
        return distance(from, nearest);
    }

    /** Where Mothok sleeps in each of the nearest Mothok caves, nearest first. */
    public static List<BlockPos> mothokCaves(ServerLevel level, BlockPos from, int count) {
        long seed = level.getSeed();
        int regionX = Math.floorDiv(from.getX() >> 4, MothokCaveFeature.REGION), regionZ = Math.floorDiv(from.getZ() >> 4, MothokCaveFeature.REGION);
        List<BlockPos> found = new ArrayList<>();
        for (int x = -MOTHOK_RADIUS; x <= MOTHOK_RADIUS; x++) for (int z = -MOTHOK_RADIUS; z <= MOTHOK_RADIUS; z++) {
            MothokCaveFeature.Cave cave = MothokCaveFeature.Cave.of(seed, regionX + x, regionZ + z);
            if (cave.allowed(level, seed)) found.add(new BlockPos(cave.center.getX(), cave.floorY + 1, cave.center.getZ()));
        }
        return nearest(found, from, count);
    }

    /** Where Vankyu stands guard in each of the nearest ice caves (only under cold biomes), nearest first. */
    public static List<BlockPos> iceCaves(ServerLevel level, BlockPos from, int count) {
        long seed = level.getSeed();
        int regionX = Math.floorDiv(from.getX() >> 4, IceCaveFeature.REGION), regionZ = Math.floorDiv(from.getZ() >> 4, IceCaveFeature.REGION);
        List<BlockPos> found = new ArrayList<>();
        for (int x = -ICE_RADIUS; x <= ICE_RADIUS; x++) for (int z = -ICE_RADIUS; z <= ICE_RADIUS; z++) {
            IceCaveFeature.Cave cave = IceCaveFeature.Cave.of(seed, regionX + x, regionZ + z);
            if (cave.allowed(level)) found.add(new BlockPos(cave.center.getX(), cave.floorY + 1, cave.center.getZ()));
        }
        return nearest(found, from, count);
    }

    /** The sealed rock of each of the nearest Black Fire Rock Caves, nearest first. */
    public static List<BlockPos> blackFireCaves(ServerLevel level, BlockPos from, int count) {
        long seed = level.getSeed();
        int regionX = Math.floorDiv(from.getX() >> 4, BlackFireCaveFeature.REGION), regionZ = Math.floorDiv(from.getZ() >> 4, BlackFireCaveFeature.REGION);
        List<BlockPos> found = new ArrayList<>();
        for (int x = -ICE_RADIUS; x <= ICE_RADIUS; x++) for (int z = -ICE_RADIUS; z <= ICE_RADIUS; z++) {
            BlackFireCaveFeature.Cave cave = BlackFireCaveFeature.Cave.of(seed, regionX + x, regionZ + z);
            if (cave.floorY - 3 > level.getMinBuildHeight() + 2) found.add(cave.sealedRock());
        }
        return nearest(found, from, count);
    }

    /** The supercomputer of each of the nearest Vortex Labs (about 19 000 blocks around), nearest first. */
    public static List<BlockPos> vortexLabs(ServerLevel level, BlockPos from, int count) {
        long seed = level.getSeed();
        int regionX = Math.floorDiv(from.getX() >> 4, VortexLabFeature.REGION), regionZ = Math.floorDiv(from.getZ() >> 4, VortexLabFeature.REGION);
        List<BlockPos> found = new ArrayList<>();
        for (int x = -LAB_RADIUS; x <= LAB_RADIUS; x++) for (int z = -LAB_RADIUS; z <= LAB_RADIUS; z++) {
            VortexLabFeature.Lab lab = VortexLabFeature.candidate(seed, regionX + x, regionZ + z);
            if (VortexLabFeature.allowed(lab, level)) found.add(lab.supercomputer());
        }
        return nearest(found, from, count);
    }

    /** The cryogenic cage of each of the nearest Laboratórios Maximus, nearest first. */
    public static List<BlockPos> maximusLabs(ServerLevel level, BlockPos from, int count) {
        long seed = level.getSeed();
        int regionX = Math.floorDiv(from.getX() >> 4, net.megonha.ucdm.lab.MaximusLabFeature.REGION), regionZ = Math.floorDiv(from.getZ() >> 4, net.megonha.ucdm.lab.MaximusLabFeature.REGION);
        List<BlockPos> found = new ArrayList<>();
        for (int x = -LAB_RADIUS; x <= LAB_RADIUS; x++) for (int z = -LAB_RADIUS; z <= LAB_RADIUS; z++) {
            var lab = net.megonha.ucdm.lab.MaximusLabFeature.candidate(seed, regionX + x, regionZ + z);
            if (net.megonha.ucdm.lab.MaximusLabFeature.allowed(lab, level)) found.add(lab.cage());
        }
        return nearest(found, from, count);
    }

    private static List<BlockPos> nearest(List<BlockPos> found, BlockPos from, int count) {
        return found.stream().sorted(Comparator.comparingInt(pos -> distance(from, pos))).limit(count).toList();
    }
    static int distance(BlockPos from, BlockPos to) {
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        return (int) Math.round(Math.sqrt(dx * dx + dz * dz));
    }
    private static Component coordinates(BlockPos pos) {
        return ComponentUtils.wrapInSquareBrackets(Component.translatable("chat.coordinates", pos.getX(), pos.getY(), pos.getZ())).withStyle(style -> style
                .withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tp @s " + pos.getX() + " " + pos.getY() + " " + pos.getZ()))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("chat.coordinates.tooltip"))));
    }
}
