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
    private static final double SOFTEN_STEP = .5;
    private static final int SOFTEN_RADIUS = 3;
    private static final int SOFTEN_RISE = 4;
    private static final int SOFTEN_SCAN = 4;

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

    public static int softenPath(Level level, Vec3 from, Vec3 to, Vec3 outward) {
        Vec3 side = new Vec3(outward.x, 0, outward.z);
        if (side.lengthSqr() < 1.0E-8) return 0;
        side = side.normalize();
        int steps = Math.max(1, Mth.ceil(from.distanceTo(to) / SOFTEN_STEP));
        int softened = 0;
        for (int i = 0; i <= steps; i++)
            softened += soften(level, from.lerp(to, i / (double) steps), side);
        return softened;
    }

    public static int soften(Level level, Vec3 edge, Vec3 side) {
        int surface = Mth.floor(edge.y * SnowLayerBlock.MAX_HEIGHT);
        int softened = 0;
        for (int d = 1; d <= SOFTEN_RADIUS; d++) {
            Vec3 at = edge.add(side.scale(d - .5));
            softened += trimColumn(level, Mth.floor(at.x), Mth.floor(at.z), surface + d * SOFTEN_RISE);
        }
        return softened;
    }

    private static int trimColumn(Level level, int x, int z, int limit) {
        int bottom = Math.floorDiv(limit, SnowLayerBlock.MAX_HEIGHT);
        int trimmed = 0;
        for (int y = bottom; y <= bottom + SOFTEN_SCAN; y++) {
            BlockPos pos = new BlockPos(x, y, z);
            if (!level.isLoaded(pos)) return trimmed;
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            if (layers(state) == 0) return trimmed;
            int keep = Mth.clamp(limit - y * SnowLayerBlock.MAX_HEIGHT, 0, SnowLayerBlock.MAX_HEIGHT);
            if (groom(level, pos, keep)) trimmed++;
        }
        return trimmed;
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
