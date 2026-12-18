package net.megonha.ucdm.lab;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.MadeInSauronEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Sauron Update: Made In Sauron no longer hatches from an egg. It sleeps, frozen, in the cryogenic chamber of the
 * Laboratório Maximus ({@link MaximusLabFeature}). One click on the chamber's computer, or breaking any pane of the
 * cage, sets it free: the cage shatters and it wakes up.
 */
public final class MaximusLab {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(UCDM.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(UCDM.MODID);
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, UCDM.MODID);

    public static final DeferredBlock<CryoGlassBlock> CRYO_GLASS = BLOCKS.register("cryo_glass", () -> new CryoGlassBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS)
            .mapColor(MapColor.ICE).sound(SoundType.GLASS).lightLevel(state -> 4).noLootTable()));
    public static final DeferredBlock<MaximusComputerBlock> COMPUTER = BLOCKS.register("maximus_computer", () -> new MaximusComputerBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(3.5F, 6).sound(SoundType.METAL).lightLevel(state -> 7).noOcclusion().requiresCorrectToolForDrops()));
    public static final DeferredItem<BlockItem> CRYO_GLASS_ITEM = ITEMS.registerSimpleBlockItem(CRYO_GLASS, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> COMPUTER_ITEM = ITEMS.registerSimpleBlockItem(COMPUTER, new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredHolder<Feature<?>, MaximusLabFeature> LAB = FEATURES.register("maximus_lab", MaximusLabFeature::new);

    private MaximusLab() { }
    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); FEATURES.register(bus); }

    /**
     * Wakes the Made In Sauron frozen in the chamber near {@code pos}: it turns on {@code waker} (if any), and every
     * pane of cryogenic glass around it shatters. Returns false if there is none asleep nearby.
     */
    public static boolean release(ServerLevel level, BlockPos pos, LivingEntity waker) {
        MadeInSauronEntity sauron = level.getEntitiesOfClass(MadeInSauronEntity.class, new AABB(pos).inflate(24), MadeInSauronEntity::isFrozen)
                .stream().findFirst().orElse(null);
        if (sauron == null) return false;
        if (waker instanceof ServerPlayer player && !net.megonha.ucdm.entity.BossProgression.mayCall(player, UCDM.SAURON.get())) return true;   // the computer refuses (not "empty")
        sauron.thaw(waker);
        // The cage shatters: every pane around it (it is long, so look well beyond the hitbox), with ice and glass flying.
        AABB around = sauron.getBoundingBox().inflate(6, 4, 13);
        for (BlockPos glass : BlockPos.betweenClosed(BlockPos.containing(around.minX, around.minY - 1, around.minZ), BlockPos.containing(around.maxX, around.maxY + 2, around.maxZ)))
            if (level.getBlockState(glass).is(CRYO_GLASS.get())) level.destroyBlock(glass.immutable(), false);
        double x = sauron.getX(), y = sauron.getY(0.5), z = sauron.getZ();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), x, y, z, 200, 2.5, 3.5, 2.5, 0.4);
        level.sendParticles(ParticleTypes.SNOWFLAKE, x, y, z, 120, 3, 4, 3, 0.15);
        level.sendParticles(ParticleTypes.FLAME, x, y, z, 80, 2, 3, 2, 0.1);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 1, 0, 0, 0, 0);
        level.playSound(null, x, y, z, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 3, 0.6F);
        level.playSound(null, x, y, z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 4, 0.65F);
        level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2, 0.8F);
        for (ServerPlayer player : level.getPlayers(p -> p.distanceToSqr(sauron) < 64 * 64)) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 25));
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.ucdm.maximus.subtitle").withStyle(ChatFormatting.GOLD)));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("message.ucdm.maximus.title").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
            player.sendSystemMessage(Component.translatable("message.ucdm.maximus.chat").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
        }
        return true;
    }
}
