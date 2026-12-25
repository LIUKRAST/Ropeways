package net.liukrast.ropeways.world.level.ropeway;

import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.network.protocol.RailPathPayload;
import net.liukrast.ropeways.network.protocol.RopeCircuitPathPayload;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.entity.RailLinkBehaviour;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class RopewaySavedData extends SavedData {
    private static final int WAKE_INTERVAL = 5;
    private static final int SETTLE_INTERVAL = 5;
    private static final String NAME = Ropeways.CONSTANTS.getModId() + "_circuits";

    private final Map<UUID, RopeCircuit> circuits = new LinkedHashMap<>();
    private final Map<BlockPos, UUID> byNode = new HashMap<>();
    private final Set<BlockPos> pendingForms = new LinkedHashSet<>();
    private final Set<BlockPos> failedForms = new HashSet<>();
    private final Set<UUID> cleared = new HashSet<>();
    private final CableSignals signals = new CableSignals();
    private final Map<UUID, TransferRail> rails = new LinkedHashMap<>();
    private final List<RopewayContraptionEntity> retired = new ArrayList<>();
    private final Map<ServerPlayer, Map<UUID, SentPath>> sentPaths = new IdentityHashMap<>();
    private final Map<ServerPlayer, Map<UUID, List<Vec3>>> sentRails = new IdentityHashMap<>();

    private record SentPath(List<RopeNode> nodes, int ropeSize) {}

    public record RopeHit(RopeCircuit circuit, double s, Vec3 point) {}

    public static RopewaySavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(RopewaySavedData::new, RopewaySavedData::load, null), NAME);
    }

    @Nullable
    public RopeCircuit circuit(@Nullable UUID id) {
        return id == null ? null : circuits.get(id);
    }

    public Collection<RopeCircuit> circuits() {
        return Collections.unmodifiableCollection(circuits.values());
    }

    public void transmitSignal(BlockPos pos, CableSignals.Anchor anchor, Frequency first, Frequency last, int power) {
        if (signals.transmit(pos, anchor, first, last, power)) setDirty();
    }

    public void removeSignal(BlockPos pos) {
        if (signals.remove(pos)) setDirty();
    }

    public void pulseSignal(Object key, CableSignals.Anchor anchor, Frequency first, Frequency last, int power) {
        signals.pulse(key, anchor, first, last, power);
    }

    public void endSignalPulse(Object key) {
        signals.endPulse(key);
    }

    public int receivedSignal(CableSignals.Anchor anchor, Frequency first, Frequency last) {
        return signals.received(this, anchor, first, last);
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
        discardRetired();
        if (level.getGameTime() % WAKE_INTERVAL == 0) wakeParked(level);
        long time = level.getGameTime();
        for (TransferRail rail : rails.values()) rail.prepare(level, this);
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
        for (TransferRail rail : rails.values()) rail.tick(level, this);
        settle(time);
        countAway();
        moveFrozen(level);
        for (RopeCircuit circuit : circuits.values()) RollerSounds.play(level, circuit);
        sendPaths(level);
        sendRails(level);
        for (RopeCircuit circuit : circuits.values())
            if (circuit.consumeSyncNeeded() || time % RopewaysConfig.syncInterval() == 0)
                PacketDistributor.sendToPlayersInDimension(level, circuit.syncPayload(time));
        if (time % 100 == 0) {
            signals.prune(level);
            setDirty();
        }
    }

    public void retire(RopewayContraptionEntity entity) {
        retired.add(entity);
    }

    private void discardRetired() {
        if (retired.isEmpty()) return;
        List<RopewayContraptionEntity> entities = List.copyOf(retired);
        retired.clear();
        for (RopewayContraptionEntity entity : entities) entity.discardParked();
    }

    private void moveFrozen(ServerLevel level) {
        List<RopewayContraptionEntity> frozen = new ArrayList<>();
        for (RopeCircuit circuit : circuits.values())
            for (UUID id : circuit.carriers().keySet())
                if (!circuit.parked().containsKey(id) && level.getEntity(id) instanceof RopewayContraptionEntity entity
                        && entity.isPrimaryCircuit(circuit.id()) && !entity.isRemoved() && isFrozen(level, entity))
                    frozen.add(entity);
        for (TransferRail rail : rails.values())
            for (UUID id : rail.cabins())
                if (level.getEntity(id) instanceof RopewayContraptionEntity entity && !entity.isRemoved()
                        && isFrozen(level, entity)) frozen.add(entity);
        for (RopewayContraptionEntity entity : frozen) entity.moveFrozen(level);
    }

    private static boolean isFrozen(ServerLevel level, RopewayContraptionEntity entity) {
        return !level.isPositionEntityTicking(entity.blockPosition()) || !CubicChunks.canTick(level, entity.blockPosition());
    }

    private void sendPaths(ServerLevel level) {
        List<ServerPlayer> players = level.players();
        sentPaths.keySet().removeIf(sent -> {
            for (ServerPlayer player : players) if (player == sent) return false;
            return true;
        });
        for (ServerPlayer player : players) {
            Map<UUID, SentPath> sent = sentPaths.computeIfAbsent(player, p -> new HashMap<>());
            sent.keySet().retainAll(circuits.keySet());
            for (RopeCircuit circuit : circuits.values()) {
                SentPath last = sent.get(circuit.id());
                if (last != null && last.nodes() == circuit.nodes() && last.ropeSize() == circuit.ropeSize()) continue;
                sent.put(circuit.id(), new SentPath(circuit.nodes(), circuit.ropeSize()));
                PacketDistributor.sendToPlayer(player, new RopeCircuitPathPayload(circuit.id(), circuit.nodes(), circuit.ropeSize()));
            }
        }
    }

    public void ropeSize(BlockPos pos, int size) {
        RopeCircuit circuit = circuitAt(pos);
        if (circuit == null || circuit.ropeSize() == size || !circuit.nodes().getFirst().pos().equals(pos)) return;
        circuit.setRopeSize(size);
        setDirty();
    }

    private void sendRails(ServerLevel level) {
        List<ServerPlayer> players = level.players();
        sentRails.keySet().removeIf(sent -> {
            for (ServerPlayer player : players) if (player == sent) return false;
            return true;
        });
        for (ServerPlayer player : players) {
            Map<UUID, List<Vec3>> sent = sentRails.computeIfAbsent(player, p -> new HashMap<>());
            for (UUID gone : List.copyOf(sent.keySet())) {
                if (rails.containsKey(gone)) continue;
                sent.remove(gone);
                PacketDistributor.sendToPlayer(player, new RailPathPayload(gone, List.of(), List.of(), List.of()));
            }
            for (TransferRail rail : rails.values()) {
                if (sent.get(rail.id()) == rail.points()) continue;
                sent.put(rail.id(), rail.points());
                PacketDistributor.sendToPlayer(player, rail.pathPayload());
                PacketDistributor.sendToPlayer(player, rail.payload());
            }
        }
    }

    public Collection<TransferRail> rails() {
        return Collections.unmodifiableCollection(rails.values());
    }

    @Nullable
    public TransferRail rail(@Nullable UUID id) {
        return id == null ? null : rails.get(id);
    }

    @Nullable
    public TransferRail railAt(BlockPos end) {
        for (TransferRail rail : rails.values()) if (rail.nodes().getFirst().equals(end) || rail.nodes().getLast().equals(end)) return rail;
        return null;
    }

    public boolean hasRail(BlockPos a, BlockPos b) {
        for (TransferRail rail : rails.values()) {
            int i = rail.nodes().indexOf(a);
            if (i > 0 && rail.nodes().get(i - 1).equals(b) || i >= 0 && i + 1 < rail.nodes().size() && rail.nodes().get(i + 1).equals(b)) return true;
        }
        return false;
    }

    public void refreshRail(ServerLevel level, BlockPos pos) {
        List<List<BlockPos>> sections = RailLinkBehaviour.sections(level, pos);
        for (TransferRail rail : List.copyOf(rails.values())) {
            if (sections.stream().anyMatch(rail::follows)) continue;
            boolean replaced = rail.nodes().contains(pos);
            for (List<BlockPos> section : sections)
                for (BlockPos node : section) replaced |= rail.nodes().contains(node) && !RailLinkBehaviour.isGate(level, node);
            if (replaced) removeRail(level, rail);
        }
        for (List<BlockPos> section : sections) {
            if (section.size() < 2 || rails.values().stream().anyMatch(rail -> rail.follows(section))) continue;
            TransferRail rail = new TransferRail(UUID.randomUUID(), section);
            rails.put(rail.id(), rail);
            setDirty();
        }
    }

    private void removeRail(ServerLevel level, TransferRail rail) {
        rails.remove(rail.id());
        for (RopeCircuit.Parked parked : rail.parked().values()) RopewayContraptionEntity.restore(level, parked.entity());
        rail.dissolve(this);
        setDirty();
    }

    boolean isDouble(RopeCircuit circuit) {
        if (circuit.linkedTo() != null) return true;
        for (RopeCircuit other : circuits.values()) if (circuit.id().equals(other.linkedTo()) && !other.carriers().isEmpty()) return true;
        return false;
    }

    @Nullable
    private RopeCircuit.Parked parkedCopy(UUID carrier, boolean take) {
        for (RopeCircuit circuit : circuits.values()) {
            RopeCircuit.Parked parked = take ? circuit.parked().remove(carrier) : circuit.parked().get(carrier);
            if (parked != null) return parked;
        }
        for (TransferRail rail : rails.values()) {
            RopeCircuit.Parked parked = take ? rail.parked().remove(carrier) : rail.parked().get(carrier);
            if (parked != null) return parked;
        }
        return null;
    }

    boolean canTransfer(ServerLevel level, UUID carrier) {
        RopeCircuit.Parked parked = parkedCopy(carrier, false);
        if (parked != null) return RopewayContraptionEntity.canTransfer(parked.entity());
        if (level.getEntity(carrier) instanceof RopewayContraptionEntity entity) return entity.getRopeAttachments().size() == 1;
        SubLevelCarriers.Backend backend = SubLevelCarriers.backend();
        return backend != null && backend.canTransfer(level, carrier);
    }

    void transfer(ServerLevel level, UUID carrier, UUID line, double u) {
        RopeCircuit.Parked parked = parkedCopy(carrier, true);
        TransferRail rail = rails.get(line);
        RopeCircuit circuit = circuits.get(line);
        RopePath path = Objects.requireNonNull(linePath(line));
        List<RopeNode> nodes = rail != null ? List.of() : circuit.nodes();
        double s = lineS(line, carrier, 0);
        if (parked != null) {
            RopewayContraptionEntity.transfer(parked.entity(), line, u, nodes, linePath(RopewayContraptionEntity.lineOf(parked.entity())), path, s);
            if (rail != null) rail.parked().put(carrier, parked);
            else circuit.parked().put(carrier, parked);
        }
        if (level.getEntity(carrier) instanceof RopewayContraptionEntity entity) entity.transfer(line, u, nodes, path, s);
        else if (SubLevelCarriers.backend() != null) SubLevelCarriers.backend().transfer(level, carrier, line, u);
    }

    @Nullable
    public RopePath linePath(UUID line) {
        TransferRail rail = rails.get(line);
        if (rail != null) return rail.path();
        RopeCircuit circuit = circuits.get(line);
        return circuit == null ? null : circuit.path();
    }

    public double lineS(UUID line, UUID carrier, double partialTicks) {
        TransferRail rail = rails.get(line);
        if (rail != null) return rail.sOf(carrier, partialTicks);
        RopeCircuit circuit = circuits.get(line);
        RopeCircuit.Carrier entry = circuit == null ? null : circuit.carrier(carrier);
        return entry == null ? Double.NaN : circuit.sOf(entry, partialTicks);
    }

    public boolean park(UUID line, UUID carrier, CompoundTag entity, Vec3 position) {
        double s = lineS(line, carrier, 0);
        RopePath path = linePath(line);
        if (Double.isNaN(s) || path == null) return false;
        RopeCircuit.Parked parked = new RopeCircuit.Parked(entity, position.subtract(path.point(s)));
        TransferRail rail = rails.get(line);
        if (rail != null) rail.parked().put(carrier, parked);
        else circuits.get(line).parked().put(carrier, parked);
        setDirty();
        return true;
    }

    @Nullable
    RopeCircuit signalCircuit(@Nullable UUID line) {
        TransferRail rail = rail(line);
        if (rail == null) return circuit(line);
        return circuit(rail.exitId() == null ? rail.entryId() : rail.exitId());
    }

    private void wakeParked(ServerLevel level) {
        for (TransferRail rail : rails.values())
            for (Map.Entry<UUID, RopeCircuit.Parked> entry : List.copyOf(rail.parked().entrySet())) {
                double s = rail.sOf(entry.getKey(), 0);
                Vec3 guess = rail.path().point(Double.isNaN(s) ? 0 : s).add(entry.getValue().offset());
                if (!RopewayContraptionEntity.canExistAt(level, BlockPos.containing(guess))
                        || !RopewayContraptionEntity.wake(level, entry.getValue().entity())) continue;
                rail.parked().remove(entry.getKey());
                setDirty();
            }
        for (RopeCircuit circuit : circuits.values()) {
            if (circuit.parked().isEmpty()) continue;
            for (Map.Entry<UUID, RopeCircuit.Parked> entry : List.copyOf(circuit.parked().entrySet())) {
                RopeCircuit.Carrier carrier = circuit.carrier(entry.getKey());
                if (carrier != null) {
                    Vec3 guess = circuit.path().point(circuit.sOf(carrier)).add(entry.getValue().offset());
                    if (!RopewayContraptionEntity.canExistAt(level, BlockPos.containing(guess))) continue;
                }
                if (carrier == null || RopewayContraptionEntity.wake(level, entry.getValue().entity())) {
                    circuit.parked().remove(entry.getKey());
                    setDirty();
                }
            }
        }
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
            if (old != null) remove(level, old.id());
        }

        RopeLinkBehaviour first = RopeLinkBehaviour.get(level, start);
        if (first != null) circuit.setRopeSize(first.getRopeSize());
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

    @Nullable
    private static List<RopeNode> collectAround(Level level, RopeCircuit circuit, BlockPos pos) {
        List<RopeNode> nodes = collectLoaded(level, circuit, pos);
        if (nodes == null && !circuit.nodes().isEmpty()) nodes = collectLoop(level, circuit.nodes().getFirst().pos());
        return nodes == null ? collectLoop(level, pos) : nodes;
    }

    @Nullable
    private static List<RopeNode> collectLoaded(Level level, RopeCircuit circuit, BlockPos pos) {
        List<RopeNode> known = circuit.nodes();
        int n = known.size();
        if (n == 0 || !known.getFirst().wheel()) return null;
        List<RopeNode> nodes = new ArrayList<>(n);
        int i = 0;
        while (i < n) {
            RopeNode node = known.get(i);
            int end = i + 1;
            while (end < n && !known.get(end).wheel()) end++;
            List<RopeNode> inner = known.subList(i + 1, end);
            RopeNode next = known.get(end % n);
            i = end;
            if (!node.pos().equals(pos) && !level.isLoaded(node.pos())) {
                nodes.add(node);
                nodes.addAll(inner);
                continue;
            }
            RopeLinkBehaviour link = RopeLinkBehaviour.get(level, node.pos());
            if (link == null || !next.pos().equals(link.getNext())) return null;
            nodes.add(link.toNode());
            if (next.pos().equals(pos) || level.isLoaded(next.pos())) {
                RopeLinkBehaviour nextLink = RopeLinkBehaviour.get(level, next.pos());
                if (nextLink == null) return null;
                nodes.addAll(RopeChains.between(level, link, nextLink));
            } else if (inner.stream().anyMatch(RopeNode::virtual)) nodes.addAll(inner);
            else nodes.addAll(PrinterPlacement.nodes(link.toNode().center(), next.center(), link.printers(), link.getSlack()));
        }
        return nodes.size() > RopewaysConfig.maxWheels() * 2 ? null : nodes;
    }

    public void spreadEvenly(RopeCircuit circuit) {
        spreadEvenly(circuit, true);
    }

    private void spreadEvenly(RopeCircuit circuit, boolean force) {
        RopeCircuit master = circuit.linkedTo() == null ? circuit : circuits.get(circuit.linkedTo());
        if (master == null) master = circuit;
        RopeCircuit.Glide glide = master.spreadEvenly(force);
        if (glide == null) return;
        for (RopeCircuit other : circuits.values())
            if (master.id().equals(other.linkedTo())) other.follow(glide);
        setDirty();
    }

    private void settle(long time) {
        for (RopeCircuit circuit : circuits.values())
            if (circuit.uneven() && (!circuit.gliding() || time % SETTLE_INTERVAL == 0)) spreadEvenly(circuit, !circuit.gliding());
    }

    private void countAway() {
        for (RopeCircuit circuit : circuits.values()) {
            int count = 0;
            double half = 0;
            for (TransferRail rail : rails.values()) {
                count += rail.awayFrom(circuit.id());
                half = Math.max(half, rail.largestAwayFrom(circuit.id()));
            }
            circuit.setAway(count, half);
        }
    }

    public int clear(ServerLevel level, RopeCircuit master) {
        List<RopeCircuit> group = new ArrayList<>();
        group.add(master);
        for (RopeCircuit circuit : circuits.values())
            if (master.id().equals(circuit.linkedTo())) group.add(circuit);
        Set<UUID> ids = new LinkedHashSet<>();
        for (RopeCircuit circuit : group)
            for (UUID id : circuit.carriers().keySet())
                if (!circuit.isSubLevel(id)) ids.add(id);
        Set<UUID> slots = new HashSet<>();
        for (RopeCircuit circuit : group) for (UUID id : ids) if (circuit.isReserved(id)) slots.add(id);
        for (UUID id : ids) {
            boolean parked = false;
            for (RopeCircuit circuit : group) {
                parked |= circuit.parked().containsKey(id);
                circuit.removeCarrier(id);
            }
            if (level.getEntity(id) instanceof RopewayContraptionEntity entity) entity.discard();
            else if (!parked && !slots.contains(id)) cleared.add(id);
        }
        for (TransferRail rail : rails.values()) {
            if (!master.id().equals(rail.entryId()) && !master.id().equals(rail.exitId())) continue;
            for (UUID id : rail.cabins()) {
                if (SubLevelCarriers.backend() != null && SubLevelCarriers.backend().canTransfer(level, id)) continue;
                ids.add(id);
                boolean parked = rail.parked().containsKey(id);
                rail.removeCabin(this, id);
                if (level.getEntity(id) instanceof RopewayContraptionEntity entity) entity.discard();
                else if (!parked) cleared.add(id);
            }
        }
        ids.removeAll(slots);
        spreadEvenly(master);
        setDirty();
        return ids.size();
    }

    public boolean consumeCleared(UUID carrier) {
        if (!cleared.remove(carrier)) return false;
        setDirty();
        return true;
    }

    public void dissolveAt(Level level, BlockPos pos) {
        UUID id = byNode.get(pos);
        if (id != null) remove(level, id);
    }

    private void remove(Level level, UUID id) {
        RopeCircuit circuit = circuits.remove(id);
        if (circuit == null) return;
        if (level instanceof ServerLevel server)
            for (RopeCircuit.Parked parked : circuit.parked().values()) RopewayContraptionEntity.restore(server, parked.entity());
        circuit.parked().clear();
        for (RopeNode node : circuit.nodes()) byNode.remove(node.pos(), id);
        setDirty();
    }

    public boolean acceptsNode(Level level, RopeNode replacement) {
        RopeCircuit circuit = circuitAt(replacement.pos());
        if (circuit == null) return true;
        List<RopeNode> nodes = collectAround(level, circuit, replacement.pos());
        if (nodes == null) return true;
        List<RopeNode> changed = new ArrayList<>(nodes.size());
        for (RopeNode node : nodes) changed.add(node.pos().equals(replacement.pos()) && !node.virtual() ? replacement : node);
        return circuit.accepts(changed);
    }

    public boolean refreshNode(Level level, BlockPos pos) {
        RopeCircuit circuit = circuitAt(pos);
        if (circuit == null) return true;
        List<RopeNode> nodes = collectAround(level, circuit, pos);
        if (nodes == null) return true;
        List<RopeNode> old = circuit.nodes();
        if (!circuit.setNodes(nodes)) return false;
        if (!circuit.glidesClear()) spreadEvenly(circuit);
        for (RopeNode node : old) byNode.remove(node.pos(), circuit.id());
        for (RopeNode node : circuit.nodes()) byNode.put(node.pos(), circuit.id());
        setDirty();
        return true;
    }

    private void dropSubLevelCarriers() {
        List<RopeCircuit> changed = new ArrayList<>();
        for (RopeCircuit circuit : circuits.values())
            if (circuit.removeSubLevelCarriers()) changed.add(circuit);
        for (RopeCircuit circuit : changed) spreadEvenly(circuit);
        for (TransferRail rail : rails.values()) rail.dropSubLevels(this);
        if (!changed.isEmpty()) setDirty();
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag, HolderLookup.@NotNull Provider registries) {
        ListTag list = new ListTag();
        for (RopeCircuit circuit : circuits.values()) list.add(circuit.write());
        tag.put("Circuits", list);
        ListTag railList = new ListTag();
        for (TransferRail rail : rails.values()) railList.add(rail.write());
        tag.put("Rails", railList);
        ListTag clearedList = new ListTag();
        for (UUID id : cleared) clearedList.add(NbtUtils.createUUID(id));
        tag.put("Cleared", clearedList);
        tag.put("Signals", signals.write(registries));
        return tag;
    }

    public static RopewaySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        RopewaySavedData data = new RopewaySavedData();
        for (Tag t : tag.getList("Circuits", Tag.TAG_COMPOUND)) {
            RopeCircuit circuit = RopeCircuit.read((CompoundTag) t);
            data.circuits.put(circuit.id(), circuit);
            for (RopeNode node : circuit.nodes()) data.byNode.put(node.pos(), circuit.id());
        }
        for (Tag t : tag.getList("Rails", Tag.TAG_COMPOUND)) {
            TransferRail rail = TransferRail.read((CompoundTag) t);
            data.rails.put(rail.id(), rail);
        }
        data.countAway();
        for (Tag t : tag.getList("Cleared", Tag.TAG_INT_ARRAY)) data.cleared.add(NbtUtils.loadUUID(t));
        data.signals.read(tag.getList("Signals", Tag.TAG_COMPOUND), registries);
        if (SubLevelCarriers.backend() == null) data.dropSubLevelCarriers();
        return data;
    }
}
