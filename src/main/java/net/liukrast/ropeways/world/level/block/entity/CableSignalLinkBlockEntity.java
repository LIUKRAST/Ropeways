package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelSupportBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.BullwheelStructuralBlock;
import net.liukrast.ropeways.world.level.block.CableSignalLinkBlock;
import net.liukrast.ropeways.world.level.ropeway.CableSignals;
import net.liukrast.ropeways.world.level.ropeway.SubLevelCarriers;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

public class CableSignalLinkBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, CableSignals.Source {
    private static Function<CableSignalLinkBlockEntity, FactoryPanelSupportBehaviour> panelSupportFactory = CableSignalPanelSupport::new;

    private CableFrequencyBehaviour frequencies;
    private FactoryPanelSupportBehaviour panelSupport;
    private int wired;
    private int panelPower;
    private int transmitted;
    private int received;
    private boolean connected;

    public CableSignalLinkBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.CABLE_SIGNAL_LINK.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(frequencies = new CableFrequencyBehaviour(this, ValueBoxTransform.Dual.makeSlots(CableSignalLinkFrequencySlot::new)));
        behaviours.add(panelSupport = panelSupportFactory.apply(this));
    }

    public static void panelSupport(Function<CableSignalLinkBlockEntity, FactoryPanelSupportBehaviour> factory) {
        panelSupportFactory = factory;
    }

    public int received() {
        return received;
    }

    public int signal() {
        return receiving() ? received : transmitted;
    }

    @Override
    public boolean transmitting() {
        return !isRemoved() && !receiving();
    }

    public boolean receiving() {
        BlockState state = getBlockState();
        return state.hasProperty(CableSignalLinkBlock.RECEIVER) && state.getValue(CableSignalLinkBlock.RECEIVER);
    }

    public void transmit(int power) {
        wired = power;
        updateTransmitted();
    }

    private void updateTransmitted() {
        int power = Math.max(wired, panelPower);
        boolean changed = power != transmitted;
        if (changed) {
            transmitted = power;
            setChanged();
        }
        if (level == null || level.isClientSide || receiving()) return;
        if (changed) sendData();
        BlockState state = getBlockState();
        if (state.getValue(CableSignalLinkBlock.POWERED) != power > 0)
            level.setBlock(worldPosition, state.setValue(CableSignalLinkBlock.POWERED, power > 0), Block.UPDATE_CLIENTS);
    }

    public void modeChanged() {
        wired = 0;
        panelPower = 0;
        transmitted = 0;
        received = 0;
        setChanged();
        if (level instanceof ServerLevel server) RopewaySavedData.get(server).removeSignal(worldPosition);
        notifyAttached();
        panelSupport.notifyPanels();
    }

    private void readPanels() {
        if (panelSupport.getLinkedPanels().isEmpty() && panelPower == 0) return;
        if (!(panelSupport instanceof PanelInput input)) return;
        int power = input.panelPower();
        if (power < 0 || power == panelPower) return;
        panelPower = power;
        updateTransmitted();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) return;
        RopewaySavedData data = RopewaySavedData.get(server);
        CableSignals.Anchor anchor = anchor();
        boolean line = anchor != null && anchor.line(data) != null;
        if (line != connected) {
            connected = line;
            sendData();
        }
        if (!receiving()) {
            readPanels();
            if (anchor == null) data.removeSignal(worldPosition);
            else data.transmitSignal(worldPosition, anchor, frequencies.first(), frequencies.last(), transmitted);
            return;
        }
        data.removeSignal(worldPosition);
        int power = anchor == null ? 0 : data.receivedSignal(anchor, frequencies.first(), frequencies.last());
        if (power == received) return;
        received = power;
        setChanged();
        sendData();
        BlockState state = getBlockState();
        if (state.getValue(CableSignalLinkBlock.POWERED) != power > 0)
            level.setBlockAndUpdate(worldPosition, state.setValue(CableSignalLinkBlock.POWERED, power > 0));
        notifyAttached();
        panelSupport.notifyPanels();
    }

    @Nullable
    private CableSignals.Anchor anchor() {
        BlockPos node = node();
        if (node != null) return CableSignals.Anchor.wheel(node);
        SubLevelCarriers.Backend backend = SubLevelCarriers.backend();
        UUID circuit = backend == null || level == null ? null : backend.carrierCircuit(level, worldPosition);
        return circuit == null ? null : CableSignals.Anchor.cabin(circuit);
    }

    @Nullable
    private BlockPos node() {
        if (level == null) return null;
        BlockPos attached = worldPosition.relative(getBlockState().getValue(CableSignalLinkBlock.FACING).getOpposite());
        BlockState state = level.getBlockState(attached);
        if (state.getBlock() instanceof BullwheelStructuralBlock) attached = BullwheelStructuralBlock.getMaster(level, attached, state);
        return RopeLinkBehaviour.get(level, attached) == null ? null : attached;
    }

    private void notifyAttached() {
        if (level == null) return;
        BlockState state = getBlockState();
        level.updateNeighborsAt(worldPosition, state.getBlock());
        if (state.hasProperty(CableSignalLinkBlock.FACING))
            level.updateNeighborsAt(worldPosition.relative(state.getValue(CableSignalLinkBlock.FACING).getOpposite()), state.getBlock());
    }

    @Override
    public void destroy() {
        super.destroy();
        if (level instanceof ServerLevel server) RopewaySavedData.get(server).removeSignal(worldPosition);
    }

    @Override
    public void remove() {
        super.remove();
        notifyAttached();
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Ropeways.CONSTANTS.translatable("cable_signal_link.title")));
        Component status = connected
                ? Ropeways.CONSTANTS.translatable("cable_signal_link.connected").withStyle(ChatFormatting.GREEN)
                : Ropeways.CONSTANTS.translatable("cable_signal_link.not_connected").withStyle(ChatFormatting.RED);
        tooltip.add(Component.literal("    ").append(status));
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Transmit", transmitted);
        tag.putInt("Wired", wired);
        tag.putInt("PanelPower", panelPower);
        tag.putInt("Receive", received);
        tag.putBoolean("Connected", connected);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        transmitted = tag.getInt("Transmit");
        wired = tag.getInt("Wired");
        panelPower = tag.getInt("PanelPower");
        received = tag.getInt("Receive");
        connected = tag.getBoolean("Connected");
    }

    public interface PanelInput {
        int panelPower();
    }
}
