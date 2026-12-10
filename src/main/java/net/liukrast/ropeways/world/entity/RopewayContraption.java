package net.liukrast.ropeways.world.entity;

import com.simibubi.create.api.contraption.ContraptionType;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.TranslatingContraption;
import net.liukrast.ropeways.registry.RopewaysContraptionTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.Map;
import java.util.Queue;

public class RopewayContraption extends TranslatingContraption {

    @Override
    public boolean assemble(Level world, BlockPos pos) throws AssemblyException {
        return searchMovedStructure(world, pos, null);
    }

    @Override
    protected boolean addToInitialFrontier(Level world, BlockPos pos, Direction forcedDirection, Queue<BlockPos> frontier) {
        frontier.add(pos.below());
        return true;
    }

    @Override
    protected boolean isAnchoringBlockAt(BlockPos pos) {
        return false;
    }

    @Override
    public ContraptionType getType() {
        return RopewaysContraptionTypes.ROPEWAY.get();
    }

    public Map<BlockPos, CompoundTag> updateTags() {
        return updateTags;
    }

    public double horizontalRadius() {
        double r = 0;
        for (double[] c : corners()) r = Math.max(r, Math.hypot(c[0], c[1]));
        return r;
    }

    private double[][] corners() {
        AABB b = bounds == null ? new AABB(BlockPos.ZERO) : bounds;
        return new double[][]{
                {b.minX - 0.5, b.minZ - 0.5}, {b.minX - 0.5, b.maxZ - 0.5},
                {b.maxX - 0.5, b.minZ - 0.5}, {b.maxX - 0.5, b.maxZ - 0.5}};
    }
}
