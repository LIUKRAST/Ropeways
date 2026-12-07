package net.liukrast.ropeways.gametest;

import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.RopeGripBlock;
import net.liukrast.ropeways.world.level.block.entity.RopeGripBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.liukrast.ropeways.world.level.block.state.properties.BullwheelSize;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopeGripPose;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopePath;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

@GameTestHolder("ropeways")
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = "ropeways")
public class RopewaysGameTests {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int SAMPLES = 6000;
    private static final double MAX_STEP_DEGREES = 6;

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        event.register(RopewaysGameTests.class);
    }

    private record Sweep(double armStep, double jawStep, double alignment, double upright, double headingDeviation) {
        @Override
        public String toString() {
            return String.format("armStep=%.1f deg, jawStep=%.1f deg, worstAlignment=%.4f, worstUpright=%.3f, headingDeviation=%.2f deg",
                    armStep, jawStep, alignment, upright, headingDeviation);
        }
    }

    private static List<RopeNode> loop(Vec3 a, Vec3 b, Vec3 axis, float factor) {
        BullwheelSize size = BullwheelSize.SMALL;
        return List.of(
                new RopeNode(BlockPos.containing(a), a, axis, size.radius, factor, true, 8, size.cornerRadius()),
                new RopeNode(BlockPos.containing(b), b, axis, size.radius, factor, true, 8, size.cornerRadius()));
    }

    private static double angle(Quaternionf a, Quaternionf b) {
        double dot = Math.abs(a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w);
        return Math.toDegrees(2 * Math.acos(Math.min(1, dot)));
    }

    private static Vector3f apply(Quaternionf q, float x, float y, float z) {
        return q.transform(new Vector3f(x, y, z));
    }

    private static Sweep sweep(RopePath path, BiFunction<Vec3, Vec3, RopeGripPose> poser) {
        double armStep = 0, jawStep = 0, alignment = 1, upright = 1, headingDeviation = 0;
        Vec3 firstHeading = null;
        RopeGripPose prev = null;
        for (int k = 0; k <= SAMPLES; k++) {
            double s = path.cycle() * k / SAMPLES;
            Vec3 heading = path.heading(s);
            if (heading == null) throw new GameTestAssertException("no heading at s=" + s);
            if (firstHeading == null) firstHeading = heading;
            headingDeviation = Math.max(headingDeviation, Math.toDegrees(Math.acos(Mth.clamp(heading.dot(firstHeading), -1, 1))));
            Vec3 rope = path.direction(s);
            RopeGripPose pose = poser.apply(rope, heading);
            Vector3f forward = apply(pose.jaw(), 0, 0, 1);
            alignment = Math.min(alignment, Math.abs(forward.x * rope.x + forward.y * rope.y + forward.z * rope.z));
            if (Math.abs(rope.y) < 0.05) upright = Math.min(upright, apply(pose.jaw(), 0, 1, 0).y);
            if (prev != null) {
                armStep = Math.max(armStep, angle(prev.arm(), pose.arm()));
                jawStep = Math.max(jawStep, angle(prev.jaw(), pose.jaw()));
            }
            prev = pose;
        }
        return new Sweep(armStep, jawStep, alignment, upright, headingDeviation);
    }

    private static RopeGripPose legacyPose(Vec3 rope, Vec3 heading) {
        Quaternionf headingYaw = Axis.YP.rotation((float) Math.atan2(heading.x, heading.z));
        Quaternionf jaw = new Quaternionf().rotationTo(
                (float) heading.x, (float) heading.y, (float) heading.z,
                (float) rope.x, (float) rope.y, (float) rope.z).mul(headingYaw);
        Vec3 flat = new Vec3(rope.x, 0, rope.z);
        double weight = Math.min(flat.length() / 0.2, 1);
        Vec3 armDir = weight < 1e-3 ? heading : heading.lerp(flat.normalize(), weight);
        Quaternionf arm = Axis.YP.rotation((float) Math.atan2(armDir.x, armDir.z));
        return new RopeGripPose(arm, jaw);
    }

    private static void checkContinuous(String name, RopePath path, boolean upright) {
        Sweep now = sweep(path, RopeGripPose::of);
        Sweep legacy = sweep(path, RopewaysGameTests::legacyPose);
        LOGGER.info("[ropeways-test] {} new: {}", name, now);
        LOGGER.info("[ropeways-test] {} legacy: {}", name, legacy);
        if (now.armStep() > MAX_STEP_DEGREES || now.jawStep() > MAX_STEP_DEGREES)
            throw new GameTestAssertException(name + " grip jumps: " + now);
        if (now.alignment() < 0.99)
            throw new GameTestAssertException(name + " jaw not on rope: " + now);
        if (upright && now.upright() < 0.95)
            throw new GameTestAssertException(name + " jaw not upright on straight rope: " + now);
    }

    @GameTest(template = "empty")
    public static void verticalLoopGripIsContinuous(GameTestHelper helper) {
        for (float factor : new float[]{1, 0.3f}) {
            for (Vec3 axis : new Vec3[]{new Vec3(0, 0, 1), new Vec3(1, 0, 0)}) {
                Vec3 along = axis.x != 0 ? new Vec3(0, 0, 14) : new Vec3(14, 0, 0);
                RopePath path = RopePath.build(loop(new Vec3(0.5, 10.5, 0.5), new Vec3(0.5, 10.5, 0.5).add(along), axis, factor));
                Sweep sweep = sweep(path, RopeGripPose::of);
                if (sweep.headingDeviation() > 0.5)
                    throw new GameTestAssertException("vertical loop heading changes: " + sweep);
                checkContinuous("vertical axis=" + axis + " factor=" + factor, path, true);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void horizontalLoopGripUnchanged(GameTestHelper helper) {
        List<RopePath> paths = new ArrayList<>();
        paths.add(RopePath.build(loop(new Vec3(0.5, 4.5, 0.5), new Vec3(0.5, 4.5, 20.5), new Vec3(0, 1, 0), 0.3f)));
        paths.add(RopePath.build(loop(new Vec3(0.5, 4.5, 0.5), new Vec3(6.5, 14.5, 20.5), new Vec3(0, 1, 0), 0.3f)));
        int index = 0;
        for (RopePath path : paths) {
            checkContinuous("horizontal #" + index, path, false);
            double worst = 0;
            for (int k = 0; k <= SAMPLES; k++) {
                double s = path.cycle() * k / SAMPLES;
                Vec3 heading = path.heading(s);
                Vec3 rope = path.direction(s);
                RopeGripPose now = RopeGripPose.of(rope, heading), legacy = legacyPose(rope, heading);
                worst = Math.max(worst, Math.max(angle(now.arm(), legacy.arm()), angle(now.jaw(), legacy.jaw())));
            }
            LOGGER.info("[ropeways-test] horizontal #{} max difference from legacy pose: {} deg", index, String.format("%.2f", worst));
            if (worst > 2) throw new GameTestAssertException("horizontal #" + index + " pose changed by " + worst + " deg");
            index++;
        }
        helper.succeed();
    }

    private static double maxHeadingStep(RopePath path) {
        double worst = 0;
        Vec3 prev = null;
        for (int k = 0; k <= SAMPLES; k++) {
            Vec3 heading = path.heading(path.cycle() * k / SAMPLES);
            if (heading == null) throw new GameTestAssertException("no heading");
            if (prev != null) worst = Math.max(worst, Math.toDegrees(Math.acos(Mth.clamp(heading.dot(prev), -1, 1))));
            prev = heading;
        }
        return worst;
    }

    @GameTest(template = "empty")
    public static void verticalLoopWithSheavesKeepsHeading(GameTestHelper helper) {
        double r = 5 / 16d;
        Vec3 a = new Vec3(0.5, 10.5, 0.5), b = new Vec3(20.5, 10.5, 0.5);
        BullwheelSize size = BullwheelSize.SMALL;
        StringBuilder failures = new StringBuilder();
        for (Vec3 sheaveAxis : new Vec3[]{new Vec3(0, 0, 1), new Vec3(0, 0, -1), new Vec3(0, 1, 0), new Vec3(0, -1, 0), new Vec3(1, 0, 0)}) {
            List<RopeNode> nodes = List.of(
                    new RopeNode(BlockPos.containing(a), a, new Vec3(0, 0, 1), size.radius, 0.3f, true, 8, size.cornerRadius()),
                    new RopeNode(BlockPos.containing(10.5, 12.5 - r, 0.5), new Vec3(10.5, 12.5 - r - 0.5, 0.5), sheaveAxis, r, 1, false, 0, 0),
                    new RopeNode(BlockPos.containing(b), b, new Vec3(0, 0, 1), size.radius, 0.3f, true, 8, size.cornerRadius()),
                    new RopeNode(BlockPos.containing(10.5, 8.5 + r, 0.5), new Vec3(10.5, 8.5 + r + 0.5, 0.5), sheaveAxis, r, 1, false, 0, 0));
            RopePath path = RopePath.build(nodes);
            double step = maxHeadingStep(path);
            LOGGER.info("[ropeways-test] vertical loop sheave axis={} maxHeadingStep={}", sheaveAxis, String.format("%.1f", step));
            if (step > 20) failures.append(" axis=").append(sheaveAxis).append(" step=").append(String.format("%.1f", step));
        }
        if (!failures.isEmpty()) throw new GameTestAssertException("heading flips:" + failures);
        helper.succeed();
    }

    private static void bullwheel(GameTestHelper helper, BlockPos pos, Direction.Axis axis) {
        helper.setBlock(pos, RopewaysBlocks.BULLWHEELS.get(DyeColor.RED).get().defaultBlockState()
                .setValue(RotatedPillarKineticBlock.AXIS, axis));
    }

    private static RopeCircuit link(GameTestHelper helper, BlockPos a, BlockPos b) {
        RopeLinkBehaviour la = RopeLinkBehaviour.get(helper.getLevel(), helper.absolutePos(a));
        RopeLinkBehaviour lb = RopeLinkBehaviour.get(helper.getLevel(), helper.absolutePos(b));
        if (la == null || lb == null) throw new GameTestAssertException("bullwheel without rope link");
        la.linkTo(lb, 0);
        lb.linkTo(la, 0);
        RopeCircuit circuit = RopewaySavedData.get(helper.getLevel()).tryForm(helper.getLevel(), helper.absolutePos(a));
        if (circuit == null) throw new GameTestAssertException("circuit did not form");
        return circuit;
    }

    private static void carrier(GameTestHelper helper, BlockPos grip) {
        helper.setBlock(grip.below(), Blocks.OAK_PLANKS);
        helper.setBlock(grip, RopewaysBlocks.ROPE_GRIPS.get(DyeColor.RED).get().defaultBlockState());
    }

    private static List<RopewayContraptionEntity> carriers(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(RopewayContraptionEntity.class, helper.getBounds().inflate(8));
    }

    private static int gripBlocks(GameTestHelper helper) {
        int[] count = {0};
        helper.forEveryBlockInStructure(pos -> {
            if (helper.getBlockState(pos).getBlock() instanceof RopeGripBlock) count[0]++;
        });
        return count[0];
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void brokenCircuitDisassemblesCarriers(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 4, 4), b = new BlockPos(4, 4, 16), grip = new BlockPos(6, 3, 10);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        carrier(helper, grip);
        RopeCircuit[] circuit = new RopeCircuit[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    circuit[0] = link(helper, a, b);
                    RopeGripBlockEntity be = (RopeGripBlockEntity) helper.getBlockEntity(grip);
                    be.queueAssembly(null);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("carrier not assembled");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("carrier vanished while circuit intact");
                    if (gripBlocks(helper) != 0) throw new GameTestAssertException("carrier disassembled while circuit intact");
                    helper.destroyBlock(b);
                })
                .thenExecuteAfter(2, () -> {
                    if (RopewaySavedData.get(helper.getLevel()).circuit(circuit[0].id()) != null)
                        throw new GameTestAssertException("circuit still registered");
                    if (!carriers(helper).isEmpty()) throw new GameTestAssertException("carrier still assembled after rope broke");
                    if (gripBlocks(helper) != 1) throw new GameTestAssertException("grip block not placed back, found " + gripBlocks(helper));
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void verticalLoopCarrierKeepsYaw(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 6, 4), b = new BlockPos(16, 6, 4), grip = new BlockPos(10, 3, 4);
        BlockPos motor = a.north();
        bullwheel(helper, a, Direction.Axis.Z);
        bullwheel(helper, b, Direction.Axis.Z);
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.SOUTH));
        carrier(helper, grip);

        double[] stats = {Double.NaN, 0, Double.MAX_VALUE, -Double.MAX_VALUE, 0, 0};
        RopeCircuit[] circuit = new RopeCircuit[1];
        helper.onEachTick(() -> {
            List<RopewayContraptionEntity> list = carriers(helper);
            if (list.size() != 1) return;
            RopewayContraptionEntity entity = list.getFirst();
            float yaw = entity.getViewYaw(1);
            if (Double.isNaN(stats[0])) stats[0] = yaw;
            stats[1] = Math.max(stats[1], Math.abs(Mth.wrapDegrees(yaw - stats[0])));
            stats[2] = Math.min(stats[2], entity.getY());
            stats[3] = Math.max(stats[3], entity.getY());
            stats[4]++;
            if (circuit[0] != null) stats[5] = Math.max(stats[5], Math.abs(circuit[0].speed()));
        });
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    ((CreativeMotorBlockEntity) helper.getBlockEntity(motor)).generatedSpeed.setValue(128);
                    circuit[0] = link(helper, a, b);
                    ((RopeGripBlockEntity) helper.getBlockEntity(grip)).queueAssembly(null);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("carrier not assembled");
                })
                .thenIdle(700)
                .thenExecute(() -> {
                    LOGGER.info("[ropeways-test] vertical carrier: ticks={} maxYawChange={} y={}..{} ropeSpeed={}",
                            stats[4], stats[1], stats[2], stats[3], stats[5]);
                    if (stats[5] <= 0) throw new GameTestAssertException("circuit never moved");
                    if (stats[3] - stats[2] < 3) throw new GameTestAssertException("carrier did not go around the loop, y " + stats[2] + ".." + stats[3]);
                    if (stats[1] > 1) throw new GameTestAssertException("carrier yaw changed by " + stats[1] + " deg");
                })
                .thenSucceed();
    }
}
