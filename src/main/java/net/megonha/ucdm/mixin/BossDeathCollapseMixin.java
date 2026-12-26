package net.megonha.ucdm.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.megonha.ucdm.client.BossDeathAnimation;
import net.megonha.ucdm.client.HurtReaction;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every UCDM boss collapses with the same whole-body death motion, whatever its renderer, and every creature leans away from a blow. */
@Mixin(LivingEntityRenderer.class)
public abstract class BossDeathCollapseMixin {
    @Inject(method = "setupRotations", at = @At("TAIL"))
    private void ucdm$bossCollapse(LivingEntity entity, PoseStack pose, float bob, float yBodyRot, float partialTick, float scale, CallbackInfo callback) {
        BossDeathAnimation.collapse(entity, pose, partialTick);
        HurtReaction.stagger(entity, pose, partialTick);
    }
}
