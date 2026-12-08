package net.liukrast.ropeways.world.level.structure;

import net.minecraft.nbt.CompoundTag;

public interface StructurePositions {
    void mapPositions(CompoundTag tag, PositionMapper mapper);
}
