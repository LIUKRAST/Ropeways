package net.liukrast.ropeways.world.level.block.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.engine_room.flywheel.lib.transform.TransformStack;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.registry.RopewaysDataComponentTypes;
import net.liukrast.ropeways.world.level.block.PisteMarkerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class PisteMarkerBlockEntity extends SmartBlockEntity {
    public static final int MAX_NUMBER = 99;

    private ScrollValueBehaviour number;

    public PisteMarkerBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.PISTE_MARKER.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        number = new ScrollValueBehaviour(Ropeways.CONSTANTS.translatable("piste_marker.number"), this, new PanelValueBox()) {
            @Override
            public @NotNull MutableComponent formatValue(@NotNull ValueSettings value) {
                return value.format();
            }
        }
                .between(0, MAX_NUMBER)
                .withFormatter(value -> "")
                .onlyActiveWhen(this::isHead);
        behaviours.add(number);
    }

    public boolean isHead() {
        BlockState state = getBlockState();
        return state.getBlock() instanceof PisteMarkerBlock && state.getValue(PisteMarkerBlock.HEAD);
    }

    public int getNumber() {
        return number.getValue();
    }

    public void setNumber(int value) {
        number.value = Math.clamp(value, 0, MAX_NUMBER);
        setChanged();
        sendData();
    }

    @Override
    protected void applyImplicitComponents(@NotNull DataComponentInput input) {
        super.applyImplicitComponents(input);
        Integer stored = input.get(RopewaysDataComponentTypes.PISTE_MARKER_NUMBER.get());
        if (stored != null) number.value = Math.clamp(stored, 0, MAX_NUMBER);
    }

    @Override
    protected void collectImplicitComponents(@NotNull DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(RopewaysDataComponentTypes.PISTE_MARKER_NUMBER.get(), getNumber());
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(@NotNull CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("ScrollValue");
    }

    private static class PanelValueBox extends ValueBoxTransform {
        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            if (!(state.getBlock() instanceof PisteMarkerBlock) || !state.getValue(PisteMarkerBlock.HEAD)) return null;
            double[] xz = PisteMarkerBlock.panelOffset(state, PisteMarkerBlock.PANEL_FRONT - .5 + .25 / 16);
            return new Vec3(xz[0], PisteMarkerBlock.PANEL_CENTER_Y, xz[1]);
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            TransformStack.of(ms).rotateYDegrees(PisteMarkerBlock.panelDegrees(state) + 180);
        }
    }
}
