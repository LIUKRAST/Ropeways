package net.liukrast.ropeways.world.level.block.entity;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.registry.RopewaysBlockEntityTypes;
import net.liukrast.ropeways.world.level.block.CableSwitchBlock;
import net.liukrast.ropeways.world.level.ropeway.CableTunnel;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.liukrast.ropeways.world.level.ropeway.TransferRail;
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
import java.util.Locale;
import java.util.UUID;

public class CableSwitchBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    private static final int INTERVAL = 20;

    private final CableTunnel tunnel = new CableTunnel(this::setChanged);
    @Nullable private UUID line;
    private int timer = INTERVAL;
    private TransferRail.Status status = TransferRail.Status.NO_RAIL;
    private int cabins;
    private boolean leaves;
    private boolean returns;
    @Nullable private Report report;
    private int silence;

    private record Report(TransferRail.Status status, int cabins, boolean leaves, boolean returns) {
        Report and(Report other) {
            return new Report(status == TransferRail.Status.READY ? other.status : status, cabins + other.cabins, leaves || other.leaves, returns || other.returns);
        }
    }

    public CableSwitchBlockEntity(BlockPos pos, BlockState state) {
        super(RopewaysBlockEntityTypes.CABLE_SWITCH.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new RailLinkBehaviour(this, true));
    }

    @Nullable
    public UUID line() {
        return line;
    }

    public boolean powered() {
        return getBlockState().getValue(CableSwitchBlock.POWERED);
    }

    public TransferRail.Status status() {
        return status;
    }

    public void report(TransferRail.Status status, int cabins, boolean entry) {
        Report next = new Report(status, cabins, entry, !entry);
        report = report == null ? next : report.and(next);
    }

    private void show(Report report) {
        if (status == report.status && cabins == report.cabins && leaves == report.leaves && returns == report.returns) return;
        status = report.status;
        cabins = report.cabins;
        leaves = report.leaves;
        returns = report.returns;
        sendData();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel server)) return;
        RopewaySavedData data = RopewaySavedData.get(server);
        if (++timer >= INTERVAL || line != null && data.circuit(line) == null) {
            timer = 0;
            RopeCircuit circuit = tunnel.locate(server, data, worldPosition, getBlockState().getValue(CableSwitchBlock.AXIS));
            line = circuit == null ? null : circuit.id();
        }
        if (report != null) {
            silence = 0;
            show(report);
            report = null;
        } else if (++silence > INTERVAL) show(new Report(line == null ? TransferRail.Status.NOT_ALIGNED : TransferRail.Status.NO_RAIL, 0, false, false));
        BlockState state = getBlockState();
        if (state.getValue(CableSwitchBlock.ACTIVE) != (line != null))
            level.setBlock(worldPosition, state.setValue(CableSwitchBlock.ACTIVE, line != null), Block.UPDATE_ALL);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        tooltip.add(Component.literal("     ").append(Ropeways.CONSTANTS.translatable("cable_switch.status." + status.name().toLowerCase(Locale.ROOT)))
                .withStyle(status == TransferRail.Status.READY ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        if (status != TransferRail.Status.READY) return true;
        if (leaves) tooltip.add(Component.literal("     ").append(Ropeways.CONSTANTS.translatable(powered() ? "cable_switch.leaving" : "cable_switch.needs_redstone")).withStyle(powered() ? ChatFormatting.GRAY : ChatFormatting.GOLD));
        if (returns) tooltip.add(Component.literal("     ").append(Ropeways.CONSTANTS.translatable("cable_switch.returning")).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("     ").append(Ropeways.CONSTANTS.translatable("cable_switch.cabins", cabins)).withStyle(ChatFormatting.GRAY));
        return true;
    }

    @Override
    public void destroy() {
        super.destroy();
        if (level instanceof ServerLevel server) tunnel.detach(server, RopewaySavedData.get(server), worldPosition);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putInt("Status", status.ordinal());
            tag.putInt("Cabins", cabins);
            tag.putBoolean("Leaves", leaves);
            tag.putBoolean("Returns", returns);
        } else tunnel.write(tag);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            status = TransferRail.Status.values()[Math.clamp(tag.getInt("Status"), 0, TransferRail.Status.values().length - 1)];
            cabins = tag.getInt("Cabins");
            leaves = tag.getBoolean("Leaves");
            returns = tag.getBoolean("Returns");
        } else tunnel.read(tag);
    }
}
