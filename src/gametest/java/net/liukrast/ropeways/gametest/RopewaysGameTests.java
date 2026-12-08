package net.liukrast.ropeways.gametest;

import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.registry.RopewaysDataComponentTypes;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.CableCarControlsBlock;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.block.entity.CableGripBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.RopeLinkBehaviour;
import net.liukrast.ropeways.world.level.block.entity.SheaveCurveBehaviour;
import net.liukrast.ropeways.world.level.block.state.properties.BullwheelSize;
import net.liukrast.ropeways.world.level.block.state.properties.SheaveFacing;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.liukrast.ropeways.world.level.ropeway.RopeCircuit;
import net.liukrast.ropeways.world.level.ropeway.RopeConnectionHandler;
import net.liukrast.ropeways.world.level.ropeway.RopeGeometry;
import net.liukrast.ropeways.world.level.ropeway.CableGripPose;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopePath;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurve;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurveHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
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
import java.util.Objects;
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

    private static Sweep sweep(RopePath path, BiFunction<Vec3, Vec3, CableGripPose> poser) {
        double armStep = 0, jawStep = 0, alignment = 1, upright = 1, headingDeviation = 0;
        Vec3 firstHeading = null;
        CableGripPose prev = null;
        for (int k = 0; k <= SAMPLES; k++) {
            double s = path.cycle() * k / SAMPLES;
            Vec3 heading = path.heading(s);
            if (heading == null) throw new GameTestAssertException("no heading at s=" + s);
            if (firstHeading == null) firstHeading = heading;
            headingDeviation = Math.max(headingDeviation, Math.toDegrees(Math.acos(Mth.clamp(heading.dot(firstHeading), -1, 1))));
            Vec3 rope = path.direction(s);
            CableGripPose pose = poser.apply(rope, heading);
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

    private static CableGripPose legacyPose(Vec3 rope, Vec3 heading) {
        Quaternionf headingYaw = Axis.YP.rotation((float) Math.atan2(heading.x, heading.z));
        Quaternionf jaw = new Quaternionf().rotationTo(
                (float) heading.x, (float) heading.y, (float) heading.z,
                (float) rope.x, (float) rope.y, (float) rope.z).mul(headingYaw);
        Vec3 flat = new Vec3(rope.x, 0, rope.z);
        double weight = Math.min(flat.length() / 0.2, 1);
        Vec3 armDir = weight < 1e-3 ? heading : heading.lerp(flat.normalize(), weight);
        Quaternionf arm = Axis.YP.rotation((float) Math.atan2(armDir.x, armDir.z));
        return new CableGripPose(arm, jaw);
    }

    private static void checkContinuous(String name, RopePath path, boolean upright) {
        Sweep now = sweep(path, CableGripPose::of);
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
                Sweep sweep = sweep(path, CableGripPose::of);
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
                CableGripPose now = CableGripPose.of(rope, heading), legacy = legacyPose(rope, heading);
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
        helper.setBlock(grip, RopewaysBlocks.CABLE_GRIPS.get(DyeColor.RED).get().defaultBlockState());
    }

    private static List<RopewayContraptionEntity> carriers(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(RopewayContraptionEntity.class, helper.getBounds().inflate(8));
    }

    private static int gripBlocks(GameTestHelper helper) {
        int[] count = {0};
        helper.forEveryBlockInStructure(pos -> {
            if (helper.getBlockState(pos).getBlock() instanceof CableGripBlock) count[0]++;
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
                    CableGripBlockEntity be = (CableGripBlockEntity) helper.getBlockEntity(grip);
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
                    ((CableGripBlockEntity) helper.getBlockEntity(grip)).queueAssembly(null);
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

    private static void sheave(GameTestHelper helper, BlockPos pos, SheaveFacing facing) {
        helper.setBlock(pos, RopewaysBlocks.SHEAVE.get().defaultBlockState().setValue(SheaveBlock.FACING, facing));
    }

    @GameTest(template = "empty")
    public static void sheaveCurveShapeLimits(GameTestHelper helper) {
        Vec3 axis = new Vec3(0, 0, 1);
        SheaveCurve.Result sharp = SheaveCurve.compute(Vec3.ZERO, axis, new Vec3(0, 0, 3), axis);
        if (sharp.shape() != null) throw new GameTestAssertException("sideways 3 block S-bend accepted");
        SheaveCurve.Result gentle = SheaveCurve.compute(Vec3.ZERO, axis, new Vec3(12, 2, 4), axis);
        if (gentle.shape() == null) throw new GameTestAssertException("gentle curve rejected: " + gentle.problem());
        SheaveCurve.Result diagonal = SheaveCurve.compute(Vec3.ZERO, axis, new Vec3(10, 0, 10), SheaveFacing.NORTH_EAST.vector());
        if (diagonal.shape() == null) throw new GameTestAssertException("45 degree curve rejected: " + diagonal.problem());
        List<Vec3> path = new ArrayList<>();
        path.add(Vec3.ZERO);
        path.addAll(gentle.shape().centers());
        path.add(new Vec3(12, 2, 4));
        for (int i = 1; i < path.size(); i++) {
            double d = path.get(i).distanceTo(path.get(i - 1));
            if (d < SheaveCurve.MIN_SPACING - 1e-3 || d > SheaveCurve.MAX_SPACING + 0.2)
                throw new GameTestAssertException("uneven sheave spacing " + d);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void twoBullwheelRopeWrapsAround(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 4, 4), b = new BlockPos(4, 4, 18);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    RopeCircuit circuit = link(helper, a, b);
                    for (int i = 0; i < 2; i++) {
                        RopeNode node = circuit.nodes().get(i);
                        RopeGeometry.Wrap path = circuit.path().wraps().get(i);
                        RopeGeometry.Wrap render = RopeChains.wrap(level, RopeLinkBehaviour.get(level, node.pos()));
                        if (render == null || path.in().distanceTo(render.in()) > 1e-6 || path.out().distanceTo(render.out()) > 1e-6)
                            throw new GameTestAssertException("rendered rope leaves the carrier path at bullwheel " + i);
                        if (render.in().distanceTo(render.out()) < node.radius())
                            throw new GameTestAssertException("rope enters and leaves bullwheel " + i + " on the same side");
                    }
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void directBullwheelsMustBeAligned(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 4, 4), high = new BlockPos(4, 7, 18), flat = new BlockPos(16, 4, 4);
        BlockPos x1 = new BlockPos(4, 12, 4), x2 = new BlockPos(4, 12, 18), x3 = new BlockPos(5, 12, 12);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, high, Direction.Axis.Y);
        bullwheel(helper, flat, Direction.Axis.Y);
        bullwheel(helper, x1, Direction.Axis.X);
        bullwheel(helper, x2, Direction.Axis.X);
        bullwheel(helper, x3, Direction.Axis.X);
        BlockPos sheaveHigh = new BlockPos(10, 6, 4), sheaveFlat = new BlockPos(10, 4, 12);
        BlockPos sheaveOff = new BlockPos(6, 9, 12), sheaveInLine = new BlockPos(4, 9, 12);
        sheave(helper, sheaveHigh, SheaveFacing.NORTH);
        sheave(helper, sheaveFlat, SheaveFacing.NORTH);
        sheave(helper, sheaveOff, SheaveFacing.EAST);
        sheave(helper, sheaveInLine, SheaveFacing.EAST);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    expectAttempt(helper, a, high, "cable.bullwheel_height");
                    expectAttempt(helper, a, flat, null);
                    expectAttempt(helper, x1, x3, "cable.bullwheel_aligned");
                    expectAttempt(helper, x1, x2, null);
                    expectAttempt(helper, a, sheaveHigh, "cable.sheave_height");
                    expectAttempt(helper, sheaveHigh, a, "cable.sheave_height");
                    expectAttempt(helper, a, sheaveFlat, null);
                    expectAttempt(helper, x1, sheaveOff, "cable.sheave_aligned");
                    expectAttempt(helper, x1, sheaveInLine, null);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void structuresStoreLocalRopeLinks(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 4, 4), b = new BlockPos(12, 4, 4);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    link(helper, a, b);
                    BlockPos origin = helper.absolutePos(new BlockPos(2, 3, 2));
                    StructureTemplate template = new StructureTemplate();
                    template.fillFromWorld(level, origin, new Vec3i(13, 3, 5), false, null);

                    RopeLinkBehaviour inWorld = RopeLinkBehaviour.get(level, helper.absolutePos(a));
                    if (inWorld == null || !helper.absolutePos(b).equals(inWorld.getNext()))
                        throw new GameTestAssertException("world link changed after saving the structure");

                    BlockPos dest = helper.absolutePos(new BlockPos(16, 8, 4));
                    template.placeInWorld(level, dest, dest, new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90), level.random, Block.UPDATE_CLIENTS);
                    BlockPos placedA = dest.offset(StructureTemplate.transform(a.subtract(new BlockPos(2, 3, 2)), Mirror.NONE, Rotation.CLOCKWISE_90, BlockPos.ZERO));
                    BlockPos placedB = dest.offset(StructureTemplate.transform(b.subtract(new BlockPos(2, 3, 2)), Mirror.NONE, Rotation.CLOCKWISE_90, BlockPos.ZERO));
                    RopeLinkBehaviour la = RopeLinkBehaviour.get(level, placedA);
                    RopeLinkBehaviour lb = RopeLinkBehaviour.get(level, placedB);
                    if (la == null || lb == null) throw new GameTestAssertException("placed bullwheels missing");
                    if (!placedB.equals(la.getNext()) || !placedB.equals(la.getPrev()))
                        throw new GameTestAssertException("placed link points to " + la.getNext() + ", expected " + placedB);
                    if (!placedA.equals(lb.getNext()) || !placedA.equals(lb.getPrev()))
                        throw new GameTestAssertException("placed link points to " + lb.getNext() + ", expected " + placedA);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void openChainLeavesBullwheelTowardsSheave(GameTestHelper helper) {
        BlockPos wheel = new BlockPos(5, 4, 2), sheave = new BlockPos(7, 4, 5);
        bullwheel(helper, wheel, Direction.Axis.Y);
        sheave(helper, sheave, SheaveFacing.EAST);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    RopeLinkBehaviour from = RopeLinkBehaviour.get(level, helper.absolutePos(wheel));
                    RopeLinkBehaviour to = RopeLinkBehaviour.get(level, helper.absolutePos(sheave));
                    from.linkTo(to, 0);
                    Vec3 out = RopeChains.wrap(level, from).out();
                    double plane = helper.absolutePos(sheave).getX() + 0.5;
                    if (Math.abs(out.x - plane) > 1e-3)
                        throw new GameTestAssertException("open cable leaves the bullwheel at x=" + out.x + ", expected the sheave plane x=" + plane);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void curveSheavesNeverWrapAround(GameTestHelper helper) {
        BlockPos up = new BlockPos(5, 3, 12), down = new BlockPos(12, 1, 2);
        BlockPos e1 = new BlockPos(10, 3, 10), e2 = new BlockPos(14, 1, 5), w1 = new BlockPos(10, 1, 5), w2 = new BlockPos(8, 3, 8);
        bullwheel(helper, up, Direction.Axis.Y);
        bullwheel(helper, down, Direction.Axis.Y);
        sheave(helper, e1, SheaveFacing.SOUTH_EAST);
        sheave(helper, e2, SheaveFacing.EAST);
        sheave(helper, w1, SheaveFacing.WEST);
        sheave(helper, w2, SheaveFacing.NORTH_WEST);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    curve(helper, w2, w1);
                    linkOneWay(helper, up, w2);
                    linkOneWay(helper, w1, down);
                    linkOneWay(helper, down, e2);
                    curve(helper, e2, e1);
                    linkOneWay(helper, e1, up);
                    RopeCircuit circuit = RopewaySavedData.get(level).tryForm(level, helper.absolutePos(up));
                    if (circuit == null) throw new GameTestAssertException("circuit did not form");
                    for (BlockPos sheave : List.of(w2, w1, e2, e1)) {
                        RopeLinkBehaviour link = RopeLinkBehaviour.get(level, helper.absolutePos(sheave));
                        List<RopeGeometry.Wrap> wraps = new ArrayList<>(RopeChains.innerWraps(level, link));
                        wraps.add(RopeChains.wrap(level, link));
                        for (RopeGeometry.Wrap wrap : wraps)
                            if (wrap.angle() > Math.PI)
                                throw new GameTestAssertException("cable wraps " + Math.round(Math.toDegrees(wrap.angle())) + " deg around the curve at " + sheave);
                    }
                })
                .thenSucceed();
    }

    private static void linkOneWay(GameTestHelper helper, BlockPos from, BlockPos to) {
        RopeLinkBehaviour.get(helper.getLevel(), helper.absolutePos(from)).linkTo(RopeLinkBehaviour.get(helper.getLevel(), helper.absolutePos(to)), 0);
    }

    private static void curve(GameTestHelper helper, BlockPos from, BlockPos to) {
        var level = helper.getLevel();
        BlockPos a = helper.absolutePos(from), b = helper.absolutePos(to);
        SheaveCurveHandler.Attempt attempt = SheaveCurveHandler.attempt(level, a, b, level.getBlockState(b));
        if (!attempt.valid()) throw new GameTestAssertException("curve " + from + " -> " + to + " rejected: " + attempt.message());
        SheaveCurveBehaviour.get(level, a).connect(SheaveCurveBehaviour.get(level, b), attempt.shape(), 0);
        linkOneWay(helper, from, to);
    }

    private static void expectAttempt(GameTestHelper helper, BlockPos from, BlockPos to, String message) {
        var attempt = RopeConnectionHandler.attempt(
                helper.getLevel(), helper.absolutePos(from), helper.absolutePos(to));
        if (!Objects.equals(attempt.message(), message))
            throw new GameTestAssertException(from + " -> " + to + ": expected " + message + ", got " + attempt.message());
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sheaveCurveJoinsCircuit(GameTestHelper helper) {
        BlockPos a = new BlockPos(3, 4, 3), s1 = new BlockPos(8, 4, 3), s2 = new BlockPos(16, 4, 10), b = new BlockPos(16, 4, 19);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        sheave(helper, s1, SheaveFacing.NORTH);
        sheave(helper, s2, SheaveFacing.EAST);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    BlockPos s1a = helper.absolutePos(s1), s2a = helper.absolutePos(s2);
                    SheaveCurveHandler.Attempt attempt = SheaveCurveHandler.attempt(level, s1a, s2a, level.getBlockState(s2a));
                    if (!attempt.valid()) throw new GameTestAssertException("curve rejected: " + attempt.message());
                    SheaveCurveBehaviour.get(level, s1a).connect(SheaveCurveBehaviour.get(level, s2a), attempt.shape(), 0);
                    int virtual = attempt.shape().centers().size();

                    RopeLinkBehaviour la = RopeLinkBehaviour.get(level, helper.absolutePos(a));
                    RopeLinkBehaviour l1 = RopeLinkBehaviour.get(level, s1a);
                    RopeLinkBehaviour l2 = RopeLinkBehaviour.get(level, s2a);
                    RopeLinkBehaviour lb = RopeLinkBehaviour.get(level, helper.absolutePos(b));
                    la.linkTo(l1, 0);
                    l1.linkTo(l2, 0);
                    l2.linkTo(lb, 0);
                    lb.linkTo(la, 0);
                    RopeCircuit circuit = RopewaySavedData.get(level).tryForm(level, helper.absolutePos(a));
                    if (circuit == null) throw new GameTestAssertException("circuit did not form");
                    if (virtual < 2) throw new GameTestAssertException("expected virtual sheaves, got " + virtual);
                    if (circuit.nodes().size() != 4 + virtual)
                        throw new GameTestAssertException("circuit has " + circuit.nodes().size() + " nodes, expected " + (4 + virtual));

                    List<RopeGeometry.Wrap> inner = RopeChains.innerWraps(level, l1);
                    if (inner.size() != virtual) throw new GameTestAssertException("render sees " + inner.size() + " virtual sheaves");
                    for (int i = 0; i < virtual; i++) {
                        RopeGeometry.Wrap path = circuit.path().wraps().get(2 + i);
                        if (path.in().distanceTo(inner.get(i).in()) > 1e-6 || path.out().distanceTo(inner.get(i).out()) > 1e-6)
                            throw new GameTestAssertException("rendered rope leaves the carrier path at virtual sheave " + i);
                    }
                    RopeGeometry.Wrap s1Path = circuit.path().wraps().get(1);
                    RopeGeometry.Wrap s1Render = RopeChains.wrap(level, l1);
                    if (s1Render == null || s1Path.out().distanceTo(s1Render.out()) > 1e-6)
                        throw new GameTestAssertException("rendered rope leaves the carrier path at the controller sheave");
                    LOGGER.info("[ropeways-test] curve: {} virtual sheaves, rope length {}", virtual, String.format("%.2f", circuit.path().length()));
                })
                .thenExecuteAfter(1, () -> helper.destroyBlock(s2))
                .thenExecuteAfter(1, () -> {
                    SheaveCurveBehaviour curves = SheaveCurveBehaviour.get(helper.getLevel(), helper.absolutePos(s1));
                    if (curves == null || !curves.owned().isEmpty()) throw new GameTestAssertException("curve survived its end sheave");
                    if (RopewaySavedData.get(helper.getLevel()).circuitAt(helper.absolutePos(a)) != null)
                        throw new GameTestAssertException("circuit survived a broken curve");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sheaveCurveCostsAndDropsSheaves(GameTestHelper helper) {
        BlockPos s1 = new BlockPos(3, 4, 3), s2 = new BlockPos(11, 4, 10);
        sheave(helper, s1, SheaveFacing.NORTH);
        sheave(helper, s2, SheaveFacing.EAST);
        int[] cost = new int[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    BlockPos s1a = helper.absolutePos(s1), s2a = helper.absolutePos(s2);
                    ItemStack stack = new ItemStack(RopewaysBlocks.SHEAVE.get(), 64);
                    stack.set(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM, s1a);
                    cost[0] = SheaveCurveHandler.attempt(level, s1a, s2a, level.getBlockState(s2a)).cost();
                    if (cost[0] < 1) throw new GameTestAssertException("curve has no virtual sheaves");
                    SheaveCurveHandler.connect(level, s2a, stack, null);
                    if (stack.getCount() != 64 - cost[0])
                        throw new GameTestAssertException("curve took " + (64 - stack.getCount()) + " sheaves, expected " + cost[0]);
                    if (!s2a.equals(RopeLinkBehaviour.get(level, s1a).getNext()) && !s2a.equals(RopeLinkBehaviour.get(level, s1a).getPrev()))
                        throw new GameTestAssertException("curve did not link the sheaves");
                    RopeLinkBehaviour l1 = RopeLinkBehaviour.get(level, s1a);
                    if (s2a.equals(l1.getNext())) l1.unlinkNext(s1a);
                    else l1.unlinkPrev(s1a);
                })
                .thenExecuteAfter(1, () -> {
                    var level = helper.getLevel();
                    if (!SheaveCurveBehaviour.get(level, helper.absolutePos(s1)).owned().isEmpty())
                        throw new GameTestAssertException("curve survived the removed rope");
                    int dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(s1)).inflate(2)).stream()
                            .filter(e -> e.getItem().is(RopewaysBlocks.SHEAVE.get().asItem()))
                            .mapToInt(e -> e.getItem().getCount()).sum();
                    if (dropped != cost[0]) throw new GameTestAssertException("dropped " + dropped + " sheaves, expected " + cost[0]);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sheaveCurveCableRidesOverVirtualSheaves(GameTestHelper helper) {
        BlockPos a = new BlockPos(3, 4, 3), s1 = new BlockPos(8, 4, 3), s2 = new BlockPos(16, 8, 10), b = new BlockPos(16, 8, 19);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        sheave(helper, s1, SheaveFacing.NORTH);
        sheave(helper, s2, SheaveFacing.EAST);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    BlockPos s1a = helper.absolutePos(s1), s2a = helper.absolutePos(s2);
                    SheaveCurveHandler.Attempt attempt = SheaveCurveHandler.attempt(level, s1a, s2a, level.getBlockState(s2a));
                    if (!attempt.valid()) throw new GameTestAssertException("curve rejected: " + attempt.message());
                    SheaveCurveBehaviour.get(level, s1a).connect(SheaveCurveBehaviour.get(level, s2a), attempt.shape(), 0);
                    List<RopeLinkBehaviour> links = List.of(RopeLinkBehaviour.get(level, helper.absolutePos(a)), RopeLinkBehaviour.get(level, s1a),
                            RopeLinkBehaviour.get(level, s2a), RopeLinkBehaviour.get(level, helper.absolutePos(b)));
                    for (int i = 0; i < links.size(); i++) links.get(i).linkTo(links.get((i + 1) % links.size()), 0);
                    RopeCircuit circuit = RopewaySavedData.get(level).tryForm(level, helper.absolutePos(a));
                    if (circuit == null) throw new GameTestAssertException("circuit did not form");

                    SheaveCurve.Shape shape = SheaveCurveBehaviour.get(level, s1a).owned().get(s2a);
                    int virtual = shape.centers().size();
                    double[] cable = new double[virtual + 2];
                    for (int i = 0; i < virtual + 2; i++) cable[i] = circuit.path().wraps().get(i + 1).arcPoint(0.5).y;
                    double linear = (cable[virtual + 1] - cable[0]) / (virtual + 1);
                    double first = cable[1] - cable[0], last = cable[virtual + 1] - cable[virtual];
                    if (Math.abs(first) > Math.abs(linear) * 0.6 || Math.abs(last) > Math.abs(linear) * 0.6)
                        throw new GameTestAssertException("cable heights are not eased: first " + first + ", last " + last + ", linear " + linear);
                    for (int i = 1; i < cable.length; i++)
                        if (Math.abs(cable[i] - cable[i - 1]) > Math.abs(linear) * 1.8)
                            throw new GameTestAssertException("cable jumps " + (cable[i] - cable[i - 1]) + " between curve nodes " + i + " and " + (i + 1));
                    for (int i = 2; i <= virtual + 1; i++)
                        if (circuit.path().wraps().get(i).arcPoint(0.5).y < circuit.nodes().get(i).center().y - 1e-3)
                            throw new GameTestAssertException("cable passes under virtual sheave " + (i - 2));
                    RopeGeometry.Wrap s1Render = RopeChains.wrap(level, links.get(1));
                    RopeGeometry.Wrap s2Render = RopeChains.wrap(level, links.get(2));
                    if (s1Render == null || s1Render.out().distanceTo(circuit.path().wraps().get(1).out()) > 1e-6
                            || s2Render == null || s2Render.in().distanceTo(circuit.path().wraps().get(virtual + 2).in()) > 1e-6)
                        throw new GameTestAssertException("rendered rope leaves the carrier path");
                    List<RopeGeometry.Wrap> inner = RopeChains.innerWraps(level, links.get(1));
                    for (int i = 0; i < virtual; i++)
                        if (inner.get(i).in().distanceTo(circuit.path().wraps().get(2 + i).in()) > 1e-6)
                            throw new GameTestAssertException("rendered rope leaves the carrier path at virtual sheave " + i);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sheaveItemConnectsExistingSheaves(GameTestHelper helper) {
        BlockPos s1 = new BlockPos(3, 4, 3), s2 = new BlockPos(11, 4, 10);
        sheave(helper, s1, SheaveFacing.NORTH);
        sheave(helper, s2, SheaveFacing.EAST);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    BlockPos s1a = helper.absolutePos(s1), s2a = helper.absolutePos(s2);
                    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                    ItemStack stack = new ItemStack(RopewaysBlocks.SHEAVE.get(), 64);
                    stack.set(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM, s1a);
                    int cost = SheaveCurveHandler.attempt(level, s1a, s2a, level.getBlockState(s2a)).cost();
                    SheaveCurveHandler.connectExisting(player, level, s2a, stack);
                    if (stack.getCount() != 64 - cost) throw new GameTestAssertException("took " + (64 - stack.getCount()) + " sheaves, expected " + cost);
                    if (stack.has(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM)) throw new GameTestAssertException("selection kept");
                    RopeLinkBehaviour l1 = RopeLinkBehaviour.get(level, s1a);
                    if (!s2a.equals(l1.getNext()) && !s2a.equals(l1.getPrev())) throw new GameTestAssertException("sheaves not linked");
                    if (!SheaveCurveBehaviour.get(level, s1a).connectedTo(s2a)) throw new GameTestAssertException("no curve");
                    stack.set(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM, s1a);
                    if (!"sheave_curve.already_connected".equals(SheaveCurveHandler.attempt(level, s1a, s2a, level.getBlockState(s2a)).message()))
                        throw new GameTestAssertException("connected twice");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void cableCarControlsSendAPulse(GameTestHelper helper) {
        BlockPos button = new BlockPos(2, 2, 2), receiver = new BlockPos(5, 2, 2);
        helper.setBlock(button, RopewaysBlocks.CABLE_CAR_CONTROLS.get().defaultBlockState().setValue(CableCarControlsBlock.FACING, Direction.NORTH));
        helper.setBlock(receiver.below(), Blocks.STONE);
        helper.setBlock(receiver, AllBlocks.REDSTONE_LINK.get().defaultBlockState()
                .setValue(RedstoneLinkBlock.FACING, Direction.UP).setValue(RedstoneLinkBlock.RECEIVER, true));
        var receiverEntity = helper.getLevel().getBlockEntity(helper.absolutePos(receiver));
        var registries = helper.getLevel().registryAccess();
        receiverEntity.loadWithComponents(receiverEntity.saveWithFullMetadata(registries), registries);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    BlockPos pos = helper.absolutePos(button);
                    level.getBlockState(pos).useWithoutItem(level, helper.makeMockPlayer(GameType.SURVIVAL),
                            new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
                })
                .thenExecuteAfter(3, () -> {
                    if (!helper.getBlockState(receiver).getValue(RedstoneLinkBlock.POWERED))
                        throw new GameTestAssertException("receiver not powered by the button");
                })
                .thenExecuteAfter(CableCarControlsBlock.PULSE_TICKS + 5, () -> {
                    if (helper.getBlockState(button).getValue(CableCarControlsBlock.POWERED))
                        throw new GameTestAssertException("button stayed pressed");
                    if (helper.getBlockState(receiver).getValue(RedstoneLinkBlock.POWERED))
                        throw new GameTestAssertException("receiver still powered after the pulse");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void dyedBlocksDropAndCloneTheirColor(GameTestHelper helper) {
        var level = helper.getLevel();
        List<Block> blocks = List.of(
                RopewaysBlocks.CABLE_GRIPS.get(DyeColor.BLUE).get(),
                RopewaysBlocks.BULLWHEELS.get(DyeColor.LIME).get(),
                RopewaysBlocks.IRON_SEATS.get(DyeColor.PINK).get(),
                RopewaysBlocks.SHEAVE.get());
        for (Block block : blocks) {
            BlockState state = block.defaultBlockState();
            BlockPos pos = helper.absolutePos(new BlockPos(5, 5, 5));
            List<ItemStack> drops = Block.getDrops(state, level, pos, null);
            if (drops.size() != 1 || !drops.getFirst().is(block.asItem()))
                throw new GameTestAssertException(block + " drops " + drops);
            ItemStack clone = block.getCloneItemStack(level, pos, state);
            if (!clone.is(block.asItem())) throw new GameTestAssertException(block + " picks " + clone);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void wrenchResizesWholeOpenChain(GameTestHelper helper) {
        BlockPos a = new BlockPos(2, 4, 2), s = new BlockPos(11, 4, 2), b = new BlockPos(21, 4, 2), c = new BlockPos(21, 4, 21);
        bullwheel(helper, a, Direction.Axis.Y);
        sheave(helper, s, SheaveFacing.NORTH);
        bullwheel(helper, b, Direction.Axis.Y);
        bullwheel(helper, c, Direction.Axis.Y);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    List<BlockPos> chain = List.of(a, s, b, c);
                    for (int i = 0; i + 1 < chain.size(); i++)
                        if (!RopeConnectionHandler.linkDirectly(level, RopeLinkBehaviour.get(level, helper.absolutePos(chain.get(i))),
                                RopeLinkBehaviour.get(level, helper.absolutePos(chain.get(i + 1)))))
                            throw new GameTestAssertException("could not link " + chain.get(i) + " -> " + chain.get(i + 1));
                    for (BlockPos clicked : List.of(s, c, a)) {
                        BlockPos pos = helper.absolutePos(clicked);
                        int before = RopeLinkBehaviour.get(level, pos).getRopeSize();
                        Player player = helper.makeMockPlayer(GameType.CREATIVE);
                        RopeConnectionHandler.wrench(new UseOnContext(player, InteractionHand.MAIN_HAND,
                                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
                        int expected = RopeChains.nextRopeSize(before);
                        for (BlockPos member : chain) {
                            int size = RopeLinkBehaviour.get(level, helper.absolutePos(member)).getRopeSize();
                            if (size != expected)
                                throw new GameTestAssertException("wrench on " + clicked + ": " + member + " has size " + size + ", expected " + expected);
                        }
                    }
                })
                .thenSucceed();
    }
}
