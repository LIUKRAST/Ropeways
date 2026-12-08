package net.liukrast.ropeways.world.level.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class SnowGrooming {
    private static final double STEP = .25;

    private SnowGrooming() {}

    public static int groomPath(Level level, Vec3 from, Vec3 to, double clearance) {
        int steps = Math.max(1, Mth.ceil(from.distanceTo(to) / STEP));
        int groomed = 0;
        for (int i = 0; i <= steps; i++)
            groomed += groomBelowBlade(level, from.lerp(to, i / (double) steps), clearance);
        return groomed;
    }

    public static int groomBelowBlade(Level level, Vec3 blade, double clearance) {
        BlockPos cell = BlockPos.containing(blade);
        int groomed = 0;
        int keep = Mth.clamp(Mth.floor((blade.y - cell.getY()) * SnowLayerBlock.MAX_HEIGHT), 0, SnowLayerBlock.MAX_HEIGHT);
        if (keep < SnowLayerBlock.MAX_HEIGHT && level.isLoaded(cell) && groom(level, cell, keep)) groomed++;
        for (BlockPos above = cell.above(); above.getY() < blade.y + clearance; above = above.above())
            if (level.isLoaded(above) && groom(level, above, 0)) groomed++;
        return groomed;
    }

    public static boolean isGroomable(BlockState state) {
        return state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK);
    }

    public static int layers(BlockState state) {
        if (state.is(Blocks.SNOW)) return state.getValue(SnowLayerBlock.LAYERS);
        if (state.is(Blocks.SNOW_BLOCK)) return SnowLayerBlock.MAX_HEIGHT;
        if (state.getBlock() instanceof PisteMarkerBlock) return state.getValue(PisteMarkerBlock.SNOW);
        return 0;
    }

    public static boolean groom(Level level, BlockPos pos, int keep) {
        BlockState state = level.getBlockState(pos);
        int layers = layers(state);
        if (layers <= keep) return false;
        BlockState groomed;
        if (state.getBlock() instanceof PisteMarkerBlock) groomed = state.setValue(PisteMarkerBlock.SNOW, keep);
        else if (keep == 0) groomed = Blocks.AIR.defaultBlockState();
        else groomed = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, keep);
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(Blocks.SNOW.defaultBlockState()));
        level.setBlock(pos, groomed, Block.UPDATE_ALL);
        return true;
    }
}
