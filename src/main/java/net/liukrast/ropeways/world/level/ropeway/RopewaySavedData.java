package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.RopewaysConfig;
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
    private static final String NAME = Ropeways.CONSTANTS.getModId() + "_circuits";

    private final Map<UUID, RopeCircuit> circuits = new LinkedHashMap<>();
    private final Map<BlockPos, UUID> byNode = new HashMap<>();
    private final Set<BlockPos> pendingForms = new LinkedHashSet<>();
    private final Set<BlockPos> failedForms = new HashSet<>();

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

    public void queueForm(BlockPos pos) {
        if (!byNode.containsKey(pos) && !failedForms.contains(pos)) pendingForms.add(pos.immutable());
    }

    public void forgetFailedForm(BlockPos pos) {
        failedForms.remove(pos);
    }

    private void formPending(ServerLevel level) {
        if (pendingForms.isEmpty()) return;
        List<BlockPos> queue = new ArrayList<>(pendingForms);
        pendingForms.clear();
        for (BlockPos pos : queue) {
            if (byNode.containsKey(pos) || failedForms.contains(pos)) continue;
            RopeLinkBehaviour link = level.isLoaded(pos) ? RopeLinkBehaviour.get(level, pos) : null;
            if (link == null || link.getNext() == null) continue;
            Set<BlockPos> visited = new HashSet<>();
            if (tryForm(level, pos, visited) == null) failedForms.addAll(visited);
        }
    }

    public void tick(ServerLevel level) {
        formPending(level);
        long time = level.getGameTime();
        for (RopeCircuit circuit : circuits.values())
            if (circuit.linkedTo() == null) circuit.tick(time, null);
        for (RopeCircuit circuit : circuits.values()) {
            if (circuit.linkedTo() == null) continue;
            RopeCircuit master = circuits.get(circuit.linkedTo());
            if (master == null || master.linkedTo() != null) {
                circuit.setLinkedTo(null);
                master = null;
            }
            circuit.tick(time, master);
        }
        for (RopeCircuit circuit : circuits.values())
            if (circuit.consumeSyncNeeded() || time % RopewaysConfig.syncInterval() == 0)
                PacketDistributor.sendToPlayersInDimension(level, circuit.syncPayload(time));
        if (time % 100 == 0) setDirty();
    }

    @Nullable
    public RopeCircuit tryForm(Level level, BlockPos start) {
        return tryForm(level, start, new HashSet<>());
    }

    @Nullable
    private RopeCircuit tryForm(Level level, BlockPos start, Set<BlockPos> visited) {
        List<RopeNode> nodes = collectLoop(level, start, visited);
        if (nodes == null) return null;
        boolean hasDriver = false;
        for (RopeNode node : nodes) hasDriver |= node.driver();
        if (nodes.size() < 2 || !hasDriver) return null;

        RopeCircuit circuit = new RopeCircuit(UUID.randomUUID(), nodes);
        if (!circuit.path().isValid()) return null;

        for (RopeNode node : nodes) {
            RopeCircuit old = circuitAt(node.pos());
            if (old != null) remove(old.id());
        }

        circuits.put(circuit.id(), circuit);
        for (RopeNode node : nodes) {
            byNode.put(node.pos(), circuit.id());
            failedForms.remove(node.pos());
        }
        setDirty();
        return circuit;
    }

    @Nullable
    public static List<RopeNode> collectLoop(Level level, BlockPos start) {
        return collectLoop(level, start, new HashSet<>());
    }

    @Nullable
    private static List<RopeNode> collectLoop(Level level, BlockPos start, Set<BlockPos> seen) {
        List<RopeNode> nodes = new ArrayList<>();
        BlockPos current = start;
        while (true) {
            RopeLinkBehaviour link = RopeLinkBehaviour.get(level, current);
            if (link == null || !seen.add(current) || nodes.size() > RopewaysConfig.maxWheels()) return null;
            nodes.add(link.toNode());
            BlockPos next = link.getNext();
            RopeLinkBehaviour nextLink = next == null ? null : RopeLinkBehaviour.get(level, next);
            if (nextLink == null) return null;
            nodes.addAll(RopeChains.between(level, link, nextLink));
            if (next.equals(start)) return nodes;
            current = next;
        }
    }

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
        List<RopeNode> nodes = circuit.nodes().isEmpty() ? null : collectLoop(level, circuit.nodes().getFirst().pos());
        if (nodes == null) nodes = collectLoop(level, pos);
        if (nodes == null) return true;
        if (!circuit.setNodes(nodes)) return false;
        setDirty();
        return true;
    }

    private void dropSubLevelCarriers() {
        List<RopeCircuit> changed = new ArrayList<>();
        for (RopeCircuit circuit : circuits.values())
            if (circuit.removeSubLevelCarriers()) changed.add(circuit);
        for (RopeCircuit circuit : changed) spreadEvenly(circuit);
        if (!changed.isEmpty()) setDirty();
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
        if (SubLevelCarriers.backend() == null) data.dropSubLevelCarriers();
        return data;
    }
}
