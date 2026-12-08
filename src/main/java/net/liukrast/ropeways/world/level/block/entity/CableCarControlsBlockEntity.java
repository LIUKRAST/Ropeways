package net.liukrast.ropeways.world.level.block.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.CableCarControlsBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class CableCarControlsBlockEntity extends SmartBlockEntity {
    private LinkBehaviour link;

    public CableCarControlsBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.CABLE_CAR_CONTROLS.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(link = LinkBehaviour.transmitter(this, ValueBoxTransform.Dual.makeSlots(FrequencySlot::new), this::signal));
    }

    private int signal() {
        return getBlockState().getValue(CableCarControlsBlock.POWERED) ? 15 : 0;
    }

    public void signalChanged() {
        if (link != null) link.notifySignalChange();
    }

    public static class FrequencySlot extends ValueBoxTransform.Dual {
        public FrequencySlot(boolean first) {
            super(first);
        }

        private static float angle(BlockState state) {
            return AngleHelper.horizontalAngle(state.getValue(CableCarControlsBlock.FACING));
        }

        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            Vec3 location = VecHelper.voxelSpace(isFirst() ? 5 : 11, 5, 9.01f);
            return VecHelper.rotateCentered(location, angle(state), Direction.Axis.Y);
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            TransformStack.of(ms).rotateYDegrees(angle(state) + 180);
        }

        @Override
        public boolean testHit(LevelAccessor level, BlockPos pos, BlockState state, Vec3 localHit) {
            Vec3 hit = VecHelper.rotateCentered(localHit, -angle(state), Direction.Axis.Y).scale(16);
            return Math.abs(hit.x - (isFirst() ? 5 : 11)) <= 2.5 && Math.abs(hit.y - 5) <= 2.5 && hit.z >= 8.5 && hit.z <= 10.5;
        }

        @Override
        public float getScale() {
            return .4f;
        }
    }
}
