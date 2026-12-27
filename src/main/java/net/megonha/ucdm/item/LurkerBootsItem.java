package net.megonha.ucdm.item;

import java.util.EnumMap;
import java.util.List;
import net.megonha.ucdm.UCDM;
import net.megonha.ucdm.entity.MonsterUpdate3;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** Lurker Boots: boots of lurker hide, as tough as iron ones. Walking into a wall climbs it, as a spider does; sneaking holds on to it. */
@EventBusSubscriber(modid = UCDM.MODID)
public class LurkerBootsItem extends ArmorItem {
    /** How fast they climb, in blocks a tick: as fast as a ladder, or a spider. */
    public static final double CLIMB = (0.2 - 0.08) * 0.98;
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(UCDM.MODID, "lurker_boots");
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> MATERIAL = UCDM.ARMOR_MATERIALS.register("lurker_boots", () -> {
        var defense = new EnumMap<Type, Integer>(Type.class);
        for (Type type : Type.values()) defense.put(type, 2);
        return new ArmorMaterial(defense, 12, SoundEvents.ARMOR_EQUIP_LEATHER, () -> Ingredient.of(MonsterUpdate3.LURKER_HIDE.get()), List.of(new ArmorMaterial.Layer(ID)), 0, 0);
    });
    public static final DeferredItem<LurkerBootsItem> BOOTS = UCDM.ITEMS.register("lurker_boots", () -> new LurkerBootsItem(MATERIAL));
    /** Loads the class, so that its items are registered. */
    public static void init() { }

    private LurkerBootsItem(Holder<ArmorMaterial> material) { super(material, Type.BOOTS, new Properties().durability(Type.BOOTS.getDurability(18))); }
    public static boolean worn(LivingEntity wearer) { return wearer.getItemBySlot(EquipmentSlot.FEET).is(BOOTS.get()); }

    /** The wall right beside it, if there is one. */
    private static Direction wall(Player player) {
        AABB body = player.getBoundingBox().deflate(0.01, 0.05, 0.01);
        for (Direction side : Direction.Plane.HORIZONTAL) if (!player.level().noCollision(player, body.expandTowards(side.getStepX() * 0.06, 0, side.getStepZ() * 0.06))) return side;
        return null;
    }
    /** The player moves itself on its own side, so both sides do the same. */
    @SubscribeEvent
    public static void climb(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!worn(player) || player.isSpectator() || player.isPassenger() || player.getAbilities().flying || player.isFallFlying() || player.isInWater() || player.isInLava() || player.onClimbable()) return;
        boolean holds = player.isShiftKeyDown() && !player.onGround();
        if (!player.horizontalCollision && !holds) return;
        Direction side = wall(player);
        if (side == null) return;
        Vec3 v = player.getDeltaMovement();
        if (holds) player.setDeltaMovement(v.x * 0.5, 0, v.z * 0.5); else player.setDeltaMovement(v.x, Math.max(v.y, CLIMB), v.z);
        player.resetFallDistance();
        if (holds || !player.level().isClientSide || player.onGround() || player.tickCount % 6 != 0) return;
        BlockState block = player.level().getBlockState(net.minecraft.core.BlockPos.containing(player.position().add(side.getStepX() * 0.6, 0.4, side.getStepZ() * 0.6)));
        player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), UCDM.GRIM_LURKER_STEP.get(), SoundSource.PLAYERS, 0.35F, 1.2F + player.getRandom().nextFloat() * 0.2F, false);
        if (!block.isAir()) for (int i = 0; i < 3; i++) player.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, block), player.getX() + side.getStepX() * 0.3 + player.getRandom().nextGaussian() * 0.12, player.getY() + 0.1 + player.getRandom().nextDouble() * 0.5, player.getZ() + side.getStepZ() * 0.3 + player.getRandom().nextGaussian() * 0.12, 0, 0, 0);
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".bonus").withStyle(ChatFormatting.GREEN));
    }
}
