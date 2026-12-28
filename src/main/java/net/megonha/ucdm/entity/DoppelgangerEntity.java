package net.megonha.ucdm.entity;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * Doppelganger: the dark copy of a player Rocket Tyrant killed, raised by his necromancy for the next fight. It has the
 * player's face (drawn by the client from their skin, translucent and in black and white like everything he raises),
 * a player's 20 health and copies of the armour and the items in hand they died with, which it never drops. It fights
 * like them: with the sword (or whatever they held) in melee, or with the bow from afar, but its blows are capped.
 */
public class DoppelgangerEntity extends Monster implements RangedAttackMob {
    private static final EntityDataAccessor<Optional<UUID>> ORIGINAL = SynchedEntityData.defineId(DoppelgangerEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> NAME = SynchedEntityData.defineId(DoppelgangerEntity.class, EntityDataSerializers.STRING);
    private CompoundTag record = new CompoundTag();
    private boolean armed;

    public DoppelgangerEntity(EntityType<? extends Monster> type, Level level) { super(type, level); setPersistenceRequired(); xpReward = 10; }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.ATTACK_DAMAGE, 1)
                .add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.FOLLOW_RANGE, 64);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(ORIGINAL, Optional.empty()); builder.define(NAME, "");
    }
    @Override protected void registerGoals() { goalSelector.addGoal(0, new FloatGoal(this)); }
    /** The player it copies (their UUID), for the skin and to find whether its original is near. */
    public UUID original() { return entityData.get(ORIGINAL).orElse(null); }
    public String originalName() { return entityData.get(NAME); }

    /** Becomes the copy of a remembered player: their name and face, their armour and the items they held. */
    void setup(CompoundTag record, HolderLookup.Provider registries) {
        this.record = record.copy();
        entityData.set(ORIGINAL, Optional.of(record.getUUID("Id")));
        entityData.set(NAME, record.getString("Name"));
        for (Tag tag : record.getList("Items", Tag.TAG_COMPOUND)) {
            CompoundTag item = (CompoundTag) tag;
            EquipmentSlot slot;
            try { slot = EquipmentSlot.byName(item.getString("Slot")); } catch (IllegalArgumentException e) { continue; }
            setItemSlot(slot, ItemStack.parseOptional(registries, item.getCompound("Item")));
            setDropChance(slot, 0);   // copies: never dropped
        }
        arm();
    }
    /** Melee, or the bow if that is what they held. */
    private void arm() {
        if (armed) return;
        armed = true;
        if (getMainHandItem().getItem() instanceof BowItem) goalSelector.addGoal(2, new RangedBowAttackGoal<>(this, 1.0, 20, 18));
        else goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
    }
    @Override public void performRangedAttack(LivingEntity target, float power) {
        ItemStack bow = getMainHandItem(), arrows = new ItemStack(Items.ARROW);
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, arrows, power, bow);
        double dx = target.getX() - getX(), dz = target.getZ() - getZ(), dy = target.getY(0.33) - arrow.getY();
        arrow.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.6F, 6);
        playSound(SoundEvents.SKELETON_SHOOT, 1, 1 / (getRandom().nextFloat() * 0.4F + 0.8F));
        level().addFreshEntity(arrow);
    }
    @Override public Component getName() {
        return originalName().isEmpty() ? super.getName() : Component.translatable("entity.ucdm.doppelganger.of", originalName());
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PLAYER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SOUL_ESCAPE.value(); }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.put("Record", record); }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        record = tag.getCompound("Record");
        if (record.hasUUID("Id")) { entityData.set(ORIGINAL, Optional.of(record.getUUID("Id"))); entityData.set(NAME, record.getString("Name")); }
        arm();
    }
}
