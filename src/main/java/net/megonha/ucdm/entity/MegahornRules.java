package net.megonha.ucdm.entity;

import java.util.Map;
import java.util.WeakHashMap;
import net.megonha.ucdm.UCDM;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** What a Megahorn leaves behind: weapons numbed on its blades, chitin that mends an elytra on an anvil, and the trail of the violet rockets. */
public final class MegahornRules {
    private static final Map<Player, Long> NUMBED = new WeakHashMap<>();
    private MegahornRules() { }

    public static void register(IEventBus bus) { bus.addListener(MegahornRules::attack); bus.addListener(MegahornRules::anvil); bus.addListener(MegahornRules::trail); }

    /** Its blades have stopped that weapon: it deals no blows for that long. */
    static void numb(Player player, int ticks) {
        NUMBED.put(player, player.level().getGameTime() + ticks);
        ItemStack weapon = player.getMainHandItem(); if (!weapon.isEmpty()) player.getCooldowns().addCooldown(weapon.getItem(), ticks);
        player.resetAttackStrengthTicker();
    }
    static boolean numbed(Player player) { Long until = NUMBED.get(player); return until != null && player.level().getGameTime() < until; }
    private static void attack(AttackEntityEvent event) { if (!event.getEntity().level().isClientSide && numbed(event.getEntity())) event.setCanceled(true); }

    /** Purple chitin mends an elytra as phantom membrane does: a quarter of it each. */
    static void anvil(AnvilUpdateEvent event) {
        ItemStack wings = event.getLeft(), chitin = event.getRight();
        if (!(wings.getItem() instanceof ElytraItem) || !wings.isDamaged() || !chitin.is(MonsterUpdate11.PURPLE_CHITIN.get())) return;
        ItemStack mended = wings.copy(); int used = 0, each = mended.getMaxDamage() / 4;
        while (used < chitin.getCount() && mended.getDamageValue() > 0) { mended.setDamageValue(Math.max(0, mended.getDamageValue() - each)); used++; }
        int before = wings.getOrDefault(DataComponents.REPAIR_COST, 0), cost = before + chitin.getOrDefault(DataComponents.REPAIR_COST, 0) + used;
        String name = event.getName();
        if (name != null && !StringUtil.isBlank(name)) { if (!name.equals(wings.getHoverName().getString())) { cost++; mended.set(DataComponents.CUSTOM_NAME, Component.literal(name)); } }
        else if (wings.has(DataComponents.CUSTOM_NAME)) { cost++; mended.remove(DataComponents.CUSTOM_NAME); }
        mended.set(DataComponents.REPAIR_COST, AnvilMenu.calculateIncreasedRepairCost(before));
        event.setOutput(mended); event.setMaterialCost(used); event.setCost(cost);
    }

    private static void trail(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof FireworkRocketEntity rocket) || !(rocket.level() instanceof ServerLevel server) || !rocket.getItem().is(UCDM.VIOLET_ROCKET.get())) return;
        server.sendParticles(MegahornEntity.VIOLET, rocket.getX(), rocket.getY(), rocket.getZ(), 4, 0.12, 0.12, 0.12, 0);
        if (rocket.tickCount % 2 == 0) server.sendParticles(net.minecraft.core.particles.ParticleTypes.DRAGON_BREATH, rocket.getX(), rocket.getY(), rocket.getZ(), 1, 0.05, 0.05, 0.05, 0.01);
    }
}
