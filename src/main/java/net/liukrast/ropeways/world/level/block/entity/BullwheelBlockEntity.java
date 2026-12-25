package net.liukrast.ropeways.world.level.block.entity;

import net.liukrast.blocknet.api.BlockNetConfigurable;
import net.liukrast.blocknet.api.setting.BlockNetSettings;
import net.liukrast.blocknet.api.setting.EnumSetting;
import net.liukrast.blocknet.api.setting.IntSetting;
import net.liukrast.blocknet.api.setting.SettingCategory;
import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.world.level.block.state.properties.CableSide;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.infrastructure.config.AllConfigs;
import net.liukrast.ropeways.client.ClientRopeways;
import net.liukrast.ropeways.client.RopewayAmbience;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.BullwheelBlock;
import net.liukrast.ropeways.world.level.block.state.properties.BullwheelSize;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopeGeometry;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;

import java.util.List;

public class BullwheelBlockEntity extends GeneratingKineticBlockEntity implements BlockNetConfigurable {
    public static final int SIDES = 8;
    private static final float MIN_GENERATED_SPEED = 0.05f;

    public static final SettingCategory SETTINGS = new SettingCategory(Ropeways.CONSTANTS.id("bullwheel"));

    public RopeLinkBehaviour link;
    private int stationSpeed = RopewaysConfig.defaultStationSpeed();
    private CableSide cableSide = CableSide.AUTO;
    private final BlockNetSettings settings = new BlockNetSettings();
    private float generatedSpeed;
    private float capacityPerRpm;

    public BullwheelBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.BULLWHEEL.get(), pos, state);
        IntSetting thickness = settings.add("cable_thickness", new IntSetting(SETTINGS, RopeChains.DEFAULT_ROPE_SIZE,
                RopeChains.ROPE_SIZES[0], RopeChains.ROPE_SIZES[RopeChains.ROPE_SIZES.length - 1]));
        thickness.bind(() -> link == null ? RopeChains.DEFAULT_ROPE_SIZE : link.getRopeSize(), this::setCableThickness);
        IntSetting slack = settings.add("cable_slack", new IntSetting(SETTINGS, 0, 0, RopeNode.MAX_SLACK) {
            @Override
            public String format(Integer value) {
                return value + "%";
            }
        });
        slack.bind(() -> link == null ? 0 : link.getSlack(), this::setCableSlack);
        EnumSetting<CableSide> side = settings.add("cable_side", new EnumSetting<>(SETTINGS, CableSide.AUTO) {
            @Override
            public List<CableSide> values() {
                return sidesFor();
            }

            @Override
            public @Nullable CableSide sanitize(Player player, CableSide value) {
                return sidesFor().contains(value) && accepts(toNode(stationSpeed, getSize(), value)) ? value : null;
            }
        });
        side.bind(() -> cableSide, this::setCableSide);
        EnumSetting<BullwheelSize> size = settings.add("bullwheel_size", new EnumSetting<>(SETTINGS, BullwheelSize.SMALL) {
            @Override
            public @Nullable BullwheelSize sanitize(Player player, BullwheelSize value) {
                return accepts(toNode(stationSpeed, value, cableSide)) ? value : null;
            }
        });
        size.bind(this::getSize, this::setSize);
        IntSetting speed = settings.add("station_speed", new IntSetting(SETTINGS, RopewaysConfig.defaultStationSpeed(),
                RopewaysConfig.minStationSpeed(), RopewaysConfig.maxStationSpeed()) {
            @Override
            public @Nullable Integer sanitize(Player player, Integer value) {
                if (accepts(toNode(value))) return value;
                warnStationSpeed(player, value);
                return null;
            }

            @Override
            public String format(Integer value) {
                return value + "%";
            }
        });
        speed.bind(() -> stationSpeed, this::setStationSpeed);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.add(link = new RopeLinkBehaviour(this, this::toNode));
    }

    private List<CableSide> sidesFor() {
        return CableSide.forAxis(getBlockState().getValue(BullwheelBlock.AXIS));
    }

    private boolean accepts(RopeNode node) {
        return !(level instanceof ServerLevel server) || RopewaySavedData.get(server).acceptsNode(server, link == null ? node : node.withSlack(link.getSlack()));
    }

    @Override
    public BlockNetSettings getSettings() {
        return settings;
    }

    @Override
    public ResourceLocation getTheme() {
        return Ropeways.CONSTANTS.id("ropeways");
    }

    @Override
    public boolean hasSidebar() {
        return false;
    }

    @Override
    public boolean canReach(Player player, BlockPos pos) {
        return player.canInteractWithBlock(pos, EXTRA_REACH + 1.5);
    }

    @Override
    public void onSettingsChanged() {
        setChanged();
        sendData();
    }

    private void setStationSpeed(int value) {
        int previous = stationSpeed;
        stationSpeed = value;
        if (refresh()) return;
        stationSpeed = previous;
    }

    private void setSize(BullwheelSize next) {
        if (level == null || next == getSize()) return;
        BullwheelSize previous = getSize();
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(BullwheelBlock.SIZE, next));
        if (refresh()) return;
        level.setBlockAndUpdate(worldPosition, getBlockState().setValue(BullwheelBlock.SIZE, previous));
    }

    private void setCableSide(CableSide next) {
        CableSide previous = cableSide;
        cableSide = next;
        if (refresh()) return;
        cableSide = previous;
    }

    private void setCableThickness(int size) {
        if (level == null || size == link.getRopeSize()) return;
        RopeChains.setRopeSize(level, link, size);
    }

    private void setCableSlack(int slack) {
        if (level == null || slack == link.getSlack()) return;
        int previous = link.getSlack();
        RopeChains.setSlack(level, link, slack);
        if (refresh()) return;
        RopeChains.setSlack(level, link, previous);
        refresh();
    }

    private boolean refresh() {
        return !(level instanceof ServerLevel server) || RopewaySavedData.get(server).refreshNode(server, worldPosition);
    }

    public int getStationSpeed() {
        return stationSpeed;
    }

    public CableSide getCableSide() {
        return cableSide;
    }

    public BullwheelSize getSize() {
        return getBlockState().getValue(BullwheelBlock.SIZE);
    }

    private RopeNode toNode() {
        return toNode(stationSpeed, getSize(), cableSide);
    }

    private RopeNode toNode(int speed) {
        return toNode(speed, getSize(), cableSide);
    }

    private RopeNode toNode(int speed, BullwheelSize size, CableSide side) {
        Direction.Axis axis = getBlockState().getValue(BullwheelBlock.AXIS);
        Vec3 axisVec = Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, axis).getNormal());
        float factor = Mth.clamp(speed, RopewaysConfig.minStationSpeed(), RopewaysConfig.maxStationSpeed()) / 100f;
        return new RopeNode(worldPosition, Vec3.atCenterOf(worldPosition), axisVec, size.radius, factor, true, SIDES, size.cornerRadius(), false, side.direction);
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

    @Override
    public void initialize() {
        super.initialize();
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
        return network != null && circuit.containsPacked(network);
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
        compound.putInt("StationSpeed", stationSpeed);
        if (cableSide != CableSide.AUTO) compound.putString("CableSide", cableSide.getSerializedName());
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        generatedSpeed = compound.getFloat("GeneratedSpeed");
        capacityPerRpm = compound.getFloat("CapacityPerRpm");
        stationSpeed = compound.contains("StationSpeed") ? compound.getInt("StationSpeed") : RopewaysConfig.defaultStationSpeed();
        CableSide side = CableSide.byName(compound.getString("CableSide"));
        cableSide = side.fits(getBlockState().getValue(BullwheelBlock.AXIS)) ? side : CableSide.AUTO;
    }

    @Override
    public AABB getRenderBoundingBox() {
        return RopeRenderBounds.of(this, link);
    }
}
