package net.liukrast.ropeways.client.ponder;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.element.AnimatedSceneElementBase;
import net.createmod.ponder.foundation.instruction.TickingInstruction;
import net.liukrast.ropeways.client.renderer.TransferRailRenderer;
import net.liukrast.ropeways.world.entity.RopewayContraptionEntity;
import net.liukrast.ropeways.world.level.block.CableSwitchBlock;
import net.liukrast.ropeways.world.level.block.entity.RailLinkBehaviour;
import net.liukrast.ropeways.world.level.block.entity.TransferWheelBlockEntity;
import net.liukrast.ropeways.world.level.ropeway.RailCurve;
import net.liukrast.ropeways.world.level.ropeway.RopeChains;
import net.liukrast.ropeways.world.level.ropeway.RopeGeometry;
import net.liukrast.ropeways.world.level.ropeway.RopeNode;
import net.liukrast.ropeways.world.level.ropeway.RopePath;
import net.liukrast.ropeways.world.level.ropeway.RopewaySavedData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class TransferRide extends TickingInstruction {
    private static final double LIFT = 3 / 16d;
    private static final double SPACING = 2.5;
    private static final double ACCELERATION = 0.01;
    private static final double REACH = 0.75;

    record Car(ElementLink<WorldSectionElement> grip, ElementLink<WorldSectionElement> load, double startX) {}

    private static final class Line {
        final BlockPos driver;
        RopePath path;
        double winding;
        double speed;

        Line(BlockPos driver) {
            this.driver = driver;
        }
    }

    private static final class Rider {
        final Car car;
        Line line;
        double s;
        double speed;
        double yaw;
        boolean rolling;
        boolean joining;

        Rider(Car car) {
            this.car = car;
        }
    }

    private final Line entry;
    private final Line exit;
    private final List<BlockPos> nodes;
    private final Vec3 clamp;
    private final List<Rider> riders = new ArrayList<>();
    @Nullable private final BlockPos comparator;
    private RailCurve curve;
    private RopePath rail;
    private double entryS;
    private double exitS;
    private int linked;

    TransferRide(BlockPos entryDriver, BlockPos exitDriver, List<BlockPos> nodes, Vec3 clamp, List<Car> cars, @Nullable BlockPos comparator) {
        super(false, Integer.MAX_VALUE);
        this.entry = new Line(entryDriver);
        this.exit = entryDriver.equals(exitDriver) ? entry : new Line(exitDriver);
        this.nodes = nodes;
        this.clamp = clamp;
        for (Car car : cars) riders.add(new Rider(car));
        this.comparator = comparator;
    }

    void link(int count) {
        linked = count;
    }

    @Override
    protected void firstTick(PonderScene scene) {
        super.firstTick(scene);
        linked = 0;
        rail = null;
        RopeChains.invalidate();
        if (!open(scene, entry) || exit != entry && !open(scene, exit)) return;
        List<Vec3> points = new ArrayList<>();
        for (BlockPos node : nodes) points.add(TransferWheelBlockEntity.railPoint(node));
        entryS = entry.path.closest(Vec3.atCenterOf(nodes.getFirst()), 2);
        exitS = exit.path.closest(Vec3.atCenterOf(nodes.getLast()), 2);
        points.set(0, entry.path.point(entryS));
        points.set(points.size() - 1, exit.path.point(exitS));
        Vec3[] tangents = new Vec3[nodes.size()];
        for (int i = 0; i < tangents.length; i++) tangents[i] = RailLinkBehaviour.tangent(scene.getWorld(), nodes.get(i));
        curve = RailCurve.through(points, tangents);
        rail = RopePath.open(curve.points());
        for (Rider rider : riders) {
            rider.line = entry;
            rider.rolling = rider.joining = false;
            rider.speed = 0;
            rider.yaw = 0;
            boolean near = rider.car.startX() >= 0;
            double z = entry.driver.getZ() + (near ? -1.5 : 2.5);
            rider.s = entry.path.closest(new Vec3(Math.abs(rider.car.startX()), clamp.y, z), 3);
            rider.yaw = near ? 0 : 180;
            place(scene, rider);
        }
        scene.addElement(new Rail(this));
    }

    private static boolean open(PonderScene scene, Line line) {
        List<RopeNode> loop = RopewaySavedData.collectLoop(scene.getWorld(), line.driver);
        line.path = loop == null ? null : RopePath.build(loop);
        if (line.path == null || !line.path.isValid()) return false;
        for (int i = 0; i < loop.size(); i++) {
            RopeNode node = loop.get(i);
            if (!node.pos().equals(line.driver)) continue;
            RopeGeometry.Wrap wrap = line.path.wraps().get(i);
            line.winding = Math.signum(node.axis().dot(wrap.radial().cross(wrap.side()))) * node.radius() * Math.PI * 2 / 1200;
        }
        return true;
    }

    @Override
    public void tick(PonderScene scene) {
        super.tick(scene);
        if (rail == null) return;
        drive(scene, entry);
        if (exit != entry) drive(scene, exit);
        BlockState gate = scene.getWorld().getBlockState(nodes.getFirst());
        boolean divert = linked == nodes.size() && gate.hasProperty(CableSwitchBlock.POWERED) && gate.getValue(CableSwitchBlock.POWERED);
        for (Rider rider : riders) {
            if (rider.rolling) roll(scene, rider);
            else ride(rider, divert);
            place(scene, rider);
        }
        if (comparator != null) signal(scene);
    }

    private static void drive(PonderScene scene, Line line) {
        line.speed = scene.getWorld().getBlockEntity(line.driver) instanceof KineticBlockEntity wheel ? wheel.getSpeed() * line.winding : 0;
    }

    private void ride(Rider rider, boolean divert) {
        double before = gap(rider.line, rider.s, entryS);
        rider.speed = Math.abs(rider.line.speed);
        rider.s += rider.line.speed;
        if (!divert || rider.line != entry || before > rider.speed || rider.speed == 0) return;
        rider.rolling = true;
        rider.joining = false;
        rider.s = rider.speed - before;
    }

    private static double gap(Line line, double from, double to) {
        return line.path.wrapS((to - from) * (line.speed < 0 ? -1 : 1));
    }

    private void roll(PonderScene scene, Rider rider) {
        double cable = Math.abs(exit.speed);
        double hold = curve.nodeS()[nodes.size() - 2];
        double stop = Double.MAX_VALUE;
        double target = Double.MAX_VALUE;
        for (int i = 1; i < nodes.size() - 1; i++) {
            double speed = scene.getWorld().getBlockEntity(nodes.get(i)) instanceof TransferWheelBlockEntity wheel ? wheel.railSpeed() : 0;
            double at = curve.nodeS()[i];
            if (speed == 0 && at >= rider.s - 0.01) stop = Math.min(stop, at);
            if (speed > 0) target = Math.min(target, speed);
        }
        for (Rider other : riders)
            if (other != rider && other.rolling && other.s > rider.s) stop = Math.min(stop, other.s - SPACING);
        if (stop > hold && !rider.joining && rider.s >= hold - 1) rider.joining = free(rider, cable);
        if (rider.joining) target = cable;
        else stop = Math.min(stop, hold);
        if (target == Double.MAX_VALUE) target = cable;
        double allowed = Math.sqrt(2 * ACCELERATION * Math.max(0, stop - rider.s));
        rider.speed += Mth.clamp(target - rider.speed, -ACCELERATION, ACCELERATION);
        rider.speed = Math.min(Math.min(rider.speed, allowed), Math.max(0, stop - rider.s));
        rider.s += rider.speed;
        if (rider.s < rail.length()) return;
        rider.rolling = false;
        rider.line = exit;
        rider.s = exitS + Math.signum(exit.speed) * (rider.s - rail.length());
    }

    private boolean free(Rider rider, double cable) {
        if (cable == 0) return false;
        double ramp = Math.max(0, cable - rider.speed) / ACCELERATION;
        double lost = ramp * Math.max(0, cable - rider.speed) / 2;
        double travel = rail.length() - rider.s + lost;
        for (Rider other : riders) {
            if (other == rider || other.rolling || other.line != exit) continue;
            double gap = exit.path.wrapS(gap(exit, other.s, exitS) - travel);
            if (Math.min(gap, exit.path.cycle() - gap) < SPACING) return false;
        }
        return true;
    }

    private void place(PonderScene scene, Rider rider) {
        RopePath path = rider.rolling ? rail : rider.line.path;
        Vec3 point = path.point(rider.s);
        Vec3 heading = path.direction(rider.s);
        if (!rider.rolling && rider.line.speed < 0) heading = heading.reverse();
        if (rider.speed > 0) rider.yaw += Mth.wrapDegrees(RopewayContraptionEntity.headingDegrees(heading) - rider.yaw);
        Vec3 offset = point.subtract(clamp).add(0, LIFT, 0);
        move(scene, rider.car.grip(), offset, rider.yaw + 90);
        move(scene, rider.car.load(), offset, rider.yaw);
    }

    private static void move(PonderScene scene, ElementLink<WorldSectionElement> link, Vec3 offset, double yaw) {
        scene.resolveOptional(link).ifPresent(element -> {
            element.setAnimatedOffset(offset, false);
            element.setAnimatedRotation(new Vec3(0, yaw, 0), false);
        });
    }

    private void signal(PonderScene scene) {
        BlockState state = scene.getWorld().getBlockState(comparator);
        if (!state.hasProperty(ComparatorBlock.POWERED)) return;
        BlockPos wheel = comparator.relative(state.getValue(ComparatorBlock.FACING));
        double at = curve.nodeS()[nodes.indexOf(wheel)];
        boolean occupied = false;
        for (Rider rider : riders) occupied |= rider.rolling && Math.abs(rider.s - at) < REACH;
        if (state.getValue(ComparatorBlock.POWERED) == occupied) return;
        scene.getWorld().setBlock(comparator, state.setValue(ComparatorBlock.POWERED, occupied), Block.UPDATE_CLIENTS);
        BlockPos lamp = comparator.relative(state.getValue(ComparatorBlock.FACING).getOpposite());
        BlockState light = scene.getWorld().getBlockState(lamp);
        if (light.hasProperty(RedstoneLampBlock.LIT)) scene.getWorld().setBlock(lamp, light.setValue(RedstoneLampBlock.LIT, occupied), Block.UPDATE_CLIENTS);
        scene.forEach(WorldSectionElement.class, WorldSectionElement::queueRedraw);
    }

    private static final class Rail extends AnimatedSceneElementBase {
        private final TransferRide ride;

        Rail(TransferRide ride) {
            this.ride = ride;
            setVisible(true);
            forceApplyFade(1);
        }

        @Override
        protected void renderFirst(PonderLevel world, MultiBufferSource buffer, GuiGraphics graphics, float fade, float pt) {
            if (ride.rail == null || ride.linked < 2) return;
            PoseStack ms = graphics.pose();
            TransferRailRenderer.draw(world, ride.rail, ride.nodes, Arrays.stream(ride.curve.nodeS()).boxed().toList(), ride.curve.nodeS()[ride.linked - 1], ms, buffer, LightTexture.FULL_BRIGHT);
        }
    }
}
