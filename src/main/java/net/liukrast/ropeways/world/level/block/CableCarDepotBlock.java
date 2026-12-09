package net.liukrast.ropeways.world.level.block;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.entity.CableCarDepotBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

public class CableCarDepotBlock extends Block implements IBE<CableCarDepotBlockEntity>, IWrenchable {
    public CableCarDepotBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onRemove(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos, @NotNull BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Class<CableCarDepotBlockEntity> getBlockEntityClass() {
        return CableCarDepotBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CableCarDepotBlockEntity> getBlockEntityType() {
        return RopewaysBlockEntityTypes.CABLE_CAR_DEPOT.get();
    }
}
