package net.liukrast.ropeways.world.level.block;

import com.simibubi.create.content.kinetics.base.HorizontalAxisKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.entity.TransferWheelBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.RailConnectionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

public class TransferWheelBlock extends HorizontalAxisKineticBlock implements IBE<TransferWheelBlockEntity> {
    public TransferWheelBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean hasAnalogOutputSignal(@NotNull BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos) {
        return level.getBlockEntity(pos) instanceof TransferWheelBlockEntity wheel && wheel.occupied() ? 15 : 0;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        InteractionResult result = RailConnectionHandler.sneakWrench(context);
        return result != InteractionResult.PASS ? result : super.onSneakWrenched(state, context);
    }

    @Override
    public Class<TransferWheelBlockEntity> getBlockEntityClass() {
        return TransferWheelBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TransferWheelBlockEntity> getBlockEntityType() {
        return RopewaysBlockEntityTypes.TRANSFER_WHEEL.get();
    }
}
