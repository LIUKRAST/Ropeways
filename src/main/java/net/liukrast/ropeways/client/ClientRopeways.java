package net.liukrast.ropeways.client;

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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ClientRopeways {
    private static final long EXPIRY = 60;
    private static final double CORRECTION_TICKS = 10;

    private static final Map<UUID, ClientCircuit> CIRCUITS = new HashMap<>();
    private static final Map<BlockPos, UUID> BY_NODE = new HashMap<>();
    @Nullable private static ClientLevel level;
    private static long ticks;

    private ClientRopeways() {}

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
            double p = RopeCircuit.glideProgress(odometerAt(time) - state.glideStart(), state.glideLength());
            double u = c.from() + c.shift() * p;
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
    }
}
