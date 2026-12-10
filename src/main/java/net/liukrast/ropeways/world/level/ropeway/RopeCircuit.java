package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.Ropeways;
import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.network.protocol.RopeCircuitSyncPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class RopeCircuit {

    private final UUID id;
    private List<RopeNode> nodes;
    private RopePath path;
    private double phase;
    private double lastDelta;
    private double travel;
    private boolean syncNeeded = true;
    private float speed;
    private boolean jammed;
    private float power;
    private final Map<BlockPos, Driver> drivers = new HashMap<>();
    private final Map<BlockPos, Long> generators = new HashMap<>();
    @Nullable private UUID linkedTo;
    private final Map<UUID, Carrier> carriers = new LinkedHashMap<>();
    private final Set<UUID> subLevelCarriers = new HashSet<>();
    private final Set<UUID> reservedCarriers = new HashSet<>();
    private final Map<UUID, Parked> parked = new LinkedHashMap<>();
    private double odometer;
    private double glideStart;
    private double glideLength;

    public record Carrier(double from, double shift, double halfLength) {
        public double u(double progress) {
            return from + shift * progress;
        }
    }

    public record Parked(CompoundTag entity, Vec3 offset) {}

    private static final class Driver {
        float ropeSpeed;
        float power;
        long lastTick;

        Driver(float ropeSpeed, float power, long lastTick) {
            this.ropeSpeed = ropeSpeed;
            this.power = power;
            this.lastTick = lastTick;
        }

        boolean live(long gameTime) {
            return gameTime - lastTick <= 1;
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
    public boolean jammed() { return jammed; }
    public Map<UUID, Carrier> carriers() { return Collections.unmodifiableMap(carriers); }
    @Nullable public UUID linkedTo() { return linkedTo; }
    public void setLinkedTo(@Nullable UUID linkedTo) { this.linkedTo = linkedTo; }

    public boolean contains(BlockPos pos) {
        for (RopeNode node : nodes) if (node.pos().equals(pos)) return true;
        return false;
    }

    public void drive(BlockPos pos, long gameTime, float ropeSpeed, float power) {
        Driver driver = drivers.get(pos);
        if (driver == null) drivers.put(pos, new Driver(ropeSpeed, power, gameTime));
        else {
            driver.ropeSpeed = ropeSpeed;
            driver.power = power;
            driver.lastTick = gameTime;
        }
    }

    public void release(BlockPos pos) {
        drivers.remove(pos);
    }

    public boolean isDriver(BlockPos pos) {
        return drivers.containsKey(pos);
    }

    public void generate(BlockPos pos, long gameTime) {
        generators.put(pos, gameTime);
    }

    public float powerPerGenerator() {
        return generators.isEmpty() ? 0 : power / generators.size();
    }

    void tick(long gameTime, @Nullable RopeCircuit master) {
        float oldSpeed = speed;
        boolean oldJammed = jammed;
        generators.values().removeIf(tick -> gameTime - tick > 1);
        drivers.keySet().removeIf(pos -> !contains(pos));
        if (master != null) {
            speed = (float) (master.lastDelta * path.cycle());
            lastDelta = master.lastDelta;
            jammed = master.jammed;
            power = 0;
        } else {
            resolveDrivers(gameTime);
            lastDelta = path.cycle() > 0 ? speed / path.cycle() : 0;
        }
        phase = frac(phase + lastDelta);
        odometer += Math.abs(lastDelta);
        travel += speed;
        if (oldSpeed != speed || oldJammed != jammed) syncNeeded = true;
    }

    private void resolveDrivers(long gameTime) {
        jammed = false;
        power = 0;
        if (drivers.isEmpty()) {
            speed = 0;
            return;
        }
        float common = Float.NaN;
        for (Driver driver : drivers.values()) {
            if (Float.isNaN(common)) common = driver.ropeSpeed;
            else if (Math.abs(driver.ropeSpeed - common) > RopewaysConfig.speedTolerance() * Math.max(Math.abs(common), 1e-3f)) jammed = true;
            if (driver.live(gameTime)) power += driver.power;
        }
        if (jammed) {
            speed = 0;
            power = 0;
            return;
        }
        speed = common;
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
        carriers.forEach((uuid, c) -> list.add(new RopeCircuitSyncPayload.CarrierSync(uuid, c.from(), c.shift(), reservedCarriers.contains(uuid))));
        return new RopeCircuitSyncPayload(id, positions, phase, lastDelta, travel, speed, jammed, gameTime,
                odometer, glideStart, glideLength, list);
    }

    public double sOf(double u) {
        return frac(phase + u) * path.cycle();
    }

    public double sOf(Carrier carrier) {
        return sOf(uOf(carrier));
    }

    public double sOf(Carrier carrier, double partialTicks) {
        return frac(phase + lastDelta * partialTicks + uOf(carrier)) * path.cycle();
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
            if (gap(u, uOf(other)) * path.cycle() * spacingFactor() < radius + other.halfLength() + RopewaysConfig.carrierSpacing())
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

    public boolean hasRoomFor(double halfLength) {
        double largest = halfLength;
        for (Carrier other : carriers.values()) largest = Math.max(largest, other.halfLength());
        return fitsEvenly(path, carriers.size() + 1, largest);
    }

    public boolean gliding() {
        return glideLength > 0 && odometer - glideStart < glideLength;
    }

    public int capacity(double halfLength) {
        double largest = halfLength;
        for (Carrier c : carriers.values()) largest = Math.max(largest, c.halfLength());
        return Math.max(1, (int) Math.floor(path.cycle() * spacingFactor() / (2 * largest + RopewaysConfig.carrierSpacing())));
    }

    private static boolean fitsEvenly(RopePath path, int count, double largestHalf) {
        return count < 2 || path.cycle() * spacingFactor(path) / count >= 2 * largestHalf + RopewaysConfig.carrierSpacing();
    }

    private boolean fitsNow(RopePath newPath) {
        List<Carrier> list = new ArrayList<>(carriers.values());
        double factor = spacingFactor(newPath);
        for (int i = 0; i < list.size(); i++)
            for (int j = i + 1; j < list.size(); j++) {
                Carrier a = list.get(i), b = list.get(j);
                if (gap(uOf(a), uOf(b)) * newPath.cycle() * factor < a.halfLength() + b.halfLength() + RopewaysConfig.carrierSpacing())
                    return false;
            }
        return true;
    }

    public void addCarrier(UUID carrier, double u, double halfLength) {
        carriers.put(carrier, new Carrier(u, 0, halfLength));
        syncNeeded = true;
    }

    public void replaceCarrier(UUID from, UUID to) {
        Carrier carrier = carriers.remove(from);
        if (carrier == null) return;
        carriers.put(to, carrier);
        reservedCarriers.remove(from);
        syncNeeded = true;
    }

    public double nextGapCenter(double target) {
        List<Double> us = new ArrayList<>();
        for (Carrier c : carriers.values()) us.add(uOf(c));
        if (us.isEmpty()) return target;
        us.sort(Double::compare);
        double largest = 0;
        for (int i = 0; i < us.size(); i++)
            largest = Math.max(largest, (i + 1 < us.size() ? us.get(i + 1) : us.getFirst() + 1) - us.get(i));
        double best = Double.MAX_VALUE, center = 0;
        for (int i = 0; i < us.size(); i++) {
            double from = us.get(i), to = i + 1 < us.size() ? us.get(i + 1) : us.getFirst() + 1;
            if (to - from < largest / 2) continue;
            double c = frac((from + to) / 2);
            double distance = lastDelta >= 0 ? frac(target - c) : frac(c - target);
            if (distance < best) {
                best = distance;
                center = c;
            }
        }
        return center;
    }

    public boolean passing(Carrier carrier, double s, double window) {
        double cycle = path.cycle();
        double now = sOf(carrier), before = sOf(carrier, -1);
        double d = Math.abs(now - s);
        if (Math.min(d, cycle - d) <= window) return true;
        double moved = now - before;
        if (moved > cycle / 2) moved -= cycle;
        if (moved < -cycle / 2) moved += cycle;
        if (moved >= 0) return frac((s - before) / cycle) * cycle <= moved;
        return frac((before - s) / cycle) * cycle <= -moved;
    }

    public void park(UUID carrier, CompoundTag entity, Vec3 offset) {
        parked.put(carrier, new Parked(entity, offset));
    }

    public Map<UUID, Parked> parked() {
        return parked;
    }

    public boolean isSubLevel(UUID carrier) {
        return subLevelCarriers.contains(carrier);
    }

    public boolean hasSubLevelCarriers() {
        return !subLevelCarriers.isEmpty();
    }

    public void markSubLevel(UUID carrier) {
        subLevelCarriers.add(carrier);
    }

    public boolean isReserved(UUID carrier) {
        return reservedCarriers.contains(carrier);
    }

    public void markReserved(UUID carrier) {
        reservedCarriers.add(carrier);
        syncNeeded = true;
    }

    public void removeCarrier(UUID carrier) {
        carriers.remove(carrier);
        syncNeeded = true;
        subLevelCarriers.remove(carrier);
        reservedCarriers.remove(carrier);
        parked.remove(carrier);
    }

    public boolean removeSubLevelCarriers() {
        if (subLevelCarriers.isEmpty()) return false;
        carriers.keySet().removeAll(subLevelCarriers);
        subLevelCarriers.clear();
        syncNeeded = true;
        return true;
    }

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
        startGlide(shifts, largest / RopewaysConfig.maxSlip());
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

    public boolean accepts(List<RopeNode> newNodes) {
        RopePath newPath = RopePath.build(newNodes);
        return newPath.isValid() && fits(newPath);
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
        ListTag driverList = new ListTag();
        drivers.forEach((pos, driver) -> {
            CompoundTag dt = new CompoundTag();
            dt.putLong("Pos", pos.asLong());
            dt.putFloat("Speed", driver.ropeSpeed);
            driverList.add(dt);
        });
        tag.put("Drivers", driverList);
        ListTag carrierList = new ListTag();
        carriers.forEach((uuid, c) -> {
            CompoundTag ct = new CompoundTag();
            ct.putUUID("Id", uuid);
            ct.putDouble("U", c.from());
            ct.putDouble("Shift", c.shift());
            ct.putDouble("Half", c.halfLength());
            if (subLevelCarriers.contains(uuid)) ct.putBoolean("SubLevel", true);
            if (reservedCarriers.contains(uuid)) ct.putBoolean("Reserved", true);
            carrierList.add(ct);
        });
        tag.put("Carriers", carrierList);
        ListTag parkedList = new ListTag();
        parked.forEach((uuid, p) -> {
            CompoundTag pt = new CompoundTag();
            pt.putUUID("Id", uuid);
            pt.put("Entity", p.entity());
            pt.putDouble("OX", p.offset().x);
            pt.putDouble("OY", p.offset().y);
            pt.putDouble("OZ", p.offset().z);
            parkedList.add(pt);
        });
        tag.put("Parked", parkedList);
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
        for (Tag t : tag.getList("Drivers", Tag.TAG_COMPOUND)) {
            CompoundTag dt = (CompoundTag) t;
            circuit.drivers.put(BlockPos.of(dt.getLong("Pos")), new Driver(dt.getFloat("Speed"), 0, Long.MIN_VALUE / 2));
        }
        for (Tag t : tag.getList("Carriers", Tag.TAG_COMPOUND)) {
            CompoundTag ct = (CompoundTag) t;
            circuit.carriers.put(ct.getUUID("Id"), new Carrier(ct.getDouble("U"), ct.getDouble("Shift"), ct.getDouble("Half")));
            if (ct.getBoolean("SubLevel")) circuit.subLevelCarriers.add(ct.getUUID("Id"));
            if (ct.getBoolean("Reserved")) circuit.reservedCarriers.add(ct.getUUID("Id"));
        }
        for (Tag t : tag.getList("Parked", Tag.TAG_COMPOUND)) {
            CompoundTag pt = (CompoundTag) t;
            circuit.parked.put(pt.getUUID("Id"), new Parked(pt.getCompound("Entity"),
                    new Vec3(pt.getDouble("OX"), pt.getDouble("OY"), pt.getDouble("OZ"))));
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
