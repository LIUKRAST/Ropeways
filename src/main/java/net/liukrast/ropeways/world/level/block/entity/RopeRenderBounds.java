package net.liukrast.ropeways.world.level.block.entity;

import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

public final class RopeRenderBounds {
    private static final double MARGIN = 6;
    private RopeRenderBounds() {}

    public static AABB of(BlockEntity be, RopeLinkBehaviour link) {
        AABB box = new AABB(be.getBlockPos()).inflate(MARGIN);
        BlockPos prev = link == null ? null : link.getPrev();
        if (prev != null) box = box.minmax(new AABB(prev).inflate(MARGIN));
        BlockPos next = link == null ? null : link.getNext();
        if (next == null) return box;
        box = box.minmax(new AABB(next).inflate(MARGIN));
        if (link.getSlack() > 0) box = box.expandTowards(0, -link.getSlack() / 100d * Math.sqrt(be.getBlockPos().distSqr(next)), 0);
        if (be.getLevel() != null)
            for (RopeNode node : SheaveCurveBehaviour.between(be.getLevel(), be.getBlockPos(), next))
                box = box.minmax(new AABB(node.center(), node.center()).inflate(MARGIN));
        return box;
    }
}
