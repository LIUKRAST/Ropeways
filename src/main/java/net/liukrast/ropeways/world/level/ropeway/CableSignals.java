package net.liukrast.ropeways.world.level.ropeway;

import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import net.liukrast.ropeways.world.level.block.entity.CableSignalLinkBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CableSignals {
    public record Signal(BlockPos node, Frequency first, Frequency last, int power) {
        boolean matches(Frequency first, Frequency last) {
            return this.first.equals(first) && this.last.equals(last);
        }
    }

    private final Map<BlockPos, Signal> signals = new HashMap<>();

    public boolean transmit(BlockPos pos, BlockPos node, Frequency first, Frequency last, int power) {
        Signal signal = new Signal(node.immutable(), first, last, power);
        Signal old = signals.put(pos.immutable(), signal);
        return old == null || !old.node().equals(signal.node()) || !old.matches(first, last) || old.power() != power;
    }

    public boolean remove(BlockPos pos) {
        return signals.remove(pos) != null;
    }

    public int received(RopewaySavedData data, BlockPos node, Frequency first, Frequency last) {
        UUID line = line(data, node);
        if (line == null) return 0;
        int power = 0;
        for (Signal signal : signals.values()) {
            if (signal.power() <= power || !signal.matches(first, last)) continue;
            if (line.equals(line(data, signal.node()))) power = signal.power();
        }
        return power;
    }

    @Nullable
    public static UUID line(RopewaySavedData data, BlockPos node) {
        RopeCircuit circuit = data.circuitAt(node);
        if (circuit == null) return null;
        return circuit.linkedTo() == null ? circuit.id() : circuit.linkedTo();
    }

    public boolean prune(ServerLevel level) {
        return signals.keySet().removeIf(pos -> level.isLoaded(pos)
                && !(level.getBlockEntity(pos) instanceof CableSignalLinkBlockEntity link && link.transmitting()));
    }

    public ListTag write(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        signals.forEach((pos, signal) -> {
            CompoundTag tag = new CompoundTag();
            tag.putLong("Pos", pos.asLong());
            tag.putLong("Node", signal.node().asLong());
            tag.put("First", signal.first().getStack().saveOptional(registries));
            tag.put("Last", signal.last().getStack().saveOptional(registries));
            tag.putInt("Power", signal.power());
            list.add(tag);
        });
        return list;
    }

    public void read(ListTag list, HolderLookup.Provider registries) {
        signals.clear();
        for (Tag t : list) {
            CompoundTag tag = (CompoundTag) t;
            Frequency first = Frequency.of(ItemStack.parseOptional(registries, tag.getCompound("First")));
            Frequency last = Frequency.of(ItemStack.parseOptional(registries, tag.getCompound("Last")));
            signals.put(BlockPos.of(tag.getLong("Pos")), new Signal(BlockPos.of(tag.getLong("Node")),
                    first, last, tag.getInt("Power")));
        }
    }
}
