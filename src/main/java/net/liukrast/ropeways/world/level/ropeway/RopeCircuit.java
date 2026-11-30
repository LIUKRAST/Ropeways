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

    public record Carrier(double u, double halfLength) {}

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
        return new RopeCircuitSyncPayload(id, positions, phase, lastDelta, travel, speed, gameTime);
    }

    // ---------------------------------------------------------------- carriers

    public double sOf(double u) {
        return frac(phase + u) * path.cycle();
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
            if (gap(u, other.u()) * path.cycle() * spacingFactor() < radius + other.halfLength() + MARGIN)
                return Ropeways.CONSTANTS.translatable("assembly.too_close");
        }
        return null;
    }

    public boolean fits(RopePath newPath) {
        List<Carrier> list = new ArrayList<>(carriers.values());
        double factor = spacingFactor(newPath);
        for (int i = 0; i < list.size(); i++)
            for (int j = i + 1; j < list.size(); j++) {
                Carrier a = list.get(i), b = list.get(j);
                if (gap(a.u(), b.u()) * newPath.cycle() * factor < a.halfLength() + b.halfLength() + MARGIN)
                    return false;
            }
        return true;
    }

    public void addCarrier(UUID carrier, double u, double halfLength) {
        carriers.put(carrier, new Carrier(u, halfLength));
    }

    public void removeCarrier(UUID carrier) {
        carriers.remove(carrier);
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
        if (linkedTo != null) tag.putUUID("LinkedTo", linkedTo);
        ListTag carrierList = new ListTag();
        carriers.forEach((uuid, c) -> {
            CompoundTag ct = new CompoundTag();
            ct.putUUID("Id", uuid);
            ct.putDouble("U", c.u());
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
        if (tag.hasUUID("LinkedTo")) circuit.linkedTo = tag.getUUID("LinkedTo");
        for (Tag t : tag.getList("Carriers", Tag.TAG_COMPOUND)) {
            CompoundTag ct = (CompoundTag) t;
            circuit.carriers.put(ct.getUUID("Id"), new Carrier(ct.getDouble("U"), ct.getDouble("Half")));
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
