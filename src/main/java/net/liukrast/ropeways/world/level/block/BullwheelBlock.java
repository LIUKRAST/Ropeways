package net.liukrast.ropeways.world.level.block;

import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.data.Iterate;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.level.block.entity.BullwheelBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

public class BullwheelBlock extends RotatedPillarKineticBlock implements IBE<BullwheelBlockEntity> {

    public BullwheelBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) return null;
        BlockPos pos = context.getClickedPos();
        Axis axis = state.getValue(AXIS);
        for (int x = -1; x <= 1; x++)
            for (int y = -1; y <= 1; y++)
                for (int z = -1; z <= 1; z++) {
                    if (axis.choose(x, y, z) != 0 || (x == 0 && y == 0 && z == 0)) continue;
                    if (!context.getLevel().getBlockState(pos.offset(x, y, z)).canBeReplaced()) return null;
                }
        return state;
    }

    @Override
    public void onPlace(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, 1);
    }

    @Override
    public void tick(@NotNull BlockState state, @NotNull ServerLevel level, @NotNull BlockPos pos, @NotNull RandomSource random) {
        Axis axis = state.getValue(AXIS);
        for (Direction side : Iterate.directions) {
            if (side.getAxis() == axis) continue;
            for (boolean secondary : Iterate.falseAndTrue) {
                Direction targetSide = secondary ? side.getClockWise(axis) : side;
                BlockPos structurePos = (secondary ? pos.relative(side) : pos).relative(targetSide);
                BlockState occupied = level.getBlockState(structurePos);
                BlockState required = RopewaysBlocks.BULLWHEEL_STRUCTURE.get().defaultBlockState()
                        .setValue(BullwheelStructuralBlock.FACING, targetSide.getOpposite());
                if (occupied == required) continue;
                if (!occupied.canBeReplaced()) {
                    level.destroyBlock(pos, true);
                    return;
                }
                level.setBlockAndUpdate(structurePos, required);
            }
        }
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return RopeConnectionHandler.wrench(context);
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == state.getValue(AXIS);
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(AXIS);
    }

    @Override
    public Class<BullwheelBlockEntity> getBlockEntityClass() {
        return BullwheelBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BullwheelBlockEntity> getBlockEntityType() {
        return RopewaysBlockEntityTypes.BULLWHEEL.get();
    }
}
