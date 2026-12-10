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
import org.jetbrains.annotations.Nullable;

public final class SnowGrooming {
    private static final double STEP = .25;
    private static final double SOFTEN_STEP = .5;
    private static final int SOFTEN_RADIUS = 3;
    private static final int SOFTEN_RISE = 4;
    private static final int SOFTEN_SCAN = 4;
    private static final int CLIMB = 12;
    private static final int SLIDE = 4;

    private SnowGrooming() {}

    public static int groomPath(Level level, Vec3 from, Vec3 to, double clearance) {
        int steps = Math.max(1, Mth.ceil(from.distanceTo(to) / STEP));
        Vec3 forward = new Vec3(to.x - from.x, 0, to.z - from.z);
        forward = forward.lengthSqr() < 1.0E-8 ? Vec3.ZERO : forward.normalize();
        int groomed = 0;
        for (int i = 0; i <= steps; i++) {
            Vec3 blade = from.lerp(to, i / (double) steps);
            int removed = groomBelowBlade(level, blade, clearance);
            groomed += removed;
            if (removed > 0 && forward != Vec3.ZERO) spill(level, blade, forward, blade.y + clearance, removed);
        }
        return groomed;
    }

    public static int groomBelowBlade(Level level, Vec3 blade, double clearance) {
        BlockPos cell = BlockPos.containing(blade);
        int removed = 0;
        int keep = Mth.clamp(Mth.floor((blade.y - cell.getY()) * SnowLayerBlock.MAX_HEIGHT), 0, SnowLayerBlock.MAX_HEIGHT);
        if (keep < SnowLayerBlock.MAX_HEIGHT && level.isLoaded(cell)) removed += remove(level, cell, keep);
        for (BlockPos above = cell.above(); above.getY() < blade.y + clearance; above = above.above())
            if (level.isLoaded(above)) removed += remove(level, above, 0);
        return removed;
    }

    public static void spill(Level level, Vec3 blade, Vec3 forward, double ceiling, int layers) {
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        Vec3[] directions = {forward, side, side.reverse()};
        for (int i = 0; i < layers; i++) {
            for (int k = 0; k < directions.length; k++) {
                Vec3 away = directions[(i + k) % directions.length];
                if (drop(level, blade.add(away), away, away == forward ? ceiling : Double.MAX_VALUE)) break;
            }
        }
    }

    public static boolean drop(Level level, Vec3 at, Vec3 away) {
        return drop(level, at, away, Double.MAX_VALUE);
    }

    private static boolean drop(Level level, Vec3 at, Vec3 away, double ceiling) {
        BlockPos surface = surfaceAt(level, at);
        if (surface == null || surface.getY() >= ceiling) return false;
        int height = SnowDeposit.height(level, surface) + 1;
        for (int k = 1; k <= SLIDE; k++) {
            BlockPos next = surfaceAt(level, at.add(away.scale(k)));
            if (next == null) break;
            int nextHeight = SnowDeposit.height(level, next);
            if (nextHeight > height - SnowDeposit.MAX_SLOPE) break;
            surface = next;
            height = nextHeight + 1;
        }
        return SnowDeposit.addLayer(level, surface);
    }

    private static @Nullable BlockPos surfaceAt(Level level, Vec3 at) {
        BlockPos start = BlockPos.containing(at);
        for (int i = 0; i < CLIMB; i++) {
            if (!level.isLoaded(start)) return null;
            BlockState state = level.getBlockState(start);
            if (SnowDeposit.accepts(level, start, state) || SnowDeposit.isEmpty(state)) break;
            if (layers(state) < SnowLayerBlock.MAX_HEIGHT) return null;
            start = start.above();
        }
        return level.isLoaded(start) ? SnowDeposit.surface(level, start) : null;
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
        int trimmed = 0;
        for (int d = 1; d <= SOFTEN_RADIUS; d++) {
            Vec3 at = edge.add(side.scale(d - .5));
            trimmed += trimColumn(level, Mth.floor(at.x), Mth.floor(at.z), surface + d * SOFTEN_RISE);
        }
        Vec3 berm = edge.add(side.scale(SOFTEN_RADIUS + .5));
        for (int i = 0; i < trimmed; i++) drop(level, berm, side);
        return trimmed;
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
            trimmed += remove(level, pos, keep);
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
        return remove(level, pos, keep) > 0;
    }

    public static int remove(Level level, BlockPos pos, int keep) {
        BlockState state = level.getBlockState(pos);
        int layers = layers(state);
        if (layers <= keep) return 0;
        int above = 0;
        BlockPos up = pos.above();
        if (level.isLoaded(up) && !(state.getBlock() instanceof PisteMarkerBlock) && layers(level.getBlockState(up)) > 0)
            above = remove(level, up, 0);
        BlockState groomed;
        if (state.getBlock() instanceof PisteMarkerBlock) groomed = state.setValue(PisteMarkerBlock.SNOW, keep);
        else if (keep == 0) groomed = Blocks.AIR.defaultBlockState();
        else groomed = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, keep);
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(Blocks.SNOW.defaultBlockState()));
        level.setBlock(pos, groomed, Block.UPDATE_ALL);
        return above + layers - keep;
    }
}
