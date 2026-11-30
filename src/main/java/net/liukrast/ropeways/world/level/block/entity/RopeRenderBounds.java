package net.liukrast.ropeways.world.level.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

public final class RopeRenderBounds {
    private static final double MARGIN = 6;
    private RopeRenderBounds() {}

    public static AABB of(BlockEntity be, RopeLinkBehaviour link) {
        AABB box = new AABB(be.getBlockPos()).inflate(MARGIN);
        BlockPos next = link == null ? null : link.getNext();
        if (next != null) box = box.minmax(new AABB(next).inflate(MARGIN));
        return box;
    }
}
