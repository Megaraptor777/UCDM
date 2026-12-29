package net.megonha.ucdm.entity;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A flask of a Giga Lurker's venom: thrown, it breaks where it lands and leaves the same pool as its spit does. */
public class VenomFlaskEntity extends ThrowableItemProjectile {
    public VenomFlaskEntity(EntityType<? extends VenomFlaskEntity> type, Level level) { super(type, level); }
    public VenomFlaskEntity(Level level, LivingEntity owner) { super(MonsterUpdate4.VENOM_FLASK_ENTITY.get(), owner, level); }
    @Override protected Item getDefaultItem() { return MonsterUpdate4.VENOM_FLASK.get(); }
    @Override protected double getDefaultGravity() { return 0.05; }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide && tickCount % 2 == 0) level().addParticle(VenomPoolEntity.VENOM, getX(), getY() + 0.12, getZ(), 0, 0, 0);
    }
    @Override protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(level() instanceof ServerLevel server) || isRemoved()) return;
        Vec3 at = result.getLocation().subtract(getDeltaMovement().normalize().scale(0.2));
        server.playSound(null, at.x, at.y, at.z, UCDM.VENOM_FLASK_BREAK.get(), SoundSource.NEUTRAL, 1.4F, 0.95F + random.nextFloat() * 0.1F);
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, getItem()), at.x, at.y, at.z, 12, 0.1, 0.1, 0.1, 0.12);
        VenomPoolEntity.splash(server, at, 0.9);
        VenomPoolEntity.spill(server, at, getOwner() instanceof LivingEntity owner ? owner : null);
        discard();
    }

    /** The flask in the hand. */
    public static class Flask extends Item {
        public Flask() { super(new Properties().stacksTo(16)); }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS, 0.6F, 0.4F + level.random.nextFloat() * 0.1F);
            player.getCooldowns().addCooldown(this, 12);
            if (!level.isClientSide) {
                VenomFlaskEntity flask = new VenomFlaskEntity(level, player);
                flask.setItem(stack);
                flask.shootFromRotation(player, player.getXRot(), player.getYRot(), -8, 1.1F, 0.8F);
                level.addFreshEntity(flask);
            }
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) { lines.add(Component.translatable("item.ucdm.venom_flask.tooltip").withStyle(ChatFormatting.GRAY)); }
    }
}
