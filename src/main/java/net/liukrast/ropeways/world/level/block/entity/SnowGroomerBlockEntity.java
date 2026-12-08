package net.liukrast.ropeways.world.level.block.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.SnowGroomerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import org.jetbrains.annotations.Nullable;

public class SnowGroomerBlockEntity extends SmartBlockEntity {
    public static final int MAX_BLADE_HEIGHT = SnowLayerBlock.MAX_HEIGHT - 1;

    private ScrollValueBehaviour bladeHeight;
    private Vec3 @Nullable [] lastBlade;

    public SnowGroomerBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.SNOW_GROOMER.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(bladeHeight = new ScrollValueBehaviour(Ropeways.CONSTANTS.translatable("snow_groomer.blade_height"), this, new BladeSlot())
                .between(0, MAX_BLADE_HEIGHT));
    }

    public int getBladeHeight() {
        return bladeHeight == null ? 0 : Mth.clamp(bladeHeight.getValue(), 0, MAX_BLADE_HEIGHT);
    }

    public void setBladeHeight(int height) {
        bladeHeight.setValue(Mth.clamp(height, 0, MAX_BLADE_HEIGHT));
    }

    public static int bladeHeight(CompoundTag blockEntityData) {
        return blockEntityData == null ? 0 : Mth.clamp(blockEntityData.getInt("ScrollValue"), 0, MAX_BLADE_HEIGHT);
    }

    public Vec3 @Nullable [] getLastBlade() {
        return lastBlade;
    }

    public void setLastBlade(Vec3 @Nullable [] lastBlade) {
        this.lastBlade = lastBlade;
    }

    public static class BladeSlot extends ValueBoxTransform {
        private static float angle(BlockState state) {
            return AngleHelper.horizontalAngle(state.getValue(SnowGroomerBlock.FACING));
        }

        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            return VecHelper.rotateCentered(VecHelper.voxelSpace(8, 10, 3.05f), angle(state), Direction.Axis.Y);
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            TransformStack.of(ms).rotateYDegrees(angle(state) + 180);
        }
    }
}
