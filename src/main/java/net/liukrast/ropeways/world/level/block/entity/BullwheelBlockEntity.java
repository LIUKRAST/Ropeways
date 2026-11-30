package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.createmod.catnip.math.VecHelper;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.BullwheelBlock;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.RopeGeometry;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class BullwheelBlockEntity extends KineticBlockEntity {
    public static final int SIDES = 8;
    public static final double CORNER_RADIUS = 1.0;
    public static final int DEFAULT_STATION_SPEED = 30;

    public RopeLinkBehaviour link;
    public ScrollValueBehaviour stationSpeed;
    public ScrollOptionBehaviour<BullwheelSize> size;
    private int lastAcceptedStationSpeed = DEFAULT_STATION_SPEED;
    private BullwheelSize lastAcceptedSize = BullwheelSize.SMALL;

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
                return super.bypassesInput(stack) || RopeConnectionHandler.isRopeItem(stack);
            }
        };
        stationSpeed.between(10, 100);
        stationSpeed.value = DEFAULT_STATION_SPEED;
        stationSpeed.withFormatter(v -> v + "%");
        stationSpeed.withCallback(this::onStationSpeedChanged);
        behaviours.add(stationSpeed);

        size = new SizeBehaviour(this);
        size.withCallback(this::onSizeChanged);
        behaviours.add(size);
    }

    public BullwheelSize getSize() {
        return size == null ? BullwheelSize.SMALL : size.get();
    }

    private RopeNode toNode() {
        Direction.Axis axis = getBlockState().getValue(BullwheelBlock.AXIS);
        Vec3 axisVec = Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, axis).getNormal());
        float factor = stationSpeed == null ? 1 : stationSpeed.getValue() / 100f;
        BullwheelSize size = getSize();
        return new RopeNode(worldPosition, Vec3.atCenterOf(worldPosition), axisVec, size.radius, factor, true, SIDES,
                CORNER_RADIUS * size.modelScale());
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
        if (RopewaySavedData.get(server).refreshNode(server, worldPosition)) {
            lastAcceptedSize = BullwheelSize.values()[value];
            return;
        }
        size.setValue(lastAcceptedSize.ordinal());
    }

    @Override
    public void initialize() {
        super.initialize();
        lastAcceptedStationSpeed = stationSpeed.getValue();
        lastAcceptedSize = getSize();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) return;
        float rpm = getSpeed();
        if (rpm == 0) return;
        RopeCircuit circuit = RopewaySavedData.get(server).circuitAt(worldPosition);
        if (circuit == null || circuit.linkedTo() != null) return;
        circuit.drive(level.getGameTime(), ropeSpeed(circuit, rpm));
    }

    private float ropeSpeed(RopeCircuit circuit, float rpm) {
        float surface = (float) (rpm / 1200f * Math.PI * 2 * getSize().radius);
        List<RopeNode> nodes = circuit.nodes();
        for (int i = 0; i < nodes.size(); i++) {
            if (!nodes.get(i).pos().equals(worldPosition)) continue;
            RopeGeometry.Wrap wrap = circuit.path().wraps().get(i);
            double winding = nodes.get(i).axis().dot(wrap.radial().cross(wrap.side()));
            return winding < 0 ? -surface : surface;
        }
        return surface;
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
        public boolean bypassesInput(ItemStack mainhandItem) {
            return super.bypassesInput(mainhandItem) || RopeConnectionHandler.isRopeItem(mainhandItem);
        }
    }

    private static class FaceValueBox extends ValueBoxTransform.Sided {
        private final double x;

        FaceValueBox(double x) {
            this.x = x;
        }

        @Override
        protected Vec3 getSouthLocation() {
            return VecHelper.voxelSpace(x, 8, 16.25);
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
