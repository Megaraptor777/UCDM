package net.megonha.ucdm.entity;

import net.megonha.ucdm.UCDM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

public final class PenasydGold {
    public static final TagKey<Item> GOLD = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "absorbable_gold"));
    private PenasydGold() { }
    public static boolean isGold(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(GOLD)) return true;
        if (stack.getItem() instanceof ArmorItem armor) return armor.getMaterial().equals(ArmorMaterials.GOLD);
        return stack.getItem() instanceof TieredItem tool && tool.getTier() == Tiers.GOLD;
    }
    public static float healing(ItemStack stack) {
        if (stack.is(Items.GOLD_NUGGET)) return 4;
        if (stack.is(Items.GOLD_BLOCK) || stack.is(Items.RAW_GOLD_BLOCK)) return 360;
        if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) return 320;
        if (stack.is(Items.GOLDEN_APPLE)) return 120;
        if (stack.getItem() instanceof ArmorItem || stack.getItem() instanceof TieredItem) return 80;
        return 40;
    }
    public static boolean available(PenasydEntity boss) { return net.megonha.ucdm.Config.PENASYD.passive("gold_absorption") && findAndConsume(boss, 0) > 0; }
    /** One bite of the gold on the ground around him, dropped or built; answers how much it healed, never more than that. */
    static float bite(PenasydEntity boss, float most) { return net.megonha.ucdm.Config.PENASYD.passive("gold_absorption") && boss.getHealth() < boss.getMaxHealth() ? findAndConsume(boss, most) : 0; }
    public static boolean consumeOne(PenasydEntity boss) { return bite(boss, 16) > 0; }
    /** What he has turned to gold himself does not feed him, and what players carry is theirs. With nothing to heal, he only looks. */
    private static float findAndConsume(PenasydEntity boss, float most) {
        if (!(boss.level() instanceof ServerLevel level)) return 0;
        boolean consume = most > 0;
        for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(8), entity -> entity.isAlive() && isGold(entity.getItem()) && !entity.getPersistentData().getBoolean("UcdmPenasydMidasGold"))) {
            float heal = healing(drop.getItem()); if (consume) heal = Math.min(heal, most);
            if (consume) { drop.getItem().shrink(1); if (drop.getItem().isEmpty()) drop.discard(); else drop.setItem(drop.getItem().copy()); boss.heal(heal); }
            return heal;
        }
        BlockPos center = boss.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -4, -8), center.offset(8, 4, 8))) {
            if (pos.distSqr(center) > 64 || !level.hasChunkAt(pos) || level.getBlockEntity(pos) != null) continue;
            var state = level.getBlockState(pos);
            if (state.getDestroySpeed(level, pos) < 0 || !isGold(new ItemStack(state.getBlock().asItem()))) continue;
            float heal = healing(new ItemStack(state.getBlock().asItem()));
            if (consume) {
                heal = Math.min(heal, most);
                if (!level.destroyBlock(pos, false, boss)) continue;
                boss.heal(heal);
            }
            return heal;
        }
        return 0;
    }
    private static boolean midasSource(DamageSource source) {
        if (!net.megonha.ucdm.Config.PENASYD.passive("midas_touch")) return false;
        return source.getEntity() instanceof PenasydEntity
                || source.getDirectEntity() instanceof GoldSpearEntity spear && spear.hasPenasydOwner();
    }
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !midasSource(event.getSource())
                || event.getEntity() instanceof net.minecraft.world.entity.player.Player || event.getEntity().getPersistentData().getBoolean("UcdmMidasApplied")) return;   // players keep all that is theirs
        var victim = event.getEntity(); victim.getPersistentData().putBoolean("UcdmMidasApplied", true);
        int count = Math.min(64, 4 + (int) Math.ceil(victim.getMaxHealth() / 100));
        ItemEntity gold = new ItemEntity(level, victim.getX(), victim.getY() + 0.5, victim.getZ(), new ItemStack(Items.GOLD_INGOT, count));
        gold.getPersistentData().putBoolean("UcdmPenasydMidasGold", true);
        gold.setDefaultPickUpDelay(); level.addFreshEntity(gold);
        level.sendParticles(LightAreaEffects.GOLD, victim.getX(), victim.getY() + 1, victim.getZ(), 40, 1, 1, 1, 0.04);
    }
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.player.Player) && midasSource(event.getSource())) event.getDrops().removeIf(drop -> !isBossTrophy(drop.getItem()));
    }
    private static boolean isBossTrophy(ItemStack stack) {
        return stack.is(UCDM.SAURON_EYE.get()) || stack.is(UCDM.GAIA_GEM.get()) || stack.is(UCDM.RUST_GEM.get())
                || stack.is(UCDM.PENASYD_TOTEM.get()) || stack.is(UCDM.CHROMATIC_SPIKE.get()) || stack.is(UCDM.SAURON_SCALE.get())
                || stack.is(UCDM.COLD_FIRE_TOTEM.get()) || stack.is(UCDM.KAKAREKO_TOTEM.get()) || stack.is(UCDM.MOTHOK_HEART.get()) || stack.is(UCDM.LUSHFIEND_FLOWER.get());
    }
}
