package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.redstone.link.RedstoneLinkFrequencySlot;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.BullwheelStructuralBlock;
import net.liukrast.ropeways.world.level.block.CableSignalLinkBlock;
import net.liukrast.ropeways.world.level.ropeway.CableSignals;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class CableSignalLinkBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private CableFrequencyBehaviour frequencies;
    private int transmitted;
    private int received;
    private boolean connected;

    public CableSignalLinkBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.CABLE_SIGNAL_LINK.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(frequencies = new CableFrequencyBehaviour(this, ValueBoxTransform.Dual.makeSlots(RedstoneLinkFrequencySlot::new)));
    }

    public int received() {
        return received;
    }

    public boolean transmitting() {
        return !isRemoved() && !receiver();
    }

    private boolean receiver() {
        BlockState state = getBlockState();
        return state.hasProperty(CableSignalLinkBlock.RECEIVER) && state.getValue(CableSignalLinkBlock.RECEIVER);
    }

    public void transmit(int power) {
        transmitted = power;
        setChanged();
    }

    public void modeChanged() {
        transmitted = 0;
        received = 0;
        setChanged();
        if (level instanceof ServerLevel server) RopewaySavedData.get(server).removeSignal(worldPosition);
        notifyAttached();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) return;
        RopewaySavedData data = RopewaySavedData.get(server);
        BlockPos node = node();
        boolean line = node != null && CableSignals.line(data, node) != null;
        if (line != connected) {
            connected = line;
            sendData();
        }
        if (!receiver()) {
            if (node == null) data.removeSignal(worldPosition);
            else data.transmitSignal(worldPosition, node, frequencies.first(), frequencies.last(), transmitted);
            return;
        }
        data.removeSignal(worldPosition);
        int power = node == null ? 0 : data.receivedSignal(node, frequencies.first(), frequencies.last());
        if (power == received) return;
        received = power;
        setChanged();
        BlockState state = getBlockState();
        if (state.getValue(CableSignalLinkBlock.POWERED) != power > 0)
            level.setBlockAndUpdate(worldPosition, state.setValue(CableSignalLinkBlock.POWERED, power > 0));
        notifyAttached();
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
        tag.putInt("Receive", received);
        tag.putBoolean("Connected", connected);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        transmitted = tag.getInt("Transmit");
        received = tag.getInt("Receive");
        connected = tag.getBoolean("Connected");
    }
}
