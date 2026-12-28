package net.megonha.ucdm.entity;

import javax.annotation.Nullable;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Ice bomb, made of an Ice Lurker's frozen scale: thrown, it bursts where it lands and everything within 3 blocks of it, whoever threw
 * it too, is frozen over and slowed for 5 seconds, with little damage. Walls shelter from it; whoever does not feel the cold, neither.
 */
public class IceBombEntity extends ThrowableItemProjectile {
    public static final double RADIUS = 3;
    public static final float DAMAGE = 4;
    public static final int FROZEN = 100;

    public IceBombEntity(EntityType<? extends IceBombEntity> type, Level level) { super(type, level); }
    public IceBombEntity(Level level, LivingEntity owner) { super(MonsterUpdate7.ICE_BOMB_ENTITY.get(), owner, level); }
    @Override protected Item getDefaultItem() { return MonsterUpdate7.ICE_BOMB.get(); }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY() + 0.12, getZ(), random.nextGaussian() * 0.02, 0.01, random.nextGaussian() * 0.02);
    }
    @Override protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel server && !isRemoved()) { burst(server, result.getLocation()); discard(); }
    }
    private void burst(ServerLevel server, Vec3 at) {
        Vec3 from = at.subtract(getDeltaMovement().normalize().scale(0.1));   // just short of what it hit
        DamageSource cold = new DamageSource(server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.FREEZE), this, getOwner());
        for (LivingEntity victim : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().move(from.subtract(position())).inflate(RADIUS), e -> e.isAlive() && !e.isSpectator() && e.getBoundingBox().distanceToSqr(from) <= RADIUS * RADIUS && !sheltered(from, e))) {
            victim.invulnerableTime = 0;
            if (victim.hurt(cold, IceLurkerEntity.warm(victim) ? DAMAGE / 2 : DAMAGE)) freeze(victim, getOwner() instanceof LivingEntity owner ? owner : null);
        }
        server.playSound(null, at.x, at.y, at.z, UCDM.ICE_BOMB_BURST.get(), SoundSource.NEUTRAL, 1.4F, 0.95F + random.nextFloat() * 0.1F);
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), at.x, at.y + 0.2, at.z, 40, 0.25, 0.2, 0.25, 0.25);
        server.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.3, at.z, 12, 0.5, 0.25, 0.5, 0.06);
        for (int i = 0; i < 60; i++) {   // a shell of snowflakes flies out as far as it reaches
            double turn = i * 2.39996, up = 1 - 1.6 * i / 60, flat = Math.sqrt(Math.max(0, 1 - up * up));
            server.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 0.3, at.z, 0, Math.cos(turn) * flat, up * 0.7, Math.sin(turn) * flat, 0.34);
        }
    }
    /** Frozen over, and slowed, for {@link #FROZEN} ticks: the frost thaws two at a time. */
    private static void freeze(LivingEntity victim, @Nullable LivingEntity owner) {
        if (IceLurkerEntity.warm(victim)) return;
        victim.setTicksFrozen(Math.max(victim.getTicksFrozen(), victim.getTicksRequiredToFreeze() + 2 * FROZEN));
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FROZEN, 2), owner);
    }
    /** Whether blocks stand between that and all of it: its feet, its middle and its head. */
    private boolean sheltered(Vec3 from, LivingEntity victim) {
        for (double part : new double[]{0.5, 0.9, 0.1})
            if (level().clip(new ClipContext(from, victim.position().add(0, victim.getBbHeight() * part, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS) return false;
        return true;
    }

    /** The bomb in the hand: thrown like a snowball, a little heavier. */
    public static class Bomb extends Item {
        public Bomb() { super(new Properties().stacksTo(16)); }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.6F, 0.32F + level.random.nextFloat() * 0.08F);
            player.getCooldowns().addCooldown(this, 12);
            if (!level.isClientSide) {
                IceBombEntity bomb = new IceBombEntity(level, player);
                bomb.setItem(stack);
                bomb.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1.3F, 0.8F);
                level.addFreshEntity(bomb);
            }
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
            lines.add(net.minecraft.network.chat.Component.translatable("item.ucdm.ice_bomb.tooltip").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
}
