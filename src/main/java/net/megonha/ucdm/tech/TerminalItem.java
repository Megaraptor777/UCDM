package net.megonha.ucdm.tech;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The UCDM terminal: a handheld scanner linked to a UCDM computer (sneak and click the computer with it). While it is
 * held and charged, its analysis camera reads any mob of the mod the player looks at, up to {@value #RANGE} blocks
 * away: the details show on screen (client TerminalHud) and the species goes into the terminal and, when the computer
 * is loaded and powered, into its database. A click opens the compact database. It runs on forge energy and is
 * charged in a UCDM battery.
 */
public class TerminalItem extends Item {
    public static final int CAPACITY = 100_000, CHARGE_RATE = 2_000, HOLD_DRAIN = 1, ANALYSIS_COST = 250;
    public static final double RANGE = 64;
    public static final ResourceLocation DATABASE_ADVANCEMENT = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "database_complete");
    public enum Upload { SENT, OFFLINE, UNREACHABLE, UNLINKED }

    public TerminalItem(Properties properties) { super(properties); }

    public static int energy(ItemStack stack) { return stack.getOrDefault(TechContent.ENERGY.get(), 0); }
    public static List<String> analysed(ItemStack stack) { return stack.getOrDefault(TechContent.DATABASE.get(), List.of()); }
    public static @Nullable GlobalPos link(ItemStack stack) { return stack.get(TechContent.LINK.get()); }
    /** Linked and charged: the camera works. */
    public static boolean active(ItemStack stack) { return link(stack) != null && energy(stack) > 0; }
    private static void spend(ItemStack stack, int amount) { stack.set(TechContent.ENERGY.get(), Math.max(0, energy(stack) - amount)); }

    /** The terminal in the player's hands, main hand first, or empty. */
    public static ItemStack held(Player player) {
        for (InteractionHand hand : InteractionHand.values()) if (player.getItemInHand(hand).getItem() instanceof TerminalItem) return player.getItemInHand(hand);
        return ItemStack.EMPTY;
    }

    /** The catalogued mob under the crosshair, within range and not behind a block. */
    public static @Nullable LivingEntity lookTarget(Player player, double range) {
        Vec3 eye = player.getEyePosition(), look = player.getViewVector(1), end = eye.add(look.scale(range));
        HitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        double reach = block.getType() == HitResult.Type.MISS ? range * range : block.getLocation().distanceToSqr(eye);
        AABB sweep = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, sweep,
                entity -> entity instanceof LivingEntity living && living.isAlive() && !entity.isSpectator() && Specimens.of(entity.getType()).isPresent(), reach);
        return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
    }

    // --- use ---
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) net.megonha.ucdm.client.DatabaseScreen.openTerminal(hand);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    /** Sneak + click on a UCDM computer: link to it and swap databases. */
    @Override public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isSecondaryUseActive() || !(context.getLevel().getBlockEntity(context.getClickedPos()) instanceof ComputerBlockEntity))
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {
            ItemStack stack = context.getItemInHand();
            BlockPos pos = context.getClickedPos();
            stack.set(TechContent.LINK.get(), GlobalPos.of(context.getLevel().dimension(), pos));
            Upload upload = sync(server, stack);
            server.displayClientMessage(Component.translatable("tech.ucdm.terminal.linked", pos.getX(), pos.getY(), pos.getZ())
                    .append(upload == Upload.OFFLINE ? Component.translatable("tech.ucdm.terminal.offline_note") : Component.empty())
                    .withStyle(ChatFormatting.AQUA), true);
            context.getLevel().playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6F, 1.8F);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) return;
        boolean inHand = player.getMainHandItem() == stack || player.getOffhandItem() == stack;
        if (inHand && active(stack) && !player.getAbilities().instabuild) spend(stack, HOLD_DRAIN);
        if (player.tickCount % 20 == slot % 20 && link(stack) != null) sync(player, stack);
    }

    /**
     * Uploads what the terminal analysed to its computer and copies the computer's whole database back, when the
     * computer is in this dimension, loaded and powered.
     */
    public static Upload sync(ServerPlayer player, ItemStack stack) {
        GlobalPos link = link(stack);
        if (link == null) return Upload.UNLINKED;
        ServerLevel level = player.server.getLevel(link.dimension());
        if (level == null || !level.isLoaded(link.pos()) || !(level.getBlockEntity(link.pos()) instanceof ComputerBlockEntity computer)) return Upload.UNREACHABLE;
        if (!computer.online()) return Upload.OFFLINE;
        computer.upload(analysed(stack));
        List<String> merged = new ArrayList<>(computer.database());
        for (String id : analysed(stack)) if (!merged.contains(id)) merged.add(id);
        if (!merged.equals(analysed(stack))) stack.set(TechContent.DATABASE.get(), List.copyOf(merged));
        if (computer.database().size() >= Specimens.ALL.size()) {
            var advancement = player.server.getAdvancements().get(DATABASE_ADVANCEMENT);
            if (advancement != null) player.getAdvancements().award(advancement, "analysed_all");
        }
        return Upload.SENT;
    }

    /** Every few ticks: analyse the catalogued mob the holder is looking at, if it is new to this terminal. */
    public static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 4 != 0 || player.isSpectator()) return;
        ItemStack stack = held(player);
        if (stack.isEmpty() || !active(stack)) return;
        LivingEntity target = lookTarget(player, RANGE);
        if (target == null) return;
        analyse(player, stack, target);
    }

    /** Records the target's species; returns false if the terminal already had it or lacks the charge. */
    public static boolean analyse(ServerPlayer player, ItemStack stack, LivingEntity target) {
        Optional<Specimens.Specimen> specimen = Specimens.of(target.getType());
        if (specimen.isEmpty() || analysed(stack).contains(specimen.get().id())) return false;
        if (!player.getAbilities().instabuild) {
            if (energy(stack) < ANALYSIS_COST) return false;
            spend(stack, ANALYSIS_COST);
        }
        List<String> list = new ArrayList<>(analysed(stack));
        list.add(specimen.get().id());
        stack.set(TechContent.DATABASE.get(), List.copyOf(list));
        Upload upload = sync(player, stack);
        player.displayClientMessage(Component.translatable("tech.ucdm.terminal.analysed", target.getType().getDescription())
                .append(Component.translatable("tech.ucdm.terminal.upload." + upload.name().toLowerCase())).withStyle(ChatFormatting.AQUA), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.7F, 1.6F);
        return true;
    }

    // --- looks ---
    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13F * energy(stack) / CAPACITY); }
    @Override public int getBarColor(ItemStack stack) { return Mth.hsvToRgb(0.5F, 0.85F, 1); }
    @Override public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) { return slotChanged || oldStack.getItem() != newStack.getItem(); }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tech.ucdm.energy", EnergyBuffer.format(energy(stack)), EnergyBuffer.format(CAPACITY)).withStyle(ChatFormatting.AQUA));
        GlobalPos link = link(stack);
        tooltip.add(link == null ? Component.translatable("tech.ucdm.terminal.unlinked").withStyle(ChatFormatting.RED)
                : Component.translatable("tech.ucdm.terminal.link", link.pos().getX(), link.pos().getY(), link.pos().getZ()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tech.ucdm.terminal.count", analysed(stack).size(), Specimens.ALL.size()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.ucdm.ucdm_terminal.tooltip").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
