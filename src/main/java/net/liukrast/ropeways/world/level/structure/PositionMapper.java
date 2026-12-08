package net.liukrast.ropeways.world.level.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.phys.Vec3;

public interface PositionMapper {
    BlockPos pos(BlockPos pos);

    Vec3 point(Vec3 point);

    Vec3 direction(Vec3 direction);

    default void pos(CompoundTag tag, String key) {
        NbtUtils.readBlockPos(tag, key).ifPresent(pos -> tag.put(key, NbtUtils.writeBlockPos(pos(pos))));
    }

    default long pos(long packed) {
        return pos(BlockPos.of(packed)).asLong();
    }

    default void point(CompoundTag tag, String x, String y, String z) {
        Vec3 mapped = point(new Vec3(tag.getDouble(x), tag.getDouble(y), tag.getDouble(z)));
        tag.putDouble(x, mapped.x);
        tag.putDouble(y, mapped.y);
        tag.putDouble(z, mapped.z);
    }

    default void direction(CompoundTag tag, String x, String y, String z) {
        Vec3 mapped = direction(new Vec3(tag.getDouble(x), tag.getDouble(y), tag.getDouble(z)));
        tag.putDouble(x, mapped.x);
        tag.putDouble(y, mapped.y);
        tag.putDouble(z, mapped.z);
    }
}
