package net.megonha.ucdm.ritual;

import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.BossMovement;
import net.megonha.ucdm.entity.ZasworderEntity;
import net.megonha.ucdm.network.ChallengePromptPayload;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class RustRitual {
    private static final String WATER_TICKS = "UcdmIronWaterTicks", PENDING = "UcdmRustChallengeUntil";
    public static final int SUMMON_DISTANCE = 16;
    private RustRitual() { }

    public static void entityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ItemEntity item && !item.level().isClientSide) tickWater(item);
    }

    public static void tickWater(ItemEntity entity) {
        if (!entity.getItem().is(Items.IRON_SWORD) || !entity.isInWater()) {
            entity.getPersistentData().remove(WATER_TICKS);
            return;
        }
        int ticks = entity.getPersistentData().getInt(WATER_TICKS) + 1;
        if (ticks >= 200) {
            entity.setItem(rustedSword(entity.getItem()));
            entity.getPersistentData().remove(WATER_TICKS);
        } else entity.getPersistentData().putInt(WATER_TICKS, ticks);
    }

    public static ItemStack rustedSword(ItemStack original) {
        ItemStack result = new ItemStack(UCDM.RUSTED_SWORD.get(), original.getCount());
        if (original.has(DataComponents.CUSTOM_NAME)) result.set(DataComponents.CUSTOM_NAME, original.get(DataComponents.CUSTOM_NAME));
        return result;
    }

    public static void openChallenge(ServerPlayer player) {
        player.getPersistentData().remove("UcdmGoldChallengeUntil");
        player.getPersistentData().remove("UcdmGoldChallengeDimension");
        player.getPersistentData().putLong(PENDING, player.serverLevel().getGameTime() + 6000);
        PacketDistributor.sendToPlayer(player, new ChallengePromptPayload());
    }

    public static boolean answer(ServerPlayer player, boolean accepted) {
        long expires = player.getPersistentData().getLong(PENDING);
        player.getPersistentData().remove(PENDING);
        if (!accepted || !player.isAlive() || expires <= player.serverLevel().getGameTime()) return false;
        if (!net.megonha.ucdm.entity.BossProgression.mayCall(player, UCDM.ZASWORDER.get())) return false;
        ServerLevel level = player.serverLevel();
        ZasworderEntity boss = UCDM.ZASWORDER.get().create(level);
        if (boss == null) return false;
        double initialAngle = Math.toRadians(player.getYRot());
        for (int i = 0; i < 16; i++) {
            double angle = initialAngle + i * Math.PI / 8;
            Vec3 around = player.position().add(Math.sin(angle) * SUMMON_DISTANCE, 0, Math.cos(angle) * SUMMON_DISTANCE);
            Vec3 spot = BossMovement.nearbyLanding(level, boss, around);
            if (spot == null) continue;
            boss.moveTo(spot.x, spot.y, spot.z, player.getYRot() + 180, 0);
            boss.finalizeSpawn(level, level.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.TRIGGERED, null);
            boss.setTarget(player);
            boss.beginEmergence();   // rises slowly out of a dark portal instead of appearing out of nowhere
            return level.addFreshEntity(boss);
        }
        player.displayClientMessage(Component.translatable("message.ucdm.zasworder_no_space"), false);
        return false;
    }
}
