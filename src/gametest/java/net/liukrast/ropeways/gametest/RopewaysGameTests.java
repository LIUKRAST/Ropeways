package net.liukrast.ropeways.gametest;

import net.liukrast.ropeways.world.entity.RopewayContraption;
import net.liukrast.ropeways.world.level.block.BullwheelBlock;

import java.util.UUID;
import org.jetbrains.annotations.NotNull;
import net.liukrast.ropeways.world.level.block.entity.BullwheelBlockEntity;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.chat.Component;
import com.mojang.authlib.GameProfile;
import net.liukrast.ropeways.RopewaysConfig;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.core.registries.Registries;
import net.liukrast.ropeways.world.level.block.SnowDeposit;
import net.liukrast.ropeways.world.level.block.SnowCannonBlock;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonBlockEntity;
import net.liukrast.ropeways.world.level.block.entity.SnowCannonTurretBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.minecraft.world.InteractionResult;
import net.liukrast.ropeways.registry.RopewaysItems;
import com.simibubi.create.AllItems;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.liukrast.ropeways.registry.RopewaysBlocks;
import net.liukrast.ropeways.registry.RopewaysDataComponentTypes;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.CableCarControlsBlock;
import net.liukrast.ropeways.world.level.block.CableGripBlock;
import net.liukrast.ropeways.world.level.block.CableCarPrinterBlock;
import net.liukrast.ropeways.world.level.block.CableObserverBlock;
import net.liukrast.ropeways.world.level.block.CableSignalLinkBlock;
import net.liukrast.ropeways.world.level.block.entity.CableSignalLinkBlockEntity;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.liukrast.ropeways.world.level.block.entity.CableCarPrinterBlockEntity;
import net.liukrast.ropeways.world.level.block.PisteMarkerBlock;
import net.liukrast.ropeways.world.level.block.SheaveBlock;
import net.liukrast.ropeways.world.level.block.SnowGroomerBlock;
import net.liukrast.ropeways.world.level.block.SnowGrooming;
import net.liukrast.ropeways.world.level.block.entity.SnowGroomerBlockEntity;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.liukrast.ropeways.world.level.block.entity.PisteMarkerBlockEntity;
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
import net.liukrast.ropeways.world.level.ropeway.ContraptionLinkPulses;
import net.liukrast.ropeways.world.level.block.state.properties.CableSide;
import net.liukrast.ropeways.world.level.ropeway.RopePath;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurve;
import net.liukrast.ropeways.world.level.ropeway.SheaveCurveHandler;
import net.liukrast.ropeways.world.level.ropeway.SheaveSupportHandler;
import net.liukrast.ropeways.world.level.block.entity.SheaveSupportBehaviour;
import net.minecraft.core.BlockPos;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import net.liukrast.ropeways.world.level.ropeway.CableSignals;
import org.jetbrains.annotations.Nullable;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.core.Vec3i;
import net.liukrast.ropeways.world.level.block.entity.SheaveBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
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
import java.util.UUID;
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
        event.register(TransferRailGameTests.class);
        if (ModList.get().isLoaded("sable")) event.register(SableRailGameTests.class);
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
                Quaternionf turned = new Quaternionf(pose.jaw()).mul(Axis.XP.rotation((float) Math.PI));
                jawStep = Math.max(jawStep, Math.min(angle(prev.jaw(), pose.jaw()), angle(prev.jaw(), turned)));
            }
            prev = pose;
        }
        return new Sweep(armStep, jawStep, alignment, upright, headingDeviation);
    }

    private static void checkContinuous(String name, RopePath path, boolean upright) {
        Sweep now = sweep(path, CableGripPose::of);
        LOGGER.info("[ropeways-test] {}: {}", name, now);
        if (now.armStep() > MAX_STEP_DEGREES || now.jawStep() > MAX_STEP_DEGREES)
            throw new GameTestAssertException(name + " grip jumps: " + now);
        if (now.alignment() < 0.99)
            throw new GameTestAssertException(name + " jaw not on rope: " + now);
        if (upright && now.upright() < 0.95)
            throw new GameTestAssertException(name + " jaw not upright on straight rope: " + now);
    }

    @GameTest(template = "empty")
    public static void pisteMarkerHeadFollowsTopOfChain(GameTestHelper helper) {
        BlockPos bottom = new BlockPos(4, 2, 4), top = bottom.above();
        BlockState red = RopewaysBlocks.PISTE_MARKERS.get(DyeColor.RED).get().defaultBlockState().setValue(PisteMarkerBlock.ROTATION, 4);
        helper.setBlock(bottom, red);
        if (!(helper.getBlockEntity(bottom) instanceof PisteMarkerBlockEntity first))
            throw new GameTestAssertException("single marker has no block entity");
        first.setNumber(42);

        helper.setBlock(top, RopewaysBlocks.PISTE_MARKERS.get(DyeColor.BLUE).get().defaultBlockState());
        if (helper.getBlockState(bottom).getValue(PisteMarkerBlock.HEAD))
            throw new GameTestAssertException("lower marker still a head");
        if (helper.getLevel().getBlockEntity(helper.absolutePos(bottom)) != null)
            throw new GameTestAssertException("lower marker kept its block entity");
        if (!(helper.getBlockEntity(top) instanceof PisteMarkerBlockEntity upper) || upper.getNumber() != 42)
            throw new GameTestAssertException("number not moved to the new head");
        upper.setNumber(7);

        helper.setBlock(top, Blocks.AIR.defaultBlockState());
        BlockState promoted = helper.getBlockState(bottom);
        if (!promoted.getValue(PisteMarkerBlock.HEAD) || promoted.getValue(PisteMarkerBlock.ROTATION) != 0)
            throw new GameTestAssertException("lower marker not promoted with the removed head's rotation: " + promoted);
        if (!(helper.getBlockEntity(bottom) instanceof PisteMarkerBlockEntity again) || again.getNumber() != 7)
            throw new GameTestAssertException("number not moved back down");

        ItemStack picked = new ItemStack(RopewaysBlocks.PISTE_MARKERS.get(DyeColor.RED).get());
        picked.applyComponents(again.collectComponents());
        if (!Objects.equals(picked.get(RopewaysDataComponentTypes.PISTE_MARKER_NUMBER.get()), 7))
            throw new GameTestAssertException("number not copied to item");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pisteMarkerSnowBehavesLikeSnow(GameTestHelper helper) {
        BlockPos ground = new BlockPos(6, 1, 6), bottom = ground.above(), top = bottom.above();
        BlockState marker = RopewaysBlocks.PISTE_MARKERS.get(DyeColor.RED).get().defaultBlockState();
        helper.setBlock(ground, Blocks.GRASS_BLOCK.defaultBlockState());
        helper.setBlock(bottom, marker);
        helper.setBlock(top, marker);

        BlockPos absoluteTop = helper.absolutePos(top);
        marker.getBlock().handlePrecipitation(helper.getLevel().getBlockState(absoluteTop), helper.getLevel(), absoluteTop, Biome.Precipitation.SNOW);
        marker.getBlock().handlePrecipitation(helper.getLevel().getBlockState(absoluteTop), helper.getLevel(), absoluteTop, Biome.Precipitation.SNOW);
        if (helper.getBlockState(bottom).getValue(PisteMarkerBlock.SNOW) != 1)
            throw new GameTestAssertException("snowfall should add exactly one layer at the bottom of the stack");
        if (helper.getBlockState(top).getValue(PisteMarkerBlock.SNOW) != 0)
            throw new GameTestAssertException("snow settled on the upper marker");
        if (!helper.getBlockState(ground).getValue(SnowyDirtBlock.SNOWY))
            throw new GameTestAssertException("grass under snowy marker is not snowy");

        helper.setBlock(top, marker.setValue(PisteMarkerBlock.SNOW, 3));
        helper.getLevel().neighborShapeChanged(Direction.DOWN, helper.getBlockState(bottom), helper.absolutePos(top), helper.absolutePos(bottom), Block.UPDATE_ALL, 512);
        if (helper.getBlockState(top).getValue(PisteMarkerBlock.SNOW) != 0)
            throw new GameTestAssertException("snow without support should vanish");

        helper.setBlock(bottom, helper.getBlockState(bottom).setValue(PisteMarkerBlock.SNOW, 4));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos absoluteBottom = helper.absolutePos(bottom);
        BlockState snowy = helper.getLevel().getBlockState(absoluteBottom);
        snowy.onDestroyedByPlayer(helper.getLevel(), absoluteBottom, player, true, helper.getLevel().getFluidState(absoluteBottom));
        BlockState left = helper.getBlockState(bottom);
        if (!left.is(Blocks.SNOW) || left.getValue(SnowLayerBlock.LAYERS) != 4)
            throw new GameTestAssertException("breaking the marker should leave its snow behind: " + left);
        if (!helper.getBlockState(ground).getValue(SnowyDirtBlock.SNOWY))
            throw new GameTestAssertException("grass under left snow is not snowy");
        helper.succeed();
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
    public static void horizontalLoopGripFollowsHeading(GameTestHelper helper) {
        List<RopePath> paths = new ArrayList<>();
        paths.add(RopePath.build(loop(new Vec3(0.5, 4.5, 0.5), new Vec3(0.5, 4.5, 20.5), new Vec3(0, 1, 0), 0.3f)));
        paths.add(RopePath.build(loop(new Vec3(0.5, 4.5, 0.5), new Vec3(6.5, 14.5, 20.5), new Vec3(0, 1, 0), 0.3f)));
        int index = 0;
        for (RopePath path : paths) {
            checkContinuous("horizontal #" + index, path, true);
            for (int k = 0; k <= SAMPLES; k++) {
                double s = path.cycle() * k / SAMPLES;
                Vec3 heading = path.heading(s);
                CableGripPose pose = CableGripPose.of(path.direction(s), heading);
                Vector3f forward = apply(pose.arm(), 0, 0, 1);
                double off = Math.toDegrees(Math.acos(Mth.clamp((forward.x * heading.x + forward.z * heading.z) / Math.max(heading.horizontalDistance(), 1e-9), -1, 1)));
                if (off > 0.5) throw new GameTestAssertException("horizontal #" + index + " arm is " + off + " deg off the heading at s=" + s);
                if (apply(pose.jaw(), 1, 0, 0).y > 1e-3 || apply(pose.jaw(), 1, 0, 0).y < -1e-3)
                    throw new GameTestAssertException("horizontal #" + index + " jaw rolled at s=" + s);
            }
            index++;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void oldCircuitsKeepTheirCableSide(GameTestHelper helper) {
        BlockPos pos = new BlockPos(5, 2, 5);
        RopeNode node = new RopeNode(pos, Vec3.atCenterOf(pos), new Vec3(0, 1, 0), 2, 1, true, 8, 0.8);
        CompoundTag tag = node.write();
        if (tag.contains("Side")) throw new GameTestAssertException("automatic side is saved: " + tag);
        if (RopeNode.read(tag).side() != null) throw new GameTestAssertException("a node saved without a side got one");
        helper.setBlock(pos, RopewaysBlocks.BULLWHEELS.get(DyeColor.YELLOW).get().defaultBlockState());
        if (!(helper.getBlockEntity(pos) instanceof BullwheelBlockEntity wheel)) throw new GameTestAssertException("no bullwheel");
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = wheel.saveWithFullMetadata(registries);
        saved.remove("CableSide");
        wheel.loadWithComponents(saved, registries);
        if (wheel.getCableSide() != CableSide.AUTO) throw new GameTestAssertException("old bullwheel got side " + wheel.getCableSide());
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
    public static void clearRemovesCarriersWithoutBlocks(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 4, 4), b = new BlockPos(4, 4, 16), grip = new BlockPos(6, 3, 10);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        carrier(helper, grip);
        RopeCircuit[] circuit = new RopeCircuit[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    circuit[0] = link(helper, a, b);
                    ((CableGripBlockEntity) helper.getBlockEntity(grip)).queueAssembly(null);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("carrier not assembled");
                })
                .thenExecute(() -> {
                    int removed = RopewaySavedData.get(helper.getLevel()).clear(helper.getLevel(), circuit[0]);
                    if (removed != 1) throw new GameTestAssertException("clear removed " + removed + " carriers");
                })
                .thenExecuteAfter(5, () -> {
                    if (!carriers(helper).isEmpty()) throw new GameTestAssertException("carrier still there");
                    if (!circuit[0].carriers().isEmpty()) throw new GameTestAssertException("circuit still holds carriers");
                    if (gripBlocks(helper) != 0) throw new GameTestAssertException("clear placed blocks back");
                    if (!helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(8)).isEmpty())
                        throw new GameTestAssertException("clear dropped items");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    public static void ironSeatReleasesAtNextStation(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 4, 1), b = new BlockPos(4, 4, 22), grip = new BlockPos(6, 3, 12), motor = a.below();
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        helper.setBlock(grip.below(), RopewaysBlocks.IRON_SEATS.get(DyeColor.RED).get().defaultBlockState());
        helper.setBlock(grip, RopewaysBlocks.CABLE_GRIPS.get(DyeColor.RED).get().defaultBlockState());
        Player[] rider = new Player[1];
        RopeCircuit[] circuit = new RopeCircuit[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    circuit[0] = link(helper, a, b);
                    ((CableGripBlockEntity) helper.getBlockEntity(grip)).queueAssembly(null);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("carrier not assembled");
                })
                .thenExecute(() -> {
                    RopewayContraptionEntity entity = carriers(helper).getFirst();
                    if (entity.getContraption().getSeats().isEmpty()) throw new GameTestAssertException("iron seat not on the contraption");
                    rider[0] = helper.makeMockPlayer(GameType.SURVIVAL);
                    rider[0].moveTo(entity.position());
                    entity.addSittingPassenger(rider[0], 0);
                    if (rider[0].getVehicle() != entity) throw new GameTestAssertException("player did not sit down");
                    ((CreativeMotorBlockEntity) helper.getBlockEntity(motor)).generatedSpeed.setValue(64);
                })
                .thenExecuteAfter(10, () -> {
                    if (rider[0].getVehicle() == null) throw new GameTestAssertException("released between stations");
                })
                .thenWaitUntil(() -> {
                    if (rider[0].getVehicle() != null) throw new GameTestAssertException("still seated");
                })
                .thenExecute(() -> {
                    RopewayContraptionEntity entity = carriers(helper).getFirst();
                    double toA = entity.position().distanceTo(Vec3.atCenterOf(helper.absolutePos(a)));
                    double toB = entity.position().distanceTo(Vec3.atCenterOf(helper.absolutePos(b)));
                    if (Math.min(toA, toB) > 6) throw new GameTestAssertException("released " + Math.min(toA, toB) + " blocks from a station");
                })
                .thenSucceed();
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

    private static BlockPos printerOnRope(GameTestHelper helper, RopeCircuit circuit, Vec3 near, Direction.Axis axis) {
        Vec3 target = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(near);
        BlockPos absolute = BlockPos.containing(circuit.path().point(circuit.path().closest(target, 4)));
        BlockPos local = absolute.subtract(helper.absolutePos(BlockPos.ZERO));
        helper.setBlock(local, RopewaysBlocks.CABLE_CAR_PRINTER.get().defaultBlockState().setValue(CableCarPrinterBlock.AXIS, axis));
        return local;
    }

    private static CableCarPrinterBlockEntity printer(GameTestHelper helper, BlockPos pos) {
        return (CableCarPrinterBlockEntity) helper.getBlockEntity(pos);
    }

    private static long pointNodes(RopeCircuit circuit) {
        return circuit.nodes().stream().filter(n -> n.radius() <= 0).count();
    }

    private static net.minecraft.world.level.block.entity.ChestBlockEntity stockedChest(GameTestHelper helper, BlockPos pos, int count) {
        helper.setBlock(pos, Blocks.CHEST);
        var inventory = (net.minecraft.world.level.block.entity.ChestBlockEntity) helper.getBlockEntity(pos);
        inventory.setItem(0, new ItemStack(Blocks.OAK_PLANKS, count));
        inventory.setItem(1, new ItemStack(RopewaysBlocks.CABLE_GRIPS.get(DyeColor.RED).get(), count));
        return inventory;
    }

    @GameTest(template = "empty", timeoutTicks = 1600)
    public static void printerBuildsAndDismantlesCableCars(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 6, 4), b = new BlockPos(16, 6, 4), grip = new BlockPos(10, 3, 4);
        BlockPos motor = a.north();
        bullwheel(helper, a, Direction.Axis.Z);
        bullwheel(helper, b, Direction.Axis.Z);
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.SOUTH));
        carrier(helper, grip);
        RopeCircuit[] circuit = new RopeCircuit[1];
        BlockPos[] printer = new BlockPos[1];
        net.minecraft.world.level.block.entity.ChestBlockEntity[] chest = new net.minecraft.world.level.block.entity.ChestBlockEntity[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    ((CreativeMotorBlockEntity) helper.getBlockEntity(motor)).generatedSpeed.setValue(64);
                    circuit[0] = link(helper, a, b);
                    ((CableGripBlockEntity) helper.getBlockEntity(grip)).queueAssembly(null);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("model not assembled");
                })
                .thenExecute(() -> {
                    printer[0] = printerOnRope(helper, circuit[0], new Vec3(7.5, 3.5, 4.5), Direction.Axis.X);
                    chest[0] = stockedChest(helper, printer[0].south(), 10);
                })
                .thenWaitUntil(() -> {
                    if (!printer(helper, printer[0]).aligned()) throw new GameTestAssertException("printer not aligned");
                    if (pointNodes(circuit[0]) != 2) throw new GameTestAssertException("cable not pulled through the printer");
                })
                .thenExecute(() -> printer(helper, printer[0]).target.setValue(3))
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 3) throw new GameTestAssertException("printer built " + (carriers(helper).size() - 1) + " of 2 cable cars");
                })
                .thenExecute(() -> {
                    var inventory = chest[0];
                    if (inventory.getItem(0).getCount() != 8 || inventory.getItem(1).getCount() != 8)
                        throw new GameTestAssertException("wrong materials used: " + inventory.getItem(0) + ", " + inventory.getItem(1));
                    if (printer(helper, printer[0]).preview().size() != 3)
                        throw new GameTestAssertException("preview does not show 3 cable cars");
                    printer(helper, printer[0]).target.setValue(1);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("printer left " + carriers(helper).size() + " cable cars");
                })
                .thenExecute(() -> {
                    int planks = 0, grips = 0;
                    for (int slot = 0; slot < chest[0].getContainerSize(); slot++) {
                        ItemStack stack = chest[0].getItem(slot);
                        if (stack.is(Blocks.OAK_PLANKS.asItem())) planks += stack.getCount();
                        if (stack.is(RopewaysBlocks.CABLE_GRIPS.get(DyeColor.RED).get().asItem())) grips += stack.getCount();
                    }
                    if (planks != 10 || grips != 10) throw new GameTestAssertException("materials not returned: " + planks + " planks, " + grips + " grips");
                    helper.setBlock(printer[0], Blocks.AIR);
                })
                .thenExecuteAfter(2, () -> {
                    if (pointNodes(circuit[0]) != 0) throw new GameTestAssertException("cable still bent through a removed printer");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void cableObserverPowersWhileAGripPasses(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 6, 4), b = new BlockPos(16, 6, 4), grip = new BlockPos(10, 3, 4);
        BlockPos motor = a.north();
        bullwheel(helper, a, Direction.Axis.Z);
        bullwheel(helper, b, Direction.Axis.Z);
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.SOUTH));
        carrier(helper, grip);
        RopeCircuit[] circuit = new RopeCircuit[1];
        BlockPos[] observer = new BlockPos[1];
        int[] pulses = new int[1];
        boolean[] last = new boolean[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    ((CreativeMotorBlockEntity) helper.getBlockEntity(motor)).generatedSpeed.setValue(64);
                    circuit[0] = link(helper, a, b);
                    ((CableGripBlockEntity) helper.getBlockEntity(grip)).queueAssembly(null);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("carrier not assembled");
                })
                .thenExecute(() -> {
                    Vec3 target = Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)).add(new Vec3(7.5, 3.5, 4.5));
                    BlockPos absolute = BlockPos.containing(circuit[0].path().point(circuit[0].path().closest(target, 4)));
                    observer[0] = absolute.subtract(helper.absolutePos(BlockPos.ZERO));
                    helper.setBlock(observer[0], RopewaysBlocks.CABLE_OBSERVER.get().defaultBlockState().setValue(CableObserverBlock.AXIS, Direction.Axis.X));
                })
                .thenWaitUntil(() -> {
                    if (!helper.getBlockState(observer[0]).getValue(CableObserverBlock.ACTIVE)) throw new GameTestAssertException("observer not aligned");
                    if (pointNodes(circuit[0]) != 2) throw new GameTestAssertException("cable not pulled through the observer");
                })
                .thenWaitUntil(() -> {
                    boolean powered = helper.getBlockState(observer[0]).getValue(CableObserverBlock.POWERED);
                    if (powered && !last[0]) pulses[0]++;
                    last[0] = powered;
                    if (pulses[0] < 2 || powered) throw new GameTestAssertException("observer pulsed " + pulses[0] + " times");
                })
                .thenExecute(() -> {
                    helper.setBlock(observer[0], Blocks.AIR);
                })
                .thenExecuteAfter(2, () -> {
                    if (pointNodes(circuit[0]) != 0) throw new GameTestAssertException("cable still bent through a removed observer");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void cableSignalLinkSendsAlongTheLine(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 6, 4), b = new BlockPos(16, 6, 4);
        BlockPos transmitter = a.north(), receiver = b.north(), source = transmitter.west();
        bullwheel(helper, a, Direction.Axis.Z);
        bullwheel(helper, b, Direction.Axis.Z);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    link(helper, a, b);
                    helper.setBlock(transmitter, RopewaysBlocks.CABLE_SIGNAL_LINK.get().defaultBlockState().setValue(CableSignalLinkBlock.FACING, Direction.NORTH));
                    helper.setBlock(receiver, RopewaysBlocks.CABLE_SIGNAL_LINK.get().defaultBlockState()
                            .setValue(CableSignalLinkBlock.FACING, Direction.NORTH).setValue(CableSignalLinkBlock.RECEIVER, true));
                })
                .thenExecuteAfter(5, () -> {
                    if (helper.getBlockState(receiver).getValue(CableSignalLinkBlock.POWERED)) throw new GameTestAssertException("receiver powered without input");
                    helper.setBlock(source, Blocks.REDSTONE_BLOCK);
                })
                .thenWaitUntil(() -> {
                    if (!helper.getBlockState(receiver).getValue(CableSignalLinkBlock.POWERED)) throw new GameTestAssertException("signal did not reach the other station");
                    if (((CableSignalLinkBlockEntity) helper.getBlockEntity(receiver)).received() != 15) throw new GameTestAssertException("wrong strength");
                })
                .thenExecute(() -> {
                    LinkBehaviour frequencies = BlockEntityBehaviour.get(helper.getLevel(), helper.absolutePos(transmitter), LinkBehaviour.TYPE);
                    frequencies.setFrequency(true, new ItemStack(Items.DIAMOND));
                })
                .thenWaitUntil(() -> {
                    if (helper.getBlockState(receiver).getValue(CableSignalLinkBlock.POWERED)) throw new GameTestAssertException("receiver ignores frequencies");
                })
                .thenExecute(() -> {
                    LinkBehaviour frequencies = BlockEntityBehaviour.get(helper.getLevel(), helper.absolutePos(receiver), LinkBehaviour.TYPE);
                    frequencies.setFrequency(true, new ItemStack(Items.DIAMOND));
                })
                .thenWaitUntil(() -> {
                    if (!helper.getBlockState(receiver).getValue(CableSignalLinkBlock.POWERED)) throw new GameTestAssertException("matching frequencies not received");
                })
                .thenExecute(() -> helper.setBlock(source, Blocks.AIR))
                .thenWaitUntil(() -> {
                    if (helper.getBlockState(receiver).getValue(CableSignalLinkBlock.POWERED)) throw new GameTestAssertException("receiver stayed on");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void cabinSignalsShareTheLine(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 6, 4), b = new BlockPos(16, 6, 4), cabinLink = new BlockPos(20, 2, 20);
        bullwheel(helper, a, Direction.Axis.Z);
        bullwheel(helper, b, Direction.Axis.Z);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    RopeCircuit circuit = link(helper, a, b);
                    RopewaySavedData data = RopewaySavedData.get(helper.getLevel());
                    Frequency none = Frequency.EMPTY;
                    CableSignals.Anchor cabin = CableSignals.Anchor.cabin(circuit.id());
                    CableSignals.Anchor station = CableSignals.Anchor.wheel(helper.absolutePos(b));
                    BlockPos cabinPos = helper.absolutePos(cabinLink);
                    data.transmitSignal(cabinPos, cabin, none, none, 9);
                    if (data.receivedSignal(station, none, none) != 9) throw new GameTestAssertException("station did not receive the cabin signal");
                    data.removeSignal(cabinPos);
                    data.transmitSignal(helper.absolutePos(a.north()), CableSignals.Anchor.wheel(helper.absolutePos(a)), none, none, 6);
                    if (data.receivedSignal(cabin, none, none) != 6) throw new GameTestAssertException("cabin did not receive the station signal");
                    if (data.receivedSignal(CableSignals.Anchor.cabin(UUID.randomUUID()), none, none) != 0)
                        throw new GameTestAssertException("a cabin on another line received the signal");
                    data.removeSignal(helper.absolutePos(a.north()));
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 4000)
    public static void printerFillsTheCableToCapacity(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 6, 4), b = new BlockPos(16, 6, 4), grip = new BlockPos(10, 3, 4);
        BlockPos motor = a.north();
        bullwheel(helper, a, Direction.Axis.Z);
        bullwheel(helper, b, Direction.Axis.Z);
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.SOUTH));
        carrier(helper, grip);
        RopeCircuit[] circuit = new RopeCircuit[1];
        BlockPos[] printer = new BlockPos[1];
        int[] capacity = new int[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    ((CreativeMotorBlockEntity) helper.getBlockEntity(motor)).generatedSpeed.setValue(128);
                    circuit[0] = link(helper, a, b);
                    ((CableGripBlockEntity) helper.getBlockEntity(grip)).queueAssembly(null);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("model not assembled");
                })
                .thenExecute(() -> {
                    printer[0] = printerOnRope(helper, circuit[0], new Vec3(7.5, 3.5, 4.5), Direction.Axis.X);
                    stockedChest(helper, printer[0].south(), 64);
                })
                .thenWaitUntil(() -> {
                    if (!printer(helper, printer[0]).aligned()) throw new GameTestAssertException("printer not aligned");
                })
                .thenExecute(() -> {
                    var only = circuit[0].carriers().values().iterator().next();
                    capacity[0] = circuit[0].capacity(only.halfLength());
                    if (capacity[0] < 4) throw new GameTestAssertException("capacity only " + capacity[0]);
                    printer(helper, printer[0]).target.setValue(capacity[0]);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != capacity[0])
                        throw new GameTestAssertException("printer reached " + carriers(helper).size() + " of " + capacity[0] + " cable cars");
                })
                .thenExecuteAfter(40, () -> {
                    if (circuit[0].carriers().size() != capacity[0])
                        throw new GameTestAssertException("circuit holds " + circuit[0].carriers().size() + " carriers");
                    LOGGER.info("[ropeways-test] printer filled {} cable cars", capacity[0]);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 1800)
    public static void printerAtStationFillsASlowLine(GameTestHelper helper) {
        BlockPos a = new BlockPos(6, 4, 6), b = new BlockPos(6, 4, 20), grip = new BlockPos(8, 3, 13);
        BlockPos motor = a.below(), printerPos = new BlockPos(6, 4, 4);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        carrier(helper, grip);
        RopeCircuit[] circuit = new RopeCircuit[1];
        long[] tick = new long[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    ((CreativeMotorBlockEntity) helper.getBlockEntity(motor)).generatedSpeed.setValue(16);
                    circuit[0] = link(helper, a, b);
                    ((CableGripBlockEntity) helper.getBlockEntity(grip)).queueAssembly(null);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("model not assembled");
                })
                .thenExecute(() -> {
                    helper.setBlock(printerPos, RopewaysBlocks.CABLE_CAR_PRINTER.get().defaultBlockState().setValue(CableCarPrinterBlock.AXIS, Direction.Axis.X));
                    stockedChest(helper, printerPos.north(), 64);
                })
                .thenWaitUntil(() -> {
                    if (!printer(helper, printerPos).aligned()) throw new GameTestAssertException("printer not aligned");
                })
                .thenExecute(() -> printer(helper, printerPos).target.setValue(4))
                .thenWaitUntil(() -> {
                    tick[0]++;
                    if (carriers(helper).size() != 4) throw new GameTestAssertException("printer reached " + carriers(helper).size() + " of 4");
                })
                .thenExecute(() -> {
                    LOGGER.info("[ropeways-test] slow line filled after {} ticks", tick[0]);
                    tick[0] = 0;
                    printer(helper, printerPos).target.setValue(1);
                })
                .thenWaitUntil(() -> {
                    tick[0]++;
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("printer left " + carriers(helper).size() + " of 1");
                })
                .thenExecute(() -> LOGGER.info("[ropeways-test] slow line emptied after {} ticks", tick[0]))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void printerAtStationNeedsTheMiddleOfASide(GameTestHelper helper) {
        BlockPos a = new BlockPos(6, 4, 6), b = new BlockPos(6, 4, 18);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        BlockPos middle = new BlockPos(6, 4, 4), corner = new BlockPos(4, 4, 4), crossed = new BlockPos(8, 4, 6);
        RopeCircuit[] circuit = new RopeCircuit[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    circuit[0] = link(helper, a, b);
                    helper.setBlock(middle, RopewaysBlocks.CABLE_CAR_PRINTER.get().defaultBlockState().setValue(CableCarPrinterBlock.AXIS, Direction.Axis.X));
                    helper.setBlock(corner, RopewaysBlocks.CABLE_CAR_PRINTER.get().defaultBlockState().setValue(CableCarPrinterBlock.AXIS, Direction.Axis.X));
                    helper.setBlock(crossed, RopewaysBlocks.CABLE_CAR_PRINTER.get().defaultBlockState().setValue(CableCarPrinterBlock.AXIS, Direction.Axis.X));
                })
                .thenExecuteAfter(25, () -> {
                    if (!printer(helper, middle).aligned()) throw new GameTestAssertException("printer at the middle of the side is not aligned");
                    if (printer(helper, corner).aligned()) throw new GameTestAssertException("printer at the corner is aligned");
                    if (printer(helper, crossed).aligned()) throw new GameTestAssertException("printer across the cable is aligned");
                    if (pointNodes(circuit[0]) != 0) throw new GameTestAssertException("station printer changed the cable");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void printerCopiesShowEmptyTanks(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 6, 4), b = new BlockPos(16, 6, 4), grip = new BlockPos(10, 3, 4);
        bullwheel(helper, a, Direction.Axis.Z);
        bullwheel(helper, b, Direction.Axis.Z);
        helper.setBlock(grip, RopewaysBlocks.CABLE_GRIPS.get(DyeColor.RED).get().defaultBlockState());
        helper.setBlock(grip.below(), AllBlocks.FLUID_TANK.getDefaultState());
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var tank = (com.simibubi.create.content.fluids.tank.FluidTankBlockEntity) helper.getBlockEntity(grip.below());
                    tank.getTankInventory().fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
                    link(helper, a, b);
                    ((CableGripBlockEntity) helper.getBlockEntity(grip)).queueAssembly(null);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("model not assembled");
                })
                .thenExecute(() -> {
                    RopewayContraptionEntity original = carriers(helper).getFirst();
                    if (original.getContraption().getStorage().getFluids().getFluidInTank(0).getAmount() != 4000)
                        throw new GameTestAssertException("original lost its water");
                    RopewayContraptionEntity copy = RopewayContraptionEntity.fromTemplate(helper.getLevel(), original.template(), List.of(), new double[0]);
                    var contraption = copy.getContraption();
                    if (!contraption.getStorage().getFluids().getFluidInTank(0).isEmpty())
                        throw new GameTestAssertException("copy holds fluid");
                    for (var info : contraption.getBlocks().values()) {
                        if (info.nbt() == null || !(net.minecraft.world.level.block.entity.BlockEntity.loadStatic(info.pos(), info.state(), info.nbt(), helper.getLevel().registryAccess())
                                instanceof com.simibubi.create.content.fluids.tank.FluidTankBlockEntity tank)) continue;
                        if (!tank.getTankInventory().getFluid().isEmpty())
                            throw new GameTestAssertException("copy still renders " + tank.getTankInventory().getFluid().getAmount() + " mB");
                    }
                    var spawn = contraption.writeNBT(helper.getLevel().registryAccess(), true);
                    if (spawn.toString().contains("minecraft:water"))
                        throw new GameTestAssertException("copy sends water to clients");
                    for (var info : contraption.getBlocks().values()) {
                        if (!AllBlocks.FLUID_TANK.has(info.state())) continue;
                        var tankTag = ((net.liukrast.ropeways.world.entity.RopewayContraption) contraption).updateTags().get(info.pos());
                        if (tankTag == null || !tankTag.contains("Controller"))
                            throw new GameTestAssertException("copy lost the tank controller: " + tankTag);
                    }
                    if (original.getContraption().getStorage().getFluids().getFluidInTank(0).getAmount() != 4000)
                        throw new GameTestAssertException("template drained the original");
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

    @GameTest(template = "empty")
    public static void guideWheelsFollowTheChosenCableSide(GameTestHelper helper) {
        Vec3 x = new Vec3(1, 0, 0);
        for (Direction side : new Direction[]{Direction.DOWN, Direction.UP}) {
            List<RopeNode> nodes = List.of(
                    stationWheel(new BlockPos(0, 9, 17), 4),
                    stationWheel(new BlockPos(0, 7, 11), 2, side),
                    stationWheel(new BlockPos(0, 7, 6), 2, side),
                    new RopeNode(new BlockPos(0, 5, 3), new Vec3(0.5, 5.5, 3.5), x.scale(-1), 0.5, 1, false, 0, 0),
                    new RopeNode(new BlockPos(1, 4, 0), new Vec3(1.5, 4.5, 0.5), new Vec3(-0.9781476, 0, -0.2079117), 0.5, 1, false, 0, 0));
            int[] windings = RopeGeometry.windings(nodes, false);
            for (int i = 1; i <= 2; i++) {
                RopeGeometry.Wrap wrap = RopeGeometry.wrap(nodes.get(i - 1), nodes.get(i), nodes.get(i + 1), windings[i]);
                double centre = nodes.get(i).center().y;
                double mid = wrap.arcPoint(0.5).y - centre;
                if (side == Direction.DOWN ? mid >= 0 : mid <= 0)
                    throw new GameTestAssertException("cable is not on the " + side + " side of station bullwheel " + i);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chosenCableSideIgnoresLinkDirection(GameTestHelper helper) {
        Vec3 x = new Vec3(1, 0, 0);
        List<RopeNode> line = List.of(
                new RopeNode(new BlockPos(0, 9, 30), new Vec3(0.5, 9.5, 30.5), x.scale(-1), 0.3125, 1, false, 0, 0),
                new RopeNode(new BlockPos(0, 8, 15), new Vec3(0.5, 8.5, 15.5), x.scale(-1), 0.3125, 1, false, 0, 0),
                stationWheel(new BlockPos(0, 9, 0), 4),
                stationWheel(new BlockPos(0, 7, 6), 2, Direction.DOWN),
                stationWheel(new BlockPos(0, 7, 11), 2, Direction.DOWN),
                new RopeNode(new BlockPos(0, 7, 15), new Vec3(0.5, 7.5, 15.5), x.scale(-1), 0.5, 1, false, 0, 0),
                new RopeNode(new BlockPos(0, 7, 15), new Vec3(0.825, 6.866, 17.193), new Vec3(-0.9785, 0, -0.2063), 0.5, 1, false, 0, 0, true),
                new RopeNode(new BlockPos(0, 7, 15), new Vec3(0.379, 7.676, 18.839), new Vec3(-0.9616, 0, -0.2745), 0.5, 1, false, 0, 0, true),
                new RopeNode(new BlockPos(-1, 9, 20), new Vec3(-0.5, 9.5, 20.5), new Vec3(-0.9877, 0, -0.1564), 0.5, 1, false, 0, 0),
                new RopeNode(new BlockPos(0, 8, 30), new Vec3(0.5, 8.5, 30.5), x.scale(-1), 0.3125, 1, false, 0, 0));
        List<RopeNode> reversed = new ArrayList<>(line);
        java.util.Collections.reverse(reversed);
        for (List<RopeNode> nodes : List.of(line, reversed)) {
            for (boolean closed : new boolean[]{false, true}) {
                int[] windings = RopeGeometry.windings(nodes, closed);
                for (int i = 0; i < nodes.size(); i++) {
                    RopeNode node = nodes.get(i);
                    if (!node.driver() || node.radius() != 2) continue;
                    RopeGeometry.Wrap wrap = RopeGeometry.wrap(nodes.get(i - 1), node, nodes.get(i + 1), windings[i]);
                    if (wrap.in().y >= node.center().y || wrap.out().y >= node.center().y)
                        throw new GameTestAssertException("cable passes over guide wheel z=" + node.pos().getZ()
                                + (nodes == line ? "" : " (reversed links)") + (closed ? " in a closed loop" : ""));
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void returnWheelOnTheFarSideIsWrapped(GameTestHelper helper) {
        List<RopeNode> nodes = List.of(
                new RopeNode(new BlockPos(2, 0, 9), new Vec3(2.5, 0.5, 9.5), new Vec3(-0.707, 0, 0.707), 0.3125, 1, false, 0, 0),
                new RopeNode(new BlockPos(2, 0, 9), new Vec3(1.265, -0.013, 8.333), new Vec3(-0.677, 0, 0.736), 0.3125, 1, false, 0, 0, true),
                new RopeNode(new BlockPos(2, 0, 9), new Vec3(0.064, 0.313, 7.134), new Vec3(-0.754, 0, 0.656), 0.3125, 1, false, 0, 0, true),
                new RopeNode(new BlockPos(-1, 0, 5), new Vec3(-0.929, 0.5, 5.758), new Vec3(-0.857, 0, 0.515), 0.3125, 1, false, 0, 0),
                new RopeNode(BlockPos.ZERO, new Vec3(0.5, 0.5, 0.5), new Vec3(0, 1, 0), 4, 1, true, 8, 1.6, false, Direction.NORTH),
                new RopeNode(new BlockPos(6, 0, 1), new Vec3(6.5, 0.5, 1.5), new Vec3(0.857, 0, -0.515), 0.3125, 1, false, 0, 0),
                new RopeNode(new BlockPos(8, 0, 5), new Vec3(7.122, 0.317, 2.866), new Vec3(0.944, 0, -0.33), 0.3125, 1, false, 0, 0, true),
                new RopeNode(new BlockPos(8, 0, 5), new Vec3(7.640, -0.007, 4.276), new Vec3(0.906, 0, -0.424), 0.3125, 1, false, 0, 0, true),
                new RopeNode(new BlockPos(8, 0, 5), new Vec3(8.5, 0.5, 5.5), new Vec3(0.707, 0, -0.707), 0.3125, 1, false, 0, 0));
        List<RopeNode> reversed = new ArrayList<>(nodes);
        java.util.Collections.reverse(reversed);
        for (List<RopeNode> list : List.of(nodes, reversed)) {
            int[] windings = RopeGeometry.windings(list, false);
            RopeGeometry.Wrap wrap = RopeGeometry.wrap(list.get(3), list.get(4), list.get(5), windings[4]);
            if (wrap.angle() < Math.toRadians(150))
                throw new GameTestAssertException("cable wraps the return wheel only " + Math.round(Math.toDegrees(wrap.angle())) + " deg"
                        + (list == nodes ? "" : " (reversed links)"));
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void renderedChosenCableSide(GameTestHelper helper) {
        stationGuideWheelsRender(helper, false);
    }

    @GameTest(template = "empty")
    public static void renderedChosenCableSideReversed(GameTestHelper helper) {
        stationGuideWheelsRender(helper, true);
    }

    private static void stationGuideWheelsRender(GameTestHelper helper, boolean reversed) {
        BlockPos upper = new BlockPos(4, 7, 18), big = new BlockPos(4, 8, 3), first = new BlockPos(4, 6, 9), second = new BlockPos(4, 6, 14);
        BlockPos exit = new BlockPos(4, 6, 18), climb = new BlockPos(4, 8, 22);
        helper.setBlock(big, RopewaysBlocks.BULLWHEELS.get(DyeColor.RED).get().defaultBlockState()
                .setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X).setValue(BullwheelBlock.SIZE, BullwheelSize.LARGE));
        bullwheel(helper, first, Direction.Axis.X);
        bullwheel(helper, second, Direction.Axis.X);
        for (BlockPos pos : List.of(upper, exit, climb)) sheave(helper, pos, SheaveFacing.EAST);
        List<BlockPos> chain = new ArrayList<>(List.of(upper, big, first, second, exit, climb));
        if (reversed) java.util.Collections.reverse(chain);
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    for (int i = 0; i + 1 < chain.size(); i++) linkOneWay(helper, chain.get(i), chain.get(i + 1));
                    Player player = helper.makeMockPlayer(GameType.CREATIVE);
                    for (BlockPos pos : List.of(first, second))
                        ((BullwheelBlockEntity) helper.getBlockEntity(pos)).getSettings()
                                .applyFromClient(player, "cable_side", StringTag.valueOf("down"), helper.getLevel().registryAccess());
                    RopeChains.invalidate();
                    for (BlockPos pos : List.of(first, second)) {
                        RopeGeometry.Wrap wrap = RopeChains.wrap(helper.getLevel(), RopeLinkBehaviour.get(helper.getLevel(), helper.absolutePos(pos)));
                        double centre = helper.absolutePos(pos).getY() + 0.5;
                        if (wrap == null || wrap.in().y >= centre || wrap.out().y >= centre)
                            throw new GameTestAssertException("cable drawn over guide wheel " + pos + (reversed ? " (reversed links)" : ""));
                    }
                })
                .thenSucceed();
    }

    private static RopeNode stationWheel(BlockPos pos, double radius) {
        return stationWheel(pos, radius, null);
    }

    private static RopeNode stationWheel(BlockPos pos, double radius, @Nullable Direction side) {
        return new RopeNode(pos, Vec3.atCenterOf(pos), new Vec3(1, 0, 0), radius, 1, true, 8, radius * 0.4, false, side);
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
    public static void sneakWrenchRemovesCableIntoInventory(GameTestHelper helper) {
        BlockPos a = new BlockPos(3, 4, 3), b = new BlockPos(13, 4, 3);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    BlockPos aa = helper.absolutePos(a), ba = helper.absolutePos(b);
                    RopeLinkBehaviour.get(level, aa).linkTo(RopeLinkBehaviour.get(level, ba), 5);
                    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                    player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                    UseOnContext context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(aa), Direction.UP, aa, false));
                    if (RopeConnectionHandler.sneakWrench(context) != InteractionResult.SUCCESS)
                        throw new GameTestAssertException("sneak wrench did not act on a linked bullwheel");
                    RopeLinkBehaviour link = RopeLinkBehaviour.get(level, aa);
                    if (link == null || link.getNext() != null || link.getPrev() != null)
                        throw new GameTestAssertException("cable survived the sneak wrench");
                    int cables = player.getInventory().countItem(RopewaysItems.CABLE.get());
                    if (cables != 5) throw new GameTestAssertException("got " + cables + " cables back, expected 5");
                    if (RopeConnectionHandler.sneakWrench(context) != InteractionResult.PASS)
                        throw new GameTestAssertException("sneak wrench on a bare bullwheel should fall back to dismantling");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sheaveCurveGirdersCostAndDrop(GameTestHelper helper) {
        BlockPos s1 = new BlockPos(3, 4, 3), s2 = new BlockPos(11, 4, 10);
        sheave(helper, s1, SheaveFacing.NORTH);
        sheave(helper, s2, SheaveFacing.EAST);
        int[] cost = new int[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    BlockPos s1a = helper.absolutePos(s1), s2a = helper.absolutePos(s2);
                    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                    ItemStack stack = new ItemStack(RopewaysBlocks.SHEAVE.get(), 64);
                    stack.set(RopewaysDataComponentTypes.SHEAVE_CURVE_FROM, s1a);
                    ItemStack girders = AllBlocks.METAL_GIRDER.asStack(64);
                    player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                    player.setItemInHand(InteractionHand.OFF_HAND, girders);
                    SheaveCurveHandler.Attempt attempt = SheaveCurveHandler.attempt(level, s1a, s2a, level.getBlockState(s2a));
                    cost[0] = attempt.girderCost();
                    if (cost[0] < 1) throw new GameTestAssertException("girders are free");
                    if (!attempt.girdersAffordable(player, girders)) throw new GameTestAssertException("64 girders are not enough");
                    if (attempt.girdersAffordable(player, girders.copyWithCount(cost[0] - 1)))
                        throw new GameTestAssertException("too few girders accepted");
                    SheaveCurveHandler.connect(level, s2a, stack, player);
                    if (girders.getCount() != 64 - cost[0])
                        throw new GameTestAssertException("curve took " + (64 - girders.getCount()) + " girders, expected " + cost[0]);
                    if (!SheaveCurveBehaviour.get(level, s1a).supported(s2a)) throw new GameTestAssertException("curve has no girder");
                    RopeLinkBehaviour l1 = RopeLinkBehaviour.get(level, s1a);
                    if (s2a.equals(l1.getNext())) l1.unlinkNext(s1a);
                    else l1.unlinkPrev(s1a);
                })
                .thenExecuteAfter(1, () -> {
                    var level = helper.getLevel();
                    int dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(s1)).inflate(2)).stream()
                            .filter(e -> AllBlocks.METAL_GIRDER.isIn(e.getItem()))
                            .mapToInt(e -> e.getItem().getCount()).sum();
                    if (dropped != cost[0]) throw new GameTestAssertException("dropped " + dropped + " girders, expected " + cost[0]);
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

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void cableCarControlsSendAPulse(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 6, 4), b = new BlockPos(16, 6, 4);
        BlockPos button = a.north(), receiver = b.north();
        bullwheel(helper, a, Direction.Axis.Z);
        bullwheel(helper, b, Direction.Axis.Z);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    link(helper, a, b);
                    helper.setBlock(button, RopewaysBlocks.CABLE_CAR_CONTROLS.get().defaultBlockState().setValue(CableCarControlsBlock.FACING, Direction.NORTH));
                    helper.setBlock(receiver, RopewaysBlocks.CABLE_SIGNAL_LINK.get().defaultBlockState()
                            .setValue(CableSignalLinkBlock.FACING, Direction.NORTH).setValue(CableSignalLinkBlock.RECEIVER, true));
                })
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    BlockPos pos = helper.absolutePos(button);
                    level.getBlockState(pos).useWithoutItem(level, helper.makeMockPlayer(GameType.SURVIVAL),
                            new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
                })
                .thenExecuteAfter(3, () -> {
                    if (!helper.getBlockState(receiver).getValue(CableSignalLinkBlock.POWERED))
                        throw new GameTestAssertException("receiver not powered by the button");
                })
                .thenExecuteAfter(RopewaysConfig.controlsPulse() + 5, () -> {
                    if (helper.getBlockState(button).getValue(CableCarControlsBlock.POWERED))
                        throw new GameTestAssertException("button stayed pressed");
                    if (helper.getBlockState(receiver).getValue(CableSignalLinkBlock.POWERED))
                        throw new GameTestAssertException("receiver still powered after the pulse");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void cabinControlsSendAPulseAlongTheLine(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 6, 4), b = new BlockPos(16, 6, 4), grip = new BlockPos(10, 3, 4), receiver = b.north();
        bullwheel(helper, a, Direction.Axis.Z);
        bullwheel(helper, b, Direction.Axis.Z);
        carrier(helper, grip);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    link(helper, a, b);
                    helper.setBlock(receiver, RopewaysBlocks.CABLE_SIGNAL_LINK.get().defaultBlockState()
                            .setValue(CableSignalLinkBlock.FACING, Direction.NORTH).setValue(CableSignalLinkBlock.RECEIVER, true));
                    ((CableGripBlockEntity) helper.getBlockEntity(grip)).queueAssembly(null);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("cabin not assembled");
                })
                .thenExecuteAfter(5, () -> {
                    if (helper.getBlockState(receiver).getValue(CableSignalLinkBlock.POWERED)) throw new GameTestAssertException("receiver powered before the press");
                    ContraptionLinkPulses.press(helper.getLevel(), carriers(helper).getFirst(), BlockPos.ZERO, null);
                })
                .thenExecuteAfter(3, () -> {
                    if (!helper.getBlockState(receiver).getValue(CableSignalLinkBlock.POWERED))
                        throw new GameTestAssertException("station did not receive the cabin controls");
                })
                .thenExecuteAfter(RopewaysConfig.controlsPulse() + 5, () -> {
                    if (helper.getBlockState(receiver).getValue(CableSignalLinkBlock.POWERED))
                        throw new GameTestAssertException("station still powered after the pulse");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void placedCableCarControlsPowerNeighbours(GameTestHelper helper) {
        BlockPos button = new BlockPos(2, 2, 2), lamp = button.east(), behind = button.south(), behindLamp = behind.south();
        helper.setBlock(behind, Blocks.STONE);
        helper.setBlock(behindLamp, Blocks.REDSTONE_LAMP);
        helper.setBlock(button, RopewaysBlocks.CABLE_CAR_CONTROLS.get().defaultBlockState().setValue(CableCarControlsBlock.FACING, Direction.NORTH));
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        Runnable click = () -> {
            var level = helper.getLevel();
            BlockPos pos = helper.absolutePos(button);
            level.getBlockState(pos).useWithoutItem(level, helper.makeMockPlayer(GameType.SURVIVAL),
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        };
        helper.startSequence()
                .thenExecuteAfter(2, click)
                .thenExecuteAfter(2, () -> {
                    if (!helper.getBlockState(lamp).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT))
                        throw new GameTestAssertException("button did not power the lamp next to it");
                    if (!helper.getBlockState(behindLamp).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT))
                        throw new GameTestAssertException("button did not strongly power the block it is attached to");
                })
                .thenExecuteAfter(RopewaysConfig.controlsPulse() + 6, () -> {
                    if (helper.getBlockState(button).getValue(CableCarControlsBlock.POWERED))
                        throw new GameTestAssertException("button stayed pressed");
                    var controls = (net.liukrast.ropeways.world.level.block.entity.CableCarControlsBlockEntity) helper.getBlockEntity(button);
                    var mode = controls.getBehaviour(com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour.TYPE);
                    ((com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour) mode).setValue(1);
                })
                .thenExecuteAfter(2, click)
                .thenExecuteAfter(RopewaysConfig.controlsPulse() + 6, () -> {
                    if (!helper.getBlockState(button).getValue(CableCarControlsBlock.POWERED))
                        throw new GameTestAssertException("lever did not stay on");
                    if (!helper.getBlockState(lamp).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT))
                        throw new GameTestAssertException("lever does not power the lamp");
                })
                .thenExecute(click)
                .thenExecuteAfter(6, () -> {
                    if (helper.getBlockState(button).getValue(CableCarControlsBlock.POWERED))
                        throw new GameTestAssertException("lever did not turn off");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void valueBoxesCanBeClicked(GameTestHelper helper) {
        BlockPos grip = new BlockPos(6, 2, 2);
        List<BlockPos> positions = new ArrayList<>(List.of(grip));
        int x = 2;
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockPos controls = new BlockPos(x, 2, 8);
            x += 3;
            helper.setBlock(controls, RopewaysBlocks.CABLE_CAR_CONTROLS.get().defaultBlockState().setValue(CableCarControlsBlock.FACING, facing));
            positions.add(controls);
        }
        helper.setBlock(grip, RopewaysBlocks.CABLE_GRIPS.get(DyeColor.WHITE).get().defaultBlockState());
        StringBuilder report = new StringBuilder();
        for (BlockPos local : positions) {
            BlockPos pos = helper.absolutePos(local);
            var be = (com.simibubi.create.foundation.blockEntity.SmartBlockEntity) helper.getLevel().getBlockEntity(pos);
            for (var behaviour : be.getAllBehaviours()) {
                if (!(behaviour instanceof com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour value)) continue;
                for (Direction face : Direction.Plane.HORIZONTAL) {
                    var slot = value.getSlotPositioning();
                    if (slot instanceof com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform.Sided sided) {
                        if (face.getAxis() != Direction.Axis.Z) continue;
                        sided.fromSide(face);
                    } else if (face != be.getBlockState().getValue(CableCarControlsBlock.FACING)) continue;
                    Vec3 offset = slot.getLocalOffset(helper.getLevel(), pos, be.getBlockState());
                    Vec3 target = Vec3.atLowerCornerOf(pos).add(offset);
                    Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
                    var hit = helper.getLevel().clip(new net.minecraft.world.level.ClipContext(target.add(normal.scale(2)), target.subtract(normal.scale(0.5)),
                            net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                    report.append(local).append(' ').append(face).append(" offset=").append(offset.scale(16)).append(" hit=")
                            .append(hit.getLocation().subtract(Vec3.atLowerCornerOf(pos)).scale(16)).append(" face=").append(hit.getDirection())
                            .append(" ok=").append(hit.getBlockPos().equals(pos) && value.testHit(hit.getLocation()));
                    var player = helper.makeMockPlayer(GameType.SURVIVAL);
                    var event = net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(
                            player, InteractionHand.MAIN_HAND, pos, hit));
                    report.append(" handled=").append(event.isCanceled()).append('\n');
                }
            }
        }
        LOGGER.info("[ropeways-test] value boxes:\n{}", report);
        if (report.toString().contains("ok=false") || report.toString().contains("handled=false") || report.isEmpty()) throw new GameTestAssertException("value box not clickable:\n" + report);
        helper.succeed();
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
    @GameTest(template = "empty")
    public static void snowGroomingKeepsLayersBelowBlade(GameTestHelper helper) {
        BlockPos layers = new BlockPos(2, 1, 2), block = new BlockPos(4, 1, 2), marker = new BlockPos(6, 1, 2), thin = new BlockPos(8, 1, 2);
        helper.setBlock(layers.below(), Blocks.SNOW_BLOCK.defaultBlockState());
        helper.setBlock(layers, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 5));
        helper.setBlock(block.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(block, Blocks.SNOW_BLOCK.defaultBlockState());
        helper.setBlock(marker.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(marker, RopewaysBlocks.PISTE_MARKERS.get(DyeColor.RED).get().defaultBlockState().setValue(PisteMarkerBlock.SNOW, 6));
        helper.setBlock(thin.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(thin, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 2));

        SnowGrooming.groom(helper.getLevel(), helper.absolutePos(layers), 2);
        SnowGrooming.groom(helper.getLevel(), helper.absolutePos(block), 0);
        SnowGrooming.groom(helper.getLevel(), helper.absolutePos(marker), 1);
        boolean changed = SnowGrooming.groom(helper.getLevel(), helper.absolutePos(thin), 3);

        if (!helper.getBlockState(layers).is(Blocks.SNOW) || helper.getBlockState(layers).getValue(SnowLayerBlock.LAYERS) != 2)
            throw new GameTestAssertException("snow layers were not trimmed to the blade: " + helper.getBlockState(layers));
        if (!helper.getBlockState(layers.below()).is(Blocks.SNOW_BLOCK))
            throw new GameTestAssertException("snow below the blade was touched");
        if (!helper.getBlockState(block).isAir())
            throw new GameTestAssertException("snow block above the blade should be cleared");
        BlockState groomedMarker = helper.getBlockState(marker);
        if (!(groomedMarker.getBlock() instanceof PisteMarkerBlock) || groomedMarker.getValue(PisteMarkerBlock.SNOW) != 1)
            throw new GameTestAssertException("piste marker snow was not trimmed: " + groomedMarker);
        if (changed || helper.getBlockState(thin).getValue(SnowLayerBlock.LAYERS) != 2)
            throw new GameTestAssertException("snow under the blade should stay");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void snowGroomerOnPistonTrimsSnow(GameTestHelper helper) {
        int y = 2, z = 6;
        BlockPos piston = new BlockPos(4, y, z), motor = piston.north(), casing = piston.east(), groomer = casing.east();
        for (int x = 1; x <= 3; x++)
            helper.setBlock(new BlockPos(x, y, z), AllBlocks.PISTON_EXTENSION_POLE.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        helper.setBlock(piston, AllBlocks.MECHANICAL_PISTON.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.EAST).setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, false));
        helper.setBlock(casing, AllBlocks.ANDESITE_CASING.getDefaultState());
        helper.setBlock(groomer, RopewaysBlocks.SNOW_GROOMER.get().defaultBlockState().setValue(SnowGroomerBlock.FACING, Direction.EAST));
        if (helper.getBlockEntity(groomer) instanceof SnowGroomerBlockEntity be) be.setBladeHeight(2);
        else throw new GameTestAssertException("snow groomer has no block entity");
        for (int x = 7; x <= 9; x++) {
            helper.setBlock(new BlockPos(x, y - 1, z), Blocks.SNOW_BLOCK.defaultBlockState());
            helper.setBlock(new BlockPos(x, y, z), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 6));
        }
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.SOUTH));
        ((CreativeMotorBlockEntity) helper.getBlockEntity(motor)).generatedSpeed.setValue(-64);

        helper.succeedWhen(() -> {
            for (int x = 7; x <= 9; x++) {
                BlockState snow = helper.getBlockState(new BlockPos(x, y, z));
                if (!snow.is(Blocks.SNOW) || snow.getValue(SnowLayerBlock.LAYERS) != 2)
                    throw new GameTestAssertException("snow at x=" + x + " not groomed: " + snow);
                if (!helper.getBlockState(new BlockPos(x, y - 1, z)).is(Blocks.SNOW_BLOCK))
                    throw new GameTestAssertException("snow below the blade at x=" + x + " was removed");
            }
        });
    }

    private static void floor(GameTestHelper helper, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++)
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
    }

    private static int snowLayers(GameTestHelper helper, int x0, int x1, int z0, int z1) {
        int total = 0;
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++)
                for (int y = 2; y <= 4; y++)
                    total += SnowGrooming.layers(helper.getBlockState(new BlockPos(x, y, z)));
        return total;
    }

    @GameTest(template = "empty")
    public static void snowDepositStacksAndSettles(GameTestHelper helper) {
        floor(helper, 1, 12, 1, 5);
        var level = helper.getLevel();

        BlockPos top = new BlockPos(2, 1, 2);
        SnowDeposit.deposit(level, new BlockHitResult(Vec3.atCenterOf(helper.absolutePos(top)).add(0, .5, 0), Direction.UP, helper.absolutePos(top), false));
        helper.assertBlockState(top.above(), state -> state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) == 1, () -> "deposit did not place a snow layer on the floor");

        BlockPos almostFull = new BlockPos(5, 2, 2);
        helper.setBlock(almostFull, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 7));
        SnowDeposit.addLayer(level, helper.absolutePos(almostFull));
        helper.assertBlockPresent(Blocks.SNOW_BLOCK, almostFull);

        BlockPos marker = new BlockPos(8, 2, 2);
        helper.setBlock(marker, RopewaysBlocks.PISTE_MARKERS.get(DyeColor.RED).get().defaultBlockState().setValue(PisteMarkerBlock.SNOW, 2));
        SnowDeposit.addLayer(level, helper.absolutePos(marker));
        helper.assertBlockProperty(marker, PisteMarkerBlock.SNOW, 3);

        BlockPos pile = new BlockPos(3, 2, 4);
        helper.setBlock(pile, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, SnowDeposit.MAX_SLOPE));
        BlockPos settled = SnowDeposit.settle(level, helper.absolutePos(pile));
        if (settled.equals(helper.absolutePos(pile)) || settled.distManhattan(helper.absolutePos(pile)) != 1 || settled.getY() != helper.absolutePos(pile).getY())
            throw new GameTestAssertException("snow on a steep pile should slide to a neighbour, got " + helper.relativePos(settled));

        BlockPos gentle = new BlockPos(10, 2, 4);
        helper.setBlock(gentle, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, SnowDeposit.MAX_SLOPE - 1));
        if (!SnowDeposit.settle(level, helper.absolutePos(gentle)).equals(helper.absolutePos(gentle)))
            throw new GameTestAssertException("snow on a gentle slope should stay where it lands");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void snowCannonBallisticsHitTarget(GameTestHelper helper) {
        floor(helper, 1, 22, 10, 14);
        BlockPos cannon = helper.absolutePos(new BlockPos(2, 2, 12));
        for (int distance : new int[]{4, 10, 18}) {
            BlockPos target = helper.absolutePos(new BlockPos(2 + distance, 1, 12));
            Vec3 muzzle = SnowCannonTurretBlockEntity.muzzle(cannon, target);
            Vec3 landing = SnowCannonTurretBlockEntity.landing(target);
            Vec3 velocity = SnowCannonTurretBlockEntity.solve(muzzle, landing);
            if (velocity == null) throw new GameTestAssertException("no solution for distance " + distance);
            SnowCannonBlockEntity.Flight flight = SnowCannonBlockEntity.trace(helper.getLevel(), muzzle, velocity);
            if (flight == null) throw new GameTestAssertException("shot at distance " + distance + " never landed");
            if (flight.hit().getLocation().distanceTo(landing) > .5)
                throw new GameTestAssertException("shot at distance " + distance + " landed at " + flight.hit().getLocation() + " instead of " + landing);
            if (SnowCannonBlockEntity.positionAt(muzzle, velocity, flight.ticks()).distanceTo(flight.hit().getLocation()) > 1)
                throw new GameTestAssertException("the arc preview does not follow the simulated shot at distance " + distance);
            if (!SnowCannonTurretBlockEntity.inRange(cannon, target)) throw new GameTestAssertException("distance " + distance + " should be in range");
        }
        if (SnowCannonTurretBlockEntity.inRange(cannon, cannon.offset(60, 0, 0))) throw new GameTestAssertException("60 blocks should be out of range");
        if (SnowCannonTurretBlockEntity.inRange(cannon, cannon.offset(3, 10, 0))) throw new GameTestAssertException("a target high above the arc should be out of range");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void snowCannonTurretShootsAtTarget(GameTestHelper helper) {
        floor(helper, 1, 22, 4, 20);
        BlockPos cannon = new BlockPos(3, 3, 12), motor = cannon.below(), target = new BlockPos(14, 1, 12);
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.UP));
        helper.setBlock(cannon, RopewaysBlocks.SNOW_CANNON_TURRET.get().defaultBlockState());
        if (!(helper.getBlockEntity(cannon) instanceof SnowCannonTurretBlockEntity be)) throw new GameTestAssertException("snow cannon turret has no block entity");
        be.setTarget(helper.absolutePos(target));
        be.getFluidHandler().fill(new FluidStack(Fluids.WATER, RopewaysConfig.snowCannonTank()), IFluidHandler.FluidAction.EXECUTE);
        ((CreativeMotorBlockEntity) helper.getBlockEntity(motor)).generatedSpeed.setValue(256);

        helper.succeedWhen(() -> {
            if (snowLayers(helper, target.getX() - 4, target.getX() + 4, target.getZ() - 4, target.getZ() + 4) < 5)
                throw new GameTestAssertException("not enough snow around the target");
            if (snowLayers(helper, 1, target.getX() - 5, 4, 20) > 0)
                throw new GameTestAssertException("snow landed far from the target");
            if (be.getFluidHandler().getFluidInTank(0).getAmount() >= RopewaysConfig.snowCannonTank())
                throw new GameTestAssertException("no water was used");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void snowCannonSpreadsAhead(GameTestHelper helper) {
        floor(helper, 1, 22, 2, 22);
        BlockPos cannon = new BlockPos(3, 3, 12), motor = cannon.west();
        helper.setBlock(cannon.below(), Blocks.STONE.defaultBlockState());
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.EAST));
        helper.setBlock(cannon, RopewaysBlocks.SNOW_CANNON.get().defaultBlockState().setValue(SnowCannonBlock.FACING, Direction.EAST));
        if (!(helper.getBlockEntity(cannon) instanceof SnowCannonBlockEntity be)) throw new GameTestAssertException("snow cannon has no block entity");
        be.getFluidHandler().fill(new FluidStack(Fluids.WATER, RopewaysConfig.snowCannonTank()), IFluidHandler.FluidAction.EXECUTE);
        ((CreativeMotorBlockEntity) helper.getBlockEntity(motor)).generatedSpeed.setValue(32);

        helper.succeedWhen(() -> {
            if (snowLayers(helper, 1, cannon.getX() - 1, 2, 22) > 0)
                throw new GameTestAssertException("snow landed behind the cannon");
            if (snowLayers(helper, cannon.getX() + 1, 22, 2, 22) < 8)
                throw new GameTestAssertException("not enough snow in front of the cannon");
            if (snowLayers(helper, cannon.getX() + 1, 22, cannon.getZ() - 1, cannon.getZ() - 1) == 0 || snowLayers(helper, cannon.getX() + 1, 22, cannon.getZ() + 1, cannon.getZ() + 1) == 0)
                throw new GameTestAssertException("the shot did not spread sideways");
        });
    }

    @GameTest(template = "empty")
    public static void snowMeltsOnlyInHotBiomes(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (var hot : List.of(Biomes.DESERT, Biomes.SAVANNA, Biomes.BADLANDS, Biomes.NETHER_WASTES))
            if (!SnowDeposit.meltsIn(biomes.getOrThrow(hot))) throw new GameTestAssertException("snow should melt in " + hot.location());
        for (var mild : List.of(Biomes.PLAINS, Biomes.FOREST, Biomes.JUNGLE, Biomes.SWAMP, Biomes.SNOWY_PLAINS))
            if (SnowDeposit.meltsIn(biomes.getOrThrow(mild))) throw new GameTestAssertException("snow should stay in " + mild.location());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void snowGroomingFollowsBladePath(GameTestHelper helper) {
        int z = 2;
        for (int x = 2; x <= 10; x++) {
            helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
            helper.setBlock(new BlockPos(x, 2, z), Blocks.SNOW_BLOCK.defaultBlockState());
            helper.setBlock(new BlockPos(x, 3, z), Blocks.SNOW_BLOCK.defaultBlockState());
            helper.setBlock(new BlockPos(x, 4, z), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 6));
        }
        Vec3 from = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 2, z))).add(-.5, .5, 0);
        Vec3 to = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(10, 3, z))).add(.49, .25, 0);
        SnowGrooming.groomPath(helper.getLevel(), from, to, .75);

        helper.assertBlockState(new BlockPos(2, 2, z), state -> state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) == 4, () -> "the start of the path should keep 4 layers");
        helper.assertBlockPresent(Blocks.AIR, new BlockPos(2, 3, z));
        helper.assertBlockPresent(Blocks.SNOW_BLOCK, new BlockPos(10, 2, z));
        helper.assertBlockState(new BlockPos(10, 3, z), state -> state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) == 1, () -> "the end of the path should keep the layer below the lowest blade point in that block");
        int previous = 0;
        for (int x = 2; x <= 10; x++) {
            int height = 0;
            for (int y = 2; y <= 4; y++) height += SnowGrooming.layers(helper.getBlockState(new BlockPos(x, y, z)));
            if (helper.getBlockState(new BlockPos(x, 4, z)).is(Blocks.SNOW) && x > 2)
                throw new GameTestAssertException("snow above the blade at x=" + x + " was not cleared");
            if (height < previous) throw new GameTestAssertException("the groomed slope goes down at x=" + x);
            if (height - previous > 4 && x > 2) throw new GameTestAssertException("the groomed slope is not smooth at x=" + x);
            previous = height;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void snowGroomingSoftensTheSides(GameTestHelper helper) {
        int cut = 11, x0 = 4, x1 = 10;
        for (int x = 0; x < 24; x++)
            for (int z = 0; z < 24; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
                if (x < 2 || x > 16 || z < 2 || z > 20) continue;
                for (int y = 2; y <= 3; y++) helper.setBlock(new BlockPos(x, y, z), Blocks.SNOW_BLOCK.defaultBlockState());
            }
        int before = snowLayers(helper);
        Vec3 from = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(x0, 2, cut))).add(-.5, .25, 0);
        Vec3 to = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(x1, 2, cut))).add(.49, .25, 0);
        Vec3 side = new Vec3(0, 0, 1);
        for (double offset : new double[]{-.45, 0, .45})
            SnowGrooming.groomPath(helper.getLevel(), from.add(side.scale(offset)), to.add(side.scale(offset)), 1);
        SnowGrooming.softenPath(helper.getLevel(), from.add(side.scale(.45)), to.add(side.scale(.45)), side);
        SnowGrooming.softenPath(helper.getLevel(), from.subtract(side.scale(.45)), to.subtract(side.scale(.45)), side.reverse());

        for (int x = x0; x <= x1; x++)
            for (int z = cut - 3; z <= cut + 3; z++) {
                int d = Math.abs(z - cut);
                int height = columnLayers(helper, x, z);
                if (height != 2 + 4 * d)
                    throw new GameTestAssertException("snow at x=" + x + " z=" + z + " is " + height + " layers, expected " + (2 + 4 * d));
            }
        int after = snowLayers(helper);
        if (after != before) throw new GameTestAssertException("grooming did not keep the snow: " + before + " layers before, " + after + " after");
        boolean left = false, right = false;
        for (int x = x0; x <= x1; x++) {
            for (int z = 2; z < cut - 3; z++) left |= columnLayers(helper, x, z) > 16;
            for (int z = cut + 4; z <= 20; z++) right |= columnLayers(helper, x, z) > 16;
        }
        if (!left || !right) throw new GameTestAssertException("no snow pushed to the sides: left=" + left + " right=" + right);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void snowGroomingPushesSnowAhead(GameTestHelper helper) {
        int z = 11;
        for (int x = 0; x < 24; x++)
            for (int zz = 0; zz < 24; zz++) {
                helper.setBlock(new BlockPos(x, 1, zz), Blocks.STONE.defaultBlockState());
                if (x >= 2 && x <= 20 && zz >= 2 && zz <= 20)
                    helper.setBlock(new BlockPos(x, 2, zz), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3));
            }
        int before = snowLayers(helper);
        Vec3 from = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 2, z)));
        Vec3 to = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(10, 2, z)));
        SnowGrooming.groomPath(helper.getLevel(), from, to, 1);
        for (int x = 4; x <= 10; x++)
            if (columnLayers(helper, x, z) != 0) throw new GameTestAssertException("snow left on the path at x=" + x);
        int ahead = 0;
        for (int x = 11; x <= 15; x++) ahead += columnLayers(helper, x, z) - 3;
        if (ahead <= 0) throw new GameTestAssertException("no snow pushed ahead of the blade");
        int after = snowLayers(helper);
        if (after != before) throw new GameTestAssertException("grooming did not keep the snow: " + before + " layers before, " + after + " after");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void snowGroomerPlacementHelperExtendsTheRow(GameTestHelper helper) {
        BlockPos first = new BlockPos(3, 2, 4), second = first.south();
        BlockState state = RopewaysBlocks.SNOW_GROOMER.get().defaultBlockState().setValue(SnowGroomerBlock.FACING, Direction.EAST);
        helper.setBlock(first, state);
        helper.setBlock(second, state);
        if (helper.getBlockEntity(first) instanceof SnowGroomerBlockEntity be) be.setBladeHeight(3);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(RopewaysBlocks.SNOW_GROOMER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos abs = helper.absolutePos(first);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs).add(0, .5, .4), Direction.UP, abs, false);
        helper.getLevel().getBlockState(abs).useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        BlockPos placed = second.south();
        BlockState result = helper.getBlockState(placed);
        if (!(result.getBlock() instanceof SnowGroomerBlock) || result.getValue(SnowGroomerBlock.FACING) != Direction.EAST)
            throw new GameTestAssertException("no groomer placed at the end of the row: " + result);
        if (!(helper.getBlockEntity(placed) instanceof SnowGroomerBlockEntity be) || be.getBladeHeight() != 3)
            throw new GameTestAssertException("the placed groomer did not copy the blade height");
        if (!helper.getBlockState(first.above()).isAir() || !helper.getBlockState(first.north()).isAir())
            throw new GameTestAssertException("a groomer was placed off the row");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void stationSpeedTooLowIsRefused(GameTestHelper helper) {
        BlockPos a = new BlockPos(3, 2, 4), b = new BlockPos(9, 2, 4);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        List<Component> messages = new ArrayList<>();
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    RopeCircuit circuit = link(helper, a, b);
                    int count = circuit.capacity(1);
                    for (int i = 0; i < count; i++) circuit.addCarrier(UUID.randomUUID(), i / (double) count, 1);
                    BullwheelBlockEntity wheel = (BullwheelBlockEntity) helper.getBlockEntity(a);
                    int before = wheel.getStationSpeed();
                    if (before <= RopewaysConfig.minStationSpeed()) throw new GameTestAssertException("station speed already at the minimum");
                    Player player = new Player(helper.getLevel(), helper.absolutePos(a), 0, new GameProfile(UUID.randomUUID(), "test")) {
                        @Override
                        public void displayClientMessage(@NotNull Component component, boolean actionBar) {
                            if (actionBar) messages.add(component);
                        }

                        @Override
                        public boolean isSpectator() {
                            return false;
                        }

                        @Override
                        public boolean isCreative() {
                            return false;
                        }
                    };
                    wheel.getSettings().applyFromClient(player, "station_speed", IntTag.valueOf(RopewaysConfig.minStationSpeed()), helper.getLevel().registryAccess());
                    if (wheel.getStationSpeed() != before)
                        throw new GameTestAssertException("a full line accepted the lowest station speed: " + wheel.getStationSpeed());
                    if (messages.size() != 1 || !(messages.getFirst().getContents() instanceof TranslatableContents contents)
                            || !contents.getKey().endsWith("station_speed.too_low"))
                        throw new GameTestAssertException("no action bar warning: " + messages);
                    int lowest = ((Number) contents.getArgs()[0]).intValue();
                    if (lowest <= RopewaysConfig.minStationSpeed() || lowest > before)
                        throw new GameTestAssertException("suggested speed " + lowest + " is outside (" + RopewaysConfig.minStationSpeed() + ", " + before + "]");
                    wheel.getSettings().applyFromClient(player, "station_speed", IntTag.valueOf(lowest - 1), helper.getLevel().registryAccess());
                    if (wheel.getStationSpeed() != before)
                        throw new GameTestAssertException("a speed below the suggested one was accepted");
                    wheel.getSettings().applyFromClient(player, "station_speed", IntTag.valueOf(lowest), helper.getLevel().registryAccess());
                    if (wheel.getStationSpeed() != lowest)
                        throw new GameTestAssertException("the suggested speed " + lowest + " was refused");
                })
                .thenSucceed();
    }

    private static int columnLayers(GameTestHelper helper, int x, int z) {
        int height = 0;
        for (int y = 2; y <= 10; y++) height += SnowGrooming.layers(helper.getBlockState(new BlockPos(x, y, z)));
        return height;
    }

    private static int snowLayers(GameTestHelper helper) {
        int total = 0;
        for (int x = 0; x < 24; x++)
            for (int z = 0; z < 24; z++) total += columnLayers(helper, x, z);
        return total;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void placedStructureFormsCircuit(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 4, 4), b = new BlockPos(12, 4, 4), corner = new BlockPos(2, 3, 2);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        BlockPos[] placed = new BlockPos[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var level = helper.getLevel();
                    RopeLinkBehaviour la = RopeLinkBehaviour.get(level, helper.absolutePos(a));
                    RopeLinkBehaviour lb = RopeLinkBehaviour.get(level, helper.absolutePos(b));
                    if (la == null || lb == null) throw new GameTestAssertException("bullwheel without rope link");
                    la.linkTo(lb, 0);
                    lb.linkTo(la, 0);
                    StructureTemplate template = new StructureTemplate();
                    template.fillFromWorld(level, helper.absolutePos(corner), new Vec3i(13, 3, 5), false, null);
                    BlockPos dest = helper.absolutePos(new BlockPos(2, 8, 12));
                    template.placeInWorld(level, dest, dest, new StructurePlaceSettings(), level.random, Block.UPDATE_CLIENTS);
                    placed[0] = dest.offset(a.subtract(corner));
                })
                .thenExecuteAfter(1, () -> {
                    if (RopewaySavedData.get(helper.getLevel()).circuitAt(helper.absolutePos(a)) != null)
                        throw new GameTestAssertException("links made without a player formed a circuit");
                })
                .thenExecuteAfter(3, () -> {
                    RopeCircuit circuit = RopewaySavedData.get(helper.getLevel()).circuitAt(placed[0]);
                    if (circuit == null) throw new GameTestAssertException("placed cable loop did not form a circuit");
                    if (circuit.nodes().size() != 2) throw new GameTestAssertException("placed circuit has " + circuit.nodes().size() + " nodes");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void freeSheaveUsesYawAndOffset(GameTestHelper helper) {
        BlockPos pos = new BlockPos(6, 4, 6);
        sheave(helper, pos, SheaveFacing.EAST);
        SheaveBlockEntity be = (SheaveBlockEntity) helper.getBlockEntity(pos);
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = be.saveWithoutMetadata(registries);
        tag.putFloat("Yaw", 198);
        CompoundTag offset = new CompoundTag();
        offset.putDouble("X", 0.25);
        offset.putDouble("Y", -0.125);
        offset.putDouble("Z", 0.375);
        tag.put("Offset", offset);
        be.loadWithComponents(tag, registries);
        Vec3 axis = SheaveBlockEntity.axisOf(198);
        Vec3 shift = new Vec3(0.25, -0.125, 0.375);
        BlockPos[] placed = new BlockPos[1];
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    var level = helper.getLevel();
                    BlockState state = helper.getBlockState(pos);
                    if (!state.getValue(SheaveBlock.FREE)) throw new GameTestAssertException("sheave with yaw is not free");
                    if (state.getValue(SheaveBlock.FACING) != SheaveFacing.NORTH)
                        throw new GameTestAssertException("facing not snapped to the yaw: " + state.getValue(SheaveBlock.FACING));
                    RopeNode node = RopeLinkBehaviour.get(level, helper.absolutePos(pos)).toNode();
                    if (node.axis().distanceTo(axis) > 1e-6) throw new GameTestAssertException("axis " + node.axis() + ", expected " + axis);
                    if (node.center().distanceTo(Vec3.atCenterOf(helper.absolutePos(pos)).add(shift)) > 1e-6)
                        throw new GameTestAssertException("center " + node.center() + " ignores the offset");
                    if (node.virtual()) throw new GameTestAssertException("offset sheave counted as virtual");
                    StructureTemplate template = new StructureTemplate();
                    template.fillFromWorld(level, helper.absolutePos(pos), new Vec3i(1, 1, 1), false, null);
                    placed[0] = helper.absolutePos(new BlockPos(14, 4, 14));
                    template.placeInWorld(level, placed[0], placed[0], new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90), level.random, Block.UPDATE_CLIENTS);
                })
                .thenExecuteAfter(2, () -> {
                    RopeLinkBehaviour link = RopeLinkBehaviour.get(helper.getLevel(), placed[0]);
                    if (link == null) throw new GameTestAssertException("rotated sheave missing");
                    RopeNode node = link.toNode();
                    Vec3 turnedAxis = new Vec3(-axis.z, axis.y, axis.x);
                    Vec3 turnedShift = new Vec3(-shift.z, shift.y, shift.x);
                    if (node.axis().distanceTo(turnedAxis) > 1e-4) throw new GameTestAssertException("rotated axis " + node.axis() + ", expected " + turnedAxis);
                    if (node.center().distanceTo(Vec3.atCenterOf(placed[0]).add(turnedShift)) > 1e-6)
                        throw new GameTestAssertException("rotated center " + node.center() + ", expected offset " + turnedShift);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void populateCopiesTheModelCarrier(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 4, 4), b = new BlockPos(4, 4, 20), grip = new BlockPos(6, 3, 10);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        carrier(helper, grip);
        RopeCircuit[] circuit = new RopeCircuit[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    circuit[0] = link(helper, a, b);
                    var level = helper.getLevel();
                    BlockPos wheel = helper.absolutePos(a), model = helper.absolutePos(grip);
                    var source = level.getServer().createCommandSourceStack().withLevel(level).withPermission(4).withSuppressedOutput();
                    level.getServer().getCommands().performPrefixedCommand(source, "ropeways populate " + wheel.getX() + " " + wheel.getY() + " " + wheel.getZ()
                            + " count 4 " + model.getX() + " " + model.getY() + " " + model.getZ());
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 4) throw new GameTestAssertException("expected 4 carriers, found " + carriers(helper).size());
                })
                .thenExecute(() -> {
                    if (gripBlocks(helper) != 0) throw new GameTestAssertException("model grip was not assembled");
                    List<Double> us = new ArrayList<>();
                    for (RopeCircuit.Carrier carrier : circuit[0].carriers().values()) us.add(circuit[0].uOf(carrier));
                    if (us.size() != 4) throw new GameTestAssertException("circuit holds " + us.size() + " carriers");
                    us.sort(Double::compare);
                    for (int i = 0; i < us.size(); i++) {
                        double gap = (i + 1 < us.size() ? us.get(i + 1) : us.getFirst() + 1) - us.get(i);
                        if (Math.abs(gap - 0.25) > 1e-6) throw new GameTestAssertException("uneven gap " + gap);
                    }
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sheaveSupportCostLimitsAndRefund(GameTestHelper helper) {
        BlockPos pos = new BlockPos(6, 4, 6), support = new BlockPos(6, 4, 9), far = new BlockPos(6, 4, 20);
        sheave(helper, pos, SheaveFacing.NORTH);
        helper.setBlock(support, Blocks.IRON_BLOCK);
        helper.setBlock(far, Blocks.IRON_BLOCK);
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    var level = helper.getLevel();
                    BlockPos sheave = helper.absolutePos(pos), block = helper.absolutePos(support);
                    Player player = helper.makeMockPlayer(GameType.SURVIVAL);
                    ItemStack girders = AllBlocks.METAL_GIRDER.asStack(64);
                    player.setItemInHand(InteractionHand.MAIN_HAND, girders);
                    if (!SheaveSupportHandler.use(level, player, InteractionHand.MAIN_HAND, sheave)) throw new GameTestAssertException("sheave not selected");
                    if (!sheave.equals(SheaveSupportHandler.selection(girders))) throw new GameTestAssertException("selection not stored on the girders");
                    if (SheaveSupportHandler.attempt(level, sheave, helper.absolutePos(far)).valid()) throw new GameTestAssertException("too long arm accepted");
                    if (SheaveSupportHandler.attempt(level, sheave, helper.absolutePos(new BlockPos(6, 6, 9))).valid()) throw new GameTestAssertException("air accepted");
                    if (SheaveSupportHandler.attempt(level, sheave, sheave).valid()) throw new GameTestAssertException("sheave accepted as its own support");
                    SheaveSupportHandler.Attempt attempt = SheaveSupportHandler.attempt(level, sheave, block);
                    Vec3 attach = Vec3.atCenterOf(sheave).add(0, 0, 0.5);
                    if (attempt.from().distanceTo(attach) > 1e-6) throw new GameTestAssertException("arm starts at " + attempt.from() + ", expected " + attach);
                    if (attempt.to().distanceTo(Vec3.atCenterOf(block).add(0, 0, -0.5)) > 1e-6) throw new GameTestAssertException("arm ends at " + attempt.to());
                    if (attempt.cost() != 4) throw new GameTestAssertException("arm costs " + attempt.cost() + ", expected 4");
                    SheaveSupportHandler.use(level, player, InteractionHand.MAIN_HAND, block);
                    var supports = SheaveSupportBehaviour.get(level, sheave).supports();
                    if (supports.size() != 1 || !supports.getFirst().pos().equals(block)) throw new GameTestAssertException("support not stored: " + supports);
                    if (girders.getCount() != 60) throw new GameTestAssertException("arm took " + (64 - girders.getCount()) + " girders");
                    if (SheaveSupportHandler.selection(girders) != null) throw new GameTestAssertException("selection kept after connecting");
                    CompoundTag tag = helper.getBlockEntity(pos).saveWithoutMetadata(level.registryAccess());
                    CompoundTag saved = tag.getList("Supports", 10).getCompound(0);
                    if (saved.getTagType("Pos") != 11 || saved.getInt("GirderCost") != 4) throw new GameTestAssertException("unexpected NBT " + saved);
                    helper.setBlock(support, Blocks.AIR);
                })
                .thenWaitUntil(() -> {
                    if (!SheaveSupportBehaviour.get(helper.getLevel(), helper.absolutePos(pos)).supports().isEmpty())
                        throw new GameTestAssertException("arm kept after its support vanished");
                })
                .thenExecute(() -> {
                    int dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(support)).inflate(2)).stream()
                            .filter(e -> AllBlocks.METAL_GIRDER.isIn(e.getItem()))
                            .mapToInt(e -> e.getItem().getCount()).sum();
                    if (dropped != 4) throw new GameTestAssertException("dropped " + dropped + " girders, expected 4");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sheaveSupportRotatesWithStructure(GameTestHelper helper) {
        BlockPos pos = new BlockPos(6, 4, 6);
        sheave(helper, pos, SheaveFacing.NORTH);
        SheaveBlockEntity be = (SheaveBlockEntity) helper.getBlockEntity(pos);
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = be.saveWithoutMetadata(registries);
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        CompoundTag support = new CompoundTag();
        support.put("Pos", net.minecraft.nbt.NbtUtils.writeBlockPos(helper.absolutePos(pos).south(2)));
        support.putInt("GirderCost", 0);
        list.add(support);
        tag.put("Supports", list);
        be.loadWithComponents(tag, registries);
        BlockPos[] placed = new BlockPos[1];
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    var level = helper.getLevel();
                    StructureTemplate template = new StructureTemplate();
                    template.fillFromWorld(level, helper.absolutePos(pos), new Vec3i(1, 1, 1), false, null);
                    placed[0] = helper.absolutePos(new BlockPos(14, 4, 14));
                    template.placeInWorld(level, placed[0], placed[0], new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90), level.random, Block.UPDATE_CLIENTS);
                })
                .thenExecuteAfter(1, () -> {
                    SheaveSupportBehaviour supports = SheaveSupportBehaviour.get(helper.getLevel(), placed[0]);
                    if (supports == null || supports.supports().size() != 1) throw new GameTestAssertException("rotated sheave lost its support");
                    BlockPos expected = placed[0].west(2);
                    if (!supports.supports().getFirst().pos().equals(expected))
                        throw new GameTestAssertException("support at " + supports.supports().getFirst().pos() + ", expected " + expected);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sheaveValueBoxesSetYawAndOffset(GameTestHelper helper) {
        BlockPos pos = new BlockPos(6, 4, 6);
        sheave(helper, pos, SheaveFacing.EAST);
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    SheaveBlockEntity be = (SheaveBlockEntity) helper.getBlockEntity(pos);
                    java.util.Set<Integer> ids = new java.util.HashSet<>();
                    for (var behaviour : be.getAllBehaviours())
                        if (behaviour instanceof com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour settings && !ids.add(settings.netId()))
                            throw new GameTestAssertException("two value boxes share net id " + settings.netId());
                    float base = SheaveFacing.EAST.yRot();
                    be.yawAdjust.setValue(12);
                    if (Math.abs(Mth.wrapDegrees(be.yawDegrees() - base - 12)) > 1e-4) throw new GameTestAssertException("yaw " + be.yawDegrees());
                    if (!helper.getBlockState(pos).getValue(SheaveBlock.FREE)) throw new GameTestAssertException("rotated sheave not free");
                    be.offsetAdjust.setValue(-4);
                    if (Math.abs(be.getOffset().dot(be.axis()) + 0.25) > 1e-6) throw new GameTestAssertException("offset " + be.getOffset());
                    be.yawAdjust.setValue(0);
                    if (Math.abs(be.getOffset().dot(be.axis()) + 0.25) > 1e-6) throw new GameTestAssertException("shift lost when turning back " + be.getOffset());
                    be.offsetAdjust.setValue(0);
                    if (be.isFree() || helper.getBlockState(pos).getValue(SheaveBlock.FREE)) throw new GameTestAssertException("sheave still free at zero");
                })
                .thenSucceed();
    }

    private static void force(ServerLevel level, BlockPos pos, boolean forced) {
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++) level.setChunkForced((pos.getX() >> 4) + x, (pos.getZ() >> 4) + z, forced);
    }

    private static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    private static void remoteWheel(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, RopewaysBlocks.BULLWHEELS.get(DyeColor.RED).get().defaultBlockState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.Z));
    }

    private static RopeCircuit linkAbsolute(ServerLevel level, BlockPos a, BlockPos b) {
        RopeLinkBehaviour la = RopeLinkBehaviour.get(level, a), lb = RopeLinkBehaviour.get(level, b);
        if (la == null || lb == null) throw new GameTestAssertException("bullwheel without rope link");
        la.linkTo(lb, 0);
        lb.linkTo(la, 0);
        RopeCircuit circuit = RopewaySavedData.get(level).tryForm(level, a);
        if (circuit == null) throw new GameTestAssertException("circuit did not form");
        return circuit;
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void cableCarsComeBackAfterTheirChunksUnload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(BlockPos.ZERO).offset(3000, 20, 3000), b = a.offset(12, 0, 0), grip = a.offset(6, -3, 0);
        UUID[] id = new UUID[1];
        RopeCircuit[] circuit = new RopeCircuit[1];
        force(level, a, true);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    if (!level.isPositionEntityTicking(a) || !level.isPositionEntityTicking(b)) throw new GameTestAssertException("remote chunks not loaded");
                })
                .thenExecute(() -> {
                    remoteWheel(level, a);
                    remoteWheel(level, b);
                })
                .thenExecuteAfter(3, () -> {
                    circuit[0] = linkAbsolute(level, a, b);
                    level.setBlockAndUpdate(grip.below(), Blocks.OAK_PLANKS.defaultBlockState());
                    level.setBlockAndUpdate(grip, RopewaysBlocks.CABLE_GRIPS.get(DyeColor.RED).get().defaultBlockState());
                    ((CableGripBlockEntity) level.getBlockEntity(grip)).queueAssembly(null);
                })
                .thenWaitUntil(() -> {
                    if (circuit[0].carriers().size() != 1) throw new GameTestAssertException("carrier not assembled");
                })
                .thenExecuteAfter(5, () -> {
                    id[0] = circuit[0].carriers().keySet().iterator().next();
                    if (level.getEntity(id[0]) == null) throw new GameTestAssertException("no entity");
                    force(level, a, false);
                })
                .thenWaitUntil(() -> {
                    if (loaded(level, a) || !circuit[0].parked().containsKey(id[0])) throw new GameTestAssertException("carrier not parked");
                })
                .thenExecuteAfter(20, () -> force(level, a, true))
                .thenWaitUntil(() -> {
                    if (!(level.getEntity(id[0]) instanceof RopewayContraptionEntity)) throw new GameTestAssertException("carrier did not come back");
                })
                .thenExecuteAfter(10, () -> {
                    if (!(level.getEntity(id[0]) instanceof RopewayContraptionEntity entity)) throw new GameTestAssertException("carrier vanished again");
                    if (!circuit[0].parked().isEmpty()) throw new GameTestAssertException("carrier both parked and in the world");
                    if (!entity.shouldBeSaved()) throw new GameTestAssertException("carrier would not be saved");
                    RopewaySavedData.get(level).clear(level, circuit[0]);
                    RopewaySavedData.get(level).dissolveAt(level, a);
                    force(level, a, false);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void cableObserversDoNotLoadTheLine(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos near = new BlockPos(4, 8, 4), a = helper.absolutePos(near), b = a.offset(480, 0, 0);
        BlockPos idle = new BlockPos(20, 2, 20), inline = new BlockPos(16, 0, 4);
        RopeCircuit[] circuit = new RopeCircuit[1];
        BlockPos[] observer = new BlockPos[1];
        force(level, b, true);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    if (!level.isPositionEntityTicking(b)) throw new GameTestAssertException("far end not loaded");
                })
                .thenExecute(() -> {
                    remoteWheel(level, a);
                    remoteWheel(level, b);
                })
                .thenExecuteAfter(3, () -> {
                    circuit[0] = linkAbsolute(level, a, b);
                    force(level, b, false);
                })
                .thenWaitUntil(() -> {
                    if (loaded(level, b)) throw new GameTestAssertException("far end still loaded");
                })
                .thenExecute(() -> {
                    Vec3 target = Vec3.atLowerCornerOf(helper.absolutePos(inline)).add(0.5, 6, 0.5);
                    BlockPos on = BlockPos.containing(circuit[0].path().point(circuit[0].path().closest(target, 4)));
                    observer[0] = on.subtract(helper.absolutePos(BlockPos.ZERO));
                    helper.setBlock(idle, RopewaysBlocks.CABLE_OBSERVER.get().defaultBlockState());
                    helper.setBlock(observer[0], RopewaysBlocks.CABLE_OBSERVER.get().defaultBlockState().setValue(CableObserverBlock.AXIS, Direction.Axis.X));
                })
                .thenExecuteFor(80, () -> {
                    if (loaded(level, b)) throw new GameTestAssertException("an observer loaded the far end of the line");
                })
                .thenExecute(() -> {
                    if (!helper.getBlockState(observer[0]).getValue(CableObserverBlock.ACTIVE)) throw new GameTestAssertException("observer not aligned");
                    if (pointNodes(circuit[0]) != 2) throw new GameTestAssertException("cable not pulled through the observer");
                    helper.setBlock(observer[0], Blocks.AIR);
                })
                .thenExecuteFor(5, () -> {
                    if (loaded(level, b)) throw new GameTestAssertException("breaking an observer loaded the far end of the line");
                })
                .thenExecute(() -> {
                    if (pointNodes(circuit[0]) != 0) throw new GameTestAssertException("cable still bent");
                    RopewaySavedData.get(level).dissolveAt(level, a);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void slackCableHangsAndKeepsItsTunnels(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 10, 4), b = new BlockPos(20, 10, 4), grip = new BlockPos(12, 9, 2);
        bullwheel(helper, a, Direction.Axis.Y);
        bullwheel(helper, b, Direction.Axis.Y);
        helper.setBlock(a.above(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, Direction.DOWN));
        carrier(helper, grip);
        RopeCircuit[] circuit = new RopeCircuit[1];
        double[] taut = new double[1], tautY = new double[1], lowest = {Double.MAX_VALUE};
        BlockPos[] observer = {BlockPos.ZERO};
        boolean[] powered = new boolean[1];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    ((CreativeMotorBlockEntity) helper.getBlockEntity(a.above())).generatedSpeed.setValue(32);
                    circuit[0] = link(helper, a, b);
                    taut[0] = circuit[0].path().length();
                    CompoundTag tag = circuit[0].nodes().getFirst().write();
                    if (tag.contains("Slack")) throw new GameTestAssertException("taut cables must be saved as before");
                    ((CableGripBlockEntity) helper.getBlockEntity(grip)).queueAssembly(null);
                })
                .thenWaitUntil(() -> {
                    if (carriers(helper).size() != 1) throw new GameTestAssertException("carrier not assembled");
                })
                .thenExecuteAfter(5, () -> {
                    tautY[0] = carriers(helper).getFirst().getY();
                    BullwheelBlockEntity wheel = (BullwheelBlockEntity) helper.getBlockEntity(a);
                    setSlack(wheel, 10);
                    for (RopeNode node : circuit[0].nodes()) if (node.slack() != 10) throw new GameTestAssertException("slack not on the whole line");
                    if (!circuit[0].nodes().equals(circuit[0].nodes().stream().map(node -> RopeNode.read(node.write())).toList())) throw new GameTestAssertException("slack lost when saved");
                    RopePath path = circuit[0].path();
                    if (path.length() <= taut[0]) throw new GameTestAssertException("slack cable is not longer");
                    double y = Double.MAX_VALUE;
                    Vec3 low = Vec3.ZERO;
                    for (double s = 0; s < path.cycle(); s += 0.1) if (path.point(s).y < y) {
                        low = path.point(s);
                        y = low.y;
                    }
                    double sag = helper.absolutePos(a).getY() + 0.5 - y;
                    if (Math.abs(sag - 1.48) > 0.05) throw new GameTestAssertException("cable hangs by " + sag);
                    observer[0] = BlockPos.containing(low).subtract(helper.absolutePos(BlockPos.ZERO));
                    helper.setBlock(observer[0], RopewaysBlocks.CABLE_OBSERVER.get().defaultBlockState().setValue(CableObserverBlock.AXIS, Direction.Axis.X));
                })
                .thenWaitUntil(() -> {
                    if (!helper.getBlockState(observer[0]).getOptionalValue(CableObserverBlock.ACTIVE).orElse(false)) throw new GameTestAssertException("observer not aligned with the hanging cable");
                })
                .thenWaitUntil(() -> {
                    powered[0] |= helper.getBlockState(observer[0]).getValue(CableObserverBlock.POWERED);
                    for (RopewayContraptionEntity entity : carriers(helper)) lowest[0] = Math.min(lowest[0], entity.getY());
                    if (!powered[0]) throw new GameTestAssertException("cable car never passed the observer");
                })
                .thenExecute(() -> {
                    double drop = tautY[0] - lowest[0];
                    if (drop < 1) throw new GameTestAssertException("cable car did not follow the hanging cable: " + drop);
                    helper.setBlock(observer[0], Blocks.AIR);
                    setSlack((BullwheelBlockEntity) helper.getBlockEntity(b), 0);
                    if (Math.abs(circuit[0].path().length() - taut[0]) > 1e-6) throw new GameTestAssertException("cable not taut again");
                })
                .thenSucceed();
    }

    private static void setSlack(BullwheelBlockEntity wheel, int slack) {
        var level = wheel.getLevel();
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft((ServerLevel) level);
        if (!wheel.getSettings().applyFromClient(player, "cable_slack", IntTag.valueOf(slack), level.registryAccess())) throw new GameTestAssertException("slack setting refused");
    }

    @GameTest(template = "empty", timeoutTicks = 2400)
    public static void settingDownBesideAFlatBullwheelKeepsIt(GameTestHelper helper) {
        setDownAround(helper, new BlockPos(6, 6, 6), new BlockPos(16, 6, 6), Direction.Axis.Y, new BlockPos(11, 5, 4));
    }

    @GameTest(template = "empty", timeoutTicks = 2400)
    public static void settingDownBesideAnUprightBullwheelKeepsIt(GameTestHelper helper) {
        setDownAround(helper, new BlockPos(6, 8, 6), new BlockPos(16, 8, 6), Direction.Axis.Z, new BlockPos(11, 5, 6));
    }

    private static void setDownAround(GameTestHelper helper, BlockPos a, BlockPos b, Direction.Axis axis, BlockPos grip) {
        BlockPos motor = axis == Direction.Axis.Y ? a.above() : a.north();
        bullwheel(helper, a, axis);
        bullwheel(helper, b, axis);
        helper.setBlock(motor, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, axis == Direction.Axis.Y ? Direction.DOWN : Direction.SOUTH));
        carrier(helper, grip);
        int[] tries = new int[4];
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    ((CreativeMotorBlockEntity) helper.getBlockEntity(motor)).generatedSpeed.setValue(48);
                    link(helper, a, b);
                })
                .thenExecuteFor(2200, () -> {
                    for (BlockPos wheel : List.of(a, b))
                        if (!(helper.getBlockState(wheel).getBlock() instanceof BullwheelBlock)) throw new GameTestAssertException("bullwheel broken after " + tries[0] + " tries");
                    List<RopewayContraptionEntity> cars = carriers(helper);
                    if (cars.isEmpty()) {
                        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(23, 15, 23)))
                            if (helper.getBlockState(pos).getBlock() instanceof CableGripBlock && helper.getBlockEntity(pos) instanceof CableGripBlockEntity be) be.queueAssembly(null);
                        return;
                    }
                    if (++tries[3] < 5 + tries[0] % 9 * 8) return;
                    tries[3] = 0;
                    RopewayContraptionEntity car = cars.getFirst();
                    Vec3 center = car.position();
                    double near = Math.min(center.distanceTo(Vec3.atCenterOf(helper.absolutePos(a))), center.distanceTo(Vec3.atCenterOf(helper.absolutePos(b))));
                    if (near > 4) return;
                    tries[0]++;
                    boolean hits = ((RopewayContraption) car.getContraption()).hitsLine(helper.getLevel(), car.structureTransform());
                    car.disassemble();
                    if (!hits) {
                        tries[2]++;
                        return;
                    }
                    tries[1]++;
                    carrier(helper, grip);
                })
                .thenExecute(() -> {
                    com.mojang.logging.LogUtils.getLogger().info("[ropeways-test] {} tries {} blocked {} set down {}", axis, tries[0], tries[1], tries[2]);
                    if (tries[1] == 0) throw new GameTestAssertException("never set down against the bullwheel");
                    if (tries[2] < 5) throw new GameTestAssertException("set down only " + tries[2] + " times");
                })
                .thenSucceed();
    }
}
