package net.megonha.ucdm.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * A second hitbox of a long creature (a head, a tail), like the Ender Dragon's: hitting it or using an item on it is the
 * same as doing so to the creature. It follows the body as it turns and never collides with blocks or other entities.
 */
public class BodyPart extends PartEntity<LivingEntity> {
    private final EntityDimensions size;

    public BodyPart(LivingEntity owner, float width, float height) {
        super(owner);
        size = EntityDimensions.scalable(width, height);
        noPhysics = true;
        refreshDimensions();
    }

    /** Puts it {@code right}, {@code up} and {@code front} blocks from the owner's feet, as its body is turned; as much nearer or farther as it is smaller or bigger than usual. */
    public void place(double right, double up, double front) {
        LivingEntity owner = getParent();
        float age = owner.getAgeScale() * owner.getScale();
        if (Math.abs(getBbWidth() - size.width() * age) > 1e-3) refreshDimensions();
        put(owner.position().add(offset(owner.yBodyRot, right, up, front).scale(age)));
    }
    /** Puts its base at that point of the world. */
    void put(Vec3 at) {
        xo = xOld = getX(); yo = yOld = getY(); zo = zOld = getZ();
        setPos(at.x, at.y, at.z);
    }
    /** From a creature's own axes (its right, up, ahead) to the world's. */
    public static Vec3 offset(float yaw, double right, double up, double front) {
        double sin = Mth.sin(yaw * Mth.DEG_TO_RAD), cos = Mth.cos(yaw * Mth.DEG_TO_RAD);
        return new Vec3(-sin * front - cos * right, up, cos * front - sin * right);
    }

    /** Not the owner's type: a search for creatures of that type must not find their tails. */
    @Override public EntityType<?> getType() { return EntityType.MARKER; }
    @Override public Component getName() { return getParent().getName(); }
    @Override public EntityDimensions getDimensions(Pose pose) { return size.scale(getParent().getAgeScale() * getParent().getScale()); }
    @Override public boolean isPickable() { return !getParent().isRemoved(); }
    @Override public boolean isInvisible() { return getParent().isInvisible(); }
    @Override public ItemStack getPickResult() { return getParent().getPickResult(); }
    @Override public boolean is(Entity entity) { return this == entity || getParent() == entity; }
    @Override public boolean hurt(DamageSource source, float amount) { return getParent().hurt(source, amount); }
    @Override public InteractionResult interact(Player player, InteractionHand hand) { return getParent().interact(player, hand); }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
