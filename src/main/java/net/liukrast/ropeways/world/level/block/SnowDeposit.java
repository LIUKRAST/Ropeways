package net.liukrast.ropeways.world.level.block;

import net.liukrast.ropeways.RopewaysConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public final class SnowDeposit {
    public static final int MAX_SLOPE = 3;
    private static final int MAX_SLIDES = 8;
    private static final int MAX_DROP = 16;

    private SnowDeposit() {}

    public static boolean deposit(Level level, BlockHitResult hit) {
        if (hit.getType() == BlockHitResult.Type.MISS || hit.getDirection() == Direction.DOWN) return false;
        BlockPos pos = hit.getBlockPos();
        if (meltsIn(level.getBiome(pos).value())) return false;
        BlockState state = level.getBlockState(pos);
        BlockPos start = accepts(level, pos, state) || isEmpty(state) ? pos : pos.relative(hit.getDirection());
        BlockPos surface = surface(level, start);
        if (surface == null) return false;
        return addLayer(level, settle(level, surface));
    }

    public static boolean meltsIn(Biome biome) {
        return biome.getBaseTemperature() > RopewaysConfig.meltingTemperature();
    }

    public static BlockPos settle(Level level, BlockPos surface) {
        BlockPos current = surface;
        for (int i = 0; i < MAX_SLIDES; i++) {
            int height = height(level, current) + 1;
            BlockPos lowest = null;
            int lowestHeight = height - MAX_SLOPE;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos neighbour = surface(level, current.relative(direction));
                if (neighbour == null) continue;
                int neighbourHeight = height(level, neighbour);
                if (neighbourHeight < lowestHeight) {
                    lowest = neighbour;
                    lowestHeight = neighbourHeight;
                }
            }
            if (lowest == null) break;
            current = lowest;
        }
        return current;
    }

    public static @Nullable BlockPos surface(Level level, BlockPos start) {
        BlockPos pos = start;
        for (int i = 0; i < MAX_DROP; i++) {
            if (!level.isLoaded(pos)) return null;
            BlockState state = level.getBlockState(pos);
            if (accepts(level, pos, state)) return pos;
            if (!isEmpty(state)) return null;
            BlockPos below = pos.below();
            BlockState belowState = level.getBlockState(below);
            if (accepts(level, below, belowState)) return below;
            if (Blocks.SNOW.defaultBlockState().canSurvive(level, pos)) return pos;
            if (!isEmpty(belowState)) return null;
            pos = below;
        }
        return null;
    }

    public static int height(Level level, BlockPos surface) {
        return surface.getY() * SnowLayerBlock.MAX_HEIGHT + SnowGrooming.layers(level.getBlockState(surface));
    }

    public static boolean addLayer(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockState result;
        if (state.is(Blocks.SNOW)) {
            int layers = state.getValue(SnowLayerBlock.LAYERS) + 1;
            result = layers >= SnowLayerBlock.MAX_HEIGHT ? Blocks.SNOW_BLOCK.defaultBlockState() : state.setValue(SnowLayerBlock.LAYERS, layers);
        } else if (state.getBlock() instanceof PisteMarkerBlock) {
            if (!accepts(level, pos, state)) return false;
            result = state.setValue(PisteMarkerBlock.SNOW, state.getValue(PisteMarkerBlock.SNOW) + 1);
        } else if (isEmpty(state) && Blocks.SNOW.defaultBlockState().canSurvive(level, pos)) {
            result = Blocks.SNOW.defaultBlockState();
        } else return false;
        return level.setBlock(pos, result, Block.UPDATE_ALL);
    }

    private static boolean accepts(Level level, BlockPos pos, BlockState state) {
        if (state.is(Blocks.SNOW)) return state.getValue(SnowLayerBlock.LAYERS) < SnowLayerBlock.MAX_HEIGHT;
        if (state.getBlock() instanceof PisteMarkerBlock)
            return state.getValue(PisteMarkerBlock.SNOW) < SnowLayerBlock.MAX_HEIGHT
                    && !(level.getBlockState(pos.below()).getBlock() instanceof PisteMarkerBlock)
                    && Blocks.SNOW.defaultBlockState().canSurvive(level, pos);
        return false;
    }

    private static boolean isEmpty(BlockState state) {
        return state.canBeReplaced() && state.getFluidState().isEmpty() && !state.is(Blocks.SNOW);
    }
}
