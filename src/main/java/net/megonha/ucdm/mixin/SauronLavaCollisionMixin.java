package net.megonha.ucdm.mixin;

import net.megonha.ucdm.item.SauronEquipment;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LiquidBlock.class)
public abstract class SauronLavaCollisionMixin {
    @Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
    private void ucdm$lavaSurface(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context,
                                 CallbackInfoReturnable<VoxelShape> callback) {
        if (!(context instanceof EntityCollisionContext collision) || !(collision.getEntity() instanceof LivingEntity entity)
                || !SauronEquipment.lavaBoots(entity, state.getFluidState()) || level.getFluidState(pos.above()).is(FluidTags.LAVA)) return;
        // Vanilla's strider support is only half a block high; the boots support the actual lava surface.
        VoxelShape surface = Shapes.box(0, 0, 0, 1, state.getFluidState().getHeight(level, pos), 1);
        if (context.isAbove(surface, pos, true)) callback.setReturnValue(surface);
    }
}
