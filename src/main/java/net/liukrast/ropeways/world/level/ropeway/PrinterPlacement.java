package net.liukrast.ropeways.world.level.ropeway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class PrinterPlacement {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final double REACH = 1;
    private static final double END_CLEARANCE = 1;
    private static final double ALIGNMENT = Math.cos(Math.toRadians(20));
    private static final double STATION_TOLERANCE = 0.3;

    private PrinterPlacement() {}

    public static Vec3 vector(Direction.Axis axis) {
        return Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, axis).getNormal());
    }

    public static List<RopeNode> nodes(Vec3 from, Vec3 to, Map<BlockPos, Direction.Axis> printers, int slack) {
        Vec3 dir = to.subtract(from);
        List<BlockPos> order = new ArrayList<>(printers.keySet());
        order.sort(Comparator.comparingDouble(pos -> Vec3.atCenterOf(pos).subtract(from).dot(dir)));
        List<RopeNode> nodes = new ArrayList<>(order.size() * 2);
        for (BlockPos pos : order) {
            Vec3 center = Vec3.atCenterOf(pos);
            Vec3 along = vector(printers.get(pos));
            if (along.dot(dir) < 0) along = along.reverse();
            nodes.add(point(pos, center.subtract(along.scale(0.5))).withSlack(slack));
            nodes.add(point(pos, center.add(along.scale(0.5))).withSlack(slack));
        }
        return nodes;
    }

    private static RopeNode point(BlockPos pos, Vec3 at) {
        return new RopeNode(pos, at, UP, 0, 1, false, 0, 0, false);
    }

    @Nullable
    public static BlockPos span(RopewaySavedData data, BlockPos pos, Direction.Axis axis) {
        if (axis == Direction.Axis.Y) return null;
        Vec3 center = Vec3.atCenterOf(pos);
        Vec3 along = vector(axis);
        BlockPos best = null;
        double bestDistance = REACH;
        for (RopeCircuit circuit : data.circuits()) {
            List<RopeNode> nodes = circuit.nodes();
            List<RopeGeometry.Wrap> wraps = circuit.path().wraps();
            int n = wraps.size();
            for (int i = 0; i < n; i++) {
                if (!nodes.get(i).wheel()) continue;
                int next = (i + 1) % n;
                while (next != i && nodes.get(next).radius() <= 0) next = (next + 1) % n;
                if (next == i || !nodes.get(next).wheel()) continue;
                double distance = distance(center, wraps.get(i).out(), wraps.get(next).in(), along, RopeSag.depth(nodes.get(i), nodes.get(next), wraps.get(i).out(), wraps.get(next).in()));
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = nodes.get(i).pos();
                }
            }
        }
        return best;
    }

    private static double distance(Vec3 point, Vec3 a, Vec3 b, Vec3 along, double sag) {
        Vec3 ab = b.subtract(a);
        double length = ab.length();
        if (length < END_CLEARANCE * 2 + 1) return Double.MAX_VALUE;
        Vec3 dir = ab.scale(1 / length);
        double horizontal = Math.hypot(dir.x, dir.z);
        if (horizontal < 1e-6 || Math.abs(dir.x * along.x + dir.z * along.z) / horizontal < ALIGNMENT) return Double.MAX_VALUE;
        double t = sag <= 0 ? point.subtract(a).dot(dir) : ((point.x - a.x) * dir.x + (point.z - a.z) * dir.z) / (horizontal * horizontal);
        if (t < END_CLEARANCE || t > length - END_CLEARANCE) return Double.MAX_VALUE;
        return RopeSag.point(a, b, sag, t / length).distanceTo(point);
    }

    @Nullable
    public static BlockPos station(RopewaySavedData data, BlockPos pos, Direction.Axis axis) {
        Vec3 center = Vec3.atCenterOf(pos);
        Vec3 along = vector(axis);
        for (RopeCircuit circuit : data.circuits()) {
            List<RopeGeometry.Wrap> wraps = circuit.path().wraps();
            for (int i = 0; i < wraps.size(); i++) {
                RopeNode node = circuit.nodes().get(i);
                if (!node.driver() || node.sides() <= 0) continue;
                Vec3 d = center.subtract(node.center());
                Vec3 wheelAxis = node.axis().normalize();
                double height = d.dot(wheelAxis);
                if (Math.abs(height) > STATION_TOLERANCE) continue;
                Vec3 radial = d.subtract(wheelAxis.scale(height));
                if (Math.abs(radial.length() - node.radius()) > STATION_TOLERANCE) continue;
                Direction facing = Direction.getNearest(radial.x, radial.y, radial.z);
                if (radial.normalize().dot(Vec3.atLowerCornerOf(facing.getNormal())) < 0.999) continue;
                if (Math.abs(wheelAxis.cross(Vec3.atLowerCornerOf(facing.getNormal())).dot(along)) < 0.999) continue;
                if (touches(wraps.get(i), center)) return node.pos();
            }
        }
        return null;
    }

    private static boolean touches(RopeGeometry.Wrap wrap, Vec3 point) {
        List<Vec3> samples = wrap.arcSamples();
        for (int i = 1; i < samples.size(); i++) {
            Vec3 a = samples.get(i - 1), ab = samples.get(i).subtract(a);
            double l2 = ab.lengthSqr();
            double t = l2 < 1e-9 ? 0 : Math.clamp(point.subtract(a).dot(ab) / l2, 0, 1);
            if (a.add(ab.scale(t)).distanceTo(point) < STATION_TOLERANCE) return true;
        }
        return false;
    }
}
