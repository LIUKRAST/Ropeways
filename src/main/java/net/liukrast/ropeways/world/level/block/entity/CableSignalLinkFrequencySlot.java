package net.liukrast.ropeways.world.level.block.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.liukrast.ropeways.world.level.block.CableSignalLinkBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class CableSignalLinkFrequencySlot extends ValueBoxTransform.Dual {
    private static final Vec3 FIRST = new Vec3(11 / 16d, 4.01 / 16d, 5 / 16d);
    private static final Vec3 SECOND = new Vec3(5 / 16d, 4.01 / 16d, 5 / 16d);

    public CableSignalLinkFrequencySlot(boolean first) {
        super(first);
    }

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        return CableSignalLinkBlock.toWorld(state.getValue(CableSignalLinkBlock.FACING), isFirst() ? FIRST : SECOND);
    }

    @Override
    public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
        Direction facing = state.getValue(CableSignalLinkBlock.FACING);
        if (facing.getAxis().isHorizontal()) TransformStack.of(ms).rotateYDegrees(-(facing.toYRot() + 180));
        else TransformStack.of(ms).rotateXDegrees(facing == Direction.UP ? 90 : 270);
    }

    @Override
    public float getScale() {
        return .4975f;
    }
}
