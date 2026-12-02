package net.liukrast.ropeways.world.level.block;

import com.simibubi.create.foundation.utility.BlockHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public interface DyedBlock {
    DyeColor getColor();
    Block getColoredBlock(DyeColor color);
    DyeColor defaultColor();

    default void applyDye(BlockState state, Level world, BlockPos pos, DyeColor color) {
        if(color == getColor()) return;
        BlockState newState = getColoredBlock(color).defaultBlockState();
        newState = BlockHelper.copyProperties(state, newState);

        world.setBlockAndUpdate(pos, newState);
    }
}
