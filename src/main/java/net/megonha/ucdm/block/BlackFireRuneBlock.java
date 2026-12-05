package net.megonha.ucdm.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * A rune of the seal, carved in blackstone by the four mages who bound Rocket Tyrant: purple or white, glowing while
 * the seal holds and going dark (LIT=false) once it is broken. As unbreakable as the seal itself.
 */
public class BlackFireRuneBlock extends Block {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public BlackFireRuneBlock(Properties properties) { super(properties); registerDefaultState(stateDefinition.any().setValue(LIT, true)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(LIT); }
}
