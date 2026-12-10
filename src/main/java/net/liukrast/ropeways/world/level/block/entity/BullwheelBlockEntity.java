package net.liukrast.ropeways.world.level.block.entity;

import net.liukrast.ropeways.RopewaysConfig;
import com.google.common.collect.ImmutableList;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.liukrast.ropeways.client.ClientRopeways;
import net.liukrast.ropeways.client.RopewayAmbience;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.createmod.catnip.math.VecHelper;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.BullwheelBlock;
import net.liukrast.ropeways.world.level.block.state.properties.BullwheelSize;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.RopeGeometry;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;

import java.util.List;

public class BullwheelBlockEntity extends GeneratingKineticBlockEntity {
    public static final int SIDES = 8;
    private static final float MIN_GENERATED_SPEED = 0.05f;

    public RopeLinkBehaviour link;
    public ScrollValueBehaviour stationSpeed;
    public ScrollOptionBehaviour<BullwheelSize> size;
    private int lastAcceptedStationSpeed = RopewaysConfig.defaultStationSpeed();
    private BullwheelSize lastAcceptedSize = BullwheelSize.SMALL;
    private float generatedSpeed;
    private float capacityPerRpm;

    public BullwheelBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.BULLWHEEL.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.add(link = new RopeLinkBehaviour(this, this::toNode));

        stationSpeed = new ScrollValueBehaviour(Ropeways.CONSTANTS.translatable("bullwheel.station_speed"), this, new FaceValueBox(3)) {
            @Override
            public boolean bypassesInput(ItemStack stack) {
                return super.bypassesInput(stack) || RopeConnectionHandler.isCableItem(stack);
            }

            @Override
            public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
                int min = RopewaysConfig.minStationSpeed();
                return new ValueSettingsBoard(label, Math.max(1, RopewaysConfig.maxStationSpeed() - min), 10, ImmutableList.of(Component.literal("Value")),
                        new ValueSettingsFormatter(v -> Component.literal((v.value() + min) + "%")));
            }

            @Override
            public ValueSettings getValueSettings() {
                return new ValueSettings(0, Math.max(0, value - RopewaysConfig.minStationSpeed()));
            }

            @Override
            public void setValueSettings(Player player, ValueSettings valueSetting, boolean ctrlDown) {
                int next = Mth.clamp(valueSetting.value() + RopewaysConfig.minStationSpeed(), RopewaysConfig.minStationSpeed(), RopewaysConfig.maxStationSpeed());
                if (next == value) return;
                setValue(next);
                if (value != next) {
                    warnStationSpeed(player, next);
                    return;
                }
                playFeedbackSound(this);
            }

            @Override
            public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
                super.write(nbt, registries, clientPacket);
                nbt.putInt("StationSpeed", value);
            }

            @Override
            public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
                super.read(nbt, registries, clientPacket);
                value = nbt.contains("StationSpeed") ? nbt.getInt("StationSpeed") : RopewaysConfig.defaultStationSpeed();
            }
        };
        stationSpeed.between(RopewaysConfig.minStationSpeed(), RopewaysConfig.maxStationSpeed());
        stationSpeed.value = RopewaysConfig.defaultStationSpeed();
        stationSpeed.withFormatter(v -> v + "%");
        stationSpeed.withCallback(this::onStationSpeedChanged);
        behaviours.add(stationSpeed);

        size = new SizeBehaviour(this);
        size.value = getBlockState().getValue(BullwheelBlock.SIZE).ordinal();
        size.withCallback(this::onSizeChanged);
        behaviours.add(size);
    }

    public BullwheelSize getSize() {
        return getBlockState().getValue(BullwheelBlock.SIZE);
    }

    private RopeNode toNode() {
        return toNode(stationSpeed == null ? 100 : stationSpeed.getValue());
    }

    private RopeNode toNode(int speed) {
        Direction.Axis axis = getBlockState().getValue(BullwheelBlock.AXIS);
        Vec3 axisVec = Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, axis).getNormal());
        float factor = Mth.clamp(speed, RopewaysConfig.minStationSpeed(), RopewaysConfig.maxStationSpeed()) / 100f;
        BullwheelSize size = getSize();
        return new RopeNode(worldPosition, Vec3.atCenterOf(worldPosition), axisVec, size.radius, factor, true, SIDES, size.cornerRadius());
    }

    private void warnStationSpeed(Player player, int rejected) {
        if (!(level instanceof ServerLevel server)) return;
        RopewaySavedData data = RopewaySavedData.get(server);
        int lowest = -1;
        for (int speed = rejected + 1; speed <= RopewaysConfig.maxStationSpeed(); speed++)
            if (data.acceptsNode(server, toNode(speed))) {
                lowest = speed;
                break;
            }
        Component message = lowest < 0
                ? Ropeways.CONSTANTS.translatable("bullwheel.station_speed.too_many")
                : Ropeways.CONSTANTS.translatable("bullwheel.station_speed.too_low", lowest);
        player.displayClientMessage(message.copy().withStyle(ChatFormatting.RED), true);
    }

    private void onStationSpeedChanged(int value) {
        if (!(level instanceof ServerLevel server)) return;
        if (RopewaySavedData.get(server).refreshNode(server, worldPosition)) {
            lastAcceptedStationSpeed = value;
            return;
        }
        stationSpeed.setValue(lastAcceptedStationSpeed);
    }

    private void onSizeChanged(int value) {
        if (!(level instanceof ServerLevel server)) return;
        BullwheelSize next = BullwheelSize.values()[value];
        if (next == getSize()) return;
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(BullwheelBlock.SIZE, next));
        if (RopewaySavedData.get(server).refreshNode(server, worldPosition)) {
            lastAcceptedSize = next;
            return;
        }
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(BullwheelBlock.SIZE, lastAcceptedSize));
        size.setValue(lastAcceptedSize.ordinal());
    }

    @Override
    public void initialize() {
        super.initialize();
        lastAcceptedStationSpeed = stationSpeed.getValue();
        lastAcceptedSize = getSize();
        if (level instanceof ServerLevel && !level.getBlockTicks().hasScheduledTick(worldPosition, getBlockState().getBlock()))
            BullwheelBlock.placeStructure(level, worldPosition, getBlockState(), true);
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && level.isClientSide) RopewayAmbience.bullwheel(this);
        if (!(level instanceof ServerLevel server)) return;
        RopeCircuit circuit = RopewaySavedData.get(server).circuitAt(worldPosition);
        if (circuit == null) {
            setGenerated(0, 0);
            return;
        }
        boolean master = circuit.linkedTo() == null;
        float rpm = getSpeed();
        if (master && generatedSpeed == 0 && rpm != 0 && !poweredByCircuit(circuit)) {
            circuit.drive(worldPosition, level.getGameTime(), ropeSpeed(circuit, rpm), Math.abs(rpm) * calculateStressApplied());
            return;
        }
        circuit.release(worldPosition);
        if (!master || (generatedSpeed == 0 && hasSource())) {
            setGenerated(0, 0);
            return;
        }
        circuit.generate(worldPosition, level.getGameTime());
        float power = circuit.powerPerGenerator();
        float target = power > 0 ? rpmFor(circuit, circuit.speed()) : 0;
        setGenerated(target, target == 0 ? 0 : power / Math.abs(target));
    }

    private boolean poweredByCircuit(RopeCircuit circuit) {
        return network != null && circuit.contains(BlockPos.of(network));
    }

    private void setGenerated(float speed, float capacity) {
        int max = AllConfigs.server().kinetics.maxRotationSpeed.get();
        speed = Math.clamp(speed, -max, max);
        if (Math.abs(speed) < MIN_GENERATED_SPEED) speed = 0;
        boolean speedChanged = Math.abs(speed - generatedSpeed) > 1e-3f || (speed == 0) != (generatedSpeed == 0);
        boolean capacityChanged = Math.abs(capacity - capacityPerRpm) > 1e-3f * Math.max(1, capacityPerRpm);
        if (!speedChanged && !capacityChanged) return;
        generatedSpeed = speed;
        capacityPerRpm = speed == 0 ? 0 : capacity;
        updateGeneratedRotation();
    }

    @Override
    public float getGeneratedSpeed() {
        return generatedSpeed;
    }

    @Override
    public float calculateAddedStressCapacity() {
        lastCapacityProvided = capacityPerRpm;
        return capacityPerRpm;
    }

    @Override
    public float calculateStressApplied() {
        if (generatedSpeed != 0) {
            lastStressApplied = 0;
            return 0;
        }
        return super.calculateStressApplied();
    }

    private float rpmFor(RopeCircuit circuit, float ropeSpeed) {
        double rpm = ropeSpeed * 1200f / (Math.PI * 2 * getSize().radius);
        return (float) (winding(circuit) < 0 ? -rpm : rpm);
    }

    private double winding(RopeCircuit circuit) {
        List<RopeNode> nodes = circuit.nodes();
        for (int i = 0; i < nodes.size(); i++) {
            if (!nodes.get(i).pos().equals(worldPosition)) continue;
            RopeGeometry.Wrap wrap = circuit.path().wraps().get(i);
            return nodes.get(i).axis().dot(wrap.radial().cross(wrap.side()));
        }
        return 1;
    }

    private float ropeSpeed(RopeCircuit circuit, float rpm) {
        float surface = (float) (rpm / 1200f * Math.PI * 2 * getSize().radius);
        return winding(circuit) < 0 ? -surface : surface;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean added = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        if (level == null || !level.isClientSide) return added;
        ClientRopeways.ClientCircuit circuit = ClientRopeways.circuitAt(level, worldPosition);
        if (circuit == null) return added;
        if (added) tooltip.add(Component.empty());
        tooltip.add(Component.literal("    ").append(Ropeways.CONSTANTS.translatable("bullwheel.network").withStyle(ChatFormatting.GRAY)));
        tooltip.add(Component.literal("     ").append(Component.literal(Math.round(circuit.length(level)) + "m ").withStyle(ChatFormatting.AQUA))
                .append(Ropeways.CONSTANTS.translatable("bullwheel.cable_length").withStyle(ChatFormatting.DARK_GRAY)));
        int count = circuit.carrierCount();
        tooltip.add(Component.literal("     ").append(Component.literal(count + " ").withStyle(ChatFormatting.GOLD))
                .append(Ropeways.CONSTANTS.translatable(count == 1 ? "bullwheel.contraption" : "bullwheel.contraptions").withStyle(ChatFormatting.DARK_GRAY)));
        if (circuit.jammed())
            tooltip.add(Component.literal("    ").append(Ropeways.CONSTANTS.translatable("bullwheel.jammed").withStyle(ChatFormatting.RED)));
        return true;
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        compound.putFloat("GeneratedSpeed", generatedSpeed);
        compound.putFloat("CapacityPerRpm", capacityPerRpm);
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        generatedSpeed = compound.getFloat("GeneratedSpeed");
        capacityPerRpm = compound.getFloat("CapacityPerRpm");
    }

    @Override
    public AABB getRenderBoundingBox() {
        return RopeRenderBounds.of(this, link);
    }

    private static class SizeBehaviour extends ScrollOptionBehaviour<BullwheelSize> {
        static final BehaviourType<SizeBehaviour> TYPE = new BehaviourType<>("bullwheel_size");

        SizeBehaviour(BullwheelBlockEntity be) {
            super(BullwheelSize.class, Ropeways.CONSTANTS.translatable("bullwheel.size"), be, new FaceValueBox(13));
        }

        @Override
        public BehaviourType<?> getType() {
            return TYPE;
        }

        @Override
        public int netId() {
            return 1;
        }

        @Override
        public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
            super.read(nbt, registries, clientPacket);
            value = blockEntity.getBlockState().getValue(BullwheelBlock.SIZE).ordinal();
        }

        @Override
        public boolean bypassesInput(ItemStack mainhandItem) {
            return super.bypassesInput(mainhandItem) || RopeConnectionHandler.isCableItem(mainhandItem);
        }
    }

    private static class FaceValueBox extends ValueBoxTransform.Sided {
        private final double x;

        FaceValueBox(double x) {
            this.x = x;
        }

        @Override
        protected Vec3 getSouthLocation() {
            return VecHelper.voxelSpace(x, 8, 13.25);
        }

        @Override
        public float getScale() {
            return 6 / 16f;
        }

        @Override
        protected boolean isSideActive(BlockState state, Direction direction) {
            return direction.getAxis() == state.getValue(BullwheelBlock.AXIS);
        }
    }
}
