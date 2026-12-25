package net.liukrast.ropeways.gametest;

import com.mojang.logging.LogUtils;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.HorizontalAxisKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.CableSwitchBlock;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.RailLinkBehaviour;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.liukrast.ropeways.world.level.ropeway.TransferRail;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.liukrast.ropeways.world.level.ropeway.RailConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.RailCurve;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@GameTestHolder("ropeways")
@PrefixGameTestTemplate(false)
public class TransferRailGameTests {
    private static final Logger LOGGER = LogUtils.getLogger();

    static class Site {
        final String name;
        final ServerLevel level;
        final BlockPos origin;
        final List<BlockPos> gates = new ArrayList<>();
        final List<BlockPos> wheels = new ArrayList<>();
        final List<BlockPos> grips = new ArrayList<>();
        final List<UUID> cabins = new ArrayList<>();
        final Map<UUID, Vec3> last = new HashMap<>();
        final Map<UUID, Double> speeds = new HashMap<>();
        final Map<UUID, Boolean> onRail = new HashMap<>();
        RopeCircuit a;
        RopeCircuit b;
        int entered;
        int left;
        double closest = Double.MAX_VALUE;
        double jolt;
        final Map<UUID, Integer> waits = new HashMap<>();
        int longestWait;
        double maxJolt = 0.05;
        long watchedAt;
        String where = "";

        Site(GameTestHelper helper, String name, int index) {
            this.name = name;
            level = helper.getLevel();
            BlockPos base = helper.absolutePos(BlockPos.ZERO);
            origin = new BlockPos(base.getX() + 6000 + 400 * index, 100, base.getZ() + 6000);
            force(true);
        }

        BlockPos at(int x, int y, int z) {
            return origin.offset(x, y, z);
        }

        void force(boolean forced) {
            for (int x = (origin.getX() - 24) >> 4; x <= (origin.getX() + 88) >> 4; x++)
                for (int z = (origin.getZ() - 48) >> 4; z <= (origin.getZ() + 24) >> 4; z++) level.setChunkForced(x, z, forced);
        }

        RopewaySavedData data() {
            return RopewaySavedData.get(level);
        }

        TransferRail rail() {
            return data().railAt(gates.getFirst());
        }

        String unloadState() {
            StringBuilder text = new StringBuilder();
            for (UUID id : cabins) {
                var entity = level.getEntity(id);
                text.append(entity == null ? " gone" : " at " + entity.position().subtract(Vec3.atLowerCornerOf(origin)));
            }
            text.append(", chunks");
            for (int x = (origin.getX() - 24) >> 4; x <= (origin.getX() + 88) >> 4; x++)
                for (int z = (origin.getZ() - 48) >> 4; z <= (origin.getZ() + 24) >> 4; z++)
                    if (level.getChunkSource().getChunkNow(x, z) != null) text.append(" ").append(x * 16 - origin.getX()).append(",").append(z * 16 - origin.getZ());
            return text.toString();
        }

        void loaded() {
            for (BlockPos pos : List.of(at(-8, 0, -40), at(72, 0, 8), at(-8, 0, 8), at(72, 0, -40)))
                check(level.isPositionEntityTicking(pos), "site not loaded");
        }

        void loop(int z) {
            for (int x : new int[]{0, 64})
                level.setBlockAndUpdate(at(x, 0, z), RopewaysBlocks.BULLWHEELS.get(DyeColor.RED).get().defaultBlockState()
                        .setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.Y));
            level.setBlockAndUpdate(at(0, 1, z), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.DOWN));
        }

        RopeCircuit link(int z, int rpm) {
            motor(at(0, 1, z), rpm);
            RopeLinkBehaviour first = RopeLinkBehaviour.get(level, at(0, 0, z)), second = RopeLinkBehaviour.get(level, at(64, 0, z));
            first.linkTo(second, 0);
            second.linkTo(first, 0);
            RopeCircuit circuit = data().tryForm(level, at(0, 0, z));
            check(circuit != null, "circuit did not form");
            return circuit;
        }

        void motor(BlockPos pos, int rpm) {
            ((CreativeMotorBlockEntity) level.getBlockEntity(pos)).generatedSpeed.setValue(rpm);
        }

        void gate(int x, int z) {
            BlockPos pos = at(x, 0, z);
            level.setBlockAndUpdate(pos, RopewaysBlocks.CABLE_SWITCH.get().defaultBlockState().setValue(CableSwitchBlock.AXIS, Direction.Axis.X));
            gates.add(pos);
        }

        void wheel(int x, int z) {
            BlockPos pos = at(x, 0, z);
            level.setBlockAndUpdate(pos, RopewaysBlocks.TRANSFER_WHEEL.get().defaultBlockState()
                    .setValue(HorizontalAxisKineticBlock.HORIZONTAL_AXIS, Direction.Axis.Z));
            level.setBlockAndUpdate(pos.north(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.SOUTH));
            wheels.add(pos);
        }

        void connect(int rpm) {
            for (BlockPos wheel : wheels) motor(wheel.north(), rpm);
            List<BlockPos> chain = new ArrayList<>(wheels);
            chain.addFirst(gates.getFirst());
            chain.addLast(gates.getLast());
            for (int i = 0; i + 1 < chain.size(); i++) RailLinkBehaviour.get(level, chain.get(i)).linkTo(RailLinkBehaviour.get(level, chain.get(i + 1)), 1);
        }

        void redstone(boolean on) {
            level.setBlockAndUpdate(gates.getFirst().above(), (on ? Blocks.REDSTONE_BLOCK : Blocks.AIR).defaultBlockState());
        }

        void cabins(int z, int... xs) {
            for (int x : xs) {
                level.setBlockAndUpdate(at(x, -2, z), Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(at(x, -1, z), RopewaysBlocks.CABLE_GRIPS.get(DyeColor.RED).get().defaultBlockState());
                grips.add(at(x, -1, z));
            }
        }

        void assembled(int count) {
            for (BlockPos grip : grips) if (level.getBlockEntity(grip) instanceof CableGripBlockEntity be) {
                prepareGrip(be);
                be.queueAssembly(null);
            }
            check(a.carriers().size() == count, "assembled " + a.carriers().size() + " of " + count);
            cabins.clear();
            cabins.addAll(a.carriers().keySet());
        }

        void ready() {
            TransferRail rail = rail();
            check(rail != null, "no rail");
            check(rail.status() == TransferRail.Status.READY, "rail " + rail.status());
        }

        void watch() {
            if (level.getGameTime() == watchedAt) return;
            if (level.getGameTime() != watchedAt + 1) {
                last.clear();
                speeds.clear();
            }
            watchedAt = level.getGameTime();
            TransferRail rail = rail();
            check(rail != null, "rail vanished");
            double half = 0;
            for (RopeCircuit circuit : circuits()) for (RopeCircuit.Carrier carrier : circuit.carriers().values()) half = Math.max(half, carrier.halfLength());
            Map<UUID, Vec3> now = new HashMap<>();
            for (UUID id : cabins) {
                boolean rolling = rail.cabins().contains(id);
                int lines = rolling ? 1 : 0;
                for (RopeCircuit circuit : circuits()) if (circuit.carrier(id) != null) lines++;
                check(lines == 1, "cable car on " + lines + " lines");
                Vec3 pos = position(id);
                check(pos != null, "cable car vanished");
                now.put(id, pos);
                Boolean before = onRail.put(id, rolling);
                waits.merge(id, rolling && last.containsKey(id) && last.get(id).distanceTo(pos) < 1e-4 ? 1 : 0, (x, y) -> y == 0 ? 0 : x + y);
                longestWait = Math.max(longestWait, waits.get(id));
                if (before != null && before != rolling) {
                    if (rolling) entered++;
                    else left++;
                }
                Vec3 old = last.get(id);
                if (old == null) continue;
                double speed = pos.distanceTo(old);
                Double oldSpeed = speeds.put(id, speed);
                if (oldSpeed != null && (rolling || before != null && before) && Math.abs(speed - oldSpeed) > jolt) {
                    jolt = Math.abs(speed - oldSpeed);
                    where = (rolling ? "rail" : "cable") + (before != null && before == rolling ? "" : " (changed)") + " at " + rail.sOf(id, 0) + " of " + rail.path().length()
                            + ", x " + (pos.x - origin.getX()) + " z " + (pos.z - origin.getZ()) + ", speed " + oldSpeed + " -> " + speed + ", cables " + a.speed() + (b == null ? "" : " " + b.speed());
                }
            }
            last.clear();
            last.putAll(now);
            for (UUID one : cabins)
                for (UUID two : cabins) if (one.compareTo(two) < 0) closest = Math.min(closest, now.get(one).distanceTo(now.get(two)));
            check(closest >= 2 * half - 0.05, "cable cars overlap: " + closest + " apart, " + 2 * half + " long");
            check(jolt < maxJolt, "cable car jerked by " + jolt + " blocks per tick, " + where);
        }

        List<RopeCircuit> circuits() {
            return b == null ? List.of(a) : List.of(a, b);
        }

        Vec3 position(UUID id) {
            return level.getEntity(id) instanceof RopewayContraptionEntity entity ? entity.position() : null;
        }

        void prepareGrip(CableGripBlockEntity grip) {}

        void noSlots() {
            check(rail().slotCount() == 0, rail().slotCount() + " slots left over");
            for (RopeCircuit circuit : circuits())
                for (UUID id : circuit.carriers().keySet()) check(!circuit.isReserved(id), "reserved slot left on the cable");
        }

        void even(int count) {
            List<Double> places = new ArrayList<>();
            for (Map.Entry<UUID, RopeCircuit.Carrier> entry : a.carriers().entrySet()) if (!a.isReserved(entry.getKey())) places.add(a.uOf(entry.getValue()));
            check(places.size() == count, places.size() + " of " + count + " cable cars on the cable");
            places.sort(Double::compare);
            for (int i = 0; i < count; i++) {
                double gap = i + 1 < count ? places.get(i + 1) - places.get(i) : places.getFirst() + 1 - places.get(i);
                check(Math.abs(gap - 1d / count) < 0.01, "cable cars not evenly spread: " + gap + " instead of " + 1d / count);
            }
        }

        void report() {
            LOGGER.info("[ropeways-test] {}: entered {} left {} longest wait {} closest {} jolt {} {}", name, entered, left, longestWait, closest, jolt, where);
        }

        void close() {
            report();
            data().clear(level, a);
            if (b != null) data().clear(level, b);
            for (BlockPos pos : wheels) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            for (BlockPos pos : gates) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            data().dissolveAt(level, at(0, 0, 0));
            if (b != null) data().dissolveAt(level, at(0, 0, -24));
            force(false);
        }
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new GameTestAssertException(message);
    }

    private static int rpmTowardsEast(Site site, RopeCircuit circuit, int z, int rpm) {
        double s = circuit.path().closest(Vec3.atCenterOf(site.at(32, 0, z)), 3);
        return circuit.path().tangent(s).x * circuit.speed() < 0 ? -rpm : rpm;
    }

    static GameTestSequence start(GameTestHelper helper, Site site, int rpm, int[] cabins, Runnable layout) {
        return helper.startSequence()
                .thenWaitUntil(site::loaded)
                .thenExecute(() -> {
                    site.loop(0);
                    layout.run();
                })
                .thenExecuteAfter(3, () -> site.a = site.link(0, rpm))
                .thenWaitUntil(() -> check(site.a.speed() != 0, "cable not moving"))
                .thenExecute(() -> {
                    int wanted = rpmTowardsEast(site, site.a, -2, rpm);
                    site.motor(site.at(0, 1, 0), wanted);
                    if (cabins.length > 0) site.cabins(-2, cabins);
                })
                .thenWaitUntil(() -> site.assembled(cabins.length))
                .thenExecute(() -> {
                    site.gate(12, -2);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 4000)
    public static void railLeavesAndRejoinsTheSameCable(GameTestHelper helper) {
        Site site = new Site(helper, "same cable", 0);
        start(helper, site, 32, new int[]{16, 24, 32, 40}, () -> {
            for (int x = 22; x <= 42; x += 10) site.wheel(x, -12);
        })
                .thenExecute(() -> {
                    site.gate(52, -2);
                    site.connect(64);
                    site.redstone(true);
                })
                .thenWaitUntil(site::ready)
                .thenExecuteFor(2500, site::watch)
                .thenExecute(() -> {
                    site.report();
                    check(site.longestWait < 200, "waited " + site.longestWait + " ticks for a place on the cable");
                    check(site.entered >= 8 && site.left >= 8, "only " + site.entered + " entered and " + site.left + " left");
                    site.redstone(false);
                })
                .thenWaitUntil(() -> {
                    site.watch();
                    check(site.rail().cabins().isEmpty(), "rail not empty");
                })
                .thenExecute(() -> {
                    site.noSlots();
                    check(site.a.carriers().size() == 4, "cable holds " + site.a.carriers().size());
                    site.close();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 6000)
    public static void stationRailBesideTheCable(GameTestHelper helper) {
        Site site = new Site(helper, "station", 1);
        start(helper, site, 32, new int[]{16, 22, 28, 34, 40}, () -> {
            for (int x = 22; x <= 42; x += 10) site.wheel(x, -2);
        })
                .thenExecute(() -> {
                    site.gate(52, -2);
                    site.connect(32);
                    site.redstone(true);
                })
                .thenWaitUntil(site::ready)
                .thenExecuteFor(800, site::watch)
                .thenExecute(() -> site.motor(site.wheels.get(0).north(), 0))
                .thenExecuteFor(1000, site::watch)
                .thenExecute(() -> {
                    site.report();
                    check(Math.abs(site.a.speed()) < 1e-3, "cable still moving at " + site.a.speed() + " with a full station");
                    site.entered = site.left = 0;
                    site.motor(site.wheels.get(0).north(), 32);
                })
                .thenExecuteFor(1500, site::watch)
                .thenExecute(() -> {
                    site.report();
                    check(site.entered >= 6 && site.left >= 6, "only " + site.entered + " entered and " + site.left + " left");
                    site.motor(site.wheels.get(1).north(), 0);
                })
                .thenExecuteFor(300, site::watch)
                .thenExecute(() -> site.redstone(false))
                .thenExecuteFor(700, site::watch)
                .thenExecute(() -> {
                    site.left = 0;
                    site.motor(site.wheels.get(1).north(), 32);
                })
                .thenExecuteFor(600, site::watch)
                .thenExecute(() -> {
                    site.report();
                    check(site.left >= 2, "station did not empty again");
                    site.close();
                })
                .thenSucceed();
    }

    private static double nodeS(Site site, int wheel) {
        Vec3 at = Vec3.atCenterOf(site.wheels.get(wheel));
        double best = 0;
        for (double s = 0; s <= site.rail().path().length(); s += 0.05)
            if (site.rail().path().point(s).distanceTo(at) < site.rail().path().point(best).distanceTo(at)) best = s;
        return best;
    }

    @GameTest(template = "empty", timeoutTicks = 6000)
    public static void leavingCableCarStopsWithTheWheels(GameTestHelper helper) {
        Site site = new Site(helper, "late stop", 12);
        start(helper, site, 32, new int[]{24}, () -> {
            for (int x = 22; x <= 42; x += 10) site.wheel(x, -12);
        })
                .thenExecute(() -> {
                    site.gate(52, -2);
                    site.connect(256);
                    site.redstone(true);
                })
                .thenWaitUntil(site::ready)
                .thenWaitUntil(() -> {
                    site.watch();
                    check(site.rail().sOf(site.cabins.getFirst(), 0) > nodeS(site, 0) + 0.5, "not past the first wheel");
                })
                .thenExecute(() -> site.motor(site.wheels.get(2).north(), 0))
                .thenExecuteFor(600, site::watch)
                .thenExecute(() -> {
                    site.report();
                    double s = site.rail().sOf(site.cabins.getFirst(), 0);
                    check(Math.abs(s - nodeS(site, 2)) < 0.2, "cable car at " + s + " instead of the stopped wheel at " + nodeS(site, 2));
                    site.noSlots();
                    site.motor(site.wheels.get(2).north(), 256);
                    site.left = 0;
                })
                .thenWaitUntil(() -> {
                    site.watch();
                    check(site.left == 1, "did not leave again");
                })
                .thenExecute(site::close)
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 9000)
    public static void slowWheelsSlowCableCars(GameTestHelper helper) {
        Site site = new Site(helper, "slow", 13);
        double[] fastest = new double[1], before = {Double.NaN};
        start(helper, site, 32, new int[]{24}, () -> {
            for (int x = 22; x <= 42; x += 10) site.wheel(x, -12);
        })
                .thenExecute(() -> {
                    site.gate(52, -2);
                    site.connect(1);
                    site.redstone(true);
                })
                .thenWaitUntil(site::ready)
                .thenWaitUntil(() -> {
                    site.watch();
                    double s = site.rail().sOf(site.cabins.getFirst(), 0);
                    if (s > nodeS(site, 0) && s < nodeS(site, 2) && before[0] < s) fastest[0] = Math.max(fastest[0], s - before[0]);
                    before[0] = s;
                    check(site.left == 1, "still on the rail");
                })
                .thenExecute(() -> {
                    site.report();
                    LOGGER.info("[ropeways-test] slow: fastest {} between the wheels", fastest[0]);
                    check(fastest[0] > 0 && fastest[0] < 0.06, "cable car ran at " + fastest[0] + " with slow wheels");
                    site.close();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 5000)
    public static void stoppedWheelStoresCableCars(GameTestHelper helper) {
        Site site = new Site(helper, "storage", 2);
        start(helper, site, 32, new int[]{16, 24, 32, 40}, () -> {
            for (int x = 22; x <= 42; x += 10) site.wheel(x, -12);
        })
                .thenExecute(() -> {
                    site.gate(52, -2);
                    site.connect(64);
                    site.motor(site.wheels.get(2).north(), 0);
                    site.redstone(true);
                })
                .thenWaitUntil(site::ready)
                .thenExecuteFor(1500, site::watch)
                .thenExecute(() -> {
                    int stored = site.rail().cabins().size();
                    LOGGER.info("[ropeways-test] stored {} cable cars", stored);
                    check(stored >= 3, "stored only " + stored);
                    BlockPos wheel = site.wheels.get(2);
                    check(site.level.getBlockState(wheel).getAnalogOutputSignal(site.level, wheel) == 15, "no comparator signal");
                    CompoundTag saved = site.data().save(new CompoundTag(), site.level.registryAccess());
                    CompoundTag again = RopewaySavedData.load(saved.copy(), site.level.registryAccess()).save(new CompoundTag(), site.level.registryAccess());
                    check(saved.getList("Rails", 10).equals(again.getList("Rails", 10)), "rails change when saved and loaded");
                    site.redstone(false);
                    site.motor(wheel.north(), 64);
                })
                .thenWaitUntil(() -> {
                    site.watch();
                    check(site.rail().cabins().isEmpty(), "rail not empty");
                })
                .thenExecute(() -> {
                    site.noSlots();
                    check(site.a.carriers().size() == 4, "cable holds " + site.a.carriers().size());
                    site.close();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 5000)
    public static void railMovesCableCarsToAnotherCable(GameTestHelper helper) {
        Site site = new Site(helper, "two cables", 3);
        int[] rpm = new int[1];
        start(helper, site, 32, new int[]{16, 24, 32}, () -> {
            site.loop(-24);
            site.wheel(26, -12);
            site.wheel(38, -13);
        })
                .thenExecute(() -> site.b = site.link(-24, 48))
                .thenWaitUntil(() -> check(site.b.speed() != 0, "second cable not moving"))
                .thenExecute(() -> {
                    rpm[0] = rpmTowardsEast(site, site.b, -22, 48);
                    site.motor(site.at(0, 1, -24), rpm[0]);
                    site.gate(52, -23);
                    site.connect(48);
                    site.redstone(true);
                })
                .thenWaitUntil(site::ready)
                .thenWaitUntil(() -> {
                    site.watch();
                    check(site.b.carriers().size() == 3 && site.a.carriers().isEmpty(), site.b.carriers().size() + " moved, " + site.a.carriers().size() + " left");
                })
                .thenExecuteFor(200, site::watch)
                .thenExecute(() -> {
                    site.noSlots();
                    site.close();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 4000)
    public static void brokenRailDisassemblesCableCars(GameTestHelper helper) {
        Site site = new Site(helper, "broken", 4);
        start(helper, site, 32, new int[]{16, 28}, () -> {
            for (int x = 22; x <= 42; x += 10) site.wheel(x, -12);
        })
                .thenExecute(() -> {
                    site.gate(52, -2);
                    site.connect(64);
                    site.motor(site.wheels.get(1).north(), 0);
                    site.redstone(true);
                })
                .thenWaitUntil(site::ready)
                .thenWaitUntil(() -> {
                    site.watch();
                    check(site.rail().cabins().size() == 2, "not stored");
                })
                .thenExecuteAfter(100, () -> site.level.setBlockAndUpdate(site.wheels.get(1), Blocks.AIR.defaultBlockState()))
                .thenExecuteAfter(5, () -> {
                    check(site.a.carriers().isEmpty(), "slots left on the cable: " + site.a.carriers().size());
                    for (UUID id : site.cabins) check(site.level.getEntity(id) == null, "cable car still there");
                    int grips = 0;
                    for (BlockPos pos : BlockPos.betweenClosed(site.at(0, -4, -20), site.at(64, 2, 0)))
                        if (site.level.getBlockState(pos).is(RopewaysBlocks.CABLE_GRIPS.get(DyeColor.RED).get())) grips++;
                    check(grips == 2, grips + " cable cars became blocks again");
                    TransferRail rest = site.data().railAt(site.gates.getFirst());
                    check(rest == null || rest.nodes().size() == 2, "rail still joined");
                    site.close();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 5000)
    public static void storedCableCarsSurviveUnloading(GameTestHelper helper) {
        Site site = new Site(helper, "unload", 5);
        start(helper, site, 32, new int[]{16, 28}, () -> {
            for (int x = 22; x <= 42; x += 10) site.wheel(x, -12);
        })
                .thenExecute(() -> {
                    site.gate(52, -2);
                    site.connect(64);
                    site.motor(site.wheels.get(1).north(), 0);
                    site.redstone(true);
                })
                .thenWaitUntil(site::ready)
                .thenWaitUntil(() -> {
                    site.watch();
                    check(site.rail().cabins().size() == 2, "not stored");
                })
                .thenExecute(() -> site.force(false))
                .thenWaitUntil(() -> check(site.rail().parked().size() == 2, "parked " + site.rail().parked().size() + site.unloadState()))
                .thenExecuteAfter(40, () -> site.force(true))
                .thenWaitUntil(() -> {
                    site.loaded();
                    for (UUID id : site.cabins) check(site.level.getEntity(id) != null, "did not come back");
                })
                .thenExecuteAfter(20, () -> {
                    check(site.rail().parked().isEmpty(), "still parked");
                    site.last.clear();
                    site.speeds.clear();
                    site.redstone(false);
                    site.motor(site.wheels.get(1).north(), 64);
                })
                .thenWaitUntil(() -> {
                    site.watch();
                    check(site.rail().cabins().isEmpty(), "rail not empty");
                })
                .thenExecute(() -> {
                    site.noSlots();
                    site.close();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void railItemConnectsAndIsGivenBack(GameTestHelper helper) {
        BlockPos first = new BlockPos(2, 4, 4), wheel = new BlockPos(10, 5, 8), last = new BlockPos(20, 4, 4);
        helper.setBlock(first, RopewaysBlocks.CABLE_SWITCH.get().defaultBlockState().setValue(CableSwitchBlock.AXIS, Direction.Axis.X));
        helper.setBlock(wheel, RopewaysBlocks.TRANSFER_WHEEL.get().defaultBlockState().setValue(HorizontalAxisKineticBlock.HORIZONTAL_AXIS, Direction.Axis.Z));
        helper.setBlock(last, RopewaysBlocks.CABLE_SWITCH.get().defaultBlockState().setValue(CableSwitchBlock.AXIS, Direction.Axis.X));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = AllBlocks.GANTRY_SHAFT.asStack(64);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        int cost = RailConnectionHandler.cost(first, wheel) + RailConnectionHandler.cost(wheel, last);
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    for (BlockPos pos : List.of(first, wheel, last, wheel)) use(helper, player, pos);
                    check(stack.getCount() == 64 - cost, "used " + (64 - stack.getCount()) + " rails instead of " + cost);
                    TransferRail rail = RopewaySavedData.get(helper.getLevel()).railAt(helper.absolutePos(first));
                    check(rail != null && rail.nodes().size() == 3, "rail not connected");
                    use(helper, player, wheel);
                    check(RailConnectionHandler.selection(stack) == null, "full wheel can be selected");
                })
                .thenExecuteAfter(2, () -> helper.setBlock(wheel, Blocks.AIR))
                .thenExecuteAfter(2, () -> {
                    int dropped = 0;
                    for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(4)))
                        if (item.getItem().is(RailConnectionHandler.item())) dropped += item.getItem().getCount();
                    check(dropped == cost, "gave back " + dropped + " of " + cost);
                })
                .thenSucceed();
    }

    private static void use(GameTestHelper helper, Player player, BlockPos local) {
        BlockPos pos = helper.absolutePos(local);
        RailConnectionHandler.use(helper.getLevel(), player, pos, player.getMainHandItem());
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void railCurvesAreRound(GameTestHelper helper) {
        List<Vec3> nodes = List.of(new Vec3(5, 0, -2), new Vec3(0, 0, -2), new Vec3(-2, 0, 0), new Vec3(0, 0, 2), new Vec3(5, 0, 2));
        Vec3 x = new Vec3(1, 0, 0), z = new Vec3(0, 0, 1);
        for (List<Vec3> order : List.of(nodes, nodes.reversed())) {
            RailCurve curve = RailCurve.through(order, new Vec3[]{x, x, z, x, x});
            for (Vec3 p : curve.points()) {
                double off = p.x >= 0 ? Math.abs(Math.abs(p.z) - 2) : Math.abs(Math.hypot(p.x, p.z) - 2);
                check(off < 1e-3, "rail " + off + " off the circle at " + p);
            }
            check(Math.abs(curve.nodeS()[4] - 10 - 2 * Math.PI) < 0.05, "rail is " + curve.nodeS()[4] + " long");
        }
        RailCurve turn = RailCurve.through(List.of(new Vec3(0, 0, 0), new Vec3(0, 0, 6), new Vec3(8, 0, 6)), new Vec3[]{x, x, x});
        for (Vec3 p : turn.points()) check(p.x >= -1e-3 || Math.abs(Math.hypot(p.x, p.z - 3) - 3) < 1e-2, "half turn not round at " + p);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 4000)
    public static void railConnectedBackwardsFollowsTheCable(GameTestHelper helper) {
        Site site = new Site(helper, "backwards", 6);
        start(helper, site, 32, new int[]{16, 28}, () -> {
            for (int x = 22; x <= 42; x += 10) site.wheel(x, -12);
        })
                .thenExecute(() -> {
                    site.gate(52, -2);
                    for (BlockPos wheel : site.wheels) site.motor(wheel.north(), 64);
                    BlockPos in = site.gates.get(0), out = site.gates.get(1);
                    for (BlockPos[] pair : new BlockPos[][]{{out, site.wheels.get(2)}, {site.wheels.get(0), site.wheels.get(1)}, {in, site.wheels.get(0)}, {site.wheels.get(1), site.wheels.get(2)}}) {
                        RailConnectionHandler.Attempt attempt = RailConnectionHandler.attempt(site.level, pair[0], pair[1]);
                        check(attempt.message() == null, "refused: " + attempt.message());
                        check(RailConnectionHandler.connect(site.level, pair[0], pair[1], 1), "not connected");
                    }
                    check(site.data().rails().stream().filter(rail -> rail.nodes().contains(in) || rail.nodes().contains(out)).count() == 1, "more than one rail");
                    site.redstone(true);
                })
                .thenWaitUntil(site::ready)
                .thenExecuteFor(1000, site::watch)
                .thenExecute(() -> {
                    check(site.rail().nodes().getFirst().equals(site.gates.get(0)), "rail does not follow the cable");
                    check(site.entered >= 2 && site.left >= 2, "only " + site.entered + " entered and " + site.left + " left");
                    site.redstone(false);
                })
                .thenWaitUntil(() -> {
                    site.watch();
                    check(site.rail().cabins().isEmpty(), "rail not empty");
                })
                .thenExecute(() -> {
                    site.close();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void wheelsFacingAcrossTheRailAreRefused(GameTestHelper helper) {
        BlockPos[] row = {new BlockPos(2, 4, 4), new BlockPos(8, 4, 4), new BlockPos(14, 4, 4)};
        for (int i = 0; i < 3; i++)
            helper.setBlock(row[i], RopewaysBlocks.TRANSFER_WHEEL.get().defaultBlockState().setValue(HorizontalAxisKineticBlock.HORIZONTAL_AXIS, i == 1 ? Direction.Axis.X : Direction.Axis.Z));
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    BlockPos a = helper.absolutePos(row[0]), b = helper.absolutePos(row[1]), c = helper.absolutePos(row[2]);
                    RailConnectionHandler.connect(helper.getLevel(), a, b, 0);
                    check("rail.wrong_facing".equals(RailConnectionHandler.attempt(helper.getLevel(), b, c).message()), "sharp turn accepted");
                })
                .thenSucceed();
    }

    private static GameTestSequence storeAndRelease(GameTestHelper helper, Site site, int[] cabins, int stored) {
        return start(helper, site, 32, cabins, () -> {
            for (int x = 22; x <= 42; x += 10) site.wheel(x, -12);
        })
                .thenExecute(() -> {
                    site.gate(52, -2);
                    site.connect(64);
                    site.motor(site.wheels.get(2).north(), 0);
                    site.redstone(true);
                })
                .thenWaitUntil(site::ready)
                .thenWaitUntil(() -> {
                    site.watch();
                    check(site.rail().cabins().size() >= stored, "stored " + site.rail().cabins().size());
                    site.redstone(false);
                })
                .thenWaitUntil(() -> {
                    site.watch();
                    site.even(cabins.length - site.rail().cabins().size());
                    site.noSlots();
                })
                .thenExecuteFor(100, site::watch)
                .thenExecute(() -> site.motor(site.wheels.get(2).north(), 64))
                .thenWaitUntil(() -> {
                    site.watch();
                    site.even(cabins.length);
                    site.noSlots();
                });
    }

    @GameTest(template = "empty", timeoutTicks = 6000)
    public static void cableCarsSpreadAgainWhenOthersAreStored(GameTestHelper helper) {
        Site site = new Site(helper, "spread", 7);
        storeAndRelease(helper, site, new int[]{14, 19, 24, 29, 34, 39}, 3).thenExecute(site::close).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 9000)
    public static void storedCableCarsRejoinACrowdedCable(GameTestHelper helper) {
        Site site = new Site(helper, "crowded", 8);
        int[] cabins = new int[11];
        for (int i = 0; i < cabins.length; i++) cabins[i] = 10 + 4 * i;
        storeAndRelease(helper, site, cabins, 3)
                .thenExecute(() -> {
                    int capacity = site.a.capacity(0);
                    LOGGER.info("[ropeways-test] crowded: {} of {} cable cars", cabins.length, capacity);
                    check(cabins.length * 2 > capacity, "cable not crowded: " + capacity);
                    site.close();
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 6000)
    public static void railWorksInUnloadedChunks(GameTestHelper helper) {
        Site site = new Site(helper, "far away", 9);
        Map<UUID, Double> headings = new HashMap<>();
        start(helper, site, 32, new int[]{16, 24, 32, 40}, () -> {
            for (int x = 22; x <= 42; x += 10) site.wheel(x, -12);
        })
                .thenExecute(() -> {
                    site.gate(52, -2);
                    site.connect(64);
                    site.motor(site.wheels.get(2).north(), 0);
                    site.redstone(true);
                })
                .thenWaitUntil(site::ready)
                .thenExecuteFor(20, site::watch)
                .thenExecute(() -> {
                    check(site.rail().cabins().size() < 3, "stored too early");
                    for (UUID id : site.cabins) headings.put(id, heading(site, id));
                    site.force(false);
                })
                .thenWaitUntil(() -> {
                    for (UUID id : site.cabins) check(site.level.getEntity(id) == null, "still loaded");
                    check(site.rail().cabins().size() >= 3, "stored " + site.rail().cabins().size() + " while unloaded");
                    int parked = site.rail().parked().size() + site.a.parked().size();
                    check(parked == 4, parked + " parked");
                    CompoundTag saved = site.data().save(new CompoundTag(), site.level.registryAccess());
                    CompoundTag again = RopewaySavedData.load(saved.copy(), site.level.registryAccess()).save(new CompoundTag(), site.level.registryAccess());
                    check(saved.getList("Rails", 10).equals(again.getList("Rails", 10)), "rails change when saved and loaded");
                    site.force(true);
                })
                .thenWaitUntil(() -> {
                    site.loaded();
                    for (UUID id : site.cabins) check(site.level.getEntity(id) != null, "did not come back");
                })
                .thenExecuteAfter(20, () -> {
                    site.redstone(false);
                    site.motor(site.wheels.get(2).north(), 64);
                })
                .thenWaitUntil(() -> {
                    site.watch();
                    site.even(4);
                    site.noSlots();
                })
                .thenExecute(() -> {
                    for (UUID id : site.cabins) {
                        double turned = Math.abs(net.minecraft.util.Mth.wrapDegrees(heading(site, id) - headings.get(id)));
                        check(turned < 1, "cable car turned by " + turned);
                    }
                    site.close();
                })
                .thenSucceed();
    }

    private static double heading(Site site, UUID id) {
        return ((RopewayContraptionEntity) site.level.getEntity(id)).getInitialHeading();
    }
}
