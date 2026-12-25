package net.liukrast.ropeways.client;

import net.liukrast.ropeways.network.protocol.RailPathPayload;
import net.liukrast.ropeways.network.protocol.RailSyncPayload;
import net.liukrast.ropeways.network.protocol.RopeCircuitPathPayload;
import net.liukrast.ropeways.network.protocol.RopeCircuitSyncPayload;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopePath;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

public final class ClientRopeways {
    private static final long EXPIRY = 60;
    private static final double CORRECTION_TICKS = 10;
    private static final long RAIL_CORRECTION_TICKS = 15;
    private static final long RAIL_COAST_TICKS = 5;

    private static final Map<UUID, ClientCircuit> CIRCUITS = new HashMap<>();
    private static final Map<BlockPos, UUID> BY_NODE = new HashMap<>();
    private static final Map<UUID, ClientRail> RAILS = new HashMap<>();
    private static final Map<UUID, CircuitPath> PATHS = new HashMap<>();
    @Nullable private static ClientLevel level;
    private static long ticks;

    private ClientRopeways() {}

    public record CircuitPath(List<RopeNode> nodes, RopePath path, int ropeSize) {}

    public static final class ClientCircuit {
        private RopeCircuitSyncPayload state;
        private double phaseCorrection;
        private double travelCorrection;
        private double odometerCorrection;
        private final Map<UUID, RopeCircuitSyncPayload.CarrierSync> carriers = new HashMap<>();
        private long receivedAt;
        private double length = -1;

        private ClientCircuit(RopeCircuitSyncPayload state, long now) {
            this.state = state;
            this.receivedAt = now;
            indexCarriers();
        }

        private void indexCarriers() {
            carriers.clear();
            for (RopeCircuitSyncPayload.CarrierSync c : state.carriers()) carriers.put(c.id(), c);
        }

        private void update(RopeCircuitSyncPayload next, long now) {
            if (!next.nodes().equals(state.nodes())) length = -1;
            double oldPhase = phaseAt(now), oldTravel = travelAt(now), oldOdometer = odometerAt(now);
            state = next;
            indexCarriers();
            receivedAt = now;
            phaseCorrection = 0;
            travelCorrection = 0;
            odometerCorrection = 0;
            double dp = oldPhase - phaseAt(now);
            dp -= Math.round(dp);
            double dt = oldTravel - travelAt(now);
            phaseCorrection = Math.abs(dp) < 0.05 ? dp : 0;
            travelCorrection = Math.abs(dt) < 4 ? dt : 0;
            double dodo = oldOdometer - odometerAt(now);
            odometerCorrection = Math.abs(dodo) < 0.05 ? dodo : 0;
        }

        public double odometerAt(double time) {
            return state.odometer() + Math.abs(state.phaseDelta()) * (time - receivedAt) + odometerCorrection * fade(time);
        }

        public double carrierU(UUID carrier, double time) {
            RopeCircuitSyncPayload.CarrierSync c = carriers.get(carrier);
            if (c == null) return Double.NaN;
            double u = RopeCircuit.glided(c.from(), c.shift(), c.slip(), odometerAt(time) - state.glideStart(), state.glideLength());
            return u - Math.floor(u);
        }

        private double fade(double time) {
            return Math.max(0, 1 - (time - receivedAt) / CORRECTION_TICKS);
        }

        public double phaseAt(double time) {
            double p = state.phase() + state.phaseDelta() * (time - receivedAt) + phaseCorrection * fade(time);
            return p - Math.floor(p);
        }

        public double travelAt(double time) {
            return state.travel() + state.speed() * (time - receivedAt) + travelCorrection * fade(time);
        }

        public float speed() {
            return state.speed();
        }

        public boolean jammed() {
            return state.jammed();
        }

        public List<BlockPos> nodes() {
            return state.nodes();
        }

        public int carrierCount() {
            int count = 0;
            for (RopeCircuitSyncPayload.CarrierSync c : carriers.values()) if (!c.reserved()) count++;
            return count;
        }

        public double length(Level level) {
            if (length >= 0 || state.nodes().isEmpty()) return Math.max(length, 0);
            List<RopeNode> nodes = RopewaySavedData.collectLoop(level, state.nodes().getFirst());
            RopePath path = nodes == null ? null : RopePath.build(nodes);
            length = path == null || !path.isValid() ? 0 : path.cycle();
            return length;
        }
    }

    public static void tick() {
        if (Minecraft.getInstance().isPaused()) return;
        ticks++;
    }

    public static double renderTime(float partialTicks) {
        return ticks - 2 + partialTicks;
    }

    public static void handle(RopeCircuitSyncPayload payload) {
        ClientLevel current = Minecraft.getInstance().level;
        if (current == null) return;
        checkLevel(current);
        long now = ticks;
        ClientCircuit circuit = CIRCUITS.get(payload.id());
        if (circuit == null) CIRCUITS.put(payload.id(), new ClientCircuit(payload, now));
        else {
            for (BlockPos pos : circuit.state.nodes()) BY_NODE.remove(pos, payload.id());
            circuit.update(payload, now);
        }
        for (BlockPos pos : payload.nodes()) BY_NODE.put(pos, payload.id());
        CIRCUITS.entrySet().removeIf(e -> {
            boolean expired = now - e.getValue().receivedAt > EXPIRY;
            if (expired) for (BlockPos pos : e.getValue().state.nodes()) BY_NODE.remove(pos, e.getKey());
            return expired;
        });
    }

    public static void handle(RopeCircuitPathPayload payload) {
        ClientLevel current = Minecraft.getInstance().level;
        if (current == null) return;
        checkLevel(current);
        PATHS.put(payload.id(), new CircuitPath(payload.nodes(), RopePath.build(payload.nodes()), payload.ropeSize()));
    }

    public static final class ClientRail {
        private final RopePath path;
        private final List<BlockPos> nodes;
        private final List<Double> nodeS;
        private final Map<UUID, RailSyncPayload.CabinSync> cabins = new HashMap<>();
        private final Map<UUID, Double> corrections = new HashMap<>();
        private long receivedAt;

        private ClientRail(RopePath path, List<BlockPos> nodes, List<Double> nodeS) {
            this.path = path;
            this.nodes = nodes;
            this.nodeS = nodeS;
        }

        public List<BlockPos> nodes() {
            return nodes;
        }

        public List<Double> nodeS() {
            return nodeS;
        }

        public RopePath path() {
            return path;
        }

        private double sOf(UUID carrier, long now) {
            RailSyncPayload.CabinSync cabin = cabins.get(carrier);
            if (cabin == null) return Double.NaN;
            long age = now - receivedAt;
            double fade = Math.max(0, 1 - age / (double) RAIL_CORRECTION_TICKS);
            double s = cabin.s() + cabin.v() * Math.min(age, RAIL_COAST_TICKS) + corrections.getOrDefault(carrier, 0d) * fade;
            return s > path.length() ? Double.NaN : Math.max(0, s);
        }

        private void update(RailSyncPayload next, long now) {
            Map<UUID, Double> before = new HashMap<>();
            for (RailSyncPayload.CabinSync cabin : next.cabins()) before.put(cabin.id(), sOf(cabin.id(), now));
            cabins.clear();
            corrections.clear();
            receivedAt = now;
            for (RailSyncPayload.CabinSync cabin : next.cabins()) {
                cabins.put(cabin.id(), cabin);
                double error = before.get(cabin.id()) - cabin.s();
                if (Math.abs(error) < 2) corrections.put(cabin.id(), error);
            }
        }
    }

    public static void handle(RailPathPayload payload) {
        ClientLevel current = Minecraft.getInstance().level;
        if (current == null) return;
        checkLevel(current);
        ClientRail old = RAILS.remove(payload.id());
        if (payload.points().size() < 2) return;
        ClientRail rail = new ClientRail(RopePath.open(payload.points()), payload.nodes(), payload.nodeS());
        if (old != null) {
            rail.cabins.putAll(old.cabins);
            rail.receivedAt = old.receivedAt;
        }
        RAILS.put(payload.id(), rail);
    }

    public static void handle(RailSyncPayload payload) {
        ClientRail rail = RAILS.get(payload.id());
        if (rail != null) rail.update(payload, ticks);
    }

    public static Collection<ClientRail> rails() {
        ClientLevel current = Minecraft.getInstance().level;
        if (current == null) return List.of();
        checkLevel(current);
        return RAILS.values();
    }

    @Nullable
    public static RopePath railPath(UUID id) {
        ClientRail rail = RAILS.get(id);
        return rail == null ? null : rail.path;
    }

    public static double railS(UUID id, UUID carrier) {
        ClientRail rail = RAILS.get(id);
        return rail == null ? Double.NaN : rail.sOf(carrier, ticks);
    }

    public static void forEachPath(BiConsumer<ClientCircuit, CircuitPath> action) {
        PATHS.forEach((id, path) -> {
            ClientCircuit circuit = circuit(id);
            if (circuit != null) action.accept(circuit, path);
        });
    }

    public static boolean isOn(UUID line, UUID carrier) {
        return !Double.isNaN(railS(line, carrier)) || !Double.isNaN(carrierU(line, carrier, Double.NaN));
    }

    public static double carrierU(UUID circuitId, UUID carrier, double fallback) {
        ClientCircuit circuit = circuit(circuitId);
        if (circuit == null) return fallback;
        double u = circuit.carrierU(carrier, ticks);
        return Double.isNaN(u) ? fallback : u;
    }

    public static double phaseOf(UUID id) {
        ClientCircuit circuit = circuit(id);
        return circuit == null ? Double.NaN : circuit.phaseAt(ticks);
    }

    public static List<ClientCircuit> circuits() {
        ClientLevel current = Minecraft.getInstance().level;
        if (current == null) return List.of();
        checkLevel(current);
        List<ClientCircuit> list = new ArrayList<>();
        for (ClientCircuit circuit : List.copyOf(CIRCUITS.values())) if (valid(circuit) != null) list.add(circuit);
        return list;
    }

    @Nullable
    public static ClientCircuit circuit(UUID id) {
        return valid(CIRCUITS.get(id));
    }

    @Nullable
    public static ClientCircuit circuitAt(@Nullable Level level, BlockPos pos) {
        if (level == null || level != Minecraft.getInstance().level) return null;
        UUID id = BY_NODE.get(pos);
        return id == null ? null : circuit(id);
    }

    @Nullable
    private static ClientCircuit valid(@Nullable ClientCircuit circuit) {
        ClientLevel current = Minecraft.getInstance().level;
        if (circuit == null || current == null) return null;
        checkLevel(current);
        if (!CIRCUITS.containsValue(circuit)) return null;
        return ticks - circuit.receivedAt > EXPIRY ? null : circuit;
    }

    private static void checkLevel(ClientLevel current) {
        if (current == level) return;
        level = current;
        CIRCUITS.clear();
        BY_NODE.clear();
        PATHS.clear();
        RAILS.clear();
    }
}
