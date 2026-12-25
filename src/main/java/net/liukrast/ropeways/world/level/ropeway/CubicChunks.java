package net.liukrast.ropeways.world.level.ropeway;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class CubicChunks {
    private static final int PACKED_HEIGHT = 2047;

    public interface Backend {
        boolean covers(Level level, BlockPos pos);

        void load(ServerLevel level, BlockPos pos);
    }

    @Nullable private static Backend backend;

    private CubicChunks() {}

    public static void register(@Nullable Backend backend) {
        CubicChunks.backend = backend;
    }

    public static boolean covers(Level level, BlockPos pos) {
        return backend != null && backend.covers(level, pos);
    }

    public static void load(BlockGetter getter, BlockPos pos) {
        if (backend != null && getter instanceof ServerLevel level && level.getServer().isSameThread()
                && backend.covers(level, pos) && !level.isLoaded(pos)) backend.load(level, pos);
    }

    public static boolean canTick(Level level, BlockPos pos) {
        return !covers(level, pos) || level.isLoaded(pos) && level.isLoaded(pos.below());
    }

    public static void writePos(CompoundTag tag, String key, BlockPos pos) {
        tag.putLong(key, pos.asLong());
        if (Math.abs(pos.getY()) > PACKED_HEIGHT) tag.putInt(key + "Height", pos.getY());
    }

    public static BlockPos readPos(CompoundTag tag, String key) {
        BlockPos pos = BlockPos.of(tag.getLong(key));
        return tag.contains(key + "Height") ? pos.atY(tag.getInt(key + "Height")) : pos;
    }
}
