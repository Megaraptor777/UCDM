package net.megonha.ucdm.item;

import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.HarkerEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/** Carved from the fang of an alpha: it calls every Harker of its owner nearby, whatever they were told to do, to them or against whoever they are aiming at. */
public class AlphaWhistleItem extends Item {
    public static final double CALL_RANGE = 48, AIM_RANGE = 40;
    public AlphaWhistleItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            LivingEntity prey = aimed(player);
            List<HarkerEntity> pack = server.getEntitiesOfClass(HarkerEntity.class, player.getBoundingBox().inflate(CALL_RANGE), h -> h.isAlive() && !h.isBaby() && !h.isVehicle() && h.isTame() && h.isOwnedBy(player));
            for (HarkerEntity harker : pack) harker.whistled(prey != null && harker.wantsToAttack(prey, player) && harker.canAttack(prey) ? prey : null);
            server.playSound(null, player.blockPosition(), UCDM.ALPHA_WHISTLE_CALL.get(), SoundSource.PLAYERS, 2, prey == null ? 1 : 1.2F);
            Vec3 lips = player.getEyePosition().add(player.getLookAngle().scale(0.5));
            server.sendParticles(ParticleTypes.NOTE, lips.x, lips.y, lips.z, 3, 0.2, 0.15, 0.2, 1);
            if (prey != null && !pack.isEmpty()) server.sendParticles(ParticleTypes.CRIT, prey.getX(), prey.getY(1.1), prey.getZ(), 10, 0.3, 0.1, 0.3, 0.1);
            player.displayClientMessage(pack.isEmpty() ? Component.translatable("message.ucdm.alpha_whistle.none") : prey == null ? Component.translatable("message.ucdm.alpha_whistle.come", pack.size())
                    : Component.translatable("message.ucdm.alpha_whistle.attack", pack.size(), prey.getDisplayName()), true);
        }
        player.getCooldowns().addCooldown(this, 20);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
    /** Whoever the player is looking at, unless it is one of their own. */
    static LivingEntity aimed(Player player) {
        Vec3 eye = player.getEyePosition(), end = eye.add(player.getLookAngle().scale(AIM_RANGE));
        HitResult wall = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1), e -> !e.isSpectator() && e.isPickable() && e != player.getVehicle(), 0.3F);
        if (hit == null) return null;
        Entity at = hit.getEntity() instanceof PartEntity<?> part ? part.getParent() : hit.getEntity();
        return at instanceof LivingEntity living && living.isAlive() && living != player && !(living instanceof OwnableEntity pet && player.getUUID().equals(pet.getOwnerUUID())) ? living : null;
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.ucdm.alpha_whistle.desc").withStyle(ChatFormatting.BLUE)); tooltip.add(Component.translatable("item.ucdm.alpha_whistle.desc2").withStyle(ChatFormatting.BLUE));
    }
}
