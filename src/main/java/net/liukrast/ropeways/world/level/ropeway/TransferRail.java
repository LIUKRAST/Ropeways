package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.RopewaysConfig;
import net.liukrast.ropeways.network.protocol.RailPathPayload;
import net.liukrast.ropeways.network.protocol.RailSyncPayload;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.entity.CableSwitchBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.RailLinkBehaviour;
import net.liukrast.ropeways.world.level.block.entity.TransferWheelBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public final class TransferRail {
    private static final double CREEP = 0.03;
    private static final double SWITCH_REACH = 2;
    private static final double OCCUPIED_REACH = 0.75;
    private static final double SYNC_RANGE = 320;
    private static final double END_MARGIN = 0.05;
    private static final double WHEEL_TOLERANCE = 0.9;
    private static final int STALL_TICKS = 100;
    private static final int IDLE_SYNC = 20;

    public enum Status {
        NO_RAIL, NOT_ALIGNED, OPEN_END, DOUBLE_CABLE, WRONG_WAY, TOO_CLOSE, READY
    }

    private static final class Cabin {
        final UUID id;
        final double half;
        final boolean subLevel;
        double s;
        double v;
        @Nullable RailLaunch launch;
        @Nullable UUID ghost;
        double slotDistance;
        double pace = -1;

        Cabin(UUID id, double half, boolean subLevel, double s, double v) {
            this.id = id;
            this.half = half;
            this.subLevel = subLevel;
            this.s = s;
            this.v = v;
        }
    }

    private final UUID id;
    private List<BlockPos> nodes;
    private Vec3[] tangents;
    private RailCurve curve;
    private RopePath path;
    private final List<Cabin> cabins = new ArrayList<>();
    private final Map<UUID, UUID> slots = new LinkedHashMap<>();
    private final Map<UUID, RopeCircuit.Parked> parked = new LinkedHashMap<>();
    @Nullable private UUID entryId;
    @Nullable private UUID exitId;
    @Nullable private UUID home;
    @Nullable private UUID opening;

    private final Map<UUID, Double> approaching = new HashMap<>();
    private final Set<UUID> admitted = new HashSet<>();
    private float[] wheelSpeeds;
    @Nullable private RopePath entryPath;
    @Nullable private RopePath exitPath;
    private double clearance = -1;
    private double entryS;
    private double entrySpeed;
    private double exitS;
    private int entryDirection = 1;
    private int exitDirection = 1;
    private double clearS;
    private double mergeS;
    private boolean alongside;
    private boolean known;
    private boolean powered;
    private boolean throttling;
    private int stalled;
    @Nullable private UUID merged;
    private Status status = Status.NOT_ALIGNED;

    TransferRail(UUID id, List<BlockPos> nodes) {
        this.id = id;
        this.nodes = List.copyOf(nodes);
        this.tangents = new Vec3[nodes.size()];
        this.curve = RailCurve.through(plainPoints(), tangents);
        this.path = RopePath.open(curve.points());
        this.wheelSpeeds = new float[nodes.size()];
    }

    public UUID id() { return id; }
    public List<BlockPos> nodes() { return nodes; }
    public RopePath path() { return path; }
    public List<Vec3> points() { return curve.points(); }
    public Map<UUID, RopeCircuit.Parked> parked() { return parked; }
    public Status status() { return status; }
    @Nullable public UUID entryId() { return entryId; }
    @Nullable public UUID exitId() { return exitId; }
    public int slotCount() { return slots.size(); }

    int awayFrom(UUID circuit) {
        if (!circuit.equals(home)) return 0;
        int count = 0;
        for (Cabin cabin : cabins) if (cabin.ghost == null && cabin.launch == null) count++;
        return opening == null ? count : Math.max(0, count - 1);
    }

    double largestAwayFrom(UUID circuit) {
        double largest = 0;
        if (circuit.equals(home)) for (Cabin cabin : cabins) largest = Math.max(largest, cabin.half);
        return largest;
    }

    public boolean follows(List<BlockPos> section) {
        return nodes.equals(section) || nodes.equals(section.reversed());
    }

    public List<UUID> cabins() {
        List<UUID> ids = new ArrayList<>(cabins.size());
        for (Cabin cabin : cabins) ids.add(cabin.id);
        return ids;
    }

    public double sOf(UUID carrier, double partialTicks) {
        for (Cabin cabin : cabins) if (cabin.id.equals(carrier)) return Math.min(path.length(), cabin.s + cabin.v * partialTicks);
        return Double.NaN;
    }

    public double wheelDistance(double s) {
        double best = Double.MAX_VALUE;
        for (int i = 1; i < nodes.size() - 1; i++) best = Math.min(best, Math.abs(curve.nodeS()[i] - s));
        return best;
    }

    private List<Vec3> plainPoints() {
        List<Vec3> points = new ArrayList<>();
        for (BlockPos pos : nodes) points.add(TransferWheelBlockEntity.railPoint(pos));
        return points;
    }

    void prepare(ServerLevel level, RopewaySavedData data) {
        throttling = false;
        boolean loaded = true;
        for (BlockPos pos : nodes) loaded &= RopewayContraptionEntity.canExistAt(level, pos);
        known |= loaded;
        if (!known) return;
        readBlocks(level, data, loaded);
        RopeCircuit entry = data.circuit(entryId), exit = data.circuit(exitId);
        updateGeometry(entry, exit);
        status = check(data, entry, exit);
        if (loaded && status == Status.WRONG_WAY && entry.wantedSpeed() * entryDirection < 0 && exit.wantedSpeed() * exitDirection < 0 && cabins.isEmpty() && slots.isEmpty()) {
            flip();
            readBlocks(level, data, true);
            entry = data.circuit(entryId);
            exit = data.circuit(exitId);
            updateGeometry(entry, exit);
            status = check(data, entry, exit);
        }
        for (BlockPos end : List.of(nodes.getFirst(), nodes.getLast()))
            if (loadedBlockEntity(level, end) instanceof CableSwitchBlockEntity gate) gate.report(status, cabins.size(), end.equals(nodes.getFirst()));
        pruneSlots(data);
        if (status == Status.READY && (powered || alongside && !cabins.isEmpty())) admit(level, data, entry, exit);
        else admitted.clear();
    }

    @Nullable
    private static BlockEntity loadedBlockEntity(ServerLevel level, BlockPos pos) {
        if (CubicChunks.covers(level, pos)) return level.isLoaded(pos) ? level.getBlockEntity(pos) : null;
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockEntity(pos);
    }

    private void flip() {
        nodes = nodes.reversed();
        approaching.clear();
        admitted.clear();
        clearance = -1;
    }

    private void readBlocks(ServerLevel level, RopewaySavedData data, boolean loaded) {
        if (loaded && cabins.isEmpty() && !(loadedBlockEntity(level, nodes.getFirst()) instanceof CableSwitchBlockEntity)
                && loadedBlockEntity(level, nodes.getLast()) instanceof CableSwitchBlockEntity) flip();
        int end = nodes.size() - 1;
        for (int i = 0; i < nodes.size(); i++) {
            if (!RopewayContraptionEntity.canExistAt(level, nodes.get(i))) continue;
            var be = loadedBlockEntity(level, nodes.get(i));
            Vec3 tangent = be == null ? null : RailLinkBehaviour.tangent(be.getBlockState());
            if (tangent != null && !tangent.equals(tangents[i])) {
                tangents[i] = tangent;
                clearance = -1;
            }
            wheelSpeeds[i] = be instanceof TransferWheelBlockEntity wheel ? wheel.railSpeed() : 0;
            if (i == 0) {
                entryId = lineAt(data, be, entryId);
                powered = be instanceof CableSwitchBlockEntity gate && gate.powered();
            } else if (i == end) exitId = lineAt(data, be, exitId);
        }
        home = entryId != null && entryId.equals(exitId) ? entryId : null;
    }

    @Nullable
    private static UUID lineAt(RopewaySavedData data, @Nullable BlockEntity be, @Nullable UUID last) {
        if (!(be instanceof CableSwitchBlockEntity gate)) return null;
        if (gate.line() != null) return gate.line();
        RopeCircuit circuit = data.circuit(last);
        return circuit != null && circuit.path().closest(Vec3.atCenterOf(be.getBlockPos()), SWITCH_REACH) >= 0 ? last : null;
    }

    private Status check(RopewaySavedData data, @Nullable RopeCircuit entry, @Nullable RopeCircuit exit) {
        if (entry == null) return Status.NOT_ALIGNED;
        if (exit == null) return Status.OPEN_END;
        if (data.isDouble(entry) || data.isDouble(exit)) return Status.DOUBLE_CABLE;
        if (!alongside && clearS > mergeS) return Status.TOO_CLOSE;
        if (entry.wantedSpeed() * entryDirection < 0 || exit.wantedSpeed() * exitDirection < 0) return Status.WRONG_WAY;
        return Status.READY;
    }

    private void updateGeometry(@Nullable RopeCircuit entry, @Nullable RopeCircuit exit) {
        double needed = RopewaysConfig.carrierSpacing() + 2 * Math.max(largest(entry), largest(exit));
        RopePath from = entry == null ? null : entry.path(), to = exit == null ? null : exit.path();
        if (from == entryPath && to == exitPath && needed == clearance) return;
        if (from != entryPath) approaching.clear();
        entryPath = from;
        exitPath = to;
        clearance = needed;

        List<Vec3> points = plainPoints();
        Vec3[] directions = tangents.clone();
        if (from != null) {
            entryS = Math.max(0, from.closest(Vec3.atCenterOf(nodes.getFirst()), SWITCH_REACH));
            points.set(0, from.point(entryS));
            directions[0] = from.tangent(entryS);
        }
        int last = points.size() - 1;
        if (to != null) {
            exitS = Math.max(0, to.closest(Vec3.atCenterOf(nodes.getLast()), SWITCH_REACH));
            points.set(last, to.point(exitS));
            directions[last] = to.tangent(exitS);
        }
        RailCurve next = RailCurve.through(points, directions);
        int end = next.points().size() - 1;
        if (from != null) entryDirection = directions[0].dot(next.points().get(1).subtract(next.points().getFirst())) < 0 ? -1 : 1;
        if (to != null) exitDirection = directions[last].dot(next.points().get(end).subtract(next.points().get(end - 1))) < 0 ? -1 : 1;
        if (!next.points().equals(curve.points())) {
            double scale = path.length() > 0 ? next.nodeS()[last] / path.length() : 1;
            curve = next;
            path = RopePath.open(next.points());
            for (Cabin cabin : cabins) cabin.s *= scale;
        }
        measureClearance(from, to, needed);
    }

    private static double largest(@Nullable RopeCircuit circuit) {
        double largest = 0;
        if (circuit != null) for (RopeCircuit.Carrier carrier : circuit.carriers().values()) largest = Math.max(largest, carrier.halfLength());
        return largest;
    }

    private void measureClearance(@Nullable RopePath from, @Nullable RopePath to, double needed) {
        double length = path.length();
        clearS = Double.MAX_VALUE;
        mergeS = -1;
        for (double s = 0; s <= length; s += 0.5) {
            Vec3 point = path.point(s);
            if (clearS == Double.MAX_VALUE && (from == null || from.horizontallyClear(point, needed))) clearS = s;
            if (to == null || to.horizontallyClear(point, needed)) mergeS = s;
        }
        alongside = clearS > mergeS && entryId != null && entryId.equals(exitId);
    }

    private double firstStop() {
        return alongside ? 0 : clearS;
    }

    private double lead(double exitSpeed) {
        return alongside || exitSpeed <= 0 ? 0 : (path.length() - mergeS) / exitSpeed;
    }

    private double exitSpeed(RopeCircuit exit) {
        return Math.abs(exit.wantedSpeed()) * exit.path().factorAt(exitS);
    }

    private double holdPoint(@Nullable RopeCircuit exit) {
        double length = path.length();
        if (exit == null) return length - END_MARGIN;
        double speed = exitSpeed(exit);
        double distance = RailLaunch.holdDistance(speed, lead(speed), RopewaysConfig.transferAcceleration());
        double limit = alongside ? length - END_MARGIN : mergeS;
        double hold = Math.max(length / 2, length - Math.max(distance, END_MARGIN));
        hold = Math.max(hold, length - exit.path().cycle() * exit.path().factorAt(exitS) / 4);
        for (int i = 1; i < nodes.size() - 1; i++) if (curve.nodeS()[i] <= limit) hold = Math.max(hold, curve.nodeS()[i]);
        return Math.min(limit, hold);
    }

    private double stoppedWheel(double from) {
        for (int i = 1; i < wheelSpeeds.length - 1; i++) {
            double at = curve.nodeS()[i];
            if (wheelSpeeds[i] <= 0 && at >= from - 1e-6 && at >= firstStop()) return alongside ? at : Math.min(at, mergeS);
        }
        return Double.MAX_VALUE;
    }

    private double wheelLimit() {
        return alongside ? path.length() - END_MARGIN : mergeS;
    }

    private double slowestWheel(double from) {
        double slowest = Double.MAX_VALUE;
        for (int i = 1; i < wheelSpeeds.length - 1; i++) {
            double at = curve.nodeS()[i];
            if (at > from + END_MARGIN && at <= wheelLimit()) slowest = Math.min(slowest, wheelSpeeds[i]);
        }
        return slowest;
    }

    private boolean heldBack(Cabin cabin) {
        if (cabin.pace < 0) cabin.pace = slowestWheel(cabin.s);
        double needed = cabin.v * cabin.v / (4 * RopewaysConfig.transferAcceleration());
        for (int i = 1; i < wheelSpeeds.length - 1; i++) {
            double at = curve.nodeS()[i];
            if (at < cabin.s - 1e-6 || wheelSpeeds[i] > 0 && (at <= cabin.s + END_MARGIN || at > wheelLimit() || wheelSpeeds[i] >= cabin.pace * WHEEL_TOLERANCE)) continue;
            if (Math.min(at, wheelLimit()) - cabin.s >= needed - 1e-6) return true;
        }
        return false;
    }

    private double gap(Cabin ahead, double half) {
        return ahead.half + half + RopewaysConfig.carrierSpacing();
    }

    private double room(RopeCircuit exit, double half) {
        double stop = Math.min(stoppedWheel(0), holdPoint(exit));
        if (!cabins.isEmpty()) stop = Math.min(stop, cabins.getLast().s - gap(cabins.getLast(), half));
        return stop - firstStop();
    }

    private void admit(ServerLevel level, RopewaySavedData data, RopeCircuit entry, RopeCircuit exit) {
        if (Math.abs(entry.wantedSpeed()) < 1e-6) return;
        UUID next = null;
        double distance = Double.MAX_VALUE;
        for (Map.Entry<UUID, RopeCircuit.Carrier> other : entry.carriers().entrySet()) {
            if (entry.isReserved(other.getKey())) continue;
            double ahead = entry.ahead(other.getValue(), entryS, entryDirection);
            if (ahead < distance) {
                distance = ahead;
                next = other.getKey();
            }
        }
        admitted.removeIf(id -> entry.carrier(id) == null);
        if (next == null || admitted.contains(next) || !data.canTransfer(level, next)) return;
        RopeCircuit.Carrier carrier = Objects.requireNonNull(entry.carrier(next));
        double half = carrier.halfLength(), acceleration = RopewaysConfig.transferAcceleration();
        double rate = Math.max(1, entry.rateOf(carrier)), wanted = Math.abs(entry.wantedSpeed()) * rate;
        double speed = wanted * entry.path().factorAt(entryS);
        double braking = speed * speed / (4 * acceleration);
        double decision = 1 + 2 * wanted + wanted * exitSpeed(exit) / acceleration;
        if (room(exit, half) >= braking) {
            stalled = 0;
            if (distance <= decision) admitted.add(next);
            return;
        }
        if (!alongside || stalled > STALL_TICKS) return;
        boolean launching = !cabins.isEmpty() && cabins.getFirst().launch != null;
        double free = Math.max(0, distance - (launching ? END_MARGIN : decision));
        throttling = free < wanted * wanted / (2 * acceleration) + wanted;
        if (!throttling) return;
        double moving = Math.abs(entry.speed()) * rate, left = Math.max(0, distance - END_MARGIN);
        double slowest = moving - Math.max(acceleration, moving * moving / (2 * left + moving + 1e-9));
        entry.limit(Math.min(left, Math.max(slowest, Math.min(free, Math.sqrt(2 * acceleration * free)))) / rate);
    }

    void tick(ServerLevel level, RopewaySavedData data) {
        if (!known) return;
        RopeCircuit entry = data.circuit(entryId), exit = data.circuit(exitId);
        if (entry != null) entrySpeed = Math.abs(entry.speed()) * entry.path().factorAt(entryS);
        move(level, data, entry, status == Status.READY || status == Status.OPEN_END ? exit : null);
        if (entry != null) divert(level, data, entry, exit);
        for (int i = 1; i < nodes.size() - 1; i++)
            for (Cabin cabin : cabins)
                if (Math.abs(cabin.s - curve.nodeS()[i]) <= OCCUPIED_REACH && loadedBlockEntity(level, nodes.get(i)) instanceof TransferWheelBlockEntity wheel)
                    wheel.occupy();
        boolean moving = false;
        for (Cabin cabin : cabins) moving |= cabin.v != 0;
        if (moving && level.getGameTime() % 2 == 0 || level.getGameTime() % IDLE_SYNC == 0) sync(level);
        if (moving) data.setDirty();
    }

    private void divert(ServerLevel level, RopewaySavedData data, RopeCircuit entry, @Nullable RopeCircuit exit) {
        double cycle = entry.path().cycle();
        Map<UUID, Double> now = new HashMap<>();
        UUID crossed = null;
        double past = 0, moved = 0;
        for (Map.Entry<UUID, RopeCircuit.Carrier> carrier : entry.carriers().entrySet()) {
            if (entry.isReserved(carrier.getKey())) continue;
            double ahead = entry.ahead(carrier.getValue(), entryS, entryDirection);
            now.put(carrier.getKey(), ahead);
            Double before = approaching.get(carrier.getKey());
            if (before == null || ahead <= before + cycle / 2) continue;
            stalled = 0;
            if (admitted.remove(carrier.getKey())) {
                crossed = carrier.getKey();
                past = cycle - ahead;
                moved = before + past;
            }
        }
        approaching.clear();
        approaching.putAll(now);
        if (crossed == null || exit == null || status != Status.READY || !data.canTransfer(level, crossed)) return;

        double factor = entry.path().factorAt(entryS);
        double half = Objects.requireNonNull(entry.carrier(crossed)).halfLength();
        Cabin cabin = new Cabin(crossed, half, entry.isSubLevel(crossed), past * factor, moved * factor);
        approaching.remove(crossed);
        cabin.ghost = UUID.randomUUID();
        cabins.add(cabin);
        data.transfer(level, crossed, id, 0);
        entry.replaceCarrier(crossed, cabin.ghost);
        entry.markReserved(cabin.ghost);
        slots.put(cabin.ghost, entry.id());
        cabin.slotDistance = cycle - past;
        sync(level);
        data.setDirty();
    }

    private void move(ServerLevel level, RopewaySavedData data, @Nullable RopeCircuit entry, @Nullable RopeCircuit exit) {
        double acceleration = RopewaysConfig.transferAcceleration();
        double length = path.length();
        double hold = holdPoint(exit);
        double aheadS = Double.MAX_VALUE, aheadHalf = 0;
        RopeCircuit.Carrier leaving = exit == null || merged == null ? null : exit.carrier(merged);
        if (leaving != null) {
            aheadS = length + exit.path().cycle() - exit.ahead(leaving, exitS, exitDirection);
            aheadHalf = leaving.halfLength();
            if (aheadS - length > 2 * aheadHalf + 2 * RopewaysConfig.carrierSpacing() + 8) aheadS = Double.MAX_VALUE;
        }
        if (aheadS == Double.MAX_VALUE) merged = null;

        for (int i = 0; i < cabins.size(); i++) {
            Cabin cabin = cabins.get(i);
            if (cabin.ghost != null && followGhost(level, data, entry, cabin)
                    || cabin.launch != null && followSlot(level, data, exit, cabin, i + 1 < cabins.size() ? cabins.get(i + 1) : null)) {
                if (!cabins.contains(cabin)) i--;
                aheadS = cabin.s;
                aheadHalf = cabin.half;
                continue;
            }
            double wheel = stoppedWheel(cabin.s);
            double stop = Math.min(wheel, hold);
            if (aheadS != Double.MAX_VALUE) stop = Math.min(stop, aheadS - aheadHalf - cabin.half - RopewaysConfig.carrierSpacing());
            double free = Math.max(0, stop - cabin.s);
            double stopping = Math.sqrt(4 * acceleration * free);
            if (cabin.v > stopping) stopping = cabin.v - cabin.v * cabin.v / (2 * free + cabin.v);
            double next = Math.min(stopping, Math.max(Math.min(profile(cabin.s, exit), cabin.v + acceleration), cabin.v - 8 * acceleration));
            cabin.v = Math.min(next, free);
            if (cabin.v < 1e-4) cabin.v = 0;
            cabin.s += cabin.v;
            if (i == 0 && exit != null && wheel == Double.MAX_VALUE) launch(data, exit, cabin);
            aheadS = cabin.s;
            aheadHalf = cabin.half;
        }
    }

    private double profile(double s, @Nullable RopeCircuit exit) {
        double[] at = curve.nodeS();
        if (!alongside && s < clearS) return Math.max(CREEP, entrySpeed);
        double before = entrySpeed, after = exit == null ? 0 : exitSpeed(exit), from = alongside ? 0 : clearS, to = path.length();
        for (int i = 1; i < at.length - 1; i++) {
            if (wheelSpeeds[i] <= 0) continue;
            if (at[i] <= s) {
                before = wheelSpeeds[i];
                from = Math.max(from, at[i]);
            } else {
                after = wheelSpeeds[i];
                to = at[i];
                break;
            }
        }
        double t = to - from < 1e-6 ? 1 : Math.clamp((s - from) / (to - from), 0, 1);
        return Math.max(CREEP, Math.sqrt(before * before + (after * after - before * before) * t));
    }

    private boolean followGhost(ServerLevel level, RopewaySavedData data, @Nullable RopeCircuit entry, Cabin cabin) {
        RopeCircuit.Carrier ghost = entry == null ? null : entry.carrier(cabin.ghost);
        if (ghost == null || cabin.s >= Math.min(clearS, clearance)) {
            cabin.ghost = null;
            return false;
        }
        double cycle = entry.path().cycle(), distance = entry.ahead(ghost, entryS, entryDirection), step = cabin.slotDistance - distance;
        step -= Math.rint(step / cycle) * cycle;
        cabin.slotDistance = distance;
        if (alongside && step > -1e-6) return false;
        cabin.v = step * entry.path().factorAt(entryS);
        cabin.s += cabin.v;
        if (cabin.s < 0) settle(level, data, entry, cabin, cabin.ghost);
        return true;
    }

    private boolean followSlot(ServerLevel level, RopewaySavedData data, @Nullable RopeCircuit exit, Cabin cabin, @Nullable Cabin behind) {
        RailLaunch launch = Objects.requireNonNull(cabin.launch);
        RopeCircuit.Carrier slot = exit == null ? null : exit.carrier(launch.slot());
        if (slot == null || heldBack(cabin)) {
            cabin.launch = null;
            return false;
        }
        double distance = exit.ahead(slot, exitS, exitDirection);
        if (distance > cabin.slotDistance + exit.path().cycle() / 2) {
            settle(level, data, exit, cabin, launch.slot());
            cabin.s = path.length();
            merged = cabin.id;
            return true;
        }
        cabin.slotDistance = distance;
        double next = Math.clamp(path.length() - launch.remaining(distance), behind == null ? 0 : Math.min(cabin.s, behind.s + gap(behind, cabin.half)), path.length());
        cabin.v = next - cabin.s;
        cabin.s = next;
        return true;
    }

    private void settle(ServerLevel level, RopewaySavedData data, RopeCircuit exit, Cabin cabin, UUID slot) {
        exit.take(slot, cabin.id, cabin.half, cabin.subLevel);
        slots.remove(slot);
        cabins.remove(cabin);
        data.transfer(level, cabin.id, exit.id(), exit.uOf(Objects.requireNonNull(exit.carrier(cabin.id))));
        sync(level);
        data.setDirty();
    }

    private void launch(RopewaySavedData data, RopeCircuit exit, Cabin cabin) {
        double cableSpeed = Math.abs(exit.wantedSpeed()), speed = exitSpeed(exit), acceleration = RopewaysConfig.transferAcceleration();
        if (cableSpeed <= 1e-6 || speed <= 1e-6 || cabin.ghost != null) return;
        if (slowestWheel(cabin.s) < WHEEL_TOLERANCE * (cabin.v < acceleration ? speed : cabin.v)) return;
        double remaining = path.length() - cabin.s, lead = lead(speed), soonest;
        if (cabin.v < acceleration) {
            if (throttling) stalled++;
            soonest = cableSpeed * 2 * remaining / speed + cableSpeed + 0.01;
        } else {
            double rolling = remaining - RailLaunch.holdDistance(speed, lead, acceleration), spare = rolling / cabin.v - cabin.v / (2 * acceleration);
            if (rolling < 0 || spare < 0 || Math.abs(exit.speed()) < cableSpeed / 2) return;
            soonest = cableSpeed * (lead + speed / acceleration + spare);
        }
        if (soonest >= exit.path().cycle()) return;
        if (opening == null && !exit.hasRoomFor(cabin.half, exit.id().equals(home) ? 0 : exit.away())) return;
        RopeCircuit.Place place = exit.findPlace(opening, cabin.half, exitS, exitDirection, soonest);
        if (place == null) {
            if (opening == null) open(exit, exit.widestPlace(cabin.half, exitS, exitDirection, soonest));
            return;
        }
        double rolling = cabin.v < acceleration ? cabin.v : cabin.v / exit.rateOf(place.carrier()) * cableSpeed / Math.abs(exit.speed());
        RailLaunch plan = RailLaunch.plan(opening == null ? UUID.randomUUID() : opening, place.distance(), remaining, rolling, cableSpeed, speed, lead, acceleration);
        if (plan == null) return;
        opening = plan.slot();
        open(exit, place);
        opening = null;
        cabin.launch = plan;
        cabin.pace = slowestWheel(cabin.s);
        cabin.slotDistance = place.distance();
        data.setDirty();
    }

    private void open(RopeCircuit exit, RopeCircuit.Place place) {
        if (opening == null) opening = UUID.randomUUID();
        exit.place(opening, place);
        slots.put(opening, exit.id());
    }

    private void pruneSlots(RopewaySavedData data) {
        if (cabins.isEmpty() || cabins.getFirst().launch != null || exitId == null || !exitId.equals(slots.get(opening))) opening = null;
        Set<UUID> used = new HashSet<>();
        if (opening != null) used.add(opening);
        for (Cabin cabin : cabins) {
            if (cabin.ghost != null) used.add(cabin.ghost);
            if (cabin.launch != null) used.add(cabin.launch.slot());
        }
        for (Iterator<Map.Entry<UUID, UUID>> iterator = slots.entrySet().iterator(); iterator.hasNext(); ) {
            Map.Entry<UUID, UUID> slot = iterator.next();
            RopeCircuit holder = data.circuit(slot.getValue());
            if (holder != null && holder.carrier(slot.getKey()) != null && used.contains(slot.getKey())) continue;
            iterator.remove();
            if (holder == null || holder.carrier(slot.getKey()) == null) continue;
            holder.removeCarrier(slot.getKey());
            holder.markUneven();
            data.setDirty();
        }
    }

    boolean removeCabin(RopewaySavedData data, UUID carrier) {
        if (!cabins.removeIf(cabin -> cabin.id.equals(carrier))) return false;
        parked.remove(carrier);
        pruneSlots(data);
        data.setDirty();
        return true;
    }

    void dissolve(RopewaySavedData data) {
        cabins.clear();
        pruneSlots(data);
    }

    void dropSubLevels(RopewaySavedData data) {
        for (Cabin cabin : List.copyOf(cabins)) if (cabin.subLevel) removeCabin(data, cabin.id);
    }

    RailSyncPayload payload() {
        List<RailSyncPayload.CabinSync> list = new ArrayList<>();
        for (Cabin cabin : cabins) list.add(new RailSyncPayload.CabinSync(cabin.id, cabin.s, cabin.v));
        return new RailSyncPayload(id, list);
    }

    RailPathPayload pathPayload() {
        return new RailPathPayload(id, nodes, Arrays.stream(curve.nodeS()).boxed().toList(), curve.points());
    }

    private void sync(ServerLevel level) {
        Vec3 center = path.point(path.length() / 2);
        RailSyncPayload payload = null;
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(center) > SYNC_RANGE * SYNC_RANGE) continue;
            if (payload == null) payload = payload();
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", id);
        tag.put("Nodes", new LongArrayTag(nodes.stream().mapToLong(BlockPos::asLong).toArray()));
        tag.putIntArray("Heights", nodes.stream().mapToInt(BlockPos::getY).toArray());
        if (home != null) tag.putUUID("Home", home);
        if (opening != null) tag.putUUID("Opening", opening);
        if (known) {
            if (entryId != null) tag.putUUID("Entry", entryId);
            if (exitId != null) tag.putUUID("Exit", exitId);
            tag.putBoolean("Powered", powered);
            ListTag speeds = new ListTag();
            for (float speed : wheelSpeeds) speeds.add(FloatTag.valueOf(speed));
            tag.put("WheelSpeeds", speeds);
            ListTag directions = new ListTag();
            for (Vec3 tangent : tangents) directions.add(tangent == null ? new ListTag() : vec(tangent));
            tag.put("Tangents", directions);
        }
        ListTag points = new ListTag();
        for (Vec3 point : curve.points()) points.add(vec(point));
        tag.put("Points", points);
        ListTag stops = new ListTag();
        for (double s : curve.nodeS()) stops.add(DoubleTag.valueOf(s));
        tag.put("NodeS", stops);
        ListTag slotList = new ListTag();
        slots.forEach((slot, circuit) -> {
            CompoundTag st = new CompoundTag();
            st.putUUID("Id", slot);
            st.putUUID("Circuit", circuit);
            slotList.add(st);
        });
        tag.put("CableSlots", slotList);
        ListTag list = new ListTag();
        for (Cabin cabin : cabins) {
            CompoundTag ct = new CompoundTag();
            ct.putUUID("Id", cabin.id);
            ct.putDouble("S", cabin.s);
            ct.putDouble("V", cabin.v);
            ct.putDouble("Half", cabin.half);
            if (cabin.subLevel) ct.putBoolean("SubLevel", true);
            if (cabin.launch != null) ct.put("Launch", cabin.launch.write());
            if (cabin.ghost != null) ct.putUUID("Ghost", cabin.ghost);
            if (cabin.launch != null || cabin.ghost != null) ct.putDouble("SlotDistance", cabin.slotDistance);
            list.add(ct);
        }
        tag.put("Cabins", list);
        tag.put("Parked", RopeCircuit.writeParked(parked));
        return tag;
    }

    static TransferRail read(CompoundTag tag) {
        List<BlockPos> nodes = new ArrayList<>();
        int[] heights = tag.getIntArray("Heights");
        for (long pos : tag.getLongArray("Nodes")) nodes.add(nodes.size() < heights.length ? BlockPos.of(pos).atY(heights[nodes.size()]) : BlockPos.of(pos));
        TransferRail rail = new TransferRail(tag.getUUID("Id"), nodes);
        List<Vec3> points = new ArrayList<>();
        for (Tag t : tag.getList("Points", Tag.TAG_LIST)) {
            ListTag v = (ListTag) t;
            points.add(new Vec3(v.getDouble(0), v.getDouble(1), v.getDouble(2)));
        }
        ListTag stops = tag.getList("NodeS", Tag.TAG_DOUBLE);
        if (points.size() > 1 && stops.size() == nodes.size()) {
            double[] nodeS = new double[stops.size()];
            for (int i = 0; i < nodeS.length; i++) nodeS[i] = stops.getDouble(i);
            rail.curve = new RailCurve(List.copyOf(points), nodeS);
            rail.path = RopePath.open(rail.curve.points());
        }
        if (tag.hasUUID("SlotCircuit"))
            for (Tag t : tag.getList("Slots", Tag.TAG_INT_ARRAY)) rail.slots.put(NbtUtils.loadUUID(t), tag.getUUID("SlotCircuit"));
        for (Tag t : tag.getList("CableSlots", Tag.TAG_COMPOUND)) rail.slots.put(((CompoundTag) t).getUUID("Id"), ((CompoundTag) t).getUUID("Circuit"));
        if (tag.hasUUID("Home")) rail.home = tag.getUUID("Home");
        if (tag.hasUUID("Opening")) rail.opening = tag.getUUID("Opening");
        ListTag speeds = tag.getList("WheelSpeeds", Tag.TAG_FLOAT), directions = tag.getList("Tangents", Tag.TAG_LIST);
        if (speeds.size() == nodes.size() && directions.size() == nodes.size()) {
            rail.known = true;
            if (tag.hasUUID("Entry")) rail.entryId = tag.getUUID("Entry");
            if (tag.hasUUID("Exit")) rail.exitId = tag.getUUID("Exit");
            rail.powered = tag.getBoolean("Powered");
            for (int i = 0; i < nodes.size(); i++) {
                rail.wheelSpeeds[i] = speeds.getFloat(i);
                ListTag v = (ListTag) directions.get(i);
                if (v.size() == 3) rail.tangents[i] = new Vec3(v.getDouble(0), v.getDouble(1), v.getDouble(2));
            }
        }
        for (Tag t : tag.getList("Cabins", Tag.TAG_COMPOUND)) {
            CompoundTag ct = (CompoundTag) t;
            Cabin cabin = new Cabin(ct.getUUID("Id"), ct.getDouble("Half"), ct.getBoolean("SubLevel"), ct.getDouble("S"), ct.getDouble("V"));
            if (ct.contains("Launch")) cabin.launch = RailLaunch.read(ct.getCompound("Launch"));
            if (ct.hasUUID("Ghost")) cabin.ghost = ct.getUUID("Ghost");
            cabin.slotDistance = ct.getDouble("SlotDistance");
            rail.cabins.add(cabin);
        }
        RopeCircuit.readParked(tag.getList("Parked", Tag.TAG_COMPOUND), rail.parked);
        return rail;
    }

    private static ListTag vec(Vec3 v) {
        ListTag list = new ListTag();
        list.add(DoubleTag.valueOf(v.x));
        list.add(DoubleTag.valueOf(v.y));
        list.add(DoubleTag.valueOf(v.z));
        return list;
    }
}
