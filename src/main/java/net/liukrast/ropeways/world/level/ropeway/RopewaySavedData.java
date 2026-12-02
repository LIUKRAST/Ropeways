package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class RopewaySavedData extends SavedData {
    public static final int MAX_NODES = 512;
    public static final int SYNC_INTERVAL = 20;
    private static final String NAME = Ropeways.CONSTANTS.getModId() + "_circuits";

    private final Map<UUID, RopeCircuit> circuits = new LinkedHashMap<>();
    private final Map<BlockPos, UUID> byNode = new HashMap<>();

    public record RopeHit(RopeCircuit circuit, double s, Vec3 point) {}

    public static RopewaySavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(RopewaySavedData::new, RopewaySavedData::load, null), NAME);
    }

    @Nullable
    public RopeCircuit circuit(@Nullable UUID id) {
        return id == null ? null : circuits.get(id);
    }

    @Nullable
    public RopeCircuit circuitAt(BlockPos pos) {
        return circuit(byNode.get(pos));
    }

    @Nullable
    public RopeHit findRope(Vec3 pos, double maxDistance, Collection<UUID> exclude) {
        RopeHit best = null;
        double bestDist = maxDistance;
        for (RopeCircuit circuit : circuits.values()) {
            if (exclude.contains(circuit.id())) continue;
            double s = circuit.path().closest(pos, bestDist);
            if (s < 0) continue;
            Vec3 point = circuit.path().point(s);
            double d = point.distanceTo(pos);
            if (d <= bestDist) {
                bestDist = d;
                best = new RopeHit(circuit, s, point);
            }
        }
        return best;
    }

    public void tick(ServerLevel level) {
        long time = level.getGameTime();
        for (RopeCircuit circuit : circuits.values())
            if (circuit.linkedTo() == null) circuit.tick(time, null, driversTicking(level, circuit));
        for (RopeCircuit circuit : circuits.values()) {
            if (circuit.linkedTo() == null) continue;
            RopeCircuit master = circuits.get(circuit.linkedTo());
            if (master == null || master.linkedTo() != null) {
                circuit.setLinkedTo(null);
                master = null;
            }
            circuit.tick(time, master, driversTicking(level, circuit));
        }
        for (RopeCircuit circuit : circuits.values())
            if (circuit.consumeSyncNeeded() || time % SYNC_INTERVAL == 0)
                PacketDistributor.sendToPlayersInDimension(level, circuit.syncPayload(time));
        if (time % 100 == 0) setDirty();
    }

    private static boolean driversTicking(ServerLevel level, RopeCircuit circuit) {
        for (RopeNode node : circuit.nodes())
            if (node.driver() && level.shouldTickBlocksAt(node.pos())) return true;
        return false;
    }

    @Nullable
    public RopeCircuit tryForm(Level level, BlockPos start) {
        List<RopeNode> nodes = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        BlockPos current = start;
        boolean hasDriver = false;
        while (true) {
            RopeLinkBehaviour link = RopeLinkBehaviour.get(level, current);
            if (link == null || !seen.add(current) || nodes.size() > MAX_NODES) return null;
            RopeNode node = link.toNode();
            hasDriver |= node.driver();
            nodes.add(node);
            BlockPos next = link.getNext();
            if (next == null) return null;
            if (next.equals(start)) break;
            current = next;
        }
        if (nodes.size() < 2 || !hasDriver) return null;

        for (RopeNode node : nodes) {
            RopeCircuit old = circuitAt(node.pos());
            if (old != null) remove(old.id());
        }

        RopeCircuit circuit = new RopeCircuit(UUID.randomUUID(), nodes);
        if (!circuit.path().isValid()) return null;
        circuits.put(circuit.id(), circuit);
        for (RopeNode node : nodes) byNode.put(node.pos(), circuit.id());
        setDirty();
        return circuit;
    }

    /**
     * Spreads the carriers of {@code circuit}'s master evenly, and gives the circuits linked to it the same shifts so
     * double-rope carriers move in step on both ropes.
     */
    public void spreadEvenly(RopeCircuit circuit) {
        RopeCircuit master = circuit.linkedTo() == null ? circuit : circuits.get(circuit.linkedTo());
        if (master == null) master = circuit;
        Map<UUID, Double> shifts = master.spreadEvenly();
        for (RopeCircuit other : circuits.values())
            if (master.id().equals(other.linkedTo())) other.follow(shifts, master.glideLength());
        setDirty();
    }

    public void dissolveAt(BlockPos pos) {
        UUID id = byNode.get(pos);
        if (id != null) remove(id);
    }

    private void remove(UUID id) {
        RopeCircuit circuit = circuits.remove(id);
        if (circuit == null) return;
        for (RopeNode node : circuit.nodes()) byNode.remove(node.pos(), id);
        setDirty();
    }

    public boolean refreshNode(Level level, BlockPos pos) {
        RopeCircuit circuit = circuitAt(pos);
        if (circuit == null) return true;
        RopeLinkBehaviour link = RopeLinkBehaviour.get(level, pos);
        if (link == null) return true;
        List<RopeNode> nodes = new ArrayList<>(circuit.nodes());
        for (int i = 0; i < nodes.size(); i++)
            if (nodes.get(i).pos().equals(pos)) nodes.set(i, link.toNode());
        if (!circuit.setNodes(nodes)) return false;
        setDirty();
        return true;
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        ListTag list = new ListTag();
        for (RopeCircuit circuit : circuits.values()) list.add(circuit.write());
        tag.put("Circuits", list);
        return tag;
    }

    private static RopewaySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        RopewaySavedData data = new RopewaySavedData();
        for (Tag t : tag.getList("Circuits", Tag.TAG_COMPOUND)) {
            RopeCircuit circuit = RopeCircuit.read((CompoundTag) t);
            data.circuits.put(circuit.id(), circuit);
            for (RopeNode node : circuit.nodes()) data.byNode.put(node.pos(), circuit.id());
        }
        return data;
    }
}
