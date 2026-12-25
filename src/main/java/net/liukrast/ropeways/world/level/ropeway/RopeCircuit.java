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
    private boolean uneven;
    private int away;
    private double awayHalf;
    private float wantedSpeed;
    private double limit = -1;
    private boolean throttled;
    private int ropeSize = RopeChains.DEFAULT_ROPE_SIZE;

    public record Carrier(double from, double shift, double halfLength, double slip) {
        public Carrier(double from, double shift, double halfLength) {
            this(from, shift, halfLength, 0);
        }
    }

    public record Place(double distance, Carrier carrier) {}

    public record Glide(Map<UUID, double[]> moves, double length) {}

    private record Arrival(double y, Carrier carrier) {}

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
    public int ropeSize() { return ropeSize; }
    public void setRopeSize(int ropeSize) { this.ropeSize = ropeSize; }
    public Map<UUID, Carrier> carriers() { return Collections.unmodifiableMap(carriers); }
    @Nullable public UUID linkedTo() { return linkedTo; }
    public void setLinkedTo(@Nullable UUID linkedTo) { this.linkedTo = linkedTo; }

    public boolean contains(BlockPos pos) {
        for (RopeNode node : nodes) if (node.pos().equals(pos)) return true;
        return false;
    }

    public boolean containsPacked(long pos) {
        for (RopeNode node : nodes) if (node.pos().asLong() == pos) return true;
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
            throttle(oldSpeed);
            lastDelta = path.cycle() > 0 ? speed / path.cycle() : 0;
        }
        phase = frac(phase + lastDelta);
        odometer += Math.abs(lastDelta);
        travel += speed;
        if (oldSpeed != speed || oldJammed != jammed) syncNeeded = true;
    }

    private void throttle(float oldSpeed) {
        wantedSpeed = speed;
        if (limit < 0 && !throttled) return;
        double allowed = Math.abs(oldSpeed) + RopewaysConfig.transferAcceleration();
        if (limit >= 0) allowed = Math.min(allowed, limit);
        if (allowed < 1e-5) allowed = 0;
        limit = -1;
        throttled = allowed < Math.abs(wantedSpeed);
        if (throttled) speed = (float) Math.copySign(allowed, wantedSpeed);
    }

    void limit(double speed) {
        limit = limit < 0 ? speed : Math.min(limit, speed);
    }

    public float wantedSpeed() {
        return wantedSpeed;
    }

    public double ahead(Carrier carrier, double s, int direction) {
        return frac(direction * (s - sOf(carrier)) / path.cycle()) * path.cycle();
    }

    void take(UUID slot, UUID carrier, double halfLength, boolean subLevel) {
        replaceCarrier(slot, carrier);
        carriers.computeIfPresent(carrier, (id, c) -> new Carrier(c.from(), c.shift(), halfLength, c.slip()));
        if (subLevel) subLevelCarriers.add(carrier);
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
        carriers.forEach((uuid, c) -> list.add(new RopeCircuitSyncPayload.CarrierSync(uuid, c.from(), c.shift(), c.slip(), reservedCarriers.contains(uuid))));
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
        return frac(glided(carrier.from(), carrier.shift(), carrier.slip(), odometer - glideStart, glideLength));
    }

    public static double glided(double from, double shift, double slip, double travelled, double length) {
        double t = length <= 0 ? 1 : Math.clamp(travelled / length, 0, 1);
        return from + shift * eased(t) + slip * length * coasted(t);
    }

    private static double eased(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double coasted(double t) {
        return t * (1 - t) * (1 - t);
    }

    private double glideTime() {
        return glideLength <= 0 ? 1 : Math.clamp((odometer - glideStart) / glideLength, 0, 1);
    }

    private double slipOf(Carrier carrier) {
        double t = glideTime();
        return t >= 1 ? 0 : carrier.shift() / glideLength * 6 * t * (1 - t) + carrier.slip() * (1 - t) * (1 - 3 * t);
    }

    double rateOf(Carrier carrier) {
        return 1 + (lastDelta < 0 ? -1 : 1) * slipOf(carrier);
    }

    private static double smallestGap(double now, double shift, double coast, double from) {
        double smallest = now;
        double a = 3 * coast - 6 * shift, b = 6 * shift - 4 * coast, root = b * b - 4 * a * coast;
        double[] times = {1, 1, 1};
        if (Math.abs(a) < 1e-12) {
            if (Math.abs(b) > 1e-12) times[1] = -coast / b;
        } else if (root >= 0) {
            times[1] = (-b - Math.sqrt(root)) / (2 * a);
            times[2] = (-b + Math.sqrt(root)) / (2 * a);
        }
        for (double t : times)
            if (t > from && t <= 1) smallest = Math.min(smallest, now + shift * (eased(t) - eased(from)) + coast * (coasted(t) - coasted(from)));
        return smallest;
    }

    private double needed(Carrier a, Carrier b) {
        return (a.halfLength() + b.halfLength() + RopewaysConfig.carrierSpacing()) / (path.cycle() * spacingFactor());
    }

    boolean glidesClear() {
        List<Carrier> sorted = new ArrayList<>(carriers.values());
        boolean coasting = false;
        for (Carrier carrier : sorted) coasting |= carrier.slip() != 0;
        if (!coasting || !gliding() || sorted.size() < 2) return true;
        sorted.sort(Comparator.comparingDouble(this::uOf));
        for (int i = 0; i < sorted.size(); i++) {
            Carrier a = sorted.get(i), b = sorted.get((i + 1) % sorted.size());
            double now = frac(uOf(b) - uOf(a));
            if (smallestGap(now, b.shift() - a.shift(), (b.slip() - a.slip()) * glideLength, glideTime()) < Math.min(now, needed(a, b)) - 1e-9) return false;
        }
        return true;
    }

    private List<Arrival> arrivals(@Nullable UUID ignored, double s, int direction) {
        List<Arrival> list = new ArrayList<>();
        for (Map.Entry<UUID, Carrier> entry : carriers.entrySet())
            if (!entry.getKey().equals(ignored)) list.add(new Arrival(ahead(entry.getValue(), s, direction) / path.cycle(), entry.getValue()));
        list.sort(Comparator.comparingDouble(Arrival::y));
        return list;
    }

    private double gapAhead(Arrival front, Arrival back, int direction) {
        return smallestGap(back.y() - front.y(), direction * (front.carrier().shift() - back.carrier().shift()),
                direction * (front.carrier().slip() - back.carrier().slip()) * glideLength, glideTime());
    }

    private Place between(Arrival front, Arrival back, double share, double halfLength, double s, int direction) {
        double base = s / path.cycle() - phase, t = glideTime();
        Carrier a = front.carrier(), b = back.carrier();
        double fromA = base - direction * front.y() - a.shift() * eased(t) - a.slip() * glideLength * coasted(t);
        double fromB = base - direction * back.y() - b.shift() * eased(t) - b.slip() * glideLength * coasted(t);
        return new Place((front.y() + (back.y() - front.y()) * share) * path.cycle(),
                new Carrier(fromA + (fromB - fromA) * share, a.shift() + (b.shift() - a.shift()) * share, halfLength, a.slip() + (b.slip() - a.slip()) * share));
    }

    private static List<Arrival> around(List<Arrival> arrivals) {
        List<Arrival> around = new ArrayList<>(arrivals);
        around.addFirst(new Arrival(arrivals.getLast().y() - 1, arrivals.getLast().carrier()));
        around.add(new Arrival(arrivals.getFirst().y() + 1, arrivals.getFirst().carrier()));
        return around;
    }

    @Nullable
    Place findPlace(@Nullable UUID ignored, double halfLength, double s, int direction, double soonest) {
        List<Arrival> arrivals = arrivals(ignored, s, direction);
        Carrier wanted = new Carrier(0, 0, halfLength);
        double from = soonest / path.cycle();
        if (from >= 1) return null;
        if (arrivals.isEmpty()) return new Place(soonest, new Carrier(uAt(path.wrapS(s - direction * soonest)), 0, halfLength));
        List<Arrival> around = around(arrivals);
        for (int i = 0; i + 1 < around.size(); i++) {
            Arrival front = around.get(i), back = around.get(i + 1);
            double width = back.y() - front.y(), smallest = gapAhead(front, back, direction);
            if (back.y() < from || width <= 0 || smallest <= 0) continue;
            double first = Math.max(needed(front.carrier(), wanted) / smallest, (from - front.y()) / width), last = 1 - needed(back.carrier(), wanted) / smallest;
            if (first <= last) return between(front, back, first, halfLength, s, direction);
        }
        return null;
    }

    Place widestPlace(double halfLength, double s, int direction, double soonest) {
        if (carriers.isEmpty()) return new Place(soonest, new Carrier(uAt(path.wrapS(s - direction * soonest)), 0, halfLength));
        List<Arrival> around = around(arrivals(null, s, direction));
        double widest = 0, from = soonest / path.cycle() + 3d / carriers.size();
        for (int i = 0; i + 1 < around.size(); i++) widest = Math.max(widest, around.get(i + 1).y() - around.get(i).y());
        Place best = null;
        for (int i = 0; i + 1 < around.size(); i++) {
            Arrival front = around.get(i), back = around.get(i + 1);
            if (back.y() - front.y() < widest / 2) continue;
            best = between(front, back, 0.5, halfLength, s, direction);
            if ((front.y() + back.y()) / 2 >= from) break;
        }
        return Objects.requireNonNull(best);
    }

    void place(UUID slot, Place place) {
        carriers.put(slot, place.carrier());
        reservedCarriers.add(slot);
        uneven = true;
        syncNeeded = true;
    }

    int away() {
        return away;
    }

    void markUneven() {
        uneven = true;
    }

    boolean uneven() {
        return uneven;
    }

    void setAway(int count, double halfLength) {
        away = count;
        awayHalf = halfLength;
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
        if (!hasRoomFor(radius))
            return Ropeways.CONSTANTS.translatable("assembly.rope_full");
        return null;
    }

    public boolean fits(RopePath newPath) {
        double largest = away > 0 ? awayHalf : 0;
        for (Carrier c : carriers.values()) largest = Math.max(largest, c.halfLength());
        if (carriers.size() + away < 2) return true;
        return fitsEvenly(newPath, carriers.size() + away, largest) && fitsNow(newPath);
    }

    public boolean hasRoomFor(double halfLength) {
        return away > 0 ? hasRoomFor(Math.max(halfLength, awayHalf), away) : hasRoomFor(halfLength, 0);
    }

    boolean hasRoomFor(double halfLength, int others) {
        double largest = halfLength;
        for (Carrier other : carriers.values()) largest = Math.max(largest, other.halfLength());
        return fitsEvenly(path, carriers.size() + others + 1, largest);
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
        subLevelCarriers.remove(from);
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

    @Nullable
    Glide spreadEvenly(boolean force) {
        List<Map.Entry<UUID, Carrier>> current = new ArrayList<>(carriers.entrySet());
        Map<UUID, Double> us = new HashMap<>();
        for (Map.Entry<UUID, Carrier> entry : current) us.put(entry.getKey(), uOf(entry.getValue()));
        current.sort(Comparator.comparingDouble(entry -> us.get(entry.getKey())));
        int n = current.size();
        double[] u = new double[n], d = new double[n], slip = new double[n];
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            u[i] = us.get(current.get(i).getKey());
            slip[i] = slipOf(current.get(i).getValue());
            min = Math.min(min, u[i] - (double) i / n);
            max = Math.max(max, u[i] - (double) i / n);
        }
        double largest = 0;
        boolean coasting = false;
        for (int i = 0; i < n; i++) {
            d[i] = (min + max) / 2 + (double) i / n - u[i];
            largest = Math.max(largest, Math.abs(d[i]));
            coasting |= Math.abs(slip[i]) > 1e-9;
        }
        double length = largest / RopewaysConfig.maxSlip();
        if (uneven && largest > 1e-9) {
            double moved = Math.abs(lastDelta) * path.cycle(), softness = RopewaysConfig.transferAcceleration() * path.cycle(), fastest = 0;
            for (double s : slip) fastest = Math.max(fastest, Math.abs(s));
            length = Math.max(length, Math.max(moved * Math.sqrt(3 * largest / softness), 2 * moved * moved * fastest / softness));
        }
        if (coasting) {
            double smooth = Math.max(length, glideLength - (odometer - glideStart));
            for (int i = 0; i < n && coasting; i++) {
                int k = (i + 1) % n;
                double now = n == 1 ? 1 : frac(u[k] - u[i]);
                coasting = smallestGap(now, d[k] - d[i], (slip[k] - slip[i]) * smooth, 0)
                        >= Math.min(now, needed(current.get(i).getValue(), current.get(k).getValue())) - 1e-9;
            }
            if (coasting) length = smooth;
            else if (!force) return null;
        }
        Map<UUID, double[]> moves = new HashMap<>();
        for (int i = 0; i < n; i++) moves.put(current.get(i).getKey(), new double[]{d[i], coasting ? slip[i] : 0});
        Glide glide = new Glide(moves, length < 1e-6 ? 0 : length);
        follow(glide);
        return glide;
    }

    void follow(Glide glide) {
        double[] still = new double[2];
        carriers.replaceAll((uuid, c) -> {
            double[] move = glide.moves().getOrDefault(uuid, still);
            return new Carrier(uOf(c), move[0], c.halfLength(), move[1]);
        });
        glideStart = odometer;
        glideLength = glide.length();
        uneven = false;
        syncNeeded = true;
    }

    public boolean accepts(List<RopeNode> newNodes) {
        RopePath newPath = RopePath.build(newNodes);
        return newPath.isValid() && fits(newPath);
    }

    public boolean setNodes(List<RopeNode> newNodes) {
        RopePath newPath = RopePath.build(newNodes);
        if (!newPath.isValid() || !fits(newPath)) return false;
        if (newPath == path && newNodes.equals(nodes)) return true;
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
        tag.putInt("RopeSize", ropeSize);
        tag.putDouble("Phase", phase);
        tag.putDouble("Travel", travel);
        tag.putFloat("Speed", speed);
        tag.putDouble("Odometer", odometer);
        tag.putDouble("GlideStart", glideStart);
        tag.putDouble("GlideLength", glideLength);
        if (uneven) tag.putBoolean("Uneven", true);
        if (linkedTo != null) tag.putUUID("LinkedTo", linkedTo);
        ListTag driverList = new ListTag();
        drivers.forEach((pos, driver) -> {
            CompoundTag dt = new CompoundTag();
            CubicChunks.writePos(dt, "Pos", pos);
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
            if (c.slip() != 0) ct.putDouble("Slip", c.slip());
            if (subLevelCarriers.contains(uuid)) ct.putBoolean("SubLevel", true);
            if (reservedCarriers.contains(uuid)) ct.putBoolean("Reserved", true);
            carrierList.add(ct);
        });
        tag.put("Carriers", carrierList);
        tag.put("Parked", writeParked(parked));
        return tag;
    }

    static ListTag writeParked(Map<UUID, Parked> parked) {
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
        return parkedList;
    }

    public static RopeCircuit read(CompoundTag tag) {
        RopeCircuit circuit = new RopeCircuit(tag.getUUID("Id"), readNodes(tag.getList("Nodes", Tag.TAG_COMPOUND)));
        if (tag.contains("RopeSize")) circuit.ropeSize = tag.getInt("RopeSize");
        circuit.phase = tag.getDouble("Phase");
        circuit.travel = tag.getDouble("Travel");
        circuit.speed = tag.getFloat("Speed");
        circuit.odometer = tag.getDouble("Odometer");
        circuit.glideStart = tag.getDouble("GlideStart");
        circuit.glideLength = tag.getDouble("GlideLength");
        circuit.uneven = tag.getBoolean("Uneven");
        if (tag.hasUUID("LinkedTo")) circuit.linkedTo = tag.getUUID("LinkedTo");
        for (Tag t : tag.getList("Drivers", Tag.TAG_COMPOUND)) {
            CompoundTag dt = (CompoundTag) t;
            circuit.drivers.put(CubicChunks.readPos(dt, "Pos"), new Driver(dt.getFloat("Speed"), 0, Long.MIN_VALUE / 2));
        }
        for (Tag t : tag.getList("Carriers", Tag.TAG_COMPOUND)) {
            CompoundTag ct = (CompoundTag) t;
            circuit.carriers.put(ct.getUUID("Id"), new Carrier(ct.getDouble("U"), ct.getDouble("Shift"), ct.getDouble("Half"), ct.getDouble("Slip")));
            if (ct.getBoolean("SubLevel")) circuit.subLevelCarriers.add(ct.getUUID("Id"));
            if (ct.getBoolean("Reserved")) circuit.reservedCarriers.add(ct.getUUID("Id"));
        }
        readParked(tag.getList("Parked", Tag.TAG_COMPOUND), circuit.parked);
        return circuit;
    }

    static void readParked(ListTag list, Map<UUID, Parked> parked) {
        for (Tag t : list) {
            CompoundTag pt = (CompoundTag) t;
            parked.put(pt.getUUID("Id"), new Parked(pt.getCompound("Entity"),
                    new Vec3(pt.getDouble("OX"), pt.getDouble("OY"), pt.getDouble("OZ"))));
        }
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
