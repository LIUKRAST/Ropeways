package net.liukrast.ropeways.world.level.ropeway;

import net.liukrast.ropeways.RopewaysConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

@GameTestHolder("ropeways")
@PrefixGameTestTemplate(false)
public class CableSpacingGameTests {
    private static final double HALF = 1;
    private static final float SPEED = 0.4f;

    private static RopeNode wheel(int x) {
        BlockPos pos = new BlockPos(x, 100, 0);
        return new RopeNode(pos, Vec3.atCenterOf(pos), new Vec3(0, 1, 0), 1.5, 1, true, 8, 0.2);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new GameTestAssertException(message);
    }

    private static double gap(double a, double b) {
        double d = a - b;
        return d - Math.floor(d);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void cableCarsNeverTouchWhenOthersComeAndGo(GameTestHelper helper) {
        for (int length : new int[]{40, 300, 5000})
            for (int direction : new int[]{1, -1})
                for (int seed = 0; seed < 4; seed++) run(length, direction, seed);
        helper.succeed();
    }

    private static void run(int length, int direction, int seed) {
        Random random = new Random(seed);
        List<RopeNode> nodes = List.of(wheel(0), wheel(length));
        RopeCircuit circuit = new RopeCircuit(new UUID(0, seed), nodes);
        circuit.drive(nodes.getFirst().pos(), 0, SPEED * direction, 0);
        double cycle = circuit.path().cycle(), needed = 2 * HALF + RopewaysConfig.carrierSpacing();
        String name = length + " blocks, seed " + seed + ": ";
        int capacity = Math.min(circuit.capacity(HALF), 60);
        List<UUID> waiting = new ArrayList<>();
        for (int i = 0; i < capacity; i++) waiting.add(UUID.randomUUID());
        Map<UUID, Double> last = new HashMap<>(), speeds = new HashMap<>();
        UUID opening = null;
        int joined = 0;
        boolean storing = false;
        for (int tick = 0; tick < 12000; tick++) {
            circuit.tick(tick, null);
            List<Double> places = new ArrayList<>();
            Map<UUID, Double> now = new HashMap<>();
            for (Map.Entry<UUID, RopeCircuit.Carrier> entry : circuit.carriers().entrySet()) {
                if (circuit.isReserved(entry.getKey())) continue;
                double s = circuit.sOf(entry.getValue());
                places.add(s);
                now.put(entry.getKey(), s);
                Double before = last.get(entry.getKey());
                if (before == null) continue;
                double speed = gap(direction * s / cycle, direction * before / cycle) * cycle;
                check(speed < SPEED * 2, name + "cable car went backwards or jumped by " + speed);
                Double old = speeds.put(entry.getKey(), speed);
                check(old == null || Math.abs(speed - old) < 0.06, name + "speed jumped from " + old + " to " + speed);
            }
            speeds.keySet().retainAll(now.keySet());
            last = now;
            places.sort(Double::compare);
            for (int i = 0; i < places.size() && places.size() > 1; i++) {
                double free = gap(places.get((i + 1) % places.size()) / cycle, places.get(i) / cycle) * cycle * circuit.path().spacingFactor();
                check(free > needed - 1e-3, name + "cable cars " + free + " apart at tick " + tick);
            }
            if (tick % 1500 == 0) storing = !storing;
            if (tick % 10 == 0 && random.nextInt(4) == 0) {
                if (storing && !now.isEmpty()) {
                    UUID gone = List.copyOf(now.keySet()).get(random.nextInt(now.size()));
                    circuit.removeCarrier(gone);
                    circuit.markUneven();
                    waiting.add(gone);
                } else if (!waiting.isEmpty()) {
                    RopeCircuit.Place place = circuit.findPlace(opening, HALF, random.nextDouble() * cycle, direction, 5);
                    if (place != null) {
                        if (opening != null) circuit.removeCarrier(opening);
                        opening = null;
                        UUID next = waiting.removeFirst();
                        circuit.place(next, place);
                        circuit.take(next, next, HALF, false);
                        joined++;
                    } else if (opening == null) {
                        check(circuit.hasRoomFor(HALF, 0), name + "no room for a returning cable car");
                        circuit.place(opening = UUID.randomUUID(), circuit.widestPlace(HALF, 0, direction, 5));
                    }
                }
            }
            if (circuit.uneven()) circuit.spreadEvenly(!circuit.gliding());
        }
        check(joined > capacity / 2, name + "only " + joined + " cable cars joined");
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void highWheelsKeepTheirHeightWhenSaved(GameTestHelper helper) {
        for (int y : new int[]{-16000, -2048, -60, 100, 2047, 2048, 4807, 8848}) {
            BlockPos pos = new BlockPos(12110536, y, -3396901);
            CompoundTag tag = new CompoundTag();
            CubicChunks.writePos(tag, "Pos", pos);
            check(CubicChunks.readPos(tag, "Pos").equals(pos), "height " + y + " became " + CubicChunks.readPos(tag, "Pos").getY());
            check(tag.contains("PosHeight") == Math.abs(y) > 2047, "height written for " + y);
            TransferRail rail = new TransferRail(UUID.randomUUID(), List.of(pos, pos.offset(8, 0, 0), pos.offset(16, 0, 0)));
            check(TransferRail.read(rail.write()).nodes().equals(rail.nodes()), "rail moved at height " + y);
            RopeNode a = new RopeNode(pos, Vec3.atCenterOf(pos), new Vec3(0, 1, 0), 1.5, 1, true, 8, 0.2);
            RopeNode b = new RopeNode(pos.offset(64, 0, 0), Vec3.atCenterOf(pos.offset(64, 0, 0)), new Vec3(0, 1, 0), 1.5, 1, true, 8, 0.2);
            RopeCircuit circuit = new RopeCircuit(UUID.randomUUID(), List.of(a, b));
            circuit.drive(pos, 0, SPEED, 0);
            RopeCircuit loaded = RopeCircuit.read(circuit.write());
            loaded.tick(1, null);
            check(loaded.isDriver(pos) && loaded.speed() == SPEED, "cable at height " + y + " stopped after loading");
        }
        CompoundTag old = new CompoundTag();
        old.putLong("Pos", new BlockPos(5, 70, 9).asLong());
        check(CubicChunks.readPos(old, "Pos").equals(new BlockPos(5, 70, 9)), "old saves not read");
        helper.succeed();
    }
}
