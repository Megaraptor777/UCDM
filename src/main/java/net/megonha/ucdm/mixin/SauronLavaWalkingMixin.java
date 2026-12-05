package net.megonha.ucdm.mixin;

import net.megonha.ucdm.item.SauronEquipment;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class SauronLavaWalkingMixin {
    @Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
    private void ucdm$standOnLava(FluidState fluid, CallbackInfoReturnable<Boolean> callback) {
        if (SauronEquipment.lavaBoots((LivingEntity) (Object) this, fluid)) callback.setReturnValue(true);
    }
}
