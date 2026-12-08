package net.liukrast.ropeways.world.entity;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour;
import net.createmod.catnip.math.VecHelper;
import net.liukrast.ropeways.world.level.block.SnowGroomerBlock;
import net.liukrast.ropeways.world.level.block.SnowGrooming;
import net.liukrast.ropeways.world.level.block.entity.SnowGroomerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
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
        SnowGrooming.groom(level, pos, SnowGroomerBlockEntity.bladeHeight(context.blockEntityData));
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
