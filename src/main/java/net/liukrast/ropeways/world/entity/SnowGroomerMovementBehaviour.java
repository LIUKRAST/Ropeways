package net.liukrast.ropeways.world.entity;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour;
import net.createmod.catnip.math.VecHelper;
import net.liukrast.ropeways.world.level.block.SnowGroomerBlock;
import net.liukrast.ropeways.world.level.block.SnowGrooming;
import net.liukrast.ropeways.world.level.block.entity.SnowGroomerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class SnowGroomerMovementBehaviour extends BlockBreakingMovementBehaviour {
    @Override
    public boolean isActive(MovementContext context) {
        return super.isActive(context)
                && !VecHelper.isVecPointingTowards(context.relativeMotion, context.state.getValue(SnowGroomerBlock.FACING).getOpposite());
    }

    @Override
    public void visitNewPosition(MovementContext context, BlockPos pos) {
        Level level = context.world;
        if (level.isClientSide || !level.isLoaded(pos)) return;
        int blade = SnowGroomerBlockEntity.bladeHeight(context.blockEntityData);
        int removed = SnowGrooming.remove(level, pos, blade);
        if (removed == 0 || context.motion == null) return;
        Vec3 side = new Vec3(-context.motion.z, 0, context.motion.x);
        if (side.lengthSqr() < 1.0E-8) return;
        side = side.normalize();
        Vec3 center = Vec3.atBottomCenterOf(pos).add(0, blade / (double) SnowLayerBlock.MAX_HEIGHT, 0);
        SnowGrooming.spill(level, center, new Vec3(side.z, 0, -side.x), pos.getY() + 1, removed);
        SnowGrooming.soften(level, center.add(side.scale(.5)), side);
        SnowGrooming.soften(level, center.subtract(side.scale(.5)), side.reverse());
    }

    @Override
    public Vec3 getActiveAreaOffset(MovementContext context) {
        return Vec3.atLowerCornerOf(context.state.getValue(SnowGroomerBlock.FACING).getNormal()).scale(.45);
    }

    @Override
    public boolean canBreak(Level level, BlockPos breakingPos, BlockState state) {
        return SnowGrooming.isGroomable(state);
    }
}
