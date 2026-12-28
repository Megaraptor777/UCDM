package net.megonha.ucdm.mixin;

import net.megonha.ucdm.client.StalkVeil;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The body of whoever drank an Arkarnis's stealth is drawn translucent: no event lets its colour be changed. */
@Mixin(LivingEntityRenderer.class)
public abstract class StalkVeilMixin {
    @ModifyArg(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"), index = 4)
    private int ucdm$veil(int color) { return StalkVeil.body(color); }
}
