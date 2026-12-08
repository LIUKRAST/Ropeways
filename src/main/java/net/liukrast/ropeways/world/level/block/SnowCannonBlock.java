package net.liukrast.ropeways.world.level.block;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class SnowCannonBlock extends DirectionalKineticBlock implements IBE<SnowCannonBlockEntity> {
    public SnowCannonBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING).getOpposite();
    }

    @Override
    public Class<SnowCannonBlockEntity> getBlockEntityClass() {
        return SnowCannonBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SnowCannonBlockEntity> getBlockEntityType() {
        return RopewaysBlockEntityTypes.SNOW_CANNON.get();
    }
}
