package net.liukrast.ropeways.world.level.ropeway;

import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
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
    public record Anchor(@Nullable BlockPos node, @Nullable UUID circuit) {
        public static Anchor wheel(BlockPos node) {
            return new Anchor(node.immutable(), null);
        }

        public static Anchor cabin(UUID circuit) {
            return new Anchor(null, circuit);
        }

        @Nullable
        public UUID line(RopewaySavedData data) {
            return node != null ? CableSignals.line(data, node) : CableSignals.line(data.signalCircuit(circuit));
        }
    }

    public record Signal(Anchor anchor, Frequency first, Frequency last, int power) {
        boolean matches(Frequency first, Frequency last) {
            return this.first.equals(first) && this.last.equals(last);
        }
    }

    public interface Source {
        boolean transmitting();
    }

    private final Map<BlockPos, Signal> signals = new HashMap<>();
    private final Map<Object, Signal> pulses = new HashMap<>();

    public void pulse(Object key, Anchor anchor, Frequency first, Frequency last, int power) {
        pulses.put(key, new Signal(anchor, first, last, power));
    }

    public void endPulse(Object key) {
        pulses.remove(key);
    }

    public boolean transmit(BlockPos pos, Anchor anchor, Frequency first, Frequency last, int power) {
        Signal signal = new Signal(anchor, first, last, power);
        Signal old = signals.put(pos.immutable(), signal);
        return old == null || !old.anchor().equals(anchor) || !old.matches(first, last) || old.power() != power;
    }

    public boolean remove(BlockPos pos) {
        return signals.remove(pos) != null;
    }

    public int received(RopewaySavedData data, Anchor anchor, Frequency first, Frequency last) {
        UUID line = anchor.line(data);
        if (line == null) return 0;
        int power = strongest(data, signals.values(), line, first, last, 0);
        return strongest(data, pulses.values(), line, first, last, power);
    }

    private static int strongest(RopewaySavedData data, Iterable<Signal> signals, UUID line, Frequency first, Frequency last, int power) {
        for (Signal signal : signals) {
            if (signal.power() <= power || !signal.matches(first, last)) continue;
            if (line.equals(signal.anchor().line(data))) power = signal.power();
        }
        return power;
    }

    @Nullable
    public static UUID line(RopewaySavedData data, BlockPos node) {
        return line(data.circuitAt(node));
    }

    @Nullable
    private static UUID line(@Nullable RopeCircuit circuit) {
        if (circuit == null) return null;
        return circuit.linkedTo() == null ? circuit.id() : circuit.linkedTo();
    }

    public boolean prune(ServerLevel level) {
        return signals.keySet().removeIf(pos -> level.isLoaded(pos)
                && !(level.getBlockEntity(pos) instanceof Source source && source.transmitting()));
    }

    public ListTag write(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        signals.forEach((pos, signal) -> {
            CompoundTag tag = new CompoundTag();
            CubicChunks.writePos(tag, "Pos", pos);
            Anchor anchor = signal.anchor();
            if (anchor.node() != null) CubicChunks.writePos(tag, "Node", anchor.node());
            if (anchor.circuit() != null) tag.putUUID("Circuit", anchor.circuit());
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
            Anchor anchor = tag.hasUUID("Circuit") ? Anchor.cabin(tag.getUUID("Circuit")) : Anchor.wheel(CubicChunks.readPos(tag, "Node"));
            signals.put(CubicChunks.readPos(tag, "Pos"), new Signal(anchor, first, last, tag.getInt("Power")));
        }
    }
}
