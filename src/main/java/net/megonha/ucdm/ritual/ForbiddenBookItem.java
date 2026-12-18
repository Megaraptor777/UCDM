package net.megonha.ucdm.ritual;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.BossMovement;
import net.megonha.ucdm.entity.XalthurionEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.LootTableLoadEvent;

/**
 * The Forbidden Book, Xal'thurion's summoning: a cursed book found now and then in woodland mansion and ancient city
 * chests. Read aloud at an enchanting table, it calls the Elder of Humanity: the table's glyphs rise, darkness falls on
 * the reader, a laugh echoes and Xal'thurion steps out of a bolt of lightning. The book is spent.
 */
public class ForbiddenBookItem extends Item {
    /** Chances of the book in a chest: a woodland mansion's, an ancient city's. */
    public static final int MANSION_IN = 5, ANCIENT_CITY_IN = 8;
    public static final String POOL = "ucdm_forbidden_book";

    public ForbiddenBookItem(Properties properties) { super(properties); }

    @Override public boolean isFoil(ItemStack stack) { return true; }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ucdm.forbidden_book.lore").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        tooltip.add(Component.translatable("item.ucdm.forbidden_book.hint").withStyle(ChatFormatting.GRAY));
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        if (!context.getLevel().getBlockState(context.getClickedPos()).is(Blocks.ENCHANTING_TABLE)) return InteractionResult.PASS;
        if (context.getLevel() instanceof ServerLevel level && context.getPlayer() instanceof ServerPlayer player && read(player, level, context.getClickedPos()))
            if (!player.isCreative()) context.getItemInHand().shrink(1);
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    /** Reads the book at the table: Xal'thurion comes (unless he already walks nearby). Returns whether he came. */
    public static boolean read(ServerPlayer player, ServerLevel level, BlockPos table) {
        if (!level.getEntitiesOfClass(XalthurionEntity.class, player.getBoundingBox().inflate(128)).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.ucdm.xalthurion.already").withStyle(ChatFormatting.DARK_PURPLE), true);
            return false;
        }
        if (!net.megonha.ucdm.entity.BossProgression.mayCall(player, UCDM.XALTHURION.get())) return false;   // the pages stay silent and the book is kept
        XalthurionEntity boss = UCDM.XALTHURION.get().create(level);
        if (boss == null) return false;
        Vec3 spot = null;
        for (int attempt = 0; attempt < 12 && spot == null; attempt++) {
            double angle = player.getRandom().nextDouble() * Math.PI * 2, distance = 8 + player.getRandom().nextDouble() * 6;
            spot = BossMovement.nearbyLanding(level, boss, Vec3.atCenterOf(table).add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
        }
        if (spot == null) {
            player.displayClientMessage(Component.translatable("message.ucdm.xalthurion.no_room").withStyle(ChatFormatting.DARK_PURPLE), true);
            return false;
        }
        // The glyphs of the table rise into the air and swirl, and darkness falls on the reader.
        level.sendParticles(ParticleTypes.ENCHANT, table.getX() + 0.5, table.getY() + 1.2, table.getZ() + 0.5, 120, 0.6, 0.8, 0.6, 1.2);
        level.sendParticles(ParticleTypes.SOUL, table.getX() + 0.5, table.getY() + 1.4, table.getZ() + 0.5, 20, 0.4, 0.4, 0.4, 0.03);
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 140, 0));
        float yaw = (float) Math.toDegrees(Math.atan2(player.getZ() - spot.z, player.getX() - spot.x)) - 90;
        boss.moveTo(spot.x, spot.y, spot.z, yaw, 0);
        level.addFreshEntity(boss);
        boss.setTarget(player);
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) { bolt.moveTo(spot); bolt.setVisualOnly(true); level.addFreshEntity(bolt); }
        level.sendParticles(ParticleTypes.LARGE_SMOKE, spot.x, spot.y + 2, spot.z, 60, 1.2, 2, 1.2, 0.05);
        level.playSound(null, spot.x, spot.y, spot.z, UCDM.XALTHURION_LAUGH.get(), SoundSource.HOSTILE, 5, 0.9F);
        level.playSound(null, table, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.5F, 0.5F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 1.5F, 0.7F);
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.xalthurion.subtitle").withStyle(ChatFormatting.GOLD)));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.xalthurion.title").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)));
        player.sendSystemMessage(Component.translatable("message.ucdm.xalthurion.chat").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        return true;
    }

    /** The book among a woodland mansion's and an ancient city's treasures. */
    public static void lootTables(LootTableLoadEvent event) {
        ResourceLocation name = event.getName();
        int in = name.equals(ResourceLocation.withDefaultNamespace("chests/woodland_mansion")) ? MANSION_IN
                : name.equals(ResourceLocation.withDefaultNamespace("chests/ancient_city")) ? ANCIENT_CITY_IN : 0;
        if (in == 0) return;
        event.getTable().addPool(LootPool.lootPool().name(POOL).setRolls(ConstantValue.exactly(1))
                .add(LootItem.lootTableItem(Summons.FORBIDDEN_BOOK.get()).setWeight(1))
                .add(EmptyLootItem.emptyItem().setWeight(in - 1)).build());
    }
}
