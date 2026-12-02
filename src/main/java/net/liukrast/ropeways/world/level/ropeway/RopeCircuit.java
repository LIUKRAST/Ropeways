package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.network.protocol.RopeCircuitSyncPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class RopeCircuit {
    public static final double MARGIN = 1.0;
    /** While regrouping, a carrier moves at most this fraction of the rope speed faster or slower than the rope */
    public static final double MAX_SLIP = 0.25;

    private final UUID id;
    private List<RopeNode> nodes;
    private RopePath path;
    private double phase;
    private double lastDelta;
    private double travel;
    private boolean syncNeeded = true;
    private float speed;
    private float pendingSpeed;
    private long drivenTick = -1;
    @Nullable private UUID linkedTo;
    private final Map<UUID, Carrier> carriers = new LinkedHashMap<>();
    /** Rope travelled in either direction, in cycles: drives the regrouping glide, so it stops with the rope */
    private double odometer;
    private double glideStart;
    /** Length of the current regrouping glide, in cycles of odometer; 0 when none is running */
    private double glideLength;

    /**
     * A carrier sits at {@code from + shift * glide progress}: every carrier of the circuit shares the same progress,
     * so their order never changes and the gaps between them change linearly from the old to the new spacing.
     */
    public record Carrier(double from, double shift, double halfLength) {
        public double u(double progress) {
            return from + shift * progress;
        }
    }

    public RopeCircuit(UUID id, List<RopeNode> nodes) {
        this.id = id;
        this.nodes = List.copyOf(nodes);
        this.path = RopePath.build(this.nodes);
    }

    public UUID id() { return id; }
    public List<RopeNode> nodes() { return nodes; }
    public RopePath path() { return path; }
    public float speed() { return speed; }
    public Map<UUID, Carrier> carriers() { return Collections.unmodifiableMap(carriers); }
    @Nullable public UUID linkedTo() { return linkedTo; }
    public void setLinkedTo(@Nullable UUID linkedTo) { this.linkedTo = linkedTo; }

    public boolean contains(BlockPos pos) {
        for (RopeNode node : nodes) if (node.pos().equals(pos)) return true;
        return false;
    }

    public void drive(long gameTime, float ropeSpeed) {
        if (drivenTick != gameTime || Math.abs(ropeSpeed) > Math.abs(pendingSpeed)) pendingSpeed = ropeSpeed;
        drivenTick = gameTime;
    }

    void tick(long gameTime, @Nullable RopeCircuit master, boolean driversTicking) {
        float oldSpeed = speed;
        if (master != null) {
            speed = (float) (master.lastDelta * path.cycle());
            lastDelta = master.lastDelta;
        } else {
            if (drivenTick == gameTime) speed = pendingSpeed;
            else if (driversTicking) speed = 0;
            lastDelta = path.cycle() > 0 ? speed / path.cycle() : 0;
        }
        phase = frac(phase + lastDelta);
        odometer += Math.abs(lastDelta);
        travel += speed;
        if (oldSpeed != speed) syncNeeded = true;
    }

    boolean consumeSyncNeeded() {
        boolean needed = syncNeeded;
        syncNeeded = false;
        return needed;
    }

    public RopeCircuitSyncPayload syncPayload(long gameTime) {
        List<BlockPos> positions = new ArrayList<>();
        for (RopeNode node : nodes) positions.add(node.pos());
        List<RopeCircuitSyncPayload.CarrierSync> list = new ArrayList<>();
        carriers.forEach((uuid, c) -> list.add(new RopeCircuitSyncPayload.CarrierSync(uuid, c.from(), c.shift())));
        return new RopeCircuitSyncPayload(id, positions, phase, lastDelta, travel, speed, gameTime,
                odometer, glideStart, glideLength, list);
    }

    // ---------------------------------------------------------------- carriers

    public double sOf(double u) {
        return frac(phase + u) * path.cycle();
    }

    public double sOf(Carrier carrier) {
        return sOf(uOf(carrier));
    }

    public double uOf(Carrier carrier) {
        return frac(carrier.u(glideProgress(odometer - glideStart, glideLength)));
    }

    public static double glideProgress(double travelled, double length) {
        if (length <= 0) return 1;
        double p = Math.clamp(travelled / length, 0, 1);
        return p * p * (3 - 2 * p);
    }

    @Nullable
    public Carrier carrier(UUID carrier) {
        return carriers.get(carrier);
    }

    public double uAt(double s) {
        return frac(s / path.cycle() - phase);
    }
    
    @Nullable
    public Component checkPlacement(double u, double radius) {
        for (Carrier other : carriers.values()) {
            if (gap(u, uOf(other)) * path.cycle() * spacingFactor() < radius + other.halfLength() + MARGIN)
                return Ropeways.CONSTANTS.translatable("assembly.too_close");
        }
        double largest = radius;
        for (Carrier other : carriers.values()) largest = Math.max(largest, other.halfLength());
        if (!fitsEvenly(path, carriers.size() + 1, largest))
            return Ropeways.CONSTANTS.translatable("assembly.rope_full");
        return null;
    }

    public boolean fits(RopePath newPath) {
        double largest = 0;
        for (Carrier c : carriers.values()) largest = Math.max(largest, c.halfLength());
        if (carriers.size() < 2) return true;
        return fitsEvenly(newPath, carriers.size(), largest) && fitsNow(newPath);
    }

    private static boolean fitsEvenly(RopePath path, int count, double largestHalf) {
        return count < 2 || path.cycle() * spacingFactor(path) / count >= 2 * largestHalf + MARGIN;
    }

    private boolean fitsNow(RopePath newPath) {
        List<Carrier> list = new ArrayList<>(carriers.values());
        double factor = spacingFactor(newPath);
        for (int i = 0; i < list.size(); i++)
            for (int j = i + 1; j < list.size(); j++) {
                Carrier a = list.get(i), b = list.get(j);
                if (gap(uOf(a), uOf(b)) * newPath.cycle() * factor < a.halfLength() + b.halfLength() + MARGIN)
                    return false;
            }
        return true;
    }

    public void addCarrier(UUID carrier, double u, double halfLength) {
        carriers.put(carrier, new Carrier(u, 0, halfLength));
    }

    public void removeCarrier(UUID carrier) {
        carriers.remove(carrier);
    }

    // ---------------------------------------------------------------- even spacing
    
    public Map<UUID, Double> spreadEvenly() {
        List<Map.Entry<UUID, Double>> current = new ArrayList<>();
        for (Map.Entry<UUID, Carrier> e : carriers.entrySet()) current.add(Map.entry(e.getKey(), uOf(e.getValue())));
        current.sort(Map.Entry.comparingByValue());
        int n = current.size();
        Map<UUID, Double> shifts = new HashMap<>();
        if (n == 0) {
            glideLength = 0;
            return shifts;
        }

        double[] d = new double[n];
        double bestRange = Double.MAX_VALUE, bestCenter = 0;
        int bestStart = 0;
        for (int start = 0; start < n; start++) {
            double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                int k = (start + i) % n;
                double u = current.get(k).getValue() + (k < start ? 1 : 0);
                double dev = u - (double) i / n;
                min = Math.min(min, dev);
                max = Math.max(max, dev);
            }
            if (max - min < bestRange) {
                bestRange = max - min;
                bestCenter = (min + max) / 2;
                bestStart = start;
            }
        }

        double largest = 0;
        for (int i = 0; i < n; i++) {
            int k = (bestStart + i) % n;
            double u = current.get(k).getValue() + (k < bestStart ? 1 : 0);
            d[i] = bestCenter + (double) i / n - u;
            largest = Math.max(largest, Math.abs(d[i]));
            shifts.put(current.get(k).getKey(), d[i]);
        }
        startGlide(shifts, largest / MAX_SLIP);
        return shifts;
    }

    public void follow(Map<UUID, Double> shifts, double length) {
        startGlide(shifts, length);
    }

    private void startGlide(Map<UUID, Double> shifts, double length) {
        carriers.replaceAll((uuid, c) -> new Carrier(uOf(c), shifts.getOrDefault(uuid, 0d), c.halfLength()));
        glideStart = odometer;
        glideLength = length < 1e-6 ? 0 : length;
        syncNeeded = true;
    }

    public double glideLength() {
        return glideLength;
    }

    public boolean setNodes(List<RopeNode> newNodes) {
        RopePath newPath = RopePath.build(newNodes);
        if (!newPath.isValid() || !fits(newPath)) return false;
        this.nodes = List.copyOf(newNodes);
        this.path = newPath;
        syncNeeded = true;
        return true;
    }

    private double spacingFactor() {
        return spacingFactor(path);
    }

    private static double spacingFactor(RopePath path) {
        return path.spacingFactor();
    }

    private static double gap(double a, double b) {
        double d = frac(a - b);
        return Math.min(d, 1 - d);
    }

    private static double frac(double v) {
        return v - Math.floor(v);
    }


    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", id);
        ListTag nodeList = new ListTag();
        for (RopeNode node : nodes) nodeList.add(node.write());
        tag.put("Nodes", nodeList);
        tag.putDouble("Phase", phase);
        tag.putDouble("Travel", travel);
        tag.putFloat("Speed", speed);
        tag.putDouble("Odometer", odometer);
        tag.putDouble("GlideStart", glideStart);
        tag.putDouble("GlideLength", glideLength);
        if (linkedTo != null) tag.putUUID("LinkedTo", linkedTo);
        ListTag carrierList = new ListTag();
        carriers.forEach((uuid, c) -> {
            CompoundTag ct = new CompoundTag();
            ct.putUUID("Id", uuid);
            ct.putDouble("U", c.from());
            ct.putDouble("Shift", c.shift());
            ct.putDouble("Half", c.halfLength());
            carrierList.add(ct);
        });
        tag.put("Carriers", carrierList);
        return tag;
    }

    public static RopeCircuit read(CompoundTag tag) {
        RopeCircuit circuit = new RopeCircuit(tag.getUUID("Id"), readNodes(tag.getList("Nodes", Tag.TAG_COMPOUND)));
        circuit.phase = tag.getDouble("Phase");
        circuit.travel = tag.getDouble("Travel");
        circuit.speed = tag.getFloat("Speed");
        circuit.odometer = tag.getDouble("Odometer");
        circuit.glideStart = tag.getDouble("GlideStart");
        circuit.glideLength = tag.getDouble("GlideLength");
        if (tag.hasUUID("LinkedTo")) circuit.linkedTo = tag.getUUID("LinkedTo");
        for (Tag t : tag.getList("Carriers", Tag.TAG_COMPOUND)) {
            CompoundTag ct = (CompoundTag) t;
            circuit.carriers.put(ct.getUUID("Id"), new Carrier(ct.getDouble("U"), ct.getDouble("Shift"), ct.getDouble("Half")));
        }
        return circuit;
    }

    public static List<RopeNode> readNodes(ListTag list) {
        List<RopeNode> nodes = new ArrayList<>();
        for (Tag t : list) nodes.add(RopeNode.read((CompoundTag) t));
        return nodes;
    }

    public static ListTag writeNodes(List<RopeNode> nodes) {
        ListTag list = new ListTag();
        for (RopeNode node : nodes) list.add(node.write());
        return list;
    }
}
