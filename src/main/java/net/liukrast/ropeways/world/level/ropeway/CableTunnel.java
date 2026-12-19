package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

public final class CableTunnel {
    private final Runnable changed;
    @Nullable private BlockPos attachedTo;

    public CableTunnel(Runnable changed) {
        this.changed = changed;
    }

    @Nullable
    public RopeCircuit locate(ServerLevel server, RopewaySavedData data, BlockPos pos, Direction.Axis axis) {
        if (attachedTo != null) {
            RopeLinkBehaviour link = RopeLinkBehaviour.get(server, attachedTo);
            RopeCircuit circuit = data.circuitAt(pos);
            if (link != null && link.printers().get(pos) == axis && circuit != null) return circuit;
            detach(server, data, pos);
        }
        BlockPos wheel = PrinterPlacement.station(server, data, pos, axis);
        if (wheel != null) return data.circuitAt(wheel);
        RopeLinkBehaviour link = PrinterPlacement.span(server, data, pos, axis);
        if (link == null) return null;
        link.attachPrinter(pos, axis);
        if (!data.refreshNode(server, link.getPos()) || data.circuitAt(pos) == null) {
            link.detachPrinter(pos);
            data.refreshNode(server, link.getPos());
            return null;
        }
        attachedTo = link.getPos();
        changed.run();
        return data.circuitAt(pos);
    }

    public void detach(ServerLevel server, RopewaySavedData data, BlockPos pos) {
        BlockPos owner = attachedTo;
        attachedTo = null;
        changed.run();
        if (owner == null) return;
        RopeLinkBehaviour link = RopeLinkBehaviour.get(server, owner);
        if (link == null) return;
        link.detachPrinter(pos);
        data.refreshNode(server, owner);
    }

    public void write(CompoundTag tag) {
        if (attachedTo != null) tag.put("AttachedTo", NbtUtils.writeBlockPos(attachedTo));
    }

    public void read(CompoundTag tag) {
        attachedTo = NbtUtils.readBlockPos(tag, "AttachedTo").orElse(null);
    }
}
